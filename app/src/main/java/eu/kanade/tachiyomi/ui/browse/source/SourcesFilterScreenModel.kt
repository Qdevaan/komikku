package eu.kanade.tachiyomi.ui.browse.source

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.interactor.GetLanguagesWithSources
import eu.kanade.domain.source.interactor.ToggleLanguage
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.domain.source.model.SourceGroup
import eu.kanade.domain.source.model.buildSourceGroups
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import exh.source.eHentaiSourceIds
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.source.model.Source
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.SortedMap

class SourcesFilterScreenModel(
    private val preferences: SourcePreferences = Injekt.get(),
    private val getLanguagesWithSources: GetLanguagesWithSources = Injekt.get(),
    private val toggleSource: ToggleSource = Injekt.get(),
    private val toggleLanguage: ToggleLanguage = Injekt.get(),
    // KMK -->
    private val extensionManager: ExtensionManager = Injekt.get(),
    // KMK <--
) : StateScreenModel<SourcesFilterScreenModel.State>(State.Loading) {

    init {
        screenModelScope.launch {
            combine(
                getLanguagesWithSources.subscribe(),
                preferences.enabledLanguages.changes(),
                preferences.disabledSources.changes(),
            ) { a, b, c -> Triple(a, b, c) }
                // KMK -->
                .combine(getGroupInputsFlow()) { (languagesWithSources, enabledLanguages, disabledSources), inputs ->
                    State.Success(
                        items = languagesWithSources,
                        enabledLanguages = enabledLanguages,
                        disabledSources = disabledSources,
                        groups = buildSourceGroups(
                            sourceIds = languagesWithSources.values.flatten().mapTo(HashSet()) { it.id },
                            nsfwSourceIds = inputs.nsfwSourceIds,
                            sourcesInCategories = inputs.sourcesInCategories,
                            disabledSources = disabledSources,
                            excludeNsfw = inputs.excludeNsfw,
                        ),
                    )
                }
                // KMK <--
                .catch { throwable ->
                    mutableState.update {
                        State.Error(
                            throwable = throwable,
                        )
                    }
                }
                // KMK -->
                .collectLatest { newState ->
                    mutableState.update { newState }
                }
            // KMK <--
        }
    }

    fun toggleSource(source: Source) {
        toggleSource.await(source)
    }

    fun toggleLanguage(language: String) {
        toggleLanguage.await(language)
    }

    // SY -->
    fun toggleSources(enable: Boolean, sources: List<Source>) {
        toggleSource.await(sources.map { it.id }, enable)
    }
    // SY <--

    // KMK -->
    private fun getGroupInputsFlow() = combine(
        extensionManager.installedExtensionsFlow,
        preferences.sourcesTabSourcesInCategories.changes(),
        preferences.excludeNsfwSources.changes(),
    ) { extensions, sourcesInCategories, excludeNsfw ->
        GroupInputs(
            nsfwSourceIds = extensions
                .filter { it.isNsfw }
                .flatMapTo(HashSet(eHentaiSourceIds)) { extension -> extension.sources.map { it.id } },
            sourcesInCategories = sourcesInCategories,
            excludeNsfw = excludeNsfw,
        )
    }

    private data class GroupInputs(
        val nsfwSourceIds: Set<Long>,
        val sourcesInCategories: Set<String>,
        val excludeNsfw: Boolean,
    )

    fun toggleGroup(group: SourceGroup, include: Boolean) {
        if (group.type == SourceGroup.Type.Nsfw) preferences.excludeNsfwSources.set(!include)
        toggleSource.await(group.sourceIds, include)
    }

    fun toggleAllLanguages(enable: Boolean) {
        val languages = (state.value as? State.Success)?.items?.keys.orEmpty()
        preferences.enabledLanguages.getAndSet { if (enable) it + languages else it - languages }
    }
    // KMK <--

    sealed interface State {

        @Immutable
        data object Loading : State

        @Immutable
        data class Error(
            val throwable: Throwable,
        ) : State

        @Immutable
        data class Success(
            val items: SortedMap<String, List<Source>>,
            val enabledLanguages: Set<String>,
            val disabledSources: Set<String>,
            // KMK -->
            val groups: List<SourceGroup> = emptyList(),
            // KMK <--
        ) : State {

            val isEmpty: Boolean
                get() = items.isEmpty()
        }
    }
}
