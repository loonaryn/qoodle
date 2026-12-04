package com.qoodle.android.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val nativeName: String) {
    RU("Русский"),
    EN("English"),
}

enum class ThemeMode(val labelRu: String, val labelEn: String) {
    SYSTEM("Авто", "System"),
    LIGHT("Светлая", "Light"),
    DARK("Тёмная", "Dark");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
}

enum class Accent(val hue: Float, val labelRu: String, val labelEn: String) {
    ADAPTIVE(0f, "Material You", "Material You"),
    WALLPAPER_1(0f, "Обои 1", "Wallpaper 1"),
    WALLPAPER_2(0f, "Обои 2", "Wallpaper 2"),
    WALLPAPER_3(0f, "Обои 3", "Wallpaper 3"),
    RED(4f, "Красный", "Red"),
    ORANGE(30f, "Оранжевый", "Orange"),
    YELLOW(52f, "Жёлтый", "Yellow"),
    GREEN(145f, "Зелёный", "Green"),
    SKY(211f, "Небесный", "Sky"),
    BLUE(217f, "Синий", "Blue"),
    INDIGO(248f, "Индиго", "Indigo"),
    VIOLET(285f, "Фиолетовый", "Violet"),
    ROSE(335f, "Розовый", "Rose"),
    MONO(0f, "Монохром Ч/Б", "Monochrome"),
    RAINBOW(0f, "Радуга RGB", "Rainbow"),
    CUSTOM(0f, "Свой цвет", "Custom");

    val fromWallpaper: Boolean
        get() = this == WALLPAPER_1 || this == WALLPAPER_2 || this == WALLPAPER_3

    val seedIndex: Int
        get() = ordinal - WALLPAPER_1.ordinal

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
}

enum class DimTone(val labelRu: String, val labelEn: String) {
    AUTO("Авто", "Auto"),
    LIGHT("Светлый", "Light"),
    DARK("Тёмный", "Dark");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
}

enum class PresetWallpaper(val labelRu: String, val labelEn: String, val defaultHues: List<Float>) {
    NONE("Без обоев", "None", emptyList()),
    CUSTOM_FILE("Своё фото / GIF", "Custom Photo / GIF", listOf(211f, 285f, 145f)),
    AURORA("Aurora Borealis", "Aurora Borealis", listOf(165f, 211f, 285f)),
    CYBERPUNK("Cyberpunk Neon", "Cyberpunk Neon", listOf(320f, 190f, 265f)),
    SUNSET("Sunset Glow", "Sunset Glow", listOf(18f, 340f, 45f)),
    OCEAN("Deep Ocean", "Deep Ocean", listOf(205f, 180f, 235f)),
    SAKURA("Sakura Bloom", "Sakura Bloom", listOf(338f, 290f, 15f)),
    MIDNIGHT_MESH("Midnight Mesh", "Midnight Mesh", listOf(248f, 211f, 160f));

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
}

data class UiSettings(
    val language: AppLanguage = AppLanguage.RU,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.SKY,
    val customAccent: Int = 0xFF6FACED.toInt(),
    val fontId: String = FontRegistry.MONTSERRAT_SEMIBOLD_ID,
    val fontScale: Float = 1.0f,
    val slowAnimations: Boolean = false,
    val hapticFeedback: Boolean = true,
    val hapticIntensity: Float = 1f,
    val cookieAnimations: Boolean = true,
    val classicNavigationBar: Boolean = false,
    val navigationBarBlur: Boolean = true,
    val navigationBarBlurIntensity: Float = 0.65f,
    val presetWallpaper: PresetWallpaper = PresetWallpaper.NONE,
    val wallpaperDim: Float = 0.35f,
    val wallpaperDimScreens: Float = 0.48f,
    val wallpaperBlur: Float = 0.25f,
    val wallpaperDimTone: DimTone = DimTone.AUTO,
    val wallpaperGrayscale: Boolean = false,
    val wallpaperTextDark: Boolean = false,
    val wallpaperUserScale: Float = 1.0f,
    val wallpaperOffsetX: Float = 0f,
    val wallpaperOffsetY: Float = 0f,
    val surfaceOpacity: Float = 0.90f,
    val cardRadiusDp: Int = 28,
    val profileName: String = "",
    val profileBio: String = "",
)

object SettingsStore {
    private const val PREFS = "qoodle_expressive_ui_settings"
    private val state = MutableStateFlow(UiSettings())
    private var seeded = false

    @Synchronized
    fun settings(context: Context): StateFlow<UiSettings> {
        if (!seeded) {
            state.value = read(context.applicationContext)
            seeded = true
        }
        return state.asStateFlow()
    }

    @Synchronized
    fun update(context: Context, transform: (UiSettings) -> UiSettings) {
        val current = settings(context).value
        val next = transform(current)
        write(context.applicationContext, next)
        state.value = next
    }

