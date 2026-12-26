package eu.kanade.presentation.more.settings.topic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceItem
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Searches the settings of all pages. Most of them can be changed right there. */
class SettingsFinderScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val focusManager = LocalFocusManager.current
        val focusRequester = remember { FocusRequester() }
        val listState = rememberLazyListState()
        val textFieldState = rememberTextFieldState()
        val query = textFieldState.text.toString().trim()

        val recentSearches = remember { Injekt.get<UiPreferences>().recentSettingsSearches }
        val recent by recentSearches.collectAsState()
        val saveQuery = {
            if (query.isNotEmpty()) {
                val others = recentSearches.get().filterNot { it.equals(query, ignoreCase = true) }
                recentSearches.set((listOf(query) + others).take(MAX_RECENT))
            }
        }

        val entries = getSettingEntries(rememberSettingsLayout(), SettingsSource.entries)
            .filter { it.item.enabled && it.item !is Preference.PreferenceItem.InfoPreference }
        val candidates = entries.map { it.toCandidate() }
        val results = remember(query, candidates) {
            candidates.indices
                .map { it to SettingsMatcher.score(query, candidates[it]) }
                .filter { (_, score) -> score > 0 }
                .sortedByDescending { (_, score) -> score }
                .map { (index, _) -> index }
        }

        // Not when coming back from a result
        var isOpened by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (!isOpened) focusRequester.requestFocus()
            isOpened = true
        }
        LaunchedEffect(listState.isScrollInProgress) {
            if (listState.isScrollInProgress) focusManager.clearFocus()
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    titleContent = {
                        BasicTextField(
                            state = textFieldState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                            textStyle = MaterialTheme.typography.bodyLarge
                                .copy(color = MaterialTheme.colorScheme.onSurface),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            onKeyboardAction = {
                                saveQuery()
                                focusManager.clearFocus()
                            },
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorator = { innerTextField ->
                                Box {
                                    if (textFieldState.text.isEmpty()) {
                                        Text(
                                            text = stringResource(MR.strings.action_search_settings),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyLarge,
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                    },
                    navigateUp = getNavigateUp(),
                    actions = {
                        if (textFieldState.text.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    textFieldState.clearText()
                                    focusRequester.requestFocus()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(MR.strings.action_reset),
                                )
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            if (query.isNotEmpty() && results.isEmpty()) {
                EmptyScreen(stringResource(MR.strings.no_results_found))
                return@Scaffold
            }
            SettingActions(entries) {
                ScrollbarLazyColumn(state = listState, contentPadding = contentPadding) {
                    if (query.isEmpty()) {
                        items(recent, key = { "recent-$it" }) { search ->
                            TextPreferenceWidget(
                                title = search,
                                icon = Icons.Outlined.History,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onPreferenceClick = { textFieldState.setTextAndPlaceCursorAtEnd(search) },
                            )
                        }
                        if (recent.isNotEmpty()) {
                            item(key = "clear") {
                                TextButton(
                                    onClick = { recentSearches.delete() },
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                ) {
                                    Text(text = stringResource(KMR.strings.settings_clear_recent))
                                }
                            }
                        }
                    } else {
                        items(results.map(entries::get), key = { it.id }) { entry ->
                            Result(
                                entry = entry,
                                place = getPlaceName(entry),
                                onOpen = {
                                    saveQuery()
                                    SearchableSettings.highlightKey = entry.item.title
                                    navigator.push(entry.getPage())
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Result(entry: SettingEntry, place: String, onOpen: () -> Unit) {
    Column {
        Text(
            text = place,
            modifier = Modifier.padding(start = PrefsHorizontalPadding, end = PrefsHorizontalPadding, top = 12.dp),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
        )
        if (entry.item.canChangeInResults) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    PreferenceItem(item = entry.item, highlightKey = null)
                }
                IconButton(onClick = onOpen) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = stringResource(KMR.strings.settings_open_page),
                    )
                }
            }
        } else {
            // What these do can't always be undone, so it's better to see them on their page first
            TextPreferenceWidget(
                modifier = Modifier.settingLongPress(entry.item),
                title = entry.item.title,
                subtitle = entry.item.subtitle,
                onPreferenceClick = onOpen,
            )
        }
    }
}

private val Preference.PreferenceItem<*, *>.canChangeInResults: Boolean
    get() = when (this) {
        is Preference.PreferenceItem.TextPreference,
        is Preference.PreferenceItem.CustomPreference,
        is Preference.PreferenceItem.InfoPreference,
        -> false
        else -> true
    }

@Composable
private fun SettingEntry.toCandidate(): SettingsMatcher.Candidate {
    return SettingsMatcher.Candidate(
        title = when (item) {
            is Preference.PreferenceItem.TrackerPreference -> item.tracker.name
            else -> item.title
        },
        summary = item.subtitle?.toString().orEmpty(),
        place = getPlaceName(this),
        keywords = keywords,
    )
}

/** The page and heading that it's under, such as "Reader › Paged › Zoom". */
@Composable
private fun getPlaceName(entry: SettingEntry): String {
    return listOfNotNull(
        entry.topic?.parent?.let { stringResource(it.titleRes) },
        stringResource(entry.topic?.titleRes ?: entry.source.screen.getTitleRes()),
        entry.section,
    ).distinct().joinToString(" › ")
}

private const val MAX_RECENT = 8
