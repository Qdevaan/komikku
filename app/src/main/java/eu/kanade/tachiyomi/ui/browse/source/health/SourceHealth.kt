package eu.kanade.tachiyomi.ui.browse.source.health

import eu.kanade.tachiyomi.network.HttpException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface SourceHealth {
    data object Waiting : SourceHealth
    data object Checking : SourceHealth
    data object Working : SourceHealth

    /** It answered, but without any titles. The site may have changed. */
    data object Empty : SourceHealth

    /** The site is up, but wants a login or a check in the WebView, or got too many requests. */
    data object Blocked : SourceHealth
    data object TimedOut : SourceHealth

    /** @param reason Null if the site doesn't exist anymore. */
    data class Broken(val reason: String?) : SourceHealth
}

internal fun getSourceHealth(error: Throwable): SourceHealth {
    val causes = generateSequence(error) { it.cause }.take(5).toList()
    val httpCode = causes.firstNotNullOfOrNull { cause ->
        // Older extensions don't throw HttpException, but use the same message
        (cause as? HttpException)?.code ?: HTTP_ERROR_REGEX.find(cause.message.orEmpty())?.groupValues?.get(1)?.toInt()
    }
    return when {
        httpCode in BLOCKED_HTTP_CODES -> SourceHealth.Blocked
        causes.any { it.message.orEmpty().contains("cloudflare", ignoreCase = true) } -> SourceHealth.Blocked
        causes.any { it is SocketTimeoutException } -> SourceHealth.TimedOut
        causes.any { it is UnknownHostException } -> SourceHealth.Broken(reason = null)
        else -> SourceHealth.Broken(reason = error.message?.takeIf(String::isNotBlank) ?: error.javaClass.simpleName)
    }
}

private val HTTP_ERROR_REGEX = Regex("""HTTP error (\d{3})""")
private val BLOCKED_HTTP_CODES = setOf(401, 403, 429, 503)
