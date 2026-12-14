package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Result of persisting a user-selected receipt image or PDF document into app-private storage.
 */
data class SavedReceiptAttachment(
    val localPath: String,
    val displayLabel: String,
    val isPdf: Boolean
)

/**
 * Zero-permission helper for copying user-selected payment receipt images (via Android Photo Picker)
 * or PDF receipts (via Storage Access Framework) into app-private storage (`filesDir/payment_receipts/`)
 * so attached receipts remain reliably accessible offline without requiring storage permissions.
 */
object ReceiptAttachmentStorageHelper {

    private const val RECEIPTS_DIR_NAME = "payment_receipts"
    private const val MAX_IMAGE_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 84

    fun isPdfAttachment(pathOrLabel: String): Boolean {
        return pathOrLabel.trim().lowercase().endsWith(".pdf")
    }

    fun sanitizeDisplayLabel(rawName: String?, isPdf: Boolean): String {
        val cleaned = rawName
            ?.trim()
            ?.replace(Regex("[\\r\\n\\t]"), " ")
            ?.replace(Regex("\\s+"), " ")
            .orEmpty()
        if (cleaned.isNotEmpty()) {
            return cleaned.take(48)
        }
        return if (isPdf) "فایل رسید پرداخت.pdf" else "تصویر رسید پرداخت.jpg"
    }

    /**
     * Copies a selected receipt [sourceUri] into app-private storage on [Dispatchers.IO].
     * Image attachments are safely downscaled and compressed to JPEG to keep storage lean.
     */
    suspend fun persistReceiptAttachment(
        context: Context,
        installmentId: Long,
        sourceUri: Uri
    ): SavedReceiptAttachment? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(sourceUri).orEmpty().lowercase()
            val rawDisplayName = queryDisplayName(context, sourceUri)
            val isPdf = mimeType.contains("pdf") || isPdfAttachment(rawDisplayName.orEmpty())
            val safeLabel = sanitizeDisplayLabel(rawDisplayName, isPdf)

            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME).apply {
                if (!exists()) mkdirs()
            }
            val timestamp = System.currentTimeMillis()
            val extension = if (isPdf) "pdf" else "jpg"
            val targetFile = File(receiptsDir, "receipt_inst_${installmentId}_$timestamp.$extension")

            if (isPdf) {
                resolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null
            } else {
                val decoded = decodeDownscaledBitmap(context, sourceUri, MAX_IMAGE_DIMENSION_PX)
                    ?: return@runCatching null
                try {
                    FileOutputStream(targetFile).use { output ->
                        decoded.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
                    }
                } finally {
                    decoded.recycle()
                }
            }

            if (!targetFile.exists() || targetFile.length() <= 0L) {
                targetFile.delete()
                return@runCatching null
            }

            SavedReceiptAttachment(
                localPath = targetFile.absolutePath,
                displayLabel = safeLabel,
                isPdf = isPdf
            )
        }.getOrNull()
    }

    /**
     * Safely decodes an app-private receipt image into a scaled [Bitmap] for inline thumbnails
     * or full-screen inspection on [Dispatchers.IO].
     */
    suspend fun decodeReceiptThumbnail(
        localPath: String,
        maxDimensionPx: Int = 720
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (localPath.isBlank() || isPdfAttachment(localPath)) return@withContext null
        runCatching {
            val file = File(localPath)
            if (!file.exists() || !file.canRead()) return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    /**
     * Deletes an obsolete app-private receipt file if it belongs to our internal receipts folder.
     */
    fun deletePrivateReceiptFileIfOwned(context: Context, localPath: String) {
        if (localPath.isBlank()) return
        runCatching {
            val receiptsDir = File(context.filesDir, RECEIPTS_DIR_NAME).canonicalPath
            val candidate = File(localPath)
            if (candidate.exists() && candidate.canonicalPath.startsWith(receiptsDir)) {
                candidate.delete()
            }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun decodeDownscaledBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    internal fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val maxSide = maxOf(width, height)
        while (maxSide / (sample * 2) >= maxDim) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}
