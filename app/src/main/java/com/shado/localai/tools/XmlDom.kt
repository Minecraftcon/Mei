package com.shado.localai.tools

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Small DOM helpers shared by the OOXML codecs. DOM (via javax.xml.parsers)
 *  works identically on Android and in plain JVM unit tests, unlike
 *  android.util.Xml / XmlPullParser stubs. */
internal object XmlDom {

    fun parse(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // XXE hardening — best effort, some parsers reject features.
            listOf(
                "http://apache.org/xml/features/disallow-doctype-decl",
                "http://xml.org/sax/features/external-general-entities",
                "http://xml.org/sax/features/external-parameter-entities",
                "http://apache.org/xml/features/nonvalidating/load-external-dtd"
            ).forEach { f -> runCatching { setFeature(f, true) } }
            isExpandEntityReferences = false
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    fun localName(node: Node): String = node.localName ?: node.nodeName.substringAfter(':').substringBefore('[')

    fun children(el: Element, name: String? = null): List<Element> {
        val out = mutableListOf<Element>()
        var n = el.firstChild
        while (n != null) {
            if (n is Element && (name == null || localName(n) == name)) out.add(n)
            n = n.nextSibling
        }
        return out
    }

    fun firstChild(el: Element, name: String): Element? = children(el, name).firstOrNull()

    /** All descendant elements with the given local name, in document order. */
    fun descendants(el: Element, name: String): List<Element> {
        val out = mutableListOf<Element>()
        fun walk(n: Node) {
            var c = n.firstChild
            while (c != null) {
                if (c is Element) {
                    if (localName(c) == name) out.add(c)
                    walk(c)
                }
                c = c.nextSibling
            }
        }
        walk(el)
        return out
    }

    fun attr(el: Element, name: String): String? {
        // Direct lookup first (namespace-less), then scan attributes by local name
        // (covers w:val, r:id, r:embed, etc. regardless of prefix).
        el.getAttribute(name).takeIf { it.isNotEmpty() }?.let { return it }
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val a = attrs.item(i)
            val ln = a.localName ?: a.nodeName.substringAfter(':')
            if (ln == name) return a.nodeValue
        }
        return null
    }

    fun textOf(el: Element): String {
        val sb = StringBuilder()
        fun walk(n: Node) {
            if (n.nodeType == Node.TEXT_NODE || n.nodeType == Node.CDATA_SECTION_NODE) sb.append(n.nodeValue)
            var c = n.firstChild
            while (c != null) { walk(c); c = c.nextSibling }
        }
        walk(el)
        return sb.toString()
    }

    fun escape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

internal fun zipEntriesOf(bytes: ByteArray): LinkedHashMap<String, ByteArray> {
    val map = LinkedHashMap<String, ByteArray>()
    java.util.zip.ZipInputStream(bytes.inputStream()).use { zis ->
        var e = zis.nextEntry
        while (e != null) {
            if (!e.isDirectory) map[e.name] = zis.readBytes()
            e = zis.nextEntry
        }
    }
    return map
}

internal fun zipEntriesOf(file: java.io.File): LinkedHashMap<String, ByteArray> =
    zipEntriesOf(file.readBytes())

internal fun writeZip(file: java.io.File, entries: Map<String, ByteArray>) {
    val tmp = java.io.File(file.parentFile, file.name + ".tmp")
    java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(java.io.FileOutputStream(tmp))).use { zos ->
        for ((name, bytes) in entries) {
            zos.putNextEntry(java.util.zip.ZipEntry(name))
            zos.write(bytes)
            zos.closeEntry()
        }
    }
    if (!tmp.renameTo(file)) {
        tmp.copyTo(file, overwrite = true)
        tmp.delete()
    }
}
