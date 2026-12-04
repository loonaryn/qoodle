package com.qoodle.android.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.R
import com.qoodle.android.data.Accent
import com.qoodle.android.data.AiPingResult
import com.qoodle.android.data.cleanedAiKey
import com.qoodle.android.data.redactSecrets
import com.qoodle.android.data.AppLanguage
import com.qoodle.android.data.DimTone
import com.qoodle.android.data.GradeEngine
import com.qoodle.android.data.PresetWallpaper
import com.qoodle.android.data.ThemeMode
import com.qoodle.android.data.WallpaperRegistry
import com.qoodle.android.ui.components.AccentPickerRow
import com.qoodle.android.ui.components.CoursePersonalizationList
import com.qoodle.android.ui.components.FontPickerRow
import com.qoodle.android.ui.components.SectionHeader
import com.qoodle.android.ui.components.SettingsCategory
import com.qoodle.android.ui.components.SettingsGroup
import com.qoodle.android.ui.components.SquareIconButton
import com.qoodle.android.ui.components.previewHaptic
import com.qoodle.android.ui.components.ToggleRow
import com.qoodle.android.ui.components.WallpaperPickerRow
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

/**
 * Renders the selected SettingsCategory page when the bottom bar morphs into Settings mode.
 */
@Composable
fun SettingsCategoryContent(
    vm: MoodleViewModel,
    nav: NavController,
    category: SettingsCategory,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    when (category) {
        SettingsCategory.APPEARANCE -> AppearanceSettingsPage(vm, modifier, bottomPadding)
        SettingsCategory.WALLPAPER -> WallpaperSettingsPage(vm, modifier, bottomPadding)
        SettingsCategory.SYSTEM -> SystemAndAiSettingsPage(vm, nav, modifier, bottomPadding)
        SettingsCategory.ABOUT -> AboutSettingsPage(modifier, bottomPadding)
    }
}

