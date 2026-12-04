package com.qoodle.android.ui.theme

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import com.qoodle.android.data.Accent
import com.qoodle.android.data.AppLanguage
import com.qoodle.android.data.FontRegistry
import com.qoodle.android.data.PresetWallpaper
import com.qoodle.android.data.ThemeMode
import com.qoodle.android.data.UiSettings
import com.qoodle.android.data.WallpaperPalette

val LocalUiSettings = staticCompositionLocalOf { UiSettings() }
val LocalDarkTheme = staticCompositionLocalOf { false }
val LocalSurfaceOpacity = staticCompositionLocalOf { 1f }
val LocalHasWallpaper = staticCompositionLocalOf { false }
private val LocalRainbowHue = staticCompositionLocalOf { 0f }

@Composable
fun tr(ru: String, en: String): String =
    if (LocalUiSettings.current.language == AppLanguage.EN) en else ru

private const val RAINBOW_CYCLE_MS = 12_000

@Composable
fun QoodleTheme(
    settings: UiSettings = UiSettings(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val monetHues by WallpaperPalette.hues(context).collectAsState()
    val fontVersion by FontRegistry.version.collectAsState()
    val motion = remember(settings.slowAnimations) { scaledMotionScheme(settings.slowAnimations) }
    val rainbowHue = if (settings.accent == Accent.RAINBOW) rainbowHue() else 0f
    val colorScheme = themeColorScheme(settings, monetHues, rainbowHue, darkTheme, context)

    val fontFamily = remember(settings.fontId, fontVersion) {
        FontRegistry.resolveFontFamily(context, settings.fontId)
    }
    val typography = remember(fontFamily, settings.fontScale) {
        buildExpressiveTypography(fontFamily, settings.fontScale)
    }
    val shapes = remember(settings.cardRadiusDp) {
        Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape((settings.cardRadiusDp - 6).coerceAtLeast(12).dp),
            extraLarge = RoundedCornerShape(settings.cardRadiusDp.dp),
        )
    }

    val hasWallpaper = settings.presetWallpaper != PresetWallpaper.NONE
    val effectiveOpacity = if (hasWallpaper) settings.surfaceOpacity else 1f

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalUiSettings provides settings,
        LocalDarkTheme provides darkTheme,
        LocalSurfaceOpacity provides effectiveOpacity,
        LocalHasWallpaper provides hasWallpaper,
        LocalRainbowHue provides rainbowHue,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motion,
            shapes = shapes,
            typography = typography,
            content = content,
        )
    }
}

@Composable
fun backdropScheme(darkTheme: Boolean): ColorScheme {
    val settings = LocalUiSettings.current
    val context = LocalContext.current
    val monetHues by WallpaperPalette.hues(context).collectAsState()
    return themeColorScheme(settings, monetHues, LocalRainbowHue.current, darkTheme, context)
}

@Composable
fun Color.withSurfaceOpacity(): Color {
    if (!LocalHasWallpaper.current) return this
    val opacity = LocalSurfaceOpacity.current
    if (opacity >= 0.995f) return this
    return copy(alpha = (alpha * opacity).coerceIn(0f, 1f))
}

@Composable
private fun rainbowHue(): Float {
    val transition = rememberInfiniteTransition(label = "rainbow")
    val hue = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(RAINBOW_CYCLE_MS, easing = LinearEasing)),
        label = "rainbow hue",
    )
    val step by remember { derivedStateOf { (hue.value.toInt() / 12) * 12 } }
    return step.toFloat()
}

fun themeColorScheme(
    settings: UiSettings,
    monetHues: List<Float>?,
    rainbowHue: Float,
    darkTheme: Boolean,
    context: Context,
): ColorScheme {
    val scheme = when {
        settings.accent == Accent.ADAPTIVE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        settings.accent == Accent.MONO -> monoColorScheme(darkTheme)
        settings.accent == Accent.RAINBOW ->
            (if (darkTheme) darkColorScheme() else lightColorScheme()).withHue(rainbowHue)
        settings.accent == Accent.CUSTOM ->
            (if (darkTheme) darkColorScheme() else lightColorScheme()).withSeed(settings.customAccent)
        else -> accentColorScheme(settings.accent, monetHues, darkTheme)
    }
    return scheme
}

