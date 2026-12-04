package com.qoodle.android.data

import org.json.JSONArray
import org.json.JSONObject

/** Lightweight Moodle model classes + JSON parsing helpers (with HTML stripping). */

fun JSONObject.str(key: String, def: String = ""): String =
    if (has(key) && !isNull(key)) optString(key, def).ifBlank { def } else def

fun JSONObject.optStrOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

fun JSONObject.longOrNull(key: String): Long? =
    if (has(key) && !isNull(key)) {
        when (val v = opt(key)) {
            is Number -> v.toLong()
            is String -> v.toLongOrNull()
            else -> null
        }
    } else null

fun JSONObject.intOr(key: String, def: Int = 0): Int = longOrNull(key)?.toInt() ?: def

fun JSONObject.doubleOrNull(key: String): Double? =
    if (has(key) && !isNull(key)) {
        when (val v = opt(key)) {
            is Number -> v.toDouble()
            is String -> v.replace(",", ".").toDoubleOrNull()
            else -> null
        }
    } else null

fun JSONObject.boolOr(key: String, def: Boolean = false): Boolean =
    if (has(key) && !isNull(key)) {
        when (val v = opt(key)) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            is String -> v.equals("true", true) || v == "1"
            else -> def
        }
    } else def

fun JSONArray?.orEmptyObjects(): List<JSONObject> {
    if (this == null) return emptyList()
    val out = ArrayList<JSONObject>(length())
    for (i in 0 until length()) optJSONObject(i)?.let { out.add(it) }
    return out
}

data class SiteInfo(
    val userid: Long,
    val fullname: String,
    val sitename: String,
    val siteurl: String,
    val release: String,
    val version: String,
    val username: String,
    val userpictureurl: String,
    val functions: List<String>,
    val downloadfiles: Boolean,
    val uploadfiles: Boolean,
    val raw: JSONObject,
) {
    companion object {
        fun fromJson(o: JSONObject) = SiteInfo(
            userid = o.longOrNull("userid") ?: 0,
            fullname = HtmlText.inlineText(o.str("fullname")),
            sitename = HtmlText.inlineText(o.str("sitename")),
            siteurl = o.str("siteurl"),
            release = o.str("release"),
            version = o.str("version"),
            username = o.str("username"),
            userpictureurl = o.str("userpictureurl"),
            functions = o.optJSONArray("functions").orEmptyObjects().mapNotNull { it.optStrOrNull("name") },
            downloadfiles = o.boolOr("downloadfiles", true),
            uploadfiles = o.boolOr("uploadfiles", true),
            raw = o,
        )
    }
}

data class Course(
    val id: Long,
    val fullname: String,
    val shortname: String,
    val displayname: String,
    val category: Long,
    val summary: String,
    val progress: Double?,
    val completed: Boolean,
    val startDate: Long,
    val endDate: Long,
    val lastAccess: Long,
    val inProgress: Boolean,
    val isFavourite: Boolean,
    val hidden: Boolean,
    val image: String?,
    val courseImage: String?,
    val raw: JSONObject,
) {
    val name: String get() = displayname.ifBlank { fullname }

    companion object {
        fun fromJson(o: JSONObject, inProgress: Boolean = false) = Course(
            id = o.longOrNull("id") ?: 0,
            fullname = HtmlText.inlineText(o.str("fullname")),
            shortname = HtmlText.inlineText(o.str("shortname")),
            displayname = HtmlText.inlineText(o.str("displayname")),
            category = o.longOrNull("category") ?: 0,
            summary = HtmlText.htmlToText(o.str("summary")),
            progress = o.doubleOrNull("progress"),
            completed = o.boolOr("completed", false),
            startDate = o.longOrNull("startdate") ?: 0,
            endDate = o.longOrNull("enddate") ?: 0,
            lastAccess = o.longOrNull("lastaccess") ?: o.longOrNull("timemodified") ?: 0,
            inProgress = inProgress || o.boolOr("inprogress", false),
            isFavourite = o.boolOr("isfavourite", false),
            hidden = o.boolOr("hidden", false),
            image = o.optJSONArray("overviewfiles").orEmptyObjects().firstOrNull()?.optStrOrNull("fileurl")
                ?: o.optStrOrNull("courseimage"),
            courseImage = o.optStrOrNull("courseimage"),
            raw = o,
        )
    }
}

