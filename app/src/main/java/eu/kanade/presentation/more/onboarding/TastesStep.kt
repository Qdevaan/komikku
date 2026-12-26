package eu.kanade.presentation.more.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What the user likes to read. Decides how pages turn and which sources are suggested. */
enum class ReadingTaste(val titleRes: StringResource) {
    MANGA(KMR.strings.taste_manga),
    WEBTOON(KMR.strings.taste_webtoon),
    COMIC(KMR.strings.taste_comic),
}

/** Null when it can't be the same for everything the user likes. The app then keeps its own choice. */
internal fun Set<ReadingTaste>.toReadingMode(): ReadingMode? = when (singleOrNull()) {
    ReadingTaste.MANGA -> ReadingMode.RIGHT_TO_LEFT
    ReadingTaste.WEBTOON -> ReadingMode.WEBTOON
    ReadingTaste.COMIC -> ReadingMode.LEFT_TO_RIGHT
    null -> null
}

internal class TastesStep : OnboardingStep {

    override val isComplete: Boolean = true

    private val sourcePreferences: SourcePreferences = Injekt.get()
    private val readerPreferences: ReaderPreferences = Injekt.get()
    private val uiPreferences: UiPreferences = Injekt.get()

    @Composable
    override fun Content() {
        val languages by sourcePreferences.enabledLanguages.collectAsState()
        val tastes by uiPreferences.readingTastes.collectAsState()
        val showNsfwSource by sourcePreferences.showNsfwSource.collectAsState()
        // The ones that are on already, such as the language of the phone, go first
        val choices = remember {
            (sourcePreferences.enabledLanguages.get().filter { it != ALL_LANGUAGES }.sorted() + LANGUAGES).distinct()
        }

        Column(
            modifier = Modifier.padding(MaterialTheme.padding.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            Text(
                text = stringResource(KMR.strings.onboarding_languages),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                choices.forEach { language ->
                    FilterChip(
                        selected = language in languages,
                        onClick = {
                            sourcePreferences.enabledLanguages.set(
                                if (language in languages) languages - language else languages + language,
                            )
                        },
                        label = { Text(text = LocaleHelper.getLocalizedDisplayName(language)) },
                    )
                }
            }

            Text(
                text = stringResource(KMR.strings.onboarding_tastes),
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                ReadingTaste.entries.forEach { taste ->
                    FilterChip(
                        selected = taste.name in tastes,
                        onClick = {
                            val names = if (taste.name in tastes) tastes - taste.name else tastes + taste.name
                            uiPreferences.readingTastes.set(names)
                            val mode = ReadingTaste.entries.filterTo(HashSet()) { it.name in names }.toReadingMode()
                            if (mode == null) {
                                readerPreferences.defaultReadingMode.delete()
                            } else {
                                readerPreferences.defaultReadingMode.set(mode.flagValue)
                            }
                        },
                        label = { Text(text = stringResource(taste.titleRes)) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(KMR.strings.onboarding_show_nsfw),
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = showNsfwSource, onCheckedChange = sourcePreferences.showNsfwSource::set)
            }
        }
    }

    private companion object {
        const val ALL_LANGUAGES = "all"
        val LANGUAGES = listOf(
            "en", "es", "pt-BR", "fr", "de", "it", "id", "vi", "tr", "ru", "pl", "ar", "th", "ja", "ko", "zh",
        )
    }
}
