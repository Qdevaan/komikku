package eu.kanade.tachiyomi.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastForEach
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.core.preference.asState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.FloatingNavigationBar
import eu.kanade.presentation.components.FloatingNavigationBarItem
import eu.kanade.presentation.components.floatingNavigationBarInsets
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.browse.ManageSourcesScreen
import eu.kanade.tachiyomi.ui.browse.feed.FeedHomeTab
import eu.kanade.tachiyomi.ui.download.DownloadQueueScreen
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.libraryUpdateError.LibraryUpdateErrorScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import soup.compose.material.motion.animation.materialFadeThroughIn
import soup.compose.material.motion.animation.materialFadeThroughOut
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.NavigationRail
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.util.LocalFloatingBarInsets
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object HomeScreen : Screen() {
    @Suppress("unused")
    private fun readResolve(): Any = HomeScreen

    private val librarySearchEvent = Channel<String>()
    private val openTabEvent = Channel<Tab>()
    private val showBottomNavEvent = Channel<Boolean>()

    @Suppress("ConstPropertyName")
    private const val TabFadeDuration = 200

    @Suppress("ConstPropertyName")
    private const val TabNavigatorKey = "HomeTabs"

    // KMK -->
    private val TABS = listOf(
        HomeTab,
        LibraryTab,
        FeedHomeTab,
        BrowseTab,
        MoreTab,
    )
    // KMK <--

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        // KMK -->
        val hideFeedTab by remember { Injekt.get<UiPreferences>().hideFeedTab }.collectAsState()
        val tabs = if (hideFeedTab) TABS - FeedHomeTab else TABS
        val firstTab = tabs.first()
        val isTablet = isTabletUi()
        val bottomNavVisible by produceState(initialValue = true) {
            showBottomNavEvent.receiveAsFlow().collectLatest { value = it }
        }
        val hideOnScroll = remember { HideOnScroll() }
        // KMK <--

        // SY -->
        val scope = rememberCoroutineScope()
        val alwaysShowLabel by remember {
            Injekt.get<UiPreferences>().bottomBarLabels.asState(scope)
        }
        // SY <--

        TabNavigator(
            tab = /* KMK --> */ firstTab, /* KMK <-- */
            key = TabNavigatorKey,
        ) { tabNavigator ->
            // Provide usable navigator to content screen
            CompositionLocalProvider(LocalNavigator provides navigator) {
                Scaffold(
                    startBar = {
                        if (/* KMK --> */ isTablet /* KMK <-- */) {
                            NavigationRail {
                                /* KMK --> */ tabs /* KMK <-- */
                                    // SY -->
                                    .fastFilter { it.isEnabled() }
                                    // SY <--
                                    .fastForEach {
                                        NavigationRailItem(it/* SY --> */, alwaysShowLabel/* SY <-- */)
                                    }
                            }
                        }
                    },
                    // KMK: The bottom bar floats over the content
                    contentWindowInsets = WindowInsets(0),
                ) { contentPadding ->
                    Box(
                        modifier = Modifier
                            .padding(contentPadding)
                            .consumeWindowInsets(contentPadding)
                            // KMK -->
                            .nestedScroll(hideOnScroll),
                        // KMK <--
                    ) {
                        AnimatedContent(
                            targetState = tabNavigator.current,
                            transitionSpec = {
                                materialFadeThroughIn(initialScale = 1f, durationMillis = TabFadeDuration) togetherWith
                                    materialFadeThroughOut(durationMillis = TabFadeDuration)
                            },
                            label = "tabContent",
                            contentKey = { it.key },
                        ) {
                            tabNavigator.saveableState(key = "currentTab", it) {
                                // KMK -->
                                CompositionLocalProvider(
                                    LocalFloatingBarInsets provides if (!isTablet && bottomNavVisible) {
                                        floatingNavigationBarInsets()
                                    } else {
                                        WindowInsets(0)
                                    },
                                ) {
                                    // KMK <--
                                    it.Content()
                                    // KMK -->
                                }
                                // KMK <--
                            }
                        }
                        // KMK -->
                        if (!isTablet) {
                            FloatingTabs(
                                tabs = tabs,
                                showLabels = alwaysShowLabel,
                                isVisible = bottomNavVisible,
                                isScrolledAway = { hideOnScroll.isHidden },
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                        // KMK <--
                    }
                }
            }

            val goToLibraryTab = { tabNavigator.current = LibraryTab }

            // KMK -->
            LaunchedEffect(tabNavigator.current) { hideOnScroll.isHidden = false }

            LaunchedEffect(tabs) {
                // The feed was hidden in the settings
                if (tabNavigator.current !in tabs) tabNavigator.current = firstTab
            }

            BackHandler(enabled = tabNavigator.current != firstTab) { tabNavigator.current = firstTab }
            // KMK <--

            LaunchedEffect(Unit) {
                launch {
                    librarySearchEvent.receiveAsFlow().collectLatest {
                        goToLibraryTab()
                        LibraryTab.search(it)
                    }
                }
                launch {
                    openTabEvent.receiveAsFlow().collectLatest {
                        // KMK -->
                        // These don't have a tab
                        val screen = when {
                            it is Tab.Updates -> UpdatesTab
                            it is Tab.History -> HistoryTab
                            it is Tab.Browse && it.toExtensions -> ManageSourcesScreen()
                            else -> null
                        }
                        if (screen != null) {
                            navigator.push(screen)
                            return@collectLatest
                        }
                        // KMK <--
                        tabNavigator.current = when (it) {
                            is Tab.Library -> LibraryTab
                            Tab.Updates -> UpdatesTab
                            Tab.History -> HistoryTab
                            is Tab.Browse -> /* KMK --> */ BrowseTab /* KMK <-- */
                            is Tab.More -> MoreTab
                        }

                        if (it is Tab.Library && it.mangaIdToOpen != null) {
                            navigator.push(MangaScreen(it.mangaIdToOpen))
                        }
                        if (it is Tab.More) {
                            if (it.toDownloads) {
                                navigator.push(DownloadQueueScreen)
                                // KMK -->
                            } else if (it.toLibraryUpdateErrors) {
                                navigator.push(LibraryUpdateErrorScreen())
                            } else if (it.toMangadexSettings) {
                                navigator.push(SettingsScreen(SettingsScreen.Destination.Mangadex))
                                // KMK <--
                            }
                        }
                    }
                }
            }
        }
    }

    // KMK -->
    @Composable
    private fun FloatingTabs(
        tabs: List<eu.kanade.presentation.util.Tab>,
        showLabels: Boolean,
        isVisible: Boolean,
        isScrolledAway: () -> Boolean,
        modifier: Modifier = Modifier,
    ) {
        // Only moved, because making it again each time would slow down the scrolling
        val scrolledAway by animateFloatAsState(if (isScrolledAway()) 1f else 0f, label = "scrolledAway")
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        AnimatedVisibility(
            visible = isVisible,
            modifier = modifier.graphicsLayer { translationY = scrolledAway * size.height },
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            FloatingNavigationBar(
                selectedIndex = tabs.indexOfFirst { it::class == tabNavigator.current::class },
                count = tabs.size,
            ) {
                tabs.fastForEach { tab ->
                    val selected = tabNavigator.current::class == tab::class
                    FloatingNavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                tabNavigator.current = tab
                            } else {
                                scope.launch { tab.onReselect(navigator) }
                            }
                        },
                        icon = { NavigationIconItem(tab) },
                        label = tab.options.title,
                        showLabel = showLabels,
                    )
                }
            }
        }
    }

    /** Makes room for the covers while going down a list. */
    private class HideOnScroll : NestedScrollConnection {
        var isHidden by mutableStateOf(false)

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y < -THRESHOLD) isHidden = true
            if (consumed.y > THRESHOLD || available.y > 0) isHidden = false
            return Offset.Zero
        }

        private companion object {
            const val THRESHOLD = 6f
        }
    }
    // KMK <--

    @Composable
    fun NavigationRailItem(
        tab: eu.kanade.presentation.util.Tab,
        // SY -->
        alwaysShowLabel: Boolean,
        // SY <--
    ) {
        val tabNavigator = LocalTabNavigator.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val selected = tabNavigator.current::class == tab::class
        NavigationRailItem(
            selected = selected,
            onClick = {
                if (!selected) {
                    tabNavigator.current = tab
                } else {
                    scope.launch { tab.onReselect(navigator) }
                }
            },
            icon = { NavigationIconItem(tab) },
            label = {
                Text(
                    text = tab.options.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            alwaysShowLabel = /* SY --> */alwaysShowLabel, /* SY <-- */
        )
    }

    @Composable
    private fun NavigationIconItem(tab: eu.kanade.presentation.util.Tab) {
        BadgedBox(
            badge = {
                when {
                    tab is UpdatesTab -> {
                        val count by produceState(initialValue = 0) {
                            val pref = Injekt.get<LibraryPreferences>()
                            combine(
                                pref.newShowUpdatesCount.changes(),
                                pref.newUpdatesCount.changes(),
                            ) { show, count -> if (show) count else 0 }
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.notification_chapters_generic,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                    /* KMK --> */ MoreTab /* KMK <-- */::class.isInstance(tab) -> {
                        val count by produceState(initialValue = 0) {
                            Injekt.get<SourcePreferences>().extensionUpdatesCount.changes()
                                .collectLatest { value = it }
                        }
                        if (count > 0) {
                            Badge {
                                val desc = pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    count = count,
                                    count,
                                )
                                Text(
                                    text = count.toString(),
                                    modifier = Modifier.semantics { contentDescription = desc },
                                )
                            }
                        }
                    }
                }
            },
        ) {
            Icon(
                painter = tab.options.icon!!,
                contentDescription = tab.options.title,
            )
        }
    }

    suspend fun search(query: String) {
        librarySearchEvent.send(query)
    }

    suspend fun openTab(tab: Tab) {
        openTabEvent.send(tab)
    }

    suspend fun showBottomNav(show: Boolean) {
        showBottomNavEvent.send(show)
    }

    sealed interface Tab {
        data class Library(val mangaIdToOpen: Long? = null) : Tab
        data object Updates : Tab
        data object History : Tab
        data class Browse(val toExtensions: Boolean = false) : Tab
        data class More(
            val toDownloads: Boolean,
            // KMK -->
            val toLibraryUpdateErrors: Boolean = false,
            val toMangadexSettings: Boolean = false,
            // KMK <--
        ) : Tab
    }
}
