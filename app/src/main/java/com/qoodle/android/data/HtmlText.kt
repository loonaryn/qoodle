package com.qoodle.android.data

/** Port of moodle.py _HTMLTextExtractor / html_to_text + inline HTML stripping. */
object HtmlText {

    private val BLOCK_TAGS = setOf("p", "div", "br", "tr", "li", "h1", "h2", "h3", "h4", "h5", "h6")
    private val END_BLOCK = setOf("p", "div", "tr", "li", "table")

    fun htmlToText(rawHtml: String?): String {
        if (rawHtml.isNullOrBlank()) return ""
        return try {
            extract(rawHtml)
        } catch (e: Exception) {
            unescape(rawHtml.replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim()
        }
    }

    /** Single-line text with all HTML tags and entities stripped (for formattedtime, titles, grades, etc.). */
    fun inlineText(rawHtml: String?): String {
        if (rawHtml.isNullOrBlank()) return ""
        return htmlToText(rawHtml).replace(Regex("\\s+"), " ").trim()
    }

    private fun extract(rawHtml: String): String {
        var cleanedInput = rawHtml
            .replace(Regex("(?is)<script.*?</script>"), "")
            .replace(Regex("(?is)<style.*?</style>"), "")
        val parts = StringBuilder()
        val tagRe = Regex("<(/?)([a-zA-Z0-9]+)(?:\\s[^>]*)?>", RegexOption.DOT_MATCHES_ALL)
        var last = 0
        for (m in tagRe.findAll(cleanedInput)) {
            parts.append(cleanedInput, last, m.range.first)
            val closing = m.groupValues[1] == "/"
            val tag = m.groupValues[2].lowercase()
            if (!closing) {
                if (tag in BLOCK_TAGS) parts.append('\n')
                else if (tag == "td" || tag == "th") parts.append(" | ")
            } else {
                if (tag in END_BLOCK) parts.append('\n')
            }
            last = m.range.last + 1
        }
        parts.append(cleanedInput, last, cleanedInput.length)
        var s = parts.toString()
        // Final safety net in case of malformed/multiline tags
        if (s.contains('<') && s.contains('>')) {
            s = s.replace(Regex("<[^>]*>"), " ")
        }
        s = unescape(s)
        val out = StringBuilder()
        for (ln in s.split('\n')) {
            val cleaned = ln.replace(Regex("[ \t]+"), " ").trim()
            if (cleaned.isNotEmpty()) {
                out.append(cleaned)
                out.append('\n')
            }
        }
        return out.toString().trim()
    }

    fun unescape(s: String): String {
        var r = s
        r = Regex("&#(x?[0-9a-fA-F]+);").replace(r) { m ->
            val body = m.groupValues[1]
            val code = try {
                if (body.startsWith("x") || body.startsWith("X")) body.substring(1).toInt(16)
                else body.toInt(10)
            } catch (e: Exception) { -1 }
            if (code in 1..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return r
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
            .replace("&laquo;", "«").replace("&raquo;", "»").replace("&mdash;", "—").replace("&ndash;", "–")
            .replace("&hellip;", "…").replace("&copy;", "©").replace("&reg;", "®").replace("&trade;", "™")
    }
}
