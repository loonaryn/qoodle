package com.qoodle.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.*
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

@Composable
fun MessagingScreen(vm: MoodleViewModel, nav: NavController, modifier: Modifier = Modifier) {
    var conversations by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            loading = true; error = null
            try {
                val r = vm.api.conversations(vm.me, 50)
                conversations = r.optJSONArray("conversations").orEmptyObjects().map { Conversation.fromJson(it, vm.me) }
            } catch (e: Exception) { error = e.message }
            loading = false
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp)) {
        Text("Сообщения", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(conversations) { c ->
                Card(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.chat(c.id, c.otherUserid, c.name)) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer) { Icon(Icons.Filled.Person, null, Modifier.padding(8.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text(c.lastMessage.take(80), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        if (c.unreadCount > 0) Badge { Text(c.unreadCount.toString()) }
                    }
                }
            }
        }
    }
}

data class Conversation(
    val id: Long,
    val name: String,
    val lastMessage: String,
    val unreadCount: Int,
    val otherUserid: Long,
    val type: Int,
) {
    companion object {
        fun fromJson(o: org.json.JSONObject, me: Long): Conversation {
            val members = o.optJSONArray("members").orEmptyObjects()
            val other = members.firstOrNull { it.longOrNull("id") != me }
            return Conversation(
                id = o.longOrNull("id") ?: 0,
                name = o.optStrOrNull("name") ?: other?.optString("fullname") ?: "Диалог",
                lastMessage = HtmlText.htmlToText(o.optString("lastmessage", "")),
                unreadCount = o.intOr("unreadcount", 0),
                otherUserid = other?.longOrNull("id") ?: 0,
                type = o.intOr("type", 1),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: MoodleViewModel, nav: NavController, conversationId: Long, userid: Long, title: String) {
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    fun load() {
        scope.launch {
            try {
                val r = vm.api.conversationMessages(vm.me, conversationId, 100)
                messages = r.optJSONArray("messages").orEmptyObjects().map { ChatMessage.fromJson(it, vm.me) }.sortedBy { it.timeCreated }
            } catch (e: Exception) { /* ignore */ }
            loading = false
        }
    }
    LaunchedEffect(conversationId) { load() }

    Scaffold(containerColor = Color.Transparent, topBar = { TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), title = { Text(title.ifBlank { "Диалог" }) }, navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.ArrowBack, null) } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { m -> MessageBubble(m) }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.weight(1f), placeholder = { Text("Сообщение…") })
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val t = text.trim(); if (t.isEmpty()) return@Button
                    scope.launch {
                        // send to conversation's other user; Moodle sends via touserid
                        vm.api.sendInstantMessage(if (userid > 0) userid else 0, t)
                        text = ""; load()
                    }
                }) { Text("Отпр.") }
            }
        }
    }
}

data class ChatMessage(val id: Long, val text: String, val mine: Boolean, val userFrom: String, val timeCreated: Long) {
    companion object {
        fun fromJson(o: org.json.JSONObject, me: Long) = ChatMessage(
            id = o.longOrNull("id") ?: 0,
            text = HtmlText.htmlToText(o.optString("text", "")),
            mine = (o.longOrNull("useridfrom") ?: 0) == me,
            userFrom = o.optString("userfromfullname", ""),
            timeCreated = o.longOrNull("timecreated") ?: 0,
        )
    }
}

@Composable
fun MessageBubble(m: ChatMessage) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
        Surface(color = if (m.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
            Text(m.text, Modifier.padding(10.dp), color = if (m.mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
