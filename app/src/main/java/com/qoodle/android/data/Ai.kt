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

/** moodle.py AI integration (Gemini / OpenRouter / OpenAI / Ollama / LM Studio / custom). */
class AiClient(
    provider: String,
    apiKey: String,
    model: String,
    baseUrl: String,
    private val onSpend: (Double) -> Unit = {},
) {
    private val provider = provider.trim()
    private val apiKey = cleanedAiKey(provider, apiKey)
    private val model = model.replace(Regex("[\\r\\n\\t]"), "").trim()
    private val baseUrl = baseUrl.replace(Regex("\\s+"), "")
    val enabled: Boolean get() = provider.isNotBlank() && provider != "off"

    /** Returns (text, label) or (null, error). */
    suspend fun call(systemPrompt: String, userPrompt: String, timeoutMs: Int = 45_000, maxTokens: Int? = null): Pair<String?, String?> =
        withContext(Dispatchers.IO) {
            if (!enabled) return@withContext null to "off"
            val prov = provider.lowercase().trim()
            try {
                when (prov) {
                    "gemini" -> {
                        if (apiKey.isBlank()) return@withContext null to "no_key"
                        val m = model.ifBlank { "gemini-2.5-flash-lite" }
                        val url = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent?key=$apiKey"
                        val gen = JSONObject().put("temperature", 0.1)
                        if (maxTokens != null) gen.put("maxOutputTokens", maxTokens)
                        val payload = JSONObject()
                            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))))
                            .put("generationConfig", gen)
                        val resp = postJson(url, payload.toString(), emptyMap(), timeoutMs)
                        errorOf(resp.json, resp.raw)?.let { return@withContext null to it }
                        val cands = resp.json.optJSONArray("candidates")
                        if (cands != null && cands.length() > 0) {
                            val parts = cands.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                            val text = (0 until (parts?.length() ?: 0)).joinToString("") { parts!!.getJSONObject(it).optString("text", "") }.trim()
                            if (text.isNotBlank()) text to "Gemini ($m)" else null to (errorOf(resp.json, resp.raw) ?: "empty")
                        } else null to (errorOf(resp.json, resp.raw) ?: "empty")
                    }

                    "ollama" -> {
                        var base = (baseUrl.ifBlank { "http://127.0.0.1:11434" }).trimEnd('/')
                        if (base.endsWith("/v1")) base = base.removeSuffix("/v1")
                        val m = model.ifBlank { "ornith-40k:latest" }
                        val payload = JSONObject()
                            .put("model", m)
                            .put("messages", JSONArray()
                                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                                .put(JSONObject().put("role", "user").put("content", userPrompt)))
                            .put("stream", false)
                            .put("options", JSONObject().put("temperature", 0.1).apply { if (maxTokens != null) put("num_predict", maxTokens) })
                        val resp = postJson("$base/api/chat", payload.toString(), emptyMap(), timeoutMs)
                        errorOf(resp.json, resp.raw)?.let { return@withContext null to it }
                        val msg = resp.json.optJSONObject("message")?.optString("content", "")?.trim() ?: ""
                        if (msg.isNotBlank()) msg to "Ollama ($m)" else null to "empty"
                    }

                    "openrouter", "openai", "lmstudio", "custom" -> {
                        val url: String; val m: String
                        when (prov) {
                            "openrouter" -> { url = chatUrl(baseUrl.ifBlank { "https://openrouter.ai/api/v1" }); m = model.ifBlank { "google/gemini-2.5-flash-lite" } }
                            "lmstudio" -> { url = chatUrl(baseUrl.ifBlank { "http://127.0.0.1:1234/v1" }); m = model.ifBlank { "local-model" } }
                            "custom" -> {
                                if (baseUrl.isBlank()) return@withContext null to "no_url"
                                if (model.isBlank()) return@withContext null to "no_model"
                                url = chatUrl(baseUrl)
                                m = model
                            }
                            else -> { url = chatUrl(baseUrl.ifBlank { "https://api.openai.com/v1" }); m = model.ifBlank { "gpt-4o-mini" } }
                        }
                        if (prov in setOf("openrouter", "openai") && apiKey.isBlank()) return@withContext null to "no_key"
                        if (prov == "openrouter") openRouterKeyIssue(apiKey)?.let { return@withContext null to it }
                        val headers = buildMap {
                            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
                            if (prov == "openrouter") {
                                put("HTTP-Referer", "https://qoodle.app")
                                put("X-Title", "Qoodle")
                            }
                        }
                        val payload = JSONObject()
                            .put("model", m)
                            .put("messages", JSONArray()
                                .put(JSONObject().put("role", "system").put("content", systemPrompt))
                                .put(JSONObject().put("role", "user").put("content", userPrompt)))
                            .put("temperature", 0.1)
                        if (maxTokens != null) payload.put("max_tokens", maxTokens)
                        val resp = postJson(url, payload.toString(), headers, timeoutMs)
                        errorOf(resp.json, resp.raw)?.let { return@withContext null to it }
                        noteSpend(resp.json)
                        val choices = resp.json.optJSONArray("choices")
                        if (choices != null && choices.length() > 0) {
                            val text = choices.getJSONObject(0).optJSONObject("message")?.optString("content", "")?.trim() ?: ""
                            if (text.isNotBlank()) text to "$prov ($m)" else null to "empty"
                        } else null to (errorOf(resp.json, resp.raw) ?: "empty")
                    }

                    else -> null to "off"
                }
            } catch (e: Exception) {
                null to redactSecrets(e.message ?: "error")
            }
        }

    /** Tiny request so a saved key/model can be checked without opening a course. */
    suspend fun ping(): AiPingResult {
        val prov = provider.lowercase().trim()
        if (!enabled || prov.isBlank() || prov == "off") return AiPingResult(false, 0, null, "off")
        val started = System.currentTimeMillis()
        if (prov == "openrouter") return pingOpenRouter(started)
        val (text, labelOrError) = call("Reply with exactly OK.", "ping", 15_000, maxTokens = 8)
        val ms = System.currentTimeMillis() - started
        return if (!text.isNullOrBlank()) AiPingResult(true, ms, labelOrError, "OK")
        else AiPingResult(false, ms, null, explainAiError(labelOrError ?: "empty"))
    }

    private suspend fun pingOpenRouter(started: Long): AiPingResult = withContext(Dispatchers.IO) {
        val issue = openRouterKeyIssue(apiKey)
        if (issue != null) {
            AiPingResult(false, 0, null, issue)
        } else {
            val base = (baseUrl.ifBlank { "https://openrouter.ai/api/v1" }).trimEnd('/')
            try {
                val resp = getJson(
                    "$base/key",
                    mapOf(
                        "Authorization" to "Bearer $apiKey",
                        "HTTP-Referer" to "https://qoodle.app",
                        "X-Title" to "Qoodle",
                    ),
                    15_000,
                )
                val ms = System.currentTimeMillis() - started
                val err = errorOf(resp.json, resp.raw)
                if (err != null || resp.code !in 200..299) {
                    AiPingResult(false, ms, null, explainAiError(err ?: "HTTP ${resp.code}"))
                } else {
                    val data = resp.json.optJSONObject("data")
                val label = data?.optString("label", "")?.ifBlank { null }
                val usage = data?.doubleOrNull("usage")
                val remaining = data?.doubleOrNull("limit_remaining")
                AiPingResult(true, ms, label ?: "OpenRouter", "OK", usage, remaining)
                }
            } catch (e: Exception) {
                AiPingResult(false, System.currentTimeMillis() - started, null, explainAiError(e.message ?: "error"))
            }
        }
    }

    private fun chatUrl(base: String): String {
        val trimmed = base.trim().trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    private fun getJson(url: String, headers: Map<String, String>, timeoutMs: Int): HttpJson =
        exchange("GET", url, null, headers, timeoutMs)

    private fun postJson(url: String, body: String, headers: Map<String, String>, timeoutMs: Int): HttpJson =
        exchange("POST", url, body, headers, timeoutMs)

    private fun exchange(method: String, url: String, body: String?, headers: Map<String, String>, timeoutMs: Int): HttpJson {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = timeoutMs; readTimeout = timeoutMs; doOutput = body != null
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", MoodleApi.USER_AGENT)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        if (body != null) conn.outputStream.use { os -> OutputStreamWriter(os, Charsets.UTF_8).use { it.write(body) } }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val raw = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { r -> r.readText() } } ?: ""
        conn.disconnect()
        val json = runCatching { if (raw.isBlank()) JSONObject() else JSONObject(raw) }
            .getOrElse { JSONObject().put("error", JSONObject().put("message", raw.take(240).ifBlank { "HTTP $code" })) }
        if (code !in 200..299 && errorOf(json, raw) == null) {
            json.put("error", JSONObject().put("message", "HTTP $code"))
        }
        return HttpJson(code, json, raw)
    }

    private fun errorOf(json: JSONObject, raw: String): String? {
        json.optJSONObject("error")?.let { err ->
            val msg = err.optString("message", "").ifBlank { err.optString("status", "") }
            if (msg.isNotBlank()) return redactSecrets(msg)
        }
        val flat = json.optString("error", "")
        if (flat.isNotBlank() && flat != "null" && !flat.trim().startsWith("{")) return redactSecrets(flat)
        if (raw.isBlank()) return null
        return null
    }

    private fun noteSpend(json: JSONObject) {
        val cost = json.optJSONObject("usage")?.doubleOrNull("cost") ?: 0.0
        onSpend(cost)
    }

    private fun JSONObject.doubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key).takeIf { !it.isNaN() }
    }

    private data class HttpJson(val code: Int, val json: JSONObject, val raw: String)
}

