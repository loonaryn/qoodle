package com.qoodle.android.data

import kotlin.math.max
import kotlin.math.min

/** A syllabus-derived weight component (moodle.py components entries). */
data class WeightComponent(
    val category: String,
    val title: String,
    val weight: Double,
    val expectedCount: Int?,
    val dropLowest: Int,
)

/** One grade item (moodle.py items entries). */
data class GradeItem(
    val id: Long,
    val name: String,
    val itemtype: String,
    val itemmodule: String,
    val category: String,
    val graderaw: Double?,
    val gradeformatted: String,
    val grademax: Double?,
    val percentageformatted: String,
    val percent: Double?,
    val graded: Boolean,
    val moodleWeight: Double?,
    val duedate: Long?,
)

data class MoodleCourseTotal(
    val gradeformatted: String,
    val grademax: Double?,
    val percentageformatted: String,
    val percent: Double?,
)

data class CategoryStat(
    val category: String,
    val title: String,
    val weight: Double,
    val gradedCount: Int,
    val remainingCount: Int,
    val totalCount: Int,
    val avgPercent: Double?,
    val earnedWeight: Double,
    val playedWeight: Double,
    val remainingWeight: Double,
    val gradedItems: List<GradeItem>,
    val ungradedItems: List<GradeItem>,
)

data class Scenario(
    val label: String?,
    val detail: String,
    val hwPct: Double?,
    val finalPct: Double?,
    val feasible: Boolean,
    val hypothetical: Boolean = false,
)

data class Estimation(
    val earnedTotal: Double,
    val playedWeightTotal: Double,
    val remainingCwWeight: Double,
    val remainingFinalWeight: Double,
    val remainingTotalWeight: Double,
    val maxPossibleOverall: Double,
    val currentWeightedStanding: Double?,
    val projectedAtCurrentPace: Double?,
    val target: Double,
    val neededForTarget: Double,
    val categoryStats: List<CategoryStat>,
    val remainingCwNames: List<String>,
    val scenarios: List<Scenario>,
    val thresholds: Map<Int, String>,
)

/** moodle.py parse_percent_value. Returns percent 0..150 or null. */
fun parsePercentValue(it: org.json.JSONObject): Double? {
    val graw = it.doubleOrNull("graderaw")
    val gmax = it.doubleOrNull("grademax")
    val gmin = it.doubleOrNull("grademin") ?: 0.0
    if (graw != null && gmax != null) {
        if (gmax > gmin) return max(0.0, min(150.0, ((graw - gmin) / (gmax - gmin)) * 100.0))
    }
    val pfmt = it.optString("percentageformatted", "").trim()
    Regex("""(\d+(?:[.,]\d+)?)\s*%""").find(pfmt)?.let {
        return it.groupValues[1].replace(",", ".").toDoubleOrNull()
    }
    val gfmt = it.optString("gradeformatted", "").trim()
    if (gfmt.isNotBlank() && gfmt !in listOf("-", "—", "Empty", "")) {
        Regex("""(\d+(?:[.,]\d+)?)""").find(gfmt)?.let { m ->
            val v = m.groupValues[1].replace(",", ".").toDoubleOrNull()
            if (v != null && gmax != null && gmax > 0) return (v / gmax) * 100.0
        }
    }
    return null
}

private fun round2(x: Double): Double = kotlin.math.round(x * 100.0) / 100.0
private fun round1(x: Double): Double = kotlin.math.round(x * 10.0) / 10.0

object GradeEngine {

