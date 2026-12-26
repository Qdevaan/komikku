package eu.kanade.presentation.more.settings.topic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.GroupedItem
import eu.kanade.presentation.more.settings.PreferenceItem
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.powerManager
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * The main page of the settings.
 *
 * @param shown The page next to it on a tablet.
 */
@Composable
internal fun SettingsHome(
    shown: Screen?,
    containerColor: Color,
    navigateUp: () -> Unit,
    onOpen: (Screen) -> Unit,
) {
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val showAll by uiPreferences.showAllSettings.collectAsState()
    val pinned = getPinnedSettings()
    val ignoredIssues by uiPreferences.ignoredSetupIssues.collectAsState()
    val issues = getSetupState()?.findIssues(ignoredIssues).orEmpty()

    Scaffold(
        topBar = { scrollBehavior ->
            Column {
                AppBar(
                    title = stringResource(MR.strings.label_settings),
                    navigateUp = navigateUp,
                    scrollBehavior = scrollBehavior,
                )
                SearchButton(onClick = { onOpen(SettingsFinderScreen()) })
            }
        },
        containerColor = containerColor,
    ) { contentPadding ->
        SettingActions(pinned) {
            ScrollbarLazyColumn(contentPadding = contentPadding) {
                item(key = "amount") {
                    AmountSwitch(showAll = showAll, onChange = uiPreferences.showAllSettings::set)
                }
                items(issues, key = { "issue-${it.name}" }) { issue ->
                    SetupIssueItem(
                        issue = issue,
                        onClick = { onOpen(SettingsTopicScreen(issue.topic)) },
                        onIgnore = { uiPreferences.ignoredSetupIssues.set(ignoredIssues + issue.name) },
                    )
                }
                if (issues.isNotEmpty()) {
                    item(key = "issues-end") {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                if (pinned.isNotEmpty()) {
                    item(key = "pinned") {
                        PreferenceGroupHeader(title = stringResource(KMR.strings.settings_pinned))
                    }
                    items(pinned, key = { "pinned-${it.id}" }) { entry ->
                        GroupedItem(
                            isFirst = entry == pinned.first(),
                            isLast = entry == pinned.last(),
                            isShown = entry.item.enabled,
                        ) {
                            PreferenceItem(item = entry.item, highlightKey = null)
                        }
                    }
                    item(key = "pinned-end") {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
                val topics = SettingsTopic.entries.filter { it.parent == null }
                items(topics, key = { it.name }) { topic ->
                    val shownTopic = (shown as? SettingsTopicScreen)?.topic
                    HomeItem(
                        isFirst = topic == topics.first(),
                        isLast = topic == topics.last(),
                        title = stringResource(topic.titleRes),
                        subtitle = getTopicSummary(topic),
                        icon = topic.icon,
                        isShown = shownTopic != null && (shownTopic.parent ?: shownTopic) == topic,
                        onClick = { onOpen(SettingsTopicScreen(topic)) },
                    )
                }
                item(key = "divider") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
                item(key = "presets") {
                    HomeItem(
                        isFirst = true,
                        title = stringResource(KMR.strings.presets),
                        subtitle = stringResource(KMR.strings.presets_summary),
                        icon = Icons.Outlined.Tune,
                        isShown = shown is PresetsScreen,
                        onClick = { onOpen(PresetsScreen()) },
                    )
                }
                item(key = "changed") {
                    HomeItem(
                        title = stringResource(KMR.strings.settings_changed),
                        subtitle = stringResource(KMR.strings.settings_changed_summary),
                        icon = Icons.Outlined.EditNote,
                        isShown = shown is ChangedSettingsScreen,
                        onClick = { onOpen(ChangedSettingsScreen()) },
                    )
                }
                item(key = "about") {
                    HomeItem(
                        isLast = true,
                        title = stringResource(MR.strings.pref_category_about),
                        subtitle = "${stringResource(MR.strings.app_name)} " +
                            AboutScreen.getVersionName(withBuildDate = false),
                        icon = Icons.Outlined.Info,
                        isShown = shown is AboutScreen,
                        onClick = { onOpen(AboutScreen()) },
                    )
                }
            }
        }
    }
}

@Composable
private fun getPinnedSettings(): List<SettingEntry> {
    val ids by remember { Injekt.get<UiPreferences>().pinnedSettings }.collectAsState()
    val layout = rememberSettingsLayout()
    val sources = remember(ids) {
        SettingsSource.entries.filter { source -> ids.any { it.startsWith("${source.name}|") } }
    }
    val entries = getSettingEntries(layout, sources).associateBy { it.id }
    return ids.mapNotNull(entries::get)
}

@Composable
private fun SearchButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            Text(
                text = stringResource(MR.strings.action_search_settings),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AmountSwitch(showAll: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        SegmentedButton(
            selected = !showAll,
            onClick = { onChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
        ) {
            Text(text = stringResource(KMR.strings.settings_simple))
        }
        SegmentedButton(
            selected = showAll,
            onClick = { onChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
        ) {
            Text(text = stringResource(KMR.strings.settings_all))
        }
    }
}

@Composable
private fun HomeItem(
    title: String,
    subtitle: String,
    icon: Any,
    isShown: Boolean,
    onClick: () -> Unit,
    isFirst: Boolean = false,
    isLast: Boolean = false,
) {
    GroupedItem(isFirst = isFirst, isLast = isLast) {
        TextPreferenceWidget(
            modifier = if (isShown) {
                Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
            } else {
                Modifier
            },
            title = title,
            subtitle = subtitle,
            icon = icon,
            onPreferenceClick = onClick,
        )
    }
}

@Composable
private fun SetupIssueItem(issue: SetupIssue, onClick: () -> Unit, onIgnore: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Outlined.ErrorOutline, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = stringResource(issue.titleRes), style = MaterialTheme.typography.titleSmall)
                Text(text = stringResource(issue.summaryRes), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onIgnore) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(KMR.strings.setup_ignore),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Null until it's known. */
@Composable
private fun getSetupState(): SetupState? {
    val context = LocalContext.current
    val backupPreferences = remember { Injekt.get<BackupPreferences>() }
    val storageLocation by remember { Injekt.get<StoragePreferences>().baseStorageDirectory }.collectAsState()
    val backupInterval by backupPreferences.backupInterval.collectAsState()
    val backupKey by backupPreferences.backupKey.collectAsState()
    val updateInterval by remember { Injekt.get<LibraryPreferences>().autoUpdateInterval }.collectAsState()

    // The user may come back from the settings of Android
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }

    val state by produceState<SetupState?>(null, resumes, storageLocation, backupInterval, backupKey, updateInterval) {
        value = withIOContext {
            SetupState(
                hasStorageLocation = StorageManager.directoryAccessible(context, storageLocation),
                freeSpace = DiskUtil.getAvailableStorageSpace(context.filesDir),
                backsUpAutomatically = backupInterval > 0,
                encryptsBackups = backupKey.isNotEmpty(),
                canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                hasBatteryLimits = !context.powerManager.isIgnoringBatteryOptimizations(context.packageName),
                updatesInBackground = backupInterval > 0 || updateInterval > 0,
            )
        }
    }
    return state
}