private val OPENROUTER_KEY = Regex("sk-or-v1-[0-9a-fA-F]{64}")

/** Keeps one real credential. A double paste used to glue two keys into one, and OpenRouter answered "User not found". */
fun cleanedAiKey(provider: String, raw: String): String {
    val compact = raw.replace(Regex("\\s+"), "")
    if (provider.trim().lowercase() != "openrouter") return compact
    return OPENROUTER_KEY.find(compact)?.value ?: compact
}

fun openRouterKeyIssue(key: String): String? {
    if (key.isBlank()) return "no_key"
    if (OPENROUTER_KEY.matches(key)) return null
    return if (key.startsWith("sk-or-")) "bad_or_key:${key.length}" else "not_or_key"
}

fun explainAiError(raw: String): String {
    val text = redactSecrets(raw)
    val lower = text.lowercase()
    return when {
        lower.contains("user not found") -> "unknown_key"
        lower.contains("no cookie auth") || lower.contains("no api key") -> "no_key"
        lower.contains("not an openrouter") -> "not_or_key"
        else -> text
    }
}

fun redactSecrets(text: String): String =
    text.replace(Regex("Bearer\\s+\\S+"), "Bearer …")
        .replace(Regex("sk-[A-Za-z0-9_\\-]+"), "sk-…")
        .replace(Regex("[\\r\\n]+"), " ")
        .trim()
        .take(180)

