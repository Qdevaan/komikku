package eu.kanade.presentation.more.stats

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.more.stats.components.StatsItem
import eu.kanade.presentation.util.toDurationString
import eu.kanade.tachiyomi.ui.stats.RecapScreenModel
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.manga.model.asMangaCover
import tachiyomi.domain.recap.model.ReadingRecap
import tachiyomi.domain.recap.model.RecapPeriod
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

fun LazyListScope.recapContent(
    result: RecapScreenModel.Result,
    onClickTitle: (Manga) -> Unit,
) {
    val recap = result.recap
    if (recap.chapters == 0) {
        item(key = "empty") {
            Text(
                text = stringResource(KMR.strings.recap_empty),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.padding.extraLarge),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    item(key = "overview") {
        SectionCard {
            Overview(recap = recap, previousChapters = result.previousChapters)
        }
    }
    item(key = "chart") {
        SectionCard(
            if (recap.period is RecapPeriod.Month) KMR.strings.recap_each_day else KMR.strings.recap_each_month,
        ) {
            ChaptersChart(recap)
        }
    }
    item(key = "titles") {
        SectionCard(KMR.strings.recap_top_titles) {
            result.topTitles.forEach { (manga, chapters) ->
                TopTitle(manga = manga, chapters = chapters, onClick = { onClickTitle(manga) })
            }
        }
    }
    if (result.topGenres.isNotEmpty()) {
        item(key = "genres") {
            SectionCard(KMR.strings.recap_top_genres) {
                TopGenres(result.topGenres)
            }
        }
    }
    item(key = "note") {
        Text(
            text = stringResource(KMR.strings.recap_note),
            modifier = Modifier.padding(
                horizontal = MaterialTheme.padding.extraLarge,
                vertical = MaterialTheme.padding.small,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Overview(recap: ReadingRecap, previousChapters: Int) {
    val context = LocalContext.current
    val difference = recap.chapters - previousChapters
    val isMonth = recap.period is RecapPeriod.Month
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium)) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = recap.chapters.toString(), style = MaterialTheme.typography.displayMedium)
            Text(
                text = stringResource(KMR.strings.recap_chapters_read),
                style = MaterialTheme.typography.titleMedium,
            )
            // The first month with history has nothing to be compared with
            if (previousChapters > 0 && difference != 0) {
                Text(
                    text = when {
                        difference > 0 && isMonth -> stringResource(KMR.strings.recap_more_than_last_month, difference)
                        difference > 0 -> stringResource(KMR.strings.recap_more_than_last_year, difference)
                        isMonth -> stringResource(KMR.strings.recap_fewer_than_last_month, -difference)
                        else -> stringResource(KMR.strings.recap_fewer_than_last_year, -difference)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row {
            StatsItem(
                recap.duration.toDurationString(context, fallback = stringResource(MR.strings.none)),
                stringResource(MR.strings.label_read_duration),
            )
            StatsItem(recap.titles.size.toString(), stringResource(KMR.strings.recap_titles))
            StatsItem(recap.activeDays.toString(), stringResource(KMR.strings.recap_active_days))
            StatsItem(recap.bestStreak.toString(), stringResource(KMR.strings.recap_best_streak))
        }
    }
}

/** Tapping a bar tells its number, which is that of the highest one until then. */
@Composable
private fun ChaptersChart(recap: ReadingRecap) {
    val highest = remember(recap) { recap.parts.max() }
    var selected by remember(recap) { mutableIntStateOf(recap.parts.indexOf(highest)) }
    val names = remember(recap.period) { recap.period.partNames() }

    Column {
        Text(
            text = stringResource(KMR.strings.recap_chart_value, names[selected], recap.parts[selected]),
            modifier = Modifier.padding(bottom = MaterialTheme.padding.small),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            recap.parts.forEachIndexed { index, chapters ->
                val description = stringResource(KMR.strings.recap_chart_value, names[index], chapters)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { selected = index },
                        )
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (chapters > 0) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 24.dp)
                                .fillMaxWidth()
                                .fillMaxHeight((chapters / highest.toFloat()).coerceAtLeast(MIN_BAR_HEIGHT))
                                .background(
                                    color = MaterialTheme.colorScheme.primary
                                        .copy(alpha = if (index == selected) 1f else UNSELECTED_ALPHA),
                                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                                ),
                        )
                    }
                }
            }
        }
        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            when (val period = recap.period) {
                is RecapPeriod.Month -> {
                    // A week for each label. The last one has the days that are left.
                    val weeks = (1..recap.parts.size).chunked(7)
                    weeks.forEach { days ->
                        AxisLabel(text = days.first().toString(), modifier = Modifier.weight(days.size.toFloat()))
                    }
                }
                is RecapPeriod.WholeYear -> period.monthNames(TextStyle.NARROW_STANDALONE).forEach { name ->
                    AxisLabel(text = name, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun AxisLabel(text: String, modifier: Modifier = Modifier, textAlign: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = modifier,
        textAlign = textAlign,
        maxLines = 1,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TopTitle(manga: Manga, chapters: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = MaterialTheme.padding.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Book(data = manga.asMangaCover(), modifier = Modifier.height(56.dp))
        Text(
            text = manga.title,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = stringResource(KMR.strings.recap_chapter_count, chapters),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TopGenres(genres: List<Pair<String, Int>>) {
    val highest = genres.maxOf { (_, chapters) -> chapters }
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
        genres.forEach { (name, chapters) ->
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                    Text(
                        text = name,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(KMR.strings.recap_chapter_count, chapters),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(chapters / highest.toFloat())
                        .height(8.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp),
                        ),
                )
            }
        }
    }
}

private fun RecapPeriod.partNames(): List<String> = when (this) {
    is RecapPeriod.Month -> {
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMd")
        val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        List(partCount) { start.plusDays(it.toLong()).format(formatter) }
    }
    is RecapPeriod.WholeYear -> monthNames(TextStyle.FULL_STANDALONE)
}

private fun RecapPeriod.WholeYear.monthNames(style: TextStyle): List<String> {
    return List(partCount) { start.plusMonths(it.toLong()).month.getDisplayName(style, Locale.getDefault()) }
}

/** So that a single chapter can be seen next to a day with a hundred. */
private const val MIN_BAR_HEIGHT = 0.03f
private const val UNSELECTED_ALPHA = 0.6f
