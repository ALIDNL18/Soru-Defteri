package com.example.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class DriveApiException(val code: Int, message: String) : IOException(message)

/**
 * Lightweight Google Drive REST API v3 client scoped exclusively to drive.file.
 * Accepts a short-lived Bearer access token in memory per sync session.
 */
class DriveRestClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun findFolder(accessToken: String, folderName: String): String? =
        withContext(Dispatchers.IO) {
            val escaped = folderName.replace("'", "\\'")
            val query = "name = '$escaped' and mimeType = '$MIME_FOLDER' and trashed = false"
            val url = "$API_BASE/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("fields", "files(id,name)")
                .addQueryParameter("pageSize", "1")
                .addQueryParameter("spaces", "drive")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw DriveApiException(response.code, parseErrorMessage(body, response.code))
                }
                val files = JSONObject(body).optJSONArray("files") ?: return@withContext null
                if (files.length() == 0) null else files.getJSONObject(0).optString("id").takeIf { it.isNotBlank() }
            }
        }

    suspend fun checkFileExists(accessToken: String, fileId: String): Boolean =
        withContext(Dispatchers.IO) {
            val url = "$API_BASE/files/$fileId".toHttpUrl().newBuilder()
                .addQueryParameter("fields", "id,trashed")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext false
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401 || response.code == 403) {
                        throw DriveApiException(response.code, parseErrorMessage(body, response.code))
                    }
                    return@withContext false
                }
                !JSONObject(body).optBoolean("trashed", false)
            }
        }

    suspend fun createFolder(accessToken: String, folderName: String): String =
        withContext(Dispatchers.IO) {
            val meta = JSONObject()
                .put("name", folderName)
                .put("mimeType", MIME_FOLDER)
                .toString()

            val request = Request.Builder()
                .url("$API_BASE/files?fields=id")
                .header("Authorization", "Bearer $accessToken")
                .post(meta.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw DriveApiException(response.code, parseErrorMessage(body, response.code))
                }
                JSONObject(body).getString("id")
            }
        }

    suspend fun findFileInFolder(accessToken: String, folderId: String, fileName: String): String? =
        withContext(Dispatchers.IO) {
            val escaped = fileName.replace("'", "\\'")
            val query = "name = '$escaped' and '$folderId' in parents and trashed = false"
            val url = "$API_BASE/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .addQueryParameter("fields", "files(id,name)")
                .addQueryParameter("pageSize", "1")
                .addQueryParameter("spaces", "drive")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw DriveApiException(response.code, parseErrorMessage(body, response.code))
                }
                val files = JSONObject(body).optJSONArray("files") ?: return@withContext null
                if (files.length() == 0) null else files.getJSONObject(0).optString("id").takeIf { it.isNotBlank() }
            }
        }

    suspend fun downloadBytes(accessToken: String, fileId: String): ByteArray =
        withContext(Dispatchers.IO) {
            val url = "$API_BASE/files/$fileId?alt=media"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    throw DriveApiException(response.code, parseErrorMessage(body, response.code))
                }
                response.body?.bytes() ?: ByteArray(0)
            }
        }

    suspend fun uploadMultipart(
        accessToken: String,
        fileName: String,
        mimeType: String,
        content: ByteArray,
        parentFolderId: String,
        existingFileId: String? = null
    ): String = withContext(Dispatchers.IO) {
        val metadata = JSONObject().put("name", fileName).apply {
            if (existingFileId == null) {
                put("parents", org.json.JSONArray().put(parentFolderId))
            }
        }.toString()

        val multipartBody = MultipartBody.Builder("soru_defteri_boundary")
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody(JSON_MEDIA_TYPE))
            .addPart(content.toRequestBody(mimeType.toMediaType()))
            .build()

        val requestBuilder = Request.Builder()
            .header("Authorization", "Bearer $accessToken")

        val request = if (existingFileId != null) {
            requestBuilder
                .url("$UPLOAD_BASE/files/$existingFileId?uploadType=multipart&fields=id")
                .patch(multipartBody)
                .build()
        } else {
            requestBuilder
                .url("$UPLOAD_BASE/files?uploadType=multipart&fields=id")
                .post(multipartBody)
                .build()
        }

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw DriveApiException(response.code, parseErrorMessage(body, response.code))
            }
            JSONObject(body).getString("id")
        }
    }

    suspend fun deleteFileQuietly(accessToken: String, fileId: String) =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("$API_BASE/files/$fileId")
                    .header("Authorization", "Bearer $accessToken")
                    .delete()
                    .build()
                client.newCall(request).execute().close()
            }
        }

    private fun parseErrorMessage(body: String, code: Int): String {
        val parsed = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return if (!parsed.isNullOrBlank()) "Drive API ($code): $parsed" else "Drive API hatası ($code)"
    }

    companion object {
        private const val API_BASE = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val MIME_FOLDER = "application/vnd.google-apps.folder"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
