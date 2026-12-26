package eu.kanade.tachiyomi.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.ListPlaceholder
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.readnext.service.ReadNextList
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The list of what to read next, where it can be put in another order. */
class ReadNextScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val list = remember { Injekt.get<ReadNextList>() }
        val saved by remember { list.subscribe() }.collectAsState(initial = null)

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.label_read_next),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            val mangas = saved
            when {
                mangas == null -> ListPlaceholder(Modifier.padding(contentPadding))
                mangas.isEmpty() -> EmptyScreen(
                    stringRes = KMR.strings.read_next_empty,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> {
                    val lazyListState = rememberLazyListState()
                    // Holds the order while something is being dragged
                    val shown = remember { mutableStateListOf<Manga>() }
                    val reorderableState = rememberReorderableLazyListState(lazyListState, contentPadding) { from, to ->
                        shown.add(to.index, shown.removeAt(from.index))
                    }
                    LaunchedEffect(mangas, reorderableState.isAnyItemDragging) {
                        when {
                            reorderableState.isAnyItemDragging -> {}
                            shown.map { it.id }.toSet() == mangas.map { it.id }.toSet() -> list.setOrder(shown.toList())
                            else -> {
                                shown.clear()
                                shown.addAll(mangas)
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = lazyListState,
                        contentPadding = contentPadding,
                    ) {
                        items(shown, key = { it.id }) { manga ->
                            ReorderableItem(reorderableState, key = manga.id) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { navigator.push(MangaScreen(manga.id)) }
                                        .padding(
                                            horizontal = MaterialTheme.padding.medium,
                                            vertical = MaterialTheme.padding.small,
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DragHandle,
                                        contentDescription = null,
                                        modifier = Modifier.draggableHandle(),
                                    )
                                    MangaCover.Book(
                                        data = manga.asMangaCover(),
                                        modifier = Modifier.height(64.dp),
                                    )
                                    Text(
                                        text = manga.title,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    IconButton(onClick = { list.remove(manga) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(MR.strings.action_remove),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