    /** moodle.py parse_syllabus_weights_heuristic. */
    fun parseSyllabusWeightsHeuristic(syllabusText: String): List<WeightComponent> {
        if (syllabusText.isBlank()) return emptyList()
        val targetText = extractGradingSectionWindow(syllabusText)
        val foundByCat = LinkedHashMap<String, MutableComponent>()

        val countRe = Regex(
            """(?:\b(\d{1,2})\s+(?:homework|assignment|problem\s*set|quiz|midterm|exam|test|lab)s?\b|""" +
                """(?:homework|assignment|problem\s*set|quiz(?:zes)?|midterm|exam|test|lab)s?(?:\s+\w+)?\s*\(\s*(\d{1,2})\b)""",
            RegexOption.IGNORE_CASE,
        )
        val eachRe = Regex("""\beach\b|\bкажд""", RegexOption.IGNORE_CASE)
        val dropLowestRe = Regex("""\bdrop\s+(?:the\s+)?lowest\b""", RegexOption.IGNORE_CASE)
        val pctRe = Regex("""(?<!\d)(\d{1,2}(?:\.\d+)?)\s*%""")
        val midtermNumRe = Regex("""\b(?:midterm|exam|test)\s*[123I]+\b""", RegexOption.IGNORE_CASE)
        val midtermTagRe = Regex("""\b(?:midterm|exam|test)\s*([123I]+)\b""", RegexOption.IGNORE_CASE)

        for (passIdx in 0..1) {
            val textBlock = if (passIdx == 0) targetText else syllabusText
            if (passIdx == 1 && foundByCat.values.sumOf { it.weight } >= 85.0) break
            for (rawLine in textBlock.split("\n")) {
                val line = rawLine.trim()
                if (line.isEmpty() || !line.contains("%") || line.length > 220) continue
                if (CatPatterns.LETTER_SCALE_OR_POLICY.containsMatchIn(line)) continue

                val pcts = pctRe.findAll(line).mapNotNull { it.groupValues[1].toDoubleOrNull() }
                    .filter { it in 1.0..75.0 }.toList()
                if (pcts.isEmpty()) continue

                // which categories appear on this line
                data class MC(val pos: Int, val cat: String, val label: String)
                val matchedCats = ArrayList<MC>()
                for (p in CatPatterns.ALL) {
                    p.regex.find(line)?.let { matchedCats.add(MC(it.range.first, p.category, it.value)) }
                }
                if (matchedCats.isEmpty()) continue
                matchedCats.sortBy { it.pos }

                val expCount = countRe.find(line)?.let {
                    (it.groupValues[1].ifBlank { it.groupValues[2] }).toIntOrNull()
                }
                val eachFlag = eachRe.containsMatchIn(line)
                val lineDrop = if (dropLowestRe.containsMatchIn(line)) 1 else 0

                if (matchedCats.size == 1) {
                    val cat = matchedCats[0].cat
                    var w = pcts.maxOrNull() ?: 0.0
                    if (eachFlag && expCount != null && pcts.size == 1 && w * expCount <= 60) w *= expCount
                    // multiple midterms on separate lines
                    if (cat == Category.MIDTERM && midtermNumRe.containsMatchIn(line)) {
                        val tag = midtermTagRe.find(line)?.groupValues?.get(1)
                        val prev = foundByCat[cat]
                        if (prev != null && tag != null && !prev.tags.contains(tag)) {
                            prev.weight += w
                            prev.tags.add(tag)
                            prev.expectedCount = prev.tags.size
                        } else if (prev == null) {
                            foundByCat[cat] = MutableComponent(cat, Category.title(cat), w, 1, 0, tag?.let { mutableSetOf(it) } ?: mutableSetOf())
                        }
                    } else {
                        if (!foundByCat.containsKey(cat)) {
                            foundByCat[cat] = MutableComponent(cat, Category.title(cat), w, expCount, lineDrop)
                        }
                    }
                } else if (matchedCats.size == pcts.size) {
                    for ((i, m) in matchedCats.withIndex()) {
                        if (!foundByCat.containsKey(m.cat)) {
                            foundByCat[m.cat] = MutableComponent(m.cat, Category.title(m.cat), pcts[i], null, 0)
                        }
                    }
                }
            }
        }

        // "drop lowest quiz / homework" rules
        if (foundByCat.containsKey(Category.QUIZ) &&
            Regex("""drop\s+(?:the\s+)?(?:(\d+|one|two)\s+)?lowest\s+quiz""", RegexOption.IGNORE_CASE).containsMatchIn(syllabusText)
        ) foundByCat[Category.QUIZ]?.dropLowest = 1
        if (foundByCat.containsKey(Category.HOMEWORK) &&
            Regex("""drop\s+(?:the\s+)?(?:(\d+|one|two)\s+)?lowest\s+(?:homework|assignment)""", RegexOption.IGNORE_CASE).containsMatchIn(syllabusText)
        ) foundByCat[Category.HOMEWORK]?.dropLowest = 1

        val components = Category.ORDER.mapNotNull { cat -> foundByCat[cat]?.toComponent() }
        val totalW = components.sumOf { it.weight }
        return if (totalW in 70.0..115.0 && components.size >= 2) components else emptyList()
    }

