package eu.kanade.presentation.privatelibrary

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
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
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
        val preferences = remember { Injekt.get<PrivateLibraryPreferences>() }
        val isUnlocked by lock.isUnlocked.collectAsState()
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
                AutomaticRules(preferences)
                TextPreferenceWidget(
                    title = stringResource(KMR.strings.pref_private_library_change_password),
                    onPreferenceClick = { showChangePassword = true },
                )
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
private fun AutomaticRules(preferences: PrivateLibraryPreferences) {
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
                    val count = withContext(Dispatchers.IO) { Injekt.get<MakePrivateAutomatically>().awaitExisting() }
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
