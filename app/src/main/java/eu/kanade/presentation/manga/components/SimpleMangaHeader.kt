package eu.kanade.presentation.manga.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** Opens the chapter to go on with, and says which one that is. */
@Composable
fun ContinueReadingButton(
    chapterName: String,
    isStarted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
        Text(
            text = stringResource(
                if (isStarted) KMR.strings.title_page_continue else KMR.strings.title_page_start,
                chapterName,
            ),
            modifier = Modifier.padding(start = 8.dp),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/**
 * The buttons that are used the most, with the others in a menu.
 *
 * @param nextUpdate When the next chapter is expected, or null if that isn't known.
 */
@Composable
internal fun SimpleMangaActionRow(
    favorite: Boolean,
    trackingCount: Int,
    nextUpdate: String?,
    onAddToLibraryClicked: () -> Unit,
    onEditCategory: (() -> Unit)?,
    onTrackingClicked: () -> Unit,
    onEditIntervalClicked: (() -> Unit)?,
    onWebViewClicked: (() -> Unit)?,
    onMergeClicked: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    Row(
        modifier = modifier
            .padding(horizontal = 16.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
            .padding(4.dp),
    ) {
        MangaActionButton(
            title = stringResource(if (favorite) MR.strings.in_library else MR.strings.add_to_library),
            icon = if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            color = if (favorite) activeColor else inactiveColor,
            onClick = onAddToLibraryClicked,
            onLongClick = onEditCategory,
        )
        MangaActionButton(
            title = if (trackingCount == 0) {
                stringResource(MR.strings.manga_tracking_tab)
            } else {
                pluralStringResource(MR.plurals.num_trackers, count = trackingCount, trackingCount)
            },
            icon = if (trackingCount == 0) Icons.Outlined.Sync else Icons.Outlined.Done,
            color = if (trackingCount == 0) inactiveColor else activeColor,
            onClick = onTrackingClicked,
        )
        if (onEditIntervalClicked != null || onWebViewClicked != null || onMergeClicked != null) {
            Box(modifier = Modifier.weight(1f)) {
                var showMenu by remember { mutableStateOf(false) }
                Row(modifier = Modifier.fillMaxWidth()) {
                    MangaActionButton(
                        title = stringResource(MR.strings.label_more),
                        icon = Icons.Outlined.MoreHoriz,
                        color = activeColor,
                        onClick = { showMenu = true },
                    )
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    @Composable
                    fun MenuItem(text: String, onClick: () -> Unit) {
                        DropdownMenuItem(
                            text = { Text(text = text) },
                            onClick = {
                                showMenu = false
                                onClick()
                            },
                        )
                    }
                    if (onEditIntervalClicked != null) {
                        MenuItem(
                            text = stringResource(
                                KMR.strings.title_page_next_update,
                                nextUpdate ?: stringResource(MR.strings.not_applicable),
                            ),
                            onClick = onEditIntervalClicked,
                        )
                    }
                    if (onWebViewClicked != null) {
                        MenuItem(stringResource(MR.strings.action_open_in_web_view), onWebViewClicked)
                    }
                    if (onMergeClicked != null) {
                        MenuItem(stringResource(SYMR.strings.merge), onMergeClicked)
                    }
                }
            }
        }
    }
}
