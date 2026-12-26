package tachiyomi.data.history

import tachiyomi.domain.history.model.History
import tachiyomi.domain.history.model.HistoryWithRelations
import tachiyomi.domain.history.model.ReadChapter
import tachiyomi.domain.history.model.RecentlyRead
import tachiyomi.domain.manga.model.MangaCover
import java.time.Instant
import java.util.Date
import kotlin.time.Duration.Companion.milliseconds

object HistoryMapper {
    fun mapHistory(
        id: Long,
        chapterId: Long,
        readAt: Date?,
        readDuration: Long,
    ): History = History(
        id = id,
        chapterId = chapterId,
        readAt = readAt,
        readDuration = readDuration,
    )

    fun mapHistoryWithRelations(
        historyId: Long,
        mangaId: Long,
        chapterId: Long,
        title: String,
        thumbnailUrl: String?,
        sourceId: Long,
        isFavorite: Boolean,
        coverLastModified: Long,
        chapterNumber: Double,
        // KMK -->
        read: Boolean,
        lastPageRead: Long,
        totalCount: Double,
        readCount: Double,
        // KMK <--
        readAt: Date?,
        readDuration: Long,
    ): HistoryWithRelations = HistoryWithRelations(
        id = historyId,
        chapterId = chapterId,
        mangaId = mangaId,
        // SY -->
        ogTitle = title,
        // SY <--
        chapterNumber = chapterNumber,
        // KMK -->
        read = read,
        lastPageRead = lastPageRead,
        totalCountCalculated = totalCount.toLong(),
        readCountCalculated = readCount.toLong(),
        // KMK <--
        readAt = readAt,
        readDuration = readDuration,
        coverData = MangaCover(
            mangaId = mangaId,
            sourceId = sourceId,
            isMangaFavorite = isFavorite,
            ogUrl = thumbnailUrl,
            lastModified = coverLastModified,
        ),
    )

    // KMK -->
    fun mapRecentlyRead(
        mangaId: Long,
        title: String,
        thumbnailUrl: String?,
        sourceId: Long,
        isFavorite: Boolean,
        coverLastModified: Long,
        chapterId: Long,
    ): RecentlyRead = RecentlyRead(
        mangaId = mangaId,
        title = title,
        coverData = MangaCover(
            mangaId = mangaId,
            sourceId = sourceId,
            isMangaFavorite = isFavorite,
            ogUrl = thumbnailUrl,
            lastModified = coverLastModified,
        ),
        chapterId = chapterId,
    )

    fun mapReadChapter(
        mangaId: Long,
        readAt: Date?,
        readDuration: Long,
    ): ReadChapter = ReadChapter(
        mangaId = mangaId,
        readAt = Instant.ofEpochMilli(readAt?.time ?: 0),
        duration = readDuration.milliseconds,
    )
    // KMK <--
}
