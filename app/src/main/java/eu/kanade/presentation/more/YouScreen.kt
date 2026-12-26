package eu.kanade.presentation.more

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.LinkTile
import eu.kanade.presentation.components.TileRow
import eu.kanade.presentation.more.stats.rememberReadingGoalProgress
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What [YouScreen] can open. */
enum class YouLink {
    GOAL,
    HISTORY,
    UPDATES,
    DOWNLOADS,
    READ_NEXT,
    PAGE_MARKS,
    SAVED_PAGES,
    RECAP,
    CATEGORIES,
    SOURCES,
    STORAGE,
    UPDATE_ERRORS,
    BATCH_ADD,
    SETTINGS,
    ABOUT,
}

/**
 * @param pendingDownloads How many chapters are waiting to be downloaded.
 * @param showBatchAdd Whether one of the sources that it's for is used.
 */
@Composable
fun YouScreen(
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    pendingDownloads: Int,
    isDownloadPaused: Boolean,
    extensionUpdates: Int,
    showBatchAdd: Boolean,
    onOpen: (YouLink) -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(KMR.strings.label_you),
                actions = {
                    AppBarActions(
                        persistentListOf(
                            AppBar.Action(
                                title = stringResource(MR.strings.label_settings),
                                icon = Icons.Outlined.Settings,
                                onClick = { onOpen(YouLink.SETTINGS) },
                            ),
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        ScrollbarLazyColumn(contentPadding = contentPadding) {
            item(key = "goal") {
                GoalCard(onClick = { onOpen(YouLink.GOAL) })
            }
            item(key = "switches") {
                TileRow {
                    SwitchTile(
                        title = stringResource(MR.strings.pref_incognito_mode),
                        summary = stringResource(MR.strings.pref_incognito_mode_summary),
                        icon = Icons.Outlined.VisibilityOff,
                        checked = incognitoMode,
                        onCheckedChange = onIncognitoModeChange,
                    )
                    SwitchTile(
                        title = stringResource(MR.strings.label_downloaded_only),
                        summary = stringResource(KMR.strings.you_downloaded_only_summary),
                        icon = Icons.Outlined.CloudOff,
                        checked = downloadedOnly,
                        onCheckedChange = onDownloadedOnlyChange,
                    )
                }
            }
            item(key = "reading-header") { Header(stringResource(KMR.strings.you_reading)) }
            item(key = "reading-1") {
                TileRow {
                    LinkTile(
                        title = stringResource(MR.strings.label_recent_manga),
                        icon = Icons.Outlined.History,
                        onClick = { onOpen(YouLink.HISTORY) },
                    )
                    LinkTile(
                        title = stringResource(MR.strings.label_recent_updates),
                        icon = Icons.Outlined.NewReleases,
                        onClick = { onOpen(YouLink.UPDATES) },
                    )
                    LinkTile(
                        title = stringResource(KMR.strings.label_recap),
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { onOpen(YouLink.RECAP) },
                    )
                }
            }
            item(key = "reading-2") {
                TileRow {
                    LinkTile(
                        title = stringResource(KMR.strings.label_read_next),
                        icon = Icons.Outlined.BookmarkAdd,
                        onClick = { onOpen(YouLink.READ_NEXT) },
                    )
                    LinkTile(
                        title = stringResource(KMR.strings.label_page_marks),
                        icon = Icons.Outlined.Bookmarks,
                        onClick = { onOpen(YouLink.PAGE_MARKS) },
                    )
                    LinkTile(
                        title = stringResource(KMR.strings.label_saved_pages),
                        icon = Icons.Outlined.PhotoLibrary,
                        onClick = { onOpen(YouLink.SAVED_PAGES) },
                    )
                }
            }
            item(key = "manage-header") { Header(stringResource(KMR.strings.you_manage)) }
            item(key = "manage") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaterialTheme.padding.medium)
                        .padding(bottom = MaterialTheme.padding.medium),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(modifier = Modifier.padding(vertical = MaterialTheme.padding.small)) {
                        LinkRow(
                            title = stringResource(MR.strings.label_download_queue),
                            summary = when {
                                pendingDownloads == 0 -> null
                                isDownloadPaused -> stringResource(MR.strings.paused)
                                else -> pluralStringResource(
                                    MR.plurals.download_queue_summary,
                                    pendingDownloads,
                                    pendingDownloads,
                                )
                            },
                            icon = Icons.Outlined.GetApp,
                            onClick = { onOpen(YouLink.DOWNLOADS) },
                        )
                        LinkRow(
                            title = stringResource(KMR.strings.label_manage_sources),
                            summary = if (extensionUpdates > 0) {
                                pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    extensionUpdates,
                                    extensionUpdates,
                                )
                            } else {
                                stringResource(KMR.strings.label_manage_sources_summary)
                            },
                            icon = Icons.Outlined.Extension,
                            onClick = { onOpen(YouLink.SOURCES) },
                        )
                        LinkRow(
                            title = stringResource(MR.strings.categories),
                            icon = Icons.AutoMirrored.Outlined.Label,
                            onClick = { onOpen(YouLink.CATEGORIES) },
                        )
                        if (showBatchAdd) {
                            LinkRow(
                                title = stringResource(SYMR.strings.eh_batch_add),
                                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                                onClick = { onOpen(YouLink.BATCH_ADD) },
                            )
                        }
                        LinkRow(
                            title = stringResource(KMR.strings.option_label_library_update_errors),
                            icon = Icons.Outlined.ReportProblem,
                            onClick = { onOpen(YouLink.UPDATE_ERRORS) },
                        )
                        LinkRow(
                            title = stringResource(MR.strings.label_data_storage),
                            icon = Icons.Outlined.Storage,
                            onClick = { onOpen(YouLink.STORAGE) },
                        )
                        LinkRow(
                            title = stringResource(MR.strings.pref_category_about),
                            icon = Icons.Outlined.Info,
                            onClick = { onOpen(YouLink.ABOUT) },
                        )
                    }
                }
            }
        }
    }
}

/** How far the user is with the goal of today, or an invitation to set one. */
@Composable
private fun GoalCard(onClick: () -> Unit) {
    val progress = rememberReadingGoalProgress()
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (progress.goal > 0) {
                    CircularProgressIndicator(
                        progress = { (progress.chaptersToday.toFloat() / progress.goal).coerceAtMost(1f) },
                        modifier = Modifier.size(72.dp),
                        strokeWidth = 7.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    )
                }
                Icon(
                    imageVector = if (progress.goal > 0) {
                        Icons.Filled.LocalFireDepartment
                    } else {
                        Icons.Outlined.TrackChanges
                    },
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (progress.goal > 0) {
                    Text(
                        text = stringResource(KMR.strings.you_streak, progress.streak),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = stringResource(KMR.strings.you_goal_today, progress.chaptersToday, progress.goal),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = stringResource(KMR.strings.reading_goal),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = stringResource(KMR.strings.reading_goal_set),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(top = MaterialTheme.padding.medium, bottom = MaterialTheme.padding.extraSmall),
    )
}

@Composable
private fun RowScope.SwitchTile(
    title: String,
    summary: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val containerColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "switch tile",
    )
    Surface(
        modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.large)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = 112.dp)
                .padding(MaterialTheme.padding.medium),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(bottom = MaterialTheme.padding.small),
            )
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(text = summary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LinkRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    summary: String? = null,
) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp, vertical = MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge)
                if (summary != null) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
