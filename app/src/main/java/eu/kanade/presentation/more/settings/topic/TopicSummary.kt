package eu.kanade.presentation.more.settings.topic

import android.os.Environment
import android.text.format.Formatter
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What the most important settings of a page are set to now, or else what it has. */
@Composable
fun getTopicSummary(topic: SettingsTopic): String = when (topic) {
    SettingsTopic.LOOK -> {
        val themeMode by remember { Injekt.get<UiPreferences>().themeMode }.collectAsState()
        val theme = when (themeMode) {
            ThemeMode.LIGHT -> MR.strings.theme_light
            ThemeMode.DARK -> MR.strings.theme_dark
            ThemeMode.SYSTEM -> MR.strings.theme_system
        }
        val language = AppCompatDelegate.getApplicationLocales()[0]?.toLanguageTag().orEmpty()
        stringResource(
            KMR.strings.settings_look_summary,
            stringResource(theme),
            LocaleHelper.getLocalizedDisplayName(language),
        )
    }
    SettingsTopic.LIBRARY -> {
        val interval by remember { Injekt.get<LibraryPreferences>().autoUpdateInterval }.collectAsState()
        val frequency = when (interval) {
            0 -> null
            12 -> MR.strings.update_12hour
            24 -> MR.strings.update_24hour
            48 -> MR.strings.update_48hour
            72 -> MR.strings.update_72hour
            else -> MR.strings.update_weekly
        }
        if (frequency == null) {
            stringResource(KMR.strings.settings_library_summary_off)
        } else {
            stringResource(KMR.strings.settings_library_summary, stringResource(frequency))
        }
    }
    SettingsTopic.READER -> {
        val mode by remember { Injekt.get<ReaderPreferences>().defaultReadingMode }.collectAsState()
        stringResource(ReadingMode.fromPreference(mode).stringRes)
    }
    SettingsTopic.READER_GENERAL -> stringResource(KMR.strings.settings_reader_general_summary)
    SettingsTopic.READER_PAGED -> stringResource(KMR.strings.settings_reader_paged_summary)
    SettingsTopic.READER_LONG_STRIP -> stringResource(KMR.strings.settings_reader_long_strip_summary)
    SettingsTopic.READER_CONTROLS -> stringResource(KMR.strings.settings_reader_controls_summary)
    SettingsTopic.READER_PERFORMANCE -> stringResource(KMR.strings.settings_reader_performance_summary)
    SettingsTopic.DOWNLOADS -> {
        val onlyOverWifi by remember { Injekt.get<DownloadPreferences>().downloadOnlyOverWifi }.collectAsState()
        stringResource(if (onlyOverWifi) MR.strings.connected_to_wifi else KMR.strings.settings_downloads_summary_any)
    }
    SettingsTopic.SOURCES -> {
        val extensions by remember { Injekt.get<ExtensionManager>().installedExtensionsFlow }.collectAsState()
        stringResource(KMR.strings.settings_sources_summary, extensions.size)
    }
    SettingsTopic.PRIVACY -> {
        val isLocked by remember { Injekt.get<SecurityPreferences>().useAuthenticator }.collectAsState()
        stringResource(
            if (isLocked) KMR.strings.settings_privacy_summary_on else KMR.strings.settings_privacy_summary_off,
        )
    }
    SettingsTopic.BACKUP -> {
        val preferences = remember { Injekt.get<BackupPreferences>() }
        val interval by preferences.backupInterval.collectAsState()
        val last by preferences.lastAutoBackupTimestamp.collectAsState()
        if (interval == 0) {
            stringResource(KMR.strings.settings_backup_summary_off)
        } else {
            stringResource(KMR.strings.settings_backup_summary, relativeTimeSpanString(last))
        }
    }
    SettingsTopic.ACCOUNTS -> {
        val trackerManager = remember { Injekt.get<TrackerManager>() }
        val trackers by remember { trackerManager.loggedInTrackersFlow() }
            .collectAsState(trackerManager.loggedInTrackers())
        if (trackers.isEmpty()) {
            stringResource(KMR.strings.settings_accounts_summary_none)
        } else {
            trackers.joinToString { it.name }
        }
    }
    SettingsTopic.STORAGE -> {
        val context = LocalContext.current
        val freeSpace by produceState<String?>(null) {
            value = withIOContext {
                DiskUtil.getAvailableStorageSpace(Environment.getDataDirectory())
                    .takeIf { it >= 0 }
                    ?.let { Formatter.formatShortFileSize(context, it) }
            }
        }
        freeSpace?.let { stringResource(KMR.strings.settings_storage_summary_free, it) }
            ?: stringResource(KMR.strings.settings_storage_summary)
    }
    SettingsTopic.NOTIFICATIONS -> stringResource(KMR.strings.settings_notifications_summary)
    SettingsTopic.ADVANCED -> stringResource(KMR.strings.settings_advanced_summary)
}
