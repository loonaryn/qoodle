package com.qoodle.android.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** moodle.py analyze_single_course — full pipeline. */
data class CourseReport(
    val courseId: Long,
    val courseName: String,
    val shortname: String,
    val priorityRank: Int,
    val priorityLabel: String,
    val syllabusFound: Boolean,
    val syllabusSource: String,
    val syllabusText: String,
    val weightsSource: String,
    val components: List<WeightComponent>,
    val items: List<GradeItem>,
    val moodleCourseTotal: MoodleCourseTotal?,
    val estimation: Estimation,
    val aiModel: String?,
    val aiNotes: String?,
    val aiAdvice: String?,
)

object CourseAnalysis {

    suspend fun analyzeSingleCourse(
        api: MoodleApi,
        course: Course,
        me: Long,
        target: Double = 51.0,
        useAi: Boolean = true,
        refresh: Boolean = false,
        cacheDir: File? = null,
        ai: AiClient? = null,
        lang: AppLanguage = AppLanguage.RU,
    ): CourseReport {
        fun src(ru: String, en: String) = if (lang == AppLanguage.EN) en else ru
        val cid = course.id
        val cname = course.fullname.ifBlank { "Course $cid" }
        val (priRank, priLabel) = coursePriorityTag(course.fullname, course.shortname, course.inProgress)

        val fetcher = GradeFetcher(api)
        val gradeData = fetcher.fetchCourseGradeData(cid, me)
        val items = gradeData.items
        val moodleTotal = gradeData.moodleCourseTotal

        val syllabusInfo = Syllabus.findAndReadSyllabus(api, cid, refresh, cacheDir)

        var weightsSource = ""
        var components = emptyList<WeightComponent>()
        var aiNotes: String? = null
        var aiLabel: String? = null

        if (useAi && syllabusInfo.found && ai != null && ai.enabled) {
            val textHash = syllabusInfo.text.take(14000).hashCode().toString()
            val cached = if (!refresh) loadCachedAiWeights(cacheDir, cid, textHash) else null
            val (aiParsed, lbl) = if (cached != null) {
                cached to src("сохранено", "saved")
            } else {
                val fresh = AiSyllabus.extractWeights(ai, cname, syllabusInfo.text, items.map { it.name }, lang)
                if (fresh.first != null) saveCachedAiWeights(cacheDir, cid, textHash, fresh.first!!)
                fresh
            }
            aiLabel = lbl
            if (aiParsed != null && aiParsed.components.isNotEmpty()) {
                components = aiParsed.components
                weightsSource = src("Силлабус, ИИ ($aiLabel)", "Syllabus, AI ($aiLabel)") + ": ${syllabusInfo.source}"
                aiNotes = aiParsed.summary
            }
        }

        if (components.isEmpty() && syllabusInfo.found) {
            components = GradeEngine.parseSyllabusWeightsHeuristic(syllabusInfo.text)
            if (components.isNotEmpty()) weightsSource = src("Силлабус, авто-парсер", "Syllabus, local parser") + ": ${syllabusInfo.source}"
        }

        if (components.isEmpty()) {
            components = GradeEngine.buildMoodleGradebookWeights(items)
            if (components.isNotEmpty()) weightsSource = src("Веса из журнала Moodle", "Moodle gradebook weights")
        }

        if (components.isEmpty()) {
            components = GradeEngine.buildDefaultWeights(cname, items)
            weightsSource = if (syllabusInfo.found)
                src("Шаблон: проценты в «${syllabusInfo.source}» не распознаны", "Template: percents in “${syllabusInfo.source}” were not recognized")
            else
                src("Шаблон: силлабус ещё не загружен", "Template: syllabus is not uploaded yet")
        }

        val estimation = GradeEngine.computeCourseEstimation(cname, items, components, target, lang)

        val aiAdvice: String? = null

        return CourseReport(
            courseId = cid,
            courseName = cname,
            shortname = course.shortname,
            priorityRank = priRank,
            priorityLabel = priLabel,
            syllabusFound = syllabusInfo.found,
            syllabusSource = syllabusInfo.source,
            syllabusText = syllabusInfo.text,
            weightsSource = weightsSource,
            components = components,
            items = items,
            moodleCourseTotal = moodleTotal,
            estimation = estimation,
            aiModel = aiLabel,
            aiNotes = aiNotes,
            aiAdvice = aiAdvice,
        )
    }

