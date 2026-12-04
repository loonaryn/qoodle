package com.qoodle.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** moodle.py syllabus discovery + reading (find_and_read_syllabus). */
object Syllabus {

    val SYLLABUS_HIGH = Regex(
        """(syllabus|силлабус|силабус|course\s*outline|course\s*guide|course\s*policy|""" +
            """course\s*description|course\s*info|программа\s*курса|описание\s*курса|""" +
            """grading\s*policy|assessment\s*policy)""",
        RegexOption.IGNORE_CASE,
    )
    val SYLLABUS_EXCLUDE = Regex(
        """(lecture\s*\d|slide|week\s*[2-9]|week\s*1\d|homework\s*\d|hw\s*\d|""" +
            """assignment\s*\d|problem\s*set\s*\d|quiz\s*\d|midterm\s*exam|solution|""" +
            """answer\s*key|rubric|lab\s*\d|tutorial\s*\d|chapter\s*\d)""",
        RegexOption.IGNORE_CASE,
    )
    val GRADING_TEXT_HINT = Regex(
        """(grading|assessment|evaluation|grade\s+breakdown|course\s+grade|""" +
            """final\s+exam|midterm|homework|quiz|weight|percentage|оценив|силлабус)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val ALLOWED_EXT = listOf(".pdf", ".docx", ".doc", ".html", ".htm", ".txt")
    private val CTYPE_OK = setOf("file", "content", "")

    data class Candidate(
        val score: Int,
        val secName: String,
        val modName: String,
        val modType: String,
        val filename: String,
        val fileurl: String,
    )

    data class SyllabusResult(
        val found: Boolean,
        val source: String,
        val text: String,
        val candidates: List<Candidate>,
    )

    /**
     * @param cacheDir directory for caching syllabus text (moodle.py CACHE_DIR). Pass null to disable.
     */
    suspend fun findAndReadSyllabus(
        api: MoodleApi,
        courseid: Long,
        refresh: Boolean = false,
        cacheDir: File? = null,
    ): SyllabusResult = withContext(Dispatchers.IO) {
        val cacheFile = cacheDir?.let { File(it.apply { mkdirs() }, "syllabus_course_$courseid.txt") }
        if (cacheFile != null && cacheFile.exists() && !refresh) {
            val cached = try { cacheFile.readText(Charsets.UTF_8) } catch (e: Exception) { "" }
            if (cached.isNotBlank()) return@withContext SyllabusResult(true, "cache", cached, emptyList())
        }

        val tokenOk = true
        val sections: List<CourseSection> = try {
            api.courseContents(courseid)
        } catch (e: Exception) {
            return@withContext SyllabusResult(false, "ошибка доступа к курсу: ${e.message}", "", emptyList())
        }

        val fileCandidates = ArrayList<Candidate>()
        val inlineTexts = ArrayList<Pair<String, String>>()

        for ((secIdx, sec) in sections.withIndex()) {
            val secName = sec.name.ifBlank { "Section $secIdx" }
            val secSummary = HtmlText.htmlToText(sec.summary)
            if (secSummary.isNotBlank() && (SYLLABUS_HIGH.containsMatchIn(secName) || GRADING_TEXT_HINT.containsMatchIn(secSummary))) {
                if (secSummary.contains("%")) inlineTexts.add("Секция «$secName» (описание)" to secSummary)
            }

            for (mod in sec.modules) {
                val modName = mod.name
                val modDesc = HtmlText.htmlToText(mod.description)
                if (modDesc.isNotBlank() && modDesc.contains("%") &&
                    (SYLLABUS_HIGH.containsMatchIn(modName) || GRADING_TEXT_HINT.containsMatchIn(modDesc))
                ) inlineTexts.add("$modName (описание)" to modDesc)

                for (content in mod.contents) {
                    val ctype = content.type
                    val fname = content.filename
                    val furl = content.fileurl ?: continue
                    if (ctype !in CTYPE_OK) continue
                    val lowFn = fname.lowercase()
                    if (ALLOWED_EXT.none { lowFn.endsWith(it) }) continue

                    var score = 0
                    val combined = "$secName $modName $fname"
                    if (SYLLABUS_HIGH.containsMatchIn(modName) || SYLLABUS_HIGH.containsMatchIn(fname)) score += 100
                    else if (SYLLABUS_HIGH.containsMatchIn(secName)) score += 60
                    if (secIdx == 0) score += 25 else if (secIdx == 1) score += 10
                    if (lowFn.endsWith(".pdf")) score += 10 else if (lowFn.endsWith(".docx")) score += 8
                    if (SYLLABUS_EXCLUDE.containsMatchIn(combined) && score < 100) score -= 80

                    if (score > 0) {
                        fileCandidates.add(Candidate(score, secName, modName, mod.modname, fname, furl))
                    }
                }
            }
        }

        // mod_page_get_pages_by_courses
        try {
            val pagesResp = api.modPages(courseid)
            for (pg in pagesResp.optJSONArray("pages").orEmptyObjects()) {
                val pgName = pg.optString("name", "Page")
                val pgText = HtmlText.htmlToText(pg.optString("content", ""))
                if (pgText.isNotBlank() && (SYLLABUS_HIGH.containsMatchIn(pgName) || (pgText.contains("%") && GRADING_TEXT_HINT.containsMatchIn(pgText)))) {
                    inlineTexts.add("Страница «$pgName»" to pgText)
                }
            }
        } catch (e: Exception) { /* ignore */ }

        fileCandidates.sortWith(compareByDescending<Candidate> { it.score }.thenBy { it.filename })

        val collected = ArrayList<String>()
        val chosen = ArrayList<String>()

        for (cand in fileCandidates.take(4)) {
            if (collected.isNotEmpty() && cand.score < 80) break
            try {
                val rawBytes = api.downloadFile(cand.fileurl)
                val txt = TextExtract.extractBytesToText(rawBytes, cand.filename).trim()
                if (txt.isNotBlank()) {
                    val srcLabel = "${cand.modName} (${cand.filename})"
                    collected.add("=== $srcLabel ===\n$txt")
                    chosen.add(srcLabel)
                    if (cand.score >= 100 && txt.contains("%")) break
                }
            } catch (e: Exception) { /* continue */ }
        }

        for ((srcLabel, itxt) in inlineTexts) {
            collected.add("=== $srcLabel ===\n$itxt")
            chosen.add(srcLabel)
        }

        val fullText = collected.joinToString("\n\n").trim()
        val result = SyllabusResult(
            found = fullText.isNotBlank(),
            source = if (chosen.isNotEmpty()) chosen.joinToString(", ") else "силлабус не найден в файлах курса",
            text = fullText,
            candidates = fileCandidates.take(6),
        )
        if (fullText.isNotBlank() && cacheFile != null) {
            try { cacheFile.writeText(fullText, Charsets.UTF_8) } catch (e: Exception) { /* ignore */ }
        }
        result
    }
}
