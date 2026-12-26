package eu.kanade.tachiyomi.ui.reader.sharpen

import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okio.Buffer
import okio.BufferedSource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.decoder.ImageDecoder
import kotlin.math.min
import kotlin.math.sqrt

/** Enlarges pages that are smaller than the screen with sharp lines, instead of the screen stretching them. */
object PageSharpener {

    /** One at a time, since a page needs much more memory while it's worked on. */
    private val mutex = Mutex()

    /**
     * @param source Isn't read, only looked at.
     * @param viewWidth How wide the page is shown.
     * @return null if the page is large enough already, or too large to be worked on.
     */
    suspend fun sharpen(source: BufferedSource, viewWidth: Int, cropBorders: Boolean): Bitmap? = try {
        val copy = Buffer().also { source.peek().readAll(it) }
        mutex.withLock { withContext(Dispatchers.Default) { sharpen(copy, viewWidth, cropBorders) } }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.ERROR, e) { "Can't sharpen the page" }
        null
    } catch (e: OutOfMemoryError) {
        logcat(LogPriority.ERROR, e) { "Not enough memory to sharpen the page" }
        null
    }

    private suspend fun sharpen(source: Buffer, viewWidth: Int, cropBorders: Boolean): Bitmap? {
        val decoder = ImageDecoder.newInstance(source.inputStream(), cropBorders) ?: return null
        val width = decoder.width
        val height = decoder.height
        val scale = getScale(width, height, viewWidth)
        if (scale == null) {
            decoder.recycle()
            return null
        }
        val image = decoder.decode().also { decoder.recycle() } ?: return null
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)

        val upscaler = Upscaler(
            source = pixels,
            width = image.width,
            height = image.height,
            targetWidth = (image.width * scale).toInt(),
            targetHeight = (image.height * scale).toInt(),
        )
        val enlarged = IntArray(upscaler.targetWidth * upscaler.targetHeight)
        inParallel(upscaler.targetHeight) { start, end -> upscaler.enlarge(enlarged, start, end) }
        val result = IntArray(enlarged.size)
        inParallel(upscaler.targetHeight) { start, end -> upscaler.sharpen(enlarged, result, start, end) }
        return Bitmap.createBitmap(
            result,
            upscaler.targetWidth,
            upscaler.targetHeight,
            Bitmap.Config.ARGB_8888,
        )
    }

    /** @return null if it isn't worth it. */
    internal fun getScale(width: Int, height: Int, viewWidth: Int): Float? {
        if (width <= 0 || height <= 0) return null
        val largest = sqrt(MAX_PIXELS / (width.toFloat() * height))
        val scale = min(min(viewWidth.toFloat() / width, MAX_SCALE), largest)
        return scale.takeIf { it >= MIN_SCALE }
    }

    private suspend fun inParallel(rows: Int, block: (start: Int, end: Int) -> Unit) = coroutineScope {
        val threads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
        (0..<threads).forEach { index ->
            launch { block(rows * index / threads, rows * (index + 1) / threads) }
        }
    }

    private const val MIN_SCALE = 1.15f
    private const val MAX_SCALE = 2f
    private const val MAX_PIXELS = 8_000_000f
}
