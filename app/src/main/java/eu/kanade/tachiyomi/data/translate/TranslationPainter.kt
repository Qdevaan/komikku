package eu.kanade.tachiyomi.data.translate

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withTranslation
import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Box
import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Bubble
import kotlin.math.max
import kotlin.math.min

/** Writes translated text over the original one. */
class TranslationPainter(private val page: Bitmap) {

    private val canvas = Canvas(page)
    private val background = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    fun draw(bubbles: List<Bubble>) {
        // All of the colors first, or a bubble could take the color of the text that was just written next to it
        val colors = bubbles.map { getColorAround(it.box) }
        bubbles.zip(colors).forEach { (bubble, color) -> draw(bubble, color) }
    }

    private fun draw(bubble: Bubble, color: Int) {
        val space = getSpace(bubble.box)
        val padding = page.width * PADDING
        val width = (space.width() - 2 * padding).toInt().coerceAtLeast(1)
        val height = space.height() - 2 * padding

        val minSize = page.width * MIN_TEXT_SIZE
        textPaint.color = if (ColorUtils.calculateLuminance(color) > 0.4) Color.BLACK else Color.WHITE
        textPaint.textSize = page.width * MAX_TEXT_SIZE
        var layout = createLayout(bubble.text, width)
        while (textPaint.textSize > minSize && !layout.fits(width, height)) {
            textPaint.textSize = max(textPaint.textSize * 0.92f, minSize)
            layout = createLayout(bubble.text, width)
        }

        // Rather cover more of the picture than cut off text
        val missing = max(0f, layout.height - height)
        space.inset(0f, -missing / 2)
        space.offset(0f, max(0f, -space.top) - max(0f, space.bottom - page.height))

        background.color = color
        canvas.drawRoundRect(space, padding * 2, padding * 2, background)
        canvas.withTranslation(space.left + padding, space.centerY() - layout.height / 2f) { layout.draw(this) }
    }

    /** Vertical text leaves a narrow space, where translated text needs a wider one. */
    private fun getSpace(box: Box): RectF {
        val width = if (box.height > box.width * 1.3f) min(box.width * 2f, box.height * 0.9f) else box.width.toFloat()
        val margin = page.width * PADDING
        val center = (box.left + box.right) / 2f
        val half = min(max(width, box.width.toFloat()) / 2 + margin, page.width / 2f)
        val left = (center - half).coerceIn(0f, page.width - 2 * half)
        return RectF(left, box.top - margin, left + 2 * half, box.bottom + margin)
    }

    private fun createLayout(text: String, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, textPaint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .build()
    }

    /** A word that's wider than the space gets split, which is harder to read than small text. */
    private fun StaticLayout.fits(width: Int, height: Float): Boolean {
        return this.height <= height && text.split(' ', '\n').all { textPaint.measureText(it) <= width }
    }

    /** The color that most places right outside of the text have. */
    private fun getColorAround(box: Box): Int {
        val margin = (page.width * PADDING / 2).toInt().coerceAtLeast(2)
        val left = (box.left - margin).coerceIn(0, page.width - 1)
        val right = (box.right + margin).coerceIn(0, page.width - 1)
        val top = (box.top - margin).coerceIn(0, page.height - 1)
        val bottom = (box.bottom + margin).coerceIn(0, page.height - 1)
        val colors = (0..SAMPLES).flatMap { step ->
            val x = left + (right - left) * step / SAMPLES
            val y = top + (bottom - top) * step / SAMPLES
            listOf(page.getPixel(x, top), page.getPixel(x, bottom), page.getPixel(left, y), page.getPixel(right, y))
        }
        return colors.sortedBy { ColorUtils.calculateLuminance(it) }[colors.size / 2]
    }

    private companion object {
        // Parts of the width of the page
        const val PADDING = 0.008f
        const val MAX_TEXT_SIZE = 0.045f
        const val MIN_TEXT_SIZE = 0.018f
        const val SAMPLES = 12
    }
}
