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

    // App state keys are never written to backups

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
    }
}
