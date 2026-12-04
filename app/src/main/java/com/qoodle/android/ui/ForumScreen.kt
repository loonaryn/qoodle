package com.qoodle.android.ui

import androidx.compose.foundation.clickable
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
fun ForumScreen(vm: MoodleViewModel, nav: NavController, courseId: Long, forumId: Long) {
    var discussions by remember { mutableStateOf<List<Discussion>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true; error = null
            try {
                val r = vm.api.forumDiscussions(forumId, 0, 50)
                discussions = r.optJSONArray("discussions").orEmptyObjects().map { Discussion.fromJson(it) }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }
    LaunchedEffect(forumId) { load() }

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text("Форум") }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(discussions) { d ->
                    Card(Modifier.fillMaxWidth().clickable {
                        nav.navigate(Routes.webview("${vm.session.site}/mod/forum/discuss.php?d=${d.discussionId}", d.subject))
                    }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(d.subject, style = MaterialTheme.typography.titleSmall)
                            Text(d.userfullname + " · " + java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("ru")).format(java.util.Date(d.timemodified * 1000)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (d.message.isNotBlank()) Text(HtmlText.htmlToText(d.message).take(160), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Ответов: ${d.numReplies}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

data class Discussion(
    val discussionId: Long,
    val subject: String,
    val message: String,
    val userfullname: String,
    val timemodified: Long,
    val numReplies: Int,
) {
    companion object {
        fun fromJson(o: org.json.JSONObject) = Discussion(
            discussionId = o.longOrNull("discussion") ?: o.longOrNull("id") ?: 0,
            subject = o.optString("subject", o.optString("name", "")),
            message = o.optString("message", ""),
            userfullname = o.optString("userfullname", o.optString("usermodifiedfullname", "")),
            timemodified = o.longOrNull("timemodified") ?: o.longOrNull("modified") ?: 0,
            numReplies = o.intOr("numreplies", o.intOr("replies", 0)),
        )
    }
}
