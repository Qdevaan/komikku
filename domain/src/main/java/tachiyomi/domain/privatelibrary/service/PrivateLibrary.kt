package tachiyomi.domain.privatelibrary.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.model.PrivateAccess
import tachiyomi.domain.privatelibrary.model.PrivateEntry
import tachiyomi.domain.privatelibrary.model.toPrivateEntry
import tachiyomi.domain.privatelibrary.repository.PrivateEntryRepository
import kotlin.time.Duration.Companion.seconds

/**
 * Knows which entries are private. Until the list is loaded, entries count as private, so a slow start can't show one.
 */
class PrivateLibrary(
    private val preferences: PrivateLibraryPreferences,
    private val lock: PrivateLibraryLock,
    repository: PrivateEntryRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {

    /** Null until the list is loaded. */
    private val mangaIds: StateFlow<Set<Long>?> = preferences.entries.changes()
        .map { values -> values.mapNotNullTo(HashSet(), PrivateEntry::parse) }
        .distinctUntilChanged()
        .flatMapLatest { entries ->
            if (entries.isEmpty()) {
                flowOf(emptySet())
            } else {
                repository.subscribeMangaIds(entries).retry {
                    this@PrivateLibrary.logcat(LogPriority.ERROR, it)
                    delay(1.seconds)
                    true
                }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Entries that became private while they were open, with the lock count at that time. They stay open until the next
     * lock. Otherwise the reader would close on the first page.
     */
    private val openedIds = MutableStateFlow<Map<Long, Int>>(emptyMap())

    /** Ids of all the private entries, whether the private library is locked or not. */
    fun subscribeIds(): Flow<Set<Long>> = mangaIds.filterNotNull()

    /** Ids of the entries to leave out of shared lists: the private ones while locked, none once unlocked. */
    fun subscribeHiddenIds(): Flow<Set<Long>> {
        return combine(subscribeIds(), lock.isUnlocked) { ids, isUnlocked ->
            if (isUnlocked) emptySet() else ids
        }
            .distinctUntilChanged()
    }

    fun subscribeAccess(mangaId: Long): Flow<PrivateAccess> {
        return combine(mangaIds, lock.isUnlocked, lock.lockCount, openedIds) { _, _, _, _ -> getAccess(mangaId) }
            .distinctUntilChanged()
    }

    /** Whether a [PrivateLibraryLock.lock] would close anything. */
    fun subscribeIsAnythingOpen(): Flow<Boolean> {
        return combine(lock.isTabUnlocked, lock.lockCount, openedIds) { isTabUnlocked, lockCount, openedIds ->
            isTabUnlocked || lockCount in openedIds.values
        }
            .distinctUntilChanged()
    }

    fun getAccess(mangaId: Long): PrivateAccess {
        val ids = mangaIds.value ?: return PrivateAccess.LOADING
        val isOpen = lock.isUnlocked.value || openedIds.value[mangaId] == lock.lockCount.value
        return if (mangaId !in ids || isOpen) PrivateAccess.ALLOWED else PrivateAccess.LOCKED
    }

    suspend fun awaitIds(): Set<Long> = subscribeIds().first()

    suspend fun awaitHiddenIds(): Set<Long> = subscribeHiddenIds().first()

    suspend fun isPrivate(mangaId: Long): Boolean = mangaId in awaitIds()

    /** For code that can't suspend, such as notifications. */
    fun isPrivateOrUnknown(mangaId: Long): Boolean = mangaIds.value?.contains(mangaId) ?: true

    fun add(mangas: Collection<Manga>) = addEntries(mangas.map(Manga::toPrivateEntry))

    fun addEntries(entries: Collection<PrivateEntry>) {
        val values = entries.mapTo(HashSet(), PrivateEntry::serialize)
        synchronized(this) {
            preferences.entries.set(preferences.entries.get() + values)
            preferences.keptPublicEntries.set(preferences.keptPublicEntries.get() - values)
        }
    }

    /**
     * Makes [manga] private, but keeps it open if the user is looking at it. Leaves it alone if the user moved it to the
     * main library before.
     */
    fun addAutomatically(manga: Manga) {
        val value = manga.toPrivateEntry().serialize()
        synchronized(this) {
            val entries = preferences.entries.get()
            if (value in entries || value in preferences.keptPublicEntries.get()) return
            openedIds.update { it + (manga.id to lock.lockCount.value) }
            preferences.entries.set(entries + value)
        }
    }

    /**
     * @return How many entries were made private.
     */
    fun addAutomatically(mangas: Collection<Manga>): Int {
        synchronized(this) {
            val entries = preferences.entries.get()
            val newEntries = mangas.mapTo(HashSet()) { it.toPrivateEntry().serialize() } - entries -
                preferences.keptPublicEntries.get()
            if (newEntries.isNotEmpty()) preferences.entries.set(entries + newEntries)
            return newEntries.size
        }
    }

    /**
     * Adds the entries of a backup or another phone. The user's choices on this phone win: what was moved to the main
     * library stays there, and what is private stays private.
     */
    fun restoreEntries(entries: Collection<PrivateEntry>, keptPublic: Collection<PrivateEntry> = emptyList()) {
        val values = entries.mapTo(HashSet(), PrivateEntry::serialize)
        val keptPublicValues = keptPublic.mapTo(HashSet(), PrivateEntry::serialize)
        synchronized(this) {
            val newKeptPublic = keptPublicValues - preferences.entries.get()
            preferences.keptPublicEntries.set(preferences.keptPublicEntries.get() + newKeptPublic)
            val newEntries = values - preferences.keptPublicEntries.get()
            preferences.entries.set(preferences.entries.get() + newEntries)
        }
    }

    fun remove(mangas: Collection<Manga>) {
        val values = mangas.mapTo(HashSet()) { it.toPrivateEntry().serialize() }
        synchronized(this) {
            preferences.entries.set(preferences.entries.get() - values)
            preferences.keptPublicEntries.set(preferences.keptPublicEntries.get() + values)
        }
    }
}
