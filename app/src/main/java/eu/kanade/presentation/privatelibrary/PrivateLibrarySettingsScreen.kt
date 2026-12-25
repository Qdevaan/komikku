package eu.kanade.presentation.privatelibrary

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.privatelibrary.interactor.MakePrivateAutomatically
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.data.SetBackupPasswordDialog
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.core.archive.CbzCrypto
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.backup.service.BackupEncryption
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.domain.privatelibrary.service.PrivateLibraryPreferences
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class PrivateLibrarySettingsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val lock = remember { Injekt.get<PrivateLibraryLock>() }
        val isUnlocked by lock.isTabUnlocked.collectAsState()
        val isDecoy by lock.isDecoyUnlocked.collectAsState()
        val preferences = remember(isDecoy) {
            if (isDecoy) PrivateLibraryPreferences(TemporaryPreferenceStore()) else Injekt.get<PrivateLibraryPreferences>()
        }
        val useBiometrics by preferences.useBiometrics.collectAsState()
        val canUseBiometrics = remember { context.canUsePrivateLibraryBiometrics() }
        val hasUnusedBiometrics = remember { context.hasUnusedBiometrics() }
        val lockDelay by preferences.lockDelayMinutes.collectAsState()
        var showChangePassword by remember { mutableStateOf(false) }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.pref_private_library),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            if (!isUnlocked) {
                PrivateLibraryLockContent(Modifier.padding(contentPadding))
                return@Scaffold
            }
            Column(
                modifier = Modifier
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (canUseBiometrics) {
                    SwitchPreferenceWidget(
                        title = stringResource(KMR.strings.pref_private_library_biometrics),
                        subtitle = stringResource(KMR.strings.pref_private_library_biometrics_summary),
                        checked = useBiometrics,
                        onCheckedChanged = preferences.useBiometrics::set,
                    )
                } else if (hasUnusedBiometrics) {
                    TextPreferenceWidget(
                        title = stringResource(KMR.strings.pref_private_library_biometrics),
                        subtitle = stringResource(KMR.strings.pref_private_library_biometrics_not_set_up),
                    )
                }
                val delayNames = LOCK_DELAYS.associateWith { lockDelayName(it) }
                ListPreferenceWidget(
                    value = lockDelay,
                    title = stringResource(KMR.strings.pref_private_library_lock_delay),
                    subtitle = delayNames[lockDelay],
                    icon = null,
                    entries = delayNames,
                    onValueChange = preferences.lockDelayMinutes::set,
                )
                val shakeToHide by preferences.shakeToHide.collectAsState()
                SwitchPreferenceWidget(
                    title = stringResource(KMR.strings.pref_private_library_shake),
                    subtitle = stringResource(KMR.strings.pref_private_library_shake_summary),
                    checked = shakeToHide,
                    onCheckedChanged = preferences.shakeToHide::set,
                )
                AutomaticRules(preferences, isDecoy)
                val hideDownloads by preferences.hideDownloads.collectAsState()
                SwitchPreferenceWidget(
                    title = stringResource(KMR.strings.pref_private_library_hide_downloads),
                    subtitle = stringResource(KMR.strings.pref_private_library_hide_downloads_summary),
                    checked = hideDownloads,
                    onCheckedChanged = preferences.hideDownloads::set,
                )
                LockDownloadsPreference(preferences, isDecoy)
                SeparateBackupPreference(preferences, isDecoy)
                DisguisePreference()
                TextPreferenceWidget(
                    title = stringResource(KMR.strings.pref_private_library_change_password),
                    onPreferenceClick = { showChangePassword = true },
                )
                if (!isDecoy) {
                    DecoyPasswordPreference(lock, preferences)
                }
            }
        }

        if (showChangePassword && isUnlocked) {
            ChangePasswordDialog(
                lock = lock,
                onDismissRequest = { showChangePassword = false },
                onChanged = {
                    showChangePassword = false
                    context.toast(KMR.strings.private_library_password_changed)
                },
            )
        }
    }
}

private val LOCK_DELAYS = listOf(0, 1, 5, 15)

@Composable
private fun lockDelayName(minutes: Int): String = when (minutes) {
    0 -> stringResource(KMR.strings.private_library_lock_now)
    1 -> stringResource(KMR.strings.private_library_lock_after_1)
    else -> stringResource(KMR.strings.private_library_lock_after_minutes, minutes)
}