private fun accentColorScheme(accent: Accent, monetHues: List<Float>?, darkTheme: Boolean): ColorScheme {
    val hue = when {
        accent == Accent.ADAPTIVE -> Accent.SKY.hue
        accent.fromWallpaper -> monetHues?.getOrNull(accent.seedIndex) ?: Accent.SKY.hue
        else -> accent.hue
    }
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.withHue(hue)
}

private fun ColorScheme.mapped(transform: (Color) -> Color): ColorScheme = copy(
    primary = transform(primary),
    onPrimary = transform(onPrimary),
    primaryContainer = transform(primaryContainer),
    onPrimaryContainer = transform(onPrimaryContainer),
    inversePrimary = transform(inversePrimary),
    secondary = transform(secondary),
    onSecondary = transform(onSecondary),
    secondaryContainer = transform(secondaryContainer),
    onSecondaryContainer = transform(onSecondaryContainer),
    tertiary = transform(tertiary),
    onTertiary = transform(onTertiary),
    tertiaryContainer = transform(tertiaryContainer),
    onTertiaryContainer = transform(onTertiaryContainer),
    background = transform(background),
    onBackground = transform(onBackground),
    surface = transform(surface),
    onSurface = transform(onSurface),
    surfaceVariant = transform(surfaceVariant),
    onSurfaceVariant = transform(onSurfaceVariant),
    surfaceTint = transform(surfaceTint),
    inverseSurface = transform(inverseSurface),
    inverseOnSurface = transform(inverseOnSurface),
    outline = transform(outline),
    outlineVariant = transform(outlineVariant),
    surfaceBright = transform(surfaceBright),
    surfaceDim = transform(surfaceDim),
    surfaceContainer = transform(surfaceContainer),
    surfaceContainerHigh = transform(surfaceContainerHigh),
    surfaceContainerHighest = transform(surfaceContainerHighest),
    surfaceContainerLow = transform(surfaceContainerLow),
    surfaceContainerLowest = transform(surfaceContainerLowest),
)

private fun ColorScheme.withHue(hue: Float): ColorScheme = mapped { it.reHued(hue) }

private fun monoColorScheme(darkTheme: Boolean): ColorScheme {
    val base = (if (darkTheme) darkColorScheme() else lightColorScheme()).mapped { it.desaturated() }
    val opposite = (if (darkTheme) lightColorScheme() else darkColorScheme()).background
    return base.copy(
        primary = opposite,
        onPrimary = base.background,
        primaryContainer = if (darkTheme) Color(0xFFE6E1E9) else Color(0xFF49454F),
        onPrimaryContainer = if (darkTheme) Color(0xFF1D1B20) else Color.White,
    )
}

private fun Color.reHued(hue: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    if (hsl[1] < 0.02f) return this
    hsl[0] = hue
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun Color.desaturated(): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(toArgb(), hsl)
    hsl[1] = 0f
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun ColorScheme.withSeed(argb: Int): ColorScheme {
    val seed = FloatArray(3)
    ColorUtils.colorToHSL(argb, seed)
    val seeded = mapped { color ->
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        if (hsl[1] >= 0.02f) {
            hsl[0] = seed[0]
            hsl[1] = (hsl[1] * seed[1] / 0.62f).coerceIn(0f, 1f)
            if (hsl[2] in 0.2f..0.8f) hsl[2] = (hsl[2] + (seed[2] - 0.5f) * 0.12f).coerceIn(0f, 1f)
        }
        Color(ColorUtils.HSLToColor(hsl))
    }
    fun readable(color: Color, background: Color): Color {
        if (ColorUtils.calculateContrast(color.toArgb(), background.toArgb()) >= 4.5) return color
        return if (ColorUtils.calculateContrast(android.graphics.Color.BLACK, background.toArgb()) >=
            ColorUtils.calculateContrast(android.graphics.Color.WHITE, background.toArgb())
        ) Color.Black else Color.White
    }
    fun accent(color: Color): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        var candidate = color
        repeat(50) {
            if (ColorUtils.calculateContrast(candidate.toArgb(), seeded.surface.toArgb()) >= 3) return candidate
            hsl[2] = (hsl[2] + if (seeded.surface.luminance() < 0.5f) 0.02f else -0.02f).coerceIn(0f, 1f)
            candidate = Color(ColorUtils.HSLToColor(hsl))
        }
        return candidate
    }
    val primary = accent(seeded.primary)
    val secondary = accent(seeded.secondary)
    val tertiary = accent(seeded.tertiary)
    return seeded.copy(
        primary = primary, onPrimary = readable(seeded.onPrimary, primary),
        secondary = secondary, onSecondary = readable(seeded.onSecondary, secondary),
        tertiary = tertiary, onTertiary = readable(seeded.onTertiary, tertiary),
        onPrimaryContainer = readable(seeded.onPrimaryContainer, seeded.primaryContainer),
        onSecondaryContainer = readable(seeded.onSecondaryContainer, seeded.secondaryContainer),
        onTertiaryContainer = readable(seeded.onTertiaryContainer, seeded.tertiaryContainer),
        onSurface = readable(seeded.onSurface, seeded.surface),
        onSurfaceVariant = readable(seeded.onSurfaceVariant, seeded.surfaceVariant),
    )
}

