package eu.kanade.tachiyomi.data.backup.drive

import eu.kanade.tachiyomi.data.backup.drive.DriveBackupUploader.LocalBackup
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import java.io.IOException

class DriveBackupUploaderTest {

    private val drive = FakeDrive()
    private val auth = FakeAuth()
    private val client = DriveBackupClient(OkHttpClient.Builder().addInterceptor(drive).build(), auth)
    private val uploader = DriveBackupUploader(client, APP, "phone")

    private fun encrypted(content: String) = "KMKBAK01$content".toByteArray()

    private fun local(name: String, data: ByteArray = encrypted(name)) = LocalBackup(name) { data }

    private suspend fun names() = client.getBackups().map { it.name }

    @Test
    fun `uploads the latest normal and private backup`() = runTest {
        uploader.upload(
            listOf(
                local("${APP}_2026-12-01_08-00.tachibk"),
                local("${APP}_2026-12-02_08-00.tachibk"),
                local("${APP}_p_2026-12-02_08-01.tachibk"),
            ),
        )

        val backups = client.getBackups()
        backups.map { it.name } shouldBe
            listOf("${APP}_p_2026-12-02_08-01.tachibk", "${APP}_2026-12-02_08-00.tachibk")
        client.download(backups.last()) shouldBe encrypted("${APP}_2026-12-02_08-00.tachibk")
    }

    @Test
    fun `never uploads a backup that isn't encrypted`() = runTest {
        shouldThrow<DriveBackupUploader.NotEncryptedException> {
            uploader.upload(listOf(local("${APP}_2026-12-01_08-00.tachibk", "my library".toByteArray())))
        }

        drive.sent.none { it.contains("my library") } shouldBe true
        names() shouldBe emptyList()
    }

    @Test
    fun `leaves out other files and backups of other versions of the app`() = runTest {
        uploader.upload(
            listOf(
                local("app.komikku_2026-12-05_08-00.tachibk"),
                local("${APP}_2026-12-01_08-00.tachibk"),
                local("${APP}_notes.txt"),
            ),
        )

        names() shouldBe listOf("${APP}_2026-12-01_08-00.tachibk")
    }

    @Test
    fun `doesn't upload the same backup twice`() = runTest {
        val files = listOf(local("${APP}_2026-12-01_08-00.tachibk"))

        uploader.upload(files)
        uploader.upload(files)

        names() shouldBe listOf("${APP}_2026-12-01_08-00.tachibk")
    }

    @Test
    fun `keeps the latest backups of this phone and all of other phones`() = runTest {
        DriveBackupUploader(client, APP, "old phone").upload(listOf(local("${APP}_2025-01-01_08-00.tachibk")))
        (1..6).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }

        names() shouldContainExactlyInAnyOrder
            (3..6).map { "${APP}_2026-12-0${it}_08-00.tachibk" } + "${APP}_2025-01-01_08-00.tachibk"
        drive.folderCount shouldBe 1
    }

    @Test
    fun `a failed upload deletes no backups`() = runTest {
        (1..4).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }
        val before = names()

        drive.failUploads = true
        val error = shouldThrow<DriveException> {
            uploader.upload(listOf(local("${APP}_2026-12-05_08-00.tachibk")))
        }

        error.reason shouldBe "storageQuotaExceeded"
        error.isTemporary shouldBe false
        names() shouldBe before
    }

    @Test
    fun `removes a damaged upload and keeps the old backups`() = runTest {
        (1..4).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }
        val before = names()

        drive.damageUploads = true
        shouldThrow<IOException> { uploader.upload(listOf(local("${APP}_2026-12-05_08-00.tachibk"))) }

        names() shouldBe before
    }

    @Test
    fun `gets a new token when Google doesn't accept the old one`() = runTest {
        drive.validToken = "token 1"
        names() shouldBe emptyList()
        auth.discarded shouldBe listOf("token 0")

        drive.validToken = "another"
        shouldThrow<SignInRequiredException> { client.getBackups() }
    }

    private class FakeAuth : DriveBackupClient.Auth {
        val discarded = mutableListOf<String>()

        override suspend fun getToken() = "token ${discarded.size}"

        override suspend fun discardToken(token: String) {
            discarded += token
        }
    }

    private companion object {
        const val APP = "app.komikku.beta"
    }
}
