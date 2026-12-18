package com.fitpulse.planner.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** 把餐食照片压缩后保存在应用私有目录；系统相册原图后续被删除也不会影响记录。 */
object MealPhotoStore {
    private const val DIR_NAME = "meal_photos"
    private const val CAPTURE_DIR_NAME = "meal_capture"
    private const val MAX_EDGE = 1280
    private val safeName = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,119}$")

    fun sanitizeFileName(raw: String?): String? {
        val name = raw?.trim()?.take(120) ?: return null
        if (name == "." || name == ".." || !safeName.matches(name)) return null
        return name
    }

    fun photoFile(context: Context, fileName: String?): File? {
        val safe = sanitizeFileName(fileName) ?: return null
        return File(File(context.filesDir, DIR_NAME), safe).takeIf { it.isFile }
    }

    /** 为系统相机生成临时输出文件与 FileProvider URI，无需申请存储权限。 */
    fun captureTarget(context: Context): Pair<File, Uri>? = runCatching {
        val dir = File(context.cacheDir, CAPTURE_DIR_NAME)
        if (!dir.exists() && !dir.mkdirs()) return null
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        file to uri
    }.getOrNull()

    fun clearCaptureCache(context: Context) {
        File(context.cacheDir, CAPTURE_DIR_NAME).deleteRecursively()
    }

    /** 解码、按 EXIF 摆正并压缩图片；失败时返回 null，不写入半成品记录。 */
    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = decodeBitmap(context, uri, MAX_EDGE) ?: return@withContext null
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists() && !dir.mkdirs()) {
            bitmap.recycle()
            return@withContext null
        }
        val name = "meal_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val target = File(dir, name)
        try {
            FileOutputStream(target).use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)) { "照片保存失败" }
            }
            name
        } catch (_: Exception) {
            target.delete()
            null
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * 为云端多模态识别压缩照片：限制长边、按 EXIF 摆正后输出 JPEG 字节。
     * 只在内存中处理，不落盘、不打印日志；失败时返回 null。
     */
    suspend fun encodeForCloud(context: Context, uri: Uri, maxEdge: Int = 1024): ByteArray? =
        withContext(Dispatchers.IO) {
            val bitmap = decodeBitmap(context, uri, maxEdge) ?: return@withContext null
            try {
                val output = ByteArrayOutputStream()
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)) return@withContext null
                output.toByteArray().takeIf { it.isNotEmpty() }
            } catch (_: Exception) {
                null
            } finally {
                bitmap.recycle()
            }
        }

    suspend fun loadBitmap(context: Context, fileName: String?, maxEdge: Int = 480): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = photoFile(context, fileName) ?: return@withContext null
            runCatching { decodeFile(file, maxEdge) }.getOrNull()
        }

    /** 拍照或选图后在确认弹窗中预览，不落盘到正式目录。 */
    suspend fun loadPreviewBitmap(context: Context, uri: Uri, maxEdge: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching { decodeBitmap(context, uri, maxEdge) }.getOrNull()
        }

    fun clear(context: Context) {
        File(context.filesDir, DIR_NAME).deleteRecursively()
        clearCaptureCache(context)
    }

    private fun decodeBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                if (width > 0 && height > 0) {
                    val scale = maxEdge.toFloat() / max(width, height)
                    if (scale < 1f) {
                        decoder.setTargetSize(
                            (width * scale).roundToInt().coerceAtLeast(1),
                            (height * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val orientation = readOrientation(context, uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxEdge * 2) sampleSize *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@runCatching null
            val oriented = applyOrientation(decoded, orientation)
            downscale(oriented, maxEdge)
        }
    }.getOrNull()

    private fun decodeFile(file: File, maxEdge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxEdge * 2) sampleSize *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        return downscale(bitmap, maxEdge)
    }

    private fun downscale(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxEdge) return source
        val scale = maxEdge.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            source,
            (source.width * scale).roundToInt().coerceAtLeast(1),
            (source.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== source) source.recycle()
        return scaled
    }

    /** API 26–27 使用系统 EXIF 读取方向；API 28+ 由 ImageDecoder 自动处理方向。 */
    @SuppressLint("ExifInterface")
    private fun readOrientation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyOrientation(source: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return source
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        return rotated
    }
}