@Composable
private fun AppearanceSettingsPage(
    vm: MoodleViewModel,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val ui by vm.uiSettings.collectAsState()
    val lang = ui.language

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 12.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Language + Theme Mode + Accent Palette
        item {
            SectionHeader(
                title = tr("Язык, тема и палитра", "Language, Theme & Palette"),
                subtitle = tr("Переключение языка, режима темы и цветовых акцентов", "Language switch, theme mode, and color accents"),
            )
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Язык интерфейса", "App Language"), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = ui.language.nativeName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SquareIconButton(
                                label = "Русский",
                                selected = ui.language == AppLanguage.RU,
                                onClick = { vm.updateUiSettings { it.copy(language = AppLanguage.RU) } },
                            ) {
                                Text("RU", style = MaterialTheme.typography.titleSmall)
                            }
                            SquareIconButton(
                                label = "English",
                                selected = ui.language == AppLanguage.EN,
                                onClick = { vm.updateUiSettings { it.copy(language = AppLanguage.EN) } },
                            ) {
                                Text("EN", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                },
                {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Режим темы", "Theme Mode"), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = ui.themeMode.label(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SquareIconButton(
                                label = ThemeMode.SYSTEM.label(lang),
                                selected = ui.themeMode == ThemeMode.SYSTEM,
                                onClick = { vm.updateUiSettings { it.copy(themeMode = ThemeMode.SYSTEM) } },
                            ) { Icon(Icons.Filled.BrightnessAuto, contentDescription = null) }

                            SquareIconButton(
                                label = ThemeMode.LIGHT.label(lang),
                                selected = ui.themeMode == ThemeMode.LIGHT,
                                onClick = { vm.updateUiSettings { it.copy(themeMode = ThemeMode.LIGHT) } },
                            ) { Icon(Icons.Filled.LightMode, contentDescription = null) }

                            SquareIconButton(
                                label = ThemeMode.DARK.label(lang),
                                selected = ui.themeMode == ThemeMode.DARK,
                                onClick = { vm.updateUiSettings { it.copy(themeMode = ThemeMode.DARK) } },
                            ) { Icon(Icons.Filled.DarkMode, contentDescription = null) }
                        }
                    }
                },
                {
                    AccentPickerRow(
                        selected = ui.accent,
                        onSelect = { acc -> vm.updateUiSettings { it.copy(accent = acc) } },
                        customColor = Color(ui.customAccent),
                        onPickCustom = { col ->
                            vm.updateUiSettings {
                                it.copy(accent = Accent.CUSTOM, customAccent = col.toArgb())
                            }
                        },
                    )
                },
            )
        }

        // Custom Fonts & Typography
        item {
            SectionHeader(
                title = tr("Шрифты и типографика", "Fonts & Typography"),
                subtitle = tr("Встроенные шрифты + импорт своих .ttf и .otf файлов", "Built-in typefaces + custom .ttf and .otf import"),
            )
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    FontPickerRow(
                        selected = ui.fontId,
                        onSelect = { id -> vm.updateUiSettings { it.copy(fontId = id) } },
                    )
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Масштаб шрифта", "Font Scale"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.fontScale * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.fontScale,
                            valueRange = 0.85f..1.25f,
                            onValueChange = { s -> vm.updateUiSettings { it.copy(fontScale = s) } },
                        )
                    }
                },
            )
        }

        // Navigation & Motion
        item {
            SectionHeader(
                title = tr("Навигация и анимации", "Navigation & Animations"),
                subtitle = tr("Парящая капсула, скругление карточек, пружины и тактильный отклик", "Floating pill bar, card radius, springs, and haptic feedback"),
            )
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Скругление карточек", "Card Corner Radius"), style = MaterialTheme.typography.bodyLarge)
                            Text("${ui.cardRadiusDp} dp", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.cardRadiusDp.toFloat(),
                            valueRange = 12f..36f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(cardRadiusDp = v.toInt()) } },
                        )
                    }
                },
                {
                    ToggleRow(
                        title = tr("Классическая нижняя панель", "Classic Bottom Navigation Bar"),
                        supporting = if (ui.classicNavigationBar) tr("Обычная панель во всю ширину", "Full-width classic navigation bar")
                        else tr("Парящая капсула с морфингом категорий", "Floating pill with morphing categories"),
                        icon = Icons.Filled.Navigation,
                        checked = ui.classicNavigationBar,
                        onChange = { v -> vm.updateUiSettings { it.copy(classicNavigationBar = v) } },
                    )
                },
                {
                    ToggleRow(
                        title = tr("Матовое стекло нижней панели", "Frosted Glass Bottom Bar"),
                        supporting = tr("Прозрачная панель поверх обоев, без живого блюра", "Translucent bar over wallpapers, no live blur"),
                        icon = Icons.Filled.BlurOn,
                        checked = ui.navigationBarBlur,
                        onChange = { v -> vm.updateUiSettings { it.copy(navigationBarBlur = v) } },
                    )
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Плотность панели", "Bar opacity"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.navigationBarBlurIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.navigationBarBlurIntensity,
                            valueRange = 0.20f..1f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(navigationBarBlurIntensity = v.coerceIn(0.20f, 1f)) } },
                        )
                    }
                },
                {
                    ToggleRow(
                        title = tr("Вращение 9-гранной фигуры", "Spinning 9-Sided Cookie Badge"),
                        supporting = tr("Анимация иконок приоритетных курсов", "Animated badge backdrop on priority courses"),
                        icon = Icons.Filled.Cookie,
                        checked = ui.cookieAnimations,
                        onChange = { v -> vm.updateUiSettings { it.copy(cookieAnimations = v) } },
                    )
                },
                {
                    ToggleRow(
                        title = tr("Замедленные пружины", "Slow Spring Animations"),
                        supporting = tr("Плавные растянутые анимации переходов", "Halve spring stiffness across the app"),
                        icon = Icons.Filled.Animation,
                        checked = ui.slowAnimations,
                        onChange = { v -> vm.updateUiSettings { it.copy(slowAnimations = v) } },
                    )
                },
                {
                    ToggleRow(
                        title = tr("Тактильный отклик", "Haptic Feedback"),
                        supporting = tr("Короткий импульс при нажатии", "Short pulse on tap"),
                        icon = Icons.Filled.Vibration,
                        checked = ui.hapticFeedback,
                        onChange = { v -> vm.updateUiSettings { it.copy(hapticFeedback = v) } },
                    )
                },
                {
                    val context = LocalContext.current
                    val latestIntensity = remember { floatArrayOf(ui.hapticIntensity) }
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Интенсивность вибрации", "Haptic intensity"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.hapticIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.hapticIntensity,
                            valueRange = 0f..1f,
                            onValueChange = { v ->
                                val next = v.coerceIn(0f, 1f)
                                latestIntensity[0] = next
                                vm.updateUiSettings { it.copy(hapticIntensity = next) }
                            },
                            onValueChangeFinished = { previewHaptic(context, latestIntensity[0]) },
                        )
                    }
                },
                isVisible = { idx ->
                    when (idx) {
                        3 -> ui.navigationBarBlur
                        7 -> ui.hapticFeedback
                        else -> true
                    }
                },
            )
        }
    }
}

