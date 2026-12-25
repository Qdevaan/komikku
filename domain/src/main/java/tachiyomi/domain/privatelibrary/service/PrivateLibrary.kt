package tachiyomi.domain.privatelibrary.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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
        return combine(mangaIds, lock.isUnlocked) { ids, isUnlocked -> getAccess(mangaId, ids, isUnlocked) }
            .distinctUntilChanged()
    }

    fun getAccess(mangaId: Long): PrivateAccess = getAccess(mangaId, mangaIds.value, lock.isUnlocked.value)

    suspend fun awaitIds(): Set<Long> = subscribeIds().first()

    suspend fun awaitHiddenIds(): Set<Long> = subscribeHiddenIds().first()

    suspend fun isPrivate(mangaId: Long): Boolean = mangaId in awaitIds()

    /** For code that can't suspend, such as notifications. */
    fun isPrivateOrUnknown(mangaId: Long): Boolean = mangaIds.value?.contains(mangaId) ?: true

    fun add(mangas: Collection<Manga>) = addEntries(mangas.map(Manga::toPrivateEntry))

    fun addEntries(entries: Collection<PrivateEntry>) = synchronized(this) {
        preferences.entries.set(preferences.entries.get() + entries.map(PrivateEntry::serialize))
    }

    fun remove(mangas: Collection<Manga>) = synchronized(this) {
        preferences.entries.set(preferences.entries.get() - mangas.mapTo(HashSet()) { it.toPrivateEntry().serialize() })
    }

    private fun getAccess(mangaId: Long, ids: Set<Long>?, isUnlocked: Boolean): PrivateAccess = when {
        ids == null -> PrivateAccess.LOADING
        mangaId in ids && !isUnlocked -> PrivateAccess.LOCKED
        else -> PrivateAccess.ALLOWED
    }
}
