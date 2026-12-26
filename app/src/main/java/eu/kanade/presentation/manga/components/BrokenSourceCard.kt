package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Offers to move a title to another source, because its own doesn't work. */
@Composable
internal fun BrokenSourceCard(onClickFind: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(start = MaterialTheme.padding.medium, top = MaterialTheme.padding.medium)) {
            Text(
                text = stringResource(KMR.strings.broken_source_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(KMR.strings.broken_source_info),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onClickFind) {
                Text(
                    text = stringResource(KMR.strings.action_find_elsewhere),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}
