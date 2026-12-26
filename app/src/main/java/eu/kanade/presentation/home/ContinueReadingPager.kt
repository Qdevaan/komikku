package eu.kanade.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import eu.kanade.presentation.components.Placeholder
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.BlurredCover
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.isTabletUi
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

private const val MAX_PAGES = 8
private val HeroCoverWidth = 132.dp
private val HeroMaxWidth = 720.dp

/**
 * What the user was reading, one title at a time, in the colors of its cover.
 *
 * @param items Null while they're loading.
 * @param topPadding The space above the covers, for what floats over them.
 */
@Composable
internal fun ContinueReadingPager(
    items: ImmutableList<GetContinueReading.Item>?,
    topPadding: Dp,
    onClickContinue: (Chapter) -> Unit,
    onClickManga: (mangaId: Long) -> Unit,
    onLongClickManga: (mangaId: Long) -> Unit,
) {
    if (items == null) {
        PagePlaceholder(topPadding)
        return
    }
    val count = items.size.coerceAtMost(MAX_PAGES)
    val pagerState = rememberPagerState { count }
    Box {
        HorizontalPager(
            state = pagerState,
            key = { items.getOrNull(it)?.mangaId ?: it },
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            Page(
                item = item,
                topPadding = topPadding,
                onClickContinue = { onClickContinue(item.chapter) },
                onClickCover = { onClickManga(item.mangaId) },
                onLongClickCover = { onLongClickManga(item.mangaId) },
            )
        }
        if (count > 1) {
            Row(
                modifier = Modifier
                    .align(if (isTabletUi()) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(horizontal = 20.dp)
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(count) { page ->
                    val isCurrent = page == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(width = if (isCurrent) 20.dp else 6.dp, height = 6.dp)
                            .background(
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun Page(
    item: GetContinueReading.Item,
    topPadding: Dp,
    onClickContinue: () -> Unit,
    onClickCover: () -> Unit,
    onLongClickCover: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
        CoverBackdrop(data = item.coverData, modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .widthIn(max = HeroMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = topPadding, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MangaCover.Book(
                    data = item.coverData,
                    modifier = Modifier
                        .width(HeroCoverWidth)
                        .shadow(12.dp, MaterialTheme.shapes.medium)
                        .clip(MaterialTheme.shapes.medium)
                        .combinedClickable(onClick = onClickCover, onLongClick = onLongClickCover),
                    contentDescription = item.title,
                    shape = MaterialTheme.shapes.medium,
                    size = MangaCover.Size.Medium,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(KMR.strings.home_continue_reading),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(
                            item.chapter.lastPageRead.takeIf { it > 0 }
                                ?.let { stringResource(KMR.strings.home_continue_page, it.toInt() + 1) },
                            stringResource(KMR.strings.home_chapters_left, item.chaptersLeft),
                        )
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = onClickContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                Text(
                    text = item.chapter.getDisplayName(),
                    modifier = Modifier.padding(start = MaterialTheme.padding.small),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The colors of a cover, which fade into the background of the page. */
@Composable
internal fun CoverBackdrop(data: Any, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val background = MaterialTheme.colorScheme.background
    AsyncImage(
        model = remember(data) {
            ImageRequest.Builder(context)
                .data(data)
                .size(96)
                .allowHardware(false)
                .transformations(BlurredCover)
                .crossfade(true)
                .build()
        },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.drawWithContent {
            drawContent()
            drawRect(
                Brush.verticalGradient(
                    0f to background.copy(alpha = 0.5f),
                    0.5f to background.copy(alpha = 0.6f),
                    1f to background,
                ),
            )
        },
    )
}

@Composable
private fun PagePlaceholder(topPadding: Dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = topPadding, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Placeholder(
            modifier = Modifier.size(width = HeroCoverWidth, height = HeroCoverWidth * 1.5f),
            shape = MaterialTheme.shapes.medium,
        )
        Placeholder(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = CircleShape,
        )
    }
}

@Composable
private fun Chapter.getDisplayName(): String {
    return if (isRecognizedNumber) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
    } else {
        name
    }
}
