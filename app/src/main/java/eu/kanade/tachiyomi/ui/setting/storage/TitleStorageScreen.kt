package eu.kanade.tachiyomi.ui.setting.storage

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

class TitleStorageScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel { TitleStorageScreenModel() }
        val state by screenModel.state.collectAsState()
        var showConfirmation by remember { mutableStateOf(false) }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.free_up_space),
                    subtitle = Formatter.formatFileSize(context, state.totalSize).takeUnless { state.isLoading },
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            when {
                state.isLoading -> LoadingSizes(state, Modifier.padding(contentPadding))
                state.titles.isEmpty() -> EmptyScreen(
                    stringRes = MR.strings.information_no_downloads,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                    ScrollbarLazyColumn(modifier = Modifier.weight(1f)) {
                        items(
                            items = state.titles,
                            key = { it.manga.id },
                        ) { title ->
                            TitleItem(
                                title = title,
                                isSelected = title.manga.id in state.selectedIds,
                                onClick = { screenModel.toggle(title) },
                            )
                        }
                    }
                    Button(
                        onClick = { showConfirmation = true },
                        enabled = state.selectedReadCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(MaterialTheme.padding.medium),
                    ) {
                        Text(text = stringResource(KMR.strings.free_up_space_delete, state.selectedReadCount))
                    }
                }
            }
        }

        if (showConfirmation) {
            AlertDialog(
                onDismissRequest = { showConfirmation = false },
                title = { Text(text = stringResource(KMR.strings.free_up_space)) },
                text = {
                    Text(
                        text = stringResource(
                            KMR.strings.free_up_space_confirm,
                            state.selectedReadCount,
                            state.selectedTitles.size,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showConfirmation = false
                            screenModel.deleteRead()
                        },
                    ) {
                        Text(text = stringResource(MR.strings.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmation = false }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun LoadingSizes(state: TitleStorageScreenModel.State, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(KMR.strings.free_up_space_loading, state.checkedCount, state.totalCount))
        LinearProgressIndicator(
            progress = { state.checkedCount.toFloat() / state.totalCount.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TitleItem(
    title: TitleStorageScreenModel.Title,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = title.canFreeUp, onClick = onClick)
            .padding(horizontal = MaterialTheme.padding.medium, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null, enabled = title.canFreeUp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.manga.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(
                    KMR.strings.free_up_space_title,
                    title.sourceName,
                    title.downloadCount,
                    title.readCount,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            text = Formatter.formatFileSize(context, title.size),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
