package eu.kanade.presentation.browse.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.Placeholder
import eu.kanade.presentation.components.placeholderPulse
import eu.kanade.presentation.library.components.CommonMangaItemDefaults
import eu.kanade.presentation.library.components.MangaComfortableGridItem
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchGroup
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.SearchItemResult
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.Badge
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.source.model.Source as DomainSource

/** Shows titles of the library first, and then each series that the sources found once. */
@Composable
internal fun GroupedSearchContent(
    library: ImmutableList<Manga>,
    groups: ImmutableList<SearchGroup>,
    items: ImmutableMap<Source, SearchItemResult>,
    contentPadding: PaddingValues,
    getManga: @Composable (Manga) -> State<Manga>,
    selection: List<Manga>,
    onClickItem: (Manga) -> Unit,
    onLongClickItem: (Manga) -> Unit,
    onShowBySource: () -> Unit,
    /** Null when all the sources are searched already. */
    onSearchAllSources: (() -> Unit)?,
) {
    var sourcesOf by remember { mutableStateOf<SearchGroup?>(null) }
    val isLoading = items.values.any { it is SearchItemResult.Loading }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 100.dp),
        contentPadding = contentPadding,
        modifier = Modifier.padding(horizontal = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridHorizontalSpacer),
        verticalArrangement = Arrangement.spacedBy(CommonMangaItemDefaults.GridVerticalSpacer),
    ) {
        if (library.isNotEmpty()) {
            item(key = "library", span = fullWidth, contentType = "library") {
                Column {
                    Header(stringResource(KMR.strings.search_in_library))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                        items(library, key = { it.id }) { manga ->
                            MangaItem(
                                title = manga.title,
                                cover = manga.asMangaCover(),
                                isFavorite = false,
                                onClick = { onClickItem(manga) },
                                onLongClick = { onLongClickItem(manga) },
                                isSelected = selection.any { it.id == manga.id },
                                usePanoramaCover = false,
                            )
                        }
                    }
                }
            }
        }

        if (items.isNotEmpty()) {
            item(key = "sources", span = fullWidth, contentType = "header") {
                val failed = items.values.count { it is SearchItemResult.Error }
                Header(
                    title = stringResource(KMR.strings.search_in_sources),
                    subtitle = when {
                        isLoading -> stringResource(
                            KMR.strings.search_progress,
                            items.values.count { it !is SearchItemResult.Loading },
                            items.size,
                        )
                        failed > 0 -> stringResource(KMR.strings.search_failed_sources, failed)
                        else -> null
                    },
                    onClick = onShowBySource.takeIf { !isLoading && failed > 0 },
                )
            }
        }

        items(groups, key = { "group-${it.key}" }, contentType = { "group" }) { group ->
            // The first result can change while more sources answer
            key(group.first.id) {
                val manga by getManga(group.first)
                Box(modifier = Modifier.animateItem()) {
                    MangaComfortableGridItem(
                        title = manga.title,
                        titleMaxLines = 2,
                        coverData = manga.asMangaCover(),
                        coverBadgeStart = { InLibraryBadge(enabled = manga.favorite) },
                        coverBadgeEnd = {
                            if (group.sourceCount > 1) {
                                Badge(text = stringResource(KMR.strings.search_source_count, group.sourceCount))
                            }
                        },
                        isSelected = selection.any { selected -> group.results.any { it.manga.id == selected.id } },
                        usePanoramaCover = false,
                        coverAlpha = if (manga.favorite) CommonMangaItemDefaults.BrowseFavoriteCoverAlpha else 1f,
                        onClick = {
                            // While selecting, a tap selects
                            if (selection.isEmpty() && group.results.size > 1) {
                                sourcesOf = group
                            } else {
                                onClickItem(manga)
                            }
                        },
                        onLongClick = { onLongClickItem(manga) },
                    )
                }
            }
        }

        if (groups.isEmpty()) {
            if (isLoading) {
                items(count = PLACEHOLDERS, key = { "placeholder-$it" }, contentType = { "placeholder" }) {
                    Placeholder(modifier = Modifier.placeholderPulse().fillMaxWidth().aspectRatio(2f / 3f))
                }
            } else if (items.isNotEmpty()) {
                item(key = "empty", span = fullWidth) { EmptyResultItem() }
            }
        }

        if (onSearchAllSources != null && items.isNotEmpty() && !isLoading) {
            item(key = "all-sources", span = fullWidth) {
                TextButton(onClick = onSearchAllSources) {
                    Text(text = stringResource(KMR.strings.action_search_all_sources))
                }
            }
        }
    }

    sourcesOf?.let { group ->
        SourcesSheet(
            group = group,
            onDismissRequest = { sourcesOf = null },
            onClick = {
                sourcesOf = null
                onClickItem(it)
            },
        )
    }
}

@Composable
private fun Header(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = MaterialTheme.padding.small),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Lets the user choose which source to open a series in. */
@Composable
private fun SourcesSheet(
    group: SearchGroup,
    onDismissRequest: () -> Unit,
    onClick: (Manga) -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        LazyColumn(contentPadding = PaddingValues(vertical = MaterialTheme.padding.medium)) {
            item {
                Text(
                    text = group.first.title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(
                        horizontal = MaterialTheme.padding.medium,
                        vertical = MaterialTheme.padding.small,
                    ),
                )
            }
            items(group.results) { (source, manga) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClick(manga) }
                        .padding(
                            horizontal = MaterialTheme.padding.medium,
                            vertical = MaterialTheme.padding.small,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourceIcon(
                        remember(source) {
                            DomainSource(source.id, source.lang, source.name, supportsLatest = false, isStub = false)
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = source.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = listOfNotNull(
                                LocaleHelper.getLocalizedDisplayName(source.lang),
                                // Tells apart two results of one source
                                manga.title.takeIf { it != group.first.title },
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (manga.favorite) Text(text = stringResource(MR.strings.in_library))
                }
            }
        }
    }
}

private val fullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

private const val PLACEHOLDERS = 12
