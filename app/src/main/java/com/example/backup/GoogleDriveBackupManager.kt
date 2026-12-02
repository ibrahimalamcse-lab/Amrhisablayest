package com.example.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LinkedDriveFile(
    val uriString: String,
    val displayName: String,
    val persistableGranted: Boolean
)

/**
 * Manages automatic and manual Google Drive file backups via Android Storage Access Framework (SAF)
 * with persistable URI permissions. This eliminates unverified GCP OAuth ("testing mode") blocks
 * and works on every Google account directly through the installed Google Drive DocumentsProvider.
 */
object GoogleDriveBackupManager {

    const val DRIVE_INITIAL_DOC_URI = "content://com.google.android.apps.docs.storage/document/acc%3D1"

    fun takePersistablePermission(context: Context, uri: Uri): LinkedDriveFile {
        val rwFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val writeOnlyFlag = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        var persisted = false
        try {
            context.contentResolver.takePersistableUriPermission(uri, rwFlags)
            persisted = true
        } catch (_: SecurityException) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, writeOnlyFlag)
                persisted = true
            } catch (_: SecurityException) {
                persisted = false
            }
        } catch (_: Exception) {
            persisted = false
        }

        val name = resolveDisplayName(context, uri)
        return LinkedDriveFile(
            uriString = uri.toString(),
            displayName = name,
            persistableGranted = persisted
        )
    }

    fun hasPersistedWritePermission(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        val target = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        return try {
            context.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == target && perm.isWritePermission
            }
        } catch (_: Exception) {
            false
        }
    }

    fun releasePersistedPermission(context: Context, uriString: String) {
        if (uriString.isBlank()) return
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
        }
    }

    suspend fun writeBackupToUri(context: Context, uriString: String, jsonPayload: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (uriString.isBlank()) {
                return@withContext Result.failure(IllegalStateException("No Drive backup file linked."))
            }
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Invalid Drive file URI."))
            try {
                val stream = try {
                    context.contentResolver.openOutputStream(uri, "wt")
                } catch (_: Exception) {
                    context.contentResolver.openOutputStream(uri, "w")
                } ?: context.contentResolver.openOutputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Cannot write to linked Drive file."))
                stream.use { out ->
                    out.write(jsonPayload.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun readBackupFromUri(context: Context, uriString: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (uriString.isBlank()) {
                return@withContext Result.failure(IllegalStateException("No Drive backup file linked."))
            }
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withContext Result.failure(IllegalStateException("Invalid Drive file URI."))
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    .orEmpty()
                if (content.isBlank()) {
                    Result.failure(IllegalStateException("Linked Drive backup file is empty."))
                } else {
                    Result.success(content)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }?.takeIf { it.isNotBlank() } ?: "AmarHishab_AutoSync.json"
        } catch (_: Exception) {
            "AmarHishab_AutoSync.json"
        }
    }
}
