package com.qoodle.android.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.qoodle.android.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.InputStream

object FontRegistry {
    private val changes = MutableStateFlow(0L)
    val version: StateFlow<Long> = changes

    const val MONTSERRAT_SEMIBOLD_ID = "montserrat_semibold"
    const val SYSTEM_ID = "system"
    const val ROUNDED_ID = "sans-serif-medium"
    const val SERIF_ID = "serif"
    const val MONO_ID = "monospace"
    const val CURSIVE_ID = "cursive"

    private val MontserratSemiBoldFamily = FontFamily(
        Font(resId = R.font.montserrat_semibold, weight = FontWeight.Normal),
        Font(resId = R.font.montserrat_semibold, weight = FontWeight.Medium),
        Font(resId = R.font.montserrat_semibold, weight = FontWeight.SemiBold),
        Font(resId = R.font.montserrat_semibold, weight = FontWeight.Bold),
    )

    data class BuiltInFont(val id: String, val labelRu: String, val labelEn: String, val family: FontFamily?) {
        fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
    }

    val BUILT_IN = listOf(
        BuiltInFont(MONTSERRAT_SEMIBOLD_ID, "Montserrat SemiBold", "Montserrat SemiBold", MontserratSemiBoldFamily),
        BuiltInFont(SYSTEM_ID, "Системный", "System", null),
        BuiltInFont(ROUNDED_ID, "Плотный Sans", "Sans Serif", FontFamily.SansSerif),
        BuiltInFont(SERIF_ID, "Книжный Serif", "Serif", FontFamily.Serif),
        BuiltInFont(MONO_ID, "Моно (Code)", "Monospace", FontFamily.Monospace),
        BuiltInFont(CURSIVE_ID, "Рукописный", "Cursive", FontFamily.Cursive),
    )

    fun customFonts(context: Context): List<File> =
        customDir(context).listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in FONT_EXTENSIONS }
            ?.sortedBy { it.nameWithoutExtension.lowercase() }
            ?: emptyList()

    fun customFontFile(context: Context, id: String): File? {
        if (id.isEmpty() || id.contains('/') || id.contains(File.separatorChar)) return null
        val file = File(customDir(context), id)
        return if (file.isFile && file.extension.lowercase() in FONT_EXTENSIONS) file else null
    }

    fun resolveFontFamily(context: Context, fontId: String): FontFamily? {
        BUILT_IN.firstOrNull { it.id == fontId }?.let { return it.family }
        val file = customFontFile(context, fontId) ?: return null
        return runCatching { FontFamily(Font(file)) }.getOrNull()
    }

    fun displayName(fontId: String, lang: AppLanguage = AppLanguage.RU): String {
        BUILT_IN.firstOrNull { it.id == fontId }?.let { return it.label(lang) }
        return fontId.substringBeforeLast('.')
    }

    fun import(context: Context, uri: Uri): String? {
        return try {
            val rawName = queryDisplayName(context, uri) ?: return "Не удалось прочитать имя файла шрифта"
            val ext = rawName.substringAfterLast('.', "").lowercase()
            if (ext !in FONT_EXTENSIONS) return "Поддерживаются только шрифты .ttf и .otf"
            val base = rawName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-zА-Яа-яЁё0-9._ -]"), "_")
                .trim()
                .ifEmpty { "custom_font" }
            val dir = customDir(context).apply { mkdirs() }
            val target = File(dir, "$base.$ext")
            val temp = File.createTempFile("font-", ".tmp", dir)
            try {
                val input = context.contentResolver.openInputStream(uri) ?: return "Не удалось открыть файл"
                input.use { copyLimited(it, temp, MAX_FONT_BYTES) }
                val valid = runCatching { Typeface.createFromFile(temp) != null }.getOrDefault(false)
                if (!valid || temp.length() == 0L) return "Файл не является корректным шрифтом"
                temp.copyTo(target, overwrite = true)
                changes.value++
                null
            } finally {
                temp.delete()
            }
        } catch (e: Exception) {
            "Ошибка импорта: ${e.message}"
        }
    }

    fun delete(context: Context, id: String): Boolean =
        (customFontFile(context, id)?.delete() ?: false).also { if (it) changes.value++ }

    private fun customDir(context: Context): File = File(context.filesDir, "fonts")

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }

    private fun copyLimited(input: InputStream, target: File, limit: Long) {
        target.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val r = input.read(buf)
                if (r < 0) break
                total += r
                if (total > limit) throw IllegalArgumentException("Файл слишком большой (>20 МБ)")
                out.write(buf, 0, r)
            }
        }
    }

    private val FONT_EXTENSIONS = setOf("ttf", "otf")
    private const val MAX_FONT_BYTES = 20L * 1024 * 1024
}
