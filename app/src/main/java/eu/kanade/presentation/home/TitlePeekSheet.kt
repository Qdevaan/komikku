package eu.kanade.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.manga.components.TitleRatingRow
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.readnext.service.ReadNextList
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** A short look at a title, without leaving the page. */
@Composable
fun TitlePeekSheet(
    mangaId: Long,
    onOpen: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val manga by produceState<Manga?>(null, mangaId) { value = Injekt.get<GetManga>().await(mangaId) }
    manga?.let { PeekContent(manga = it, onOpen = onOpen, onDismissRequest = onDismissRequest) }
}

@Composable
private fun PeekContent(
    manga: Manga,
    onOpen: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val readNextList = remember { Injekt.get<ReadNextList>() }
    val isInReadNext by remember(manga.id) { readNextList.subscribeContains(manga) }.collectAsState(initial = false)
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier.padding(vertical = MaterialTheme.padding.large),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.large),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.width(96.dp))
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    manga.genre?.takeIf { it.isNotEmpty() }?.let { genres ->
                        Text(
                            text = genres.take(4).joinToString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    manga.description?.takeIf { it.isNotBlank() }?.let { description ->
                        Text(
                            text = description.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            TitleRatingRow(manga = manga, modifier = Modifier.padding(horizontal = MaterialTheme.padding.small))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.padding.large),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                FilledTonalButton(
                    onClick = { if (isInReadNext) readNextList.remove(manga) else readNextList.add(manga) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (isInReadNext) {
                            Icons.Outlined.BookmarkRemove
                        } else {
                            Icons.Outlined.BookmarkAdd
                        },
                        contentDescription = stringResource(
                            if (isInReadNext) {
                                KMR.strings.action_remove_from_read_next
                            } else {
                                KMR.strings.action_add_to_read_next
                            },
                        ),
                    )
                    Text(
                        text = stringResource(KMR.strings.label_read_next),
                        modifier = Modifier.padding(start = MaterialTheme.padding.small),
                        maxLines = 1,
                    )
                }
                Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(KMR.strings.home_open_title))
                }
            }
        }
    }
}
