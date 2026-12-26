package eu.kanade.tachiyomi.ui.more

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.more.YouLink
import eu.kanade.presentation.more.YouScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.browse.ManageSourcesScreen
import eu.kanade.tachiyomi.ui.category.CategoryScreen
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.ReadNextScreen
import eu.kanade.tachiyomi.ui.libraryUpdateError.LibraryUpdateErrorScreen
import eu.kanade.tachiyomi.ui.pagemarks.PageMarksScreen
import eu.kanade.tachiyomi.ui.savedpages.SavedPagesScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.stats.ReadingGoalScreen
import eu.kanade.tachiyomi.ui.stats.RecapScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import exh.pref.DelegateSourcePreferences
import exh.source.ExhPreferences
import exh.ui.batchadd.BatchAddScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

data object MoreTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = MoreTab

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            return TabOptions(
                index = 4u,
                // KMK -->
                title = stringResource(KMR.strings.label_you),
                icon = rememberVectorPainter(if (isSelected) Icons.Filled.Person else Icons.Outlined.Person),
                // KMK <--
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(SettingsScreen())
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { MoreScreenModel() }
        val downloadQueueState by screenModel.downloadQueueState.collectAsState()
        // KMK -->
        val extensionUpdates by remember { Injekt.get<SourcePreferences>().extensionUpdatesCount }.collectAsState()
        val showBatchAdd = remember {
            Injekt.get<ExhPreferences>().isHentaiEnabled.get() ||
                Injekt.get<DelegateSourcePreferences>().delegateSources.get()
        }
        YouScreen(
            downloadedOnly = screenModel.downloadedOnly,
            onDownloadedOnlyChange = { screenModel.downloadedOnly = it },
            incognitoMode = screenModel.incognitoMode,
            onIncognitoModeChange = { screenModel.incognitoMode = it },
            pendingDownloads = when (val state = downloadQueueState) {
                DownloadQueueState.Stopped -> 0
                is DownloadQueueState.Paused -> state.pending
                is DownloadQueueState.Downloading -> state.pending
            },
            isDownloadPaused = downloadQueueState is DownloadQueueState.Paused,
            extensionUpdates = extensionUpdates,
            showBatchAdd = showBatchAdd,
            onOpen = { link ->
                navigator.push(
                    when (link) {
                        YouLink.GOAL -> ReadingGoalScreen()
                        YouLink.HISTORY -> HistoryTab
                        YouLink.UPDATES -> UpdatesTab
                        YouLink.DOWNLOADS -> DownloadQueueScreen
                        YouLink.READ_NEXT -> ReadNextScreen()
                        YouLink.PAGE_MARKS -> PageMarksScreen()
                        YouLink.SAVED_PAGES -> SavedPagesScreen()
                        YouLink.RECAP -> RecapScreen()
                        YouLink.CATEGORIES -> CategoryScreen()
                        YouLink.SOURCES -> ManageSourcesScreen()
                        YouLink.STORAGE -> SettingsScreen(SettingsScreen.Destination.DataAndStorage)
                        YouLink.UPDATE_ERRORS -> LibraryUpdateErrorScreen()
                        YouLink.BATCH_ADD -> BatchAddScreen()
                        YouLink.SETTINGS -> SettingsScreen()
                        YouLink.ABOUT -> SettingsScreen(SettingsScreen.Destination.About)
                    },
                )
            },
        )
        // KMK <--

        // AM (DISCORD) -->
        LaunchedEffect(Unit) {
            with(DiscordRPCService) {
                discordScope.launchIO { setScreen(context, DiscordScreen.MORE) }
            }
        }
        // <-- AM (DISCORD)
    }
}

private class MoreScreenModel(
    private val downloadManager: DownloadManager = Injekt.get(),
    preferences: BasePreferences = Injekt.get(),
) : ScreenModel {

    var downloadedOnly by preferences.downloadedOnly.asState(screenModelScope)
    var incognitoMode by preferences.incognitoMode.asState(screenModelScope)

    private var _downloadQueueState: MutableStateFlow<DownloadQueueState> = MutableStateFlow(DownloadQueueState.Stopped)
    val downloadQueueState: StateFlow<DownloadQueueState> = _downloadQueueState.asStateFlow()

    init {
        // Handle running/paused status change and queue progress updating
        screenModelScope.launchIO {
            combine(
                downloadManager.isDownloaderRunning,
                downloadManager.queueState,
            ) { isRunning, downloadQueue -> Pair(isRunning, downloadQueue.size) }
                .collectLatest { (isDownloading, downloadQueueSize) ->
                    val pendingDownloadExists = downloadQueueSize != 0
                    _downloadQueueState.value = when {
                        !pendingDownloadExists -> DownloadQueueState.Stopped
                        !isDownloading -> DownloadQueueState.Paused(downloadQueueSize)
                        else -> DownloadQueueState.Downloading(downloadQueueSize)
                    }
                }
        }
    }
}

sealed interface DownloadQueueState {
    data object Stopped : DownloadQueueState
    data class Paused(val pending: Int) : DownloadQueueState
    data class Downloading(val pending: Int) : DownloadQueueState
}