data class AiPingResult(
    val ok: Boolean,
    val latencyMs: Long,
    val label: String?,
    val detail: String,
    val keyUsageUsd: Double? = null,
    val keyRemainingUsd: Double? = null,
)

/** moodle.py ai_extract_syllabus_weights. */
object AiSyllabus {

    val CATEGORIES = Category.TITLES.keys

    suspend fun extractWeights(
        ai: AiClient,
        courseName: String,
        syllabusText: String,
        itemNames: List<String>,
        lang: AppLanguage = AppLanguage.RU,
    ): Pair<AiParsed?, String?> {
        if (syllabusText.isBlank()) return null to null
        val summaryLang = if (lang == AppLanguage.EN) "English" else "Russian"
        val sysPrompt =
            "You are an academic syllabus parser. Extract the exact course grading breakdown percentages from the syllabus text. " +
                "Map each component to one of these standard category keys: " +
                "'homework', 'quiz', 'midterm', 'lab', 'project', 'participation', 'final', 'other'. " +
                "Return ONLY valid JSON with this structure: " +
                "{\"components\": [{\"category\": \"homework\", \"title\": \"Homework\", \"weight\": 20.0, \"expected_count\": 6, \"drop_lowest\": 0}], " +
                "\"passing_grade\": 51.0, \"min_final_score\": null, \"summary\": \"One short syllabus rule in $summaryLang\"}"
        val userPrompt =
            "Course: $courseName\n" +
                "Current Moodle gradebook item names: ${JSONArray(itemNames).toString()}\n\n" +
                "Syllabus text (truncated):\n${syllabusText.take(14000)}"
        val (raw, label) = ai.call(sysPrompt, userPrompt, 35_000)
        if (raw == null) return null to label
        val m = Regex("""\{.*\}""", RegexOption.DOT_MATCHES_ALL).find(raw) ?: return null to label
        return try {
            val parsed = JSONObject(m.value)
            val comps = parsed.optJSONArray("components")
            val valid = ArrayList<WeightComponent>()
            if (comps != null) for (i in 0 until comps.length()) {
                val c = comps.getJSONObject(i)
                var cat = (c.optString("category", "other")).lowercase().trim()
                if (cat !in CATEGORIES) cat = classifyItemCategory(c.optString("title", ""))
                val w = c.doubleOrNull("weight") ?: 0.0
                if (w > 0) valid.add(
                    WeightComponent(
                        category = cat,
                        title = c.optString("title", Category.title(cat)).ifBlank { Category.title(cat) },
                        weight = w,
                        expectedCount = c.longOrNull("expected_count")?.toInt(),
                        dropLowest = c.intOr("drop_lowest", 0),
                    )
                )
            }
            if (valid.sumOf { it.weight } >= 70) {
                val summary = parsed.optStrOrNull("summary") ?: parsed.optStrOrNull("summary_ru")
                AiParsed(valid, parsed.optDouble("passing_grade", 51.0), summary, parsed) to label
            } else null to label
        } catch (e: Exception) {
            null to label
        }
    }

