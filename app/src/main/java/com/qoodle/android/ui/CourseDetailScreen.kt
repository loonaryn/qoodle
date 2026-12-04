package com.qoodle.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Ballot
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayLesson
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoCameraFront
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.Course
import com.qoodle.android.data.CourseModule
import com.qoodle.android.data.CourseSection
import com.qoodle.android.data.HtmlText
import com.qoodle.android.data.ModuleContent
import com.qoodle.android.data.boolOr
import com.qoodle.android.data.intOr
import com.qoodle.android.ui.components.ActionTile
import com.qoodle.android.ui.components.CookieIconBox
import com.qoodle.android.ui.components.ExpressiveCardGroup
import com.qoodle.android.ui.components.ExpressiveInfoChip
import com.qoodle.android.ui.components.SectionHeader
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.ui.theme.withSurfaceOpacity
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CourseDetailScreen(vm: MoodleViewModel, nav: NavController, courseId: Long) {
    var sections by remember { mutableStateOf<List<CourseSection>>(emptyList()) }
    var course by remember { mutableStateOf<Course?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    LaunchedEffect(courseId) {
        loading = true
        error = null
        try {
            course = vm.courses.value.firstOrNull { it.id == courseId }
            sections = vm.api.courseContents(courseId)
        } catch (e: Exception) {
            error = e.message
        }
        loading = false
    }

    val title = course?.name ?: "Курс"

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ActionTile(icon = Icons.Filled.Analytics, label = "Анализ", onClick = { nav.navigate(Routes.analyzer(courseId)) })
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExpressiveInfoChip(
                        value = "Анализ до цели",
                        icon = Icons.Filled.Analytics,
                        container = MaterialTheme.colorScheme.primaryContainer.withSurfaceOpacity(),
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { nav.navigate(Routes.analyzer(courseId)) },
                    )
                    ExpressiveInfoChip(
                        value = "Оценки",
                        icon = Icons.Filled.Grade,
                        onClick = { nav.navigate(Routes.grades(courseId)) },
                    )
                    ExpressiveInfoChip(
                        value = "Силлабус",
                        icon = Icons.Filled.Description,
                        onClick = { nav.navigate(Routes.syllabus(courseId)) },
                    )
                    ExpressiveInfoChip(
                        value = "Веб-версия",
                        icon = Icons.Filled.Public,
                        onClick = { nav.navigate(Routes.webview("${vm.session.site}/course/view.php?id=$courseId", title)) },
                    )
                }
            }

            if (loading) {
                item { WavyProgressBar(progress = 0.7f, active = true, modifier = Modifier.fillMaxWidth()) }
            }
            error?.let {
                item { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            for (sec in sections) {
                if (sec.modules.isEmpty() && sec.summary.isBlank()) continue
                item(key = "sec_${sec.id}") {
                    val secTitle = HtmlText.inlineText(sec.name).ifBlank { "Раздел ${sec.section}" }
                    SectionHeader(title = secTitle)
                    Spacer(Modifier.height(6.dp))
                    ExpressiveCardGroup(items = sec.modules) { _, m ->
                        ModuleRowContent(vm, nav, courseId, m, scope, ctx)
                    }
                }
            }
        }
    }
}

