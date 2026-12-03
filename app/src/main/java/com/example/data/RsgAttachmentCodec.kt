package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class EncodedAttachmentResult(
    val success: Boolean,
    val attachmentType: String = CommunicationConstants.ATTACH_NONE,
    val fileName: String = "",
    val dataUri: String = "",
    val localFilePath: String = "",
    val errorMessage: String? = null
)

object RsgAttachmentCodec {

    private const val MAX_IMAGE_DIM_PX = 1080
    private const val FALLBACK_IMAGE_DIM_PX = 720

    fun resolveDisplayName(context: Context, uri: Uri, fallbackName: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else null
            }
        }.getOrNull() ?: fallbackName
    }

    fun encodeImageFromUri(context: Context, uri: Uri): EncodedAttachmentResult {
        return try {
            val fileName = resolveDisplayName(context, uri, "rsg_image_${System.currentTimeMillis()}.jpg")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return EncodedAttachmentResult(false, errorMessage = "Unable to decode selected image.")
            }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIM_PX)
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return EncodedAttachmentResult(false, errorMessage = "Could not read selected image.")

            val rotation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { exifStream ->
                    exifDegrees(ExifInterface(exifStream))
                } ?: 0f
            }.getOrDefault(0f)

            val oriented = applyRotation(decoded, rotation)
            if (oriented !== decoded) decoded.recycle()

            val dataUri = compressBitmapForChat(oriented)
                ?: return EncodedAttachmentResult(false, errorMessage = "Image exceeds maximum 450KB chat payload after compression.")

            val localFile = saveBytesToCache(
                context = context,
                subDir = "comm_media",
                fileName = "img_${System.currentTimeMillis()}.jpg",
                bytes = Base64.decode(dataUri.substringAfter("base64,"), Base64.DEFAULT)
            )

            EncodedAttachmentResult(
                success = true,
                attachmentType = CommunicationConstants.ATTACH_IMAGE,
                fileName = fileName.take(180),
                dataUri = dataUri,
                localFilePath = localFile?.absolutePath.orEmpty()
            )
        } catch (e: Exception) {
            EncodedAttachmentResult(false, errorMessage = "Image processing failed: ${e.localizedMessage ?: "Unknown error"}")
        } catch (_: OutOfMemoryError) {
            EncodedAttachmentResult(false, errorMessage = "Image is too large to process on this device.")
        }
    }

    fun encodePdfFromUri(context: Context, uri: Uri): EncodedAttachmentResult {
        return try {
            val rawName = resolveDisplayName(context, uri, "rsg_document_${System.currentTimeMillis()}.pdf")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return EncodedAttachmentResult(false, errorMessage = "Unable to read selected document.")
            if (bytes.isEmpty()) {
                return EncodedAttachmentResult(false, errorMessage = "Selected document is empty.")
            }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:application/pdf;base64,$b64"
            if (dataUri.length > CommunicationConstants.MAX_PDF_BASE64_CHARS) {
                return EncodedAttachmentResult(
                    false,
                    errorMessage = "PDF is too large for chat sync (~520KB max raw file). Please choose a smaller PDF."
                )
            }
            val safeFile = saveBytesToCache(
                context = context,
                subDir = "comm_docs",
                fileName = "${System.currentTimeMillis()}_${rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}",
                bytes = bytes
            )
            EncodedAttachmentResult(
                success = true,
                attachmentType = CommunicationConstants.ATTACH_PDF,
                fileName = rawName.take(180),
                dataUri = dataUri,
                localFilePath = safeFile?.absolutePath.orEmpty()
            )
        } catch (e: Exception) {
            EncodedAttachmentResult(false, errorMessage = "Failed reading PDF: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    fun encodeVoiceFile(file: File): EncodedAttachmentResult {
        return try {
            if (!file.exists() || file.length() <= 0L) {
                return EncodedAttachmentResult(false, errorMessage = "Recorded voice message is empty.")
            }
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val dataUri = "data:audio/mp4;base64,$b64"
            if (dataUri.length > CommunicationConstants.MAX_VOICE_BASE64_CHARS) {
                return EncodedAttachmentResult(
                    false,
                    errorMessage = "Voice recording is too long for direct sync (keep under ~60 seconds)."
                )
            }
            EncodedAttachmentResult(
                success = true,
                attachmentType = CommunicationConstants.ATTACH_VOICE,
                fileName = file.name.take(180),
                dataUri = dataUri,
                localFilePath = file.absolutePath
            )
        } catch (e: Exception) {
            EncodedAttachmentResult(false, errorMessage = "Voice encoding error: ${e.localizedMessage}")
        }
    }

    fun decodeBase64Bytes(dataUriOrBase64: String): ByteArray? {
        if (dataUriOrBase64.isBlank()) return null
        val payload = if (dataUriOrBase64.contains("base64,", ignoreCase = true)) {
            dataUriOrBase64.substringAfter("base64,").trim()
        } else {
            dataUriOrBase64.trim()
        }
        if (payload.isBlank()) return null
        return runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
    }

    fun decodeImageBitmap(dataUriOrPath: String): Bitmap? {
        if (dataUriOrPath.isBlank()) return null
        return try {
            if (dataUriOrPath.startsWith("data:image", ignoreCase = true)) {
                val bytes = decodeBase64Bytes(dataUriOrPath) ?: return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                val f = File(dataUriOrPath)
                if (f.exists() && f.isFile) BitmapFactory.decodeFile(f.absolutePath) else null
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    fun ensureLocalFileForAttachment(
        context: Context,
        messageId: String,
        attachmentType: String,
        attachmentName: String,
        attachmentUri: String,
        existingLocalPath: String
    ): File? {
        if (existingLocalPath.isNotBlank()) {
            val f = File(existingLocalPath)
            if (f.exists() && f.length() > 0L) return f
        }
        val bytes = decodeBase64Bytes(attachmentUri) ?: return null
        val ext = when (attachmentType) {
            CommunicationConstants.ATTACH_IMAGE -> "jpg"
            CommunicationConstants.ATTACH_PDF -> "pdf"
            CommunicationConstants.ATTACH_VOICE -> "m4a"
            else -> "bin"
        }
        val cleanName = if (attachmentName.isNotBlank()) {
            attachmentName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        } else {
            "rsg_${CommIdHelper.sanitizeId(messageId)}.$ext"
        }
        return saveBytesToCache(context, "comm_cache", "${CommIdHelper.sanitizeId(messageId)}_$cleanName", bytes)
    }

    fun openAttachmentWithSystemViewer(
        context: Context,
        message: MessageEntity
    ): Boolean {
        val file = ensureLocalFileForAttachment(
            context = context,
            messageId = message.messageId,
            attachmentType = message.attachmentType,
            attachmentName = message.attachmentName,
            attachmentUri = message.attachmentUri,
            existingLocalPath = message.localFilePath
        ) ?: return false
        val mime = when (message.attachmentType) {
            CommunicationConstants.ATTACH_IMAGE -> "image/*"
            CommunicationConstants.ATTACH_PDF -> "application/pdf"
            CommunicationConstants.ATTACH_VOICE -> "audio/*"
            else -> "*/*"
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${message.attachmentName.ifBlank { "Attachment" }}"))
            true
        }.getOrDefault(false)
    }

    private fun saveBytesToCache(
        context: Context,
        subDir: String,
        fileName: String,
        bytes: ByteArray
    ): File? {
        return runCatching {
            val dir = File(context.cacheDir, subDir)
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use {
                it.write(bytes)
                it.flush()
            }
            outFile
        }.getOrNull()
    }

    private fun compressBitmapForChat(source: Bitmap): String? {
        var current = scaleToMaxDim(source, MAX_IMAGE_DIM_PX)
        if (current !== source) source.recycle()
        try {
            for (q in intArrayOf(82, 70, 56, 42)) {
                val dataUri = "data:image/jpeg;base64,${compressJpegBase64(current, q)}"
                if (dataUri.length <= CommunicationConstants.MAX_IMAGE_BASE64_CHARS) return dataUri
            }
            val smaller = scaleToMaxDim(current, FALLBACK_IMAGE_DIM_PX)
            if (smaller !== current) {
                current.recycle()
                current = smaller
            }
            for (q in intArrayOf(60, 45, 32)) {
                val dataUri = "data:image/jpeg;base64,${compressJpegBase64(current, q)}"
                if (dataUri.length <= CommunicationConstants.MAX_IMAGE_BASE64_CHARS) return dataUri
            }
            return null
        } finally {
            current.recycle()
        }
    }

    private fun compressJpegBase64(bmp: Bitmap, quality: Int): String {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun scaleToMaxDim(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim || longest <= 0) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * ratio).roundToInt()),
            max(1, (bitmap.height * ratio).roundToInt()),
            true
        )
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

    private fun calculateInSampleSize(rawW: Int, rawH: Int, reqMax: Int): Int {
        var sample = 1
        val longest = max(rawW, rawH)
        while ((longest / sample) > reqMax * 2) sample *= 2
        return sample
    }
}
