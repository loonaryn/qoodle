package com.qoodle.android.ui.components

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import com.qoodle.android.data.Accent
import com.qoodle.android.data.FontRegistry
import com.qoodle.android.data.PresetWallpaper
import com.qoodle.android.data.WallpaperPalette
import com.qoodle.android.data.WallpaperRegistry
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val SWATCH_MARK_SCALE = 0.85f
private val SWATCH_RING_GAP = 3.dp
private val WHEEL_SIZE = 220.dp
private val WHEEL_THUMB = 20.dp

@Composable
fun AccentPickerRow(
    selected: Accent,
    onSelect: (Accent) -> Unit,
    customColor: Color,
    onPickCustom: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lang = LocalUiSettings.current.language
    val monetHues by WallpaperPalette.hues(context).collectAsState()
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var customDialog by remember { mutableStateOf(false) }

    if (customDialog) {
        CustomColorDialog(
            initial = customColor,
            onDismiss = { customDialog = false },
            onPick = { color ->
                customDialog = false
                onPickCustom(color)
            },
        )
    }

    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tr("Акцент и палитра", "Accent & Palette"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = selected.label(lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val adaptive = remember { dynamicLightColorScheme(context).primary }
                Swatch(
                    color = adaptive,
                    label = Accent.ADAPTIVE.label(lang),
                    selected = selected == Accent.ADAPTIVE,
                    onClick = { onSelect(Accent.ADAPTIVE) },
                )
                SwatchDivider()
            }

            if (!monetHues.isNullOrEmpty()) {
                Accent.entries.filter { it.fromWallpaper }.forEachIndexed { index, accent ->
                    val hue = monetHues?.getOrNull(index)
                    if (hue != null) {
                        Swatch(
                            color = seedSwatchColor(hue),
                            label = accent.label(lang),
                            selected = selected == accent,
                            onClick = { onSelect(accent) },
                        )
                    }
                }
                SwatchDivider()
            }

            Accent.entries
                .filterNot { it == Accent.ADAPTIVE || it.fromWallpaper || it == Accent.CUSTOM }
                .forEach { accent ->
                    val color = when (accent) {
                        Accent.MONO -> if (darkTheme) Color.White else Color.Black
                        Accent.SKY -> Color(0xFF6FACED)
                        Accent.RAINBOW -> Color(0xFFFF4081)
                        else -> accent.swatchColor()
                    }
                    Swatch(
                        color = color,
                        label = accent.label(lang),
                        selected = selected == accent,
                        onClick = { onSelect(accent) },
                        onLongClick = if (accent == Accent.MONO) {
                            { onSelect(Accent.RAINBOW) }
                        } else null,
                    ) { swatchCol ->
                        if (accent == Accent.RAINBOW) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = if (swatchCol.luminance() > 0.5f) Color.Black else Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

            SwatchDivider()
            var wander by remember { mutableStateOf(randomVividColor()) }
            LaunchedEffect(selected == Accent.CUSTOM) {
                if (selected != Accent.CUSTOM) {
                    while (true) {
                        delay(3000)
                        wander = randomVividColor()
                    }
                }
            }
            val wanderColor by animateColorAsState(
                targetValue = if (selected == Accent.CUSTOM) customColor else wander,
                animationSpec = tween(durationMillis = 2000),
                label = "custom swatch wander",
            )
            Swatch(
                color = wanderColor,
                label = Accent.CUSTOM.label(lang),
                selected = selected == Accent.CUSTOM,
                onClick = { customDialog = true },
            ) { col ->
                Icon(
                    Icons.Filled.FormatPaint,
                    contentDescription = null,
                    tint = if (col.luminance() > 0.5f) Color.Black else Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
fun SwatchDivider() {
    Box(
        modifier = Modifier
            .width(3.dp)
            .height(24.dp)
            .background(
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(2.dp),
            ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Swatch(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: (@Composable (Color) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val poke = rememberHapticPoke()
    var taps by remember { mutableIntStateOf(0) }
    val ringWidth by animateDpAsState(
        targetValue = if (selected) 3.dp else 0.dp,
        animationSpec = motion.defaultSpatialSpec(),
        label = "swatch ring width",
    )
    val mark by animateFloatAsState(
        targetValue = if (selected) SWATCH_MARK_SCALE else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "swatch mark scale",
    )
    Box(
        modifier = Modifier
            .size(60.dp)
            .pressBounce(pressed, taps)
            .clip(CircleShape)
            .drawBehind {
                val stroke = ringWidth.toPx()
                if (stroke > 0.5f) {
                    drawCircle(
                        color = colors.primary,
                        style = Stroke(stroke),
                        radius = 24.dp.toPx() * mark + SWATCH_RING_GAP.toPx() + stroke / 2,
                    )
                }
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onLongClick = onLongClick?.let { action ->
                    {
                        poke()
                        taps++
                        action()
                    }
                },
            ) {
                poke()
                taps++
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = mark
                    scaleY = mark
                }
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            content?.invoke(color)
        }
    }
}

private fun Accent.swatchColor(): Color = Color(ColorUtils.HSLToColor(floatArrayOf(hue, 0.62f, 0.6f)))
private fun seedSwatchColor(hue: Float): Color = Color(ColorUtils.HSLToColor(floatArrayOf(hue, 0.62f, 0.6f)))
private fun randomVividColor(): Color = Color(ColorUtils.HSLToColor(floatArrayOf(Random.nextFloat() * 360f, 0.62f, 0.6f)))

@Composable
private fun CustomColorDialog(
    initial: Color,
    onDismiss: () -> Unit,
    onPick: (Color) -> Unit,
) {
    var color by remember { mutableStateOf(initial) }
    val hsl = remember(color.toArgb()) {
        FloatArray(3).also { ColorUtils.colorToHSL(color.toArgb(), it) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.FormatPaint, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(tr("Свой цвет акцента", "Custom Accent Color")) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ColorWheel(color = color, onColor = { color = it })
                Spacer(Modifier.height(12.dp))
                Text(tr("Яркость", "Lightness"), style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = hsl[2],
                    valueRange = 0.20f..0.85f,
                    onValueChange = { l ->
                        color = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], l)))
                    },
                )
                Spacer(Modifier.height(8.dp))
                HexField(color = color, onColor = { color = it })
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(color) }) { Text(tr("Применить", "Apply")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Отмена", "Cancel")) }
        },
    )
}

private fun reportWheel(
    position: Offset,
    size: IntSize,
    onColor: (Color) -> Unit,
    lightness: Float,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = min(size.width, size.height) / 2f
    val dx = position.x - center.x
    val dy = position.y - center.y
    val dist = min(sqrt(dx * dx + dy * dy), radius)
    val hue = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360.0) % 360.0).toFloat()
    val sat = dist / radius
    onColor(Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, lightness))))
}

