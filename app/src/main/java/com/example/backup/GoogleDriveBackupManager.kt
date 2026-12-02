package com.example.backup

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String, val email: String?) : DriveAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Error(val message: String) : DriveAuthOutcome
}

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { exc -> cont.resumeWithException(exc) }
        addOnCanceledListener { cont.cancel() }
    }

object GoogleDriveBackupManager {
    private const val BACKUP_FILE_NAME = "AmarHishab_Backup.json"
    private const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    private const val SCOPE_EMAIL = "https://www.googleapis.com/auth/userinfo.email"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private fun buildRequest(accountEmail: String?): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(SCOPE_DRIVE_FILE),
                    Scope(SCOPE_EMAIL)
                )
            )
            .apply {
                val clean = accountEmail?.trim().orEmpty()
                if (clean.contains("@")) {
                    setAccount(android.accounts.Account(clean, "com.google"))
                }
            }
            .build()

    suspend fun authorizeDrive(activity: Activity, accountEmail: String? = null): DriveAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(activity)
                .authorize(buildRequest(accountEmail))
                .awaitTask()
            val pending = result.pendingIntent
            if (result.hasResolution() && pending != null) {
                DriveAuthOutcome.NeedsConsent(pending)
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthOutcome.Error("Direct Drive API unavailable. Use 'Save to Drive App' or 'Save / Pick via Drive'.")
                } else {
                    val email = fetchEmail(token) ?: accountEmail
                    DriveAuthOutcome.Authorized(token, email)
                }
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Error(
                e.localizedMessage ?: "Direct Drive API unavailable. Use 'Save to Drive App' or 'Save / Pick via Drive'."
            )
        }
    }

    suspend fun parseConsentResult(context: Context, data: Intent?): DriveAuthOutcome {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                DriveAuthOutcome.Error("Google Drive permission was not granted.")
            } else {
                val email = fetchEmail(token)
                DriveAuthOutcome.Authorized(token, email)
            }
        } catch (e: Exception) {
            DriveAuthOutcome.Error(e.localizedMessage ?: "Google Drive authorization cancelled.")
        }
    }

    private suspend fun fetchEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string().orEmpty()
                JSONObject(body).optString("email").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun uploadBackup(accessToken: String, jsonPayload: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val existingId = findExistingBackupFileId(accessToken)
            if (existingId != null) {
                val req = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files/$existingId?uploadType=media")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(jsonPayload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Google Drive upload failed (${resp.code})")
                    }
                }
                Result.success("Updated $BACKUP_FILE_NAME in Google Drive")
            } else {
                val boundary = "amar_hishab_boundary_${System.currentTimeMillis()}"
                val metadataJson = JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("mimeType", "application/json")
                    put("description", "Amar Hishab Personal & Shop Finance Backup")
                }.toString()

                val multipartBody = buildString {
                    append("--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadataJson)
                    append("\r\n--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(jsonPayload)
                    append("\r\n--$boundary--")
                }

                val req = Request.Builder()
                    .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Google Drive create failed (${resp.code})")
                    }
                }
                Result.success("Saved $BACKUP_FILE_NAME to Google Drive")
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadLatestBackup(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileId = findExistingBackupFileId(accessToken)
                ?: return@withContext Result.failure(IllegalStateException("No $BACKUP_FILE_NAME found in Google Drive."))

            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Google Drive download failed (${resp.code})")
                }
                val content = resp.body?.string().orEmpty()
                if (content.isBlank()) {
                    throw IllegalStateException("Google Drive backup file is empty.")
                }
                Result.success(content)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findExistingBackupFileId(accessToken: String): String? {
        val query = "name = '$BACKUP_FILE_NAME' and trashed = false"
        val encodedQ = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$encodedQ&spaces=drive&fields=files(id,name,modifiedTime)&orderBy=modifiedTime%20desc&pageSize=1"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string().orEmpty()
            val files = JSONObject(body).optJSONArray("files") ?: return null
            if (files.length() == 0) return null
            return files.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
        }
    }
}
