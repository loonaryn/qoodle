package com.qoodle.android.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.qoodle.android.data.DimTone
import com.qoodle.android.data.PresetWallpaper
import com.qoodle.android.data.WallpaperRegistry
import com.qoodle.android.ui.theme.LocalDarkTheme
import com.qoodle.android.ui.theme.LocalHasWallpaper
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.backdropScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

private val MAX_WALLPAPER_BLUR = 32.dp

internal class DecodedWallpaper(val image: ImageBitmap, val gifFile: File?)

@Composable
internal fun rememberDecodedWallpaper(): DecodedWallpaper? {
    val context = LocalContext.current
    val settings = LocalUiSettings.current
    val revision by WallpaperRegistry.version.collectAsState()
    return produceState<DecodedWallpaper?>(null, revision, settings.presetWallpaper) {
        if (settings.presetWallpaper != PresetWallpaper.CUSTOM_FILE) {
            value = null
            return@produceState
        }
        val file = WallpaperRegistry.current(context)
        value = withContext(Dispatchers.IO) { file?.let(::decodeWallpaperFile) }
    }.value
}

@Composable
fun scrimColor(tone: DimTone): Color {
    val darkSurface = backdropScheme(darkTheme = true).surface
    val lightSurface = backdropScheme(darkTheme = false).surface
    return when (tone) {
        DimTone.AUTO -> if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) darkSurface else lightSurface
        DimTone.LIGHT -> lightSurface
        DimTone.DARK -> darkSurface
    }
}

@Composable
fun wallpaperBareTextDark(): Boolean {
    val settings = LocalUiSettings.current
    val base = when {
        !LocalHasWallpaper.current -> LocalDarkTheme.current
        settings.wallpaperDimTone == DimTone.AUTO -> LocalDarkTheme.current
        settings.wallpaperDimTone == DimTone.LIGHT -> false
        else -> true
    }
    return settings.wallpaperTextDark != base
}

/**
 * Full-screen wallpaper backdrop layer.
 * Supports both user gallery images/GIFs and rich built-in artistic presets,
 * with configurable blur, dim scrim, grayscale, zoom, and pan.
 */
@Composable
fun AppWallpaperBackdrop(
    modifier: Modifier = Modifier,
) {
    val settings = LocalUiSettings.current
    val preset = settings.presetWallpaper
    if (preset == PresetWallpaper.NONE) return

    val decoded = rememberDecodedWallpaper()
    val scrim = scrimColor(settings.wallpaperDimTone)
    // Same dim, blur, scale and pan on every screen. Home must not get its own treatment.
    val dimAlpha = settings.wallpaperDim
    val blur = rememberSettledFloat(settings.wallpaperBlur)
    val scale = rememberSettledFloat(settings.wallpaperUserScale)
    val offX = rememberSettledFloat(settings.wallpaperOffsetX)
    val offY = rememberSettledFloat(settings.wallpaperOffsetY)
    val desaturate = if (settings.wallpaperGrayscale) 1f else 0f
    val density = LocalDensity.current
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val blurPx = with(density) { (MAX_WALLPAPER_BLUR * blur).toPx() }
    // A blurred GIF cannot be rebaked every frame on Tensor G1. Animate only while blur is off.
    val gifWallpaper = rememberGifWallpaper(decoded, animate = blur < 0.02f)
    val animateGif = blur < 0.02f && gifWallpaper != null
    val source = decoded?.image?.asAndroidBitmap()
    val baked by produceState<ImageBitmap?>(
        initialValue = null,
        source, preset, blur, scale, offX, offY, settings.wallpaperGrayscale, viewSize, blurPx, animateGif,
    ) {
        if (viewSize.width <= 0 || viewSize.height <= 0 || animateGif) return@produceState
        value = withContext(Dispatchers.Default) {
            bakeWallpaper(
                source = source,
                preset = preset,
                screenW = viewSize.width,
                screenH = viewSize.height,
                scale = scale,
                offX = offX,
                offY = offY,
                blurPx = blurPx,
                grayscale = settings.wallpaperGrayscale,
            )
        }
    }

    Box(modifier.fillMaxSize().onSizeChanged { viewSize = it }) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    if (animateGif && gifWallpaper != null && decoded?.image != null) {
                        val img = decoded.image
                        val crop = maxOf(size.width / img.width, size.height / img.height)
                        val w = img.width * crop * scale
                        val h = img.height * crop * scale
                        val slackX = (w - size.width) / 2f
                        val slackY = (h - size.height) / 2f
                        val tx = if (slackX > 0f) (offX * slackX).coerceIn(-slackX, slackX) else 0f
                        val ty = if (slackY > 0f) (offY * slackY).coerceIn(-slackY, slackY) else 0f
                        val origin = IntOffset(
                            ((size.width - w) / 2f + tx).roundToInt(),
                            ((size.height - h) / 2f + ty).roundToInt(),
                        )
                        val dimensions = IntSize(w.roundToInt(), h.roundToInt())
                        with(gifWallpaper) { drawFrame(origin, dimensions, desaturate) }
                    } else {
                        val img = baked
                        if (img != null) {
                            drawImage(
                                image = img,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                filterQuality = if (blur > 0.02f) FilterQuality.Low else FilterQuality.Medium,
                            )
                        } else if (preset != PresetWallpaper.CUSTOM_FILE) {
                            drawPresetWallpaper(preset, scale, offX, offY)
                        }
                    }
                },
        )
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    if (dimAlpha > 0.001f) drawRect(scrim.copy(alpha = dimAlpha))
                },
        )
    }
}

