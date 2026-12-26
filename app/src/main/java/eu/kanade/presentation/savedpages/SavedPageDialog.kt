package eu.kanade.presentation.savedpages

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.kanade.tachiyomi.data.saver.SavedPage
import eu.kanade.tachiyomi.ui.reader.viewer.ReaderPageImageView
import logcat.LogPriority
import okio.Buffer
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A saved page over the whole screen, where it can be zoomed like in the reader.
 *
 * @param onPrevious Null if it's the first one.
 * @param onNext Null if it's the last one.
 * @param onMoveToPictures Null if it's in the gallery of the phone already.
 */
@Composable
fun SavedPageDialog(
    page: SavedPage,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onMoveToPictures: (() -> Unit)?,
    onDismissRequest: () -> Unit,
) {
    var question by remember(page) { mutableStateOf<Question?>(null) }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            ZoomableImage(uri = page.uri, modifier = Modifier.fillMaxSize())
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(MaterialTheme.padding.medium),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(horizontalArrangement = Arrangement.Center) {
                    PageAction(Icons.Outlined.Close, stringResource(MR.strings.action_close), onDismissRequest)
                    PageAction(
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        stringResource(KMR.strings.saved_pages_previous),
                        onPrevious,
                    )
                    PageAction(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        stringResource(KMR.strings.saved_pages_next),
                        onNext,
                    )
                    PageAction(Icons.Outlined.Share, stringResource(MR.strings.action_share), onShare)
                    if (onMoveToPictures != null) {
                        PageAction(
                            Icons.Outlined.LockOpen,
                            stringResource(KMR.strings.saved_pages_move),
                            onClick = { question = Question.MOVE },
                        )
                    }
                    PageAction(
                        Icons.Outlined.Delete,
                        stringResource(MR.strings.action_delete),
                        onClick = { question = Question.DELETE },
                    )
                }
            }
        }

        question?.let {
            AlertDialog(
                onDismissRequest = { question = null },
                text = {
                    Text(
                        text = stringResource(
                            when (it) {
                                Question.DELETE -> KMR.strings.saved_pages_delete_confirm
                                Question.MOVE -> KMR.strings.saved_pages_move_confirm
                            },
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            question = null
                            when (it) {
                                Question.DELETE -> onDelete()
                                Question.MOVE -> onMoveToPictures?.invoke()
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(
                                when (it) {
                                    Question.DELETE -> MR.strings.action_delete
                                    Question.MOVE -> KMR.strings.saved_pages_move
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { question = null }) {
                        Text(text = stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
    }
}

private enum class Question { DELETE, MOVE }

@Composable
private fun PageAction(icon: ImageVector, name: String, onClick: (() -> Unit)?) {
    IconButton(onClick = { onClick?.invoke() }, enabled = onClick != null) {
        Icon(imageVector = icon, contentDescription = name)
    }
}

@Composable
private fun ZoomableImage(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = remember(context) { ReaderPageImageView(context) }

    LaunchedEffect(view, uri) {
        try {
            val (source, isAnimated) = withIOContext { context.readImage(uri) }
            view.recycle()
            view.setImage(source, isAnimated, ReaderPageImageView.Config(zoomDuration = 500))
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't open a saved page" }
        }
    }
    AndroidView(factory = { view }, modifier = modifier, onRelease = { it.recycle() })
}

private fun Context.readImage(uri: Uri): Pair<Buffer, Boolean> {
    val source = contentResolver.openInputStream(uri)!!.use { Buffer().readFrom(it) }
    return source to ImageUtil.isAnimatedAndSupported(source)
}
