package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks for the note of a marked page.
 *
 * @param onRemove Null if the page has no mark yet.
 */
@Composable
fun PageMarkDialog(
    note: String,
    onSave: (note: String) -> Unit,
    onRemove: (() -> Unit)?,
    onDismissRequest: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(note) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(stringResource(if (onRemove == null) KMR.strings.action_mark_page else KMR.strings.action_edit_mark))
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(KMR.strings.page_mark_note)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 5,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.trim()) }) {
                Text(stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            if (onRemove == null) {
                TextButton(onClick = onDismissRequest) {
                    Text(stringResource(MR.strings.action_cancel))
                }
            } else {
                TextButton(onClick = onRemove) {
                    Text(stringResource(KMR.strings.action_remove_mark))
                }
            }
        },
    )
}
