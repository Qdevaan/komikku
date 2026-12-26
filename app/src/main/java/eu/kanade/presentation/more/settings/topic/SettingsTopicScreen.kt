package eu.kanade.presentation.more.settings.topic

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceScreen
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.util.Screen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** One page of the settings. */
class SettingsTopicScreen(val topic: SettingsTopic) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val layout = rememberSettingsLayout()
        val sources = remember(layout) { layout.placement.sourcesOf(topic) }
        val entries = getSettingEntries(layout, sources).filter { it.topic == topic }

        val showAll by remember { Injekt.get<UiPreferences>().showAllSettings }.collectAsState()
        // Someone who comes from the search has to see what they looked for
        val searchedFor = remember { SearchableSettings.highlightKey }
        var showAllHere by rememberSaveable {
            mutableStateOf(entries.any { it.isExpert && it.item.title == searchedFor })
        }
        val shown = if (showAll || showAllHere) entries else entries.filterNot { it.isExpert }
        val hiddenCount = entries.count { it.item.enabled } - shown.count { it.item.enabled }

        val children = SettingsTopic.entries.filter {
            it.parent == topic && (showAll || showAllHere || !it.isExpert)
        }
        val hiddenChildren = SettingsTopic.entries.count { it.parent == topic } - children.size

        val items = buildList {
            children.forEach { child ->
                add(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(child.titleRes),
                        subtitle = getTopicSummary(child),
                        onClick = { navigator.push(SettingsTopicScreen(child)) },
                    ),
                )
            }
            addAll(shown.toPreferences())
            val hidden = hiddenCount + hiddenChildren
            if (hidden > 0) {
                add(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(KMR.strings.settings_show_more, hidden),
                        subtitle = stringResource(KMR.strings.settings_show_more_summary),
                        onClick = { showAllHere = true },
                    ),
                )
            }
        }

        var showReset by remember { mutableStateOf(false) }
        if (showReset) {
            ResetPageDialog(entries, onDismissRequest = { showReset = false })
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(topic.titleRes),
                    navigateUp = getNavigateUp(),
                    actions = {
                        // The links to the guides
                        sources.filter { it.home == topic }.forEach { source ->
                            with(source.screen) { AppBarAction() }
                        }
                        if (entries.isNotEmpty()) {
                            AppBarActions(
                                persistentListOf(
                                    AppBar.OverflowAction(
                                        title = stringResource(KMR.strings.settings_reset_page),
                                        onClick = { showReset = true },
                                    ),
                                ),
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            SettingActions(entries) {
                PreferenceScreen(items = items, contentPadding = contentPadding)
            }
        }
    }
}

@Composable
private fun ResetPageDialog(entries: List<SettingEntry>, onDismissRequest: () -> Unit) {
    val scope = rememberCoroutineScope()
    // Addresses and user names that were typed in are kept
    val changed = entries.filter { it.item.isChanged && it.item !is Preference.PreferenceItem.EditTextPreference }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.settings_reset_page)) },
        text = {
            Text(
                text = if (changed.isEmpty()) {
                    stringResource(KMR.strings.settings_reset_page_nothing)
                } else {
                    stringResource(KMR.strings.settings_reset_page_info) + "\n\n" +
                        changed.joinToString("\n") { it.item.title }
                },
            )
        },
        confirmButton = {
            if (changed.isNotEmpty()) {
                TextButton(
                    onClick = {
                        scope.launch {
                            changed.forEach { it.item.reset() }
                            onDismissRequest()
                        }
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_reset))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