    /** Syllabi do not change, so a successful AI weight parse is reused until refresh. */
    private fun loadCachedAiWeights(cacheDir: File?, courseId: Long, textHash: String): AiSyllabus.AiParsed? {
        val file = cacheDir?.let { File(it, "ai_weights_$courseId.json") } ?: return null
        if (!file.isFile) return null
        return try {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            if (json.optString("hash") != textHash) return null
            val comps = json.optJSONArray("components") ?: return null
            val valid = ArrayList<WeightComponent>(comps.length())
            for (i in 0 until comps.length()) {
                val c = comps.getJSONObject(i)
                val weight = c.optDouble("weight", 0.0)
                if (weight <= 0.0) continue
                valid.add(
                    WeightComponent(
                        category = c.optString("category", "other"),
                        title = c.optString("title", ""),
                        weight = weight,
                        expectedCount = if (c.isNull("expected_count")) null else c.optInt("expected_count"),
                        dropLowest = c.optInt("drop_lowest", 0),
                    ),
                )
            }
            if (valid.isEmpty()) null
            else AiSyllabus.AiParsed(
                components = valid,
                passingGrade = json.optDouble("passing_grade", 51.0),
                summary = json.optString("summary").ifBlank { null },
                raw = json,
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun saveCachedAiWeights(cacheDir: File?, courseId: Long, textHash: String, parsed: AiSyllabus.AiParsed) {
        val dir = cacheDir ?: return
        try {
            dir.mkdirs()
            val comps = JSONArray()
            for (c in parsed.components) {
                comps.put(
                    JSONObject()
                        .put("category", c.category)
                        .put("title", c.title)
                        .put("weight", c.weight)
                        .put("expected_count", c.expectedCount ?: JSONObject.NULL)
                        .put("drop_lowest", c.dropLowest),
                )
            }
            val json = JSONObject()
                .put("hash", textHash)
                .put("passing_grade", parsed.passingGrade)
                .put("summary", parsed.summary ?: "")
                .put("components", comps)
            File(dir, "ai_weights_$courseId.json").writeText(json.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            /* a failed write just means the next open asks AI again */
        }
    }
}

/** Filters and sorts courses according to search query and user priority/ignore preferences. */
fun filterCourses(
    courses: List<Course>,
    query: String?,
    priorityOnly: Boolean = false,
    extraIgnoredIds: Set<Long> = emptySet(),
    unignoredIds: Set<Long> = emptySet(),
    extraPriorityIds: Set<Long> = emptySet(),
    unprioritizedIds: Set<Long> = emptySet(),
): List<Course> {
    var out = courses.filterNot { IgnoredCourses.isIgnoredCourse(it, extraIgnoredIds, unignoredIds) }
    if (priorityOnly) {
        out = out.filter { CoursePriority.isPriorityCourse(it, extraPriorityIds, unprioritizedIds) }
    }
    if (!query.isNullOrBlank()) {
        val q = query.trim().lowercase()
        val aliases = mutableListOf(q)
        when (q) {
            "calc", "калкулус", "калькулус", "матан" -> aliases.addAll(listOf("calculus", "mathematics"))
            "phys", "физика", "физ" -> aliases.addAll(listOf("physics", "phys"))
        }
        out = out.filter { c ->
            val hay = "${c.id} ${c.fullname} ${c.shortname}".lowercase()
            aliases.any { hay.contains(it) }
        }
    }
    return out
}

/** Fetches all enrolled courses across timeline classifications without stripping ignored courses. */
suspend fun fetchAllEnrolledCourses(api: MoodleApi, me: Long?): List<Course> {
    val byId = LinkedHashMap<Long, Course>()
    for (cls in listOf("inprogress", "all", "past", "future")) {
        try {
            for (c in api.enrolledCoursesByClassification(cls)) {
                val existing = byId[c.id]
                val mergedInProgress = c.inProgress || (existing?.inProgress == true)
                byId[c.id] = (existing ?: c).copy(inProgress = mergedInProgress)
            }
        } catch (e: Exception) { /* ignore */ }
    }
    if (me != null && me > 0) {
        try {
            for (c in api.usersCourses(me)) {
                val existing = byId[c.id]
                if (existing == null) byId[c.id] = c
                else byId[c.id] = existing.copy(inProgress = existing.inProgress || c.inProgress)
            }
        } catch (e: Exception) { /* ignore */ }
    }
    return byId.values.toList()
}

fun applyCoursePreferences(
    courses: List<Course>,
    extraIgnoredIds: Set<Long> = emptySet(),
    unignoredIds: Set<Long> = emptySet(),
    extraPriorityIds: Set<Long> = emptySet(),
    unprioritizedIds: Set<Long> = emptySet(),
    includeIgnored: Boolean = false,
): List<Course> {
    val base = if (includeIgnored) courses else courses.filterNot {
        IgnoredCourses.isIgnoredCourse(it, extraIgnoredIds, unignoredIds)
    }
    return base.sortedWith(
        compareBy(
            {
                coursePriorityTag(
                    it.fullname, it.shortname, it.inProgress, it.id,
                    extraPriorityIds, unprioritizedIds, extraIgnoredIds, unignoredIds,
                ).first
            },
            { if (it.inProgress) 0 else 1 },
            { it.fullname.lowercase() },
        )
    )
}

/** moodle.py get_all_courses — merge timeline classifications + enrolled, filter ignored, sort by priority. */
suspend fun getAllCourses(
    api: MoodleApi,
    me: Long?,
    extraIgnoredIds: Set<Long> = emptySet(),
    unignoredIds: Set<Long> = emptySet(),
    extraPriorityIds: Set<Long> = emptySet(),
    unprioritizedIds: Set<Long> = emptySet(),
): List<Course> = applyCoursePreferences(
    courses = fetchAllEnrolledCourses(api, me),
    extraIgnoredIds = extraIgnoredIds,
    unignoredIds = unignoredIds,
    extraPriorityIds = extraPriorityIds,
    unprioritizedIds = unprioritizedIds,
)
