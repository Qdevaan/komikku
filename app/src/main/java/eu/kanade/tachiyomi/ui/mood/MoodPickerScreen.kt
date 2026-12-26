package eu.kanade.tachiyomi.ui.mood

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.launch
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.mood.model.Wish
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Helps with choosing what to read: the user says what they feel like, and gets one title at a time. */
class MoodPickerScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val screenModel = rememberScreenModel { MoodPickerScreenModel() }
        val state by screenModel.state.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.label_mood_picker),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding)
                    .padding(horizontal = MaterialTheme.padding.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                ) {
                    Wish.entries.forEach { wish ->
                        FilterChip(
                            selected = wish in state.wishes,
                            onClick = { screenModel.toggle(wish) },
                            label = { Text(stringResource(wish.label)) },
                        )
                    }
                }

                if (state.titles?.isEmpty() == true) {
                    Text(
                        text = stringResource(
                            if (state.wishes.isEmpty()) KMR.strings.mood_nothing_unread else KMR.strings.mood_nothing_fits,
                        ),
                        modifier = Modifier.padding(vertical = MaterialTheme.padding.large),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedContent(targetState = state.current, label = "title") { title ->
                    if (title != null) {
                        PickedTitle(
                            title = title,
                            canShowNext = state.titles.orEmpty().size > 1,
                            onClick = { navigator.push(MangaScreen(title.manga.id)) },
                            onClickRead = {
                                scope.launch {
                                    val chapter = screenModel.getChapter(title)
                                    if (chapter == null) {
                                        navigator.push(MangaScreen(title.manga.id))
                                    } else {
                                        context.startActivity(
                                            ReaderActivity.newIntent(context, chapter.mangaId, chapter.id),
                                        )
                                    }
                                }
                            },
                            onClickNext = screenModel::showNext,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickedTitle(
    title: LibraryManga,
    canShowNext: Boolean,
    onClick: () -> Unit,
    onClickRead: () -> Unit,
    onClickNext: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .padding(bottom = MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
    ) {
        Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.height(240.dp)) {
                MangaCover.Book(data = title.manga.asMangaCover(), modifier = Modifier.fillMaxHeight())
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(MaterialTheme.padding.medium),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                ) {
                    Text(
                        text = title.manga.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(KMR.strings.home_chapters_left, title.unreadCount.toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = title.manga.genre.orEmpty().joinToString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        title.manga.description?.trim()?.takeIf { it.isNotEmpty() }?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
            if (canShowNext) {
                OutlinedButton(onClick = onClickNext, modifier = Modifier.weight(1f)) {
                    Text(stringResource(KMR.strings.action_something_else))
                }
            }
            Button(onClick = onClickRead, modifier = Modifier.weight(1f)) {
                Text(stringResource(KMR.strings.action_read_this))
            }
        }
    }
}

private val Wish.label: StringResource
    get() = when (this) {
        Wish.SHORT -> KMR.strings.wish_short
        Wish.FINISHED -> KMR.strings.wish_finished
        Wish.NOT_STARTED -> KMR.strings.wish_not_started
        Wish.FUNNY -> KMR.strings.wish_funny
        Wish.EXCITING -> KMR.strings.wish_exciting
        Wish.ROMANTIC -> KMR.strings.wish_romantic
        Wish.SCARY -> KMR.strings.wish_scary
        Wish.MYSTERIOUS -> KMR.strings.wish_mysterious
        Wish.CALM -> KMR.strings.wish_calm
        Wish.SAD -> KMR.strings.wish_sad
        Wish.MAGICAL -> KMR.strings.wish_magical
    }
