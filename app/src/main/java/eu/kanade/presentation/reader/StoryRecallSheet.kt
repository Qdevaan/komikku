package eu.kanade.presentation.reader

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.presentation.components.Placeholder
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.decoder.ImageDecoder
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The last pages that the user read, to remember the story after a long time.
 *
 * @param lastRead When that was, in milliseconds.
 */
@Composable
fun StoryRecallSheet(
    pages: List<ReaderPage>,
    lastRead: Long,
    onDismissRequest: () -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = MaterialTheme.padding.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        ) {
            Column(modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium)) {
                Text(
                    text = stringResource(KMR.strings.label_previously),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(KMR.strings.previously_last_read, relativeTimeSpanString(lastRead)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LazyRow(
                modifier = Modifier.height(360.dp),
                // The last page is the one to go on from
                state = rememberLazyListState(initialFirstVisibleItemIndex = pages.lastIndex.coerceAtLeast(0)),
                contentPadding = PaddingValues(horizontal = MaterialTheme.padding.medium),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                items(pages) { RecalledPage(it) }
            }
            Button(
                onClick = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaterialTheme.padding.medium),
            ) {
                Text(stringResource(KMR.strings.action_continue_reading))
            }
        }
    }
}

@Composable
private fun RecalledPage(page: ReaderPage) {
    val image by produceState<ImageBitmap?>(null, page) { value = page.loadPreview() }
    val shown = image
    if (shown == null) {
        Placeholder(
            modifier = Modifier
                .fillMaxHeight()
                .width(240.dp),
        )
    } else {
        Image(
            bitmap = shown,
            contentDescription = null,
            // Long strips don't fit as a whole, so they show their middle
            contentScale = if (shown.height > shown.width * 2) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier
                .fillMaxHeight()
                .then(if (shown.height > shown.width * 2) Modifier.width(240.dp) else Modifier)
                .clip(MaterialTheme.shapes.small),
        )
    }
}

private suspend fun ReaderPage.loadPreview(): ImageBitmap? = try {
    coroutineScope {
        // It goes on until it's cancelled, also after the page is there
        val loading = launch { chapter.pageLoader?.loadPage(this@loadPreview) }
        statusFlow.first { it == Page.State.Ready }
        loading.cancel()
        withIOContext { decodePreview() }
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logcat(LogPriority.ERROR, e) { "Can't load the preview of a page" }
    null
}

private fun ReaderPage.decodePreview(): ImageBitmap? {
    val decoder = stream?.invoke()?.use { ImageDecoder.newInstance(it) } ?: return null
    var sampleSize = 1
    while (decoder.width.toLong() * decoder.height / (sampleSize * sampleSize) > MAX_PIXELS) sampleSize *= 2
    return decoder.decode(sampleSize = sampleSize).also { decoder.recycle() }?.asImageBitmap()
}

private const val MAX_PIXELS = 1_500_000