    private fun read(context: Context): UiSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val rawFontId = p.getString("font_id", null)
        val migratedFont = if (p.getInt("font_migration", 0) < 2 && (rawFontId == null || rawFontId == FontRegistry.SYSTEM_ID)) {
            p.edit {
                putInt("font_migration", 2)
                putString("font_id", FontRegistry.MONTSERRAT_SEMIBOLD_ID)
            }
            FontRegistry.MONTSERRAT_SEMIBOLD_ID
        } else {
            rawFontId ?: FontRegistry.MONTSERRAT_SEMIBOLD_ID
        }
        return UiSettings(
            language = enumEntry(p.getString("app_language", null), AppLanguage.RU),
            themeMode = run {
                val stored = p.getString("theme_mode", null)
                if (stored == "AMOLED") ThemeMode.DARK else enumEntry(stored, ThemeMode.SYSTEM)
            },
            accent = enumEntry(p.getString("accent", null), Accent.SKY),
            customAccent = p.getInt("custom_accent", 0xFF6FACED.toInt()),
            fontId = migratedFont,
            fontScale = p.getFloat("font_scale", 1.0f).coerceIn(0.80f, 1.30f),
            slowAnimations = p.getBoolean("slow_animations", false),
            hapticFeedback = p.getBoolean("haptic_feedback", true),
            hapticIntensity = p.getFloat("haptic_intensity", 1f).coerceIn(0f, 1f),
            cookieAnimations = p.getBoolean("cookie_animations", true),
            classicNavigationBar = p.getBoolean("classic_nav_bar", false),
            navigationBarBlur = p.getBoolean("nav_bar_blur", true),
            navigationBarBlurIntensity = p.getFloat("nav_bar_blur_intensity", 0.65f).coerceIn(0.20f, 1f),
            presetWallpaper = enumEntry(p.getString("preset_wallpaper", null), PresetWallpaper.NONE),
            wallpaperDim = p.getFloat("wallpaper_dim", 0.35f).coerceIn(0f, 0.95f),
            wallpaperDimScreens = p.getFloat("wallpaper_dim_screens", 0.48f).coerceIn(0f, 0.95f),
            wallpaperBlur = p.getFloat("wallpaper_blur", 0.25f).coerceIn(0f, 1f),
            wallpaperDimTone = enumEntry(p.getString("wallpaper_dim_tone", null), DimTone.AUTO),
            wallpaperGrayscale = p.getBoolean("wallpaper_grayscale", false),
            wallpaperTextDark = p.getBoolean("wallpaper_text_dark", false),
            wallpaperUserScale = p.getFloat("wallpaper_scale", 1.0f).coerceIn(0.5f, 4.0f),
            wallpaperOffsetX = p.getFloat("wallpaper_offset_x", 0f).coerceIn(-1f, 1f),
            wallpaperOffsetY = p.getFloat("wallpaper_offset_y", 0f).coerceIn(-1f, 1f),
            surfaceOpacity = p.getFloat("surface_opacity", 0.90f).coerceIn(0.30f, 1.0f),
            cardRadiusDp = p.getInt("card_radius_dp", 28).coerceIn(12, 36),
            profileName = p.getString("profile_name", "") ?: "",
            profileBio = p.getString("profile_bio", "") ?: "",
        )
    }

    private fun write(context: Context, s: UiSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString("app_language", s.language.name)
            putString("theme_mode", s.themeMode.name)
            putString("accent", s.accent.name)
            putInt("custom_accent", s.customAccent)
            putString("font_id", s.fontId)
            putFloat("font_scale", s.fontScale)
            putBoolean("slow_animations", s.slowAnimations)
            putBoolean("haptic_feedback", s.hapticFeedback)
            putFloat("haptic_intensity", s.hapticIntensity)
            putBoolean("cookie_animations", s.cookieAnimations)
            putBoolean("classic_nav_bar", s.classicNavigationBar)
            putBoolean("nav_bar_blur", s.navigationBarBlur)
            putFloat("nav_bar_blur_intensity", s.navigationBarBlurIntensity)
            putString("preset_wallpaper", s.presetWallpaper.name)
            putFloat("wallpaper_dim", s.wallpaperDim)
            putFloat("wallpaper_dim_screens", s.wallpaperDimScreens)
            putFloat("wallpaper_blur", s.wallpaperBlur)
            putString("wallpaper_dim_tone", s.wallpaperDimTone.name)
            putBoolean("wallpaper_grayscale", s.wallpaperGrayscale)
            putBoolean("wallpaper_text_dark", s.wallpaperTextDark)
            putFloat("wallpaper_scale", s.wallpaperUserScale)
            putFloat("wallpaper_offset_x", s.wallpaperOffsetX)
            putFloat("wallpaper_offset_y", s.wallpaperOffsetY)
            putFloat("surface_opacity", s.surfaceOpacity)
            putInt("card_radius_dp", s.cardRadiusDp)
            putString("profile_name", s.profileName)
            putString("profile_bio", s.profileBio)
        }
    }

    private inline fun <reified T : Enum<T>> enumEntry(name: String?, default: T): T =
        name?.let { stored -> enumValues<T>().firstOrNull { it.name == stored } } ?: default
}
