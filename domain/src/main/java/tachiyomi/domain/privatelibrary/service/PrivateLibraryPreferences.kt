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
