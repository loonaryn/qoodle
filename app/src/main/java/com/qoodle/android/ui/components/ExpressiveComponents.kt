package com.qoodle.android.ui.components

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.MutableCubic
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.withSurfaceOpacity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val POKE_MILLIS = 15L
private const val PRESS_SCALE = 0.85f
private const val POP_VELOCITY = 5f
private const val COOKIE_SPIN_MILLIS = 12_000

private val CookieMorph = Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided)

/** Short 15ms crisp haptic poke. Navigation passes a lower base amplitude. */
@Composable
fun rememberHapticPoke(amplitude: Int = 255): () -> Unit =
    rememberHaptic(amplitude) { vibrator, intensity ->
        vibrator.vibrate(VibrationEffect.createOneShot(POKE_MILLIS, scaledAmplitude(amplitude, intensity)))
    }

/** Priority tap: short tick, pause, stronger tick. */
@Composable
fun rememberHapticPulse(): () -> Unit = rememberHaptic { vibrator, intensity ->
    vibrator.vibrate(
        VibrationEffect.createWaveform(
            longArrayOf(0, 22, 46, 48),
            intArrayOf(0, scaledAmplitude(170, intensity), 0, scaledAmplitude(255, intensity)),
            -1,
        ),
    )
}

fun previewHaptic(context: android.content.Context, intensity: Float, amplitude: Int = 255) {
    if (intensity <= 0.02f) return
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return
    runCatching {
        vibrator.vibrate(VibrationEffect.createOneShot(POKE_MILLIS, scaledAmplitude(amplitude, intensity)))
    }
}

private fun scaledAmplitude(base: Int, intensity: Float): Int {
    val resolved = if (base == VibrationEffect.DEFAULT_AMPLITUDE) 255 else base.coerceIn(1, 255)
    return (resolved * intensity.coerceIn(0f, 1f)).toInt().coerceIn(1, 255)
}

@Composable
private fun rememberHaptic(key: Any? = Unit, play: (Vibrator, Float) -> Unit): () -> Unit {
    val vibrator = LocalContext.current.getSystemService(Vibrator::class.java)
    val settings = LocalUiSettings.current
    val intensity = settings.hapticIntensity.coerceIn(0f, 1f)
    val enabled = settings.hapticFeedback && intensity > 0.02f
    val scope = rememberCoroutineScope()
    return remember(vibrator, enabled, intensity, key) {
        {
            if (enabled && vibrator?.hasVibrator() == true) {
                scope.launch(Dispatchers.Default) {
                    runCatching { play(vibrator, intensity) }
                }
            }
        }
    }
}

/** Press-bounce modifier: squash on press + spring pop with velocity on tap. */
@Composable
fun Modifier.pressBounce(pressed: Boolean, taps: Int): Modifier {
    val slow = LocalUiSettings.current.slowAnimations
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed, slow) {
        if (pressed) {
            scale.animateTo(
                targetValue = PRESS_SCALE,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = if (slow) 1500f else 3000f),
            )
        } else if (scale.value < 1f) {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 1f, stiffness = if (slow) 500f else 1000f),
            )
        }
    }
    LaunchedEffect(taps, slow) {
        if (taps == 0) return@LaunchedEffect
        scale.animateTo(
            targetValue = PRESS_SCALE,
            animationSpec = spring(dampingRatio = 0.75f, stiffness = if (slow) 1500f else 3000f),
        )
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.5f, stiffness = if (slow) 260f else 520f),
            initialVelocity = POP_VELOCITY,
        )
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * CookieBackdrop: morphs a Circle into the MD3 9-sided Cookie when [selected]
 * and rotates slowly while the icon on top stays upright.
 */