@Composable
private fun ColorWheel(
    color: Color,
    onColor: (Color) -> Unit,
) {
    val lightness = remember(color.toArgb()) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[2].coerceIn(0.25f, 0.80f)
    }
    val outline = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier = Modifier
            .size(WHEEL_SIZE)
            .pointerInput(lightness) {
                detectTapGestures { pos -> reportWheel(pos, size, onColor, lightness) }
            }
            .pointerInput(lightness) {
                detectDragGestures { change, _ ->
                    change.consume()
                    reportWheel(change.position, size, onColor, lightness)
                }
            },
    ) {
        val radius = min(size.width, size.height) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val hues = List(13) { idx ->
            Color(ColorUtils.HSLToColor(floatArrayOf(idx * 30f, 1f, lightness)))
        }
        drawCircle(brush = Brush.sweepGradient(hues, center), radius = radius, center = center)
        val gray = Color(ColorUtils.HSLToColor(floatArrayOf(0f, 0f, lightness)))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gray.copy(alpha = 1f), gray.copy(alpha = 0f)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        val angle = Math.toRadians(hsl[0].toDouble())
        val dist = hsl[1] * radius
        val thumb = Offset(
            center.x + (dist * cos(angle)).toFloat(),
            center.y + (dist * sin(angle)).toFloat(),
        )
        drawCircle(color = color, radius = WHEEL_THUMB.toPx() / 2, center = thumb)
        drawCircle(color = outline, radius = WHEEL_THUMB.toPx() / 2, center = thumb, style = Stroke(width = 3.dp.toPx()))
    }
}

@Composable
private fun HexField(
    color: Color,
    onColor: (Color) -> Unit,
) {
    var text by remember { mutableStateOf(color.toHexText()) }
    var focused by remember { mutableStateOf(false) }
    if (!focused) text = color.toHexText()
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = text,
        onValueChange = { raw ->
            val cleaned = raw.trim().removePrefix("#")
            text = "#${cleaned.take(6).uppercase()}"
            if (cleaned.matches(Regex("[0-9a-fA-F]{6}"))) {
                onColor(Color("#$cleaned".toColorInt()))
            }
        },
        textStyle = MaterialTheme.typography.bodyLarge.merge(
            TextStyle(textAlign = TextAlign.Center, color = colors.onSurface),
        ),
        cursorBrush = Brush.verticalGradient(listOf(colors.primary, colors.primary)),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerHigh, RoundedCornerShape(12.dp))
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .onFocusChanged { focused = it.isFocused },
    )
}

private fun Color.toHexText(): String = "#%06X".format(toArgb() and 0xFFFFFF)

