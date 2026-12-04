package com.qoodle.android.data

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Port of moodle.py extract_docx_text. */
object DocxText {

    fun extractDocxText(rawBytes: ByteArray): String {
        return try {
            val lines = ArrayList<String>()
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name.startsWith("word/document") && name.endsWith(".xml")) {
                        val xmlBytes = zis.readBytes()
                        parseDocumentXml(xmlBytes, lines)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            lines.joinToString("\n")
        } catch (e: Exception) {
            ""
        }
    }

    private fun parseDocumentXml(xmlBytes: ByteArray, lines: ArrayList<String>) {
        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
        val root = doc.documentElement ?: return
        walk(root, lines)
    }

    private fun localName(el: Element): String = el.localName ?: el.tagName.substringAfterLast(':')

    private fun walk(el: Element, lines: ArrayList<String>) {
        val tag = localName(el)
        when (tag) {
            "tr" -> {
                val cells = ArrayList<String>()
                val children = el.childNodes
                for (i in 0 until children.length) {
                    val n = children.item(i)
                    if (n is Element && localName(n) == "tc") {
                        val txt = textOf(n).trim()
                        if (txt.isNotEmpty()) cells.add(txt)
                    }
                }
                if (cells.isNotEmpty()) lines.add(cells.joinToString(" | "))
            }
            "p" -> {
                val txt = textOf(el).trim()
                if (txt.isNotEmpty() && (lines.isEmpty() || lines.last() != txt)) lines.add(txt)
            }
        }
        // recurse but avoid double counting inside tr/p we already handled
        if (tag != "tr") {
            val children = el.childNodes
            for (i in 0 until children.length) {
                val n = children.item(i)
                if (n is Element) walk(n, lines)
            }
        }
    }

    private fun textOf(el: Element): String {
        val sb = StringBuilder()
        val walker = el.getElementsByTagNameNS("*", "t")
        for (i in 0 until walker.length) sb.append(walker.item(i).textContent ?: "")
        // also match localName 't' without namespace
        if (sb.isEmpty()) {
            val all = el.getElementsByTagName("w:t")
            for (i in 0 until all.length) sb.append(all.item(i).textContent ?: "")
        }
        return sb.toString()
    }
}