@Composable
fun CookieBackdrop(
    selected: Boolean,
    color: Color,
    animated: Boolean = LocalUiSettings.current.cookieAnimations,
) {
    val morph = CookieMorph
    val motion = MaterialTheme.motionScheme
    val progress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "cookie morph",
    )
    val shaped by remember { derivedStateOf { progress > 0.001f } }
    val restingAngle = remember { Random.nextFloat() * 360f }
    val spinAngle = remember { mutableFloatStateOf(restingAngle) }
    val spinning = animated && (selected || shaped)
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        val started = System.nanoTime()
        while (true) {
            delay(100)
            spinAngle.floatValue = ((System.nanoTime() - started) / 1_000_000f / COOKIE_SPIN_MILLIS * 360f) % 360f
        }
    }
    val path = remember { Path() }
    val cubic = remember { MutableCubic() }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = (if (spinning) spinAngle.floatValue else restingAngle) * progress }
            .drawBehind {
                if (progress < 0.001f) {
                    drawCircle(color)
                    return@drawBehind
                }
                path.rewind()
                var first = true
                morph.forEachCubic(progress, cubic) { c ->
                    if (first) {
                        path.moveTo(c.anchor0X, c.anchor0Y)
                        first = false
                    }
                    path.cubicTo(
                        c.control0X, c.control0Y,
                        c.control1X, c.control1Y,
                        c.anchor1X, c.anchor1Y,
                    )
                }
                path.close()
                withTransform({ scale(size.width, size.height, pivot = Offset.Zero) }) {
                    drawPath(path, color)
                }
            },
    )
}

/** Icon badge sitting on top of a spinning 9-sided MD3 Expressive cookie. */
@Composable
fun CookieIconBox(
    icon: ImageVector,
    selected: Boolean = true,
    containerColor: Color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
    sizeDp: Int = 44,
) {
    Box(modifier = Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        CookieBackdrop(selected = selected, color = containerColor)
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size((sizeDp * 0.5f).dp))
    }
}

/**
 * SettingsGroup: extra-large outer corners, extra-small inner corners,
 * 2dp gap between rows instead of dividers.
 */
@Composable
fun SettingsGroup(
    vararg rows: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    isVisible: (Int) -> Boolean = { true },
) {
    val outer = MaterialTheme.shapes.extraLarge
    val inner = MaterialTheme.shapes.extraSmall
    val motion = MaterialTheme.motionScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(outer),
    ) {
        rows.forEachIndexed { index, row ->
            val surface: @Composable () -> Unit = {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
                    shape = RoundedCornerShape(
                        topStart = if (index == 0) outer.topStart else inner.topStart,
                        topEnd = if (index == 0) outer.topEnd else inner.topEnd,
                        bottomStart = if (index == rows.lastIndex) outer.bottomStart else inner.bottomStart,
                        bottomEnd = if (index == rows.lastIndex) outer.bottomEnd else inner.bottomEnd,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    row()
                }
            }
            if (index == 0) {
                surface()
            } else {
                AnimatedVisibility(
                    visible = isVisible(index),
                    enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
                    exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec()),
                ) {
                    Column(Modifier.padding(top = 2.dp)) {
                        surface()
                    }
                }
            }
        }
    }
}

/**
 * Dynamic-list version of SettingsGroup: renders a list of items in one stacked
 * MD3 Expressive group with extraLarge outer corners, extraSmall inner corners, and 2dp seams.
 */
@Composable
fun <T> ExpressiveCardGroup(
    items: List<T>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
    itemContent: @Composable (index: Int, item: T) -> Unit,
) {
    if (items.isEmpty()) return
    val outer = MaterialTheme.shapes.extraLarge
    val inner = MaterialTheme.shapes.extraSmall
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(outer),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, item ->
            Surface(
                color = containerColor,
                shape = RoundedCornerShape(
                    topStart = if (index == 0) outer.topStart else inner.topStart,
                    topEnd = if (index == 0) outer.topEnd else inner.topEnd,
                    bottomStart = if (index == items.lastIndex) outer.bottomStart else inner.bottomStart,
                    bottomEnd = if (index == items.lastIndex) outer.bottomEnd else inner.bottomEnd,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                itemContent(index, item)
            }
        }
    }
}

