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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.CalendarEvent
import com.qoodle.android.data.HtmlText
import com.qoodle.android.data.orEmptyObjects
import com.qoodle.android.ui.components.ExpressiveGroupSurface
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(vm: MoodleViewModel, nav: NavController) {
    var events by remember { mutableStateOf<List<CalendarEvent>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf("all") }
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("EEE, d MMM HH:mm", Locale.forLanguageTag("ru")) }

    LaunchedEffect(Unit) {
        scope.launch {
            loading = true
            try {
                val now = System.currentTimeMillis() / 1000
                val month = 45L * 24 * 3600
                val activeCourseIds = vm.courses.value.map { it.id }
                events = vm.api.calendarEvents(courseids = activeCourseIds, timestart = now - month, timeend = now + month, limitnum = 200)
                    .optJSONArray("events")
                    .orEmptyObjects()
                    .map { CalendarEvent.fromJson(it) }
                    .filterNot { vm.isEventIgnored(it) }
                    .sortedBy { it.timestart }
            } catch (e: Exception) {
                // fallback to clean deadlines
                events = runCatching { vm.fetchCleanDeadlines(50) }.getOrDefault(emptyList())
            }
            loading = false
        }
    }

    val filtered = remember(events, filter) {
        when (filter) {
            "course" -> events.filter { it.courseid > 0 }
            "user" -> events.filter { it.eventtype == "user" }
            else -> events
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Календарь") },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("Все (${events.size})") })
                FilterChip(selected = filter == "course", onClick = { filter = "course" }, label = { Text("Курсы") })
                FilterChip(selected = filter == "user", onClick = { filter = "user" }, label = { Text("Личные") })
            }
            Spacer(Modifier.height(8.dp))
            if (loading) WavyProgressBar(progress = 0.7f, active = true, modifier = Modifier.fillMaxWidth())
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(filtered, key = { idx, e -> "${e.id}_$idx" }) { index, e ->
                    ExpressiveGroupSurface(index = index, total = filtered.size) {
                        Column(Modifier.padding(14.dp)) {
                            if (e.courseName.isNotBlank()) {
                                Text(e.courseName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(HtmlText.inlineText(e.name), style = MaterialTheme.typography.titleSmall)
                            val timeStr = e.formattedtime.ifBlank { fmt.format(Date(e.timestart * 1000)) }
                            Text(timeStr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            val desc = HtmlText.htmlToText(e.description)
                            if (desc.isNotBlank()) {
                                Text(desc.take(200), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
