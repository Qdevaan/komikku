package eu.kanade.tachiyomi.ui.browse.source.health

import android.app.Application
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.domain.source.interactor.ToggleSource
import eu.kanade.tachiyomi.util.system.isOnline
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.manga.interactor.GetFavorites
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class SourceHealthScreenModel(
    private val getEnabledSources: GetEnabledSources = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val toggleSource: ToggleSource = Injekt.get(),
    private val getFavorites: GetFavorites = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
) : StateScreenModel<SourceHealthScreenModel.State>(State()) {

    private val checker = SourceHealthChecker(isOnline = { Injekt.get<Application>().isOnline() })
    private var checkJob: Job? = null

    init {
        screenModelScope.launchIO {
            // Pinned and recently used sources are listed twice
            val sources = getEnabledSources.subscribe().first()
                .filterNot { it.isLocal() || it.isStub }
                .distinctBy { it.id }
            mutableState.update { it.copy(isLoading = false, sources = sources) }
        }
        screenModelScope.launchIO {
            combine(
                state.map { if (it.isRunning) emptySet() else it.brokenSourceIds }.distinctUntilChanged(),
                privateLibrary.subscribeHiddenIds(),
                ::Pair,
            )
                .collectLatest { (sourceIds, hiddenIds) ->
                    val ids = if (sourceIds.isEmpty()) {
                        emptyList()
                    } else {
                        getFavorites.await().filter { it.source in sourceIds && it.id !in hiddenIds }.map { it.id }
                    }
                    mutableState.update { it.copy(titleIdsToMove = ids) }
                }
        }
    }

    fun start() {
        val sources = state.value.sources.filterNot { it.id in state.value.turnedOffIds }
        if (state.value.isRunning || sources.isEmpty()) return
        mutableState.update { it.copy(isRunning = true, isOffline = false, health = emptyMap()) }
        checkJob = screenModelScope.launchIO {
            val isFinished = checker.check(
                sources = sources,
                hasTitles = { sourceManager.getOrStub(it.id).getPopularManga(1).mangas.isNotEmpty() },
                onChange = { source, health ->
                    mutableState.update { it.copy(health = it.health + (source.id to health)) }
                },
            )
            mutableState.update { it.stopped().copy(isOffline = !isFinished) }
        }
    }

    fun stop() {
        checkJob?.cancel()
        mutableState.update { it.stopped() }
    }

    private fun State.stopped() = copy(
        isRunning = false,
        health = health.filterValues { it != SourceHealth.Checking },
    )

    fun turnOff(sources: List<Source>) {
        val ids = sources.map { it.id }
        toggleSource.await(ids, enable = false)
        mutableState.update { it.copy(turnedOffIds = it.turnedOffIds + ids) }
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val isRunning: Boolean = false,
        val isOffline: Boolean = false,
        val sources: List<Source> = emptyList(),
        val health: Map<Long, SourceHealth> = emptyMap(),
        val turnedOffIds: Set<Long> = emptySet(),
        /** Library entries from broken sources, turned off or not. */
        val titleIdsToMove: List<Long> = emptyList(),
    ) {
        val checkedCount = health.count { it.value != SourceHealth.Checking }
        val workingCount = health.count { it.value == SourceHealth.Working }

        val brokenSourceIds = health.filterValues { it is SourceHealth.Broken }.keys

        /** Sources that are blocked or slow may work later, so they aren't part of this. */
        val brokenSources = sources.filter { health[it.id] is SourceHealth.Broken && it.id !in turnedOffIds }

        /** Problems first. The order only changes when a check ends, so the list doesn't jump around. */
        val sortedSources = if (isRunning) sources else sources.sortedBy { health[it.id].sortOrder }

        private val SourceHealth?.sortOrder
            get() = when (this) {
                is SourceHealth.Broken -> 0
                SourceHealth.Empty -> 1
                SourceHealth.TimedOut -> 2
                SourceHealth.Blocked -> 3
                SourceHealth.Checking, SourceHealth.Waiting, null -> 4
                SourceHealth.Working -> 5
            }
    }
}
