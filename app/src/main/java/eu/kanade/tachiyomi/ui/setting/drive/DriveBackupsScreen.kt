package eu.kanade.tachiyomi.ui.setting.drive

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.backup.drive.DriveBackup
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The backups in Google Drive. Tapping one downloads it and opens the normal restore screen. */
class DriveBackupsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel { DriveBackupsScreenModel(context.applicationContext) }
        val state by screenModel.state.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.action_drive_restore),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                if (state.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                val message = state.error
                    ?: stringResource(KMR.strings.drive_backup_none)
                        .takeIf { state.backups.isEmpty() && !state.isLoading }
                if (message != null) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(MaterialTheme.padding.medium),
                    )
                }
                ScrollbarLazyColumn(modifier = Modifier.weight(1f)) {
                    items(
                        items = state.backups,
                        key = { it.id },
                    ) { backup ->
                        BackupItem(
                            backup = backup,
                            isFromThisPhone = backup.deviceId == state.deviceId,
                            onClick = {
                                if (BackupRestoreJob.isRunning(context)) {
                                    context.toast(MR.strings.restore_in_progress)
                                } else {
                                    screenModel.download(backup) { uri -> navigator.push(RestoreBackupScreen(uri)) }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupItem(
    backup: DriveBackup,
    isFromThisPhone: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val date = remember(backup) {
        backup.date?.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
            ?: backup.name
    }
    val phone = if (isFromThisPhone) {
        stringResource(KMR.strings.drive_backup_this_phone)
    } else {
        stringResource(KMR.strings.drive_backup_other_phone)
    }
    val details = listOfNotNull(
        phone,
        Formatter.formatFileSize(context, backup.size),
        stringResource(KMR.strings.drive_backup_only_private).takeIf { backup.isOnlyPrivate },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = MaterialTheme.padding.medium,
                vertical = MaterialTheme.padding.small,
            ),
    ) {
        Text(
            text = date,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = details.joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
