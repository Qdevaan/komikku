package eu.kanade.tachiyomi.data.backup.drive

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Gets access to Google Drive through the Google account on the phone. Google recognizes the app by its id and signing
 * key, so there is no secret in the app, and Google Play services keeps the sign-in.
 */
class GoogleDriveAuth(context: Context) : DriveBackupClient.Auth {
    private val client by lazy { Identity.getAuthorizationClient(context) }

    /**
     * @return The screen where the user can give access, or null if the app has it already.
     */
    suspend fun startSignIn(): PendingIntent? {
        val result = authorize()
        return if (result.hasAccess()) null else result.pendingIntent ?: throw SignInRequiredException()
    }

    /**
     * @param data What the screen from [startSignIn] gave back.
     * @return Whether the app has access now.
     */
    fun finishSignIn(data: Intent?): Boolean {
        if (data == null) return false
        return try {
            client.getAuthorizationResultFromIntent(data).hasAccess()
        } catch (e: ApiException) {
            if (e.statusCode == CommonStatusCodes.CANCELED) false else throw e
        }
    }

    override suspend fun getToken(): String {
        return authorize().takeIf { it.hasAccess() }?.accessToken ?: throw SignInRequiredException()
    }

    override suspend fun discardToken(token: String) {
        await(client.clearToken(ClearTokenRequest.builder().setToken(token).build()))
    }

    private suspend fun authorize(): AuthorizationResult {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            .build()
        return await(client.authorize(request))
    }

    private fun AuthorizationResult.hasAccess() = !hasResolution() && DRIVE_FILE_SCOPE in grantedScopes

    private suspend fun <T> await(task: Task<T>): T = runInterruptible(Dispatchers.IO) {
        try {
            Tasks.await(task, 1, TimeUnit.MINUTES)
        } catch (e: TimeoutException) {
            throw IOException("Google Play services didn't answer", e)
        } catch (e: ExecutionException) {
            val cause = e.cause ?: e
            if (cause is ApiException && cause.statusCode == CommonStatusCodes.NETWORK_ERROR) {
                throw IOException("No connection to Google", cause)
            }
            throw cause
        }
    }

    companion object {
        /** Access to only the files that this app makes. */
        private const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    }
}
