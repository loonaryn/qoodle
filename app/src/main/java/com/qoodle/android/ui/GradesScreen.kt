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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.qoodle.android.data.Category
import com.qoodle.android.data.GradeFetcher
import com.qoodle.android.data.GradeItem
import com.qoodle.android.data.HtmlText
import com.qoodle.android.data.MoodleCourseTotal
import com.qoodle.android.ui.components.ActionTile
import com.qoodle.android.ui.components.ExpressiveGroupSurface
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.ui.theme.withSurfaceOpacity
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(vm: MoodleViewModel, nav: NavController, courseId: Long) {
    var items by remember { mutableStateOf<List<GradeItem>>(emptyList()) }
    var total by remember { mutableStateOf<MoodleCourseTotal?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val courseName = vm.courses.value.firstOrNull { it.id == courseId }?.name ?: "Курс"

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val data = GradeFetcher(vm.api).fetchCourseGradeData(courseId, vm.me)
                items = data.items
                total = data.moodleCourseTotal
            } catch (e: Exception) {
                error = e.message
            }
            loading = false
        }
    }
    LaunchedEffect(courseId) { load() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Оценки · $courseName", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    ActionTile(
                        icon = Icons.Filled.Analytics,
                        label = "Анализ",
                        onClick = { nav.navigate(Routes.analyzer(courseId)) },
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    ActionTile(
                        icon = Icons.Filled.Refresh,
                        label = "Обновить",
                        onClick = { load() },
                    )
                    Spacer(Modifier.padding(end = 8.dp))
                },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            total?.let { t ->
                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer.withSurfaceOpacity(),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("Итого Moodle (Gradebook Total)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = "${HtmlText.inlineText(t.gradeformatted)} / ${t.grademax?.toInt() ?: "-"}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            vm.courseEstimates.collectAsState().value[courseId]?.let { estimate ->
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    WavyProgressBar(
                                        progress = estimate,
                                        active = false,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        String.format(java.util.Locale.US, "%.1f%%", estimate * 100f),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (loading) {
                item {
                    WavyProgressBar(progress = 0.7f, active = true, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
                }
            }

            error?.let {
                item {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 12.dp))
                }
            }

            item {
                val graded = items.count { it.graded }
                Text(
                    "Выставлено $graded / ${items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                )
            }

            itemsIndexed(items, key = { idx, item -> "${item.id}_$idx" }) { index, item ->
                ExpressiveGroupSurface(index = index, total = items.size) {
                    GradeRowContent(item)
                }
            }
        }
    }
}

@Composable
fun GradeRow(item: GradeItem) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        GradeRowContent(item)
    }
}

@Composable
fun GradeRowContent(item: GradeItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(HtmlText.inlineText(item.name), style = MaterialTheme.typography.titleSmall)
            val sub = buildString {
                append(Category.short(item.category))
                if (item.itemmodule.isNotBlank()) append(" · ${item.itemmodule}")
                item.moodleWeight?.let { w -> append(" · ${tr("вес", "weight")} ${String.format(java.util.Locale.US, "%.1f", w)}%") }
            }
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (item.graded) {
                val maxStr = item.grademax?.let { m -> if (m == m.toLong().toDouble()) m.toLong().toString() else m.toString() } ?: "-"
                Text("${HtmlText.inlineText(item.gradeformatted)} / $maxStr", style = MaterialTheme.typography.titleSmall)
                item.percent?.let { p ->
                    Text(
                        String.format(java.util.Locale.US, "%.1f%%", p),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                Text("—", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("впереди", "upcoming"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
