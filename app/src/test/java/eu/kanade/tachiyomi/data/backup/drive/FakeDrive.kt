package eu.kanade.tachiyomi.data.backup.drive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.security.MessageDigest

/** Answers the requests like Google Drive does. */
class FakeDrive : Interceptor {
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
