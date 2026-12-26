package eu.kanade.presentation.more.settings.topic

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What long-pressing a setting does, or null if nothing. */
val LocalSettingLongPress = compositionLocalOf<((Preference.PreferenceItem<*, *>) -> Unit)?> { null }

/** Lets the user long-press any of [entries] in [content] to pin or reset it. */
@Composable
fun SettingActions(entries: List<SettingEntry>, content: @Composable () -> Unit) {
    var selectedId by remember { mutableStateOf<String?>(null) }
    val currentEntries by rememberUpdatedState(entries)
    val onLongPress = remember {
        { item: Preference.PreferenceItem<*, *> ->
            // The same name can be there twice, but then the values are saved in different places
            selectedId = currentEntries.firstOrNull {
                it.item.title == item.title && it.item.data?.key() == item.data?.key()
            }?.id
        }
    }
    CompositionLocalProvider(LocalSettingLongPress provides onLongPress, content = content)

    entries.firstOrNull { it.id == selectedId }?.let { entry ->
        SettingActionsDialog(entry, onDismissRequest = { selectedId = null })
    }
}

@Composable
private fun SettingActionsDialog(entry: SettingEntry, onDismissRequest: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pinnedSettings = remember { Injekt.get<UiPreferences>().pinnedSettings }
    val pinned by pinnedSettings.collectAsState()
    val isPinned = entry.id in pinned

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = entry.item.title) },
        text = {
            Column {
                TextPreferenceWidget(
                    title = stringResource(if (isPinned) KMR.strings.setting_unpin else KMR.strings.setting_pin),
                    icon = Icons.Outlined.PushPin,
                    onPreferenceClick = {
                        pinnedSettings.set(if (isPinned) pinned - entry.id else pinned + entry.id)
                        onDismissRequest()
                    },
                )
                if (entry.item.isChanged) {
                    TextPreferenceWidget(
                        title = stringResource(KMR.strings.setting_reset),
                        icon = Icons.Outlined.RestartAlt,
                        onPreferenceClick = {
                            scope.launch {
                                entry.item.reset()
                                onDismissRequest()
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

/**
 * Notices a long press before the setting itself does, because settings handle their own taps.
 */
@Composable
fun Modifier.settingLongPress(item: Preference.PreferenceItem<*, *>): Modifier {
    val onLongPress = LocalSettingLongPress.current ?: return this
    // Holding still is a normal way to use a slider, and the others aren't settings with a value or a link
    val canLongPress = when (item) {
        is Preference.PreferenceItem.SliderPreference,
        is Preference.PreferenceItem.CustomPreference,
        is Preference.PreferenceItem.InfoPreference,
        is Preference.PreferenceItem.TrackerPreference,
        is Preference.PreferenceItem.ConnectionPreference,
        -> false
        else -> true
    }
    if (!canLongPress) return this

    val currentItem by rememberUpdatedState(item)
    val haptic = LocalHapticFeedback.current
    val label = stringResource(KMR.strings.setting_actions)
    return this
        .semantics {
            onLongClick(label) {
                onLongPress(currentItem)
                true
            }
        }
        .pointerInput(onLongPress) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id }
                            val hasMoved = change != null &&
                                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                            // Lifted, or it's a scroll
                            if (change == null || !change.pressed || hasMoved) break
                        }
                    }
                } catch (_: PointerEventTimeoutCancellationException) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress(currentItem)
                    // Lifting the finger isn't a tap anymore
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
        }
}
