package tachiyomi.domain.privatelibrary

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.model.PrivateAccess
import tachiyomi.domain.privatelibrary.model.PrivateEntry
import tachiyomi.domain.privatelibrary.repository.PrivateEntryRepository
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import tachiyomi.domain.privatelibrary.service.PrivatePasswordHasher

class PrivateLibraryTest {

    private val first = PrivateEntry(1, "/first")
    private val second = PrivateEntry(2, "/a|b")

    /** Null while the database is still opening. */
    private val database = MutableStateFlow<Map<PrivateEntry, Long>?>(mapOf(first to 10, second to 20))
    private var failures = 0

    private val repository = object : PrivateEntryRepository {
        override fun subscribeMangaIds(entries: Set<PrivateEntry>): Flow<Set<Long>> = flow {
            if (failures-- > 0) error("Database error")
            emitAll(database.filterNotNull().combine(MutableStateFlow(Unit)) { db, _ -> entries.mapNotNull(db::get).toSet() })
        }
    }

    private val preferences = PrivateLibraryPreferences(FakePreferenceStore())
    private val lock = PrivateLibraryLock(preferences, PrivatePasswordHasher(iterations = 10), elapsedRealtime = { 0 })
    private val scope = CoroutineScope(Job() + Dispatchers.Unconfined)

    /** Lazy, so a test can save entries before the app "starts". */
    private val library by lazy { PrivateLibrary(preferences, lock, repository, scope) }

    @Test
    fun `Entries are hidden only while locked`() = runBlocking<Unit> {
        lock.createPassword("secret")
        lock.lock()
        library.addEntries(listOf(first))

        library.awaitIds() shouldBe setOf(10L)
        library.awaitHiddenIds() shouldBe setOf(10L)
        library.getAccess(10) shouldBe PrivateAccess.LOCKED
        library.getAccess(20) shouldBe PrivateAccess.ALLOWED

        lock.unlock("secret")
        library.awaitIds() shouldBe setOf(10L)
        library.awaitHiddenIds() shouldBe emptySet()
        library.getAccess(10) shouldBe PrivateAccess.ALLOWED
        scope.cancel()
    }

    @Test
    fun `Entries keep their place when a restore changes the ids`() = runBlocking<Unit> {
        library.addEntries(listOf(first, second))
        database.value = mapOf(first to 77)
        library.subscribeIds().first { it == setOf(77L) }
        database.value = mapOf(first to 77, second to 78)
        library.subscribeIds().first { it == setOf(77L, 78L) }
        scope.cancel()
    }

    @Test
    fun `Everything counts as private until the list is loaded`() = runBlocking<Unit> {
        database.value = null
        preferences.entries.set(setOf(first.serialize()))

        library.isPrivateOrUnknown(99) shouldBe true
        library.getAccess(99) shouldBe PrivateAccess.LOADING

        database.value = mapOf(first to 10)
        library.awaitIds() shouldBe setOf(10L)
        library.isPrivateOrUnknown(99) shouldBe false
        library.isPrivateOrUnknown(10) shouldBe true
        scope.cancel()
    }

    @Test
    fun `A database error at startup doesn't show private entries`() = runBlocking<Unit> {
        failures = 1
        preferences.entries.set(setOf(first.serialize()))
        library.isPrivateOrUnknown(10) shouldBe true
        library.subscribeIds().first { it == setOf(10L) }
        scope.cancel()
    }

    @Test
    fun `An entry that becomes private while open stays open until the next lock`() = runBlocking<Unit> {
        lock.createPassword("secret")
        lock.lock()
        library.addAutomatically(manga(10, first))

        // Out of the shared lists at once, but the reader can stay open
        library.awaitHiddenIds() shouldBe setOf(10L)
        library.getAccess(10) shouldBe PrivateAccess.ALLOWED
        lock.lock()
        library.subscribeAccess(10).first() shouldBe PrivateAccess.LOCKED
        scope.cancel()
    }

    @Test
    fun `Moving an entry to main wins over the automatic rule`() = runBlocking<Unit> {
        library.addAutomatically(manga(10, first))
        library.remove(listOf(manga(10, first)))
        library.addAutomatically(manga(10, first))
        library.addAutomatically(listOf(manga(10, first), manga(20, second))) shouldBe 1
        library.awaitIds() shouldBe setOf(20L)

        // Making it private by hand turns the rule on again
        library.add(listOf(manga(10, first)))
        preferences.keptPublicEntries.get() shouldBe emptySet()
        library.awaitIds() shouldBe setOf(10L, 20L)
        scope.cancel()
    }

    @Test
    fun `A backup or sync respects what was moved to main on this phone`() = runBlocking<Unit> {
        library.add(listOf(manga(10, first)))
        library.remove(listOf(manga(10, first)))
        library.restoreEntries(listOf(first, second))
        library.awaitIds() shouldBe setOf(20L)

        // An older backup without it doesn't make it public
        library.restoreEntries(emptyList())
        library.awaitIds() shouldBe setOf(20L)
        scope.cancel()
    }

    @Test
    fun `Quick hide is needed while unlocked or while a title that became private is open`() = runBlocking<Unit> {
        library.subscribeIsAnythingOpen().first() shouldBe false
        library.addAutomatically(manga(10, first))
        library.subscribeIsAnythingOpen().first() shouldBe true
        lock.lock()
        library.subscribeIsAnythingOpen().first() shouldBe false
        library.getAccess(10) shouldBe PrivateAccess.LOCKED

        lock.createPassword("secret")
        library.subscribeIsAnythingOpen().first() shouldBe true
        scope.cancel()
    }

    @Test
    fun `A title kept in main in a backup isn't made private by the rules on a new phone`() = runBlocking<Unit> {
        library.restoreEntries(entries = listOf(second), keptPublic = listOf(first))
        library.addAutomatically(listOf(manga(10, first)))
        library.awaitIds() shouldBe setOf(20L)

        // What is private on this phone stays private
        library.restoreEntries(entries = emptyList(), keptPublic = listOf(second))
        library.awaitIds() shouldBe setOf(20L)
        preferences.keptPublicEntries.get() shouldBe setOf(first.serialize())
        scope.cancel()
    }

    private fun manga(id: Long, entry: PrivateEntry) = Manga.create().copy(
        id = id,
        source = entry.source,
        url = entry.url,
    )

    @Test
    fun `Serialized entries can be read back`() {
        listOf(first, second, PrivateEntry(-5, "")).forEach { PrivateEntry.parse(it.serialize()) shouldBe it }
        PrivateEntry.parse("/no-source") shouldBe null
        PrivateEntry.parse("abc|/url") shouldBe null
    }
}