@Composable
private fun AutomaticRules(preferences: PrivateLibraryPreferences, isDecoy: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val autoNsfw by preferences.autoPrivateNsfw.collectAsState()
    val autoSources by preferences.autoPrivateSources.collectAsState()
    var showSources by remember { mutableStateOf(false) }

    SwitchPreferenceWidget(
        title = stringResource(KMR.strings.pref_private_library_auto_nsfw),
        subtitle = stringResource(KMR.strings.pref_private_library_auto_nsfw_summary),
        checked = autoNsfw,
        onCheckedChanged = preferences.autoPrivateNsfw::set,
    )
    TextPreferenceWidget(
        title = stringResource(KMR.strings.pref_private_library_auto_sources),
        subtitle = if (autoSources.isEmpty()) {
            stringResource(KMR.strings.pref_private_library_auto_sources_none)
        } else {
            stringResource(KMR.strings.pref_private_library_auto_sources_count, autoSources.size)
        },
        onPreferenceClick = { showSources = true }.takeIf { autoSources.isNotEmpty() },
    )
    if (autoNsfw || autoSources.isNotEmpty()) {
        TextPreferenceWidget(
            title = stringResource(KMR.strings.pref_private_library_apply_existing),
            subtitle = stringResource(KMR.strings.pref_private_library_apply_existing_summary),
            onPreferenceClick = {
                scope.launch {
                    val count = withContext(Dispatchers.IO) {
                        if (isDecoy) 0 else Injekt.get<MakePrivateAutomatically>().awaitExisting()
                    }
                    context.toast(context.stringResource(KMR.strings.private_library_moved_count, count))
                }
            },
        )
    }

    if (showSources) {
        PrivateSourcesDialog(
            sourceIds = autoSources,
            onDismissRequest = { showSources = false },
            onConfirm = {
                preferences.autoPrivateSources.set(it)
                showSources = false
            },
        )
    }
}

@Composable
private fun PrivateSourcesDialog(
    sourceIds: Set<String>,
    onDismissRequest: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    val names = remember {
        val sourceManager = Injekt.get<SourceManager>()
        sourceIds.mapNotNull { id -> id.toLongOrNull()?.let { id to sourceManager.getOrStub(it).toString() } }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.second })
    }
    var checkedIds by remember { mutableStateOf(sourceIds) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.pref_private_library_auto_sources)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                names.forEach { (id, name) ->
                    LabeledCheckbox(
                        label = name,
                        checked = id in checkedIds,
                        onCheckedChange = { checkedIds = if (it) checkedIds + id else checkedIds - id },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(checkedIds) }) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun LockDownloadsPreference(preferences: PrivateLibraryPreferences, isDecoy: Boolean) {
    val securityPreferences = remember { Injekt.get<SecurityPreferences>() }
    val isOn by preferences.lockDownloads.collectAsState()
    val password by securityPreferences.cbzPassword.collectAsState()
    var showSetPassword by remember { mutableStateOf(false) }

    SwitchPreferenceWidget(
        title = stringResource(KMR.strings.pref_private_library_lock_downloads),
        subtitle = if (isOn && password.isEmpty()) {
            stringResource(KMR.strings.pref_private_library_lock_downloads_no_password)
        } else {
            stringResource(KMR.strings.pref_private_library_lock_downloads_summary)
        },
        checked = isOn,
        onCheckedChanged = {
            preferences.lockDownloads.set(it)
            showSetPassword = it && password.isEmpty() && !isDecoy
        },
    )
    if (showSetPassword) {
        SettingsSecurityScreen.PasswordDialog(
            onDismissRequest = { showSetPassword = false },
            onReturnPassword = {
                val newPassword = it.replace("\n", "")
                if (newPassword.isNotEmpty()) {
                    showSetPassword = false
                    CbzCrypto.deleteKeyCbz()
                    securityPreferences.cbzPassword.set(CbzCrypto.encryptCbz(newPassword))
                }
            },
        )
    }
}

@Composable
private fun SeparateBackupPreference(preferences: PrivateLibraryPreferences, isDecoy: Boolean) {
    val backupPreferences = remember { Injekt.get<BackupPreferences>() }
    val isOn by preferences.separateBackup.collectAsState()
    val backupKey by backupPreferences.backupKey.collectAsState()
    val backupInterval by backupPreferences.backupInterval.collectAsState()
    var showSetPassword by remember { mutableStateOf(false) }

    SwitchPreferenceWidget(
        title = stringResource(KMR.strings.pref_private_library_separate_backup),
        subtitle = when {
            isOn && backupKey.isEmpty() -> stringResource(KMR.strings.pref_private_library_separate_backup_no_password)
            isOn && backupInterval == 0 -> stringResource(KMR.strings.pref_private_library_separate_backup_no_interval)
            else -> stringResource(KMR.strings.pref_private_library_separate_backup_summary)
        },
        checked = isOn,
        onCheckedChanged = {
            preferences.separateBackup.set(it)
            showSetPassword = it && backupKey.isEmpty() && !isDecoy
        },
    )
    if (showSetPassword) {
        SetBackupPasswordDialog(
            encryption = remember { Injekt.get<BackupEncryption>() },
            onDismissRequest = { showSetPassword = false },
        )
    }
}

