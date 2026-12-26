package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.data.backup.drive.DriveBackupClient
import eu.kanade.tachiyomi.data.backup.drive.driveErrorMessage
import eu.kanade.tachiyomi.data.sync.SyncDataJob
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Sets up the sync through the user's own Google Drive: signs in, and asks for the password the phones share. */
@Composable
fun getDriveSyncPreferences(syncPreferences: SyncPreferences): List<Preference> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember { Injekt.get<DriveBackupClient>() }
    val encryption = remember { BackupEncryption(syncPreferences.driveSyncKey) }
    val key by syncPreferences.driveSyncKey.collectAsState()
    var dialog by remember { mutableStateOf<DriveSyncDialog?>(null) }

    fun launch(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                client.logcat(LogPriority.ERROR, e) { "Can't set up the sync with Google Drive" }
                context.toast(context.driveErrorMessage(e))
            }
        }
    }

    fun onSetUp() {
        dialog = null
        SyncDataJob.startNow(context, manual = true)
    }

    val setUp = rememberDriveSignIn {
        launch {
            val file = withIOContext { client.getSyncFiles().firstOrNull()?.let { client.download(it) } }
            dialog = if (file == null) DriveSyncDialog.NewPassword else DriveSyncDialog.Join(file)
        }
    }

    when (val shown = dialog) {
        null -> {}
        is DriveSyncDialog.NewPassword -> SetBackupPasswordDialog(
            encryption = encryption,
            title = stringResource(KMR.strings.sync_own_drive),
            text = stringResource(KMR.strings.drive_sync_new_password),
            onDismissRequest = { if (encryption.isEnabled()) onSetUp() else dialog = null },
        )
        is DriveSyncDialog.Join -> OpenBackupDialog(
            title = stringResource(KMR.strings.sync_own_drive),
            text = stringResource(KMR.strings.drive_sync_join),
            confirmLabel = stringResource(MR.strings.action_ok),
            onDismissRequest = { dialog = null },
            onOpen = { password -> encryption.join(shown.file, password).also { if (it) onSetUp() } },
        )
        is DriveSyncDialog.Delete -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(KMR.strings.drive_sync_delete)) },
            text = { Text(stringResource(KMR.strings.drive_sync_delete_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialog = null
                        launch {
                            withIOContext { client.getSyncFiles().forEach { client.delete(it.id) } }
                            syncPreferences.driveSyncKey.delete()
                            context.toast(KMR.strings.drive_sync_deleted)
                        }
                    },
                ) {
                    Text(stringResource(MR.strings.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { dialog = null }) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            },
        )
    }

    if (key.isEmpty()) {
        return listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(KMR.strings.drive_sync_set_up),
                subtitle = stringResource(KMR.strings.drive_sync_set_up_summary),
                onClick = setUp,
            ),
        )
    }
    return listOf(
        Preference.PreferenceItem.TextPreference(
            title = stringResource(KMR.strings.drive_sync_leave),
            subtitle = stringResource(KMR.strings.drive_sync_leave_summary),
            onClick = { syncPreferences.driveSyncKey.delete() },
        ),
        Preference.PreferenceItem.TextPreference(
            title = stringResource(KMR.strings.drive_sync_delete),
            subtitle = stringResource(KMR.strings.drive_sync_delete_summary),
            onClick = { dialog = DriveSyncDialog.Delete },
        ),
    )
}

private sealed interface DriveSyncDialog {
    data object NewPassword : DriveSyncDialog

    /** @property file What another phone has synced already. */
    class Join(val file: ByteArray) : DriveSyncDialog

    data object Delete : DriveSyncDialog
}
