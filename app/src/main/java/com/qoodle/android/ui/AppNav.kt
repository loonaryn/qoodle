package com.qoodle.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qoodle.android.ui.components.AppWallpaperBackdrop
import com.qoodle.android.ui.components.ExpressiveFloatingBottomBar
import com.qoodle.android.ui.components.FloatingBottomBarReservedHeight
import com.qoodle.android.ui.components.MainTab
import com.qoodle.android.ui.components.SettingsCategory
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.viewmodel.MoodleViewModel

object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val COURSES = "courses"
    const val COURSE = "course/{id}"
    const val GRADES = "grades/{id}"
    const val ANALYZER = "analyzer/{id}"
    const val SYLLABUS = "syllabus/{id}"
    const val CALENDAR = "calendar"
    const val NOTIFICATIONS = "notifications"
    const val MESSAGING = "messaging"
    const val CHAT = "chat/{conversationId}?userid={userid}&title={title}"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val RAW = "raw"
    const val WEBVIEW = "webview?url={url}&title={title}"
    const val ASSIGN = "assign/{courseId}/{assignId}"
    const val QUIZ = "quiz/{courseId}/{quizId}"
    const val FORUM = "forum/{courseId}/{forumId}"

    fun course(id: Long) = "course/$id"
    fun grades(id: Long) = "grades/$id"
    fun analyzer(id: Long) = "analyzer/$id"
    fun syllabus(id: Long) = "syllabus/$id"
    fun chat(conversationId: Long, userid: Long, title: String) =
        "chat/$conversationId?userid=$userid&title=${android.net.Uri.encode(title)}"
    fun webview(url: String, title: String) = "webview?url=${android.net.Uri.encode(url)}&title=${android.net.Uri.encode(title)}"
    fun assign(courseId: Long, assignId: Long) = "assign/$courseId/$assignId"
    fun quiz(courseId: Long, quizId: Long) = "quiz/$courseId/$quizId"
    fun forum(courseId: Long, forumId: Long) = "forum/$courseId/$forumId"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNav(vm: MoodleViewModel) {
    val isLoggedIn by vm.isLoggedIn.collectAsState()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val activeRoute = backStack?.destination?.route ?: Routes.HOME

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.APPEARANCE) }

    val start = if (isLoggedIn) Routes.HOME else Routes.LOGIN

    Box(Modifier.fillMaxSize()) {
        AppWallpaperBackdrop()

        NavHost(navController = nav, startDestination = start) {
            composable(Routes.LOGIN) {
                LoginScreen(vm, onLoggedIn = {
                    nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
                })
            }

            composable(Routes.HOME) {
                MainShellScreen(
                    vm = vm,
                    nav = nav,
                    selectedTab = selectedTab,
                    onSelectTab = {
                        selectedTab = it
                        settingsOpen = false
                    },
                    settingsOpen = settingsOpen,
                    onSettingsOpenChange = { open ->
                        settingsOpen = open
                    },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                )
            }

            composable(Routes.COURSES) {
                selectedTab = MainTab.COURSES
                settingsOpen = false
                MainShellScreen(
                    vm = vm,
                    nav = nav,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it; settingsOpen = false },
                    settingsOpen = settingsOpen,
                    onSettingsOpenChange = { settingsOpen = it },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                )
            }

            composable(Routes.PROFILE) {
                selectedTab = MainTab.PROFILE
                settingsOpen = false
                MainShellScreen(
                    vm = vm,
                    nav = nav,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it; settingsOpen = false },
                    settingsOpen = settingsOpen,
                    onSettingsOpenChange = { settingsOpen = it },
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(vm, nav)
            }

            composable(Routes.MESSAGING) {
                MessagingScreen(vm, nav)
            }

            composable(Routes.COURSE, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                CourseDetailScreen(vm, nav, id)
            }
            composable(Routes.GRADES, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                GradesScreen(vm, nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.ANALYZER, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                AnalyzerScreen(vm, nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.SYLLABUS, arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                SyllabusScreen(vm, nav, e.arguments?.getLong("id") ?: 0L)
            }
            composable(Routes.NOTIFICATIONS) { NotificationsScreen(vm, nav) }
            composable(Routes.RAW) { RawApiScreen(vm, nav) }

            composable(
                Routes.CHAT,
                arguments = listOf(
                    navArgument("conversationId") { type = NavType.LongType },
                    navArgument("userid") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { e ->
                ChatScreen(
                    vm, nav,
                    e.arguments?.getLong("conversationId") ?: 0L,
                    e.arguments?.getLong("userid") ?: 0L,
                    e.arguments?.getString("title") ?: "",
                )
            }

            composable(
                Routes.WEBVIEW,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType; defaultValue = "" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "Qoodle" },
                ),
            ) { e ->
                WebViewScreen(vm, nav, e.arguments?.getString("url") ?: "", e.arguments?.getString("title") ?: "Qoodle")
            }

            composable(
                Routes.ASSIGN,
                arguments = listOf(navArgument("courseId") { type = NavType.LongType }, navArgument("assignId") { type = NavType.LongType }),
            ) { e -> AssignScreen(vm, nav, e.arguments?.getLong("courseId") ?: 0L, e.arguments?.getLong("assignId") ?: 0L) }

            composable(
                Routes.QUIZ,
                arguments = listOf(navArgument("courseId") { type = NavType.LongType }, navArgument("quizId") { type = NavType.LongType }),
            ) { e -> QuizScreen(vm, nav, e.arguments?.getLong("courseId") ?: 0L, e.arguments?.getLong("quizId") ?: 0L) }

            composable(
                Routes.FORUM,
                arguments = listOf(navArgument("courseId") { type = NavType.LongType }, navArgument("forumId") { type = NavType.LongType }),
            ) { e -> ForumScreen(vm, nav, e.arguments?.getLong("courseId") ?: 0L, e.arguments?.getLong("forumId") ?: 0L) }
        }
    }
}

