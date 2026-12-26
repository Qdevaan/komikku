package eu.kanade.tachiyomi.ui.manga.replacement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.feature.migration.dialog.MigrateMangaDialog
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Finds a title in other sources and moves it there, for when its own source stopped working. */
class ReplacementScreen(private val mangaId: Long) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ReplacementScreenModel(mangaId) }
        val state by screenModel.state.collectAsState()
        val manga = state.manga

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.replacement_title),
                    subtitle = manga?.title,
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            ScrollbarLazyColumn(contentPadding = contentPadding) {
                item(key = "summary") {
                    Summary(
                        state = state,
                        onClickSearch = { navigator.push(GlobalSearchScreen(manga?.title.orEmpty())) },
                    )
                }
                items(state.replacements, key = { it.source.id }) { replacement ->
                    ReplacementItem(
                        replacement = replacement,
                        lastRead = state.lastRead,
                        onClick = { screenModel.select(replacement) },
                    )
                }
            }
        }

        val selected = state.selected
        if (manga != null && selected != null) {
            MigrateMangaDialog(
                current = manga,
                target = selected.manga,
                onClickTitle = { navigator.push(MangaScreen(selected.manga.id)) },
                onDismissRequest = { screenModel.select(null) },
                onComplete = {
                    // The page below is of the title in the broken source
                    navigator.pop()
                    navigator.replace(MangaScreen(selected.manga.id))
                },
            )
        }
    }
}

@Composable
private fun Summary(state: ReplacementScreenModel.State, onClickSearch: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        Text(
            text = when {
                !state.isFinished ->
                    stringResource(KMR.strings.replacement_progress, state.searched, state.total)
                state.replacements.isEmpty() -> stringResource(KMR.strings.replacement_none)
                else -> stringResource(KMR.strings.replacement_choose)
            },
        )
        if (!state.isFinished) {
            LinearProgressIndicator(
                progress = { state.searched.toFloat() / state.total.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            OutlinedButton(onClick = onClickSearch) {
                Text(text = stringResource(KMR.strings.replacement_search_myself))
            }
        }
    }
}

@Composable
private fun ReplacementItem(
    replacement: Replacement<Source, Manga>,
    lastRead: Double?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(
            data = replacement.manga.asMangaCover(),
            modifier = Modifier.height(72.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = replacement.source.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(
                    LocaleHelper.getLocalizedDisplayName(replacement.source.lang),
                    stringResource(KMR.strings.replacement_chapters, replacement.chapters.count),
                    replacement.chapters.latest?.let {
                        stringResource(KMR.strings.replacement_latest, formatChapterNumber(it))
                    },
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!replacement.hasChapterAfter(lastRead)) {
                Text(
                    text = stringResource(KMR.strings.replacement_behind),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