@Composable
fun ModuleRowContent(
    vm: MoodleViewModel,
    nav: NavController,
    courseId: Long,
    m: CourseModule,
    scope: CoroutineScope,
    ctx: android.content.Context,
) {
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CookieIconBox(
                icon = modIcon(m.modname),
                selected = m.modname in setOf("assign", "quiz"),
                sizeDp = 42,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(HtmlText.inlineText(m.name), style = MaterialTheme.typography.titleSmall)
                Text(modLabel(m.modname), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            if (m.completion > 0) {
                val done = m.completionData?.boolOr("state", false) == true || m.completionData?.intOr("state", 0) == 1
                Icon(
                    if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = "Выполнено",
                    tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (m.dates.isNotEmpty()) {
            val fmt = SimpleDateFormat("d MMM HH:mm", Locale.forLanguageTag("ru"))
            Text(
                m.dates.joinToString(" · ") { "${HtmlText.inlineText(it.label)}: ${fmt.format(Date(it.timestamp * 1000))}" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        for (c in m.contents) {
            val isFile = c.type == "file" || c.type == "content"
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { handleContent(vm, nav, ctx, scope, c) }
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isFile) Icons.AutoMirrored.Filled.InsertDriveFile else Icons.AutoMirrored.Filled.Article,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    c.filename.ifBlank { c.type },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                if (c.filesize > 0) {
                    Text(humanSize(c.filesize), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        when (m.modname) {
            "assign" -> Button(onClick = { nav.navigate(Routes.assign(courseId, m.instance)) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть задание") }
            "quiz" -> Button(onClick = { nav.navigate(Routes.quiz(courseId, m.instance)) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть квиз") }
            "forum" -> Button(onClick = { nav.navigate(Routes.forum(courseId, m.instance)) }, modifier = Modifier.fillMaxWidth()) { Text("Обсуждения") }
            "url" -> m.url?.let { url -> Button(onClick = { nav.navigate(Routes.webview(url, m.name)) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть ссылку") } }
            "page", "book", "resource", "folder", "lesson", "wiki", "glossary", "scorm", "h5pactivity", "lti", "chat", "choice", "feedback", "survey", "workshop", "data", "bigbluebuttonbn" ->
                m.url?.let { url -> FilledTonalButton(onClick = { nav.navigate(Routes.webview(url, m.name)) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть") } }
            else -> m.url?.let { url -> TextButton(onClick = { nav.navigate(Routes.webview(url, m.name)) }) { Text("Открыть в Moodle") } }
        }
    }
}

private fun handleContent(
    vm: MoodleViewModel,
    nav: NavController,
    ctx: android.content.Context,
    scope: CoroutineScope,
    c: ModuleContent,
) {
    val url = c.fileurl ?: return
    scope.launch {
        try {
            val withToken = vm.api.fileUrlWithToken(url)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(withToken))
            ctx.startActivity(intent)
        } catch (e: Exception) {
            nav.navigate(Routes.webview(url, c.filename))
        }
    }
}

fun modIcon(modname: String): ImageVector = when (modname) {
    "assign" -> Icons.AutoMirrored.Filled.Assignment
    "quiz" -> Icons.Filled.Quiz
    "forum" -> Icons.Filled.Forum
    "resource" -> Icons.AutoMirrored.Filled.InsertDriveFile
    "folder" -> Icons.Filled.Folder
    "page" -> Icons.AutoMirrored.Filled.Article
    "url" -> Icons.Filled.Link
    "label" -> Icons.Filled.TextFields
    "book" -> Icons.Filled.Book
    "lesson" -> Icons.Filled.PlayLesson
    "glossary" -> Icons.AutoMirrored.Filled.MenuBook
    "wiki" -> Icons.Filled.EditNote
    "chat" -> Icons.AutoMirrored.Filled.Chat
    "choice" -> Icons.Filled.Poll
    "feedback" -> Icons.Filled.Feedback
    "survey" -> Icons.Filled.Ballot
    "workshop" -> Icons.Filled.Groups
    "data" -> Icons.Filled.Storage
    "scorm" -> Icons.Filled.School
    "h5pactivity" -> Icons.Filled.Highlight
    "lti" -> Icons.Filled.Extension
    "bigbluebuttonbn" -> Icons.Filled.VideoCameraFront
    "attendance" -> Icons.Filled.EventAvailable
    else -> Icons.Filled.Widgets
}

fun modLabel(modname: String): String = when (modname) {
    "assign" -> "Задание"
    "quiz" -> "Квиз"
    "forum" -> "Форум"
    "resource" -> "Файл"
    "folder" -> "Папка"
    "page" -> "Страница"
    "url" -> "Ссылка"
    "label" -> "Метка"
    "book" -> "Книга"
    "lesson" -> "Урок"
    "glossary" -> "Глоссарий"
    "wiki" -> "Вики"
    "chat" -> "Чат"
    "choice" -> "Опрос"
    "feedback" -> "Обратная связь"
    "survey" -> "Анкета"
    "workshop" -> "Семинар"
    "data" -> "База данных"
    "scorm" -> "SCORM"
    "h5pactivity" -> "H5P"
    "lti" -> "Внешний инструмент (LTI)"
    "bigbluebuttonbn" -> "BigBlueButton"
    "attendance" -> "Посещаемость"
    else -> modname
}

fun humanSize(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1 -> String.format(java.util.Locale.US, "%.1f МБ", mb)
        kb >= 1 -> String.format(java.util.Locale.US, "%.0f КБ", kb)
        else -> "$bytes Б"
    }
}
