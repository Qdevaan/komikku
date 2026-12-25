package eu.kanade.tachiyomi.ui.library.duplicates

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen

class DuplicatesScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel { DuplicatesScreenModel() }
        val state by screenModel.state.collectAsState()
        var groupToMerge by remember { mutableStateOf<DuplicatesScreenModel.Group?>(null) }

        LaunchedEffect(Unit) {
            screenModel.errors.collect { context.toast(MR.strings.internal_error) }
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.action_find_duplicates),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            when {
                state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
                state.groups.isEmpty() -> EmptyScreen(
                    stringRes = KMR.strings.duplicates_none,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> ScrollbarLazyColumn(contentPadding = contentPadding) {
                    items(
                        items = state.groups,
                        key = { it.key },
                    ) { group ->
                        GroupItem(
                            group = group,
                            isEnabled = state.mergingKey == null,
                            onClickEntry = { navigator.push(MangaScreen(it)) },
                            onClickMerge = { groupToMerge = group },
                            onClickIgnore = { screenModel.ignore(group) },
                        )
                    }
                }
            }
        }

        groupToMerge?.let { group ->
            AlertDialog(
                onDismissRequest = { groupToMerge = null },
                title = { Text(text = group.entries.first().manga.title) },
                text = { Text(text = stringResource(KMR.strings.duplicates_merge_info, group.entries.size)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            screenModel.merge(group)
                            groupToMerge = null
                        },
                    ) {
                        Text(text = stringResource(KMR.strings.duplicates_merge))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { groupToMerge = null }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun GroupItem(
    group: DuplicatesScreenModel.Group,
    isEnabled: Boolean,
    onClickEntry: (Long) -> Unit,
    onClickMerge: () -> Unit,
    onClickIgnore: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
    ) {
        Column(modifier = Modifier.padding(MaterialTheme.padding.medium)) {
            Text(
                text = group.entries.first().manga.title,
                style = MaterialTheme.typography.titleSmall,
            )
            group.entries.forEach { entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClickEntry(entry.id) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = group.sourceNames[entry.id].orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(
                            KMR.strings.duplicates_chapters,
                            entry.totalChapters,
                            entry.readCount,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onClickMerge, enabled = isEnabled) {
                    Text(text = stringResource(KMR.strings.duplicates_merge))
                }
                TextButton(onClick = onClickIgnore, enabled = isEnabled) {
                    Text(text = stringResource(KMR.strings.duplicates_ignore))
                }
            }
        }
    }
}
