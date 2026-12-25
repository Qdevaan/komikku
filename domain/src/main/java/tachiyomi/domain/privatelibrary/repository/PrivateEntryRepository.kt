package tachiyomi.domain.privatelibrary.repository

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.privatelibrary.model.PrivateEntry

interface PrivateEntryRepository {

    /**
     * Database ids of [entries], plus the ids of the entries merged into them. Reading a merged entry saves the
     * history and downloads under its children, so those have to be private too.
     */
    fun subscribeMangaIds(entries: Set<PrivateEntry>): Flow<Set<Long>>
}