@Composable
fun FontPickerRow(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lang = LocalUiSettings.current.language
    val scope = rememberCoroutineScope()
    val version by FontRegistry.version.collectAsState()
    var customFonts by remember(version) { mutableStateOf(FontRegistry.customFonts(context)) }
    var importError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val err = withContext(Dispatchers.IO) { FontRegistry.import(context, uri) }
                importError = err
                customFonts = withContext(Dispatchers.IO) { FontRegistry.customFonts(context) }
                if (err == null) {
                    customFonts.lastOrNull()?.let { onSelect(it.name) }
                }
            }
        }
    }

    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(tr("Удалить шрифт?", "Delete font?")) },
            text = { Text(tr("Удалить импортированный шрифт «${file.nameWithoutExtension}»?", "Delete imported font \"${file.nameWithoutExtension}\"?")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        if (selected == file.name) onSelect(FontRegistry.SYSTEM_ID)
                        scope.launch {
                            customFonts = withContext(Dispatchers.IO) {
                                FontRegistry.delete(context, file.name)
                                FontRegistry.customFonts(context)
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(tr("Удалить", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(tr("Отмена", "Cancel")) }
            },
        )
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Шрифт приложения", "App Font"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = FontRegistry.displayName(selected, lang),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FontRegistry.BUILT_IN.forEach { builtIn ->
                FontTile(
                    family = builtIn.family,
                    label = builtIn.label(lang),
                    selected = selected == builtIn.id,
                    onClick = {
                        importError = null
                        onSelect(builtIn.id)
                    },
                )
            }
            if (customFonts.isNotEmpty()) SwatchDivider()
            customFonts.forEach { file ->
                key(file.name) {
                    val family = remember(file, version) {
                        runCatching { FontFamily(Font(file)) }.getOrNull()
                    }
                    FontTile(
                        family = family,
                        label = file.nameWithoutExtension,
                        selected = selected == file.name,
                        onClick = {
                            importError = null
                            onSelect(file.name)
                        },
                        onLongClick = { pendingDelete = file },
                    )
                }
            }
            AddFontButton(onClick = {
                picker.launch(
                    arrayOf(
                        "font/ttf",
                        "font/otf",
                        "font/sfnt",
                        "application/x-font-ttf",
                        "application/x-font-otf",
                        "application/vnd.ms-opentype",
                        "application/octet-stream",
                    ),
                )
            })
        }
        if (importError != null) {
            Text(
                text = importError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        } else {
            Text(
                text = tr(
                    "Нажми «+», чтобы загрузить свой .ttf / .otf шрифт (долгое нажатие — удалить)",
                    "Tap '+' to import a custom .ttf / .otf font (long press to delete)",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun FontTile(
    family: FontFamily?,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    SquareIconButton(
        label = label,
        selected = selected,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Text(
            text = "Aa",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = family,
        )
    }
}

@Composable
private fun AddFontButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val poke = rememberHapticPoke()
    var taps by remember { mutableIntStateOf(0) }
    val resting = colors.secondaryContainer
    val container by animateColorAsState(
        targetValue = if (pressed) lerp(resting, colors.onSurface, 0.1f) else resting,
        animationSpec = motion.defaultEffectsSpec(),
        label = "add font container",
    )
    Surface(
        onClick = {
            poke()
            taps++
            onClick()
        },
        interactionSource = interactionSource,
        shape = CircleShape,
        color = container,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier
            .size(width = 36.dp, height = 48.dp)
            .pressBounce(pressed, taps),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, contentDescription = tr("Импортировать шрифт", "Import font"), modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun WallpaperPickerRow(
    selected: PresetWallpaper,
    onSelect: (PresetWallpaper) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lang = LocalUiSettings.current.language
    val scope = rememberCoroutineScope()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val err = withContext(Dispatchers.IO) { WallpaperRegistry.set(context, uri) }
                errorMsg = err
                if (err == null) {
                    onSelect(PresetWallpaper.CUSTOM_FILE)
                    WallpaperPalette.refresh(context)
                }
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tr("Обои и фон", "Wallpaper & Backdrop"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(selected.label(lang), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { imagePicker.launch("image/*") },
                shape = RoundedCornerShape(16.dp),
                color = if (selected == PresetWallpaper.CUSTOM_FILE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (selected == PresetWallpaper.CUSTOM_FILE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(tr("Фото / GIF из галереи", "Gallery Photo / GIF"), style = MaterialTheme.typography.labelLarge)
                }
            }

            PresetWallpaper.entries.filter { it != PresetWallpaper.CUSTOM_FILE }.forEach { preset ->
                val isSel = selected == preset
                Surface(
                    onClick = {
                        onSelect(preset)
                        WallpaperPalette.refresh(context)
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = preset.label(lang),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }
        errorMsg?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
        }
    }
}
