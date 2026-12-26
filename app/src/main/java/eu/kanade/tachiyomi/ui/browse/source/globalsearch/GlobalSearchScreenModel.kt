package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.library.duplicates.normalizeTitle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.seconds

class GlobalSearchScreenModel(
    initialQuery: String = "",
    initialExtensionFilter: String? = null,
    // KMK -->
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val getFavorites: GetFavorites = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
    // KMK <--
) : SearchScreenModel(State(searchQuery = initialQuery)) {

    // KMK -->
    /** Titles of the library that match what is typed, without waiting for the search to start. */
    private val _libraryResults = MutableStateFlow<ImmutableList<Manga>>(persistentListOf())
    val libraryResults: StateFlow<ImmutableList<Manga>> = _libraryResults.asStateFlow()

    /** Null when the results are shown by source. */
    private val _groups = MutableStateFlow<ImmutableList<SearchGroup>?>(persistentListOf())
    val groups: StateFlow<ImmutableList<SearchGroup>?> = _groups.asStateFlow()

    private val library: Deferred<List<Manga>> by lazy {
        screenModelScope.async(Dispatchers.IO) {
            try {
                getFavorites.await().also { titles ->
                    libraryCounts = titles.groupingBy { it.source }.eachCount()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                emptyList()
            }
        }
    }
    // KMK <--

    init {
        extensionFilter = initialExtensionFilter
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            if (extensionFilter != null) {
                // we're going to use custom extension filter instead
                setSourceFilter(SourceFilter.All)
            }
            // KMK -->
            if (extensionFilter == null) {
                screenModelScope.launch {
                    // The order of the sources depends on it
                    withTimeoutOrNull(1.seconds) { library.await() }
                    search()
                }
            } else {
                // KMK <--
                search()
            }
        }

        // KMK -->
        screenModelScope.launchIO {
            combine(
                flow { emit(LibrarySearch(library.await())) },
                privateLibrary.subscribeHiddenIds(),
                state.map { it.searchQuery.orEmpty() }.distinctUntilChanged(),
            ) { library, hiddenIds, query ->
                if (query.isBlank()) return@combine persistentListOf()
                library.find(query, limit = MAX_LIBRARY_RESULTS + hiddenIds.size)
                    .filterNot { it.id in hiddenIds }
                    .take(MAX_LIBRARY_RESULTS)
                    .toImmutableList()
            }
                .collect { _libraryResults.value = it }
        }
        screenModelScope.launchIO {
            val normalizedTitles = HashMap<String, String>()
            combine(
                state.map { it.items }.distinctUntilChanged(),
                sourcePreferences.globalSearchGrouped.changes(),
            ) { items, isGrouped -> items.takeIf { isGrouped } }
                .conflate()
                .collect { items ->
                    _groups.value = items?.let {
                        groupSearchResults(lastQuery.orEmpty(), it) { title ->
                            normalizedTitles.getOrPut(title) { normalizeTitle(title) }
                        }
                            .toImmutableList()
                    }
                }
        }

        shouldPinnedSourcesHidden()
        // KMK <--
    }

    // KMK -->
    fun setGrouped(isGrouped: Boolean) = sourcePreferences.globalSearchGrouped.set(isGrouped)
    // KMK <--

    override fun getEnabledSources(): List<Source> {
        return super.getEnabledSources()
            .filter {
                state.value.sourceFilter != SourceFilter.PinnedOnly || /* KMK --> */ it.isPinned /* KMK <-- */
            }
    }

    // KMK -->
    private companion object {
        private const val MAX_LIBRARY_RESULTS = 20
    }
    // KMK <--
}
