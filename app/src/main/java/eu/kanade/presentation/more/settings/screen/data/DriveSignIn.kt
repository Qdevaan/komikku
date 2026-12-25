package eu.kanade.presentation.more.settings.screen.data

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.data.backup.drive.GoogleDriveAuth
import eu.kanade.tachiyomi.data.backup.drive.driveErrorMessage
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * @param onSignedIn Called right away if the app already has access to Google Drive.
 * @return Starts the sign-in.
 */
@Composable
fun rememberDriveSignIn(onSignedIn: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { Injekt.get<GoogleDriveAuth>() }
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)

    fun showError(error: Exception) {
        auth.logcat(LogPriority.ERROR, error) { "Failed to sign in to Google Drive" }
        context.toast(context.driveErrorMessage(error))
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        try {
            if (auth.finishSignIn(result.data)) {
                currentOnSignedIn()
            } else {
                context.toast(KMR.strings.drive_backup_not_signed_in)
            }
        } catch (e: Exception) {
            showError(e)
        }
    }

    return {
        scope.launch {
            try {
                val screen = auth.startSignIn()
                if (screen == null) {
                    currentOnSignedIn()
                } else {
                    launcher.launch(IntentSenderRequest.Builder(screen.intentSender).build())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e)
            }
        }
    }
}