    /** moodle.py extract_Grading_section_window. */
    fun extractGradingSectionWindow(syllabusText: String): String {
        if (syllabusText.isBlank()) return ""
        val lines = syllabusText.split("\n")
        val headingRe = Regex(
            """(grading|assessment|evaluation|grade\s*breakdown|course\s*requirements|weight|distribution|final\s*grade|оценивани|система\s*оценок)""",
            RegexOption.IGNORE_CASE,
        )
        val pctRe = Regex("""\d+(?:\.\d+)?\s*%""")
        val bestWindows = ArrayList<Pair<Int, String>>()
        for (i in lines.indices) {
            if (headingRe.containsMatchIn(lines[i])) {
                val chunk = lines.subList(max(0, i - 2), min(lines.size, i + 40)).joinToString("\n")
                val pctCount = pctRe.findAll(chunk).count()
                if (pctCount >= 2) bestWindows.add(pctCount to chunk)
            }
        }
        if (bestWindows.isNotEmpty()) {
            bestWindows.sortByDescending { it.first }
            return bestWindows.take(3).joinToString("\n\n") { it.second }
        }
        return syllabusText
    }

    /** moodle.py build_moodle_gradebook_weights. */
    fun buildMoodleGradebookWeights(items: List<GradeItem>): List<WeightComponent> {
        val byCat = LinkedHashMap<String, Double>()
        for (it in items) {
            val w = it.moodleWeight
            if (w != null && w > 0) byCat[it.category] = (byCat[it.category] ?: 0.0) + w
        }
        val tot = byCat.values.sum()
        if (tot in 70.0..105.0 && byCat.size >= 2) {
            return byCat.map { (cat, w) -> WeightComponent(cat, Category.title(cat), round2(w), null, 0) }
        }
        return emptyList()
    }

    /** moodle.py build_default_weights. */
    fun buildDefaultWeights(courseName: String, items: List<GradeItem>): List<WeightComponent> {
        val presentCats = items.map { it.category }.toSet()
        val isCalcOrPhys = CoursePriority.CALC.containsMatchIn(courseName) || CoursePriority.PHYS.containsMatchIn(courseName)
        val base = ArrayList<WeightComponent>()
        if (isCalcOrPhys) {
            if (presentCats.contains(Category.LAB)) {
                base += WeightComponent(Category.HOMEWORK, Category.title(Category.HOMEWORK), 15.0, null, 0)
                base += WeightComponent(Category.QUIZ, Category.title(Category.QUIZ), 15.0, null, 0)
                base += WeightComponent(Category.LAB, Category.title(Category.LAB), 15.0, null, 0)
                base += WeightComponent(Category.MIDTERM, Category.title(Category.MIDTERM), 20.0, 1, 0)
                base += WeightComponent(Category.FINAL, Category.title(Category.FINAL), 35.0, 1, 0)
            } else {
                base += WeightComponent(Category.HOMEWORK, Category.title(Category.HOMEWORK), 20.0, null, 0)
                base += WeightComponent(Category.QUIZ, Category.title(Category.QUIZ), 15.0, null, 0)
                base += WeightComponent(Category.MIDTERM, Category.title(Category.MIDTERM), 25.0, 1, 0)
                base += WeightComponent(Category.FINAL, Category.title(Category.FINAL), 40.0, 1, 0)
            }
        } else {
            base += WeightComponent(Category.HOMEWORK, Category.title(Category.HOMEWORK), 25.0, null, 0)
            base += WeightComponent(Category.QUIZ, Category.title(Category.QUIZ), 15.0, null, 0)
            base += WeightComponent(Category.MIDTERM, Category.title(Category.MIDTERM), 25.0, 1, 0)
            base += WeightComponent(Category.FINAL, Category.title(Category.FINAL), 35.0, 1, 0)
        }
        val baseCats = base.map { it.category }.toSet()
        for (cat in presentCats) {
            if (cat !in baseCats && cat in Category.TITLES) {
                base += WeightComponent(cat, Category.title(cat), 10.0, null, 0)
            }
        }
        val tot = base.sumOf { it.weight }
        if (tot > 0 && kotlin.math.abs(tot - 100.0) > 0.01) {
            for (i in base.indices) {
                base[i] = base[i].copy(weight = round1((base[i].weight / tot) * 100.0))
            }
        }
        return base
    }

