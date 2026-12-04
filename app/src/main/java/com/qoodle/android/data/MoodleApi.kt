package com.qoodle.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.Inflater

/**
 * Full Moodle Web Services client.
 *
 * Mirrors the semantics of moodle.py:
 *   POST {site}/webservice/rest/server.php  wstoken=..&moodlewsrestformat=json&wsfunction=..&params..
 *   POST {site}/login/token.php             username&password&service=moodle_mobile_app
 *   download_file_bytes: append/replace token=.. on pluginfile URLs
 *   error shape {"exception":..,"errorcode":..,"message":..}
 */
class MoodleApi(private val session: Session) {

    private val site: String
        get() = session.site ?: throw MoodleException("nosite", "Не задан адрес Moodle-сайта")

    private val token: String
        get() = session.token ?: throw MoodleException("notoken", "Нет токена — выполните вход")

    // ------------------------------------------------------------------ http

    private fun httpPost(url: String, formBody: String, timeoutMs: Int, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        conn.outputStream.use { os -> OutputStreamWriter(os, Charsets.UTF_8).use { it.write(formBody) } }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""
        conn.disconnect()
        return body
    }

    private fun httpPostJson(url: String, jsonBody: String, timeoutMs: Int, headers: Map<String, String> = emptyMap()): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        conn.outputStream.use { os -> OutputStreamWriter(os, Charsets.UTF_8).use { it.write(jsonBody) } }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""
        conn.disconnect()
        return body
    }

    fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun formBody(params: List<Pair<String, String>>): String =
        params.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }

    // ------------------------------------------------------------------ login

    /** POST {site}/login/token.php — returns token or throws MoodleException. Password never persisted. */
    suspend fun login(siteUrl: String, username: String, password: String): String = withContext(Dispatchers.IO) {
        val base = norm(siteUrl)
        val body = formBody(
            listOf(
                "username" to username,
                "password" to password,
                "service" to Session.SERVICE,
            )
        )
        val raw = try {
            httpPost("$base/login/token.php", body, 30_000)
        } catch (e: Exception) {
            throw MoodleException("network", "Сеть: ${e.message} — сайт недоступен", 0)
        }
        val json = try { JSONObject(raw) } catch (e: Exception) {
            throw MoodleException("notjson", "Не JSON от Moodle: ${raw.take(300)}")
        }
        json.optString("token").takeIf { it.isNotBlank() }
            ?: throw MoodleException(
                json.optString("errorcode", "login"),
                json.optString("error", json.optString("message", "Не вышло: неверный пароль, выключен мобильный сервис или вход через SSO")),
            )
    }

    /** Probe whether token path is open (moodle.py cmd_probe). */
    suspend fun probe(siteUrl: String): String = withContext(Dispatchers.IO) {
        val base = norm(siteUrl)
        val raw = httpPost("$base/login/token.php", formBody(listOf("username" to "probe", "password" to "probe", "service" to Session.SERVICE)), 15_000)
        raw.take(600)
    }

    // ------------------------------------------------------------------ core call

    suspend fun call(fn: String, params: List<Pair<String, String>> = emptyList(), timeoutMs: Int = 45_000): Any =
        withContext(Dispatchers.IO) { callBlocking(fn, params, timeoutMs) }

    fun callBlocking(fn: String, params: List<Pair<String, String>> = emptyList(), timeoutMs: Int = 45_000): Any {
        val data = mutableListOf(
            "wstoken" to token,
            "moodlewsrestformat" to "json",
            "wsfunction" to fn,
        )
        data.addAll(params)
        val raw = httpPost("$site/webservice/rest/server.php", formBody(data), timeoutMs)
        return parseOrThrow(raw)
    }

    suspend fun callObject(fn: String, params: List<Pair<String, String>> = emptyList()): JSONObject {
        return when (val r = call(fn, params)) {
            is JSONObject -> r
            else -> throw MoodleException("notobject", "$fn не вернул объект")
        }
    }

    suspend fun callArray(fn: String, params: List<Pair<String, String>> = emptyList()): JSONArray {
        return when (val r = call(fn, params)) {
            is JSONArray -> r
            else -> JSONArray()
        }
    }

    private fun parseOrThrow(raw: String): Any {
        if (raw.isBlank()) return JSONObject()
        val parsed: Any = try {
            if (raw.trimStart().startsWith("[")) JSONArray(raw) else JSONObject(raw)
        } catch (e: Exception) {
            throw MoodleException("notjson", "Не JSON от Moodle: ${raw.take(300)}")
        }
        if (parsed is JSONObject && (parsed.has("exception") || parsed.has("errorcode"))) {
            val code = parsed.optString("errorcode")
            throw MoodleException(code, parsed.optString("message", parsed.optString("exception", "Moodle error")), 0)
        }
        return parsed
    }

    // ------------------------------------------------------------------ site

    suspend fun siteInfo(): SiteInfo = SiteInfo.fromJson(callObject("core_webservice_get_site_info"))

    // ------------------------------------------------------------------ courses

    suspend fun enrolledCoursesByClassification(classification: String): List<Course> {
        val r = callObject("core_course_get_enrolled_courses_by_timeline_classification", listOf("classification" to classification))
        val inProgress = classification == "inprogress"
        return r.optJSONArray("courses").orEmptyObjects().map { Course.fromJson(it, inProgress) }
    }

    suspend fun usersCourses(userid: Long): List<Course> =
        callArray("core_enrol_get_users_courses", listOf("userid" to userid.toString()))
            .orEmptyObjects().map { Course.fromJson(it) }

    suspend fun courseContents(courseid: Long): List<CourseSection> =
        callArray("core_course_get_contents", listOf("courseid" to courseid.toString()))
            .orEmptyObjects().map { CourseSection.fromJson(it) }

    suspend fun courseCategories(): JSONArray = callArray("core_course_get_categories")

    suspend fun searchCourses(query: String, page: Int = 0, perPage: Int = 50): JSONObject =
        callObject("core_course_search_courses", listOf("criterianame" to "search", "criteriavalue" to query, "page" to page.toString(), "perpage" to perPage.toString()))

    suspend fun enrolledUsers(courseid: Long): JSONArray =
        callArray("core_enrol_get_enrolled_users", listOf("courseid" to courseid.toString()))

    // ------------------------------------------------------------------ grades

    suspend fun gradeItems(courseid: Long, userid: Long): JSONObject =
        callObject("gradereport_user_get_grade_items", listOf("courseid" to courseid.toString(), "userid" to userid.toString()))

    suspend fun gradesTable(courseid: Long, userid: Long): JSONObject =
        callObject("gradereport_user_get_grades_table", listOf("courseid" to courseid.toString(), "userid" to userid.toString()))

    suspend fun overviewGrades(userid: Long): JSONArray =
        callArray("gradereport_overview_get_course_grades", listOf("userid" to userid.toString()))

    // ------------------------------------------------------------------ assignments

    suspend fun assignments(courseid: Long): JSONObject =
        callObject("mod_assign_get_assignments", listOf("courseids[0]" to courseid.toString()))

    suspend fun assignmentSubmissionStatus(assignid: Long, userid: Long = 0): JSONObject {
        val p = mutableListOf("assignid" to assignid.toString())
        if (userid > 0) p.add("userid" to userid.toString())
        return callObject("mod_assign_get_submission_status", p)
    }

    suspend fun assignSaveSubmission(assignid: Long, text: String?, itemid: Long? = null): JSONObject {
        val p = mutableListOf("assignid" to assignid.toString())
        if (text != null) {
            p.add("plugindata[onlinetext_editor][text]" to text)
            p.add("plugindata[onlinetext_editor][format]" to "1")
        }
        if (itemid != null) p.add("plugindata[files_filemanager]" to itemid.toString())
        return callObject("mod_assign_save_submission", p)
    }

    suspend fun assignSubmitForGrading(assignid: Long): JSONObject =
        callObject("mod_assign_submit_for_grading", listOf("assignid" to assignid.toString(), "acceptsubmissionstatement" to "1"))

    // ------------------------------------------------------------------ quiz

    suspend fun quizzes(courseid: Long): JSONObject =
        callObject("mod_quiz_get_quizzes_by_courses", listOf("courseids[0]" to courseid.toString()))

    suspend fun quizUserAttempts(quizid: Long, userid: Long, status: String = "all"): JSONObject =
        callObject("mod_quiz_get_user_attempts", listOf("quizid" to quizid.toString(), "userid" to userid.toString(), "status" to status))

    suspend fun quizAccessInformation(quizid: Long): JSONObject =
        callObject("mod_quiz_get_quiz_access_information", listOf("quizid" to quizid.toString()))

    suspend fun quizStartAttempt(quizid: Long, preflightData: List<Pair<String, String>> = emptyList()): JSONObject {
        val p = mutableListOf("quizid" to quizid.toString())
        preflightData.forEachIndexed { i, (k, v) ->
            p.add("preflightdata[$i][name]" to k); p.add("preflightdata[$i][value]" to v)
        }
        return callObject("mod_quiz_start_attempt", p)
    }

    suspend fun quizAttemptData(attemptid: Long, page: Int = -1): JSONObject =
        callObject("mod_quiz_get_attempt_data", listOf("attemptid" to attemptid.toString(), "page" to page.toString()))

    suspend fun quizSaveAttempt(attemptid: Long, answers: List<Pair<String, String>>): JSONObject {
        val p = mutableListOf("attemptid" to attemptid.toString())
        answers.forEachIndexed { i, (k, v) -> p.add("data[$i][name]" to k); p.add("data[$i][value]" to v) }
        return callObject("mod_quiz_save_attempt", p)
    }

    suspend fun quizProcessAttempt(attemptid: Long, answers: List<Pair<String, String>>, finish: Boolean = true): JSONObject {
        val p = mutableListOf("attemptid" to attemptid.toString(), "finishattempt" to if (finish) "1" else "0")
        answers.forEachIndexed { i, (k, v) -> p.add("data[$i][name]" to k); p.add("data[$i][value]" to v) }
        return callObject("mod_quiz_process_attempt", p)
    }

    suspend fun quizAttemptReview(attemptid: Long): JSONObject =
        callObject("mod_quiz_get_attempt_review", listOf("attemptid" to attemptid.toString()))

    suspend fun quizUserBestGrade(quizid: Long, userid: Long): JSONObject =
        callObject("mod_quiz_get_user_best_grade", listOf("quizid" to quizid.toString(), "userid" to userid.toString()))

    // ------------------------------------------------------------------ forum

    suspend fun forums(courseid: Long): JSONArray =
        callArray("mod_forum_get_forums_by_courses", listOf("courseids[0]" to courseid.toString()))

    suspend fun forumDiscussions(forumid: Long, page: Int = 0, perPage: Int = 50, sortOrder: String = "timemodified_desc"): JSONObject =
        callObject(
            "mod_forum_get_forum_discussions",
            listOf("forumid" to forumid.toString(), "page" to page.toString(), "perpage" to perPage.toString(), "sortorder" to sortOrder),
        )

    suspend fun discussionPosts(discussionid: Long): JSONObject =
        callObject("mod_forum_get_discussion_posts", listOf("discussionid" to discussionid.toString()))

    suspend fun forumAddDiscussion(forumid: Long, subject: String, message: String): JSONObject =
        callObject("mod_forum_add_discussion", listOf("forumid" to forumid.toString(), "subject" to subject, "message" to message))

    suspend fun forumAddPost(postid: Long, subject: String, message: String): JSONObject =
        callObject("mod_forum_add_discussion_post", listOf("postid" to postid.toString(), "subject" to subject, "message" to message))

    // ------------------------------------------------------------------ calendar

    suspend fun actionEventsByTimesort(limitnum: Int = 50, timesortfrom: Long = 0, timesortto: Long = 0): JSONObject {
        val p = mutableListOf("limitnum" to limitnum.toString(), "timesortfrom" to timesortfrom.toString())
        if (timesortto > 0) p.add("timesortto" to timesortto.toString())
        return callObject("core_calendar_get_action_events_by_timesort", p)
    }

    suspend fun calendarEvents(courseids: List<Long> = emptyList(), timestart: Long = 0, timeend: Long = 0, limitnum: Int = 100): JSONObject {
        val p = mutableListOf("options[userevents]" to "1", "options[siteevents]" to "1", "options[limitnum]" to limitnum.toString())
        if (timestart > 0) p.add("options[timestart]" to timestart.toString())
        if (timeend > 0) p.add("options[timeend]" to timeend.toString())
        courseids.forEachIndexed { i, id -> p.add("events[courseids][$i]" to id.toString()) }
        return callObject("core_calendar_get_calendar_events", p)
    }

    // ------------------------------------------------------------------ messaging

    suspend fun conversations(userid: Long, limitnum: Int = 50): JSONObject =
        callObject("core_message_get_conversations", listOf("userid" to userid.toString(), "limitnum" to limitnum.toString()))

    suspend fun conversationMessages(userid: Long, conversationid: Long, limitnum: Int = 100): JSONObject =
        callObject("core_message_get_conversation_messages", listOf("currentuserid" to userid.toString(), "conversationid" to conversationid.toString(), "limitnum" to limitnum.toString()))

    suspend fun sendInstantMessage(touserid: Long, text: String): JSONArray =
        callArray(
            "core_message_send_instant_messages",
            listOf("messages[0][touserid]" to touserid.toString(), "messages[0][text]" to text),
        )

    suspend fun unreadConversationsCount(userid: Long): Int =
        try { callObject("core_message_get_unread_conversations_count", listOf("userid" to userid.toString())).optInt("unreadcount", 0) } catch (e: Exception) { 0 }

    suspend fun markAllMessagesRead(userid: Long, conversationid: Long = 0): Boolean =
        try { call("core_message_mark_all_messages_as_read", listOf("useridto" to userid.toString(), "conversationid" to conversationid.toString())); true } catch (e: Exception) { false }

    // ------------------------------------------------------------------ notifications

    suspend fun notifications(userid: Long, limitnum: Int = 50): JSONObject =
        callObject("core_notification_get_notifications", listOf("useridto" to userid.toString(), "limitnum" to limitnum.toString(), "offset" to "0"))

    suspend fun markNotificationRead(notificationid: Long): Boolean =
        try { call("core_notification_mark_notification_read", listOf("notificationid" to notificationid.toString())); true } catch (e: Exception) { false }

    suspend fun markAllNotificationsRead(userid: Long): Boolean =
        try { call("core_notification_mark_all_notifications_as_read", listOf("useridto" to userid.toString(), "timecreatedto" to "0")); true } catch (e: Exception) { false }

    // ------------------------------------------------------------------ completion

    suspend fun activitiesCompletion(courseid: Long, userid: Long): JSONObject =
        callObject("core_completion_get_activities_completion_status", listOf("courseid" to courseid.toString(), "userid" to userid.toString()))

    suspend fun updateActivityCompletion(cmid: Long, completed: Boolean): Boolean =
        try { call("core_completion_update_activity_completion_status", listOf("cmid" to cmid.toString(), "completed" to if (completed) "1" else "0")); true } catch (e: Exception) { false }

    suspend fun courseCompletion(courseid: Long, userid: Long): JSONObject =
        callObject("core_completion_get_course_completion_status", listOf("courseid" to courseid.toString(), "userid" to userid.toString()))

    // ------------------------------------------------------------------ misc user

    suspend fun userByField(field: String, value: String): JSONArray =
        callArray("core_user_get_users_by_field", listOf("field" to field, "values[0]" to value))

    suspend fun userPreferences(userid: Long, name: String = ""): JSONObject =
        callObject("core_user_get_user_preferences", listOf("userid" to userid.toString(), "name" to name))

    suspend fun userBadges(userid: Long): JSONObject =
        callObject("core_badges_get_user_badges", listOf("userid" to userid.toString()))

    suspend fun courseUserProfiles(courseid: Long, userids: List<Long>): JSONArray {
        val p = mutableListOf("courseid" to courseid.toString())
        userids.forEachIndexed { i, id -> p.add("userlist[$i][userid]" to id.toString()); p.add("userlist[$i][courseid]" to courseid.toString()) }
        return callArray("core_user_get_course_user_profiles", p)
    }

    suspend fun competencyListCourse(courseid: Long): JSONArray =
        callArray("core_competency_list_course_competencies", listOf("courseid" to courseid.toString()))

    // ------------------------------------------------------------------ syllabus pieces

    suspend fun modPages(courseid: Long): JSONObject =
        callObject("mod_page_get_pages_by_courses", listOf("courseids[0]" to courseid.toString()))

    suspend fun modResources(courseid: Long): JSONObject =
        callObject("mod_resource_get_resources_by_courses", listOf("courseids[0]" to courseid.toString()))

    // ------------------------------------------------------------------ autologin webview

    suspend fun autologinKey(): JSONObject? =
        try { callObject("tool_mobile_get_autologin_key") } catch (e: Exception) { null }

    // ------------------------------------------------------------------ download

    /** Port of moodle.py download_file_bytes: strip existing token, append token. */
    suspend fun downloadFile(fileurl: String, timeoutMs: Int = 45_000): ByteArray = withContext(Dispatchers.IO) {
        val url = injectToken(fileurl)
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs; readTimeout = timeoutMs
            setRequestProperty("User-Agent", USER_AGENT)
        }
        conn.inputStream.use { it.readBytes() }
    }

    fun injectToken(fileurl: String): String {
        val qIndex = fileurl.indexOf('?')
        val base = if (qIndex >= 0) fileurl.substring(0, qIndex) else fileurl
        val query = if (qIndex >= 0) fileurl.substring(qIndex + 1) else ""
        val kept = query.split('&').filter { it.isNotBlank() && !it.startsWith("token=") }
        val newQuery = (kept + "token=${encode(token)}").joinToString("&")
        val fragIndex = base.indexOf('#')
        val baseNoFrag = if (fragIndex >= 0) base.substring(0, fragIndex) else base
        val frag = if (fragIndex >= 0) base.substring(fragIndex) else ""
        return "$baseNoFrag?$newQuery$frag"
    }

    fun fileUrlWithToken(fileurl: String): String = injectToken(fileurl)

    companion object {
        const val USER_AGENT = "moodle-cli/2.0"

        /** moodle.py norm(): strip, rstrip '/', prepend https:// if no scheme. */
        fun norm(url: String): String {
            val u = url.trim().trimEnd('/')
            return if (u.startsWith("http://") || u.startsWith("https://")) u else "https://$u"
        }

        /** Inflate a raw zlib/deflate stream (port helper for PDF fallback). */
        fun inflate(data: ByteArray, rawDeflate: Boolean): ByteArray? {
            return try {
                val inflater = Inflater(rawDeflate)
                inflater.setInput(data)
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (!inflater.finished()) {
                    val n = inflater.inflate(buf)
                    if (n == 0) break
                    out.write(buf, 0, n)
                }
                inflater.end()
                out.toByteArray()
            } catch (e: Exception) { null }
        }
    }
}
