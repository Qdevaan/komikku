package eu.kanade.tachiyomi.extension.bulk

import eu.kanade.tachiyomi.extension.model.InstallStep
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

class BulkInstallQueueTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private suspend fun <T : Any> BulkInstallQueue<T>.awaitEnd() = state.first { it?.isRunning == false }!!

    @Test
    fun `Every item is installed once, a few at a time`() = runBlocking<Unit> {
        val installed = ConcurrentLinkedQueue<Int>()
        val active = AtomicInteger()
        val mostActive = AtomicInteger()
        val queue = BulkInstallQueue<Int>(scope) {
            mostActive.accumulateAndGet(active.incrementAndGet(), ::maxOf)
            delay(1)
            installed += it
            active.decrementAndGet()
            InstallStep.Installed
        }
        queue.start((1..500).toList(), parallelInstalls = 4)

        val end = queue.awaitEnd()
        end.installed shouldBe 500
        end.done shouldBe 500
        installed.sorted() shouldBe (1..500).toList()
        (mostActive.get() <= 4) shouldBe true
    }

    @Test
    fun `Failures don't stop the rest and can be retried`() = runBlocking<Unit> {
        var isOnline = false
        val queue = BulkInstallQueue<String>(scope) {
            when {
                it == "declined" -> InstallStep.Idle
                it == "crash" && !isOnline -> error("No connection")
                it == "error" && !isOnline -> InstallStep.Error
                else -> InstallStep.Installed
            }
        }
        queue.start(listOf("crash", "ok", "error", "declined", "ok2"), parallelInstalls = 1)
        val end = queue.awaitEnd()
        end shouldBe BulkInstallQueue.State(5, installed = 2, skipped = 1, listOf("crash", "error"), isRunning = false)

        isOnline = true
        queue.start(end.failed, parallelInstalls = 1)
        queue.awaitEnd() shouldBe BulkInstallQueue.State(2, installed = 2, isRunning = false)
        queue.dismiss()
        queue.state.value shouldBe null
    }

    @Test
    fun `Cancelling stops the running install and the waiting ones`() = runBlocking<Unit> {
        val started = AtomicInteger()
        val isStarted = CompletableDeferred<Unit>()
        val isStopped = CompletableDeferred<Unit>()
        val queue = BulkInstallQueue<Int>(scope) {
            started.incrementAndGet()
            isStarted.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                isStopped.complete(Unit)
            }
        }
        queue.start(listOf(1, 2, 3), parallelInstalls = 1)
        isStarted.await()
        queue.start(listOf(4), parallelInstalls = 1)
        queue.dismiss()
        queue.state.value?.total shouldBe 3

        queue.cancel()
        isStopped.await()
        queue.state.value shouldBe BulkInstallQueue.State(3, isRunning = false, isCancelled = true)
        started.get() shouldBe 1
    }

    @Test
    fun `An empty list starts nothing`() {
        val queue = BulkInstallQueue<Int>(scope) { InstallStep.Installed }
        queue.start(emptyList(), parallelInstalls = 4)
        queue.state.value shouldBe null
    }
}
