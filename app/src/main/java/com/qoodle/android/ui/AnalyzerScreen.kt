package com.qoodle.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.AppLanguage
import com.qoodle.android.data.Course
import com.qoodle.android.data.CourseReport
import com.qoodle.android.data.Estimation
import com.qoodle.android.data.GradeEngine
import com.qoodle.android.ui.components.ActionTile
import com.qoodle.android.ui.components.ExpressiveCardGroup
import com.qoodle.android.ui.components.SectionHeader
import com.qoodle.android.ui.components.SettingsGroup
import com.qoodle.android.ui.components.ToggleRow
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.ui.theme.withSurfaceOpacity
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyzerScreen(vm: MoodleViewModel, nav: NavController, courseId: Long) {
    var report by remember { mutableStateOf<CourseReport?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var useAi by remember { mutableStateOf(vm.analysisUseAi && vm.aiClient().enabled) }
    var target by remember { mutableStateOf(vm.currentTarget()) }
    val scope = rememberCoroutineScope()
    val lang = LocalUiSettings.current.language
    val course = vm.courses.value.firstOrNull { it.id == courseId }
        ?: Course(courseId, "Course $courseId", "", "", 0, "", null, false, 0, 0, 0, false, false, false, null, null, JSONObject())

    fun load(refresh: Boolean) {
        scope.launch {
            loading = true
            error = null
            try {
                report = vm.analyze(course, target.toDouble(), useAi, refresh)
            } catch (e: Exception) {
                error = e.message
            }
            loading = false
        }
    }
    LaunchedEffect(courseId) { load(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(tr("Анализ оценок", "Grade analysis"), maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ActionTile(icon = Icons.Filled.Refresh, label = tr("Обновить", "Refresh"), onClick = { load(true) })
                    Spacer(Modifier.width(8.dp))
                },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(course.name, style = MaterialTheme.typography.headlineSmall)
                report?.priorityLabel?.takeIf { it.isNotBlank() }?.let {
                    Text(localizePriority(it, lang), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            item {
                SettingsGroup(
                    {
                        Column(Modifier.padding(16.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tr("Цель к финалу", "Target"), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${GradeEngine.fmtG(target.toDouble())}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = target,
                                onValueChange = { target = GradeEngine.snapTarget(it) },
                                valueRange = 30f..100f,
                                onValueChangeFinished = {
                                    vm.setTarget(target)
                                    load(false)
                                },
                            )
                            FilledTonalButton(
                                onClick = { nav.navigate(Routes.syllabus(courseId)) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Текст силлабуса", "Syllabus text"))
                            }
                        }
                    },
                    {
                        ToggleRow(
                            title = tr("Разобрать силлабус через ИИ", "Parse syllabus with AI"),
                            supporting = if (!vm.aiClient().enabled) {
                                tr("ИИ выключен. Веса считаются локально.", "AI is off. Weights are computed locally.")
                            } else if (useAi) {
                                tr("ИИ только достаёт проценты из силлабуса", "AI only extracts percents from the syllabus")
                            } else {
                                tr("Локальный парсер", "Local parser")
                            },
                            icon = Icons.Filled.AutoAwesome,
                            checked = useAi && vm.aiClient().enabled,
                            onChange = {
                                useAi = it
                                vm.analysisUseAi = it
                                load(false)
                            },
                        )
                    },
                )
            }

            if (loading) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WavyProgressBar(progress = 0.75f, active = true, modifier = Modifier.fillMaxWidth())
                        Text(
                            if (useAi && vm.aiClient().enabled) tr("Считаю и спрашиваю ИИ…", "Calculating and asking AI…")
                            else tr("Считаю по журналу и силлабусу…", "Reading the gradebook and syllabus…"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            error?.let {
                item { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            report?.let { r ->
                val est = r.estimation
                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer.withSurfaceOpacity(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                tr("Если дальше сдавать так же", "If you keep scoring like this"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                String.format(java.util.Locale.US, "%.1f%%", est.projectedAtCurrentPace ?: 0.0),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WavyProgressBar(
                                    progress = ((est.projectedAtCurrentPace ?: est.earnedTotal) / 100.0).toFloat().coerceIn(0f, 1f),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    String.format(java.util.Locale.US, "%.1f%%", est.projectedAtCurrentPace ?: est.earnedTotal),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            StatLine(tr("Уже в кармане", "Already locked in"), "${pct(est.earnedTotal)}%")
                            est.currentWeightedStanding?.let {
                                StatLine(tr("Средний балл сданного", "Average of graded work"), pct(it) + "%")
                            }
                            StatLine(tr("Потолок при 100% за остальное", "Ceiling if the rest is 100%"), pct(est.maxPossibleOverall) + "%")
                            StatLine(
                                tr("Ещё нужно до цели", "Still needed for the target"),
                                "${pct(est.neededForTarget)}%",
                            )
                            Text(
                                r.weightsSource.ifBlank { tr("Локальный расчёт", "Local calculation") },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            aiStatusLine(r, useAi && vm.aiClient().enabled)?.let { (status, failed) ->
                                Text(
                                    status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }

                item { PlanBlock(est) }

                item {
                    SectionHeader(
                        title = tr("Состав", "Makeup"),
                        subtitle = tr("вес · сдано · средний · уже в курсе", "weight · graded · average · earned"),
                    )
                    Spacer(Modifier.height(6.dp))
                    ExpressiveCardGroup(items = est.categoryStats) { _, cs ->
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(side(cs.title, lang), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${pct(cs.weight)}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            val cnt = if (cs.totalCount > 0) "${cs.gradedCount}/${cs.totalCount}" else "${cs.gradedCount}"
                            val avg = cs.avgPercent?.let { pct(it) + "%" } ?: "—"
                            Text(
                                tr(
                                    "$cnt сдано · средний $avg · уже +${pct(cs.earnedWeight)}% курса",
                                    "$cnt graded · avg $avg · already +${pct(cs.earnedWeight)}% of the course",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = tr("51–90", "51–90"),
                        subtitle = tr("средний балл за несданное", "average still needed"),
                    )
                    Spacer(Modifier.height(6.dp))
                    val thEntries = listOf(51, 60, 70, 80, 90).mapNotNull { th -> est.thresholds[th]?.let { th to it } }
                    ExpressiveCardGroup(items = thEntries) { _, (th, desc) ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("$th%", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(desc, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                item {
                    SectionHeader(title = tr("Оценки (${r.items.count { it.graded }}/${r.items.size})", "Grades (${r.items.count { it.graded }}/${r.items.size})"))
                    Spacer(Modifier.height(6.dp))
                    ExpressiveCardGroup(items = r.items) { _, item ->
                        GradeRowContent(item)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanBlock(est: Estimation) {
    val table = est.scenarios.filter { !it.hypothetical && it.hwPct != null && it.finalPct != null }
    val notes = est.scenarios.filter { it !in table }
    val left = est.remainingCwNames.take(3).joinToString(", ")
    SectionHeader(
        title = tr("Как добрать ${GradeEngine.fmtG(est.target)}%", "How to reach ${GradeEngine.fmtG(est.target)}%"),
        subtitle = tr(
            "Слева — на сколько процентов сдать оставшиеся работы. Справа — минимум на финале, чтобы выйти на цель." +
                if (left.isBlank()) "" else " Осталось: $left",
            "Left: score on remaining coursework. Right: the final-exam minimum that still hits the target." +
                if (left.isBlank()) "" else " Left to do: $left",
        ),
    )
    Spacer(Modifier.height(6.dp))
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            notes.forEach { sc ->
                val line = listOfNotNull(sc.label, sc.detail).distinct().joinToString(" · ")
                if (line.isNotBlank()) {
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
            val shown = table.filter { it.feasible } + listOfNotNull(table.firstOrNull { !it.feasible })
            if (shown.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Работы", "Work"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(tr("Финал", "Final"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                shown.forEach { sc ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${sc.hwPct?.toInt() ?: 0}%", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (sc.feasible) sc.detail else "—",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (sc.feasible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun aiStatusLine(r: CourseReport, aiOn: Boolean): Pair<String, Boolean>? {
    if (!aiOn) return null
    r.aiNotes?.takeIf { it.isNotBlank() }?.let { return it to false }
    val model = r.aiModel ?: return tr("ИИ не ответил, веса локальные", "AI did not reply, weights are local") to true
    if (model.contains("(")) return null
    val text = when (model) {
        "no_key" -> tr("Нет API-ключа", "No API key")
        "off" -> tr("ИИ выключен", "AI is off")
        "empty" -> tr("Пустой ответ ИИ", "Empty AI reply")
        else -> model
    }
    return text to true
}

private fun localizePriority(tag: String, lang: AppLanguage): String {
    if (lang != AppLanguage.EN) return tag
    return tag.replace("ПРИОРИТЕТ", "PRIORITY")
}

private fun side(text: String, lang: AppLanguage): String {
    val parts = text.split(" / ")
    if (parts.size < 2) return text
    return if (lang == AppLanguage.EN) parts.last().trim() else parts.first().trim()
}

private fun pct(x: Double): String = String.format(java.util.Locale.US, "%.1f", x)

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