/** Single row helper for LazyColumn items that are part of a grouped list (index of total). */
@Composable
fun ExpressiveGroupSurface(
    index: Int,
    total: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
    content: @Composable () -> Unit,
) {
    val outer = MaterialTheme.shapes.extraLarge
    val inner = MaterialTheme.shapes.extraSmall
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(
            topStart = if (index == 0) outer.topStart else inner.topStart,
            topEnd = if (index == 0) outer.topEnd else inner.topEnd,
            bottomStart = if (index >= total - 1) outer.bottomStart else inner.bottomStart,
            bottomEnd = if (index >= total - 1) outer.bottomEnd else inner.bottomEnd,
        ),
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

/** SquareIconButton (48dp rounded square with pressBounce and spring color swap). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SquareIconButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val poke = rememberHapticPoke()
    var taps by remember { mutableIntStateOf(0) }
    val resting = if (selected) colors.primary else colors.secondaryContainer
    val container by animateColorAsState(
        targetValue = if (pressed) lerp(resting, colors.onSurface, 0.1f) else resting,
        animationSpec = motion.defaultEffectsSpec(),
        label = "square icon btn container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSecondaryContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "square icon btn content",
    )
    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = container,
        contentColor = contentColor,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .pressBounce(pressed, taps)
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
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
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

/** ActionTile: 48dp square action button with pressBounce. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
) {
    SquareIconButton(
        label = label,
        selected = selected,
        onClick = onClick,
        enabled = enabled,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

/** ToggleRow: full-row clickable boolean setting with a 48dp bouncing SquareIconButton tile instead of a boring switch. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ToggleRow(
    title: String,
    supporting: String? = null,
    icon: ImageVector,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val poke = rememberHapticPoke()
    var taps by remember { mutableIntStateOf(0) }
    val resting = if (checked) colors.primary else colors.secondaryContainer
    val tileContainer by animateColorAsState(
        targetValue = if (pressed) lerp(resting, colors.onSurface, 0.1f) else resting,
        animationSpec = motion.defaultEffectsSpec(),
        label = "toggle tile container",
    )
    val tileContent by animateColorAsState(
        targetValue = if (checked) colors.onPrimary else colors.onSecondaryContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "toggle tile content",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onLongClick = onLongClick?.let { action ->
                    {
                        poke()
                        action()
                    }
                },
            ) {
                poke()
                taps++
                onChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            if (!supporting.isNullOrBlank()) {
                Text(text = supporting, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = tileContainer,
            contentColor = tileContent,
            modifier = Modifier
                .size(48.dp)
                .pressBounce(pressed, taps),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** InfoChip: pill status/action chip with optional icon or leading dot and pressBounce. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressiveInfoChip(
    value: String,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    container: Color = MaterialTheme.colorScheme.secondaryContainer.withSurfaceOpacity(),
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    onClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val poke = rememberHapticPoke()
    var taps by remember { mutableIntStateOf(0) }
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        modifier = Modifier
            .then(if (onClick != null) Modifier.pressBounce(pressed, taps) else Modifier)
            .clip(CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            poke()
                            taps++
                            onClick()
                        },
                    )
                } else Modifier,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leading != null) leading()
            else if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = value, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

/**
 * MD3 Expressive WavyProgressBar:
 * A travelling sine-wave progress indicator with a flat track and a gap between the wave and track.
 */
@Composable
fun WavyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
) {
    val wavelength = 16.dp
    val amplitude = 2.8.dp
    val stroke = 6.dp
    val motion = MaterialTheme.motionScheme
    val fill by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = motion.defaultSpatialSpec(),
        label = "wavy fill",
    )
    val phase = if (active) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "wave phase",
        ).value
    } else {
        0f
    }
    Canvas(modifier.height(28.dp)) {
        val widthPx = size.width
        val centerY = size.height / 2f
        val strokePx = stroke.toPx()
        val amplitudePx = amplitude.toPx()
        val wavelengthPx = wavelength.toPx()
        val phasePx = phase * wavelengthPx
        val end = widthPx * fill
        val fade = wavelengthPx * 0.54f
        val step = wavelengthPx / 10f
        val style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun ampAt(x: Float): Float {
            if (end <= 1f) return 0f
            val remain = end - x
            if (remain <= 0f) return 0f
            val t = (remain / fade).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            return amplitudePx * smooth
        }

        if (end > 1f) {
            val wave = Path()
            var x = 0f
            wave.moveTo(x, centerY + ampAt(x) * sin(2.0 * PI * (x + phasePx) / wavelengthPx).toFloat())
            while (x < end) {
                x = min(x + step, end)
                val y = centerY + ampAt(x) * sin(2.0 * PI * (x + phasePx) / wavelengthPx).toFloat()
                wave.lineTo(x, y)
            }
            drawPath(wave, color, style = style)
        }
        if (end < widthPx - 1f) {
            drawLine(
                color = trackColor,
                start = Offset(end, centerY),
                end = Offset(widthPx, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
