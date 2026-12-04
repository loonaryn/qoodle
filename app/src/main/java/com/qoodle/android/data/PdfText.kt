package com.qoodle.android.data

/**
 * Pure-Kotlin fallback PDF text extraction (port of moodle.py extract_pdf_text stdlib path).
 * Uses java.util.zip.Inflater for stream decompression and regex for Tj/TJ text operators.
 * (No pypdf on Android; works for many simple PDFs. For scanned PDFs no text is available.)
 */
object PdfText {

    fun extractPdfText(rawBytes: ByteArray): String {
        val chunks = ArrayList<String>()
        val streamRe = Regex("""stream\r?\n""", RegexOption.IGNORE_CASE)
        // find stream ... endstream
        val latin = rawBytes.toString(Charsets.ISO_8859_1)
        var idx = 0
        while (true) {
            val sMark = latin.indexOf("stream", idx, ignoreCase = true)
            if (sMark < 0) break
            var dataStart = sMark + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val eMark = latin.indexOf("endstream", dataStart, ignoreCase = true)
            if (eMark < 0) break
            val rawStream = rawBytes.copyOfRange(dataStart, eMark)
            // strip trailing CRLF before endstream
            val trimmed = trimTrailingEol(rawStream)
            idx = eMark + 9

            var dec: ByteArray? = MoodleApi.inflate(trimmed, false)
            if (dec == null) dec = MoodleApi.inflate(trimmed, true)
            if (dec == null) dec = trimmed
            val textDec = dec.toString(Charsets.ISO_8859_1)

            // (text) Tj
            for (tm in Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)\s*T[jJ]""").findAll(textDec)) {
                val s = pdfUnescape(tm.groupValues[1])
                if (s.isNotBlank()) chunks.add(s)
            }
            // [ (a) 1 (b) ] TJ
            for (arr in Regex("""\[(.*?)\]\s*TJ""", RegexOption.DOT_MATCHES_ALL).findAll(textDec)) {
                val seg = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)""").findAll(arr.groupValues[1])
                    .joinToString("") { pdfUnescape(it.groupValues[1]) }
                if (seg.isNotBlank()) chunks.add(seg)
            }
        }
        return chunks.joinToString("\n")
    }

    private fun trimTrailingEol(b: ByteArray): ByteArray {
        var end = b.size
        while (end > 0 && (b[end - 1] == '\n'.code.toByte() || b[end - 1] == '\r'.code.toByte())) end--
        return if (end == b.size) b else b.copyOfRange(0, end)
    }

    private fun pdfUnescape(s: String): String =
        s.replace("\\n", "\n").replace("\\r", " ").replace("\\t", " ")
            .replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
}
