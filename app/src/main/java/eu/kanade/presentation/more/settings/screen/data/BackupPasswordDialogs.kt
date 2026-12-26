package eu.kanade.presentation.more.settings.screen.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.privatelibrary.FormError
import eu.kanade.presentation.privatelibrary.PasswordField
import eu.kanade.presentation.privatelibrary.newPasswordError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SetBackupPasswordDialog(
    encryption: BackupEncryption,
    onDismissRequest: () -> Unit,
    title: String = stringResource(KMR.strings.pref_backup_encryption),
    text: String = stringResource(KMR.strings.backup_encryption_info),
) {
    val context = LocalContext.current
    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }

    BackupPasswordDialog(
        title = title,
        text = text,
        confirmLabel = stringResource(KMR.strings.action_set_password),
        onDismissRequest = onDismissRequest,
        onConfirm = {
            val newPassword = password.text.toString()
            val error = context.newPasswordError(
                password = newPassword,
                confirmation = confirmation.text.toString(),
                minLength = BackupEncryption.MIN_PASSWORD_LENGTH,
            )
            if (error == null) {
                encryption.setPassword(newPassword)
                onDismissRequest()
            }
            error
        },
    ) { submit ->
        PasswordField(
            state = password,
            label = stringResource(KMR.strings.private_library_password),
            onDone = {},
            imeAction = ImeAction.Next,
        )
        PasswordField(
            state = confirmation,
            label = stringResource(KMR.strings.private_library_confirm_password),
            onDone = submit,
        )
    }
}

@Composable
fun TurnOffBackupPasswordDialog(
    encryption: BackupEncryption,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val password = remember { TextFieldState() }

    BackupPasswordDialog(
        title = stringResource(KMR.strings.backup_encryption_turn_off),
        text = null,
        confirmLabel = stringResource(MR.strings.action_ok),
        onDismissRequest = onDismissRequest,
        onConfirm = {
            if (encryption.turnOff(password.text.toString())) {
                onDismissRequest()
                null
            } else {
                context.stringResource(KMR.strings.private_library_wrong_password)
            }
        },
    ) { submit ->
        PasswordField(
            state = password,
            label = stringResource(KMR.strings.private_library_current_password),
            onDone = submit,
        )
    }
}

/**
 * @param onOpen Returns false if the password is wrong. Runs in the background.
 */
@Composable
fun OpenBackupDialog(
    onDismissRequest: () -> Unit,
    title: String = stringResource(MR.strings.pref_restore_backup),
    text: String = stringResource(KMR.strings.backup_password_required),
    confirmLabel: String = stringResource(KMR.strings.action_open_backup),
    onOpen: suspend (password: String) -> Boolean,
) {
    val context = LocalContext.current
    val password = remember { TextFieldState() }

    BackupPasswordDialog(
        title = title,
        text = text,
        confirmLabel = confirmLabel,
        onDismissRequest = onDismissRequest,
        onConfirm = {
            if (onOpen(password.text.toString())) {
                null
            } else {
                context.stringResource(KMR.strings.backup_password_wrong)
            }
        },
    ) { submit ->
        PasswordField(
            state = password,
            label = stringResource(KMR.strings.private_library_password),
            onDone = submit,
        )
    }
}

/**
 * @param onConfirm Returns the error to show, or null. Runs in the background, since checking a password is slow.
 */
@Composable
private fun BackupPasswordDialog(
    title: String,
    text: String?,
    confirmLabel: String,
    onDismissRequest: () -> Unit,
    onConfirm: suspend () -> String?,
    fields: @Composable (submit: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    fun submit() {
        if (isChecking) return
        isChecking = true
        scope.launch {
            error = withContext(Dispatchers.Default) { onConfirm() }
            isChecking = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (text != null) Text(text = text)
                fields(::submit)
                FormError(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = !isChecking) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
