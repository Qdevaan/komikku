package tachiyomi.domain.updates.interactor

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.retry
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.domain.updates.repository.UpdatesRepository
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class GetUpdates(
    private val repository: UpdatesRepository,
    // KMK -->
    private val privateLibrary: PrivateLibrary,
    // KMK <--
) {

    suspend fun await(read: Boolean, after: Long): List<UpdatesWithRelations> {
        return repository.awaitWithRead(read, after, limit = 500)
            // KMK -->
            .withoutPrivate(privateLibrary.awaitIds())
        // KMK <--
    }

    fun subscribe(
        instant: Instant,
        unread: Boolean?,
        started: Boolean?,
        bookmarked: Boolean?,
        hideExcludedScanlators: Boolean,
    ): Flow<List<UpdatesWithRelations>> {
        return repository.subscribeAll(
            instant.toEpochMilli(),
            limit = 500,
            unread = unread,
            started = started,
            bookmarked = bookmarked,
            hideExcludedScanlators = hideExcludedScanlators,
        )
            // SY -->
            .catchNPE()
            // SY <--
            // KMK -->
            .combine(privateLibrary.subscribeIds()) { updates, ids -> updates.withoutPrivate(ids) }
        // KMK <--
    }

    fun subscribe(read: Boolean, after: Long): Flow<List<UpdatesWithRelations>> {
        return repository.subscribeWithRead(read, after, limit = 500)
            // SY -->
            .catchNPE()
            // SY <--
            // KMK -->
            .combine(privateLibrary.subscribeIds()) { updates, ids -> updates.withoutPrivate(ids) }
        // KMK <--
    }

    // KMK -->
    /** The updates list and the widget never show private entries, not even while the private library is unlocked. */
    private fun List<UpdatesWithRelations>.withoutPrivate(privateIds: Set<Long>): List<UpdatesWithRelations> {
        return filterNot { it.mangaId in privateIds }
    }
    // KMK <--

    // SY -->
    private fun <T> Flow<T>.catchNPE() = retry {
        if (it is NullPointerException) {
            delay(0.5.seconds)
            true
        } else {
            false
        }
    }.catch {
        this@GetUpdates.logcat(LogPriority.ERROR, it)
    }
    // SY <--
}
