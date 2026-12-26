package eu.kanade.tachiyomi.data.saver

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import androidx.core.net.toFile
import androidx.core.net.toUri
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.storage.getUriCompat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.i18n.MR
import java.io.File
import kotlin.time.Duration.Companion.seconds

/**
 * The pages that were saved while reading. Android only tells about the ones that this installation of the app saved,
 * so pages from before the app was installed again aren't among them.
 */
class SavedPages(
    private val context: Context,
    private val imageSaver: ImageSaver,
) {

    /** Every page, the last saved one first. */
    suspend fun getAll(): List<SavedPage> = withIOContext {
        val shared = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) getFromMediaStore() else getFromPictures()
        val private = Location.Private.directory(context).listFiles().orEmpty()
            .filter { it.isFile }
            .map { it.toSavedPage(isInApp = true) }
        (shared + private).sortedByDescending { it.savedAt }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun getFromMediaStore(): List<SavedPage> {
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val folder = "${Environment.DIRECTORY_PICTURES}/${context.stringResource(MR.strings.app_name)}/"
        return context.contentResolver.query(
            collection,
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATE_ADDED,
            ),
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("$folder%"),
            null,
        )
            ?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(
                            SavedPage(
                                uri = ContentUris.withAppendedId(collection, cursor.getLong(0)),
                                name = cursor.getString(1).orEmpty(),
                                savedAt = cursor.getLong(2).seconds.inWholeMilliseconds,
                                isInApp = false,
                            ),
                        )
                    }
                }
            }
            .orEmpty()
    }

    private fun getFromPictures(): List<SavedPage> {
        return Location.Pictures.create().directory(context).walk()
            .filter { it.isFile && it.extension.lowercase() in IMAGE_EXTENSIONS }
            .map { it.toSavedPage(isInApp = false) }
            .toList()
    }

    private fun File.toSavedPage(isInApp: Boolean) = SavedPage(
        uri = toUri(),
        name = name,
        savedAt = lastModified(),
        isInApp = isInApp,
    )

    /** @return whether it's gone. */
    suspend fun delete(page: SavedPage): Boolean = withIOContext {
        try {
            if (page.uri.scheme == "file") {
                page.uri.toFile().delete().also { if (!page.isInApp) DiskUtil.scanMedia(context, page.uri) }
            } else {
                context.contentResolver.delete(page.uri, null, null) > 0
            }
        } catch (_: SecurityException) {
            false
        }
    }

    /** Makes a page that is only in the app public: it's in the gallery of the phone from then on. */
    suspend fun moveToPictures(page: SavedPage) = withIOContext {
        imageSaver.save(
            Image.Page(
                inputStream = { context.contentResolver.openInputStream(page.uri)!! },
                name = page.name.substringBeforeLast('.'),
                location = Location.Pictures.create(),
            ),
        )
        page.uri.toFile().delete()
    }

    /** An address that other apps can open. */
    fun getShareUri(page: SavedPage): Uri {
        return if (page.uri.scheme == "file") page.uri.toFile().getUriCompat(context) else page.uri
    }

    private companion object {
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "heif", "jxl")
    }
}

/**
 * @property savedAt In milliseconds.
 * @property isInApp Whether it's stored where only the app can see it.
 * @property isPrivate Whether to show it only while the private library is unlocked.
 */
@Immutable
data class SavedPage(
    val uri: Uri,
    val name: String,
    val savedAt: Long,
    val isInApp: Boolean,
    val isPrivate: Boolean = isInApp,
)

/**
 * Pages of titles that became private after they were saved are private too. Their files start with the title.
 *
 * @param privateTitles As they're written in file names.
 */
internal fun isOfPrivateTitle(name: String, privateTitles: Collection<String>): Boolean {
    return privateTitles.any { it.isNotEmpty() && name.startsWith(it) }
}
