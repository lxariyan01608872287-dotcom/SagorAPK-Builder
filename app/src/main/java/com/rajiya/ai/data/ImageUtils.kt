package com.rajiya.ai.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PreparedVideo(
    val localPath: String?,
    val base64Data: String?,
    val mimeType: String = "video/mp4",
    val error: String? = null
)

data class PreparedImage(
    val localPath: String,
    val base64Jpeg: String
)

object ImageUtils {

    private const val MAX_DIMENSION = 1024

    fun prepareFromUri(context: Context, uri: Uri): PreparedImage? {
        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null
        return prepareFromBitmap(context, rawBitmap)
    }

    fun prepareFromBitmap(context: Context, source: Bitmap): PreparedImage {
        val scaled = scaleDown(source, MAX_DIMENSION)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 84, baos)
        val bytes = baos.toByteArray()

        val dir = File(context.filesDir, "chat_images").apply { mkdirs() }
        val file = File(dir, "img_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { it.write(bytes) }

        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return PreparedImage(localPath = file.absolutePath, base64Jpeg = b64)
    }

    fun saveGeneratedBase64(
        context: Context,
        base64Data: String,
        mimeType: String = "image/png"
    ): String? {
        return try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val ext = if (mimeType.contains("jpeg", ignoreCase = true) || mimeType.contains("jpg", ignoreCase = true)) {
                "jpg"
            } else {
                "png"
            }
            val dir = File(context.filesDir, "chat_images").apply { mkdirs() }
            val file = File(dir, "edited_${System.currentTimeMillis()}.$ext")
            FileOutputStream(file).use { it.write(bytes) }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun saveImageToGallery(context: Context, imagePath: String): Boolean {
        return try {
            val file = File(imagePath)
            if (!file.exists()) return false
            val isJpg = imagePath.endsWith(".jpg", ignoreCase = true) || imagePath.endsWith(".jpeg", ignoreCase = true)
            val mimeType = if (isJpg) "image/jpeg" else "image/png"
            val displayName = "RajiyaAI_${System.currentTimeMillis()}.${if (isJpg) "jpg" else "png"}"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/RajiyaAI")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }


    fun prepareVideoFromUri(context: Context, uri: Uri): PreparedVideo {
        return try {
            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return PreparedVideo(null, null, mime, "ভিডিও ফাইলটি পড়া যায়নি।")
            val maxBytes = 18 * 1024 * 1024
            if (bytes.size > maxBytes) {
                return PreparedVideo(
                    null,
                    null,
                    mime,
                    "ভিডিও ফাইলটি ১৮ MB-এর বেশি (${bytes.size / (1024 * 1024)} MB)। দয়া করে ছোট বা ট্রিম করা ভিডিও দিন।"
                )
            }
            val dir = File(context.filesDir, "chat_videos").apply { mkdirs() }
            val file = File(dir, "input_${System.currentTimeMillis()}.mp4")
            FileOutputStream(file).use { it.write(bytes) }
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            PreparedVideo(localPath = file.absolutePath, base64Data = b64, mimeType = mime, error = null)
        } catch (e: Exception) {
            PreparedVideo(null, null, "video/mp4", e.localizedMessage ?: "ভিডিও প্রস্তুত করতে সমস্যা হয়েছে।")
        }
    }

    fun saveGeneratedVideoBase64(
        context: Context,
        base64Data: String
    ): String? {
        return try {
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            val dir = File(context.filesDir, "chat_videos").apply { mkdirs() }
            val file = File(dir, "rajiya_vid_${System.currentTimeMillis()}.mp4")
            FileOutputStream(file).use { it.write(bytes) }
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun saveVideoToGallery(context: Context, videoPath: String): Uri? {
        return try {
            val file = File(videoPath)
            if (!file.exists()) return null
            val displayName = "RajiyaAI_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/RajiyaAI")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    fun fileToBase64(path: String): String? {
        val file = File(path)
        if (!file.exists()) return null
        return Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
    }

    fun clearSavedImages(context: Context) {
        val dir = File(context.filesDir, "chat_images")
        if (dir.exists()) {
            dir.listFiles()?.forEach { it.delete() }
        }
        val vdir = File(context.filesDir, "chat_videos")
        if (vdir.exists()) {
            vdir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
