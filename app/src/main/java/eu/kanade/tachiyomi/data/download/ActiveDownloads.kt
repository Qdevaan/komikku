package eu.kanade.tachiyomi.data.download

/**
 * Picks the downloads to run now: up to [sourceLimit] sources, and [chapterLimit] chapters from each of them.
 *
 * Two chapters that would be saved to the same folder never run together, or their pages would get mixed.
 */
internal fun <T, S> List<T>.selectActiveDownloads(
    sourceLimit: Int,
    chapterLimit: (S) -> Int,
    sourceOf: (T) -> S,
    folderOf: (T) -> Any,
): List<T> {
    return groupBy(sourceOf)
        .toList()
        .take(sourceLimit)
        .flatMap { (source, downloads) ->
            downloads.asSequence()
                .distinctBy(folderOf)
                .take(chapterLimit(source).coerceAtLeast(1))
                .toList()
        }
}
