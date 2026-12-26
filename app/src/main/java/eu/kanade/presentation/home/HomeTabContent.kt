package eu.kanade.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.LinkTile
import eu.kanade.presentation.components.Placeholder
import eu.kanade.presentation.components.TileRow
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.stats.ReadingGoalProgress
import eu.kanade.presentation.more.stats.rememberReadingGoalProgress
import eu.kanade.tachiyomi.ui.home.HomeTabScreenModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import java.time.LocalTime
import kotlin.time.Duration.Companion.seconds

private val CoverWidth = 116.dp
private val HeaderHeight = 72.dp

@Composable
fun HomeTabContent(
    state: HomeTabScreenModel.State,
    onClickSearch: () -> Unit,
    onClickMood: () -> Unit,
    onClickContinue: (Chapter) -> Unit,
    onClickManga: (mangaId: Long) -> Unit,
    onClickHistory: () -> Unit,
    onClickUpdates: () -> Unit,
    onClickReadNext: () -> Unit,
    onClickGoal: () -> Unit,
    onClickDiscover: () -> Unit,
    onClickEdit: () -> Unit,
    onUpdateLibrary: () -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var peekedMangaId by rememberSaveable { mutableStateOf<Long?>(null) }
    val onLongClickManga: (Long) -> Unit = { peekedMangaId = it }

    peekedMangaId?.let { mangaId ->
        TitlePeekSheet(
            mangaId = mangaId,
            onOpen = {
                peekedMangaId = null
                onClickManga(mangaId)
            },
            onDismissRequest = { peekedMangaId = null },
        )
    }

    Scaffold { contentPadding ->
        val topPadding = contentPadding.calculateTopPadding()
        if (state.isEmpty) {
            Column(modifier = Modifier.padding(contentPadding)) {
                Header(onClickSearch)
                EmptyScreen(
                    stringRes = KMR.strings.home_empty,
                    actions = persistentListOf(
                        EmptyScreenAction(
                            stringRes = KMR.strings.action_find_series,
                            icon = Icons.Outlined.Explore,
                            onClick = onClickDiscover,
                        ),
                    ),
                )
            }
            return@Scaffold
        }

        val listState = rememberLazyListState()
        val isScrolled by remember {
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
        }
        PullRefresh(
            refreshing = isRefreshing,
            enabled = true,
            onRefresh = {
                if (!onUpdateLibrary()) return@PullRefresh
                scope.launch {
                    // The update goes on in the background, with its own progress
                    isRefreshing = true
                    delay(1.seconds)
                    isRefreshing = false
                }
            },
            indicatorPadding = contentPadding,
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
            ) {
                item(key = "top") {
                    val hasContinueReading = state.continueReading?.isEmpty() != true
                    Box {
                        if (hasContinueReading) {
                            ContinueReadingPager(
                                items = state.continueReading,
                                topPadding = topPadding + HeaderHeight,
                                onClickContinue = onClickContinue,
                                onClickManga = onClickManga,
                                onLongClickManga = onLongClickManga,
                            )
                        }
                        Header(onClickSearch, Modifier.padding(top = topPadding))
                    }
                }
                item(key = "tiles") {
                    TileRow(modifier = Modifier.padding(top = MaterialTheme.padding.medium)) {
                        LinkTile(
                            title = stringResource(KMR.strings.home_pick),
                            icon = Icons.Outlined.Casino,
                            onClick = onClickMood,
                        )
                        LinkTile(
                            title = stringResource(KMR.strings.label_read_next),
                            icon = Icons.Outlined.BookmarkAdd,
                            onClick = onClickReadNext,
                        )
                        LinkTile(
                            title = stringResource(MR.strings.label_recent_manga),
                            icon = Icons.Outlined.History,
                            onClick = onClickHistory,
                        )
                        LinkTile(
                            title = stringResource(MR.strings.label_recent_updates),
                            icon = Icons.Outlined.NewReleases,
                            onClick = onClickUpdates,
                        )
                    }
                }
                state.sections.forEach { section ->
                    when (section) {
                        HomeSection.NEW_CHAPTERS -> coverSection(
                            section = section,
                            items = state.newChapters,
                            onClickSeeAll = onClickUpdates,
                            key = { it.mangaId },
                        ) { item ->
                            CoverItem(
                                coverData = item.coverData,
                                title = item.title,
                                subtitle = null,
                                newChapters = item.count,
                                onClick = { onClickManga(item.mangaId) },
                                onLongClick = { onLongClickManga(item.mangaId) },
                            )
                        }
                        HomeSection.READ_NEXT -> coverSection(
                            section = section,
                            items = state.readNext,
                            onClickSeeAll = onClickReadNext,
                            key = { it.id },
                        ) { manga ->
                            CoverItem(
                                coverData = manga.asMangaCover(),
                                title = manga.title,
                                subtitle = null,
                                onClick = { onClickManga(manga.id) },
                                onLongClick = { onLongClickManga(manga.id) },
                            )
                        }
                        HomeSection.FOR_YOU -> coverSection(
                            section = section,
                            items = state.forYou,
                            onClickSeeAll = null,
                            key = { it.manga.id },
                        ) { (manga, reasons) ->
                            CoverItem(
                                coverData = manga.asMangaCover(),
                                title = manga.title,
                                subtitle = reasons.joinToString(),
                                onClick = { onClickManga(manga.id) },
                                onLongClick = { onLongClickManga(manga.id) },
                            )
                        }
                        HomeSection.RELATED -> state.related?.let { (likedTitle, mangas) ->
                            coverSection(
                                section = section,
                                title = { stringResource(KMR.strings.home_because_you_liked, likedTitle.title) },
                                items = mangas.toImmutableList(),
                                onClickSeeAll = null,
                                key = { it.id },
                            ) { manga ->
                                CoverItem(
                                    coverData = manga.asMangaCover(),
                                    title = manga.title,
                                    subtitle = null,
                                    onClick = { onClickManga(manga.id) },
                                    onLongClick = { onLongClickManga(manga.id) },
                                )
                            }
                        }
                        HomeSection.GOAL -> item(key = section.name) {
                            Box(modifier = Modifier.padding(vertical = MaterialTheme.padding.medium)) {
                                GoalCard(onClickGoal)
                            }
                        }
                    }
                }
                item(key = "edit") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onClickEdit) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(KMR.strings.home_edit),
                                modifier = Modifier.padding(start = MaterialTheme.padding.small),
                            )
                        }
                    }
                }
            }
        }
        // Keeps the clock readable above what scrolls under it
        AnimatedVisibility(visible = isScrolled, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topPadding + 16.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to MaterialTheme.colorScheme.background,
                            0.6f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                            1f to MaterialTheme.colorScheme.background.copy(alpha = 0f),
                        ),
                    ),
            )
        }
    }
}

