package tachiyomi.domain.backup.service

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class BackupPreferences(
    preferenceStore: PreferenceStore,
) {

    val backupInterval: Preference<Int> = preferenceStore.getInt("backup_interval", 12)

    val lastAutoBackupTimestamp: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_auto_backup_timestamp"),
        0L,
    )

    // KMK -->
    val showRestoringProgressBanner: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("pref_show_restoring_progress_banner_key"),
        true,
    )

    /** Key of [BackupEncryption], empty while encryption is turned off. */
    val backupKey: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("backup_encryption_key"),
        "",
    )

    // The sign-in to Google Drive stays on the phone, so these aren't part of backups
    val driveBackup: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("drive_backup"),
        false,
    )

    val lastDriveBackup: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("last_drive_backup"),
        0L,
    )

    /** What went wrong with the last try, empty if nothing did. */
    val driveBackupError: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("drive_backup_error"),
        "",
    )

    /** Random, only tells the backups of this phone apart from others. */
    val driveDeviceId: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("drive_backup_device_id"),
        "",
    )
    // KMK <--
}
