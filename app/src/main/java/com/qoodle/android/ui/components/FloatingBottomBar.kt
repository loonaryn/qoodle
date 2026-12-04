package com.qoodle.android.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.qoodle.android.data.AppLanguage
import com.qoodle.android.ui.Routes
import com.qoodle.android.ui.theme.LocalHasWallpaper
import com.qoodle.android.ui.theme.LocalSurfaceOpacity
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.tr
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val BarHeight = 60.dp
/** Half of the 1–255 haptic scale. Navigation only. */
private const val NAV_POKE_AMPLITUDE = 128

private val BarVerticalPadding = 12.dp
private val ItemHeight = 44.dp
val FloatingBottomBarReservedHeight = BarHeight + BarVerticalPadding * 2

interface PillDestination {
    val icon: ImageVector
    val filledIcon: ImageVector
    val labelRu: String
    val labelEn: String

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.EN) labelEn else labelRu
}

/** The 3 main tabs. */
enum class MainTab(
    val route: String,
    override val icon: ImageVector,
    override val filledIcon: ImageVector,
    override val labelRu: String,
    override val labelEn: String,
) : PillDestination {
    HOME(Routes.HOME, Icons.Outlined.Home, Icons.Filled.Home, "Главная", "Home"),
    COURSES(Routes.COURSES, Icons.Outlined.School, Icons.Filled.School, "Курсы", "Courses"),
    PROFILE(Routes.PROFILE, Icons.Outlined.Person, Icons.Filled.Person, "Профиль", "Profile"),
}

/** Settings categories that unfold in the right pill when the gear button is tapped. */
enum class SettingsCategory(
    override val icon: ImageVector,
    override val filledIcon: ImageVector,
    override val labelRu: String,
    override val labelEn: String,
) : PillDestination {
    APPEARANCE(Icons.Outlined.Palette, Icons.Filled.Palette, "Вид", "Appearance"),
    WALLPAPER(Icons.Outlined.Image, Icons.Filled.Image, "Обои", "Wallpaper"),
    SYSTEM(Icons.Outlined.Tune, Icons.Filled.Tune, "Оценки и ИИ", "Grades & AI"),
    ABOUT(Icons.Outlined.Info, Icons.Filled.Info, "Инфо", "About"),
}

/** Contents shrink/grow with a spring while the container follows their size. */
private fun AnimatedContentTransitionScope<Boolean>.morph(motion: MotionScheme): ContentTransform =
    (fadeIn(motion.defaultEffectsSpec()))
        .togetherWith(fadeOut(motion.fastEffectsSpec()))
        .using(SizeTransform(clip = false) { _, _ -> motion.defaultSpatialSpec() })

@Composable
fun ExpressiveFloatingBottomBar(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    settingsOpen: Boolean,
    onSettingsOpenChange: (Boolean) -> Unit,
    selectedCategory: SettingsCategory,
    onCategorySelected: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalUiSettings.current
    val motion = MaterialTheme.motionScheme
    val poke = rememberHapticPoke(NAV_POKE_AMPLITUDE)
    val barAlpha = if (settings.navigationBarBlur && LocalHasWallpaper.current && settings.navigationBarBlurIntensity < 0.995f) {
        settings.navigationBarBlurIntensity
    } else {
        1f
    }

    AnimatedContent(
        targetState = settings.classicNavigationBar,
        transitionSpec = {
            (fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()))
                .using(null)
        },
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier,
        label = "bar style",
    ) { classic ->
        if (classic) {
            BarSurface(floating = false, barAlpha = barAlpha, modifier = Modifier.fillMaxWidth()) {
                AnimatedContent(
                    targetState = settingsOpen,
                    transitionSpec = {
                        val direction = if (targetState) 1 else -1
                        (slideInHorizontally(motion.defaultSpatialSpec()) { it * direction } +
                            fadeIn(motion.defaultEffectsSpec()))
                            .togetherWith(
                                slideOutHorizontally(motion.defaultSpatialSpec()) { -it * direction } +
                                    fadeOut(motion.defaultEffectsSpec()),
                            )
                            .using(null)
                    },
                    label = "classic tabs <-> categories",
                ) { open ->
                    NavigationBar(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        tonalElevation = 0.dp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        if (open) {
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    poke()
                                    onSettingsOpenChange(false)
                                },
                                icon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                                label = { Text(tr("Назад", "Back"), maxLines = 1) },
                                alwaysShowLabel = false,
                            )
                            SettingsCategory.entries.forEach { cat ->
                                val sel = cat == selectedCategory
                                NavigationBarItem(
                                    selected = sel,
                                    onClick = {
                                        poke()
                                        onCategorySelected(cat)
                                    },
                                    icon = { Icon(if (sel) cat.filledIcon else cat.icon, contentDescription = null) },
                                    label = {
                                        Text(
                                            cat.label(settings.language),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    },
                                    alwaysShowLabel = false,
                                )
                            }
                        } else {
                            MainTab.entries.forEach { tab ->
                                val sel = tab == selectedTab
                                NavigationBarItem(
                                    selected = sel,
                                    onClick = {
                                        poke()
                                        onTabSelected(tab)
                                    },
                                    icon = { Icon(if (sel) tab.filledIcon else tab.icon, contentDescription = null) },
                                    label = {
                                        Text(
                                            tab.label(settings.language),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    },
                                    alwaysShowLabel = false,
                                )
                            }
                            NavigationBarItem(
                                selected = false,
                                onClick = {
                                    poke()
                                    onSettingsOpenChange(true)
                                },
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                label = { Text(tr("Настройки", "Settings"), maxLines = 1) },
                                alwaysShowLabel = false,
                            )
                        }
                    }
                }
            }
        } else {
            FloatingMainBar(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
                settingsOpen = settingsOpen,
                onSettingsOpenChange = onSettingsOpenChange,
                selectedCategory = selectedCategory,
                onCategorySelected = onCategorySelected,
                barAlpha = barAlpha,
            )
        }
    }
}