/** @param items Null while they're loading. Nothing is shown if it's empty. */
private fun <T> LazyListScope.coverSection(
    section: HomeSection,
    items: ImmutableList<T>?,
    onClickSeeAll: (() -> Unit)?,
    key: (T) -> Any,
    title: @Composable () -> String = { stringResource(section.titleRes) },
    content: @Composable (T) -> Unit,
) {
    if (items?.isEmpty() == true) return
    item(key = "${section.name}-header") { SectionHeader(title(), onClickSeeAll) }
    item(key = "${section.name}-row") { CoverRow(items = items, key = key, content = content) }
}

/** A greeting, and the button for the search. */
@Composable
private fun Header(onClickSearch: () -> Unit, modifier: Modifier = Modifier) {
    val greeting = remember { getGreeting(LocalTime.now().hour) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderHeight)
            .padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(greeting),
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        FilledTonalIconButton(onClick = onClickSearch, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(KMR.strings.home_search),
            )
        }
    }
}

internal fun getGreeting(hour: Int): StringResource = when (hour) {
    in 5..11 -> KMR.strings.home_good_morning
    in 12..17 -> KMR.strings.home_good_afternoon
    in 18..22 -> KMR.strings.home_good_evening
    else -> KMR.strings.home_good_night
}

@Composable
private fun GoalCard(onClick: () -> Unit) {
    val progress = rememberReadingGoalProgress()
    if (progress.goal <= 0) return
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium)
            .widthIn(max = 600.dp)
            .fillMaxWidth(),
    ) {
        ReadingGoalProgress(progress, Modifier.padding(20.dp))
    }
}

@Composable
private fun SectionHeader(title: String, onClickSeeAll: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = MaterialTheme.padding.small)
            .padding(top = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onClickSeeAll != null) {
            TextButton(onClick = onClickSeeAll) {
                Text(stringResource(KMR.strings.action_see_all))
            }
        }
    }
}

/** @param items Null while they're loading. */
@Composable
private fun <T> CoverRow(
    items: ImmutableList<T>?,
    key: (T) -> Any,
    content: @Composable (T) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(MaterialTheme.padding.medium),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = items != null,
    ) {
        if (items == null) {
            items(5) { CoverPlaceholder() }
        } else {
            items(items, key = key) {
                // The order changes after reading something
                Box(modifier = Modifier.animateItem()) { content(it) }
            }
        }
    }
}

@Composable
private fun CoverItem(
    coverData: Any,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    newChapters: Int = 0,
) {
    Column(
        modifier = Modifier
            .width(CoverWidth)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box {
            MangaCover.Book(
                data = coverData,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                size = MangaCover.Size.Medium,
            )
            if (newChapters > 0) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Text(text = newChapters.toString(), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = MaterialTheme.padding.extraSmall),
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CoverPlaceholder() {
    Placeholder(modifier = Modifier.size(width = CoverWidth, height = CoverWidth * 1.5f))
}
