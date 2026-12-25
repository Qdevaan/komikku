package tachiyomi.data.privatelibrary

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.privatelibrary.model.PrivateEntry
import tachiyomi.domain.privatelibrary.repository.PrivateEntryRepository

class PrivateEntryRepositoryImpl(
    private val handler: DatabaseHandler,
) : PrivateEntryRepository {

    override fun subscribeMangaIds(entries: Set<PrivateEntry>): Flow<Set<Long>> {
        // SQLite limits the number of query arguments
        val matchingIds = entries.map { it.url }.distinct().chunked(MAX_QUERY_ARGUMENTS).map { urls ->
            handler.subscribeToList {
                mangasQueries.getIdSourceAndUrlByUrls(urls) { id, source, url -> id to PrivateEntry(source, url) }
            }
        }
        val mergedChildren = handler.subscribeToList {
            mergedQueries.selectMergeAndMangaIds { mergeId, mangaId -> mergeId to mangaId }
        }
        return combine(
            combine(matchingIds) { chunks ->
                chunks.flatMap { chunk -> chunk.filter { it.second in entries } }.mapTo(HashSet()) { it.first }
            },
            mergedChildren,
        ) { ids, children ->
            ids + children.filter { it.first in ids }.mapNotNull { it.second }
        }
    }

    companion object {
        private const val MAX_QUERY_ARGUMENTS = 500
    }
}
