package eu.kanade.presentation.privatelibrary

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock.Companion.MIN_PASSWORD_LENGTH
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Asks for the private library's password, or for a new one if none is set.
 */
@Composable
fun PrivateLibraryLockContent(
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<PrivateLibraryPreferences>() }
    val passwordHash by preferences.passwordHash.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        if (passwordHash.isEmpty()) {
            CreatePasswordForm()
        } else {
            UnlockForm()
        }
    }
}

@Composable
private fun UnlockForm() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val lock = remember { Injekt.get<PrivateLibraryLock>() }
    val preferences = remember { Injekt.get<PrivateLibraryPreferences>() }
    val useBiometrics by preferences.useBiometrics.collectAsState()
    val activity = context as? FragmentActivity
    val hasBiometrics = remember { context.canUsePrivateLibraryBiometrics() }
    val canUseBiometrics = useBiometrics && hasBiometrics
    var turnOnBiometrics by remember { mutableStateOf(false) }

    val password = remember { TextFieldState() }
    var error by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }

    fun submit() {
        if (isChecking) return
        isChecking = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                lock.unlock(password.text.toString()).also {
                    // In here, because this form is gone as soon as it's unlocked. Not with the decoy password, since
                    // a fingerprint opens the real private library.
                    if (it == PrivateLibraryLock.Result.Success && lock.isUnlocked.value && turnOnBiometrics) {
                        preferences.useBiometrics.set(true)
                    }
                }
            }
            error = context.privateLibraryErrorMessage(result)
            password.clearText()
            isChecking = false
        }
    }

    if (canUseBiometrics && activity != null) {
        LaunchedEffect(Unit) {
            // The prompt can't open while the app is in the background, which is where it gets locked
            lifecycleOwner.lifecycle.withResumed {
                activity.showPrivateLibraryBiometricPrompt { lock.unlockWithBiometrics() }
            }
        }
    }

    FormTitle(stringResource(KMR.strings.private_library_unlock))
    PasswordField(
        state = password,
        label = stringResource(KMR.strings.private_library_password),
        onDone = ::submit,
        modifier = Modifier.formWidth(),
        isError = error != null,
    )
    FormError(error)
    if (hasBiometrics && !useBiometrics) {
        BiometricsCheckbox(checked = turnOnBiometrics, onCheckedChange = { turnOnBiometrics = it })
    }
    Button(
        onClick = ::submit,
        enabled = !isChecking && password.text.isNotEmpty(),
        modifier = Modifier.formWidth(),
    ) {
        Text(text = stringResource(KMR.strings.action_unlock))
    }
    if (canUseBiometrics && activity != null) {
        TextButton(
            onClick = { activity.showPrivateLibraryBiometricPrompt { lock.unlockWithBiometrics() } },
        ) {
            Text(text = stringResource(KMR.strings.private_library_use_biometrics))
        }
    }
}

@Composable
private fun CreatePasswordForm() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lock = remember { Injekt.get<PrivateLibraryLock>() }
    val preferences = remember { Injekt.get<PrivateLibraryPreferences>() }
    val hasBiometrics = remember { context.canUsePrivateLibraryBiometrics() }

    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var turnOnBiometrics by remember { mutableStateOf(false) }

    fun submit() {
        if (isSaving) return
        val newPassword = password.text.toString()
        error = context.newPasswordError(newPassword, confirmation.text.toString())
        if (error != null) return
        isSaving = true
        scope.launch {
            withContext(Dispatchers.Default) {
                // In here, because this form is gone as soon as there's a password
                if (lock.createPassword(newPassword) && turnOnBiometrics) {
                    preferences.useBiometrics.set(true)
                }
            }
            isSaving = false
        }
    }

    FormTitle(stringResource(KMR.strings.private_library_create_password))
    Text(
        text = stringResource(KMR.strings.private_library_create_password_info),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.formWidth(),
    )
    PasswordField(
        state = password,
        label = stringResource(KMR.strings.private_library_password),
        onDone = {},
        modifier = Modifier.formWidth(),
        imeAction = ImeAction.Next,
    )
    PasswordField(
        state = confirmation,
        label = stringResource(KMR.strings.private_library_confirm_password),
        onDone = ::submit,
        modifier = Modifier.formWidth(),
        isError = error != null,
    )
    FormError(error)
    if (hasBiometrics) {
        BiometricsCheckbox(checked = turnOnBiometrics, onCheckedChange = { turnOnBiometrics = it })
    }
    Button(
        onClick = ::submit,
        enabled = !isSaving,
        modifier = Modifier.formWidth(),
    ) {
        Text(text = stringResource(KMR.strings.action_set_password))
    }
}

@Composable
private fun BiometricsCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column(modifier = Modifier.formWidth()) {
        LabeledCheckbox(
            label = stringResource(KMR.strings.pref_private_library_biometrics),
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
        if (checked) {
            Text(
                text = stringResource(KMR.strings.pref_private_library_biometrics_summary),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun FormTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun FormError(error: String?) {
    if (error == null) return
    Text(
        text = error,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
}

private fun Modifier.formWidth() = widthIn(max = 400.dp).fillMaxWidth()

internal fun Context.newPasswordError(
    password: String,
    confirmation: String,
    minLength: Int = MIN_PASSWORD_LENGTH,
): String? = when {
    password.length < minLength -> stringResource(KMR.strings.private_library_password_too_short, minLength)
    password != confirmation -> stringResource(KMR.strings.private_library_passwords_differ)
    else -> null
}

internal fun Context.privateLibraryErrorMessage(result: PrivateLibraryLock.Result): String? {
    return when (result) {
        PrivateLibraryLock.Result.Success -> null
        PrivateLibraryLock.Result.WrongPassword -> stringResource(KMR.strings.private_library_wrong_password)
        PrivateLibraryLock.Result.TooShort ->
            stringResource(KMR.strings.private_library_password_too_short, MIN_PASSWORD_LENGTH)
        PrivateLibraryLock.Result.AlreadyUsed -> stringResource(KMR.strings.private_library_password_already_used)
        is PrivateLibraryLock.Result.TooManyAttempts ->
            stringResource(KMR.strings.private_library_too_many_attempts, (result.waitMillis + 999) / 1000)
    }
}
