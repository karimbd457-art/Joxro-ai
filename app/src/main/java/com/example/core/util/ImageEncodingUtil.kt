package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class DocumentAttachment(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val sizeBytes: Long,
)

object ImageEncodingUtil {

    suspend fun decodeBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val largest = max(w, h)
                if (maxDimension > 0 && largest > maxDimension) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
            scaleBitmapIfNeeded(decoded, maxDimension)
        } catch (_: Exception) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val largest = max(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                if (largest > maxDimension && maxDimension > 0) {
                    while (largest / sampleSize > maxDimension * 2) {
                        sampleSize *= 2
                    }
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@withContext null
                scaleBitmapIfNeeded(decoded, maxDimension)
            } catch (_: Exception) {
                null
            }
        }
    }

    fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val largest = max(width, height)
        if (largest <= maxDimension || largest == 0) return bitmap
        val scale = maxDimension.toFloat() / largest.toFloat()
        val targetW = (width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun encodeBitmapToDataUri(
        bitmap: Bitmap,
        maxDimension: Int = 320,
        quality: Int = 72,
    ): String {
        val scaled = scaleBitmapIfNeeded(bitmap, maxDimension)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }

    fun decodeDataUriToBitmap(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank()) return null
        return try {
            val base64Part = dataUri.substringAfter("base64,", dataUri)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun readDocumentAttachment(
        context: Context,
        uri: Uri,
        maxBytes: Int = 8 * 1024 * 1024,
    ): Result<DocumentAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var fileName = "document"
            var reportedSize = -1L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0) reportedSize = cursor.getLong(sizeIdx)
                }
            }
            if (reportedSize > maxBytes) {
                return@withContext Result.failure(
                    IllegalArgumentException("File exceeds maximum allowed size of ${maxBytes / (1024 * 1024)} MB.")
                )
            }
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext Result.failure(
                            IllegalArgumentException("File exceeds maximum allowed size of ${maxBytes / (1024 * 1024)} MB.")
                        )
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Result.failure(IllegalStateException("Could not open selected file."))

            Result.success(
                DocumentAttachment(
                    fileName = fileName,
                    mimeType = mimeType,
                    bytes = bytes,
                    sizeBytes = bytes.size.toLong(),
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
