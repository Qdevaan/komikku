package eu.kanade.tachiyomi.extension.bulk

import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Installs a long list a few items at a time. An item that fails doesn't stop the others.
 *
 * @param install Installs one item and returns the step it ended with.
 */
class BulkInstallQueue<T : Any>(
    private val scope: CoroutineScope,
    private val install: suspend (T) -> InstallStep,
) {
    private val _state = MutableStateFlow<State<T>?>(null)

    /** Null when there is nothing to show. */
    val state: StateFlow<State<T>?> = _state.asStateFlow()

    private var job: Job? = null

    /**
     * Does nothing while another list is being installed.
     */
    @Synchronized
    fun start(items: List<T>, parallelInstalls: Int) {
        if (items.isEmpty() || _state.value?.isRunning == true) return

        _state.value = State(total = items.size)
        val waiting = ConcurrentLinkedQueue(items)
        job = scope.launch {
            coroutineScope {
                repeat(parallelInstalls.coerceIn(1, items.size)) {
                    launch {
                        while (true) installAndCount(waiting.poll() ?: break)
                    }
                }
            }
            _state.update { it?.copy(isRunning = false) }
        }
    }

    @Synchronized
    fun cancel() {
        job?.cancel()
        _state.update { it?.copy(isRunning = false, isCancelled = true) }
    }

    @Synchronized
    fun dismiss() {
        if (_state.value?.isRunning != true) _state.value = null
    }

    private suspend fun installAndCount(item: T) {
        val step = try {
            install(item)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            InstallStep.Error
        }
        _state.update {
            when (step) {
                InstallStep.Installed -> it?.copy(installed = it.installed + 1)
                InstallStep.Error -> it?.copy(failed = it.failed + item)
                // Declined in the system's install dialog
                else -> it?.copy(skipped = it.skipped + 1)
            }
        }
    }

    data class State<T>(
        val total: Int,
        val installed: Int = 0,
        val skipped: Int = 0,
        val failed: List<T> = emptyList(),
        val isRunning: Boolean = true,
        val isCancelled: Boolean = false,
    ) {
        val done get() = installed + skipped + failed.size
    }
}