@Composable
private fun rememberSettledFloat(value: Float): Float {
    var settled by remember { mutableFloatStateOf(value) }
    LaunchedEffect(value) {
        if (settled != value) {
            delay(180)
            settled = value
        }
    }
    return settled
}

/**
 * Crops, optionally desaturates, and blurs the wallpaper once into a small bitmap.
 * The result is upscaled on draw. Live RenderEffect blur is never used.
 */
private fun bakeWallpaper(
    source: Bitmap?,
    preset: PresetWallpaper,
    screenW: Int,
    screenH: Int,
    scale: Float,
    offX: Float,
    offY: Float,
    blurPx: Float,
    grayscale: Boolean,
): ImageBitmap? {
    if (screenW <= 0 || screenH <= 0) return null
    if (preset == PresetWallpaper.CUSTOM_FILE && (source == null || source.width <= 0 || source.height <= 0)) return null
    val blurred = blurPx > 0.5f
    val maxEdge = if (blurred) 720 else 1280
    val longest = maxOf(screenW, screenH)
    val down = if (longest > maxEdge) maxEdge.toFloat() / longest else 1f
    val bakeW = (screenW * down).roundToInt().coerceAtLeast(1)
    val bakeH = (screenH * down).roundToInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(bakeW, bakeH, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    if (preset == PresetWallpaper.CUSTOM_FILE && source != null) {
        val crop = maxOf(bakeW.toFloat() / source.width, bakeH.toFloat() / source.height)
        val w = source.width * crop * scale
        val h = source.height * crop * scale
        val slackX = (w - bakeW) / 2f
        val slackY = (h - bakeH) / 2f
        val tx = if (slackX > 0f) (offX * slackX).coerceIn(-slackX, slackX) else 0f
        val ty = if (slackY > 0f) (offY * slackY).coerceIn(-slackY, slackY) else 0f
        val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
        if (grayscale) {
            paint.colorFilter = android.graphics.ColorMatrixColorFilter(
                android.graphics.ColorMatrix().apply { setSaturation(0f) },
            )
        }
        val dst = android.graphics.RectF((bakeW - w) / 2f + tx, (bakeH - h) / 2f + ty, (bakeW - w) / 2f + tx + w, (bakeH - h) / 2f + ty + h)
        canvas.drawBitmap(source, null, dst, paint)
    } else {
        drawPresetBitmap(canvas, preset, scale, offX, offY)
    }
    if (blurred) {
        val radius = (blurPx * down / 2f).roundToInt().coerceIn(1, 16)
        stackBlur(bitmap, radius)
        if (radius > 6) stackBlur(bitmap, radius / 2)
    }
    return bitmap.asImageBitmap()
}

private fun drawPresetBitmap(
    canvas: android.graphics.Canvas,
    preset: PresetWallpaper,
    scale: Float,
    offX: Float,
    offY: Float,
) {
    val w = canvas.width.toFloat()
    val h = canvas.height.toFloat()
    val (bg1, bg2, orbs) = presetPalette(preset)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, bg1, bg2, android.graphics.Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    val maxR = maxOf(w, h) * 0.55f * scale
    orbs.forEach { (color, nx, ny) ->
        val cx = w * (nx + offX * 0.15f)
        val cy = h * (ny + offY * 0.15f)
        paint.shader = android.graphics.RadialGradient(
            cx, cy, maxR,
            color,
            color and 0x00FFFFFF,
            android.graphics.Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, maxR, paint)
    }
}

private fun presetPalette(preset: PresetWallpaper): Triple<Int, Int, List<Triple<Int, Float, Float>>> = when (preset) {
    PresetWallpaper.AURORA -> Triple(
        0xFF071A24.toInt(), 0xFF0F2D3A.toInt(),
        listOf(Triple(0xA600E5A3.toInt(), 0.25f, 0.25f), Triple(0xA63A86FF.toInt(), 0.78f, 0.42f), Triple(0xA69D4EDD.toInt(), 0.38f, 0.78f)),
    )
    PresetWallpaper.CYBERPUNK -> Triple(
        0xFF120428.toInt(), 0xFF240046.toInt(),
        listOf(Triple(0xA6FF007F.toInt(), 0.22f, 0.30f), Triple(0xA600F5D4.toInt(), 0.80f, 0.65f), Triple(0xA67B2CBF.toInt(), 0.50f, 0.85f)),
    )
    PresetWallpaper.SUNSET -> Triple(
        0xFF2B091E.toInt(), 0xFF5A1827.toInt(),
        listOf(Triple(0xA6FF6B35.toInt(), 0.30f, 0.28f), Triple(0xA6F7C59F.toInt(), 0.72f, 0.22f), Triple(0xA6D90368.toInt(), 0.55f, 0.75f)),
    )
    PresetWallpaper.OCEAN -> Triple(
        0xFF031926.toInt(), 0xFF0B3C5D.toInt(),
        listOf(Triple(0xA600B4D8.toInt(), 0.30f, 0.32f), Triple(0xA648CAE4.toInt(), 0.75f, 0.25f), Triple(0xA6023E8A.toInt(), 0.55f, 0.78f)),
    )
    PresetWallpaper.SAKURA -> Triple(
        0xFF2A1221.toInt(), 0xFF4A193B.toInt(),
        listOf(Triple(0xA6FF85A1.toInt(), 0.25f, 0.25f), Triple(0xA6FBB1BD.toInt(), 0.78f, 0.35f), Triple(0xA6C9184A.toInt(), 0.42f, 0.78f)),
    )
    else -> Triple(
        0xFF0D1117.toInt(), 0xFF161B22.toInt(),
        listOf(Triple(0xA66FACED.toInt(), 0.28f, 0.28f), Triple(0xA67928CA.toInt(), 0.75f, 0.45f), Triple(0xA62EA043.toInt(), 0.35f, 0.80f)),
    )
}

private fun stackBlur(bitmap: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bitmap.width
    val h = bitmap.height
    val pix = IntArray(w * h)
    bitmap.getPixels(pix, 0, w, 0, 0, w, h)
    val tmp = IntArray(pix.size)
    boxBlurH(pix, tmp, w, h, radius)
    boxBlurV(tmp, pix, w, h, radius)
    bitmap.setPixels(pix, 0, w, 0, 0, w, h)
}

private fun boxBlurH(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (y in 0 until h) {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        val row = y * w
        for (i in -radius..radius) {
            val c = src[row + i.coerceIn(0, w - 1)]
            a += c ushr 24 and 0xFF
            r += c ushr 16 and 0xFF
            g += c ushr 8 and 0xFF
            b += c and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = (a / div shl 24) or (r / div shl 16) or (g / div shl 8) or (b / div)
            if (x == w - 1) break
            val add = src[row + (x + radius + 1).coerceAtMost(w - 1)]
            val rem = src[row + (x - radius).coerceAtLeast(0)]
            a += (add ushr 24 and 0xFF) - (rem ushr 24 and 0xFF)
            r += (add ushr 16 and 0xFF) - (rem ushr 16 and 0xFF)
            g += (add ushr 8 and 0xFF) - (rem ushr 8 and 0xFF)
            b += (add and 0xFF) - (rem and 0xFF)
        }
    }
}

private fun boxBlurV(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
    val div = radius * 2 + 1
    for (x in 0 until w) {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val c = src[i.coerceIn(0, h - 1) * w + x]
            a += c ushr 24 and 0xFF
            r += c ushr 16 and 0xFF
            g += c ushr 8 and 0xFF
            b += c and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (a / div shl 24) or (r / div shl 16) or (g / div shl 8) or (b / div)
            if (y == h - 1) break
            val add = src[(y + radius + 1).coerceAtMost(h - 1) * w + x]
            val rem = src[(y - radius).coerceAtLeast(0) * w + x]
            a += (add ushr 24 and 0xFF) - (rem ushr 24 and 0xFF)
            r += (add ushr 16 and 0xFF) - (rem ushr 16 and 0xFF)
            g += (add ushr 8 and 0xFF) - (rem ushr 8 and 0xFF)
            b += (add and 0xFF) - (rem and 0xFF)
        }
    }
}

