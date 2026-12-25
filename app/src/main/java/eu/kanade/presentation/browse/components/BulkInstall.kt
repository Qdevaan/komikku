package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.tachiyomi.extension.bulk.BulkInstallQueue
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * @param canIncludeNsfw False if 18+ extensions are turned off in the settings.
 * @param needsConfirmations Whether Android asks to confirm every extension with the current installer.
 */
@Composable
fun BulkInstallDialog(
    canIncludeNsfw: Boolean,
    needsConfirmations: Boolean,
    isRefreshing: Boolean,
    findExtensions: (onlyEnabledLanguages: Boolean, includeNsfw: Boolean) -> List<Extension.Available>,
    onDismissRequest: () -> Unit,
    onConfirm: (extensions: List<Extension.Available>, usePrivateInstaller: Boolean) -> Unit,
) {
    var onlyEnabledLanguages by remember { mutableStateOf(true) }
    var includeNsfw by remember { mutableStateOf(canIncludeNsfw) }
    var usePrivateInstaller by remember { mutableStateOf(needsConfirmations) }
    // The list may still be loading when the dialog opens
    val extensions = remember(onlyEnabledLanguages, includeNsfw, isRefreshing) {
        findExtensions(onlyEnabledLanguages, includeNsfw)
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.action_install_all_extensions)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = if (extensions.isEmpty()) {
                        stringResource(KMR.strings.bulk_install_none)
                    } else {
                        stringResource(KMR.strings.bulk_install_count, extensions.size)
                    },
                )
                SwitchPreferenceWidget(
                    title = stringResource(KMR.strings.bulk_install_enabled_languages),
                    subtitle = stringResource(KMR.strings.bulk_install_enabled_languages_summary),
                    checked = onlyEnabledLanguages,
                    onCheckedChanged = { onlyEnabledLanguages = it },
                )
                if (canIncludeNsfw) {
                    SwitchPreferenceWidget(
                        title = stringResource(KMR.strings.bulk_install_include_nsfw),
                        checked = includeNsfw,
                        onCheckedChanged = { includeNsfw = it },
                    )
                }
                if (needsConfirmations) {
                    SwitchPreferenceWidget(
                        title = stringResource(KMR.strings.bulk_install_private),
                        subtitle = stringResource(KMR.strings.bulk_install_private_summary),
                        checked = usePrivateInstaller,
                        onCheckedChanged = { usePrivateInstaller = it },
                    )
                }
                if (extensions.size > LARGE_INSTALL) {
                    Text(
                        text = stringResource(KMR.strings.bulk_install_large_warning),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(extensions, needsConfirmations && usePrivateInstaller) },
                enabled = extensions.isNotEmpty(),
            ) {
                Text(text = stringResource(MR.strings.ext_install))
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
fun BulkInstallBanner(
    state: BulkInstallQueue.State<Extension.Available>,
    onClickCancel: () -> Unit,
    onClickRetry: () -> Unit,
    onClickChooseSources: () -> Unit,
    onClickDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
    ) {
        Column(
            modifier = Modifier.padding(MaterialTheme.padding.medium),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = when {
                    state.isRunning ->
                        stringResource(KMR.strings.bulk_install_progress, state.done, state.total)
                    state.isCancelled ->
                        stringResource(KMR.strings.bulk_install_cancelled, state.installed, state.total)
                    else ->
                        stringResource(KMR.strings.bulk_install_finished, state.installed, state.total)
                },
                style = MaterialTheme.typography.titleSmall,
            )
            if (state.isRunning) {
                LinearProgressIndicator(
                    progress = { state.done.toFloat() / state.total },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(KMR.strings.bulk_install_keep_open),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (state.failed.isNotEmpty()) {
                val names = state.failed.take(SHOWN_FAILURES).joinToString { it.name }
                Text(
                    text = stringResource(KMR.strings.bulk_install_failed, state.failed.size, names),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.isRunning) {
                    TextButton(onClick = onClickCancel) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                } else {
                    if (state.failed.isNotEmpty()) {
                        TextButton(onClick = onClickRetry) {
                            Text(text = stringResource(MR.strings.action_retry))
                        }
                    }
                    if (state.installed > 0) {
                        TextButton(onClick = onClickChooseSources) {
                            Text(text = stringResource(KMR.strings.bulk_install_choose_sources))
                        }
                    }
                    TextButton(onClick = onClickDismiss) {
                        Text(text = stringResource(MR.strings.action_close))
                    }
                }
            }
        }
    }
}

private const val LARGE_INSTALL = 100
private const val SHOWN_FAILURES = 5
