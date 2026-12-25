package eu.kanade.tachiyomi.ui.setting.drive

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.tachiyomi.data.backup.drive.DriveBackup
import eu.kanade.tachiyomi.data.backup.drive.DriveBackupClient
import eu.kanade.tachiyomi.data.backup.drive.driveErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

class DriveBackupsScreenModel(
    private val context: Context,
    private val client: DriveBackupClient = Injekt.get(),
    preferences: BackupPreferences = Injekt.get(),
) : StateScreenModel<DriveBackupsScreenModel.State>(State(deviceId = preferences.driveDeviceId.get())) {

    init {
        load { state -> state.copy(backups = client.getBackups()) }
    }

    /** @param onDownloaded Gets the uri of the downloaded file. */
    fun download(backup: DriveBackup, onDownloaded: (String) -> Unit) {
        if (state.value.isLoading) return
        load { state ->
            val data = client.download(backup)
            val file = File(context.cacheDir, "drive_backup.tachibk")
            withIOContext { file.writeBytes(data) }
            onDownloaded(file.toUri().toString())
            state
        }
    }

    private fun load(action: suspend (State) -> State) {
        mutableState.update { it.copy(isLoading = true, error = null) }
        screenModelScope.launch {
            try {
                val newState = action(state.value)
                mutableState.update { newState.copy(isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to get backups from Google Drive" }
                mutableState.update { it.copy(isLoading = false, error = context.driveErrorMessage(e)) }
            }
        }
    }

    @Immutable
    data class State(
        val deviceId: String,
        val backups: List<DriveBackup> = emptyList(),
        val isLoading: Boolean = false,
        val error: String? = null,
    )
}