private fun DrawScope.drawPresetWallpaper(
    preset: PresetWallpaper,
    scale: Float,
    offX: Float,
    offY: Float,
) {
    val (bg1, bg2, orbs) = when (preset) {
        PresetWallpaper.AURORA -> Triple(
            Color(0xFF071A24),
            Color(0xFF0F2D3A),
            listOf(Color(0xFF00E5A3) to Offset(0.25f, 0.25f), Color(0xFF3A86FF) to Offset(0.78f, 0.42f), Color(0xFF9D4EDD) to Offset(0.38f, 0.78f)),
        )
        PresetWallpaper.CYBERPUNK -> Triple(
            Color(0xFF120428),
            Color(0xFF240046),
            listOf(Color(0xFFFF007F) to Offset(0.22f, 0.30f), Color(0xFF00F5D4) to Offset(0.80f, 0.65f), Color(0xFF7B2CBF) to Offset(0.50f, 0.85f)),
        )
        PresetWallpaper.SUNSET -> Triple(
            Color(0xFF2B091E),
            Color(0xFF5A1827),
            listOf(Color(0xFFFF6B35) to Offset(0.30f, 0.28f), Color(0xFFF7C59F) to Offset(0.72f, 0.22f), Color(0xFFD90368) to Offset(0.55f, 0.75f)),
        )
        PresetWallpaper.OCEAN -> Triple(
            Color(0xFF031926),
            Color(0xFF0B3C5D),
            listOf(Color(0xFF00B4D8) to Offset(0.30f, 0.32f), Color(0xFF48CAE4) to Offset(0.75f, 0.25f), Color(0xFF023E8A) to Offset(0.55f, 0.78f)),
        )
        PresetWallpaper.SAKURA -> Triple(
            Color(0xFF2A1221),
            Color(0xFF4A193B),
            listOf(Color(0xFFFF85A1) to Offset(0.25f, 0.25f), Color(0xFFFBB1BD) to Offset(0.78f, 0.35f), Color(0xFFC9184A) to Offset(0.42f, 0.78f)),
        )
        PresetWallpaper.MIDNIGHT_MESH, PresetWallpaper.CUSTOM_FILE, PresetWallpaper.NONE -> Triple(
            Color(0xFF0D1117),
            Color(0xFF161B22),
            listOf(Color(0xFF6FACED) to Offset(0.28f, 0.28f), Color(0xFF7928CA) to Offset(0.75f, 0.45f), Color(0xFF2EA043) to Offset(0.35f, 0.80f)),
        )
    }
    drawRect(Brush.verticalGradient(listOf(bg1, bg2)))
    val maxR = maxOf(size.width, size.height) * 0.55f * scale
    orbs.forEach { (col, normPos) ->
        val cx = size.width * (normPos.x + offX * 0.15f)
        val cy = size.height * (normPos.y + offY * 0.15f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(col.copy(alpha = 0.65f), col.copy(alpha = 0.0f)),
                center = Offset(cx, cy),
                radius = maxR,
            ),
            radius = maxR,
            center = Offset(cx, cy),
        )
    }
}

