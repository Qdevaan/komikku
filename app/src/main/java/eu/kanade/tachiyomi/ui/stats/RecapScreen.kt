package eu.kanade.tachiyomi.ui.stats

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.ListPlaceholder
import eu.kanade.presentation.more.stats.recapContent
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.recap.model.RecapPeriod
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What was read in a month or a year. */
class RecapScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { RecapScreenModel() }
        val state by screenModel.state.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.label_recap),
                    navigateUp = navigator::pop,
                    actions = {
                        AppBarActions(
                            persistentListOf(
                                AppBar.Action(
                                    title = stringResource(MR.strings.label_stats),
                                    icon = Icons.Outlined.QueryStats,
                                    onClick = { navigator.push(StatsScreen()) },
                                ),
                            ),
                        )
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            ScrollbarLazyColumn(contentPadding = contentPadding) {
                item(key = "period") {
                    val isMonth = state.period is RecapPeriod.Month
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaterialTheme.padding.medium),
                    ) {
                        SegmentedButton(
                            selected = isMonth,
                            onClick = { if (!isMonth) screenModel.showMonths() },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text(text = stringResource(KMR.strings.recap_month))
                        }
                        SegmentedButton(
                            selected = !isMonth,
                            onClick = { if (isMonth) screenModel.showYears() },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text(text = stringResource(KMR.strings.recap_year))
                        }
                    }
                }
                item(key = "switcher") {
                    PeriodSwitcher(
                        period = state.period,
                        hasNext = state.hasNext,
                        onChange = screenModel::show,
                    )
                }
                val result = state.result
                if (result == null) {
                    item(key = "loading") { ListPlaceholder() }
                } else {
                    recapContent(
                        result = result,
                        onClickTitle = { navigator.push(MangaScreen(it.id)) },
                    )
                }
            }
        }
    }

    @Composable
    private fun PeriodSwitcher(
        period: RecapPeriod,
        hasNext: Boolean,
        onChange: (RecapPeriod) -> Unit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MaterialTheme.padding.small),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onChange(period.previous) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = stringResource(KMR.strings.recap_earlier),
                )
            }
            val name = remember(period) {
                val pattern = when (period) {
                    is RecapPeriod.Month -> DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMy")
                    is RecapPeriod.WholeYear -> "y"
                }
                period.start.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
            }
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(onClick = { onChange(period.next) }, enabled = hasNext) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = stringResource(KMR.strings.recap_later),
                )
            }
        }
    }
}
