package eu.kanade.presentation.privatelibrary

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Tells about wrong passwords once the private library is unlocked with the real one. */
@Composable
fun WrongPasswordAlert() {
    val lock = remember { Injekt.get<PrivateLibraryLock>() }
    val isUnlocked by lock.isUnlocked.collectAsState()
    val attempts by lock.wrongAttempts.collectAsState(initial = emptyList())
    if (!isUnlocked || attempts.isEmpty()) return

    val lastTime = remember(attempts) {
        Instant.ofEpochMilli(attempts.last())
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }
    AlertDialog(
        onDismissRequest = lock::dismissWrongAttempts,
        title = { Text(text = stringResource(KMR.strings.private_library_wrong_attempts)) },
        text = {
            Text(text = stringResource(KMR.strings.private_library_wrong_attempts_message, attempts.size, lastTime))
        },
        confirmButton = {
            TextButton(onClick = lock::dismissWrongAttempts) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}
