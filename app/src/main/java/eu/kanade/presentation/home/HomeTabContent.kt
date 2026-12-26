package eu.kanade.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.Placeholder
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.stats.ReadingGoalProgress
import eu.kanade.presentation.more.stats.rememberReadingGoalProgress
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.home.HomeTabScreenModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mihon.core.designsystem.utils.isMediumWidthWindow
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import kotlin.time.Duration.Companion.seconds

private val LargeCoverHeight = 180.dp
private val CoverWidth = 112.dp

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
    onUpdateLibrary: () -> Boolean,
) {
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    val isWide = isMediumWidthWindow()

    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = stringResource(KMR.strings.label_home),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        if (state.isEmpty) {
            Column(modifier = Modifier.padding(contentPadding)) {
                SearchBox(onClickSearch)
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
            LazyColumn(contentPadding = contentPadding) {
                item(key = "search") { SearchBox(onClickSearch) }
                item(key = "mood") {
                    AssistChip(
                        onClick = onClickMood,
                        label = { Text(stringResource(KMR.strings.label_mood_picker)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Casino,
                                contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize),
                            )
                        },
                        modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                    )
                }
                if (state.continueReading?.isEmpty() != true) {
                    item(key = "continue-header") {
                        SectionHeader(stringResource(KMR.strings.home_continue_reading), onClickHistory)
                    }
                    item(key = "continue-first") {
                        Row {
                            Box(modifier = Modifier.weight(1f)) {
                                val item = state.continueReading?.firstOrNull()
                                if (item == null) {
                                    LargePlaceholder()
                                } else {
                                    LargeContinueCard(
                                        item = item,
                                        onClick = { onClickContinue(item.chapter) },
                                        onClickCover = { onClickManga(item.mangaId) },
                                    )
                                }
                            }
                            // Next to it when there's room, instead of below everything else
                            if (isWide) {
                                Box(modifier = Modifier.weight(1f)) { GoalCard(onClickGoal) }
                            }
                        }
                    }
                    if (state.continueReading == null || state.continueReading.size > 1) {
                        item(key = "continue-row") {
                            CoverRow(
                                items = state.continueReading,
                                skip = 1,
                                key = { it.mangaId },
                            ) { item ->
                                CoverItem(
                                    coverData = item.coverData,
                                    title = item.title,
                                    subtitle = item.chapter.getDisplayName(),
                                    onClick = { onClickContinue(item.chapter) },
                                )
                            }
                        }
                    }
                }
                if (state.readNext.isNotEmpty()) {
                    item(key = "next-header") {
                        SectionHeader(stringResource(KMR.strings.label_read_next), onClickReadNext)
                    }
                    item(key = "next-row") {
                        CoverRow(items = state.readNext, key = { it.id }) { manga ->
                            CoverItem(
                                coverData = manga.asMangaCover(),
                                title = manga.title,
                                subtitle = null,
                                onClick = { onClickManga(manga.id) },
                            )
                        }
                    }
                }
                if (state.newChapters?.isEmpty() != true) {
                    item(key = "new-header") {
                        SectionHeader(stringResource(KMR.strings.home_new_chapters), onClickUpdates)
                    }
                    item(key = "new-row") {
                        CoverRow(items = state.newChapters, key = { it.mangaId }) { item ->
                            CoverItem(
                                coverData = item.coverData,
                                title = item.title,
                                subtitle = null,
                                newChapters = item.count,
                                onClick = { onClickManga(item.mangaId) },
                            )
                        }
                    }
                }
                if (state.forYou.isNotEmpty()) {
                    item(key = "for-you-header") {
                        SectionHeader(stringResource(KMR.strings.home_for_you), onClickSeeAll = null)
                    }
                    item(key = "for-you-row") {
                        CoverRow(items = state.forYou, key = { it.manga.id }) { (manga, reasons) ->
                            CoverItem(
                                coverData = manga.asMangaCover(),
                                title = manga.title,
                                subtitle = reasons.joinToString(),
                                onClick = { onClickManga(manga.id) },
                            )
                        }
                    }
                }
                state.related?.let { (likedTitle, mangas) ->
                    item(key = "related-header") {
                        SectionHeader(
                            title = stringResource(KMR.strings.home_because_you_liked, likedTitle.title),
                            onClickSeeAll = null,
                        )
                    }
                    item(key = "related-row") {
                        CoverRow(items = mangas.toImmutableList(), key = { it.id }) { manga ->
                            CoverItem(
                                coverData = manga.asMangaCover(),
                                title = manga.title,
                                subtitle = null,
                                onClick = { onClickManga(manga.id) },
                            )
                        }
                    }
                }
                if (!isWide || state.continueReading?.isEmpty() == true) {
                    item(key = "goal") {
                        Box(modifier = Modifier.padding(vertical = MaterialTheme.padding.medium)) {
                            GoalCard(onClickGoal)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCard(onClick: () -> Unit) {
    val progress = rememberReadingGoalProgress()
    if (progress.goal <= 0) return
    Card(
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium)
            .widthIn(max = 600.dp)
            .fillMaxWidth(),
    ) {
        ReadingGoalProgress(progress, Modifier.padding(MaterialTheme.padding.medium))
    }
}

/** Opens the search, which has its own text field. */
@Composable
private fun SearchBox(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .height(48.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            Text(text = stringResource(KMR.strings.home_search), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun SectionHeader(title: String, onClickSeeAll: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = MaterialTheme.padding.medium, end = MaterialTheme.padding.small)
            .padding(top = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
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

@Composable
private fun LargeContinueCard(
    item: GetContinueReading.Item,
    onClick: () -> Unit,
    onClickCover: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium)
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .height(LargeCoverHeight),
    ) {
        Row {
            MangaCover.Book(
                data = item.coverData,
                modifier = Modifier.fillMaxHeight(),
                contentDescription = item.title,
                onClick = onClickCover,
                size = MangaCover.Size.Medium,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(MaterialTheme.padding.medium),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(
                        item.chapter.getDisplayName(),
                        item.chapter.lastPageRead.takeIf { it > 0 }
                            ?.let { stringResource(KMR.strings.home_continue_page, it.toInt() + 1) },
                        stringResource(KMR.strings.home_chapters_left, item.chaptersLeft),
                    )
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = MaterialTheme.padding.extraSmall),
                )
                Spacer(modifier = Modifier.weight(1f))
                Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(KMR.strings.action_continue_reading),
                        modifier = Modifier.padding(start = MaterialTheme.padding.small),
                    )
                }
            }
        }
    }
}

/** @param items Null while they're loading. */
@Composable
private fun <T> CoverRow(
    items: ImmutableList<T>?,
    key: (T) -> Any,
    skip: Int = 0,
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
            items(items.drop(skip), key = key) {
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
    newChapters: Int = 0,
) {
    Column(
        modifier = Modifier
            .width(CoverWidth)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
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
private fun LargePlaceholder() {
    Placeholder(
        modifier = Modifier
            .padding(horizontal = MaterialTheme.padding.medium)
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .height(LargeCoverHeight),
        shape = MaterialTheme.shapes.medium,
    )
}

@Composable
private fun CoverPlaceholder() {
    Placeholder(modifier = Modifier.size(width = CoverWidth, height = CoverWidth * 1.5f))
}

@Composable
private fun Chapter.getDisplayName(): String {
    return if (isRecognizedNumber) {
        stringResource(MR.strings.display_mode_chapter, formatChapterNumber(chapterNumber))
    } else {
        name
    }
}