private fun buildExpressiveTypography(fontFamily: FontFamily?, scale: Float): Typography {
    val base = Typography()
    fun androidx.compose.ui.text.TextStyle.adjust() = copy(
        fontFamily = fontFamily ?: this.fontFamily,
        fontWeight = if (fontFamily != null) FontWeight.SemiBold else this.fontWeight,
        fontSize = this.fontSize * scale,
        lineHeight = this.lineHeight * scale,
    )
    return Typography(
        displayLarge = base.displayLarge.adjust(),
        displayMedium = base.displayMedium.adjust(),
        displaySmall = base.displaySmall.adjust(),
        headlineLarge = base.headlineLarge.adjust(),
        headlineMedium = base.headlineMedium.adjust(),
        headlineSmall = base.headlineSmall.adjust(),
        titleLarge = base.titleLarge.adjust(),
        titleMedium = base.titleMedium.adjust(),
        titleSmall = base.titleSmall.adjust(),
        bodyLarge = base.bodyLarge.adjust(),
        bodyMedium = base.bodyMedium.adjust(),
        bodySmall = base.bodySmall.adjust(),
        labelLarge = base.labelLarge.adjust(),
        labelMedium = base.labelMedium.adjust(),
        labelSmall = base.labelSmall.adjust(),
    )
}

private fun scaledMotionScheme(slow: Boolean): MotionScheme =
    if (!slow) MotionScheme.expressive() else ScaledExpressiveMotionScheme(0.5f)

private class ScaledExpressiveMotionScheme(private val factor: Float) : MotionScheme {
    private val defaultSpatialSpec = spring<Any>(dampingRatio = 0.8f, stiffness = 380f * factor)
    private val fastSpatialSpec = spring<Any>(dampingRatio = 0.6f, stiffness = 800f * factor)
    private val slowSpatialSpec = spring<Any>(dampingRatio = 0.8f, stiffness = 200f * factor)
    private val defaultEffectsSpec = spring<Any>(dampingRatio = 1f, stiffness = 1600f * factor)
    private val fastEffectsSpec = spring<Any>(dampingRatio = 1f, stiffness = 3800f * factor)
    private val slowEffectsSpec = spring<Any>(dampingRatio = 1f, stiffness = 800f * factor)

    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = defaultSpatialSpec as FiniteAnimationSpec<T>
    @Suppress("UNCHECKED_CAST")
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastSpatialSpec as FiniteAnimationSpec<T>
    @Suppress("UNCHECKED_CAST")
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = slowSpatialSpec as FiniteAnimationSpec<T>
    @Suppress("UNCHECKED_CAST")
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = defaultEffectsSpec as FiniteAnimationSpec<T>
    @Suppress("UNCHECKED_CAST")
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = fastEffectsSpec as FiniteAnimationSpec<T>
    @Suppress("UNCHECKED_CAST")
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = slowEffectsSpec as FiniteAnimationSpec<T>
}
