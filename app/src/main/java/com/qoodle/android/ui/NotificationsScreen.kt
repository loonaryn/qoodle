package com.qoodle.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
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
fun NotificationsScreen(vm: MoodleViewModel, nav: NavController) {
    var items by remember { mutableStateOf<List<Notification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            loading = true
            try {
                val r = vm.api.notifications(vm.me, 50)
                items = r.optJSONArray("notifications").orEmptyObjects().map { Notification.fromJson(it) }
            } catch (e: Exception) { /* ignore */ }
            loading = false
        }
    }
    LaunchedEffect(Unit) { load() }

    Scaffold(containerColor = Color.Transparent, topBar = {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            title = { Text("Уведомления") },
            navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } },
            actions = { IconButton(onClick = { scope.launch { vm.api.markAllNotificationsRead(vm.me); load() } }) { Icon(Icons.Filled.DoneAll, "Прочитать всё") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items) { n ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (n.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(n.subject, style = MaterialTheme.typography.titleSmall)
                            val body = HtmlText.htmlToText(n.smallmessage.ifBlank { n.fullmessage })
                            if (body.isNotBlank()) Text(body.take(200), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(n.from.ifBlank { n.component }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

data class Notification(
    val id: Long,
    val subject: String,
    val smallmessage: String,
    val fullmessage: String,
    val from: String,
    val component: String,
    val read: Boolean,
    val timecreated: Long,
) {
    companion object {
        fun fromJson(o: org.json.JSONObject) = Notification(
            id = o.longOrNull("id") ?: 0,
            subject = o.optString("subject", ""),
            smallmessage = o.optString("smallmessage", ""),
            fullmessage = o.optString("fullmessage", ""),
            from = o.optString("userfromfullname", ""),
            component = o.optString("component", ""),
            read = o.boolOr("read", false) || o.longOrNull("timeread") != null,
            timecreated = o.longOrNull("timecreated") ?: 0,
        )
    }
}
