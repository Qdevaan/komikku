package eu.kanade.tachiyomi.data.translate

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKit
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Box
import eu.kanade.tachiyomi.data.translate.SpeechBubbles.Line
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.decoder.ImageDecoder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ExecutionException
import kotlin.time.Duration.Companion.seconds

/**
 * Translates the text on a page with ML Kit. All of it happens on the phone: only the languages are downloaded, and
 * neither the page nor its text is sent anywhere.
 */
class PageTranslator(private val context: Application) {

    /** One at a time, since every page needs a lot of memory. */
    private val mutex = Mutex()

    /** They only start when they're needed, and not with the app. */
    private val isInitialized by lazy {
        MlKit.initialize(context)
        true
    }

    suspend fun hasLanguages(from: String, to: String): Boolean = withContext(Dispatchers.IO) {
        check(isInitialized)
        listOf(from, to).filter { it != TranslateLanguage.ENGLISH }.all {
            await(RemoteModelManager.getInstance().isModelDownloaded(TranslateRemoteModel.Builder(it).build()))
        }
    }

    /**
     * Downloads the languages first if they aren't on the phone yet.
     *
     * @return the page as an image with the translated text, or null if there's no text on it.
     */
    suspend fun translate(page: () -> InputStream, from: String, to: String): ByteArray? = mutex.withLock {
        withContext(Dispatchers.Default) {
            check(isInitialized)
            val image = decode(page) ?: throw IOException("Can't read the page")
            val bubbles = SpeechBubbles.group(findLines(image, from), hasSpaces = from !in WITHOUT_SPACES)
            if (bubbles.isEmpty()) return@withContext null

            val options = TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
            val translated = Translation.getClient(options).use { translator ->
                await(translator.downloadModelIfNeeded(DownloadConditions.Builder().build()))
                bubbles.map { bubble -> bubble.copy(text = await(translator.translate(bubble.text))) }
            }

            val result = image.copy(Bitmap.Config.ARGB_8888, true)
            TranslationPainter(result).draw(translated)
            ByteArrayOutputStream()
                .also { result.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
                .toByteArray()
        }
    }

    private suspend fun decode(page: () -> InputStream): Bitmap? = withContext(Dispatchers.IO) {
        val decoder = page().use { ImageDecoder.newInstance(it) } ?: return@withContext null
        var sampleSize = 1
        while (decoder.width.toLong() * decoder.height / (sampleSize * sampleSize) > MAX_PIXELS) sampleSize *= 2
        decoder.decode(sampleSize = sampleSize).also { decoder.recycle() }
    }

    private suspend fun findLines(image: Bitmap, language: String): List<Line> = getRecognizer(language).use { finder ->
        PageTiles.split(image.width, image.height).flatMap { tile ->
            val part = Bitmap.createBitmap(image, 0, tile.top, image.width, tile.bottom - tile.top)
            find(finder, part)
                .map { (text, box) ->
                    Line(text, Box(box.left, box.top + tile.top, box.right, box.bottom + tile.top))
                }
                .filter { tile.owns((it.box.top + it.box.bottom) / 2) }
        }
    }

    /** The first time, Google Play services has to download what it needs to read the script. */
    private suspend fun find(finder: TextRecognizer, image: Bitmap): List<Pair<String, Rect>> {
        repeat(MAX_TRIES) {
            try {
                return await(finder.process(InputImage.fromBitmap(image, 0)))
                    .textBlocks
                    .flatMap { it.lines }
                    .mapNotNull { line -> line.boundingBox?.let { line.text to it } }
            } catch (e: MlKitException) {
                if (e.errorCode != MlKitException.UNAVAILABLE) throw e
                delay(TIME_BETWEEN_TRIES)
            }
        }
        throw IOException("Text recognition isn't ready yet")
    }

    private fun getRecognizer(language: String): TextRecognizer = TextRecognition.getClient(
        when (language) {
            TranslateLanguage.JAPANESE -> JapaneseTextRecognizerOptions.Builder().build()
            TranslateLanguage.KOREAN -> KoreanTextRecognizerOptions.Builder().build()
            TranslateLanguage.CHINESE -> ChineseTextRecognizerOptions.Builder().build()
            else -> TextRecognizerOptions.DEFAULT_OPTIONS
        },
    )

    private suspend fun <T> await(task: Task<T>): T = runInterruptible(Dispatchers.IO) {
        try {
            Tasks.await(task)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    companion object {
        private const val QUALITY = 92
        private const val MAX_PIXELS = 24_000_000
        private const val MAX_TRIES = 30
        private val TIME_BETWEEN_TRIES = 3.seconds
        private val WITHOUT_SPACES = setOf(TranslateLanguage.JAPANESE, TranslateLanguage.CHINESE)

        /** Languages in scripts that the text recognition can't read. */
        private val NOT_READABLE = setOf(
            "ar", "be", "bg", "bn", "el", "fa", "gu", "he", "hi", "ka", "kn", "mk", "mr", "ru", "ta", "te", "th",
            "uk", "ur",
        )

        fun getLanguagesTo(): List<String> = TranslateLanguage.getAllLanguages().sortedBy { getName(it) }

        fun getLanguagesFrom(): List<String> = getLanguagesTo().filter { it !in NOT_READABLE }

        /** @param tag The language of a source or the phone, which can include a script or region. */
        fun findLanguageFrom(tag: String): String? = findLanguage(tag)?.takeIf { it !in NOT_READABLE }

        fun findLanguage(tag: String): String? {
            return TranslateLanguage.fromLanguageTag(Locale.forLanguageTag(tag.replace('_', '-')).language)
        }

        fun getName(language: String): String {
            return Locale.forLanguageTag(language).getDisplayName(Locale.getDefault())
                .replaceFirstChar { it.titlecase(Locale.getDefault()) }
        }
    }
}
