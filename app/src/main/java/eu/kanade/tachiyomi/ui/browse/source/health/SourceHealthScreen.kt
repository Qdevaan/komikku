package eu.kanade.tachiyomi.ui.browse.source.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import mihon.feature.migration.config.MigrationConfigScreen
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

class SourceHealthScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { SourceHealthScreenModel() }
        val state by screenModel.state.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.action_check_sources),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            if (state.isLoading) {
                LoadingScreen(Modifier.padding(contentPadding))
                return@Scaffold
            }
            ScrollbarLazyColumn(contentPadding = contentPadding) {
                item(key = "summary") {
                    Summary(
                        state = state,
                        onClickStart = screenModel::start,
                        onClickStop = screenModel::stop,
                        onClickTurnOffBroken = { screenModel.turnOff(state.brokenSources) },
                        onClickMoveTitles = { navigator.push(MigrationConfigScreen(state.titleIdsToMove)) },
                    )
                }
                items(
                    items = state.sortedSources,
                    key = { it.id },
                ) { source ->
                    SourceItem(
                        source = source,
                        health = state.health[source.id],
                        isTurnedOff = source.id in state.turnedOffIds,
                        onClickItem = { navigator.push(BrowseSourceScreen(source.id, null)) },
                        onClickTurnOff = { screenModel.turnOff(listOf(source)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Summary(
    state: SourceHealthScreenModel.State,
    onClickStart: () -> Unit,
    onClickStop: () -> Unit,
    onClickTurnOffBroken: () -> Unit,
    onClickMoveTitles: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MaterialTheme.padding.medium),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = when {
                state.isRunning ->
                    stringResource(KMR.strings.source_health_progress, state.checkedCount, state.sources.size)
                state.isOffline -> stringResource(KMR.strings.source_health_offline)
                state.checkedCount > 0 ->
                    stringResource(KMR.strings.source_health_result, state.workingCount, state.checkedCount)
                else -> stringResource(KMR.strings.source_health_info, state.sources.size)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.isRunning) {
            LinearProgressIndicator(
                progress = { state.checkedCount.toFloat() / state.sources.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.isRunning) {
                OutlinedButton(onClick = onClickStop) {
                    Text(text = stringResource(KMR.strings.source_health_stop))
                }
            } else {
                Button(onClick = onClickStart, enabled = state.sources.isNotEmpty()) {
                    Text(text = stringResource(KMR.strings.source_health_start))
                }
                if (state.titleIdsToMove.isNotEmpty()) {
                    OutlinedButton(onClick = onClickMoveTitles) {
                        Text(text = stringResource(KMR.strings.source_health_move_titles, state.titleIdsToMove.size))
                    }
                }
                if (state.brokenSources.isNotEmpty()) {
                    OutlinedButton(onClick = onClickTurnOffBroken) {
                        Text(text = stringResource(KMR.strings.source_health_turn_off_broken, state.brokenSources.size))
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceItem(
    source: Source,
    health: SourceHealth?,
    isTurnedOff: Boolean,
    onClickItem: () -> Unit,
    onClickTurnOff: () -> Unit,
) {
    Column {
        BaseSourceItem(
            source = source,
            onClickItem = onClickItem,
            action = {
                val hasProblem = health is SourceHealth.Broken || health == SourceHealth.Empty ||
                    health == SourceHealth.TimedOut || health == SourceHealth.Blocked
                when {
                    isTurnedOff -> Text(
                        text = stringResource(KMR.strings.source_health_turned_off),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    hasProblem -> TextButton(onClick = onClickTurnOff) {
                        Text(text = stringResource(KMR.strings.source_health_turn_off))
                    }
                }
            },
        )
        val status = when (health) {
            is SourceHealth.Broken -> health.reason ?: stringResource(KMR.strings.source_health_site_gone)
            SourceHealth.Empty -> stringResource(KMR.strings.source_health_empty)
            SourceHealth.TimedOut -> stringResource(KMR.strings.source_health_timed_out)
            SourceHealth.Blocked -> stringResource(KMR.strings.source_health_blocked)
            SourceHealth.Checking -> stringResource(KMR.strings.source_health_checking)
            SourceHealth.Working -> stringResource(KMR.strings.source_health_working)
            SourceHealth.Waiting, null -> null
        }
        if (status != null) {
            Text(
                text = status,
                color = when (health) {
                    is SourceHealth.Broken, SourceHealth.Empty -> MaterialTheme.colorScheme.error
                    SourceHealth.Working -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
            )
        }
    }
}
