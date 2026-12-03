package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object RsgAvatarCodec {
    const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val TARGET_MAX_DIMENSION_PX = 144
    private const val FALLBACK_MAX_DIMENSION_PX = 104
    private const val MAX_BASE64_LENGTH = 18_000

    fun isDataUri(photoPath: String?): Boolean {
        if (photoPath.isNullOrBlank()) return false
        val trimmed = photoPath.trim()
        return trimmed.startsWith("data:image/", ignoreCase = true) &&
            trimmed.contains("base64,", ignoreCase = true)
    }

    fun encodeUriToAvatarDataUri(context: Context, uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, TARGET_MAX_DIMENSION_PX * 2)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val orientationDegrees = try {
                context.contentResolver.openInputStream(uri)?.use { exifStream ->
                    exifDegrees(ExifInterface(exifStream))
                } ?: 0f
            } catch (_: Exception) {
                0f
            }

            val oriented = applyRotation(decoded, orientationDegrees)
            if (oriented !== decoded) decoded.recycle()
            compressBitmapToDataUri(oriented)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    fun encodeFileToAvatarDataUri(filePath: String?): String? {
        if (filePath.isNullOrBlank()) return null
        val trimmed = filePath.trim()
        if (isDataUri(trimmed)) return trimmed
        return try {
            val file = File(trimmed)
            if (!file.exists() || !file.isFile) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, TARGET_MAX_DIMENSION_PX * 2)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

            val orientationDegrees = try {
                exifDegrees(ExifInterface(file.absolutePath))
            } catch (_: Exception) {
                0f
            }

            val oriented = applyRotation(decoded, orientationDegrees)
            if (oriented !== decoded) decoded.recycle()
            compressBitmapToDataUri(oriented)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    fun decodeAvatarBitmap(photoPath: String?): Bitmap? {
        if (photoPath.isNullOrBlank()) return null
        val trimmed = photoPath.trim()
        return try {
            if (isDataUri(trimmed)) {
                val base64Part = trimmed.substringAfter("base64,", "").trim()
                if (base64Part.isBlank()) return null
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                val file = File(trimmed)
                if (file.exists() && file.isFile) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    val sample = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        calculateInSampleSize(bounds.outWidth, bounds.outHeight, TARGET_MAX_DIMENSION_PX * 2)
                    } else {
                        1
                    }
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sample }
                    )
                } else if (!trimmed.startsWith("/") && !trimmed.startsWith("content:", ignoreCase = true) && !trimmed.startsWith("file:", ignoreCase = true)) {
                    val bytes = Base64.decode(trimmed, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun compressBitmapToDataUri(source: Bitmap): String? {
        var current = scaleToMaxDimension(source, TARGET_MAX_DIMENSION_PX)
        if (current !== source) source.recycle()

        try {
            for (quality in intArrayOf(80, 68, 56, 44)) {
                val b64 = compressToBase64(current, quality)
                if (b64.length <= MAX_BASE64_LENGTH) {
                    return "$DATA_URI_PREFIX$b64"
                }
            }
            val smaller = scaleToMaxDimension(current, FALLBACK_MAX_DIMENSION_PX)
            if (smaller !== current) {
                current.recycle()
                current = smaller
            }
            for (quality in intArrayOf(65, 50, 38)) {
                val b64 = compressToBase64(current, quality)
                if (b64.length <= MAX_BASE64_LENGTH) {
                    return "$DATA_URI_PREFIX$b64"
                }
            }
            val finalB64 = compressToBase64(current, 32)
            return "$DATA_URI_PREFIX$finalB64"
        } finally {
            current.recycle()
        }
    }

    private fun compressToBase64(bitmap: Bitmap, quality: Int): String {
        val output = ByteArrayOutputStream()
        // Flatten alpha onto dark RSG background so PNGs with transparency render cleanly as JPEG
        val flattened = if (bitmap.hasAlpha()) {
            Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also { bg ->
                val canvas = Canvas(bg)
                canvas.drawColor(0xFF0E1322.toInt())
                canvas.drawBitmap(bitmap, 0f, 0f, null)
            }
        } else {
            bitmap
        }
        try {
            flattened.compress(Bitmap.CompressFormat.JPEG, quality, output)
        } finally {
            if (flattened !== bitmap) flattened.recycle()
        }
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longest = max(width, height)
        if (longest <= maxDim || longest <= 0) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val newWidth = max(1, (width * scale).roundToInt())
        val newHeight = max(1, (height * scale).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun applyRotation(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun exifDegrees(exif: ExifInterface): Float {
        return when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }

    private fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, reqMaxDim: Int): Int {
        var inSampleSize = 1
        val longest = max(rawWidth, rawHeight)
        while ((longest / inSampleSize) > reqMaxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
