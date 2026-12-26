package eu.kanade.presentation.more.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.bulk.BulkExtensionInstaller
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.ui.library.duplicates.normalizeTitle
import mihon.domain.extension.interactor.GetExtensionStoreCountAsFlow
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Offers a few well-known sources, instead of leaving a new user with a list of hundreds. */
internal class SourcesStep(
    private val onAddStore: () -> Unit,
) : OnboardingStep {

    /** Sources can be added later too. */
    override val isComplete: Boolean = true

    private val extensionManager: ExtensionManager = Injekt.get()
    private val installer: BulkExtensionInstaller = Injekt.get()
    private val uiPreferences: UiPreferences = Injekt.get()
    private val getStoreCount: GetExtensionStoreCountAsFlow = Injekt.get()

    @Composable
    override fun Content() {
        val storeCount by remember { getStoreCount() }.collectAsState(initial = null)
        val available by extensionManager.availableExtensionsFlow.collectAsState(initial = emptyList())
        val installState by installer.state.collectAsState()
        var isLoading by remember { mutableStateOf(true) }
        var unselected by remember { mutableStateOf(emptySet<String>()) }

        LaunchedEffect(storeCount) {
            if ((storeCount ?: return@LaunchedEffect) == 0L) return@LaunchedEffect
            isLoading = true
            extensionManager.findAvailableExtensions()
            isLoading = false
        }

        Column(
            modifier = Modifier.padding(MaterialTheme.padding.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            if (storeCount == 0L) {
                Text(text = stringResource(KMR.strings.onboarding_sources_no_store))
                Button(onClick = onAddStore, modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(KMR.strings.onboarding_action_add_store))
                }
                return@Column
            }

            val suggestions = remember(available, installState?.isRunning) {
                val tastes = uiPreferences.readingTastes.get()
                installer.findExtensions(onlyEnabledLanguages = true, includeNsfw = false)
                    .suggestFor(ReadingTaste.entries.filterTo(HashSet()) { it.name in tastes })
            }
            val state = installState
            when {
                state?.isRunning == true -> {
                    Text(text = stringResource(KMR.strings.onboarding_sources_installing, state.done, state.total))
                    LinearProgressIndicator(
                        progress = { state.done.toFloat() / state.total },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                suggestions.isNotEmpty() -> {
                    Text(text = stringResource(KMR.strings.onboarding_sources_info))
                    suggestions.forEach { extension ->
                        val isSelected = extension.pkgName !in unselected
                        SuggestionRow(
                            extension = extension,
                            isSelected = isSelected,
                            onChange = {
                                unselected = if (it) unselected - extension.pkgName else unselected + extension.pkgName
                            },
                        )
                    }
                    Button(
                        onClick = { installer.start(suggestions.filter { it.pkgName !in unselected }) },
                        enabled = suggestions.any { it.pkgName !in unselected },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(KMR.strings.onboarding_action_install_sources))
                    }
                }
                isLoading && available.isEmpty() -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                state != null -> Text(text = stringResource(KMR.strings.onboarding_sources_done, state.installed))
                else -> {
                    Text(text = stringResource(KMR.strings.onboarding_sources_none))
                    OutlinedButton(onClick = onAddStore, modifier = Modifier.fillMaxWidth()) {
                        Text(text = stringResource(KMR.strings.onboarding_action_add_store))
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    extension: Extension.Available,
    isSelected: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = isSelected, onCheckedChange = null)
        Text(text = extension.name, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Well-known sources that suit [tastes], in the order of the list below. They're mostly the publishers' own, which don't
 * disappear overnight.
 */
internal fun List<Extension.Available>.suggestFor(tastes: Set<ReadingTaste>): List<Extension.Available> {
    val names = SUGGESTED_SOURCES
        .filter { (_, suits) -> tastes.isEmpty() || suits.any { it in tastes } }
        .map { (name, _) -> normalizeTitle(name) }
    val byName = associateBy { normalizeTitle(it.name) }
    return names.mapNotNull { byName[it] }.distinct()
}

private val SUGGESTED_SOURCES = listOf(
    "MangaDex" to setOf(ReadingTaste.MANGA, ReadingTaste.WEBTOON),
    "MANGA Plus by SHUEISHA" to setOf(ReadingTaste.MANGA),
    "Webtoons.com" to setOf(ReadingTaste.WEBTOON, ReadingTaste.COMIC),
    "Tapas" to setOf(ReadingTaste.WEBTOON, ReadingTaste.COMIC),
    "Tapastic" to setOf(ReadingTaste.WEBTOON, ReadingTaste.COMIC),
    "Comikey" to setOf(ReadingTaste.MANGA, ReadingTaste.WEBTOON),
    "K Manga" to setOf(ReadingTaste.MANGA),
    "Manga UP!" to setOf(ReadingTaste.MANGA),
    "VIZ" to setOf(ReadingTaste.MANGA),
    "Pepper&Carrot" to setOf(ReadingTaste.COMIC),
    "xkcd" to setOf(ReadingTaste.COMIC),
)
