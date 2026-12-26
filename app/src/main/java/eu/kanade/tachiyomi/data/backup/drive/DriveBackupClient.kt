package eu.kanade.tachiyomi.data.backup.drive

import eu.kanade.tachiyomi.data.backup.BackupFinder
import eu.kanade.tachiyomi.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Keeps backup files in a folder of the user's Google Drive. The app can only see the files that it made itself.
 */
class DriveBackupClient(
    private val client: OkHttpClient,
    private val auth: Auth,
) {
    interface Auth {
        /** @throws SignInRequiredException if the user has to sign in first. */
        suspend fun getToken(): String

        /** Call this when Google doesn't accept [token] anymore, so the next one is new. */
        suspend fun discardToken(token: String)
    }

    /** @return The backups of all the user's phones, latest first. */
    suspend fun getBackups(): List<DriveBackup> {
        return getFiles(TYPE_BACKUP).sortedByDescending { it.date ?: LocalDateTime.MIN }
    }

    /** @return What the user's phones sync with each other. Usually it's one file, or more if they did it at once. */
    suspend fun getSyncFiles(): List<DriveBackup> = getFiles(TYPE_SYNC)

    private suspend fun getFiles(type: String): List<DriveBackup> {
        return search(type).map { file ->
            DriveBackup(
                id = file.id,
                name = file.name,
                size = file.size?.toLongOrNull() ?: 0,
                deviceId = file.appProperties[DEVICE_KEY].orEmpty(),
            )
        }
    }

    suspend fun uploadSyncFile(data: ByteArray, deviceId: String) = upload(SYNC_FILE_NAME, data, deviceId, TYPE_SYNC)

    /** Checks that Google Drive got the same bytes, and deletes the file again if it didn't. */
    suspend fun upload(name: String, data: ByteArray, deviceId: String, type: String = TYPE_BACKUP) {
        val folderId = getFolderId()
        val metadata = buildJsonObject {
            put("name", name)
            put("mimeType", BACKUP_MIME_TYPE)
            putJsonArray("parents") { add(folderId) }
            putJsonObject("appProperties") {
                put(TYPE_KEY, type)
                put(DEVICE_KEY, deviceId)
            }
        }
        // The kind of upload that has no size limit: the first request gives the address for the data
        val startUrl = UPLOAD_URL.toHttpUrl().newBuilder()
            .addQueryParameter("uploadType", "resumable")
            .addQueryParameter("fields", "id,md5Checksum")
            .build()
        val start = Request.Builder()
            .url(startUrl)
            .post(metadata.toString().toRequestBody(JSON_MIME_TYPE))
            .build()
        val dataUrl = call(start) { it.header("Location") } ?: throw IOException("Google Drive gave no upload address")

        val upload = Request.Builder()
            .url(dataUrl)
            .put(data.toRequestBody(BACKUP_MIME_TYPE.toMediaType()))
            .build()
        val file = call(upload) { json.decodeFromString<UploadedFile>(it.body.string()) }
        if (!file.md5Checksum.equals(getMd5(data), ignoreCase = true)) {
            delete(file.id)
            throw IOException("The upload to Google Drive got damaged")
        }
    }

    suspend fun download(backup: DriveBackup): ByteArray {
        val url = FILES_URL.toHttpUrl().newBuilder()
            .addPathSegment(backup.id)
            .addQueryParameter("alt", "media")
            .build()
        return call(Request.Builder().url(url).build()) { it.body.bytes() }
    }

    suspend fun delete(id: String) {
        val url = FILES_URL.toHttpUrl().newBuilder().addPathSegment(id).build()
        try {
            call(Request.Builder().url(url).delete().build()) {}
        } catch (e: DriveException) {
            // It's gone already
            if (e.code != 404) throw e
        }
    }

    private suspend fun getFolderId(): String {
        search(TYPE_FOLDER).firstOrNull()?.let { return it.id }

        val metadata = buildJsonObject {
            put("name", FOLDER_NAME)
            put("mimeType", FOLDER_MIME_TYPE)
            putJsonObject("appProperties") { put(TYPE_KEY, TYPE_FOLDER) }
        }
        val request = Request.Builder()
            .url(FILES_URL)
            .post(metadata.toString().toRequestBody(JSON_MIME_TYPE))
            .build()
        return call(request) { json.decodeFromString<UploadedFile>(it.body.string()).id }
    }

    private suspend fun search(type: String): List<DriveFile> {
        val url = FILES_URL.toHttpUrl().newBuilder()
            .addQueryParameter("q", "trashed = false and appProperties has { key='$TYPE_KEY' and value='$type' }")
            .addQueryParameter("fields", "files(id,name,size,appProperties)")
            .addQueryParameter("pageSize", "1000")
            .build()
        return call(Request.Builder().url(url).build()) {
            json.decodeFromString<DriveFiles>(it.body.string()).files
        }
    }

    private suspend fun <T> call(request: Request, read: (Response) -> T): T = withContext(Dispatchers.IO) {
        val token = auth.getToken()
        var response = send(request, token)
        if (response.code == 401) {
            response.close()
            auth.discardToken(token)
            response = send(request, auth.getToken())
        }
        response.use {
            if (it.code == 401) throw SignInRequiredException()
            if (!it.isSuccessful) throw getError(it)
            read(it)
        }
    }

    private suspend fun send(request: Request, token: String): Response {
        return client.newCall(request.newBuilder().header("Authorization", "Bearer $token").build()).await()
    }

    private fun getError(response: Response): DriveException {
        val error = try {
            json.decodeFromString<ErrorBody>(response.body.string()).error
        } catch (_: SerializationException) {
            null
        }
        return DriveException(
            code = response.code,
            reason = error?.errors?.firstOrNull()?.reason,
            message = error?.message ?: "HTTP ${response.code}",
        )
    }

    private fun getMd5(data: ByteArray): String {
        return MessageDigest.getInstance("MD5").digest(data).joinToString("") { "%02x".format(it) }
    }

    @Serializable
    private data class DriveFiles(val files: List<DriveFile> = emptyList())

    @Serializable
    private data class DriveFile(
        val id: String,
        val name: String = "",
        val size: String? = null,
        val appProperties: Map<String, String> = emptyMap(),
    )

    @Serializable
    private data class UploadedFile(val id: String, val md5Checksum: String? = null)

    @Serializable
    private data class ErrorBody(val error: ErrorDetails? = null)

    @Serializable
    private data class ErrorDetails(val message: String? = null, val errors: List<ErrorReason> = emptyList())

    @Serializable
    private data class ErrorReason(val reason: String? = null)

    companion object {
        private const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

        private const val FOLDER_NAME = "Komikku backups"
        private const val SYNC_FILE_NAME = "Komikku sync"
        private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        private const val BACKUP_MIME_TYPE = "application/octet-stream"
        private val JSON_MIME_TYPE = "application/json; charset=utf-8".toMediaType()

        // Only this app can see these properties
        private const val TYPE_KEY = "type"
        private const val TYPE_FOLDER = "folder"
        private const val TYPE_BACKUP = "backup"
        private const val TYPE_SYNC = "sync"
        private const val DEVICE_KEY = "device"

        private val json = Json { ignoreUnknownKeys = true }

        /** Keeps the connection settings of the app, but not the cookies, cache and log that sources use. */
        fun createHttpClient(appClient: OkHttpClient): OkHttpClient {
            return appClient.newBuilder()
                .apply {
                    interceptors().clear()
                    networkInterceptors().clear()
                }
                .cookieJar(CookieJar.NO_COOKIES)
                .cache(null)
                .writeTimeout(1, TimeUnit.MINUTES)
                .callTimeout(8, TimeUnit.MINUTES)
                .build()
        }
    }
}

data class DriveBackup(
    val id: String,
    val name: String,
    val size: Long,
    val deviceId: String,
) {
    val date: LocalDateTime? = BackupFinder.getDate(name)
    val isOnlyPrivate: Boolean = BackupFinder.isOnlyPrivate(name)
}

class SignInRequiredException : Exception("Not signed in to Google Drive")

class DriveException(val code: Int, val reason: String?, message: String) : Exception(message) {
    /** Whether trying again later can help. */
    val isTemporary = code == 429 || code >= 500 || reason == "rateLimitExceeded" || reason == "userRateLimitExceeded"
}
