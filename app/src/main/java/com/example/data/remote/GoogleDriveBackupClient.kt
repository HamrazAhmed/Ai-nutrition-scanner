package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GoogleDriveUserInfo(
    val email: String,
    val name: String,
    val pictureUrl: String?
)

data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: String?
)

class GoogleDriveBackupClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        const val BACKUP_FILE_NAME = "ai_nutrition_scanner_backup.json"
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val USERINFO_EMAIL_SCOPE = "https://www.googleapis.com/auth/userinfo.email"
        const val USERINFO_PROFILE_SCOPE = "https://www.googleapis.com/auth/userinfo.profile"
    }

    suspend fun fetchUserInfo(accessToken: String): GoogleDriveUserInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val email = json.optString("email").ifBlank { return@withContext null }
                val name = json.optString("name").ifBlank { email.substringBefore("@") }
                val picture = json.optString("picture").ifBlank { null }
                GoogleDriveUserInfo(email = email, name = name, pictureUrl = picture)
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun findLatestBackupFile(accessToken: String): DriveBackupFile? = withContext(Dispatchers.IO) {
        try {
            val query = URLEncoder.encode(
                "name = '$BACKUP_FILE_NAME' and trashed = false",
                "UTF-8"
            )
            val url = "https://www.googleapis.com/drive/v3/files" +
                "?q=$query&spaces=drive&fields=files(id,name,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=1"

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val files = JSONObject(body).optJSONArray("files") ?: return@withContext null
                if (files.length() == 0) return@withContext null
                val obj = files.getJSONObject(0)
                DriveBackupFile(
                    id = obj.getString("id"),
                    name = obj.optString("name", BACKUP_FILE_NAME),
                    modifiedTime = obj.optString("modifiedTime").ifBlank { null }
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun uploadOrUpdateBackup(
        accessToken: String,
        existingFileId: String?,
        backupEnvelopeJson: String
    ): Result<DriveBackupFile> = withContext(Dispatchers.IO) {
        try {
            val targetFileId = existingFileId ?: findLatestBackupFile(accessToken)?.id

            if (!targetFileId.isNullOrBlank()) {
                val updateRequest = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$targetFileId?uploadType=media&fields=id,name,modifiedTime")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(backupEnvelopeJson.toRequestBody(jsonMediaType))
                    .build()

                client.newCall(updateRequest).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: "{}"
                        val json = JSONObject(body)
                        return@withContext Result.success(
                            DriveBackupFile(
                                id = json.optString("id", targetFileId),
                                name = json.optString("name", BACKUP_FILE_NAME),
                                modifiedTime = json.optString("modifiedTime").ifBlank { null }
                            )
                        )
                    }
                    // If file was deleted from Drive (404), fall through to create a fresh file
                    if (response.code != 404) {
                        val err = response.body?.string()?.take(200) ?: "HTTP ${response.code}"
                        return@withContext Result.failure(IllegalStateException("Drive update failed: $err"))
                    }
                }
            }

            // Create new file via multipart/related upload
            val metadataJson = JSONObject().apply {
                put("name", BACKUP_FILE_NAME)
                put("mimeType", "application/json")
                put("description", "Encrypted AI Nutrition Scanner backup (products, scan history, diet plans, and preferences)")
            }.toString()

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody(jsonMediaType))
                .addPart(backupEnvelopeJson.toRequestBody(jsonMediaType))
                .build()

            val createRequest = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,modifiedTime")
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            client.newCall(createRequest).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Drive upload failed (${response.code}): ${body.take(200)}")
                    )
                }
                val json = JSONObject(body)
                Result.success(
                    DriveBackupFile(
                        id = json.getString("id"),
                        name = json.optString("name", BACKUP_FILE_NAME),
                        modifiedTime = json.optString("modifiedTime").ifBlank { null }
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadBackup(
        accessToken: String,
        preferredFileId: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileId = preferredFileId?.let { id ->
                // Verify or look up latest if needed
                id
            } ?: findLatestBackupFile(accessToken)?.id
            ?: return@withContext Result.failure(
                IllegalStateException("No backup file found in Google Drive for this account")
            )

            val request = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404 && preferredFileId != null) {
                    // File ID stale; try searching by filename once
                    val latest = findLatestBackupFile(accessToken)
                        ?: return@withContext Result.failure(IllegalStateException("No backup file found in Google Drive"))
                    return@withContext downloadBackup(accessToken, latest.id)
                }
                if (!response.isSuccessful) {
                    val err = response.body?.string()?.take(200) ?: "HTTP ${response.code}"
                    return@withContext Result.failure(IllegalStateException("Drive download failed: $err"))
                }
                val content = response.body?.string()
                    ?: return@withContext Result.failure(IllegalStateException("Empty Drive backup file"))
                Result.success(content)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
