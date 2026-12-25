package eu.kanade.tachiyomi.data.download

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toFile
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.util.storage.DiskUtil
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Adds up the sizes of the files in a folder. With one query per folder, because asking for each page would take minutes.
 */
class DownloadSizeCalculator(private val context: Context) {

    suspend fun getSize(folder: UniFile): Long {
        val uri = folder.uri
        return if (uri.scheme == ContentResolver.SCHEME_FILE) {
            DiskUtil.getDirectorySize(uri.toFile())
        } else {
            getSize(uri, DocumentsContract.getDocumentId(uri))
        }
    }

    private suspend fun getSize(treeUri: Uri, documentId: String): Long {
        currentCoroutineContext().ensureActive()
        var size = 0L
        val folderIds = mutableListOf<String>()
        context.contentResolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId),
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == DocumentsContract.Document.MIME_TYPE_DIR) {
                    folderIds += cursor.getString(0)
                } else if (!cursor.isNull(2)) {
                    size += cursor.getLong(2)
                }
            }
        }
        return size + folderIds.sumOf { getSize(treeUri, it) }
    }
}
