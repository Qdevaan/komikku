package eu.kanade.tachiyomi.ui.browse.source.health

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Asks a list of sources for titles, a few at a time.
 */
class SourceHealthChecker(
    private val isOnline: () -> Boolean,
    private val timeout: Duration = 30.seconds,
    private val parallelChecks: Int = 4,
) {

    /**
     * @param hasTitles Whether the source returned any titles.
     * @return False if the phone lost its connection. Nothing is said about the remaining sources then.
     */
    suspend fun <T : Any> check(
        sources: List<T>,
        hasTitles: suspend (T) -> Boolean,
        onChange: (T, SourceHealth) -> Unit,
    ): Boolean {
        val waiting = ConcurrentLinkedQueue(sources)
        return try {
            coroutineScope {
                repeat(parallelChecks) {
                    launch {
                        while (true) {
                            val source = waiting.poll() ?: break
                            onChange(source, SourceHealth.Checking)
                            val health = checkSource(source, hasTitles)
                            if (health != SourceHealth.Working && !isOnline()) throw OfflineException()
                            onChange(source, health)
                        }
                    }
                }
            }
            true
        } catch (_: OfflineException) {
            false
        }
    }

    private suspend fun <T : Any> checkSource(source: T, hasTitles: suspend (T) -> Boolean): SourceHealth {
        return try {
            when (withTimeoutOrNull(timeout) { hasTitles(source) }) {
                true -> SourceHealth.Working
                false -> SourceHealth.Empty
                null -> SourceHealth.TimedOut
            }
        } catch (e: Throwable) {
            // An extension can throw this too, and errors like NoSuchMethodError if it's outdated
            if (e is CancellationException) currentCoroutineContext().ensureActive()
            getSourceHealth(e)
        }
    }

    private class OfflineException : Exception()
}