/**
 * Main shell hosting the 4 main tabs + the 3 settings pages in one continuous strip,
 * while the bottom bar stays mounted at the bottom and morphs between Tabs+Gear and Back+SettingsCategories.
 */
@Composable
private fun MainShellScreen(
    vm: MoodleViewModel,
    nav: NavController,
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    settingsOpen: Boolean,
    onSettingsOpenChange: (Boolean) -> Unit,
    selectedCategory: SettingsCategory,
    onSelectCategory: (SettingsCategory) -> Unit,
) {
    BackHandler(enabled = settingsOpen) { onSettingsOpenChange(false) }
    BackHandler(enabled = !settingsOpen && selectedTab != MainTab.HOME) { onSelectTab(MainTab.HOME) }

    val settings = LocalUiSettings.current
    val classicBar = settings.classicNavigationBar
    val motion = MaterialTheme.motionScheme
    val lang = settings.language

    // Global page index: 0..3 for MainTab, 4..6 for SettingsCategory
    val pageIndex = if (settingsOpen) {
        MainTab.entries.size + selectedCategory.ordinal
    } else {
        selectedTab.ordinal
    }

    val topTitle = if (settingsOpen) {
        "${tr("Настройки", "Settings")} · ${selectedCategory.label(lang)}"
    } else {
        when (selectedTab) {
            MainTab.HOME -> "Qoodle"
            else -> selectedTab.label(lang)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                val showTitle = settingsOpen || selectedTab != MainTab.HOME
                if (showTitle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            bottomBar = {
                if (classicBar) {
                    ExpressiveFloatingBottomBar(
                        selectedTab = selectedTab,
                        onTabSelected = onSelectTab,
                        settingsOpen = settingsOpen,
                        onSettingsOpenChange = onSettingsOpenChange,
                        selectedCategory = selectedCategory,
                        onCategorySelected = onSelectCategory,
                    )
                }
            },
        ) { innerPad ->
            val bottomExtra = if (classicBar) 0.dp else FloatingBottomBarReservedHeight
            val topModifier = Modifier.padding(top = innerPad.calculateTopPadding())
            val bottomContentPad: Dp = innerPad.calculateBottomPadding() + bottomExtra

            AnimatedContent(
                targetState = pageIndex,
                transitionSpec = {
                    val dir = if (targetState >= initialState) 1 else -1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { (it / 3) * dir } +
                        fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(
                            slideOutHorizontally(motion.defaultSpatialSpec()) { -(it / 3) * dir } +
                                fadeOut(motion.fastEffectsSpec()),
                        )
                },
                label = "shell page strip",
            ) { idx ->
                ShellPage(idx, vm, nav, onSelectTab, topModifier, bottomContentPad)
            }
        }

        if (!classicBar) {
            ExpressiveFloatingBottomBar(
                selectedTab = selectedTab,
                onTabSelected = onSelectTab,
                settingsOpen = settingsOpen,
                onSettingsOpenChange = onSettingsOpenChange,
                selectedCategory = selectedCategory,
                onCategorySelected = onSelectCategory,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun ShellPage(
    idx: Int,
    vm: MoodleViewModel,
    nav: NavController,
    onSelectTab: (MainTab) -> Unit,
    topModifier: Modifier,
    bottomContentPad: Dp,
) {
    if (idx < MainTab.entries.size) {
        when (MainTab.entries[idx]) {
            MainTab.HOME -> DashboardScreen(vm, nav, topModifier, bottomContentPad, onSelectTab)
            MainTab.COURSES -> CoursesScreen(vm, nav, topModifier, bottomContentPad)
            MainTab.PROFILE -> ProfileScreen(vm, nav, topModifier, bottomContentPad)
        }
    } else {
        val cat = SettingsCategory.entries[idx - MainTab.entries.size]
        SettingsCategoryContent(vm, nav, cat, topModifier, bottomContentPad)
    }
}
