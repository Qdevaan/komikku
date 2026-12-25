package eu.kanade.tachiyomi.ui.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.stats.ReadingGoalProgress
import eu.kanade.presentation.more.stats.rememberReadingGoalProgress
import eu.kanade.presentation.util.Screen
import tachiyomi.domain.readinggoal.service.ReadingGoalPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class ReadingGoalScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val preferences = remember { Injekt.get<ReadingGoalPreferences>() }
        val goal by preferences.dailyGoal.collectAsState()
        val remind by preferences.remind.collectAsState()
        val reminderHour by preferences.reminderHour.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.reading_goal),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (goal > 0) {
                    ReadingGoalProgress(
                        progress = rememberReadingGoalProgress(),
                        modifier = Modifier.padding(MaterialTheme.padding.medium),
                    )
                }
                val goalNames = GOALS.associateWith {
                    if (it == 0) {
                        stringResource(MR.strings.off)
                    } else {
                        stringResource(KMR.strings.reading_goal_chapters, it)
                    }
                }
                ListPreferenceWidget(
                    value = goal,
                    title = stringResource(KMR.strings.reading_goal_daily),
                    subtitle = goalNames[goal],
                    icon = null,
                    entries = goalNames,
                    onValueChange = preferences.dailyGoal::set,
                )
                if (goal > 0) {
                    SwitchPreferenceWidget(
                        title = stringResource(KMR.strings.reading_goal_reminder),
                        subtitle = stringResource(KMR.strings.reading_goal_reminder_summary),
                        checked = remind,
                        onCheckedChanged = preferences.remind::set,
                    )
                    if (remind) {
                        val hourNames = remember {
                            val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                            (0..23).associateWith { LocalTime.of(it, 0).format(format) }
                        }
                        ListPreferenceWidget(
                            value = reminderHour,
                            title = stringResource(KMR.strings.reading_goal_reminder_time),
                            subtitle = hourNames[reminderHour],
                            icon = null,
                            entries = hourNames,
                            onValueChange = preferences.reminderHour::set,
                        )
                    }
                }
            }
        }
    }
}

private val GOALS = listOf(0, 1, 2, 3, 5, 10, 20, 30)