    data class AiParsed(
        val components: List<WeightComponent>,
        val passingGrade: Double,
        val summary: String?,
        val raw: JSONObject,
    )

    /** moodle.py ai_generate_course_advice. */
    suspend fun generateCourseAdvice(
        ai: AiClient,
        courseName: String,
        syllabusSource: String,
        syllabusText: String,
        est: Estimation,
        target: Double,
    ): Pair<String?, String?> {
        val sysPrompt =
            "Ты — умный студенческий ИИ-ассистент. На основе текста Syllabus, текущих оценок из Moodle и точного математического расчёта " +
                "дай короткий, конкретный и бодрый вердикт на русском языке (4-6 предложений): " +
                "1) Какой сейчас Estimated Course Overall и сколько железных процентов уже в кармане. " +
                "2) Конкретный план, как набрать ${GradeEngine.fmtG(target)}% к финалу (на сколько % сдать конкретные оставшиеся домашки/квизы и на сколько % сдать финал). " +
                "3) Есть ли в силлабусе особые условия (например, минимальный балл за финал, drop lowest quiz, бонусы). " +
                "Не придумывай свои числа — используй точные цифры из переданного расчёта."
        val payload = JSONObject()
            .put("course", courseName)
            .put("syllabus_source", syllabusSource)
            .put("earned_total_pct", est.earnedTotal)
            .put("played_weight_pct", est.playedWeightTotal)
            .put("estimated_overall_current_pace_pct", est.projectedAtCurrentPace ?: JSONObject.NULL)
            .put("max_possible_pct", est.maxPossibleOverall)
            .put("remaining_coursework_weight_pct", est.remainingCwWeight)
            .put("remaining_final_weight_pct", est.remainingFinalWeight)
            .put("remaining_items", JSONArray(est.remainingCwNames))
            .put("categories", JSONArray(est.categoryStats.map {
                JSONObject()
                    .put("title", it.title).put("weight", it.weight)
                    .put("graded", "${it.gradedCount}/${it.totalCount}")
                    .put("avg_percent", it.avgPercent ?: JSONObject.NULL)
                    .put("earned_weight", it.earnedWeight)
            }))
            .put("scenarios_for_target", JSONArray(est.scenarios.map { it.detail }))
            .put("syllabus_excerpt", GradeEngine.extractGradingSectionWindow(syllabusText).take(3500))
        return ai.call(sysPrompt, payload.toString(1), 35_000)
    }
}
