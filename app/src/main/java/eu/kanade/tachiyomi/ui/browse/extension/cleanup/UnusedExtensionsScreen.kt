package eu.kanade.tachiyomi.ui.browse.extension.cleanup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.browse.components.ExtensionIcon
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.ListPlaceholder
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen

/** Finds extensions that aren't used and removes the ones that the user selects. */
class UnusedExtensionsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { UnusedExtensionsScreenModel() }
        val state by screenModel.state.collectAsState()
        var isConfirming by remember { mutableStateOf(false) }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.action_unused_extensions),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            when {
                state.isLoading -> ListPlaceholder(Modifier.padding(contentPadding))
                state.extensions.isEmpty() -> EmptyScreen(
                    stringRes = KMR.strings.unused_extensions_none,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> ScrollbarLazyColumn(contentPadding = contentPadding) {
                    item(key = "summary") {
                        Column(
                            modifier = Modifier.padding(MaterialTheme.padding.medium),
                            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        ) {
                            Text(text = stringResource(KMR.strings.unused_extensions_info))
                            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                                Button(onClick = { isConfirming = true }, enabled = state.toRemove.isNotEmpty()) {
                                    Text(
                                        text = stringResource(
                                            KMR.strings.unused_extensions_remove,
                                            state.toRemove.size,
                                        ),
                                    )
                                }
                                TextButton(onClick = screenModel::toggleAll) {
                                    Text(
                                        text = stringResource(
                                            if (state.toRemove.isEmpty()) {
                                                MR.strings.action_select_all
                                            } else {
                                                KMR.strings.unused_extensions_keep_all
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    items(state.extensions, key = { it.pkgName }) { extension ->
                        ExtensionRow(
                            extension = extension,
                            isSelected = extension.pkgName !in state.kept,
                            onToggle = { screenModel.toggle(extension) },
                        )
                    }
                }
            }
        }

        if (isConfirming) {
            AlertDialog(
                onDismissRequest = { isConfirming = false },
                title = { Text(text = stringResource(KMR.strings.unused_extensions_remove, state.toRemove.size)) },
                text = {
                    Text(
                        text = stringResource(
                            if (state.toRemove.any { it.isShared }) {
                                KMR.strings.unused_extensions_confirm_shared
                            } else {
                                KMR.strings.unused_extensions_confirm
                            },
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            screenModel.remove()
                            isConfirming = false
                        },
                    ) {
                        Text(text = stringResource(MR.strings.action_remove))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { isConfirming = false }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun ExtensionRow(
    extension: Extension.Installed,
    isSelected: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExtensionIcon(extension = extension, modifier = Modifier.size(40.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = extension.name)
            Text(
                text = LocaleHelper.getLocalizedDisplayName(extension.lang),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Checkbox(checked = isSelected, onCheckedChange = null)
    }
}