@Composable
private fun WallpaperSettingsPage(
    vm: MoodleViewModel,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val ui by vm.uiSettings.collectAsState()
    val lang = ui.language
    val context = LocalContext.current
    val hasWp = ui.presetWallpaper != PresetWallpaper.NONE

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 12.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SectionHeader(
                title = tr("Обои, размытие и прозрачность", "Wallpapers, Blur & Opacity"),
                subtitle = tr("Фото или GIF из галереи, встроенные пресеты, размытие и прозрачность карточек", "Gallery photo/GIF, built-in presets, blur, and card surface opacity"),
            )
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    WallpaperPickerRow(
                        selected = ui.presetWallpaper,
                        onSelect = { wp ->
                            if (wp == PresetWallpaper.NONE) WallpaperRegistry.delete(context)
                            vm.updateUiSettings { it.copy(presetWallpaper = wp) }
                        },
                    )
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Прозрачность карточек", "Card Surface Opacity"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.surfaceOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.surfaceOpacity,
                            valueRange = 0.35f..1.0f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(surfaceOpacity = v) } },
                        )
                    }
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Размытие обоев (Blur)", "Wallpaper Blur"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.wallpaperBlur * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.wallpaperBlur,
                            valueRange = 0f..1f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(wallpaperBlur = v) } },
                        )
                    }
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Затемнение обоев", "Wallpaper Dimming"), style = MaterialTheme.typography.bodyLarge)
                            Text("${(ui.wallpaperDim * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.wallpaperDim,
                            valueRange = 0f..0.90f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(wallpaperDim = v, wallpaperDimScreens = v) } },
                        )
                    }
                },
                {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Масштаб обоев (Zoom)", "Wallpaper Zoom"), style = MaterialTheme.typography.bodyLarge)
                            Text(String.format(java.util.Locale.US, "%.2fx", ui.wallpaperUserScale), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = ui.wallpaperUserScale,
                            valueRange = 0.7f..2.5f,
                            onValueChange = { v -> vm.updateUiSettings { it.copy(wallpaperUserScale = v) } },
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr("Тон:", "Tone:"), style = MaterialTheme.typography.bodyMedium)
                            DimTone.entries.forEach { tone ->
                                FilterChip(
                                    selected = ui.wallpaperDimTone == tone,
                                    onClick = { vm.updateUiSettings { it.copy(wallpaperDimTone = tone) } },
                                    label = { Text(tone.label(lang)) },
                                )
                            }
                        }
                    }
                },
                {
                    ToggleRow(
                        title = tr("Чёрно-белые обои", "Grayscale Wallpaper"),
                        supporting = tr("Обесцветить картинку обоев, сохранив цвет интерфейса", "Desaturate wallpaper image while keeping UI accent colors"),
                        icon = Icons.Filled.Contrast,
                        checked = ui.wallpaperGrayscale,
                        onChange = { v -> vm.updateUiSettings { it.copy(wallpaperGrayscale = v) } },
                    )
                },
                isVisible = { idx -> idx == 0 || hasWp },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SystemAndAiSettingsPage(
    vm: MoodleViewModel,
    nav: NavController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    var provider by remember { mutableStateOf(vm.session.aiProvider.ifBlank { "off" }) }
    var key by remember { mutableStateOf(cleanedAiKey(vm.session.aiProvider, vm.session.aiKey)) }
    var model by remember { mutableStateOf(vm.session.aiModel.replace(Regex("[\\r\\n\\t]"), "").trim()) }
    var url by remember { mutableStateOf(vm.session.aiUrl) }
    var pinging by remember { mutableStateOf(false) }
    var pingResult by remember { mutableStateOf<AiPingResult?>(null) }
    var savedNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val savedTarget by vm.target.collectAsState()
    var target by remember(savedTarget) { mutableStateOf(savedTarget) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 12.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SectionHeader(
                title = tr("Калькулятор оценок и ИИ", "Grade Calculator & AI"),
                subtitle = tr(
                    "По умолчанию ИИ выключен. Проценты считаются на телефоне: силлабус, потом журнал Moodle, потом шаблон. ИИ только достаёт веса из силлабуса, если его включить и проверить ключ.",
                    "AI is off by default. Percents are computed on the phone: syllabus, then the Moodle gradebook, then a template. AI only extracts syllabus weights after you turn it on and the key checks out.",
                ),
            )
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    Column(Modifier.padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("Цель по курсу (--target)", "Course Target (--target)"), style = MaterialTheme.typography.bodyLarge)
                            Text("${GradeEngine.fmtG(target.toDouble())}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = target,
                            onValueChange = { target = GradeEngine.snapTarget(it) },
                            valueRange = 30f..100f,
                            onValueChangeFinished = { vm.setTarget(target) },
                        )
                    }
                },
                {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Провайдер ИИ", "AI Provider"), style = MaterialTheme.typography.bodyLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("gemini", "openrouter", "openai", "ollama", "custom", "off").forEach { p ->
                                FilterChip(
                                    selected = provider == p,
                                    onClick = {
                                        provider = p
                                        pingResult = null
                                        savedNote = null
                                    },
                                    label = { Text(p, maxLines = 1, softWrap = false) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it.replace(Regex("[\\r\\n]"), "") },
                            label = { Text(tr("Модель", "Model")) },
                            placeholder = { Text(aiModelHint(provider)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = key,
                            onValueChange = { key = cleanedAiKey(provider, it) },
                            label = { Text("API Key") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it.replace(Regex("[\\r\\n\\s]"), "") },
                            label = { Text(aiUrlLabel(provider)) },
                            placeholder = { Text(aiUrlHint(provider)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val savedLabel = tr("Сохранено", "Saved")
                        Button(
                            onClick = {
                                val cleaned = cleanedAiKey(provider, key)
                                key = cleaned
                                vm.saveAi(provider, cleaned, model, url)
                                savedNote = savedLabel
                                pingResult = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(tr("Сохранить настройки ИИ", "Save AI Settings"))
                        }
                        OutlinedButton(
                            onClick = {
                                val cleaned = cleanedAiKey(provider, key)
                                key = cleaned
                                vm.saveAi(provider, cleaned, model, url)
                                savedNote = savedLabel
                                pinging = true
                                pingResult = null
                                scope.launch {
                                    pingResult = vm.pingAi()
                                    pinging = false
                                }
                            },
                            enabled = !pinging,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (pinging) tr("Проверяю…", "Checking…") else tr("Проверить ИИ", "Ping AI"))
                        }
                        savedNote?.let {
                            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        pingResult?.let { result ->
                            Text(
                                pingStatusText(result),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (result.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        val spendTick by vm.aiSpendTick.collectAsState()
                        Text(
                            aiSpendText(vm, spendTick),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        }

        item {
            SectionHeader(
                title = tr("Персонализация курсов", "Course Personalization"),
                subtitle = tr(
                    "Выберите приоритетные (★) и скрытые (👁) курсы для главной страницы и фильтров",
                    "Choose priority (★) and hidden (👁) courses for Home and filters",
                ),
            )
            Spacer(Modifier.height(6.dp))
            CoursePersonalizationList(vm = vm)
        }

        item {
            SectionHeader(title = tr("Аккаунт Qoodle", "Qoodle Account"))
            Spacer(Modifier.height(6.dp))
            SettingsGroup(
                {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${tr("Сайт", "Site")}: ${vm.session.site ?: ""}", style = MaterialTheme.typography.bodyMedium)
                        Text("${tr("Пользователь", "User")}: ${vm.session.fullname ?: ""} (id: ${vm.me})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(
                            onClick = {
                                vm.logout()
                                nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Выйти из аккаунта", "Sign Out"))
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun pingStatusText(result: AiPingResult): String {
    if (result.ok) {
        val who = result.label?.substringBefore(" (") ?: tr("ИИ", "AI")
        return tr("Работает", "Works") + " · ${result.latencyMs} ms · $who"
    }
    val why = when {
        result.detail == "off" -> tr("ИИ выключен", "AI is off")
        result.detail == "no_key" -> tr("Нет API-ключа", "No API key")
        result.detail == "no_url" -> tr("Для custom нужен базовый URL", "Custom needs a base URL")
        result.detail == "no_model" -> tr("Для custom нужна модель", "Custom needs a model")
        result.detail == "empty" -> tr("Пустой ответ", "Empty reply")
        result.detail == "unknown_key" -> tr(
            "OpenRouter не знает этот ключ: он удалён, просрочен или вставлен не целиком. Создай новый на openrouter.ai/keys и вставь один раз",
            "OpenRouter does not recognize this key: deleted, expired, or incomplete. Create a new one at openrouter.ai/keys and paste it once",
        )
        result.detail == "not_or_key" -> tr(
            "Это не ключ OpenRouter. Нужен ключ вида sk-or-v1-… с сайта openrouter.ai",
            "This is not an OpenRouter key. It must look like sk-or-v1-… from openrouter.ai",
        )
        result.detail.startsWith("bad_or_key:") -> tr(
            "Ключ обрезан или склеен. Нужно ровно 73 символа: sk-or-v1- и 64 hex. Сейчас ${result.detail.substringAfter(':')}",
            "Key is cut or glued together. It must be exactly 73 characters: sk-or-v1- plus 64 hex. Now ${result.detail.substringAfter(':')}",
        )
        else -> redactSecrets(result.detail)
    }
    val time = if (result.latencyMs > 0) " · ${result.latencyMs} ms" else ""
    return tr("Не отвечает", "Not responding") + ": $why$time"
}

private fun aiModelHint(provider: String): String = when (provider) {
    "gemini" -> "gemini-2.5-flash-lite"
    "openrouter" -> "google/gemini-2.5-flash-lite"
    "openai" -> "gpt-4o-mini"
    "ollama" -> "llama3.2"
    "custom" -> "model-id"
    else -> ""
}

@Composable
private fun aiUrlLabel(provider: String): String = when (provider) {
    "custom" -> tr("Базовый URL", "Base URL")
    "ollama" -> tr("URL Ollama", "Ollama URL")
    else -> tr("Свой URL", "Custom URL")
}

private fun aiUrlHint(provider: String): String = when (provider) {
    "custom" -> "https://api.example.com/v1"
    "ollama" -> "http://127.0.0.1:11434"
    "openai" -> "https://api.openai.com/v1"
    "openrouter" -> "https://openrouter.ai/api/v1"
    else -> ""
}

@Composable
private fun aiSpendText(vm: MoodleViewModel, tick: Int): String {
    tick
    val key = vm.session.aiKeyUsageUsd
    val left = vm.session.aiKeyRemainingUsd
    val local = vm.session.aiLocalSpendUsd
    val n = vm.session.aiRequestCount
    val money = { v: Double -> String.format(java.util.Locale.US, "$%.4f", v) }
    return buildString {
        append(tr("Запросы из Qoodle", "Requests from Qoodle"))
        append(": $n")
        if (local > 0.0) append(" · ${money(local)}")
        if (key != null) {
            append("\n")
            append(tr("Ключ OpenRouter", "OpenRouter key"))
            append(": ${money(key)}")
            if (left != null) append(tr(" · осталось ${money(left)}", " · ${money(left)} left"))
        } else {
            append("\n")
            append(tr("Траты ключа появятся после «Проверить ИИ»", "Key spend appears after Ping AI"))
        }
    }
}

@Composable
private fun AboutSettingsPage(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    var helpOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = helpOpen) { helpOpen = false }
    if (helpOpen) {
        HelpSettingsPage(modifier, bottomPadding)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(92.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text("Qoodle", style = MaterialTheme.typography.displaySmall)
            Text(
                tr(
                    "Клиент Moodle в Material 3 Expressive",
                    "A Moodle client wrapped in Material 3 Expressive",
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            SettingsGroup(
                {
                    AboutLinkRow(
                        title = "Telegram",
                        value = "t.me/qubok",
                        icon = Icons.Filled.Send,
                        onClick = { context.openLink("https://t.me/qubok") },
                    )
                },
                {
                    AboutLinkRow(
                        title = "GitHub",
                        value = "github.com/loonaryn",
                        iconPainter = painterResource(R.drawable.ic_github),
                        onClick = { context.openLink("https://github.com/loonaryn") },
                    )
                },
                {
                    AboutLinkRow(
                        title = "Gmail",
                        value = "loo.narynuca@gmail.com",
                        icon = Icons.Filled.Email,
                        onClick = { context.openLink("mailto:loo.narynuca@gmail.com") },
                    )
                },
            )
        }
        item {
            Button(onClick = { helpOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Как считается оценка", "How grades are calculated"))
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    iconPainter: androidx.compose.ui.graphics.painter.Painter? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    icon != null -> Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                    iconPainter != null -> Icon(iconPainter, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

private fun android.content.Context.openLink(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

@Composable
private fun HelpSettingsPage(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 12.dp + bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        tr("Как считается оценка", "How the grade is calculated"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        tr(
                            "Это локальный порт скрипта moodle.py. ИИ оценку не считает.",
                            "This is a local port of moodle.py. AI does not calculate the grade.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    HelpBlock(tr("1. Откуда цифры", "1. Where the numbers come from"), tr(
            "Приложение читает журнал Moodle: какие работы есть, какие уже оценены и на сколько. Пароль после входа не хранится, только токен.",
            "The app reads the Moodle gradebook: which items exist, which are graded, and the scores. The password is not stored after login, only the token.",
        ))
                    HelpBlock(tr("2. Откуда веса", "2. Where the weights come from"), tr(
            "Вес — это сколько процентов курса даёт категория: домашки, квизы, мидтерм, финал и так далее. Берётся первое, что нашлось:\n" +
                "• если ИИ включён и в курсе есть силлабус — проценты достаёт модель;\n" +
                "• иначе локальный разбор текста силлабуса;\n" +
                "• иначе веса из самого журнала Moodle;\n" +
                "• иначе шаблон вуза, если силлабуса нет.\n" +
                "Источник написан под большой цифрой в анализе.",
            "A weight is that category's share of the course: homework, quizzes, midterm, final, and so on. The app uses the first source that works:\n" +
                "• if AI is on and a syllabus exists, the model extracts the percents;\n" +
                "• otherwise a local syllabus parser;\n" +
                "• otherwise the weights already in the Moodle gradebook;\n" +
                "• otherwise a school template, if no syllabus is uploaded.\n" +
                "The source is written under the big number in the analysis.",
        ))
                    HelpBlock(tr("3. Что значит большая цифра", "3. What the big number means"), tr(
            "Это не официальный итог Moodle. Это прогноз: если оставшиеся работы сдать с тем же средним баллом, что и уже сданные. «Уже в кармане» — проценты, которые не исчезнут, даже если всё остальное будет 0. «Потолок» — если всё несданное закрыть на 100%.",
            "It is not Moodle's official total. It is a projection: remaining work scored at the same average as work already graded. \"Already locked in\" is the percent that stays even if everything else is 0. \"Ceiling\" is the result if everything left is 100%.",
        ))
                    HelpBlock(tr("4. Таблица «как добрать цель»", "4. The \"how to reach the target\" table"), tr(
            "Слева — на сколько процентов сдать оставшиеся домашки и квизы. Справа — какой минимум нужен на финале, чтобы курс вышел на цель. Прочерк значит, что даже 100% на финале не хватает.",
            "Left: the score on remaining homework and quizzes. Right: the final-exam minimum that still hits the target. A dash means even 100% on the final is not enough.",
        ))
                    HelpBlock(tr("5. Разбивка и пороги", "5. Breakdown and thresholds"), tr(
            "«Из чего складывается оценка» — вес каждой категории и сколько из него уже сыграно. «Что нужно для 51 / 60 / 70 / 80 / 90» — какой средний балл нужен за всё несданное, чтобы итоговая дошла до этой отметки. 51 — обычный проходной, не буква в журнале.",
            "\"Where the grade comes from\" is each category's weight and how much of it has already been played. \"What it takes to reach 51 / 60 / 70 / 80 / 90\" is the average still needed on ungraded work to land on that course total. 51 is the usual pass line, not a letter in the gradebook.",
        ))
                    HelpBlock(tr("Telegram", "Telegram"), tr(
                        "Вопросы и баги: @qubok",
                        "Questions and bugs: @qubok",
                    ))
                    HelpBlock(tr("6. ИИ", "6. AI"), tr(
            "По умолчанию выключен. Он не придумывает оценку и не заменяет таблицу. Если включить, он только читает силлабус и возвращает веса. Ключ OpenRouter — это sk-or-v1- и ещё 64 символа, всего 73, с openrouter.ai/keys. Вставляй один раз. «User not found» значит, что OpenRouter такой ключ не знает: он удалён, просрочен или склеен из двух вставок. Старый ключ, который светился на экране, лучше выпустить заново.",
            "Off by default. It does not invent the grade and does not replace the table. When enabled, it only reads the syllabus and returns weights. An OpenRouter key is sk-or-v1- plus 64 characters, 73 in total, from openrouter.ai/keys. Paste it once. \"User not found\" means OpenRouter does not know that key: deleted, expired, or two pastes glued together. If an old key was visible on screen, create a new one. Spend for that key shows in Grades & AI after Ping AI.",
        ))
                }
            }
        }
    }
}

@Composable
private fun HelpBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MoodleViewModel, nav: NavController) {
    var category by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    val lang = vm.uiSettings.collectAsState().value.language

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("${tr("Настройки", "Settings")} · ${category.label(lang)}") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label(lang)) },
                    )
                }
            }
            SettingsCategoryContent(
                vm = vm,
                nav = nav,
                category = category,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
