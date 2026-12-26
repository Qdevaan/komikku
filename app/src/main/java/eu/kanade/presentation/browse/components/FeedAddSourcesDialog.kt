package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SourcesSearchBox
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.getNameForMangaInfo
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.source.model.Source as DomainSource

/**
 * Picks sources for the feed, as many as the user likes.
 *
 * @param idsInFeed The sources that are in the feed already.
 * @param maxCount How many still fit.
 */
@Composable
fun FeedAddSourcesDialog(
    sources: ImmutableList<Source>,
    idsInFeed: Set<Long>,
    maxCount: Int,
    onAdd: (List<Source>) -> Unit,
    onManageSources: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    if (sources.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = { Text(stringResource(KMR.strings.feed_add_sources)) },
            text = { Text(stringResource(KMR.strings.feed_no_sources)) },
            confirmButton = {
                TextButton(onClick = onManageSources) { Text(stringResource(KMR.strings.label_manage_sources)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
        return
    }

    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    val shownSources = remember(sources, query) {
        val words = query.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        sources.filter { source ->
            words.isEmpty() ||
                words.any { source.name.contains(it, ignoreCase = true) || source.id == it.toLongOrNull() }
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(KMR.strings.feed_add_sources)) },
        text = {
            Column {
                Text(
                    text = if (selectedIds.size < maxCount) {
                        stringResource(KMR.strings.feed_add_sources_hint)
                    } else {
                        stringResource(KMR.strings.feed_add_sources_full)
                    },
                )
                SourcesSearchBox(
                    searchQuery = query,
                    onChangeSearchQuery = { query = it.orEmpty() },
                    modifier = Modifier.padding(vertical = MaterialTheme.padding.small),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                    items(shownSources, key = { it.id }) { source ->
                        val isSelected = source.id in selectedIds
                        SourceRow(
                            source = source,
                            isSelected = isSelected,
                            isInFeed = source.id in idsInFeed,
                            enabled = isSelected || selectedIds.size < maxCount,
                            onSelectedChange = {
                                selectedIds = if (it) selectedIds + source.id else selectedIds - source.id
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(sources.filter { it.id in selectedIds }) },
                enabled = selectedIds.isNotEmpty(),
            ) {
                Text(
                    text = if (selectedIds.isEmpty()) {
                        stringResource(MR.strings.action_add)
                    } else {
                        stringResource(KMR.strings.feed_add_sources_count, selectedIds.size)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun SourceRow(
    source: Source,
    isSelected: Boolean,
    isInFeed: Boolean,
    enabled: Boolean,
    onSelectedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isSelected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onSelectedChange,
            )
            .heightIn(min = 48.dp)
            .padding(vertical = MaterialTheme.padding.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null, enabled = enabled)
        SourceIcon(
            source = DomainSource(
                id = source.id,
                lang = source.lang,
                name = source.name,
                supportsLatest = source.supportsLatest,
                isStub = false,
            ),
        )
        Column {
            Text(
                text = source.getNameForMangaInfo(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (isInFeed) {
                Text(
                    text = stringResource(KMR.strings.feed_source_added),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
