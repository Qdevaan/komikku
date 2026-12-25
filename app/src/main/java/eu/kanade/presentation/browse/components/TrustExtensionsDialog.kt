package eu.kanade.presentation.browse.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Lets the user trust several extensions at once. All of them are ticked at first.
 */
@Composable
fun TrustExtensionsDialog(
    extensions: List<Extension.Untrusted>,
    onDismissRequest: () -> Unit,
    onConfirm: (List<Extension.Untrusted>) -> Unit,
) {
    var checked by remember(extensions) { mutableStateOf(extensions.toSet()) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(KMR.strings.trust_extensions)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(KMR.strings.trust_extensions_message))
                LazyColumn {
                    items(items = extensions, key = { it.pkgName }) { extension ->
                        LabeledCheckbox(
                            label = "${extension.name} ${extension.versionName}",
                            checked = extension in checked,
                            onCheckedChange = { checked = if (it) checked + extension else checked - extension },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(extensions.filter { it in checked }) },
                enabled = checked.isNotEmpty(),
            ) {
                Text(text = stringResource(KMR.strings.trust_extensions_count, checked.size))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
