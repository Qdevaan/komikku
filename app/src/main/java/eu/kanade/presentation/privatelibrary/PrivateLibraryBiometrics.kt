package eu.kanade.presentation.privatelibrary

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.kmk.KMR

/**
 * Whether a fingerprint or face can be used. Unlike the app lock, this doesn't accept the phone's own PIN or pattern,
 * because someone who knows it could open the private library then.
 */
fun Context.canUsePrivateLibraryBiometrics(): Boolean {
    return BiometricManager.from(this).canAuthenticate(Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS
}

/** Whether the phone has a fingerprint or face scanner that isn't set up yet. */
fun Context.hasUnusedBiometrics(): Boolean {
    return BiometricManager.from(this).canAuthenticate(Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
}

fun FragmentActivity.showPrivateLibraryBiometricPrompt(onSuccess: () -> Unit) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }
    }
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(stringResource(KMR.strings.private_library_unlock))
        .setNegativeButtonText(stringResource(KMR.strings.private_library_use_password))
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK)
        .build()
    BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback).authenticate(info)
}
