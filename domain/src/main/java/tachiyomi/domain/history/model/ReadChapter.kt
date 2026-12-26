package tachiyomi.domain.history.model

import java.time.Instant
import kotlin.time.Duration

/** @property duration How long it was open, including earlier times if it was read more than once. */
data class ReadChapter(
    val mangaId: Long,
    val readAt: Instant,
    val duration: Duration,
)
