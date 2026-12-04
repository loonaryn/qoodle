package com.qoodle.android.data

/** Grade categories (mirrors moodle.py CATEGORY_ORDER / CATEGORY_TITLES / CAT_PATTERNS). */

object Category {
    const val HOMEWORK = "homework"
    const val QUIZ = "quiz"
    const val MIDTERM = "midterm"
    const val LAB = "lab"
    const val PROJECT = "project"
    const val PARTICIPATION = "participation"
    const val FINAL = "final"
    const val OTHER = "other"

    val ORDER = listOf(HOMEWORK, QUIZ, MIDTERM, LAB, PROJECT, PARTICIPATION, FINAL, OTHER)

    val TITLES = mapOf(
        HOMEWORK to "Домашки / Assignments",
        QUIZ to "Квизы / Quizzes",
        MIDTERM to "Мидтермы / Midterm Exams",
        LAB to "Лабораторные / Labs",
        PROJECT to "Проекты и презентации / Projects",
        PARTICIPATION to "Посещаемость и активность / Participation",
        FINAL to "Финальный экзамен / Final Exam",
        OTHER to "Прочие работы / Other",
    )

    fun title(cat: String): String = TITLES[cat] ?: cat

    fun short(cat: String): String = when (cat) {
        HOMEWORK -> "ДЗ/Assign"
        QUIZ -> "Quiz"
        MIDTERM -> "Midterm"
        LAB -> "Lab"
        PROJECT -> "Project"
        PARTICIPATION -> "Particip"
        FINAL -> "FINAL"
        else -> "Other"
    }
}

data class CatPattern(val category: String, val regex: Regex)

object CatPatterns {
    val FINAL = Regex(
        """\b(final\s*exam(?:ination)?|final\s*test|final\s*assessment|""" +
            """comprehensive\s*final|cumulative\s*final|""" +
            """финальн\w*\s*экзамен|итогов\w*\s*экзамен|финал\b)(?!\s*(?:project|paper|draft|presentation|report))""",
        RegexOption.IGNORE_CASE,
    )
    val MIDTERM = Regex(
        """\b(mid[\s\-]*term(?:\s*exam(?:ination)?s?)?(?:\s*[123I]+)?|""" +
            """exam\s*[123I]+\b|test\s*[123I]+\b|in[\s\-]*class\s*exam|""" +
            """мидтерм|промежуточн\w*\s*экзамен|контрольн\w*\s*работ)""",
        RegexOption.IGNORE_CASE,
    )
    val QUIZ = Regex(
        """\b(quiz(?:zes)?|pop[\s\-]*quiz|mini[\s\-]*test|short\s*test|квиз|тест\b)""",
        RegexOption.IGNORE_CASE,
    )
    val LAB = Regex(
        """\b(lab(?:oratory)?(?:\s*work|\s*reports?|\s*sessions?|\s*assignments?)?|labs\b|""" +
            """practic(?:al|um)s?|experiment(?:s)?|лабораторн\w*|практикум)""",
        RegexOption.IGNORE_CASE,
    )
    val PROJECT = Regex(
        """\b(project(?:s)?|presentation(?:s)?|demo(?:nstration)?|term\s*paper|""" +
            """research\s*paper|essay(?:s)?|case\s*stud(?:y|ies)|report(?:s)?|""" +
            """проект|презентаци\w+|эссе|доклад)""",
        RegexOption.IGNORE_CASE,
    )
    val PARTICIPATION = Regex(
        """\b(attendance|participation|raticipation|class\s*participation|calss\s*raticipation|class\s*work|classwork|""" +
            """in[\s\-]*class\s*activit(?:y|ies)|engagement|discussion(?:s)?|""" +
            """посещаемост\w*|активност\w*|участи\w*)""",
        RegexOption.IGNORE_CASE,
    )
    val HOMEWORK = Regex(
        """\b(homework(?:s)?|hw\b|h\.w\.|assignment(?:s)?|problem\s*set(?:s)?|pset(?:s)?|""" +
            """written\s*assignment|weekly\s*assignment|exercise(?:s)?|task(?:s)?|""" +
            """домашк\w*|домашн\w*\s*задан\w*|дз\b|задани\w+)""",
        RegexOption.IGNORE_CASE,
    )

    val ALL = listOf(
        CatPattern(Category.FINAL, FINAL),
        CatPattern(Category.MIDTERM, MIDTERM),
        CatPattern(Category.QUIZ, QUIZ),
        CatPattern(Category.LAB, LAB),
        CatPattern(Category.PROJECT, PROJECT),
        CatPattern(Category.PARTICIPATION, PARTICIPATION),
        CatPattern(Category.HOMEWORK, HOMEWORK),
    )

    val LETTER_SCALE_OR_POLICY = Regex(
        """(\b[A-CDF][+\-]?\s*[:=\-–—]\s*\d+|""" +
            """\b\d{1,3}\s*(?:%|pts)?\s*[\-–—to]+\s*\d{1,3}\s*%|\bgrade\s*scale\b|""" +
            """\bpassing\s+grade\b|\bpass\s+the\s+course\b|\bminimum\s+of\s+\d+%|\bat\s+least\s+\d+%|""" +
            """\bpenalty\b|\blate\s+submission\b|\bdeduct(?:ed|ion)?\b|\bplagiarism\b|""" +
            """\b100\s*%\s*total\b|\btotal\s*[:=]?\s*100\s*%)""",
        RegexOption.IGNORE_CASE,
    )
}

