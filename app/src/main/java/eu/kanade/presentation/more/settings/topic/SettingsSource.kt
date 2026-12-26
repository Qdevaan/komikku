package eu.kanade.presentation.more.settings.topic

import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.screen.SettingsAdvancedScreen
import eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen
import eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen
import eu.kanade.presentation.more.settings.screen.SettingsConnectionScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.SettingsDiscordScreen
import eu.kanade.presentation.more.settings.screen.SettingsDownloadScreen
import eu.kanade.presentation.more.settings.screen.SettingsEhScreen
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsMangadexScreen
import eu.kanade.presentation.more.settings.screen.SettingsReaderScreen
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.SettingsTrackingScreen

/**
 * The screens of Komikku that the pages get their settings from.
 *
 * @property home The page for the settings that [SettingsLayout] doesn't put anywhere else. Null if the screen itself
 * is still used as a page.
 */
enum class SettingsSource(private val getScreen: () -> SearchableSettings, val home: SettingsTopic?) {
    APPEARANCE({ SettingsAppearanceScreen }, SettingsTopic.LOOK),
    LIBRARY({ SettingsLibraryScreen }, SettingsTopic.LIBRARY),
    READER({ SettingsReaderScreen }, SettingsTopic.READER_GENERAL),
    DOWNLOADS({ SettingsDownloadScreen }, SettingsTopic.DOWNLOADS),
    TRACKING({ SettingsTrackingScreen }, SettingsTopic.ACCOUNTS),
    CONNECTIONS({ SettingsConnectionScreen }, SettingsTopic.ACCOUNTS),
    BROWSE({ SettingsBrowseScreen }, SettingsTopic.SOURCES),
    DATA({ SettingsDataScreen }, SettingsTopic.BACKUP),
    SECURITY({ SettingsSecurityScreen }, SettingsTopic.PRIVACY),
    ADVANCED({ SettingsAdvancedScreen }, SettingsTopic.ADVANCED),
    LINKS({ SettingsLinks }, SettingsTopic.LOOK),
    E_HENTAI({ SettingsEhScreen }, null),
    MANGADEX({ SettingsMangadexScreen }, null),
    DISCORD({ SettingsDiscordScreen }, null),
    ;

    val screen: SearchableSettings
        get() = getScreen()
}
