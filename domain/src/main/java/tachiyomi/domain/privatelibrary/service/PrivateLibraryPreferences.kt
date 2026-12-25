package tachiyomi.domain.privatelibrary.service

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class PrivateLibraryPreferences(
    preferenceStore: PreferenceStore,
) {

    /**
     * Included in backups on purpose: without it, restoring a backup would put the private entries in the main library.
     */
    val entries: Preference<Set<String>> = preferenceStore.getStringSet(ENTRIES_PREF_KEY, emptySet())

    /**
     * Entries that were moved to the main library by hand, so they aren't made private automatically again.
     */
    val keptPublicEntries: Preference<Set<String>> = preferenceStore.getStringSet(
        KEPT_PUBLIC_PREF_KEY,
        emptySet(),
    )

    /** Makes entries that are or may be 18+ private when they're added or read. */
    val autoPrivateNsfw: Preference<Boolean> = preferenceStore.getBoolean("private_library_auto_nsfw", true)

    /** Ids of the sources whose entries become private when they're added or read. */
    val autoPrivateSources: Preference<Set<String>> = preferenceStore.getStringSet(
        "private_library_auto_sources",
        emptySet(),
    )

    val shakeToHide: Preference<Boolean> = preferenceStore.getBoolean("private_library_shake_to_hide", true)

    /** Gives the download folders of private entries a name that doesn't tell the title. */
    val hideDownloads: Preference<Boolean> = preferenceStore.getBoolean("private_library_hide_downloads", false)

    /** Saves the downloads of private entries as archives with the CBZ password. */
    val lockDownloads: Preference<Boolean> = preferenceStore.getBoolean("private_library_lock_downloads", false)

    /** Makes a second automatic backup with only the private entries. It's skipped while backups aren't encrypted. */
    val separateBackup: Preference<Boolean> = preferenceStore.getBoolean("private_library_separate_backup", false)

    // App state keys are never written to backups

    /** Minutes that the private library stays unlocked after leaving the app. */
    val lockDelayMinutes: Preference<Int> = preferenceStore.getInt(
        Preference.appStateKey("private_library_lock_delay"),
        0,
    )

    val passwordHash: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("private_library_password"),
        "",
    )

    /** Hash of a second password that opens an empty Private tab, or empty if there is none. */
    val decoyPasswordHash: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("private_library_decoy_password"),
        "",
    )

    /** Times of the wrong passwords that the user wasn't told about yet, separated by commas. */
    val wrongAttempts: Preference<String> = preferenceStore.getString(
        Preference.appStateKey("private_library_wrong_attempts"),
        "",
    )

    val useBiometrics: Preference<Boolean> = preferenceStore.getBoolean(
        Preference.appStateKey("private_library_biometrics"),
        false,
    )

    val failedAttempts: Preference<Int> = preferenceStore.getInt(
        Preference.appStateKey("private_library_failed_attempts"),
        0,
    )

    val lastFailedAttempt: Preference<Long> = preferenceStore.getLong(
        Preference.appStateKey("private_library_last_failed_attempt"),
        0,
    )

    companion object {
        const val ENTRIES_PREF_KEY = "private_library_entries"
        const val KEPT_PUBLIC_PREF_KEY = "private_library_kept_public"
    }
}