private fun decodeWallpaperFile(file: File): DecodedWallpaper? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048 ||
            bounds.outWidth.toLong() * bounds.outHeight / sample / sample > 8_000_000L
        ) sample *= 2
        inSampleSize = sample
    }
    var bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
    val isGif = bounds.outMimeType == "image/gif"
    val gifFile = file.takeIf { isGif && bounds.outWidth.toLong() * bounds.outHeight <= 16_000_000L }
    if (!isGif) {
        bitmap = rotateByExif(file, bitmap)
    }
    val pixels = bitmap.width.toLong() * bitmap.height
    if (pixels > 8_000_000L) {
        val shrink = kotlin.math.sqrt(8_000_000.0 / pixels)
        val next = bitmap.scale(
            (bitmap.width * shrink).roundToInt().coerceAtLeast(1),
            (bitmap.height * shrink).roundToInt().coerceAtLeast(1),
            true,
        )
        if (next !== bitmap) bitmap.recycle()
        bitmap = next
    }
    return DecodedWallpaper(bitmap.asImageBitmap(), gifFile)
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
}

@Composable
private fun rememberGifWallpaper(wallpaper: DecodedWallpaper?, animate: Boolean): GifWallpaper? {
    val file = wallpaper?.gifFile
    val gif by produceState<GifWallpaper?>(null, file) {
        value = if (file != null && Build.VERSION.SDK_INT >= 28) {
            withContext(Dispatchers.IO) { GifWallpaper.decode(file) }
        } else {
            null
        }
    }
    DisposableEffect(gif, animate) {
        val animation = gif
        if (animation != null && animate) animation.start() else animation?.stop()
        onDispose { animation?.stop() }
    }
    return gif
}

