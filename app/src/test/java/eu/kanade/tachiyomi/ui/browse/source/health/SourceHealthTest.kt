package eu.kanade.tachiyomi.ui.browse.source.health

import eu.kanade.tachiyomi.network.HttpException
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

class SourceHealthTest {

    private var isOnline = true
    private val results = ConcurrentHashMap<String, SourceHealth>()
    private val checker = SourceHealthChecker({ isOnline }, timeout = 100.milliseconds, parallelChecks = 3)

    private suspend fun check(vararg sources: String, hasTitles: suspend (String) -> Boolean) =
        checker.check(sources.toList(), hasTitles) { source, health -> results[source] = health }

    @Test
    fun `Errors are told apart`() {
        getSourceHealth(HttpException(403)) shouldBe SourceHealth.Blocked
        getSourceHealth(Exception("HTTP error 429")) shouldBe SourceHealth.Blocked
        getSourceHealth(IOException("Failed to bypass Cloudflare")) shouldBe SourceHealth.Blocked
        getSourceHealth(RuntimeException(IOException(HttpException(503)))) shouldBe SourceHealth.Blocked
        getSourceHealth(HttpException(404)) shouldBe SourceHealth.Broken("HTTP error 404")
        getSourceHealth(IOException(SocketTimeoutException())) shouldBe SourceHealth.TimedOut
        getSourceHealth(UnknownHostException("gone.example")) shouldBe SourceHealth.Broken(null)
        getSourceHealth(NoSuchMethodError()) shouldBe SourceHealth.Broken("NoSuchMethodError")
    }

    @Test
    fun `One bad source doesn't stop the others`() = runBlocking<Unit> {
        check("good", "empty", "slow", "crash", "outdated", "cancelled", "good2") {
            when (it) {
                "empty" -> false
                "slow" -> awaitCancellation()
                "crash" -> error("Parsing failed")
                "outdated" -> throw NoSuchMethodError("old")
                "cancelled" -> throw CancellationException("From the extension")
                else -> true
            }
        } shouldBe true
        results.toMap() shouldBe mapOf(
            "good" to SourceHealth.Working,
            "good2" to SourceHealth.Working,
            "empty" to SourceHealth.Empty,
            "slow" to SourceHealth.TimedOut,
            "crash" to SourceHealth.Broken("Parsing failed"),
            "outdated" to SourceHealth.Broken("old"),
            "cancelled" to SourceHealth.Broken("From the extension"),
        )
    }

    @Test
    fun `Losing the connection doesn't make every source look broken`() = runBlocking<Unit> {
        isOnline = false
        check("a", "b", "c", "d", "e") { throw UnknownHostException(it) } shouldBe false
        results.values.none { it is SourceHealth.Broken } shouldBe true
    }

    @Test
    fun `Stopping the check stops everything`() = runBlocking<Unit> {
        val job = launch { check("a", "b", "c", "d") { awaitCancellation() } }
        delay(20)
        job.cancelAndJoin()
        results.values.none { it is SourceHealth.Broken || it == SourceHealth.TimedOut } shouldBe true
        results.containsKey("d") shouldBe false
    }
}