@Composable
private fun FloatingMainBar(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    settingsOpen: Boolean,
    onSettingsOpenChange: (Boolean) -> Unit,
    selectedCategory: SettingsCategory,
    onCategorySelected: (SettingsCategory) -> Unit,
    barAlpha: Float,
) {
    val motion = MaterialTheme.motionScheme
    val poke = rememberHapticPoke(NAV_POKE_AMPLITUDE)
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val sideMargin = 16.dp
        val activeCount = if (settingsOpen) SettingsCategory.entries.size else MainTab.entries.size
        // Exact available budget for the active pill's expanding label so it NEVER overflows or overlaps icons!
        val labelBudget = (maxWidth - sideMargin * 2 - BarHeight - 10.dp -
            (BarHeight - ItemHeight) - ItemHeight * activeCount - 4.dp * (activeCount - 1)).coerceAtLeast(36.dp)

        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = sideMargin, vertical = BarVerticalPadding)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            event.changes.forEach { it.consume() }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left floating pill: morphs between the 4 main tabs and the round Back button
            BarSurface(floating = true, barAlpha = barAlpha) {
                AnimatedContent(
                    targetState = settingsOpen,
                    transitionSpec = { morph(motion) },
                    contentAlignment = Alignment.Center,
                    label = "tabs <-> back",
                ) { open ->
                    if (open) {
                        RoundBarButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Назад", "Back"),
                            onClick = {
                                poke()
                                onSettingsOpenChange(false)
                            },
                        )
                    } else {
                        PillItems(
                            items = MainTab.entries,
                            selected = selectedTab,
                            onSelect = {
                                poke()
                                onTabSelected(it)
                            },
                            labelBudget = labelBudget,
                        )
                    }
                }
            }

            // Right floating pill: morphs between the spinning round Gear button and the Settings Categories pill
            BarSurface(floating = true, barAlpha = barAlpha) {
                AnimatedContent(
                    targetState = settingsOpen,
                    transitionSpec = { morph(motion) },
                    contentAlignment = Alignment.Center,
                    label = "settings <-> categories",
                ) { open ->
                    if (open) {
                        PillItems(
                            items = SettingsCategory.entries,
                            selected = selectedCategory,
                            onSelect = {
                                poke()
                                onCategorySelected(it)
                            },
                            labelBudget = labelBudget,
                        )
                    } else {
                        val rotation by transition.animateFloat(label = "gear rotation") { state ->
                            if (state == EnterExitState.Visible) 0f else 120f
                        }
                        RoundBarButton(
                            icon = Icons.Filled.Settings,
                            contentDescription = tr("Настройки", "Settings"),
                            onClick = {
                                poke()
                                onSettingsOpenChange(true)
                            },
                            iconModifier = Modifier.graphicsLayer { rotationZ = rotation },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BarSurface(
    floating: Boolean,
    barAlpha: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val barShape = if (floating) CircleShape else RectangleShape
    val colors = MaterialTheme.colorScheme
    val opaque = barAlpha >= 0.995f
    Surface(
        shape = barShape,
        color = if (opaque) colors.surfaceContainerHigh else colors.surfaceContainerHigh.copy(alpha = barAlpha),
        contentColor = colors.onSurface,
        tonalElevation = if (opaque) 0.dp else 3.dp,
        shadowElevation = if (floating && !opaque) 5.dp else 0.dp,
        modifier = modifier,
        content = content,
    )
}

@Composable
private fun RoundBarButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var taps by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier
            .activateOnContact(onClick)
            .pressBounce(pressed, taps)
            .size(BarHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = { taps++ },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = iconModifier.requiredSize(24.dp),
        )
    }
}

/** Switch as soon as the finger touches, even if the press animation cancels the click. */
@Composable
private fun Modifier.activateOnContact(onContact: () -> Unit): Modifier {
    val current by rememberUpdatedState(onContact)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            current()
        }
    }
}