private class GifWallpaper private constructor(private val drawable: Drawable) : Drawable.Callback {
    private val animation = drawable as Animatable
    private val handler = Handler(Looper.getMainLooper())
    private val frame = mutableIntStateOf(0)

    fun start() {
        drawable.callback = this
        animation.start()
    }

    fun stop() {
        animation.stop()
        drawable.callback = null
        handler.removeCallbacksAndMessages(drawable)
    }

    override fun invalidateDrawable(who: Drawable) {
        frame.intValue++
    }

    override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
        handler.postAtTime(what, who, `when`)
    }

    override fun unscheduleDrawable(who: Drawable, what: Runnable) {
        handler.removeCallbacks(what, who)
    }

    fun DrawScope.drawFrame(origin: IntOffset, dimensions: IntSize, desaturate: Float) {
        drawable.colorFilter = if (desaturate <= 0.001f) null else {
            android.graphics.ColorMatrixColorFilter(
                android.graphics.ColorMatrix().apply { setSaturation(1f - desaturate) },
            )
        }
        drawable.setBounds(origin.x, origin.y, origin.x + dimensions.width, origin.y + dimensions.height)
        frame.intValue
        drawIntoCanvas { drawable.draw(it.nativeCanvas) }
    }

    companion object {
        fun decode(file: File): GifWallpaper? {
            if (Build.VERSION.SDK_INT < 28) return null
            val drawable = try {
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > 1080) {
                        val scale = 1080.0 / longest
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } catch (_: Exception) {
                return null
            }
            return (drawable as? AnimatedImageDrawable)?.let {
                it.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                GifWallpaper(it)
            }
        }
    }
}
