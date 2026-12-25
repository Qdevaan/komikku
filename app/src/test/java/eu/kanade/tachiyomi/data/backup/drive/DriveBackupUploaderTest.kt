package eu.kanade.tachiyomi.data.backup.drive

import eu.kanade.tachiyomi.data.backup.drive.DriveBackupUploader.LocalBackup
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.jupiter.api.Test
import java.io.IOException
import java.security.MessageDigest

class DriveBackupUploaderTest {

    private val drive = FakeDrive()
    private val auth = FakeAuth()
    private val client = DriveBackupClient(OkHttpClient.Builder().addInterceptor(drive).build(), auth)
    private val uploader = DriveBackupUploader(client, APP, "phone")

    private fun encrypted(content: String) = "KMKBAK01$content".toByteArray()

    private fun local(name: String, data: ByteArray = encrypted(name)) = LocalBackup(name) { data }

    private suspend fun names() = client.getBackups().map { it.name }

    @Test
    fun `uploads the latest normal and private backup`() = runTest {
        uploader.upload(
            listOf(
                local("${APP}_2026-12-01_08-00.tachibk"),
                local("${APP}_2026-12-02_08-00.tachibk"),
                local("${APP}_p_2026-12-02_08-01.tachibk"),
            ),
        )

        val backups = client.getBackups()
        backups.map { it.name } shouldBe
            listOf("${APP}_p_2026-12-02_08-01.tachibk", "${APP}_2026-12-02_08-00.tachibk")
        client.download(backups.last()) shouldBe encrypted("${APP}_2026-12-02_08-00.tachibk")
    }

    @Test
    fun `never uploads a backup that isn't encrypted`() = runTest {
        shouldThrow<DriveBackupUploader.NotEncryptedException> {
            uploader.upload(listOf(local("${APP}_2026-12-01_08-00.tachibk", "my library".toByteArray())))
        }

        drive.sent.none { it.contains("my library") } shouldBe true
        names() shouldBe emptyList()
    }

    @Test
    fun `leaves out other files and backups of other versions of the app`() = runTest {
        uploader.upload(
            listOf(
                local("app.komikku_2026-12-05_08-00.tachibk"),
                local("${APP}_2026-12-01_08-00.tachibk"),
                local("${APP}_notes.txt"),
            ),
        )

        names() shouldBe listOf("${APP}_2026-12-01_08-00.tachibk")
    }

    @Test
    fun `doesn't upload the same backup twice`() = runTest {
        val files = listOf(local("${APP}_2026-12-01_08-00.tachibk"))

        uploader.upload(files)
        uploader.upload(files)

        names() shouldBe listOf("${APP}_2026-12-01_08-00.tachibk")
    }

    @Test
    fun `keeps the latest backups of this phone and all of other phones`() = runTest {
        DriveBackupUploader(client, APP, "old phone").upload(listOf(local("${APP}_2025-01-01_08-00.tachibk")))
        (1..6).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }

        names() shouldContainExactlyInAnyOrder
            (3..6).map { "${APP}_2026-12-0${it}_08-00.tachibk" } + "${APP}_2025-01-01_08-00.tachibk"
        drive.folderCount shouldBe 1
    }

    @Test
    fun `a failed upload deletes no backups`() = runTest {
        (1..4).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }
        val before = names()

        drive.failUploads = true
        val error = shouldThrow<DriveException> {
            uploader.upload(listOf(local("${APP}_2026-12-05_08-00.tachibk")))
        }

        error.reason shouldBe "storageQuotaExceeded"
        error.isTemporary shouldBe false
        names() shouldBe before
    }

    @Test
    fun `removes a damaged upload and keeps the old backups`() = runTest {
        (1..4).forEach { uploader.upload(listOf(local("${APP}_2026-12-0${it}_08-00.tachibk"))) }
        val before = names()

        drive.damageUploads = true
        shouldThrow<IOException> { uploader.upload(listOf(local("${APP}_2026-12-05_08-00.tachibk"))) }

        names() shouldBe before
    }

    @Test
    fun `gets a new token when Google doesn't accept the old one`() = runTest {
        drive.validToken = "token 1"
        names() shouldBe emptyList()
        auth.discarded shouldBe listOf("token 0")

        drive.validToken = "another"
        shouldThrow<SignInRequiredException> { client.getBackups() }
    }

    private class FakeAuth : DriveBackupClient.Auth {
        val discarded = mutableListOf<String>()

        override suspend fun getToken() = "token ${discarded.size}"

        override suspend fun discardToken(token: String) {
            discarded += token
        }
    }

    /** Answers the requests like Google Drive does. */
    private class FakeDrive : Interceptor {
        private class StoredFile(val metadata: JsonObject, var data: ByteArray)

        private val files = linkedMapOf<String, StoredFile>()
        private var lastId = 0
        val sent = mutableListOf<String>()
        var validToken = "token 0"
        var failUploads = false
        var damageUploads = false

        val folderCount get() = files.values.count { it.type == "folder" }

        private val StoredFile.type
            get() = metadata.getValue("appProperties").jsonObject.getValue("type").jsonPrimitive.content

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            if (request.header("Authorization") != "Bearer $validToken") return respond(request, 401, "{}")
            val body = Buffer().also { request.body?.writeTo(it) }.readByteArray()
            sent += body.decodeToString()
            val url = request.url
            return when (request.method) {
                "GET" if url.queryParameter("alt") == "media" ->
                    respond(request, 200, files.getValue(url.pathSegments.last()).data)
                "GET" -> respond(request, 200, list(url.queryParameter("q")!!))
                "DELETE" -> {
                    files.remove(url.pathSegments.last())
                    respond(request, 204, "")
                }
                "POST" if url.queryParameter("uploadType") == "resumable" -> if (failUploads) {
                    val error = """{"error":{"message":"Full","errors":[{"reason":"storageQuotaExceeded"}]}}"""
                    respond(request, 403, error)
                } else {
                    respond(request, 200, "").newBuilder()
                        .header("Location", "https://www.googleapis.com/upload/${add(body)}")
                        .build()
                }
                "POST" -> respond(request, 200, """{"id":"${add(body)}"}""")
                "PUT" -> {
                    val id = url.pathSegments.last()
                    val data = if (damageUploads) body.copyOf(body.size - 1) else body
                    files.getValue(id).data = data
                    val md5 = MessageDigest.getInstance("MD5").digest(data).joinToString("") { "%02x".format(it) }
                    respond(request, 200, """{"id":"$id","md5Checksum":"$md5"}""")
                }
                else -> error("Unexpected request: $request")
            }
        }

        private fun add(metadata: ByteArray): String {
            val id = "file${++lastId}"
            files[id] = StoredFile(Json.parseToJsonElement(metadata.decodeToString()).jsonObject, byteArrayOf())
            return id
        }

        private fun list(query: String): String {
            val type = query.substringAfter("value='").substringBefore("'")
            return buildJsonObject {
                putJsonArray("files") {
                    files.filterValues { it.type == type }.forEach { (id, file) ->
                        add(
                            buildJsonObject {
                                put("id", id)
                                put("name", file.metadata.getValue("name"))
                                put("size", file.data.size.toString())
                                put("appProperties", file.metadata.getValue("appProperties"))
                            },
                        )
                    }
                }
            }.toString()
        }

        private fun respond(request: Request, code: Int, body: String) = respond(request, code, body.toByteArray())

        private fun respond(request: Request, code: Int, body: ByteArray): Response {
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
    }

    private companion object {
        const val APP = "app.komikku.beta"
    }
}
