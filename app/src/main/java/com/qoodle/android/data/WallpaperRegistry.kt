package com.qoodle.android.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.get
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream

/**
 * Manages the user's picked wallpaper image/GIF and extracts 3 Monet-like seed hues from it.
 */
object WallpaperRegistry {
    private val changes = MutableStateFlow(0L)
    val version: StateFlow<Long> = changes

    private const val WALLPAPER_FILE = "custom_wallpaper"
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "bmp", "heic", "heif", "gif")
    private const val MAX_IMAGE_BYTES = 40L * 1024 * 1024

    fun current(context: Context): File? {
        val file = File(context.filesDir, WALLPAPER_FILE)
        return if (file.isFile && file.length() > 0) file else null
    }

    fun delete(context: Context) {
        if (File(context.filesDir, WALLPAPER_FILE).delete()) {
            changes.value++
            WallpaperPalette.refresh(context)
        }
    }

    fun set(context: Context, uri: Uri): String? {
        return try {
            if (!isImage(context, uri)) return "Выбранный файл не является изображением или GIF"
            val input = context.contentResolver.openInputStream(uri) ?: return "Не удалось открыть изображение"
            val target = File(context.filesDir, WALLPAPER_FILE)
            val temp = File.createTempFile("wp-", ".tmp", context.filesDir)
            try {
                input.use { copyLimited(it, temp, MAX_IMAGE_BYTES) }
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.absolutePath, opts)
                if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                    return "Не удалось распознать картинку"
                }
                temp.copyTo(target, overwrite = true)
                changes.value++
                WallpaperPalette.refresh(context)
                null
            } finally {
                temp.delete()
            }
        } catch (e: Exception) {
            "Ошибка загрузки обоев: ${e.message}"
        }
    }

    private fun isImage(context: Context, uri: Uri): Boolean {
        if (context.contentResolver.getType(uri)?.startsWith("image/") == true) return true
        return context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                idx >= 0 && c.getString(idx).substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
            } else false
        } ?: false
    }

    private fun copyLimited(input: InputStream, target: File, limit: Long) {
        target.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                total += r
                if (total > limit) throw IllegalArgumentException("Файл слишком большой (>40 МБ)")
                out.write(buf, 0, r)
            }
        }
    }
}

object WallpaperPalette {
    private val huesState = MutableStateFlow<List<Float>?>(null)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var refreshJob: Job? = null
    private var seeded = false

    fun hues(context: Context): StateFlow<List<Float>?> {
        if (!seeded) {
            seeded = true
            refresh(context)
        }
        return huesState.asStateFlow()
    }

    @Synchronized
    fun refresh(context: Context) {
        refreshJob?.cancel()
        val appCtx = context.applicationContext
        refreshJob = scope.launch {
            val preset = SettingsStore.settings(appCtx).value.presetWallpaper
            val extracted = when (preset) {
                PresetWallpaper.NONE -> null
                PresetWallpaper.CUSTOM_FILE -> extractFromFile(appCtx) ?: preset.defaultHues
                else -> preset.defaultHues
            }
            huesState.value = extracted
        }
    }

    private fun extractFromFile(context: Context): List<Float>? {
        val file = WallpaperRegistry.current(context) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 192) sample *= 2
            inSampleSize = sample
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        try {
            val bins = FloatArray(12)
            val hsl = FloatArray(3)
            for (y in 0 until bitmap.height) {
                for (x in 0 until bitmap.width) {
                    ColorUtils.colorToHSL(bitmap[x, y], hsl)
                    if (hsl[1] < 0.15f || hsl[2] < 0.15f || hsl[2] > 0.85f) continue
                    val bin = (hsl[0] / 360f * 12).toInt().coerceIn(0, 11)
                    bins[bin] += hsl[1]
                }
            }
            val seeds = mutableListOf<Float>()
            val weights = bins.copyOf()
            repeat(3) {
                val best = weights.indices.maxByOrNull { weights[it] } ?: return@repeat
                if (weights[best] <= 0f) return@repeat
                seeds.add(best * 30f)
                for (neighbor in best - 1..best + 1) {
                    if (neighbor in weights.indices) weights[neighbor] = 0f
                }
            }
            return seeds.ifEmpty { null }
        } finally {
            bitmap.recycle()
        }
    }
}
