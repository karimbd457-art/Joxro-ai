package com.example.data.drive

import android.content.Context
import android.content.IntentSender
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.util.UUID

private const val TAG = "GoogleDriveService"
const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

data class DriveStorageQuota(
    val usedBytes: Long,
    val limitBytes: Long,
    val accountEmail: String,
    val displayName: String,
)

data class DriveRemoteFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTime: String,
)

sealed interface DriveAuthOutcome {
    data class Authorized(
        val accessToken: String,
        val email: String?,
        val displayName: String?,
    ) : DriveAuthOutcome

    data class NeedsResolution(val intentSender: IntentSender) : DriveAuthOutcome
    data class Error(val message: String) : DriveAuthOutcome
}

class ProgressRequestBody(
    private val bytes: ByteArray,
    private val contentType: MediaType,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {
    override fun contentType(): MediaType = contentType
    override fun contentLength(): Long = bytes.size.toLong()
    override fun writeTo(sink: BufferedSink) {
        val total = bytes.size.coerceAtLeast(1)
        var offset = 0
        val chunkSize = 8192
        while (offset < bytes.size) {
            val count = minOf(chunkSize, bytes.size - offset)
            sink.write(bytes, offset, count)
            offset += count
            onProgress((offset.toFloat() / total.toFloat()).coerceIn(0f, 1f))
        }
    }
}

class GoogleDriveService {
    private val client = OkHttpClient()

    suspend fun requestDriveAuthorization(context: Context): DriveAuthOutcome {
        return try {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .await()
            if (result.hasResolution()) {
                val pending = result.pendingIntent
                if (pending != null) {
                    DriveAuthOutcome.NeedsResolution(pending.intentSender)
                } else {
                    DriveAuthOutcome.Error("Authorization resolution intent missing.")
                }
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthOutcome.Error("No Drive access token granted.")
                } else {
                    val account = result.toGoogleSignInAccount()
                    DriveAuthOutcome.Authorized(
                        accessToken = token,
                        email = account?.email,
                        displayName = account?.displayName,
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Drive authorization error", e)
            DriveAuthOutcome.Error(
                e.localizedMessage ?: "Google Drive OAuth requires Drive API & OAuth consent configured in Google Cloud."
            )
        }
    }

    suspend fun fetchStorageQuota(accessToken: String): Result<DriveStorageQuota> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress,displayName),storageQuota(limit,usage)")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Drive API (${resp.code}): $body"))
                }
                val json = JSONObject(body)
                val user = json.optJSONObject("user")
                val quota = json.optJSONObject("storageQuota")
                Result.success(
                    DriveStorageQuota(
                        usedBytes = quota?.optString("usage", "0")?.toLongOrNull() ?: 0L,
                        limitBytes = quota?.optString("limit", "0")?.toLongOrNull() ?: 0L,
                        accountEmail = user?.optString("emailAddress", "").orEmpty(),
                        displayName = user?.optString("displayName", "Google Drive").orEmpty(),
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun listAuthorizedFiles(accessToken: String): Result<List<DriveRemoteFile>> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files?q=trashed%3Dfalse&fields=files(id,name,mimeType,size,modifiedTime)&pageSize=50")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Drive list failed (${resp.code}): $body"))
                }
                val arr = JSONObject(body).optJSONArray("files")
                val files = if (arr != null) {
                    (0 until arr.length()).mapNotNull { i ->
                        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                        DriveRemoteFile(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            sizeBytes = obj.optString("size", "0").toLongOrNull() ?: 0L,
                            modifiedTime = obj.optString("modifiedTime", ""),
                        )
                    }
                } else emptyList()
                Result.success(files)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadFile(
        accessToken: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        onProgress: (Float) -> Unit,
    ): Result<DriveRemoteFile> = withContext(Dispatchers.IO) {
        try {
            // Check quota before uploading when available
            val quotaResult = fetchStorageQuota(accessToken)
            quotaResult.getOrNull()?.let { quota ->
                if (quota.limitBytes > 0 && (quota.usedBytes + bytes.size) > quota.limitBytes) {
                    return@withContext Result.failure(
                        IllegalStateException("Google Drive storage limit exceeded for ${quota.accountEmail}.")
                    )
                }
            }

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", mimeType)
            }.toString()

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .addPart(
                    ProgressRequestBody(bytes, mimeType.toMediaType(), onProgress)
                )
                .build()

            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime")
                .addHeader("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Upload failed (${resp.code}): $body")
                    )
                }
                val obj = JSONObject(body)
                val fileId = obj.optString("id")
                if (fileId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("Upload unconfirmed: missing Drive file ID.")
                    )
                }
                onProgress(1f)
                Result.success(
                    DriveRemoteFile(
                        id = fileId,
                        name = obj.optString("name", fileName),
                        mimeType = obj.optString("mimeType", mimeType),
                        sizeBytes = obj.optString("size", bytes.size.toString()).toLongOrNull() ?: bytes.size.toLong(),
                        modifiedTime = obj.optString("modifiedTime", ""),
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadFile(accessToken: String, driveFileId: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$driveFileId?alt=media")
                .addHeader("Authorization", "Bearer $accessToken")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Download failed (${resp.code})")
                    )
                }
                val bytes = resp.body?.bytes()
                    ?: return@withContext Result.failure(IllegalStateException("Empty file response."))
                Result.success(bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteFile(accessToken: String, driveFileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url("https://www.googleapis.com/drive/v3/files/$driveFileId")
                .addHeader("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 204) {
                    return@withContext Result.failure(IllegalStateException("Delete failed (${resp.code})"))
                }
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * Persistent local file vault in internal app storage.
 * Files are retained indefinitely until the user explicitly deletes them (never auto-deleted).
 */
class LocalVaultManager(private val context: Context) {
    private val vaultDir: File
        get() = File(context.filesDir, "jexora_vault").apply { mkdirs() }

    suspend fun saveFile(fileName: String, bytes: ByteArray): Result<File> = withContext(Dispatchers.IO) {
        try {
            val sanitized = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(vaultDir, "${UUID.randomUUID().toString().take(8)}_$sanitized")
            target.writeBytes(bytes)
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readFile(localPath: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val file = File(localPath)
            val canonicalVault = vaultDir.canonicalPath
            val canonicalTarget = file.canonicalPath
            if (!canonicalTarget.startsWith(canonicalVault + File.separator)) {
                return@withContext Result.failure(SecurityException("Invalid vault path"))
            }
            if (!file.exists()) {
                return@withContext Result.failure(IllegalStateException("File no longer exists in local vault."))
            }
            Result.success(file.readBytes())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFile(localPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (localPath.isBlank()) return@withContext Result.success(Unit)
            val file = File(localPath)
            val canonicalVault = vaultDir.canonicalPath
            val canonicalTarget = file.canonicalPath
            if (canonicalTarget.startsWith(canonicalVault + File.separator) && file.exists()) {
                file.delete()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun computeVaultUsageBytes(): Long {
        return vaultDir.listFiles()?.sumOf { it.length() } ?: 0L
    }
}
