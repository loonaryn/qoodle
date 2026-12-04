package com.qoodle.android.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Persists Moodle site + web-service token in app-private storage.
 * Password is NEVER stored. (Mirrors moodle.py: token in ~/.moodle-config.json, password not saved.)
 */
class Session(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("qoodle_session", Context.MODE_PRIVATE)

    var site: String?
        get() = prefs.getString(KEY_SITE, null)?.takeIf { it.isNotBlank() }
        set(v) = prefs.edit().putString(KEY_SITE, v).apply()

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
        set(v) = prefs.edit().putString(KEY_TOKEN, v).apply()

    var userid: Long
        get() = prefs.getLong(KEY_USERID, 0)
        set(v) = prefs.edit().putLong(KEY_USERID, v).apply()

    var fullname: String?
        get() = prefs.getString(KEY_FULLNAME, null)
        set(v) = prefs.edit().putString(KEY_FULLNAME, v).apply()

    var siteName: String?
        get() = prefs.getString(KEY_SITENAME, null)
        set(v) = prefs.edit().putString(KEY_SITENAME, v).apply()

    var target: Float
        get() = GradeEngine.snapTarget(prefs.getFloat(KEY_TARGET, DEFAULT_TARGET))
        set(v) = prefs.edit().putFloat(KEY_TARGET, GradeEngine.snapTarget(v)).apply()

    var aiProvider: String
        get() = prefs.getString(KEY_AI_PROVIDER, "") ?: ""
        set(v) = prefs.edit().putString(KEY_AI_PROVIDER, v).apply()

    var aiKey: String
        get() = prefs.getString(KEY_AI_KEY, "") ?: ""
        set(v) = prefs.edit().putString(KEY_AI_KEY, v).apply()

    var aiModel: String
        get() = prefs.getString(KEY_AI_MODEL, "") ?: ""
        set(v) = prefs.edit().putString(KEY_AI_MODEL, v).apply()

    var aiUrl: String
        get() = prefs.getString(KEY_AI_URL, "") ?: ""
        set(v) = prefs.edit().putString(KEY_AI_URL, v).apply()

    private val spendPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("qoodle_ai_spend", Context.MODE_PRIVATE)

    val aiKeyUsageUsd: Double? get() = spendPrefs.getString(KEY_KEY_USAGE, null)?.toDoubleOrNull()
    val aiKeyRemainingUsd: Double? get() = spendPrefs.getString(KEY_KEY_LEFT, null)?.toDoubleOrNull()
    val aiLocalSpendUsd: Double get() = spendPrefs.getString(KEY_LOCAL_SPEND, null)?.toDoubleOrNull() ?: 0.0
    val aiRequestCount: Int get() = spendPrefs.getInt(KEY_REQUESTS, 0)

    fun noteAiRequest(cost: Double) {
        spendPrefs.edit()
            .putString(KEY_LOCAL_SPEND, (aiLocalSpendUsd + cost.coerceAtLeast(0.0)).toString())
            .putInt(KEY_REQUESTS, aiRequestCount + 1)
            .apply()
    }

    fun noteKeyUsage(usage: Double?, remaining: Double?) {
        spendPrefs.edit().apply {
            if (usage != null) putString(KEY_KEY_USAGE, usage.toString())
            if (remaining != null) putString(KEY_KEY_LEFT, remaining.toString()) else remove(KEY_KEY_LEFT)
        }.apply()
    }

    var extraIgnoredCourseIds: Set<Long>
        get() = getLongSet(KEY_IGNORED_COURSES)
        set(v) = putLongSet(KEY_IGNORED_COURSES, v)

    var unignoredCourseIds: Set<Long>
        get() = getLongSet(KEY_UNIGNORED_COURSES)
        set(v) = putLongSet(KEY_UNIGNORED_COURSES, v)

    var extraPriorityCourseIds: Set<Long>
        get() = getLongSet(KEY_PRIORITY_COURSES)
        set(v) = putLongSet(KEY_PRIORITY_COURSES, v)

    var unprioritizedCourseIds: Set<Long>
        get() = getLongSet(KEY_UNPRIORITIZED_COURSES)
        set(v) = putLongSet(KEY_UNPRIORITIZED_COURSES, v)

    private fun getLongSet(key: String): Set<Long> =
        (prefs.getStringSet(key, emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toSet()

    private fun putLongSet(key: String, value: Set<Long>) {
        prefs.edit().putStringSet(key, value.map { it.toString() }.toSet()).apply()
    }

    val isLoggedIn: Boolean get() = !site.isNullOrBlank() && !token.isNullOrBlank()

    fun logout() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val DEFAULT_SITE = "https://ucasaslms.org"
        const val SERVICE = "moodle_mobile_app"
        const val DEFAULT_TARGET = 51.0f
        private const val KEY_SITE = "site"
        private const val KEY_TOKEN = "token"
        private const val KEY_USERID = "userid"
        private const val KEY_FULLNAME = "fullname"
        private const val KEY_SITENAME = "sitename"
        private const val KEY_TARGET = "target"
        private const val KEY_AI_PROVIDER = "ai_provider"
        private const val KEY_AI_KEY = "ai_key"
        private const val KEY_AI_MODEL = "ai_model"
        private const val KEY_AI_URL = "ai_url"
        private const val KEY_KEY_USAGE = "key_usage_usd"
        private const val KEY_KEY_LEFT = "key_remaining_usd"
        private const val KEY_LOCAL_SPEND = "local_spend_usd"
        private const val KEY_REQUESTS = "request_count"
        private const val KEY_IGNORED_COURSES = "extra_ignored_courses"
        private const val KEY_UNIGNORED_COURSES = "unignored_courses"
        private const val KEY_PRIORITY_COURSES = "extra_priority_courses"
        private const val KEY_UNPRIORITIZED_COURSES = "unprioritized_courses"
    }
}
