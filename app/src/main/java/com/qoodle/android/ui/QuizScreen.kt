package com.qoodle.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
fun QuizScreen(vm: MoodleViewModel, nav: NavController, courseId: Long, quizId: Long) {
    var quiz by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var attempts by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var best by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true; error = null
            try {
                val resp = vm.api.quizzes(courseId)
                quiz = resp.optJSONArray("quizzes").orEmptyObjects().firstOrNull { it.longOrNull("id") == quizId }
                attempts = try { vm.api.quizUserAttempts(quizId, vm.me).optJSONArray("attempts").orEmptyObjects() } catch (e: Exception) { emptyList() }
                best = try { vm.api.quizUserBestGrade(quizId, vm.me) } catch (e: Exception) { null }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }
    LaunchedEffect(quizId) { load() }

    val name = quiz?.optString("name", "Квиз") ?: "Квиз"

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text(name, maxLines = 1) }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        quiz?.let { q ->
                            Text(HtmlText.htmlToText(q.optString("intro", "")))
                            Spacer(Modifier.height(8.dp))
                            Text("Вопросов: ${q.intOr("questions", 0)} · Макс. балл: ${GradeEngine.fmtG(q.doubleOrNull("grade") ?: 0.0)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val t = q.longOrNull("timeopen") ?: 0; val c = q.longOrNull("timeclose") ?: 0
                            if (t > 0 || c > 0) Text("Открыт: ${if (t > 0) java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("ru")).format(java.util.Date(t * 1000)) else "—"} · Закрыт: ${if (c > 0) java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("ru")).format(java.util.Date(c * 1000)) else "—"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        best?.let { b -> if (b.optBoolean("hasgrade", false)) Text("Лучший балл: ${GradeEngine.fmtG(b.doubleOrNull("grade") ?: 0.0)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }

            item { Text("Попытки (${attempts.size})", style = MaterialTheme.typography.titleMedium) }
            items(attempts) { a ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Попытка №${a.intOr("attempt", 0)} · ${a.optString("state", "")}", style = MaterialTheme.typography.titleSmall)
                        Text("Балл: ${a.optString("sumgrades", "-")} · ${a.optString("grade", "")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                Button(onClick = {
                    // Native attempt flow is server-dependent; fall back to full Moodle web attempt UI.
                    quiz?.optStrOrNull("url")?.let { nav.navigate(Routes.webview(it, name)) }
                }, modifier = Modifier.fillMaxWidth()) { Text("Пройти / открыть квиз в Moodle") }
            }
            item {
                OutlinedButton(onClick = {
                    // Start attempt via webservice, then open review in web.
                    scope.launch {
                        try {
                            vm.api.quizStartAttempt(quizId)
                            quiz?.optStrOrNull("url")?.let { nav.navigate(Routes.webview(it, name)) }
                        } catch (e: Exception) { error = e.message }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Начать попытку (webservice)") }
            }
        }
    }
}