@Composable
private fun <T : PillDestination> PillItems(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelBudget: Dp = Dp.Infinity,
) {
    val motion = MaterialTheme.motionScheme
    val lang = LocalUiSettings.current.language
    val reveals = items.map { item ->
        animateFloatAsState(
            targetValue = if (item == selected) 1f else 0f,
            animationSpec = motion.defaultSpatialSpec(),
            label = "tab label reveal",
        ).value.coerceIn(0f, 1f)
    }
    Row(
        modifier = Modifier
            .padding((BarHeight - ItemHeight) / 2)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            key(item) {
                PillItem(
                    icon = item.icon,
                    filledIcon = item.filledIcon,
                    label = item.label(lang),
                    selected = item == selected,
                    labelReveal = reveals[index],
                    labelShare = reveals[index] / reveals.sum().coerceAtLeast(1f),
                    labelMaxWidth = labelBudget,
                    onClick = { onSelect(item) },
                )
            }
        }
    }
}

@Composable
private fun PillItem(
    icon: ImageVector,
    filledIcon: ImageVector,
    label: String,
    selected: Boolean,
    labelReveal: Float,
    labelShare: Float,
    labelMaxWidth: Dp,
    onClick: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    // Indicator: fades in with the effects spring and grows from the centre with the spatial spring.
    val selection = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.defaultEffectsSpec(),
        label = "item selection",
    )
    val indicatorGrow = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "item indicator grow",
    )
    val indicatorColor = colors.secondaryContainer
    val content by animateColorAsState(
        targetValue = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
        animationSpec = motion.defaultEffectsSpec(),
        label = "item content",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var taps by remember { mutableIntStateOf(0) }

    // Icon "pop": springs in from small + tilted whenever the tab becomes selected.
    val iconScale = remember { Animatable(1f) }
    val iconTilt = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (!selected) {
            iconScale.snapTo(1f)
            iconTilt.snapTo(0f)
            return@LaunchedEffect
        }
        launch {
            iconScale.snapTo(0.55f)
            iconScale.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 380f))
        }
        launch {
            iconTilt.snapTo(-24f)
            iconTilt.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 320f))
        }
    }

    Row(
        modifier = Modifier
            .activateOnContact(onClick)
            .height(ItemHeight)
            .pressBounce(pressed, taps)
            .clip(CircleShape)
            .drawBehind {
                val alpha = selection.value.coerceIn(0f, 1f)
                if (alpha > 0.001f) {
                    val grow = (0.55f + 0.45f * indicatorGrow.value).coerceAtLeast(0f)
                    val w = size.width * grow
                    val h = size.height * grow
                    drawRoundRect(
                        color = indicatorColor.copy(alpha = alpha),
                        topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f),
                    )
                }
            }
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = { taps++ },
            )
            .padding(horizontal = (ItemHeight - 24.dp) / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) filledIcon else icon,
            contentDescription = if (selected) null else label,
            tint = content,
            modifier = Modifier
                .graphicsLayer {
                    val resting = !selected
                    val scale = if (resting) 1f else iconScale.value
                    scaleX = scale
                    scaleY = scale
                    rotationZ = if (resting) 0f else iconTilt.value
                }
                .requiredSize(24.dp),
        )
        Box(
            modifier = Modifier
                .graphicsLayer { alpha = labelReveal.coerceIn(0f, 1f) }
                .clipToBounds()
                .layout { measurable, _ ->
                    val limit = if (labelMaxWidth == Dp.Infinity) Constraints.Infinity
                    else labelMaxWidth.roundToPx().coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints(maxWidth = limit))
                    val width = (placeable.width * labelShare.coerceIn(0f, 1f))
                        .roundToInt()
                        .coerceIn(0, placeable.width)
                    layout(width, placeable.height) { placeable.place(0, 0) }
                },
        ) {
            Text(
                text = label,
                color = content,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp, end = 4.dp),
            )
        }
    }
}