    /** moodle.py compute_course_estimation — full port. */
    fun computeCourseEstimation(
        courseName: String,
        items: List<GradeItem>,
        components: List<WeightComponent>,
        target: Double = 51.0,
        lang: AppLanguage = AppLanguage.RU,
    ): Estimation {
        fun t(ru: String, en: String) = if (lang == AppLanguage.EN) en else ru
        val itemsByCat = HashMap<String, MutableList<GradeItem>>()
        for (it in items) itemsByCat.getOrPut(it.category) { ArrayList() }.add(it)

        val compByCat = LinkedHashMap<String, WeightComponent>()
        for (c in components) {
            val existing = compByCat[c.category]
            if (existing != null) compByCat[c.category] = existing.copy(weight = existing.weight + c.weight)
            else compByCat[c.category] = c
        }

        // merge categories with graded items not explicitly in components
        val cats = itemsByCat.keys.toList()
        for (cat in cats) {
            if (!compByCat.containsKey(cat)) {
                val fallbackCat = if (compByCat.containsKey(Category.HOMEWORK)) Category.HOMEWORK
                else compByCat.keys.firstOrNull() ?: Category.OTHER
                if (compByCat.containsKey(fallbackCat) && fallbackCat != cat) {
                    val list = itemsByCat.getOrPut(fallbackCat) { ArrayList() }
                    list.addAll(itemsByCat[cat] ?: emptyList())
                    itemsByCat.remove(cat)
                }
            }
        }

        val totalSyllabusWeight = compByCat.values.sumOf { it.weight }
        val scale = if (totalSyllabusWeight > 0) 100.0 / totalSyllabusWeight else 1.0

        val categoryStats = ArrayList<CategoryStat>()
        var earnedTotal = 0.0
        var playedWeightTotal = 0.0
        var remainingCwWeight = 0.0
        var remainingFinalWeight = 0.0
        val remainingCwNames = ArrayList<String>()
        var futureConvertibleWeight = 0.0

        for (cat in Category.ORDER) {
            if (!compByCat.containsKey(cat)) continue
            val comp = compByCat[cat]!!
            val weight = round2(comp.weight * scale)
            val catItems = itemsByCat[cat] ?: emptyList()
            val gradedItems = catItems.filter { it.graded }
            val ungradedItems = catItems.filter { !it.graded }
            val scores = gradedItems.mapNotNull { it.percent }

            val dropN = comp.dropLowest
            val scoresSorted = if (dropN > 0 && scores.size > dropN) scores.sorted().drop(dropN) else scores
            val avgPct = if (scoresSorted.isNotEmpty()) scoresSorted.sum() / scoresSorted.size else null

            val nGraded = gradedItems.size
            val nUngraded = ungradedItems.size
            val expCount = comp.expectedCount
            val nTotal: Int
            val nRem: Int
            if (expCount != null && expCount > (nGraded + nUngraded)) {
                nTotal = expCount; nRem = nTotal - nGraded
            } else {
                nTotal = nGraded + nUngraded; nRem = nUngraded
            }

            val playedW: Double; val remW: Double; val earnedW: Double
            if (nTotal > 0 && nGraded > 0) {
                playedW = weight * (nGraded.toDouble() / nTotal)
                remW = weight * (nRem.toDouble() / nTotal)
                earnedW = playedW * ((avgPct ?: 0.0) / 100.0)
            } else if (nGraded == 0) {
                playedW = 0.0; remW = weight; earnedW = 0.0
            } else {
                playedW = weight; remW = 0.0; earnedW = weight * ((avgPct ?: 0.0) / 100.0)
            }

            earnedTotal += earnedW
            playedWeightTotal += playedW

            if (cat == Category.FINAL) {
                remainingFinalWeight += remW
            } else {
                remainingCwWeight += remW
                for (u in ungradedItems) remainingCwNames.add(u.name)
                if (remW > 0 && ungradedItems.isEmpty()) remainingCwNames.add("${comp.title} (+$nRem)")
                if (remW == 0.0 && (cat == Category.HOMEWORK || cat == Category.QUIZ) && nGraded > 0) {
                    futureConvertibleWeight += weight * 0.4
                }
            }

            categoryStats.add(
                CategoryStat(
                    category = cat,
                    title = comp.title,
                    weight = weight,
                    gradedCount = nGraded,
                    remainingCount = nRem,
                    totalCount = if (nTotal > 0) nTotal else (if (cat == Category.MIDTERM || cat == Category.FINAL) 1 else 0),
                    avgPercent = avgPct?.let { round2(it) },
                    earnedWeight = round2(earnedW),
                    playedWeight = round2(playedW),
                    remainingWeight = round2(remW),
                    gradedItems = gradedItems,
                    ungradedItems = ungradedItems,
                )
            )
        }

        val remainingTotalWeight = remainingCwWeight + remainingFinalWeight
        val maxPossibleOverall = earnedTotal + remainingTotalWeight

        val currentWeightedStanding = if (playedWeightTotal > 0) (earnedTotal / playedWeightTotal) * 100.0 else null
        val projectedAtCurrentPace = currentWeightedStanding?.let { earnedTotal + remainingTotalWeight * (it / 100.0) }

        val neededForTarget = max(0.0, target - earnedTotal)
        val scenarios = ArrayList<Scenario>()
        val targetStr = fmtG(target)

        if (earnedTotal >= target) {
            scenarios.add(
                Scenario(
                    label = t("Цель $targetStr% уже есть", "Target $targetStr% already met"),
                    detail = t("${f1(earnedTotal)}% в копилке", "${f1(earnedTotal)}% locked in"),
                    hwPct = null, finalPct = null, feasible = true,
                )
            )
        } else if (maxPossibleOverall < target - 1e-6) {
            scenarios.add(
                Scenario(
                    label = t("Максимум ${f1(maxPossibleOverall)}%", "Max ${f1(maxPossibleOverall)}%"),
                    detail = t("100% за оставшееся всё равно ниже $targetStr%", "100% on what's left still misses $targetStr%"),
                    hwPct = null, finalPct = null, feasible = false,
                )
            )
        } else if (remainingCwWeight > 0.1 && remainingFinalWeight > 0.1) {
            for (hwPct in listOf(100, 90, 80, 70, 60, 50, 0)) {
                val gainFromHw = remainingCwWeight * (hwPct / 100.0)
                val stillNeed = target - earnedTotal - gainFromHw
                val reqFinalPct = (stillNeed / remainingFinalWeight) * 100.0
                val feasible = reqFinalPct <= 100.0
                val shownFinal = if (reqFinalPct <= 0) 0.0 else if (feasible) round1(reqFinalPct) else null
                scenarios.add(
                    Scenario(
                        label = null,
                        detail = if (feasible) "${f1(shownFinal ?: 0.0)}%" else "—",
                        hwPct = hwPct.toDouble(),
                        finalPct = shownFinal,
                        feasible = feasible,
                    )
                )
            }
        } else if (remainingFinalWeight > 0.1) {
            val reqFinalPct = ((target - earnedTotal) / remainingFinalWeight) * 100.0
            scenarios.add(
                Scenario(
                    null,
                    t("Финал минимум ${f1(reqFinalPct)}%", "Final at least ${f1(reqFinalPct)}%"),
                    null,
                    round1(reqFinalPct),
                    reqFinalPct <= 100.0,
                )
            )
            if (futureConvertibleWeight > 0 && currentWeightedStanding != null) {
                val simHwCats = categoryStats.filter { (it.category == Category.HOMEWORK || it.category == Category.QUIZ) && it.gradedCount > 0 }
                if (simHwCats.isNotEmpty()) {
                    var simEarned = earnedTotal
                    var simRemCw = 0.0
                    for (sc in simHwCats) {
                        simEarned -= sc.earnedWeight * 0.5
                        simRemCw += sc.weight * 0.5
                    }
                    val simAfterHw = simEarned + simRemCw * 0.9
                    val simReqFinal = max(0.0, ((target - simAfterHw) / remainingFinalWeight) * 100.0)
                    scenarios.add(
                        Scenario(
                            label = t("Если впереди ещё работы", "If more work is still coming"),
                            detail = t("при 90% финал ~${f1(simReqFinal)}%", "at 90%, final ~${f1(simReqFinal)}%"),
                            hwPct = 90.0,
                            finalPct = round1(simReqFinal),
                            feasible = simReqFinal <= 100.0,
                            hypothetical = true,
                        )
                    )
                }
            }
        } else if (remainingCwWeight > 0.1) {
            val reqCwPct = ((target - earnedTotal) / remainingCwWeight) * 100.0
            scenarios.add(
                Scenario(
                    null,
                    t("Оставшееся в среднем ${f1(reqCwPct)}%", "Remaining work at ${f1(reqCwPct)}% avg"),
                    round1(reqCwPct),
                    null,
                    reqCwPct <= 100.0,
                )
            )
        }

        val thresholds = LinkedHashMap<Int, String>()
        for (th in listOf(51.0, 60.0, 70.0, 80.0, 90.0)) {
            val need = max(0.0, th - earnedTotal)
            val key = th.toInt()
            thresholds[key] = when {
                need <= 0 -> t("уже набрано, даже если остальное — 0", "already reached, even if the rest is 0")
                remainingTotalWeight <= 0 || need > remainingTotalWeight -> t("не дотянуть, максимум ${f1(maxPossibleOverall)}%", "impossible, max ${f1(maxPossibleOverall)}%")
                else -> t("нужно в среднем ${f1((need / remainingTotalWeight) * 100.0)}% за несданное", "need ${f1((need / remainingTotalWeight) * 100.0)}% average on what's left")
            }
        }

        return Estimation(
            earnedTotal = round2(earnedTotal),
            playedWeightTotal = round2(playedWeightTotal),
            remainingCwWeight = round2(remainingCwWeight),
            remainingFinalWeight = round2(remainingFinalWeight),
            remainingTotalWeight = round2(remainingTotalWeight),
            maxPossibleOverall = round2(maxPossibleOverall),
            currentWeightedStanding = currentWeightedStanding?.let { round2(it) },
            projectedAtCurrentPace = projectedAtCurrentPace?.let { round2(it) },
            target = target,
            neededForTarget = round2(neededForTarget),
            categoryStats = categoryStats,
            remainingCwNames = remainingCwNames,
            scenarios = scenarios,
            thresholds = thresholds,
        )
    }

    fun f1(x: Double): String = String.format(java.util.Locale.US, "%.1f", x)
    fun fmtG(x: Double): String {
        val r = round2(x)
        return if (r == r.toLong().toDouble()) r.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", r).trimEnd('0').trimEnd('.')
    }
    fun snapTarget(value: Float): Float = (kotlin.math.round(value * 2f) / 2f).coerceIn(30f, 100f)
}

private class MutableComponent(
    val category: String,
    val title: String,
    var weight: Double,
    var expectedCount: Int?,
    var dropLowest: Int,
    val tags: MutableSet<String> = mutableSetOf(),
) {
    fun toComponent() = WeightComponent(category, title, weight, expectedCount, dropLowest)
}
