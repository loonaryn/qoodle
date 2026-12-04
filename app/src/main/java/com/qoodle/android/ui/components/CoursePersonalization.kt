package com.qoodle.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qoodle.android.data.Course
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.ui.theme.withSurfaceOpacity
import com.qoodle.android.viewmodel.MoodleViewModel

@Composable
fun CoursePersonalizationList(
    vm: MoodleViewModel,
    modifier: Modifier = Modifier,
) {
    val allCourses by vm.allCourses.collectAsState()
    val extraIgnored by vm.extraIgnoredIds.collectAsState()
    val unignored by vm.unignoredCourseIds.collectAsState()
    val extraPriority by vm.extraPriorityIds.collectAsState()
    val unprioritized by vm.unprioritizedCourseIds.collectAsState()
    val loading by vm.loadingCourses.collectAsState()
    val hasCustom = extraIgnored.isNotEmpty() || unignored.isNotEmpty() ||
        extraPriority.isNotEmpty() || unprioritized.isNotEmpty()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allCourses.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer.withSurfaceOpacity(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (loading) tr("Загрузка курсов…", "Loading courses…")
                        else tr("Список курсов пока пуст", "No courses loaded yet"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(onClick = { vm.loadCourses() }, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Загрузить курсы", "Load Courses"))
                    }
                }
            }
        } else {
            ExpressiveCardGroup(items = allCourses) { _, course ->
                CoursePersonalizationRow(
                    course = course,
                    isPriority = vm.isCoursePriority(course),
                    isIgnored = vm.isCourseIgnored(course),
                    onTogglePriority = { vm.setCoursePriority(course, !vm.isCoursePriority(course)) },
                    onToggleIgnored = { vm.setCourseIgnored(course, !vm.isCourseIgnored(course)) },
                )
            }
            if (hasCustom) {
                FilledTonalButton(
                    onClick = { vm.resetCoursePersonalization() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Сбросить выбор курсов", "Reset Course Preferences"))
                }
            }
        }
    }
}

@Composable
fun CoursePersonalizationRow(
    course: Course,
    isPriority: Boolean,
    isIgnored: Boolean,
    onTogglePriority: () -> Unit,
    onToggleIgnored: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = course.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isIgnored) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val status = when {
                isIgnored -> tr("Скрыт (игнорируется)", "Hidden (ignored)")
                isPriority -> tr("★ Приоритетный курс", "★ Priority course")
                course.shortname.isNotBlank() && course.shortname != course.name -> course.shortname
                else -> tr("Обычный курс", "Standard course")
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isIgnored -> MaterialTheme.colorScheme.error
                    isPriority -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SquareIconButton(
            label = tr("Приоритет", "Priority"),
            selected = isPriority,
            onClick = onTogglePriority,
        ) {
            Icon(
                imageVector = if (isPriority) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
            )
        }
        SquareIconButton(
            label = tr("Скрыть курс", "Ignore course"),
            selected = isIgnored,
            onClick = onToggleIgnored,
        ) {
            Icon(
                imageVector = if (isIgnored) Icons.Filled.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = null,
            )
        }
    }
}

@Composable
fun CoursePersonalizationDialog(
    vm: MoodleViewModel,
    onDismiss: () -> Unit,
) {
    val allCourses by vm.allCourses.collectAsState()
    val extraIgnored by vm.extraIgnoredIds.collectAsState()
    val unignored by vm.unignoredCourseIds.collectAsState()
    val extraPriority by vm.extraPriorityIds.collectAsState()
    val unprioritized by vm.unprioritizedCourseIds.collectAsState()
    val hasCustom = extraIgnored.isNotEmpty() || unignored.isNotEmpty() ||
        extraPriority.isNotEmpty() || unprioritized.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Персонализация курсов", "Course Personalization")) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = tr(
                        "Отметьте ★ для приоритетных курсов или 👁 для скрытия ненужных.",
                        "Tap ★ to prioritize courses or 👁 to hide courses.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(allCourses, key = { _, c -> c.id }) { index, course ->
                        val isPriority = vm.isCoursePriority(course)
                        val isIgnored = vm.isCourseIgnored(course)
                        ExpressiveGroupSurface(index = index, total = allCourses.size) {
                            CoursePersonalizationRow(
                                course = course,
                                isPriority = isPriority,
                                isIgnored = isIgnored,
                                onTogglePriority = { vm.setCoursePriority(course, !isPriority) },
                                onToggleIgnored = { vm.setCourseIgnored(course, !isIgnored) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Готово", "Done")) }
        },
        dismissButton = if (hasCustom) {
            {
                TextButton(onClick = { vm.resetCoursePersonalization() }) {
                    Text(tr("Сбросить", "Reset"))
                }
            }
        } else null,
    )
}
