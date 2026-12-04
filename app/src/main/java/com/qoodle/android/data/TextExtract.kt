package com.qoodle.android.data

/** moodle.py extract_bytes_to_text. */
object TextExtract {

    fun extractBytesToText(rawBytes: ByteArray, filename: String = ""): String {
        val fn = filename.lowercase()
        // PDF magic
        val isPdf = fn.endsWith(".pdf") || (rawBytes.size >= 4 && rawBytes[0] == '%'.code.toByte() && rawBytes[1] == 'P'.code.toByte() && rawBytes[2] == 'D'.code.toByte() && rawBytes[3] == 'F'.code.toByte())
        if (isPdf) return PdfText.extractPdfText(rawBytes)

        val isDocx = fn.endsWith(".docx") ||
            (rawBytes.size >= 2 && rawBytes[0] == 'P'.code.toByte() && rawBytes[1] == 'K'.code.toByte() &&
                rawBytes.copyOfRange(0, minOf(2000, rawBytes.size)).toString(Charsets.ISO_8859_1).contains("word/"))
        if (isDocx) return DocxText.extractDocxText(rawBytes)

        if (fn.endsWith(".html") || fn.endsWith(".htm")) return HtmlText.htmlToText(rawBytes.toString(Charsets.UTF_8))
        if (fn.endsWith(".txt") || fn.endsWith(".md") || fn.endsWith(".csv")) return rawBytes.toString(Charsets.UTF_8)

        // fallback for unknown/doc
        val asUtf8 = try {
            val s = rawBytes.toString(Charsets.UTF_8)
            // detect decode issues crudely
            if (s.contains('�')) null else s
        } catch (e: Exception) { null }

        if (asUtf8 != null) {
            val low = asUtf8.lowercase()
            if (low.contains("<html") || low.contains("<p>")) return HtmlText.htmlToText(asUtf8)
            return asUtf8
        }
        // ascii runs fallback
        val runs = Regex("""[\x20-\x7e\r\n\t]{5,}""").findAll(rawBytes.toString(Charsets.ISO_8859_1)).take(2000).map { it.value }
        return runs.joinToString("\n")
    }
}