@Composable
private fun DisguisePreference() {
    val context = LocalContext.current
    var disguise by remember { mutableStateOf(AppDisguise.get(context)) }

    ListPreferenceWidget(
        value = disguise,
        title = stringResource(KMR.strings.pref_app_disguise),
        subtitle = stringResource(KMR.strings.pref_app_disguise_summary, stringResource(disguise.title)),
        icon = null,
        entries = AppDisguise.entries.associateWith { stringResource(it.title) },
        onValueChange = {
            if (it != disguise) {
                disguise = it
                (context as? Activity)?.let(it::applyToRecents)
                it.apply(context)
            }
        },
    )
}

@Composable
private fun DecoyPasswordPreference(lock: PrivateLibraryLock, preferences: PrivateLibraryPreferences) {
    val hash by preferences.decoyPasswordHash.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    TextPreferenceWidget(
        title = stringResource(KMR.strings.pref_private_library_decoy),
        subtitle = if (hash.isEmpty()) {
            stringResource(KMR.strings.pref_private_library_decoy_off)
        } else {
            stringResource(KMR.strings.pref_private_library_decoy_on)
        },
        onPreferenceClick = { showDialog = true },
    )
    if (!showDialog) return

    // Don't switch dialogs while the one that is open sets the password
    val hadPassword = remember { hash.isNotEmpty() }
    if (hadPassword) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = stringResource(KMR.strings.pref_private_library_decoy)) },
            text = { Text(text = stringResource(KMR.strings.private_library_decoy_remove)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        lock.removeDecoyPassword()
                        showDialog = false
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    } else {
        SetDecoyPasswordDialog(lock, onDismissRequest = { showDialog = false })
    }
}

@Composable
private fun SetDecoyPasswordDialog(
    lock: PrivateLibraryLock,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val password = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    fun submit() {
        if (isSaving) return
        val newPassword = password.text.toString()
        error = context.newPasswordError(newPassword, confirmation.text.toString())
        if (error != null) return
        isSaving = true
        scope.launch {
            val result = withContext(Dispatchers.Default) { lock.setDecoyPassword(newPassword) }
            error = context.privateLibraryErrorMessage(result)
            isSaving = false
            if (error == null) onDismissRequest()
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.pref_private_library_decoy)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = stringResource(KMR.strings.private_library_decoy_info))
                PasswordField(
                    state = password,
                    label = stringResource(KMR.strings.private_library_password),
                    onDone = {},
                    imeAction = ImeAction.Next,
                )
                PasswordField(
                    state = confirmation,
                    label = stringResource(KMR.strings.private_library_confirm_password),
                    onDone = ::submit,
                )
                FormError(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = !isSaving) {
                Text(text = stringResource(KMR.strings.action_set_password))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun ChangePasswordDialog(
    lock: PrivateLibraryLock,
    onDismissRequest: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember { TextFieldState() }
    val new = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    var error by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    fun submit() {
        if (isSaving) return
        val newPassword = new.text.toString()
        error = context.newPasswordError(newPassword, confirmation.text.toString())
        if (error != null) return
        isSaving = true
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                lock.changePassword(current.text.toString(), newPassword)
            }
            error = context.privateLibraryErrorMessage(result)
            isSaving = false
            if (error == null) onChanged()
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.pref_private_library_change_password)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PasswordField(
                    state = current,
                    label = stringResource(KMR.strings.private_library_current_password),
                    onDone = {},
                    imeAction = ImeAction.Next,
                )
                PasswordField(
                    state = new,
                    label = stringResource(KMR.strings.private_library_new_password),
                    onDone = {},
                    imeAction = ImeAction.Next,
                )
                PasswordField(
                    state = confirmation,
                    label = stringResource(KMR.strings.private_library_confirm_password),
                    onDone = ::submit,
                )
                FormError(error)
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = !isSaving) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
