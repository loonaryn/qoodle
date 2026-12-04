package com.qoodle.android.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qoodle.android.QoodleApp
import com.qoodle.android.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MoodleViewModel(app: Application) : AndroidViewModel(app) {

    val session = Session(app)
    val api = MoodleApi(session)

    val uiSettings: StateFlow<UiSettings> = SettingsStore.settings(app)

    private val _isLoggedIn = MutableStateFlow(session.isLoggedIn)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _siteInfo = MutableStateFlow<SiteInfo?>(null)
    val siteInfo: StateFlow<SiteInfo?> = _siteInfo.asStateFlow()

    private val _allCourses = MutableStateFlow<List<Course>>(emptyList())
    val allCourses: StateFlow<List<Course>> = _allCourses.asStateFlow()

    private val _courses = MutableStateFlow<List<Course>>(emptyList())
    val courses: StateFlow<List<Course>> = _courses.asStateFlow()

    private val _loadingCourses = MutableStateFlow(false)
    val loadingCourses: StateFlow<Boolean> = _loadingCourses.asStateFlow()

    private val _extraIgnoredIds = MutableStateFlow(session.extraIgnoredCourseIds)
    val extraIgnoredIds: StateFlow<Set<Long>> = _extraIgnoredIds.asStateFlow()

    private val _unignoredIds = MutableStateFlow(session.unignoredCourseIds)
    val unignoredCourseIds: StateFlow<Set<Long>> = _unignoredIds.asStateFlow()

    private val _extraPriorityIds = MutableStateFlow(session.extraPriorityCourseIds)
    val extraPriorityIds: StateFlow<Set<Long>> = _extraPriorityIds.asStateFlow()

    private val _unprioritizedIds = MutableStateFlow(session.unprioritizedCourseIds)
    val unprioritizedCourseIds: StateFlow<Set<Long>> = _unprioritizedIds.asStateFlow()

    private val _target = MutableStateFlow(session.target)
    val target: StateFlow<Float> = _target.asStateFlow()

    private val _courseEstimates = MutableStateFlow<Map<Long, Float>>(emptyMap())
    val courseEstimates: StateFlow<Map<Long, Float>> = _courseEstimates.asStateFlow()
    private var estimateJob: Job? = null
    private var estimateCacheKey: String = ""

    val me: Long get() = session.userid

    val cacheDir: File get() = File(getApplication<QoodleApp>().cacheDir, "qoodle").apply { mkdirs() }

    private val _aiSpend = MutableStateFlow(0)
    val aiSpendTick: StateFlow<Int> = _aiSpend.asStateFlow()

    fun aiClient(): AiClient = AiClient(
        session.aiProvider,
        session.aiKey,
        session.aiModel,
        session.aiUrl,
        onSpend = { cost ->
            session.noteAiRequest(cost)
            _aiSpend.value++
        },
    )

    init {
        if (_isLoggedIn.value) refreshSiteInfoAndCourses()
    }

    fun updateUiSettings(transform: (UiSettings) -> UiSettings) {
        SettingsStore.update(getApplication(), transform)
    }

    fun isCourseIgnored(course: Course): Boolean =
        IgnoredCourses.isIgnoredCourse(course, _extraIgnoredIds.value, _unignoredIds.value)

    fun isCoursePriority(course: Course): Boolean =
        !isCourseIgnored(course) &&
            CoursePriority.isPriorityCourse(course, _extraPriorityIds.value, _unprioritizedIds.value)

    fun coursePriorityTagFor(course: Course): Pair<Int, String> = coursePriorityTag(
        fullname = course.fullname,
        shortname = course.shortname,
        inProgress = course.inProgress,
        courseId = course.id,
        extraPriorityIds = _extraPriorityIds.value,
        unprioritizedIds = _unprioritizedIds.value,
        extraIgnoredIds = _extraIgnoredIds.value,
        unignoredIds = _unignoredIds.value,
    )

    fun isEventIgnored(event: CalendarEvent): Boolean =
        IgnoredCourses.isIgnoredEvent(event, _extraIgnoredIds.value, _unignoredIds.value)

    fun setCourseIgnored(course: Course, ignored: Boolean) {
        val isDefIgnored = IgnoredCourses.isDefaultIgnored(course.id, course.fullname, course.shortname)
        val nextExtra = if (ignored && !isDefIgnored) _extraIgnoredIds.value + course.id else _extraIgnoredIds.value - course.id
        val nextUnignored = if (!ignored && isDefIgnored) _unignoredIds.value + course.id else _unignoredIds.value - course.id
        session.extraIgnoredCourseIds = nextExtra
        session.unignoredCourseIds = nextUnignored
        _extraIgnoredIds.value = nextExtra
        _unignoredIds.value = nextUnignored

        if (ignored) {
            val isDefPri = CoursePriority.isDefaultPriority(course.fullname, course.shortname)
            val nextPri = _extraPriorityIds.value - course.id
            val nextUnpri = if (isDefPri) _unprioritizedIds.value + course.id else _unprioritizedIds.value - course.id
            session.extraPriorityCourseIds = nextPri
            session.unprioritizedCourseIds = nextUnpri
            _extraPriorityIds.value = nextPri
            _unprioritizedIds.value = nextUnpri
        }
        recomputeCourses()
    }

    fun setCoursePriority(course: Course, priority: Boolean) {
        if (priority && isCourseIgnored(course)) {
            setCourseIgnored(course, false)
        }
        val isDefPri = CoursePriority.isDefaultPriority(course.fullname, course.shortname)
        val nextPri = if (priority && !isDefPri) _extraPriorityIds.value + course.id else _extraPriorityIds.value - course.id
        val nextUnpri = if (!priority && isDefPri) _unprioritizedIds.value + course.id else _unprioritizedIds.value - course.id
        session.extraPriorityCourseIds = nextPri
        session.unprioritizedCourseIds = nextUnpri
        _extraPriorityIds.value = nextPri
        _unprioritizedIds.value = nextUnpri
        recomputeCourses()
    }

    fun hasCustomCoursePreferences(): Boolean =
        _extraIgnoredIds.value.isNotEmpty() ||
            _unignoredIds.value.isNotEmpty() ||
            _extraPriorityIds.value.isNotEmpty() ||
            _unprioritizedIds.value.isNotEmpty()

    fun resetCoursePersonalization() {
        session.extraIgnoredCourseIds = emptySet()
        session.unignoredCourseIds = emptySet()
        session.extraPriorityCourseIds = emptySet()
        session.unprioritizedCourseIds = emptySet()
        _extraIgnoredIds.value = emptySet()
        _unignoredIds.value = emptySet()
        _extraPriorityIds.value = emptySet()
        _unprioritizedIds.value = emptySet()
        recomputeCourses()
    }

    private fun recomputeCourses() {
        val raw = _allCourses.value
        _allCourses.value = applyCoursePreferences(
            courses = raw,
            extraIgnoredIds = _extraIgnoredIds.value,
            unignoredIds = _unignoredIds.value,
            extraPriorityIds = _extraPriorityIds.value,
            unprioritizedIds = _unprioritizedIds.value,
            includeIgnored = true,
        )
        _courses.value = applyCoursePreferences(
            courses = raw,
            extraIgnoredIds = _extraIgnoredIds.value,
            unignoredIds = _unignoredIds.value,
            extraPriorityIds = _extraPriorityIds.value,
            unprioritizedIds = _unprioritizedIds.value,
            includeIgnored = false,
        )
    }

    /** Fetches upcoming action events with Math, English CS, Science (Summer Upgrading Program) filtered out and HTML stripped. */
    suspend fun fetchCleanDeadlines(limit: Int = 30): List<CalendarEvent> = withContext(Dispatchers.IO) {
        val rawEvents = api.actionEventsByTimesort(limit * 2, 0)
            .optJSONArray("events")
            .orEmptyObjects()
            .map { CalendarEvent.fromJson(it) }
        rawEvents
            .filterNot { isEventIgnored(it) }
            .take(limit)
    }

    fun login(siteUrl: String, username: String, password: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            try {
                val base = MoodleApi.norm(siteUrl)
                val token = api.login(base, username, password)
                session.site = base
                session.token = token
                val info = api.siteInfo()
                session.userid = info.userid
                session.fullname = info.fullname
                session.siteName = info.sitename
                _siteInfo.value = info
                _isLoggedIn.value = true
                onResult(Result.success(Unit))
                loadCourses()
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun loginWithToken(siteUrl: String, token: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            try {
                val base = MoodleApi.norm(siteUrl)
                session.site = base
                session.token = token.trim()
                val info = api.siteInfo()
                session.userid = info.userid
                session.fullname = info.fullname
                session.siteName = info.sitename
                _siteInfo.value = info
                _isLoggedIn.value = true
                onResult(Result.success(Unit))
                loadCourses()
            } catch (e: Exception) {
                session.token = null
                onResult(Result.failure(e))
            }
        }
    }

    fun logout() {
        session.logout()
        _isLoggedIn.value = false
        _siteInfo.value = null
        _allCourses.value = emptyList()
        _courses.value = emptyList()
        _extraIgnoredIds.value = emptySet()
        _unignoredIds.value = emptySet()
        _extraPriorityIds.value = emptySet()
        _unprioritizedIds.value = emptySet()
        _target.value = Session.DEFAULT_TARGET
    }

    fun refreshSiteInfoAndCourses() {
        viewModelScope.launch {
            try { _siteInfo.value = api.siteInfo() } catch (e: Exception) { /* ignore */ }
            loadCourses()
        }
    }

    fun loadCourses() {
        viewModelScope.launch {
            _loadingCourses.value = true
            try {
                _allCourses.value = fetchAllEnrolledCourses(api, me)
                recomputeCourses()
            } catch (e: Exception) {
                _allCourses.value = emptyList()
                _courses.value = emptyList()
            } finally {
                _loadingCourses.value = false
                refreshEstimates(_courses.value, force = true)
            }
        }
    }

    fun refreshEstimates(courses: List<Course>, force: Boolean = false) {
        estimateJob?.cancel()
        if (courses.isEmpty() || me <= 0) return
        val targetValue = _target.value
        val ids = courses.map { it.id }.sorted()
        val key = "$targetValue:${ids.joinToString(",")}"
        if (!force && key == estimateCacheKey && ids.all { it in _courseEstimates.value }) return
        estimateCacheKey = key
        estimateJob = viewModelScope.launch {
            val target = targetValue.toDouble()
            val ordered = courses.sortedByDescending { isCoursePriority(it) }
            for (course in ordered) {
                val fraction = runCatching {
                    val report = analyze(course, target, useAi = false, refresh = false)
                    val overall = report.estimation.projectedAtCurrentPace ?: report.estimation.earnedTotal
                    (overall / 100.0).toFloat().coerceIn(0f, 1f)
                }.getOrNull() ?: continue
                _courseEstimates.value = _courseEstimates.value + (course.id to fraction)
            }
        }
    }

    suspend fun analyze(course: Course, target: Double, useAi: Boolean, refresh: Boolean): CourseReport =
        withContext(Dispatchers.IO) {
            CourseAnalysis.analyzeSingleCourse(
                api = api,
                course = course,
                me = me,
                target = target,
                useAi = useAi,
                refresh = refresh,
                cacheDir = cacheDir,
                ai = aiClient(),
                lang = uiSettings.value.language,
            )
        }

    suspend fun pingAi(): AiPingResult {
        val result = aiClient().ping()
        if (result.keyUsageUsd != null || result.keyRemainingUsd != null) {
            session.noteKeyUsage(result.keyUsageUsd, result.keyRemainingUsd)
            _aiSpend.value++
        }
        return result
    }

    fun saveAi(provider: String, key: String, model: String, url: String) {
        session.aiProvider = provider.trim().ifBlank { "off" }
        session.aiKey = cleanedAiKey(provider, key)
        session.aiModel = model.replace(Regex("[\\r\\n\\t]"), "").trim()
        session.aiUrl = url.replace(Regex("\\s+"), "")
    }

    fun setTarget(t: Float) {
        val snapped = GradeEngine.snapTarget(t)
        session.target = snapped
        _target.value = snapped
        refreshEstimates(_courses.value)
    }
    fun currentTarget(): Float = _target.value

    /** Session-only. Cold start after process death always uses the local script. */
    var analysisUseAi: Boolean = false
}
