package eu.kanade.tachiyomi.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import eu.kanade.presentation.home.HomeTabContent
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService
import eu.kanade.tachiyomi.data.connections.discord.DiscordScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.mood.MoodPickerScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.stats.ReadingGoalScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

data object HomeTab : Tab {
    @Suppress("unused")
    private fun readResolve(): Any = HomeTab

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current.key == key
            return TabOptions(
                index = 5u,
                title = stringResource(KMR.strings.label_home),
                icon = rememberVectorPainter(if (isSelected) Icons.Filled.Home else Icons.Outlined.Home),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        navigator.push(GlobalSearchScreen())
    }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val screenModel = rememberScreenModel { HomeTabScreenModel() }
        val state by screenModel.state.collectAsState()

        HomeTabContent(
            state = state,
            onClickSearch = { navigator.push(GlobalSearchScreen()) },
            onClickMood = { navigator.push(MoodPickerScreen()) },
            onClickContinue = { chapter ->
                context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
            },
            onClickManga = { navigator.push(MangaScreen(it)) },
            onClickHistory = { navigator.push(HistoryTab) },
            onClickUpdates = { navigator.push(UpdatesTab) },
            onClickReadNext = { navigator.push(ReadNextScreen()) },
            onClickGoal = { navigator.push(ReadingGoalScreen()) },
            onClickDiscover = { scope.launch { HomeScreen.openTab(HomeScreen.Tab.Browse()) } },
            onClickEdit = { navigator.push(EditHomeScreen()) },
            onUpdateLibrary = screenModel::updateLibrary,
        )

        LaunchedEffect(state.continueReading != null) {
            if (state.continueReading != null) {
                (context as? MainActivity)?.ready = true
            }
        }
        LaunchedEffect(Unit) {
            with(DiscordRPCService) {
                discordScope.launchIO { setScreen(context, DiscordScreen.APP) }
            }
        }
    }
}
