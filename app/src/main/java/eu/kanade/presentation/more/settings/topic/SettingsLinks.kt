package eu.kanade.presentation.more.settings.topic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsEhScreen
import eu.kanade.presentation.more.settings.screen.SettingsMangadexScreen
import eu.kanade.presentation.privatelibrary.PrivateLibrarySettingsScreen
import eu.kanade.tachiyomi.ui.stats.ReadingGoalScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.i18n.sy.SYMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Ways to settings that are on other screens, so the pages and the search have them too. */
object SettingsLinks : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsLinks

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_settings

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val uiPreferences = remember { Injekt.get<UiPreferences>() }

        val accounts = buildList {
            if (SettingsEhScreen.isEnabled()) {
                add(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(SYMR.strings.pref_category_eh),
                        subtitle = stringResource(SYMR.strings.pref_ehentai_summary),
                        onClick = { navigator.push(SettingsEhScreen) },
                    ),
                )
            }
            if (SettingsMangadexScreen.isEnabled()) {
                add(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(SYMR.strings.pref_category_mangadex),
                        subtitle = stringResource(SYMR.strings.pref_mangadex_summary),
                        onClick = { navigator.push(SettingsMangadexScreen) },
                    ),
                )
            }
        }

        return listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(KMR.strings.pref_app_disguise),
                subtitle = stringResource(KMR.strings.setting_app_disguise_summary),
                onClick = { navigator.push(PrivateLibrarySettingsScreen()) },
            ),
            Preference.PreferenceItem.TextPreference(
                title = stringResource(KMR.strings.reading_goal_reminder),
                subtitle = stringResource(KMR.strings.reading_goal_reminder_summary),
                onClick = { navigator.push(ReadingGoalScreen()) },
            ),
            Preference.PreferenceGroup(
                title = stringResource(KMR.strings.settings_section_source_accounts),
                enabled = accounts.isNotEmpty(),
                preferenceItems = accounts.toImmutableList(),
            ),
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_settings),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.topicSettings,
                        title = stringResource(KMR.strings.pref_topic_settings),
                        subtitle = stringResource(KMR.strings.pref_topic_settings_summary),
                    ),
                ),
            ),
        )
    }
}
