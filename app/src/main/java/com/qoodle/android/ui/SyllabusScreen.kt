package com.qoodle.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.*
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyllabusScreen(vm: MoodleViewModel, nav: NavController, courseId: Long) {
    var result by remember { mutableStateOf<Syllabus.SyllabusResult?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showText by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val courseName = vm.courses.value.firstOrNull { it.id == courseId }?.name ?: "Курс"

    fun load(refresh: Boolean) {
        scope.launch {
            loading = true
            result = Syllabus.findAndReadSyllabus(vm.api, courseId, refresh, vm.cacheDir)
            loading = false
        }
    }
    LaunchedEffect(courseId) { load(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Силлабус · $courseName", maxLines = 1) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } },
                actions = { IconButton(onClick = { load(true) }) { Icon(Icons.Filled.Refresh, null) } }
            )
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            result?.let { r ->
                item { Text(if (r.found) "Источник: ${r.source}" else "Силлабус не найден", style = MaterialTheme.typography.bodyMedium) }

                if (r.found) {
                    val comps = GradeEngine.parseSyllabusWeightsHeuristic(r.text)
                    if (comps.isNotEmpty()) {
                        item { Text("Найденные проценты в Syllabus:", style = MaterialTheme.typography.titleSmall) }
                        for (c in comps) item { Text("• ${c.title}: ${GradeEngine.fmtG(c.weight)}%", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        item { Text("Текст силлабуса скачан, но таблица процентов нестандартная (используй Анализ с ИИ).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    // grading section preview
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Фрагмент Syllabus (Grading)", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(8.dp))
                                Text(GradeEngine.extractGradingSectionWindow(r.text).take(4000), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item {
                        TextButton(onClick = { showText = !showText }) { Text(if (showText) "Скрыть полный текст" else "Показать полный текст") }
                    }
                    if (showText) item { Text(r.text, style = MaterialTheme.typography.bodySmall) }
                }

                if (r.candidates.isNotEmpty()) {
                    item { Text("Кандидаты:", style = MaterialTheme.typography.titleSmall) }
                    for (c in r.candidates) item { Text("• ${c.modName} (${c.filename}) · score ${c.score}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
