package eu.kanade.presentation.more.settings.topic

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR

/**
 * A page of the settings.
 *
 * @property parent The page that links to this one, or null if the main page of the settings does.
 * @property isExpert Has nothing to show unless all settings are shown.
 */
enum class SettingsTopic(
    val titleRes: StringResource,
    val icon: ImageVector,
    val parent: SettingsTopic? = null,
    val isExpert: Boolean = false,
) {
    LOOK(KMR.strings.settings_look, Icons.Outlined.Palette),
    LIBRARY(KMR.strings.settings_library, Icons.Outlined.CollectionsBookmark),
    READER(MR.strings.pref_category_reader, Icons.AutoMirrored.Outlined.ChromeReaderMode),
    READER_GENERAL(KMR.strings.settings_reader_general, Icons.Outlined.Tune, READER),
    READER_PAGED(MR.strings.pager_viewer, Icons.Outlined.ViewCarousel, READER),
    READER_LONG_STRIP(MR.strings.webtoon_viewer, Icons.Outlined.ViewDay, READER),
    READER_CONTROLS(KMR.strings.settings_reader_controls, Icons.Outlined.TouchApp, READER),
    READER_PERFORMANCE(KMR.strings.settings_reader_performance, Icons.Outlined.Speed, READER, isExpert = true),
    DOWNLOADS(MR.strings.pref_category_downloads, Icons.Outlined.GetApp),
    SOURCES(KMR.strings.settings_sources, Icons.Outlined.Explore),
    PRIVACY(KMR.strings.settings_privacy, Icons.Outlined.Security),
    BACKUP(KMR.strings.settings_backup, Icons.Outlined.Backup),
    ACCOUNTS(KMR.strings.settings_accounts, Icons.Outlined.AccountCircle),
    STORAGE(KMR.strings.settings_storage, Icons.Outlined.Storage),
    NOTIFICATIONS(KMR.strings.settings_notifications, Icons.Outlined.Notifications),
    ADVANCED(MR.strings.pref_category_advanced, Icons.Outlined.Code),
}
