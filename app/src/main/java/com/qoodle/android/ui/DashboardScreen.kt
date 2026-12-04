package com.qoodle.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.AppLanguage
import com.qoodle.android.data.Course
import com.qoodle.android.data.CoursePriority
import com.qoodle.android.data.GradeEngine
import com.qoodle.android.data.coursePriorityTag
import com.qoodle.android.ui.components.CookieIconBox
import com.qoodle.android.ui.components.MainTab
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.ui.components.rememberHapticPoke
import com.qoodle.android.ui.components.rememberHapticPulse
import com.qoodle.android.ui.components.wallpaperBareTextDark
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.backdropScheme
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.ui.theme.withSurfaceOpacity
import com.qoodle.android.viewmodel.MoodleViewModel
import java.util.Calendar

@Composable
fun DashboardScreen(
    vm: MoodleViewModel,
    nav: NavController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    onSwitchToTab: ((MainTab) -> Unit)? = null,
) {
    val info by vm.siteInfo.collectAsState()
    val courses by vm.courses.collectAsState()
    val extraPriority by vm.extraPriorityIds.collectAsState()
    val unprioritized by vm.unprioritizedCourseIds.collectAsState()
    val target by vm.target.collectAsState()
    val ui = LocalUiSettings.current
    val poke = rememberHapticPoke()
    val pokeHard = rememberHapticPulse()
    val estimates by vm.courseEstimates.collectAsState()
    var editingTarget by remember { mutableStateOf(false) }
    var draftTarget by remember(target) { mutableStateOf(target) }
    val lang = ui.language

    val textScheme = backdropScheme(darkTheme = wallpaperBareTextDark())
    val nameColor by animateColorAsState(
        targetValue = textScheme.primary,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "home name color",
    )
    val greetingColor by animateColorAsState(
        targetValue = textScheme.onSurface,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "home greeting color",
    )

    val priorityCourses = remember(courses, extraPriority, unprioritized) {
        courses.filter { vm.isCoursePriority(it) }
    }
    val targetText = GradeEngine.fmtG(target.toDouble())
    val fullDisplayName = ui.profileName.ifBlank { info?.fullname ?: vm.session.fullname ?: "" }
    val firstName = fullDisplayName.trim().substringBefore(' ')
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh.withSurfaceOpacity()

    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp + bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (firstName.isNotBlank()) {
                Text(
                    text = firstName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = nameColor,
                )
            }
            Text(
                text = greetingByHour(lang),
                style = MaterialTheme.typography.displaySmall,
                color = greetingColor,
            )

            HomeActionCard(
                title = tr("Цель", "Target"),
                subtitle = "$targetText%",
                icon = Icons.Filled.Analytics,
                container = cardColor,
                onClick = {
                    poke()
                    draftTarget = target
                    editingTarget = true
                },
            )

            priorityCourses.forEach { c ->
                val (rank, tag) = vm.coursePriorityTagFor(c)
                val displayTag = if (tag == CoursePriority.LABEL_CUSTOM) {
                    tr("Приоритет", "Priority")
                } else {
                    tag.substringAfter(": ").ifBlank { tr("Приоритет", "Priority") }
                }
                HomeActionCard(
                    title = displayTag,
                    subtitle = c.name,
                    icon = courseIconFor(rank, tag),
                    container = cardColor,
                    progress = estimates[c.id],
                    onClick = {
                        pokeHard()
                        nav.navigate(Routes.analyzer(c.id))
                    },
                )
            }
        }
    }
    if (editingTarget) {
        AlertDialog(
            onDismissRequest = { editingTarget = false },
            title = { Text(tr("Цель", "Target")) },
            text = {
                Column {
                    Text("${GradeEngine.fmtG(draftTarget.toDouble())}%", color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = draftTarget,
                        onValueChange = { draftTarget = GradeEngine.snapTarget(it) },
                        valueRange = 30f..100f,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setTarget(draftTarget)
                    editingTarget = false
                }) { Text(tr("Готово", "Done")) }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = false }) { Text(tr("Отмена", "Cancel")) }
            },
        )
    }
}

@Composable
private fun HomeActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    container: androidx.compose.ui.graphics.Color,
    progress: Float? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CookieIconBox(
                    icon = icon,
                    selected = true,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    sizeDp = 42,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                    )
                }
                if (progress != null) {
                    WavyProgressBar(progress = progress, modifier = Modifier.width(72.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        estimatePercent(progress),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun estimatePercent(fraction: Float): String =
    String.format(java.util.Locale.US, "%.1f%%", fraction * 100f)

private fun courseIconFor(rank: Int, tag: String) = when {
    rank == 0 -> Icons.Filled.Functions
    tag == CoursePriority.LABEL_PHYS -> Icons.Filled.Science
    rank == 1 -> Icons.Filled.Star
    else -> Icons.Filled.School
}

private fun greetingByHour(lang: AppLanguage): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return if (lang == AppLanguage.EN) {
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..22 -> "Good evening"
            else -> "Good night"
        }
    } else {
        when (hour) {
            in 5..11 -> "Доброе утро"
            in 12..16 -> "Добрый день"
            in 17..22 -> "Добрый вечер"
            else -> "Доброй ночи"
        }
    }
}

@Composable
fun CourseRowContent(
    c: Course,
    priorityRank: Int? = null,
    priorityTag: String? = null,
    isPriority: Boolean? = null,
    estimate: Float? = null,
    onClick: () -> Unit,
) {
    val fallback = coursePriorityTag(c.fullname, c.shortname, c.inProgress, c.id)
    val rank = priorityRank ?: fallback.first
    val tag = priorityTag ?: fallback.second
    val priority = isPriority ?: (rank in 0..1)
    val icon = courseIconFor(rank, tag)
    val displayTag = if (tag == CoursePriority.LABEL_CUSTOM) tr("Приоритет", "Priority") else tag

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CookieIconBox(
            icon = icon,
            selected = priority,
            containerColor = if (priority) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
            contentColor = if (priority) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSecondaryContainer,
            sizeDp = 44,
        )
        Column(Modifier.weight(1f)) {
            if (displayTag.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                    Text(
                        text = displayTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = c.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
            )
            if (c.shortname.isNotBlank() && c.shortname != c.name) {
                Text(
                    text = c.shortname,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        estimate?.let {
            Text(
                estimatePercent(it),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
