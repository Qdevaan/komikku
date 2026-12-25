package eu.kanade.presentation.more.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.stats.components.StatsItem
import kotlinx.coroutines.flow.flatMapLatest
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.readinggoal.service.ReadingGoal
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.SectionCard
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** With the private entries only while they're unlocked. */
@Composable
fun rememberReadingGoalProgress(): ReadingGoal.Progress {
    val readingGoal = remember { Injekt.get<ReadingGoal>() }
    val progress by remember {
        Injekt.get<PrivateLibraryLock>().isUnlocked.flatMapLatest { readingGoal.subscribe(includePrivate = it) }
    }
        .collectAsState(initial = remember { readingGoal.getProgress(includePrivate = false) })
    return progress
}

@Composable
internal fun LazyItemScope.ReadingGoalSection(onClick: () -> Unit) {
    val progress = rememberReadingGoalProgress()
    SectionCard(KMR.strings.reading_goal) {
        Column(modifier = Modifier.clickable(onClick = onClick)) {
            if (progress.goal > 0) {
                ReadingGoalProgress(progress)
            } else {
                Text(
                    text = stringResource(KMR.strings.reading_goal_set),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun ReadingGoalProgress(progress: ReadingGoal.Progress, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            StatsItem(
                "${progress.chaptersToday}/${progress.goal}",
                stringResource(KMR.strings.reading_goal_today),
            )
            StatsItem(
                progress.streak.toString(),
                stringResource(KMR.strings.reading_goal_streak),
            )
            StatsItem(
                progress.bestStreak.toString(),
                stringResource(KMR.strings.reading_goal_best_streak),
            )
        }
        LinearProgressIndicator(
            progress = { (progress.chaptersToday.toFloat() / progress.goal.coerceAtLeast(1)).coerceAtMost(1f) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
