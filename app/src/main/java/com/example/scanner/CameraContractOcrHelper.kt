package com.example.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import com.example.domain.LoanContractOcrParserEngine
import com.example.domain.SpatialOcrLine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Rich structured ML Kit OCR output preserving upright preview bitmap, spatial line bounding boxes,
 * and row-reconstructed text for two-column bank loan receipts and paper contracts.
 */
data class MlKitOcrScanResult(
    val rawText: String,
    val spatiallyMergedText: String,
    val lineBoxes: List<SpatialOcrLine>,
    val imageWidth: Int,
    val imageHeight: Int,
    val previewBitmap: Bitmap?,
    val usedEnhancedContrastPass: Boolean = false
) {
    val bestTextForParsing: String
        get() = spatiallyMergedText.ifBlank { rawText }
}

/**
 * On-device ML Kit Text Recognition helper for scanning paper loan contracts and photo receipts
 * from CameraX captures or zero-permission Android Photo Picker URIs.
 *
 * Applies EXIF upright rotation, captures per-line ML Kit bounding boxes for column-split
 * receipts, and performs an automatic high-contrast grayscale retry pass on faint thermal receipts.
 */
object CameraContractOcrHelper {

    suspend fun recognizeStructuredFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0
    ): MlKitOcrScanResult {
        val uprightBitmap = withContext(Dispatchers.Default) {
            rotateBitmapIfNeeded(bitmap, rotationDegrees)
        }
        val primary = runMlKitOnBitmap(uprightBitmap)
        val alphaNumCount = primary.rawText.count { it.isLetterOrDigit() }

        val finalResult = if (alphaNumCount < 6) {
            val enhanced = withContext(Dispatchers.Default) {
                createContrastEnhancedReceiptBitmap(uprightBitmap)
            }
            try {
                val retry = runMlKitOnBitmap(enhanced)
                if (retry.rawText.count { it.isLetterOrDigit() } > alphaNumCount) {
                    retry.copy(usedEnhancedContrastPass = true)
                } else {
                    primary
                }
            } finally {
                if (!enhanced.isRecycled) enhanced.recycle()
            }
        } else {
            primary
        }

        val preview = withContext(Dispatchers.Default) {
            createScaledPreviewCopy(uprightBitmap, maxDimensionPx = 900)
        }
        if (preview !== uprightBitmap && !uprightBitmap.isRecycled) {
            uprightBitmap.recycle()
        }

        return finalResult.copy(previewBitmap = preview)
    }

    suspend fun recognizeStructuredFromUri(
        context: Context,
        uri: Uri
    ): MlKitOcrScanResult {
        val uprightBitmap = withContext(Dispatchers.IO) {
            decodeSafeExifUprightBitmap(context, uri, maxDimensionPx = 1800)
        }
        if (uprightBitmap != null) {
            return recognizeStructuredFromBitmap(uprightBitmap, rotationDegrees = 0)
        }

        // Fallback directly to ML Kit's EXIF-aware InputImage.fromFilePath if bitmap decode failed
        val inputImage = withContext(Dispatchers.IO) {
            InputImage.fromFilePath(context, uri)
        }
        val visionText = processInputImage(inputImage)
        return buildScanResultFromVisionText(
            visionText = visionText,
            width = inputImage.width,
            height = inputImage.height,
            previewBitmap = null,
            usedEnhancedContrastPass = false
        )
    }

    suspend fun recognizeTextFromBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int = 0
    ): String {
        val result = recognizeStructuredFromBitmap(bitmap, rotationDegrees)
        result.previewBitmap?.let { if (!it.isRecycled) it.recycle() }
        return result.bestTextForParsing
    }

    suspend fun recognizeTextFromUri(
        context: Context,
        uri: Uri
    ): String {
        val result = recognizeStructuredFromUri(context, uri)
        result.previewBitmap?.let { if (!it.isRecycled) it.recycle() }
        return result.bestTextForParsing
    }

    private suspend fun runMlKitOnBitmap(bitmap: Bitmap): MlKitOcrScanResult {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val visionText = processInputImage(inputImage)
        return buildScanResultFromVisionText(
            visionText = visionText,
            width = bitmap.width,
            height = bitmap.height,
            previewBitmap = null,
            usedEnhancedContrastPass = false
        )
    }

    private suspend fun processInputImage(inputImage: InputImage): Text {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText)
                    }
                    .addOnFailureListener { error ->
                        if (cont.isActive) cont.resumeWithException(error)
                    }
            }
        } finally {
            recognizer.close()
        }
    }

    private fun buildScanResultFromVisionText(
        visionText: Text,
        width: Int,
        height: Int,
        previewBitmap: Bitmap?,
        usedEnhancedContrastPass: Boolean
    ): MlKitOcrScanResult {
        val lineBoxes = visionText.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val rect = line.boundingBox ?: return@mapNotNull null
                val text = line.text.trim()
                if (text.isBlank()) return@mapNotNull null
                SpatialOcrLine(
                    text = text,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom
                )
            }
        }
        val mergedText = LoanContractOcrParserEngine.mergeSpatialLinesIntoRows(lineBoxes)
        return MlKitOcrScanResult(
            rawText = visionText.text,
            spatiallyMergedText = mergedText.ifBlank { visionText.text },
            lineBoxes = lineBoxes,
            imageWidth = width.coerceAtLeast(1),
            imageHeight = height.coerceAtLeast(1),
            previewBitmap = previewBitmap,
            usedEnhancedContrastPass = usedEnhancedContrastPass
        )
    }

    fun rotateBitmapIfNeeded(source: Bitmap, rotationDegrees: Int): Bitmap {
        val normalized = ((rotationDegrees % 360) + 360) % 360
        if (normalized == 0) return source
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source && !source.isRecycled) {
            source.recycle()
        }
        return rotated
    }

    /**
     * Enhances grayscale contrast for faint paper loan receipts so ML Kit can read washed-out ink.
     */
    private fun createContrastEnhancedReceiptBitmap(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val contrast = 1.45f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        grayMatrix.postConcat(contrastMatrix)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(grayMatrix)
            isFilterBitmap = true
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun createScaledPreviewCopy(source: Bitmap, maxDimensionPx: Int): Bitmap {
        val maxSide = maxOf(source.width, source.height)
        if (maxSide <= maxDimensionPx) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }
        val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun decodeSafeExifUprightBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int
    ): Bitmap? {
        return try {
            val exifRotation = readExifRotationDegrees(context, uri)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            var sampleSize = 1
            while ((rawW / sampleSize) > maxDimensionPx || (rawH / sampleSize) > maxDimensionPx) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            rotateBitmapIfNeeded(decoded, exifRotation)
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
