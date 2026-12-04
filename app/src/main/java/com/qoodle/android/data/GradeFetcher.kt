package com.qoodle.android.data

import org.json.JSONObject

/** moodle.py fetch_course_grade_data + parse_percent_value wiring (with HTML stripping). */
class GradeFetcher(private val api: MoodleApi) {

    data class CourseGradeData(
        val items: List<GradeItem>,
        val moodleCourseTotal: MoodleCourseTotal?,
    )

    suspend fun fetchCourseGradeData(courseid: Long, me: Long): CourseGradeData {
        val g = try {
            api.gradeItems(courseid, me)
        } catch (e: Exception) {
            JSONObject()
        }
        val items = ArrayList<GradeItem>()
        var moodleCourseTotal: MoodleCourseTotal? = null
        val seenNames = HashSet<String>()

        for (ug in g.optJSONArray("usergrades").orEmptyObjects()) {
            for (it in ug.optJSONArray("gradeitems").orEmptyObjects()) {
                val itype = it.str("itemtype")
                val iname = HtmlText.inlineText(it.optString("itemname", ""))
                val pct = parsePercentValue(it)
                val gfmtClean = HtmlText.inlineText(it.optString("gradeformatted", "-")).ifBlank { "-" }
                val pfmtClean = HtmlText.inlineText(it.optString("percentageformatted", ""))

                if (itype == "course") {
                    moodleCourseTotal = MoodleCourseTotal(
                        gradeformatted = gfmtClean,
                        grademax = it.doubleOrNull("grademax"),
                        percentageformatted = pfmtClean,
                        percent = pct,
                    )
                    continue
                }
                if (itype == "category" || iname.isEmpty()) continue

                val cat = classifyItemCategory(iname, it.str("itemmodule"))
                val wRaw = it.doubleOrNull("weightraw")
                var wPct: Double? = null
                if (wRaw != null) {
                    wPct = if (wRaw <= 1.0) wRaw * 100.0 else wRaw
                } else if (it.has("weightformatted") && !it.isNull("weightformatted")) {
                    Regex("""(\d+(?:[.,]\d+)?)\s*%""").find(HtmlText.inlineText(it.optString("weightformatted")))
                        ?.let { m -> wPct = m.groupValues[1].replace(",", ".").toDoubleOrNull() }
                }

                items.add(
                    GradeItem(
                        id = it.longOrNull("id") ?: 0,
                        name = iname,
                        itemtype = itype,
                        itemmodule = it.str("itemmodule"),
                        category = cat,
                        graderaw = it.doubleOrNull("graderaw"),
                        gradeformatted = gfmtClean,
                        grademax = it.doubleOrNull("grademax"),
                        percentageformatted = pfmtClean,
                        percent = pct,
                        graded = pct != null,
                        moodleWeight = wPct,
                        duedate = null,
                    )
                )
                seenNames.add(iname.lowercase())
            }
        }

        // augment with not-yet-graded assignments from mod_assign_get_assignments
        try {
            val assignResp = api.assignments(courseid)
            for (crs in assignResp.optJSONArray("courses").orEmptyObjects()) {
                for (a in crs.optJSONArray("assignments").orEmptyObjects()) {
                    val aname = HtmlText.inlineText(a.optString("name", ""))
                    if (aname.isNotBlank() && aname.lowercase() !in seenNames) {
                        items.add(
                            GradeItem(
                                id = a.longOrNull("id") ?: 0,
                                name = aname,
                                itemtype = "mod",
                                itemmodule = "assign",
                                category = classifyItemCategory(aname, "assign"),
                                graderaw = null,
                                gradeformatted = "-",
                                grademax = a.doubleOrNull("grade") ?: 100.0,
                                percentageformatted = "",
                                percent = null,
                                graded = false,
                                moodleWeight = null,
                                duedate = a.longOrNull("duedate"),
                            )
                        )
                        seenNames.add(aname.lowercase())
                    }
                }
            }
        } catch (e: Exception) {
            // ignore
        }

        return CourseGradeData(items, moodleCourseTotal)
    }
}
