package eu.kanade.presentation.more.settings.topic

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class PresetsScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val presets = remember {
            SettingsPresets(Injekt.get(), Injekt.get(), Injekt.get(), Injekt.get(), Injekt.get())
        }
        var selected by remember { mutableStateOf<SettingsPreset?>(null) }

        selected?.let { preset ->
            val changes = remember(preset) { presets.changesOf(preset).filter { it.isNeeded } }
            PresetDialog(
                preset = preset,
                changes = changes,
                onDismissRequest = { selected = null },
                onConfirm = {
                    selected = null
                    val undo = changes.map { it.apply() }
                    lastPreset = LastPreset(preset, undo)
                    useNewValues(context, preset)
                },
            )
        }

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.presets),
                    navigateUp = getNavigateUp(),
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            Column(
                modifier = Modifier
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState()),
            ) {
                SettingsPreset.entries.forEach { preset ->
                    TextPreferenceWidget(
                        title = stringResource(preset.titleRes),
                        subtitle = stringResource(preset.summaryRes),
                        icon = preset.icon,
                        onPreferenceClick = { selected = preset },
                    )
                }
                lastPreset?.let { last ->
                    HorizontalDivider()
                    TextPreferenceWidget(
                        title = stringResource(KMR.strings.preset_undo, stringResource(last.preset.titleRes)),
                        subtitle = stringResource(KMR.strings.preset_undo_summary),
                        icon = Icons.AutoMirrored.Outlined.Undo,
                        onPreferenceClick = {
                            last.undo.forEach { it() }
                            lastPreset = null
                            useNewValues(context, last.preset)
                        },
                    )
                }
            }
        }
    }

    private class LastPreset(val preset: SettingsPreset, val undo: List<() -> Unit>)

    private companion object {
        // Not in the screen, because the night preset opens it again with the new theme
        var lastPreset by mutableStateOf<LastPreset?>(null)
    }

    /** Some settings are only read when something starts. */
    private fun useNewValues(context: Context, preset: SettingsPreset) {
        when (preset) {
            SettingsPreset.BATTERY, SettingsPreset.DATA -> LibraryUpdateJob.setupTask(context)
            SettingsPreset.NIGHT -> {
                setAppCompatDelegateThemeMode(Injekt.get<UiPreferences>().themeMode.get())
                (context as? Activity)?.let { ActivityCompat.recreate(it) }
            }
            SettingsPreset.QUALITY -> Unit
        }
    }
}

@Composable
private fun PresetDialog(
    preset: SettingsPreset,
    changes: List<PresetChange<*>>,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(preset.titleRes)) },
        text = {
            if (changes.isEmpty()) {
                Text(text = stringResource(KMR.strings.preset_already_on))
            } else {
                val lines = changes.map { "• " + stringResource(it.descriptionRes) }
                Text(text = lines.joinToString("\n"))
            }
        },
        confirmButton = {
            if (changes.isNotEmpty()) {
                TextButton(onClick = onConfirm) {
                    Text(text = stringResource(MR.strings.action_apply))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
