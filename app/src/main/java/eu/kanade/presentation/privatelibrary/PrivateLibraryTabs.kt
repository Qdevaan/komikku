package eu.kanade.presentation.privatelibrary

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.TabText
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Switches the library or history between the main and the private entries.
 */
@Composable
fun PrivateLibraryTabs(
    showPrivate: Boolean,
    onShowPrivateChange: (Boolean) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = if (showPrivate) 1 else 0) {
        Tab(
            selected = !showPrivate,
            onClick = { onShowPrivateChange(false) },
            text = { TabText(text = stringResource(KMR.strings.label_main_library)) },
            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
        )
        Tab(
            selected = showPrivate,
            onClick = { onShowPrivateChange(true) },
            text = { TabText(text = stringResource(KMR.strings.label_private_library)) },
            unselectedContentColor = MaterialTheme.colorScheme.onSurface,
        )
    }
}
