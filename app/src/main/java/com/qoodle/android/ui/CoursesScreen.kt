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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.filterCourses
import com.qoodle.android.ui.components.ActionTile
import com.qoodle.android.ui.components.CoursePersonalizationDialog
import com.qoodle.android.ui.components.ExpressiveGroupSurface
import com.qoodle.android.ui.components.SettingsGroup
import com.qoodle.android.ui.components.ToggleRow
import com.qoodle.android.ui.components.WavyProgressBar
import com.qoodle.android.ui.components.rememberHapticPoke
import com.qoodle.android.ui.components.rememberHapticPulse
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.viewmodel.MoodleViewModel

@Composable
fun CoursesScreen(
    vm: MoodleViewModel,
    nav: NavController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val courses by vm.courses.collectAsState()
    val extraIgnored by vm.extraIgnoredIds.collectAsState()
    val unignored by vm.unignoredCourseIds.collectAsState()
    val extraPriority by vm.extraPriorityIds.collectAsState()
    val unprioritized by vm.unprioritizedCourseIds.collectAsState()
    val loading by vm.loadingCourses.collectAsState()
    var query by remember { mutableStateOf("") }
    var priorityOnly by remember { mutableStateOf(false) }
    var showPersonalize by remember { mutableStateOf(false) }
    val poke = rememberHapticPoke()
    val pokeHard = rememberHapticPulse()
    val estimates by vm.courseEstimates.collectAsState()

    if (showPersonalize) {
        CoursePersonalizationDialog(vm = vm, onDismiss = { showPersonalize = false })
    }

    val filtered = remember(courses, query, priorityOnly, extraIgnored, unignored, extraPriority, unprioritized) {
        filterCourses(courses, query, priorityOnly, extraIgnored, unignored, extraPriority, unprioritized)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            top = 12.dp,
            end = 20.dp,
            bottom = 12.dp + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            SettingsGroup(
                {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(tr("Поиск курсов…", "Search courses…")) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        ActionTile(
                            icon = Icons.Filled.Tune,
                            label = tr("Приоритет и скрытие курсов", "Prioritize & hide courses"),
                            onClick = { showPersonalize = true },
                        )
                        Spacer(Modifier.width(6.dp))
                        ActionTile(
                            icon = Icons.Filled.Refresh,
                            label = tr("Обновить курсы", "Refresh courses"),
                            onClick = { vm.loadCourses() },
                        )
                    }
                },
                {
                    ToggleRow(
                        title = tr("Только приоритетные", "Priority Courses Only"),
                        supporting = tr(
                            "Показано ${filtered.size} из ${courses.size}",
                            "Showing ${filtered.size} of ${courses.size}",
                        ),
                        icon = Icons.Filled.Star,
                        checked = priorityOnly,
                        onChange = { priorityOnly = it },
                    )
                },
            )
        }

        if (loading) {
            item {
                WavyProgressBar(progress = 0.7f, active = true, modifier = Modifier.fillMaxWidth())
            }
        }

        item {
            Spacer(Modifier.height(2.dp))
        }

        itemsIndexed(filtered, key = { _, c -> c.id }) { index, c ->
            val (rank, tag) = vm.coursePriorityTagFor(c)
            ExpressiveGroupSurface(index = index, total = filtered.size) {
                CourseRowContent(
                    c = c,
                    priorityRank = rank,
                    priorityTag = tag,
                    isPriority = vm.isCoursePriority(c),
                    estimate = estimates[c.id],
                ) {
                    if (vm.isCoursePriority(c)) pokeHard() else poke()
                    nav.navigate(Routes.course(c.id))
                }
            }
        }
    }
}
