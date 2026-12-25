package eu.kanade.tachiyomi.data.download

import android.content.Context
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.storage.DiskUtil
import mihon.core.archive.ZipWriter
import mihon.core.archive.archiveReader
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.storage.nameWithoutExtension
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns chapters that are already downloaded into archives with the CBZ password.
 */
class DownloadLocker(private val context: Context) {

    /** Archives that are known to have a password, so they aren't opened again every time. */
    private val lockedUris = ConcurrentHashMap.newKeySet<String>()

    /**
     * Does nothing if [chapter] is locked already. The original is only deleted after the new archive was opened with
     * the password.
     *
     * @param chapter a folder with images or a CBZ file in [mangaDir].
     */
    fun lock(mangaDir: UniFile, chapter: UniFile) {
        val name = chapter.name ?: return
        if (name.endsWith(Downloader.TMP_DIR_SUFFIX) || chapter.uri.toString() in lockedUris) return
        val isFolder = chapter.isDirectory
        if (!isFolder && chapter.extension != "cbz") return
        if (!isFolder && chapter.archiveReader(context).use { it.encrypted }) {
            lockedUris += chapter.uri.toString()
            return
        }
        val availableSpace = DiskUtil.getAvailableStorageSpace(mangaDir)
        if (availableSpace != -1L && availableSpace < MIN_SPACE) return

        val archiveName = (if (isFolder) name else chapter.nameWithoutExtension) + ".cbz"
        // Left from an app that was closed in the middle of this
        mangaDir.findFile(archiveName + Downloader.TMP_DIR_SUFFIX)?.delete()
        if (isFolder && mangaDir.findFile(archiveName) != null) return
        val archive = mangaDir.createFile(archiveName + Downloader.TMP_DIR_SUFFIX) ?: return
        try {
            val fileCount = if (isFolder) copyFolder(chapter, archive) else copyArchive(chapter, archive)
            check(fileCount > 0) { "Nothing to lock" }
            archive.archiveReader(context).use { reader ->
                check(reader.encrypted && reader.wrongPassword == false) { "The new archive can't be opened" }
                check(reader.useEntries { it.count() } == fileCount) { "The new archive isn't complete" }
            }
        } catch (e: Exception) {
            archive.delete()
            throw e
        }
        check(chapter.delete()) { "Failed to delete the chapter without a password" }
        check(archive.renameTo(archiveName)) { "Failed to rename the new archive" }
        lockedUris += archive.uri.toString()
    }

    private fun copyFolder(folder: UniFile, archive: UniFile): Int {
        val files = folder.listFiles().orEmpty().filter { it.isFile && it.name != DiskUtil.NOMEDIA_FILE }
        ZipWriter(context, archive, encrypt = true).use { writer -> files.forEach(writer::write) }
        return files.size
    }

    private fun copyArchive(source: UniFile, archive: UniFile): Int {
        return source.archiveReader(context).use { reader ->
            val names = reader.useEntries { entries -> entries.filter { it.isFile }.map { it.name }.toList() }
            ZipWriter(context, archive, encrypt = true).use { writer ->
                names.forEach { name ->
                    val data = checkNotNull(reader.getInputStream(name)).use { it.readBytes() }
                    writer.write(data, name)
                }
            }
            names.size
        }
    }

    companion object {
        private const val MIN_SPACE = 200L * 1024 * 1024
    }
}
