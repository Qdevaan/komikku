package eu.kanade.presentation.more.settings.topic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.PreferenceItem
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.launch
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

/** Everything that isn't the way a new installation has it. */
class ChangedSettingsScreen : Screen() {

    @Composable
    override fun Content() {
        val scope = rememberCoroutineScope()
        val layout = rememberSettingsLayout()
        val entries = getSettingEntries(layout, SettingsSource.entries)
        // Those that are reset stay in the list, so the others don't move under the finger
        val changedIds = remember {
            entries.filter { it.item.enabled && it.item.isChanged }.mapTo(mutableSetOf()) { it.id }
        }
        val changed = entries.filter { it.id in changedIds }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.settings_changed),
                    navigateUp = getNavigateUp(),
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            if (changed.isEmpty()) {
                EmptyScreen(stringResource(KMR.strings.settings_changed_none))
                return@Scaffold
            }
            ScrollbarLazyColumn(contentPadding = contentPadding) {
                changed.groupBy { it.topic to it.source.takeIf { source -> source.home == null } }
                    .forEach { (place, settings) ->
                        val (topic, source) = place
                        item(key = "header-${topic ?: source}") {
                            PreferenceGroupHeader(
                                title = stringResource(topic?.titleRes ?: settings.first().source.screen.getTitleRes()),
                            )
                        }
                        items(settings, key = { it.id }) { entry ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.weight(1f)) {
                                    PreferenceItem(item = entry.item, highlightKey = null)
                                }
                                IconButton(onClick = { scope.launch { entry.item.reset() } }) {
                                    Icon(
                                        imageVector = Icons.Outlined.RestartAlt,
                                        contentDescription = stringResource(KMR.strings.setting_reset),
                                    )
                                }
                            }
                        }
                    }
            }
        }
    }
}
