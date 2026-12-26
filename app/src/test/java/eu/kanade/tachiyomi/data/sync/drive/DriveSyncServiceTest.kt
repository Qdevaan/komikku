package eu.kanade.tachiyomi.data.sync.drive

import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.drive.DriveBackupClient
import eu.kanade.tachiyomi.data.backup.drive.FakeDrive
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.IntPreferenceValue
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences

class DriveSyncServiceTest {

    private val drive = FakeDrive()
    private val client = DriveBackupClient(
        OkHttpClient.Builder().addInterceptor(drive).build(),
        object : DriveBackupClient.Auth {
            override suspend fun getToken() = "token 0"
            override suspend fun discardToken(token: String) = Unit
        },
    )
    private val phone = Phone()
    private val tablet = Phone()

    private suspend fun setUp() {
        phone.encryption.setPassword(PASSWORD)
        phone.sync()
        tablet.encryption.join(client.download(client.getSyncFiles().single()), PASSWORD) shouldBe true
    }

    @Test
    fun `both get the titles of the other one`() = runTest {
        phone.titles = listOf("A", "B")
        tablet.titles = listOf("B", "C")
        setUp()

        tablet.sync().backupManga.map { it.title } shouldContainExactlyInAnyOrder listOf("A", "B", "C")
        phone.sync().backupManga.map { it.title } shouldContainExactlyInAnyOrder listOf("A", "B", "C")
        client.getSyncFiles().size shouldBe 1
    }

    @Test
    fun `never sends anything that can be read, or without a password`() = runTest {
        phone.titles = listOf("A secret title")
        shouldThrow<BackupEncryption.PasswordRequiredException> { phone.sync() }
        drive.sent.size shouldBe 0

        setUp()
        drive.sent.none { it.contains("secret") } shouldBe true
        BackupEncryption.isEncrypted(client.download(client.getSyncFiles().single())) shouldBe true
    }

    @Test
    fun `a wrong password or another key changes nothing`() = runTest {
        setUp()
        val file = client.getSyncFiles().single()
        val stranger = Phone()

        stranger.encryption.join(client.download(file), "wrong password") shouldBe false
        stranger.encryption.setPassword(PASSWORD)
        shouldThrow<BackupEncryption.PasswordRequiredException> { stranger.sync() }

        client.getSyncFiles() shouldBe listOf(file)
    }

    @Test
    fun `ratings are taken over, changed and removed on the other phone`() = runTest {
        phone.ratings.set("""{"1|/a":{"stars":4},"1|/b":{"stars":2}}""")
        tablet.ratings.set("""{"1|/c":{"stars":5}}""")
        setUp()
        tablet.sync()
        phone.sync()
        val all = """{"1|/a":{"stars":4},"1|/b":{"stars":2},"1|/c":{"stars":5}}"""
        Json.parseToJsonElement(phone.ratings.get()) shouldBe Json.parseToJsonElement(all)
        Json.parseToJsonElement(tablet.ratings.get()) shouldBe Json.parseToJsonElement(all)

        phone.ratings.set("""{"1|/a":{"stars":1},"1|/c":{"stars":5}}""")
        tablet.ratings.set("""{"1|/a":{"stars":4},"1|/b":{"stars":2},"1|/c":{"stars":5},"1|/d":{"stars":3}}""")
        phone.sync()
        tablet.sync()
        phone.sync()

        val changed = """{"1|/a":{"stars":1},"1|/c":{"stars":5},"1|/d":{"stars":3}}"""
        Json.parseToJsonElement(phone.ratings.get()) shouldBe Json.parseToJsonElement(changed)
        Json.parseToJsonElement(tablet.ratings.get()) shouldBe Json.parseToJsonElement(changed)
    }

    @Test
    fun `a failed upload loses no changes`() = runTest {
        phone.ratings.set("""{"1|/a":{"stars":4}}""")
        setUp()
        tablet.sync()
        tablet.ratings.set("""{"1|/a":{"stars":2}}""")
        drive.failUploads = true
        runCatching { tablet.sync() }.isFailure shouldBe true
        client.getSyncFiles().size shouldBe 1

        drive.failUploads = false
        tablet.sync()
        phone.sync()

        phone.ratings.get() shouldBe """{"1|/a":{"stars":2}}"""
    }

    @Test
    fun `every phone knows all the private entries, also without syncing settings`() = runTest {
        phone.privateEntries.set(setOf("1|/a"))
        tablet.privateEntries.set(setOf("1|/b"))
        tablet.preferences.setSyncSettings(tablet.preferences.getSyncSettings().copy(appSettings = false))
        setUp()

        tablet.sync()
        phone.sync()

        phone.privateEntries.get() shouldBe setOf("1|/a", "1|/b")
        tablet.privateEntries.get() shouldBe setOf("1|/a", "1|/b")
    }

    @Test
    fun `a new phone gets the settings, others keep their own`() = runTest {
        phone.settings = listOf(BackupPreference("theme", IntPreferenceValue(1)))
        setUp()
        phone.sync()

        tablet.sync().backupPreferences shouldBe phone.settings
        tablet.settings = listOf(BackupPreference("theme", IntPreferenceValue(2)))
        tablet.sync().backupPreferences shouldBe emptyList()
        phone.sync().backupPreferences shouldBe emptyList()
    }

    @Test
    fun `brings the files of two phones that synced at the same time together`() = runTest {
        phone.titles = listOf("A")
        setUp()
        client.uploadSyncFile(client.download(client.getSyncFiles().single()), "another phone")
        client.getSyncFiles().size shouldBe 2

        tablet.sync().backupManga.map { it.title } shouldBe listOf("A")
        client.getSyncFiles().size shouldBe 1
    }

    private inner class Phone {
        private val store = MapPreferenceStore()
        val preferences = SyncPreferences(store)
        val encryption = BackupEncryption(preferences.driveSyncKey, iterations = 10)
        val ratings = store.getString("title_ratings", "")
        val privateEntries = store.getStringSet(PrivateLibraryPreferences.ENTRIES_PREF_KEY, emptySet())
        var titles = emptyList<String>()
        var settings = emptyList<BackupPreference>()

        private val service = DriveSyncService(
            context = mockk(),
            json = Json,
            syncPreferences = preferences,
            notifier = mockk(),
            client = client,
            encryption = encryption,
            userData = SyncedUserData(store),
            protoBuf = ProtoBuf,
        )

        suspend fun sync(): Backup = service.sync(
            Backup(
                backupManga = titles.map { BackupManga(source = 1, url = "/$it", title = it) },
                backupPreferences = settings,
            ),
        )
    }

    private companion object {
        const val PASSWORD = "long password"
    }
}
