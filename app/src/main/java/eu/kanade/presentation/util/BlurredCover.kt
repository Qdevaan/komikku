package eu.kanade.presentation.util

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

private const val WIDTH = 40
private const val RADIUS = 3
private const val PASSES = 2

/**
 * Turns a picture into a tiny blurred one, which looks smooth when it's enlarged.
 *
 * The picture is blurred once in the background, while Modifier.blur blurs the enlarged one again for each frame, and
 * doesn't do anything before Android 12.
 */
object BlurredCover : Transformation() {
    override val cacheKey = "BlurredCover-$WIDTH-$RADIUS-$PASSES"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val height = (WIDTH * input.height / input.width.coerceAtLeast(1)).coerceIn(1, WIDTH * 4)
        val small = Bitmap.createScaledBitmap(input, WIDTH, height, true)
        var pixels = IntArray(WIDTH * height)
        small.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, height)
        repeat(PASSES) { pixels = boxBlur(pixels, WIDTH, height, RADIUS) }
        return Bitmap.createBitmap(pixels, WIDTH, height, Bitmap.Config.ARGB_8888)
    }
}

/** Gives each pixel the average color of the ones around it. The edges are repeated outwards. */
internal fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
    val rows = IntArray(pixels.size)
    for (y in 0..<height) {
        for (x in 0..<width) {
            rows[y * width + x] = averageColor(radius) { pixels[y * width + (x + it).coerceIn(0, width - 1)] }
        }
    }
    return IntArray(pixels.size) { i ->
        averageColor(radius) { rows[(i / width + it).coerceIn(0, height - 1) * width + i % width] }
    }
}

private inline fun averageColor(radius: Int, colorAt: (offset: Int) -> Int): Int {
    var alpha = 0
    var red = 0
    var green = 0
    var blue = 0
    for (offset in -radius..radius) {
        val color = colorAt(offset)
        alpha += color ushr 24
        red += color shr 16 and 0xFF
        green += color shr 8 and 0xFF
        blue += color and 0xFF
    }
    val count = radius * 2 + 1
    return (alpha / count shl 24) or (red / count shl 16) or (green / count shl 8) or (blue / count)
}
