package eu.kanade.presentation.more.settings.topic

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

/** Something about how the app is set up that can go wrong later. The most important ones go first. */
enum class SetupIssue(val titleRes: StringResource, val summaryRes: StringResource, val topic: SettingsTopic) {
    NO_STORAGE(KMR.strings.setup_no_storage, KMR.strings.setup_no_storage_summary, SettingsTopic.STORAGE),
    LOW_STORAGE(KMR.strings.setup_low_storage, KMR.strings.setup_low_storage_summary, SettingsTopic.DOWNLOADS),
    NO_BACKUPS(KMR.strings.setup_no_backups, KMR.strings.setup_no_backups_summary, SettingsTopic.BACKUP),
    OPEN_BACKUPS(KMR.strings.setup_open_backups, KMR.strings.setup_open_backups_summary, SettingsTopic.BACKUP),
    NO_NOTIFICATIONS(
        KMR.strings.setup_no_notifications,
        KMR.strings.setup_no_notifications_summary,
        SettingsTopic.NOTIFICATIONS,
    ),
    BATTERY_LIMITS(
        KMR.strings.setup_battery_limits,
        KMR.strings.setup_battery_limits_summary,
        SettingsTopic.NOTIFICATIONS,
    ),
}

/**
 * @property freeSpace In bytes, or negative if it isn't known.
 * @property updatesInBackground Whether there is anything that battery limits can stop.
 */
data class SetupState(
    val hasStorageLocation: Boolean,
    val freeSpace: Long,
    val backsUpAutomatically: Boolean,
    val encryptsBackups: Boolean,
    val canNotify: Boolean,
    val hasBatteryLimits: Boolean,
    val updatesInBackground: Boolean,
) {
    /** @param ignored Names of the issues that the user doesn't want to see. */
    fun findIssues(ignored: Set<String> = emptySet()): List<SetupIssue> {
        return SetupIssue.entries.filter { issue ->
            issue.name !in ignored && when (issue) {
                SetupIssue.NO_STORAGE -> !hasStorageLocation
                SetupIssue.LOW_STORAGE -> freeSpace in 0..<LOW_STORAGE_BYTES
                SetupIssue.NO_BACKUPS -> !backsUpAutomatically
                SetupIssue.OPEN_BACKUPS -> backsUpAutomatically && !encryptsBackups
                SetupIssue.NO_NOTIFICATIONS -> !canNotify
                SetupIssue.BATTERY_LIMITS -> hasBatteryLimits && updatesInBackground
            }
        }
    }

    companion object {
        const val LOW_STORAGE_BYTES = 1L shl 30
    }
}
