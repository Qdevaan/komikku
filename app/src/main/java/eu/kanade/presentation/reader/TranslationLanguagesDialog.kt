package eu.kanade.presentation.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.translate.PageTranslator
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Asks which languages to translate pages from and to, and says what that means before anything is downloaded.
 *
 * @param from Null if it isn't known yet.
 * @param translatesNow Whether a page is waiting for it.
 */
@Composable
fun TranslationLanguagesDialog(
    from: String?,
    to: String,
    translatesNow: Boolean,
    onConfirm: (from: String, to: String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var chosenFrom by rememberSaveable { mutableStateOf(from) }
    var chosenTo by rememberSaveable { mutableStateOf(to) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(KMR.strings.action_translation_languages)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                LanguageField(
                    label = stringResource(KMR.strings.translate_from),
                    languages = remember { PageTranslator.getLanguagesFrom() },
                    selected = chosenFrom,
                    onSelect = { chosenFrom = it },
                )
                LanguageField(
                    label = stringResource(KMR.strings.translate_to),
                    languages = remember { PageTranslator.getLanguagesTo() },
                    selected = chosenTo,
                    onSelect = { chosenTo = it },
                )
                Text(
                    text = stringResource(KMR.strings.translate_info),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = MaterialTheme.padding.small),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = chosenFrom != null && chosenFrom != chosenTo,
                onClick = { chosenFrom?.let { onConfirm(it, chosenTo) } },
            ) {
                Text(stringResource(if (translatesNow) KMR.strings.action_translate_page else MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

@Composable
private fun LanguageField(
    label: String,
    languages: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }

    Column {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { isOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (selected == null) {
                        stringResource(KMR.strings.translate_choose_language)
                    } else {
                        PageTranslator.getName(selected)
                    },
                )
            }
            DropdownMenu(
                expanded = isOpen,
                onDismissRequest = { isOpen = false },
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                languages.forEach { language ->
                    DropdownMenuItem(
                        text = { Text(PageTranslator.getName(language)) },
                        onClick = {
                            onSelect(language)
                            isOpen = false
                        },
                    )
                }
            }
        }
    }
}
