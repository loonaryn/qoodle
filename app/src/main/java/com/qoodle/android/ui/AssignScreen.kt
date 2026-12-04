package com.qoodle.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
fun AssignScreen(vm: MoodleViewModel, nav: NavController, courseId: Long, assignId: Long) {
    var assign by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var status by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var submissionText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true; error = null
            try {
                val resp = vm.api.assignments(courseId)
                assign = resp.optJSONArray("courses").orEmptyObjects().flatMap { it.optJSONArray("assignments").orEmptyObjects() }
                    .firstOrNull { it.longOrNull("id") == assignId }
                status = try { vm.api.assignmentSubmissionStatus(assignId, vm.me) } catch (e: Exception) { null }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }
    LaunchedEffect(assignId) { load() }

    val name = assign?.optString("name", "Задание") ?: "Задание"
    val intro = HtmlText.htmlToText(assign?.optString("intro", "") ?: "")
    val duedate = assign?.longOrNull("duedate") ?: 0L
    val grade = assign?.doubleOrNull("grade")

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text(name, maxLines = 1) }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        if (duedate > 0) Text("Срок: " + java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("ru")).format(java.util.Date(duedate * 1000)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (grade != null) Text("Макс. балл: ${GradeEngine.fmtG(grade)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (intro.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(intro) }
                    }
                }
            }

            status?.let { s ->
                item {
                    val submission = s.optJSONObject("lastattempt")?.optJSONObject("submission")
                    val gradingStatus = s.optJSONObject("lastattempt")?.optString("gradingstatus", "")
                    val subStatus = submission?.optString("status", "")
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            val ss = (subStatus ?: "").ifBlank { "—" }
                            val gs = (gradingStatus ?: "").ifBlank { "—" }
                            Text("Статус сдачи: $ss · оценка: $gs", style = MaterialTheme.typography.bodyMedium)
                            s.optJSONObject("feedback")?.optJSONObject("grade")?.let { g ->
                                Text("Оценка: ${g.optString("grade", "")}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Сдать онлайн-текст", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = submissionText, onValueChange = { submissionText = it }, modifier = Modifier.fillMaxWidth().height(140.dp), placeholder = { Text("Текст ответа…") })
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            sending = true; message = null
                            scope.launch {
                                try {
                                    vm.api.assignSaveSubmission(assignId, submissionText)
                                    vm.api.assignSubmitForGrading(assignId)
                                    message = "Сдано!"
                                    load()
                                } catch (e: Exception) { message = "Ошибка: ${e.message}" }
                                sending = false
                            }
                        }, enabled = !sending && submissionText.isNotBlank(), modifier = Modifier.fillMaxWidth()) { if (sending) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Сохранить и сдать") }
                        message?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }

            item {
                OutlinedButton(onClick = {
                    assign?.optStrOrNull("url")?.let { nav.navigate(Routes.webview(it, name)) }
                }, modifier = Modifier.fillMaxWidth()) { Text("Открыть в Moodle (файлы/аннотации)") }
            }
        }
    }
}