/**
 * Courses from the SUMMER UPGRADING PROGRAM that must be completely ignored across the app:
 *  - Math (id 1145)
 *  - English CS (id 1144)
 *  - Science (id 1146)
 */
object IgnoredCourses {
    val DEFAULT_IDS = setOf(1144L, 1145L, 1146L)
    val EXACT_NAMES = setOf("math", "english cs", "science")
    val SUBSTR_RE = Regex("""(summer\s*upgrading|upgrading\s*program)""", RegexOption.IGNORE_CASE)

    fun isDefaultIgnored(
        courseId: Long,
        fullname: String = "",
        shortname: String = "",
    ): Boolean {
        if (courseId in DEFAULT_IDS) return true
        val fn = fullname.trim().lowercase()
        val sn = shortname.trim().lowercase()
        if (fn in EXACT_NAMES || sn in EXACT_NAMES) return true
        if (SUBSTR_RE.containsMatchIn("$fn $sn")) return true
        return false
    }

    fun isIgnored(
        courseId: Long,
        fullname: String = "",
        shortname: String = "",
        extraIgnoredIds: Set<Long> = emptySet(),
        unignoredIds: Set<Long> = emptySet(),
    ): Boolean {
        if (courseId != 0L && courseId in extraIgnoredIds) return true
        if (courseId != 0L && courseId in unignoredIds) return false
        return isDefaultIgnored(courseId, fullname, shortname)
    }

    fun isIgnoredCourse(
        course: Course,
        extraIgnoredIds: Set<Long> = emptySet(),
        unignoredIds: Set<Long> = emptySet(),
    ): Boolean = isIgnored(course.id, course.fullname, course.shortname, extraIgnoredIds, unignoredIds)

    fun isIgnoredEvent(
        event: CalendarEvent,
        extraIgnoredIds: Set<Long> = emptySet(),
        unignoredIds: Set<Long> = emptySet(),
    ): Boolean = isIgnored(event.courseid, event.courseName, event.courseShortname, extraIgnoredIds, unignoredIds)
}

object CoursePriority {
    val CALC = Regex(
        """(calculus|mathematics|math\s*\d|precalculus|linear\s+algebra|калкулус|калькулус|матан|математ)""",
        RegexOption.IGNORE_CASE,
    )
    val PHYS = Regex(
        """(physics|phys\b|phys\d|mechanics|electromagn|физик)""",
        RegexOption.IGNORE_CASE,
    )

    const val LABEL_CALC = "ПРИОРИТЕТ: CALCULUS"
    const val LABEL_PHYS = "ПРИОРИТЕТ: PHYSICS"
    const val LABEL_CUSTOM = "ПРИОРИТЕТ"

    fun isDefaultPriority(fullname: String, shortname: String): Boolean {
        val text = "$fullname $shortname"
        return CALC.containsMatchIn(text) || PHYS.containsMatchIn(text)
    }

    fun isPriorityCourse(
        course: Course,
        extraPriorityIds: Set<Long> = emptySet(),
        unprioritizedIds: Set<Long> = emptySet(),
    ): Boolean {
        if (course.id in extraPriorityIds) return true
        if (course.id in unprioritizedIds) return false
        return isDefaultPriority(course.fullname, course.shortname)
    }
}

fun classifyItemCategory(name: String, itemmodule: String = ""): String {
    val txt = name.trim()
    for (p in CatPatterns.ALL) if (p.regex.containsMatchIn(txt)) return p.category
    val mod = itemmodule.lowercase()
    if (mod == "quiz") return Category.QUIZ
    if (mod == "assign") return Category.HOMEWORK
    if (mod == "attendance" || mod == "forum") return Category.PARTICIPATION
    return Category.HOMEWORK
}

fun coursePriorityTag(
    fullname: String,
    shortname: String,
    inProgress: Boolean,
    courseId: Long = 0L,
    extraPriorityIds: Set<Long> = emptySet(),
    unprioritizedIds: Set<Long> = emptySet(),
    extraIgnoredIds: Set<Long> = emptySet(),
    unignoredIds: Set<Long> = emptySet(),
): Pair<Int, String> {
    if (IgnoredCourses.isIgnored(courseId, fullname, shortname, extraIgnoredIds, unignoredIds)) return 99 to ""
    val text = "$fullname $shortname"
    val unpinned = courseId != 0L && courseId in unprioritizedIds
    if (!unpinned) {
        if (CoursePriority.CALC.containsMatchIn(text)) return 0 to CoursePriority.LABEL_CALC
        if (CoursePriority.PHYS.containsMatchIn(text)) return 1 to CoursePriority.LABEL_PHYS
    }
    if (courseId != 0L && courseId in extraPriorityIds) return 1 to CoursePriority.LABEL_CUSTOM
    if (inProgress) return 2 to ""
    return 3 to ""
}
