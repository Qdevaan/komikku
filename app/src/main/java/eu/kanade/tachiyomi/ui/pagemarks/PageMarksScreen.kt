package eu.kanade.tachiyomi.ui.pagemarks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.ListPlaceholder
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.reader.PageMarkDialog
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.pagemark.model.PageMark
import tachiyomi.domain.pagemark.service.PageMarks
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The pages that were marked while reading. */
class PageMarksScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val pageMarks = remember { Injekt.get<PageMarks>() }
        val groups by produceState<List<PageMarks.Group>?>(null) { pageMarks.subscribe().collect { value = it } }
        var editedMark by remember { mutableStateOf<PageMark?>(null) }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.label_page_marks),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            val shown = groups
            when {
                shown == null -> ListPlaceholder(Modifier.padding(contentPadding))
                shown.isEmpty() -> EmptyScreen(
                    stringRes = KMR.strings.page_marks_empty,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
                    shown.forEach { (manga, items) ->
                        item(key = manga.id) {
                            TitleRow(
                                manga = manga,
                                onClick = { navigator.push(MangaScreen(manga.id)) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        items(items, key = { "${manga.id}-${it.chapter.id}-${it.mark.page}" }) { item ->
                            MarkRow(
                                item = item,
                                onClick = {
                                    context.startActivity(
                                        ReaderActivity.newIntent(context, manga.id, item.chapter.id, item.mark.page),
                                    )
                                },
                                onEdit = { editedMark = item.mark },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }

        editedMark?.let { mark ->
            PageMarkDialog(
                note = mark.note,
                onSave = {
                    pageMarks.set(mark.copy(note = it))
                    editedMark = null
                },
                onRemove = {
                    pageMarks.remove(mark)
                    editedMark = null
                },
                onDismissRequest = { editedMark = null },
            )
        }
    }

    @Composable
    private fun TitleRow(manga: Manga, onClick: () -> Unit, modifier: Modifier) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.height(56.dp))
            Text(
                text = manga.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }

    @Composable
    private fun MarkRow(item: PageMarks.Item, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = MaterialTheme.padding.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = MaterialTheme.padding.small),
            ) {
                if (item.mark.note.isNotEmpty()) {
                    Text(text = item.mark.note, style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    text = stringResource(KMR.strings.page_mark_place, item.chapter.name, item.mark.page + 1),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(KMR.strings.action_edit_mark),
                )
            }
        }
    }
}