data class CourseSection(
    val id: Long,
    val name: String,
    val section: Int,
    val summary: String,
    val visible: Boolean,
    val modules: List<CourseModule>,
) {
    companion object {
        fun fromJson(o: JSONObject) = CourseSection(
            id = o.longOrNull("id") ?: 0,
            name = HtmlText.inlineText(o.str("name")),
            section = o.intOr("section", 0),
            summary = o.str("summary"),
            visible = o.boolOr("visible", true),
            modules = o.optJSONArray("modules").orEmptyObjects().map { CourseModule.fromJson(it) },
        )
    }
}

data class CourseModule(
    val id: Long,
    val instance: Long,
    val name: String,
    val modname: String,
    val url: String?,
    val description: String,
    val visible: Boolean,
    val completion: Int,
    val completionData: JSONObject?,
    val contents: List<ModuleContent>,
    val dates: List<ModuleDate>,
    val raw: JSONObject,
) {
    companion object {
        fun fromJson(o: JSONObject) = CourseModule(
            id = o.longOrNull("id") ?: 0,
            instance = o.longOrNull("instance") ?: 0,
            name = HtmlText.inlineText(o.str("name")),
            modname = o.str("modname"),
            url = o.optStrOrNull("url"),
            description = o.str("description"),
            visible = o.boolOr("visible", true),
            completion = o.intOr("completion", 0),
            completionData = o.optJSONObject("completiondata"),
            contents = o.optJSONArray("contents").orEmptyObjects().map { ModuleContent.fromJson(it) },
            dates = o.optJSONArray("dates").orEmptyObjects().map { ModuleDate.fromJson(it) },
            raw = o,
        )
    }
}

data class ModuleContent(
    val type: String,
    val filename: String,
    val fileurl: String?,
    val filesize: Long,
    val mimetype: String,
    val timemodified: Long,
    val content: String?,
    val raw: JSONObject,
) {
    companion object {
        fun fromJson(o: JSONObject) = ModuleContent(
            type = o.str("type"),
            filename = HtmlText.inlineText(o.str("filename")),
            fileurl = o.optStrOrNull("fileurl"),
            filesize = o.longOrNull("filesize") ?: 0,
            mimetype = o.str("mimetype"),
            timemodified = o.longOrNull("timemodified") ?: 0,
            content = o.optStrOrNull("content"),
            raw = o,
        )
    }
}

data class ModuleDate(val label: String, val timestamp: Long, val dataid: String) {
    companion object {
        fun fromJson(o: JSONObject) = ModuleDate(HtmlText.inlineText(o.str("label")), o.longOrNull("timestamp") ?: 0, o.str("dataid"))
    }
}

data class CalendarEvent(
    val id: Long,
    val name: String,
    val description: String,
    val timestart: Long,
    val timeduration: Long,
    val timemodified: Long,
    val eventtype: String,
    val courseid: Long,
    val courseName: String,
    val courseShortname: String,
    val instance: Long,
    val modulename: String,
    val activityname: String,
    val url: String?,
    val formattedtime: String,
    val actionName: String?,
    val actionUrl: String?,
    val overdue: Boolean,
    val raw: JSONObject,
) {
    companion object {
        fun fromJson(o: JSONObject): CalendarEvent {
            val action = o.optJSONObject("action")
            val courseObj = o.optJSONObject("course")
            val cid = o.longOrNull("courseid") ?: courseObj?.longOrNull("id") ?: 0L
            val cname = HtmlText.inlineText(courseObj?.str("fullname") ?: o.str("coursename"))
            val cshort = HtmlText.inlineText(courseObj?.str("shortname") ?: "")
            return CalendarEvent(
                id = o.longOrNull("id") ?: 0,
                name = HtmlText.inlineText(o.str("name")),
                description = HtmlText.htmlToText(o.str("description")),
                timestart = o.longOrNull("timestart") ?: 0,
                timeduration = o.longOrNull("timeduration") ?: 0,
                timemodified = o.longOrNull("timemodified") ?: 0,
                eventtype = o.str("eventtype"),
                courseid = cid,
                courseName = cname,
                courseShortname = cshort,
                instance = o.longOrNull("instance") ?: 0,
                modulename = o.str("modulename"),
                activityname = HtmlText.inlineText(o.str("activityname")),
                url = o.optStrOrNull("url"),
                formattedtime = HtmlText.inlineText(o.str("formattedtime")),
                actionName = action?.optStrOrNull("name")?.let { HtmlText.inlineText(it) },
                actionUrl = action?.optStrOrNull("url"),
                overdue = action?.boolOr("overdue", false) ?: false,
                raw = o,
            )
        }
    }
}

class MoodleException(
    val errorcode: String,
    message: String,
    val httpCode: Int = 0,
) : Exception(message)
