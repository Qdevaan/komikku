package eu.kanade.tachiyomi.data.backup

import android.content.Context
import android.net.Uri
import com.hippo.unifile.UniFile
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Finds the backups that this app, or another version of it, left in a storage folder.
 */
object BackupFinder {
    // The part before the date is the id of the app that made it
    private val FILENAME_REGEX = """.+_(\d{4}-\d{2}-\d{2}_\d{2}-\d{2})\.tachibk""".toRegex()
    private val PRIVATE_FILENAME_REGEX = """.+_p_\d{4}-\d{2}-\d{2}_\d{2}-\d{2}\.tachibk""".toRegex()
    private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")

    data class FoundBackup(val uri: Uri, val date: LocalDateTime)

    /** Slow, don't call this from the main thread. */
    fun findLatest(context: Context, storageFolder: Uri): FoundBackup? {
        val folder = UniFile.fromUri(context, storageFolder) ?: return null
        val files = listOfNotNull(folder.findFile("autobackup"), folder)
            .flatMap { it.listFiles().orEmpty().toList() }
        val name = findLatest(files.mapNotNull { it.name }) ?: return null
        return FoundBackup(files.first { it.name == name }.uri, getDate(name) ?: return null)
    }

    /** Leaves out backups with only the private library, because the normal ones have those entries too. */
    fun findLatest(filenames: List<String>): String? {
        return filenames.filterNot(::isOnlyPrivate)
            .mapNotNull { name -> getDate(name)?.let { name to it } }
            .maxByOrNull { (_, date) -> date }
            ?.first
    }

    fun isOnlyPrivate(filename: String): Boolean = PRIVATE_FILENAME_REGEX.matches(filename)

    /** @return When the backup was made, or null if [filename] isn't the name of a backup. */
    fun getDate(filename: String): LocalDateTime? {
        val date = FILENAME_REGEX.matchEntire(filename)?.groupValues?.get(1) ?: return null
        return try {
            LocalDateTime.parse(date, DATE_FORMAT)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
