package tachiyomi.domain.history.model

import tachiyomi.domain.manga.model.MangaCover

/** @property chapterId The last chapter that was read. */
data class RecentlyRead(
    val mangaId: Long,
    val title: String,
    val coverData: MangaCover,
    val chapterId: Long,
)
