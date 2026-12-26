package eu.kanade.presentation.reader

import android.os.SystemClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import eu.kanade.tachiyomi.ui.reader.BreakTimer
import kotlinx.coroutines.delay
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

/**
 * Suggests a break after [afterMinutes] of reading, and again after as long if the reader stays open.
 */
@Composable
fun BreakReminder(
    afterMinutes: Int,
    onStopReading: () -> Unit,
) {
    if (afterMinutes <= 0) return

    val timer = remember { BreakTimer.shared }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isBreakDue by remember { mutableStateOf(false) }

    LaunchedEffect(afterMinutes, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                if (timer.onReading(SystemClock.elapsedRealtime().milliseconds) >= afterMinutes.minutes) {
                    timer.restart()
                    isBreakDue = true
                }
                delay(BreakTimer.INTERVAL)
            }
        }
    }

    if (isBreakDue) {
        AlertDialog(
            onDismissRequest = { isBreakDue = false },
            title = { Text(text = stringResource(KMR.strings.break_reminder_title)) },
            text = { Text(text = stringResource(KMR.strings.break_reminder_text, afterMinutes)) },
            confirmButton = {
                TextButton(onClick = { isBreakDue = false }) {
                    Text(text = stringResource(KMR.strings.break_reminder_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = onStopReading) {
                    Text(text = stringResource(KMR.strings.break_reminder_stop))
                }
            },
        )
    }
}
