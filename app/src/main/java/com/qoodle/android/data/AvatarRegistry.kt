package com.qoodle.android.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Manages the user's local profile avatar image in app-private storage.
 */
object AvatarRegistry {
    private val changes = MutableStateFlow(0L)
    val version: StateFlow<Long> = changes

    private const val AVATAR_FILE = "custom_avatar.jpg"
    private const val MAX_SIZE_PX = 512
    private const val MAX_INPUT_BYTES = 25L * 1024 * 1024

    fun current(context: Context): File? {
        val file = File(context.filesDir, AVATAR_FILE)
        return if (file.isFile && file.length() > 0) file else null
    }

    fun delete(context: Context) {
        if (File(context.filesDir, AVATAR_FILE).delete()) {
            changes.value++
        }
    }

    fun set(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return "Не удалось открыть изображение"
            val temp = File.createTempFile("avatar-", ".tmp", context.filesDir)
            try {
                input.use { stream ->
                    temp.outputStream().use { out ->
                        val buf = ByteArray(32 * 1024)
                        var total = 0L
                        while (true) {
                            val r = stream.read(buf)
                            if (r < 0) break
                            total += r
                            if (total > MAX_INPUT_BYTES) {
                                throw IllegalArgumentException("Файл слишком большой (>25 МБ)")
                            }
                            out.write(buf, 0, r)
                        }
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return "Не удалось распознать картинку"
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    var sample = 1
                    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIZE_PX) sample *= 2
                    inSampleSize = sample
                }
                var bitmap = BitmapFactory.decodeFile(temp.absolutePath, decodeOpts)
                    ?: return "Не удалось декодировать картинку"
                bitmap = rotateByExif(temp, bitmap)
                val side = min(bitmap.width, bitmap.height)
                val x = (bitmap.width - side) / 2
                val y = (bitmap.height - side) / 2
                val squared = if (bitmap.width != bitmap.height) {
                    Bitmap.createBitmap(bitmap, x, y, side, side).also { bitmap.recycle() }
                } else bitmap
                val scaled = if (side > MAX_SIZE_PX) {
                    squared.scale(MAX_SIZE_PX, MAX_SIZE_PX, true).also {
                        if (it !== squared) squared.recycle()
                    }
                } else squared
                val target = File(context.filesDir, AVATAR_FILE)
                target.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                scaled.recycle()
                changes.value++
                null
            } finally {
                temp.delete()
            }
        } catch (e: Exception) {
            "Ошибка загрузки фото: ${e.message}"
        }
    }

    private fun rotateByExif(file: File, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotation == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(rotation) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            .also { if (it !== bitmap) bitmap.recycle() }
    }
}
