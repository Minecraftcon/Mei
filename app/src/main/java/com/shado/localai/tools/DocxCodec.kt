package com.shado.localai.tools

import org.w3c.dom.Element
import java.io.File
import java.util.Locale

data class DocxRun(
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val linkUrl: String? = null,
    val linkAnchor: String? = null,
    val colorHex: String? = null,
    val imageTarget: String? = null, // zip entry, e.g. word/media/image1.png
    val imageAlt: String = "",
    val breakType: String? = null // "page" | "line"
)

data class DocxParagraph(
    val runs: List<DocxRun> = emptyList(),
    val styleId: String? = null,
    val styleName: String? = null,
    val align: String? = null, // left|center|right|both
    val listLevel: Int = -1,
    val listOrdered: Boolean = false,
    val listNumber: Int = 0,
    val quote: Boolean = false
) {
    val plainText: String get() = runs.joinToString("") { r ->
        when {
            r.breakType == "page" -> ""
            r.imageTarget != null -> ""
            else -> r.text
        }
    }
    fun headingLevel(): Int {
        val candidates = listOf(styleName, styleId).mapNotNull { it?.lowercase(Locale.US)?.replace(" ", "") }
        for (c in candidates) {
            if (c == "title") return 1
            val m = Regex("heading([1-6])").find(c)
            if (m != null) return m.groupValues[1].toInt()
            val m2 = Regex("^([1-6])$").find(c)
            if (m2 != null && candidates.any { it.contains("heading") }) return m2.groupValues[1].toInt()
        }
        return 0
    }
}

data class DocxTableCell(
    val paragraphs: List<DocxParagraph>,
    val gridSpan: Int = 1
) {
    val plainText: String get() = paragraphs.joinToString("\n") { it.plainText }.trim()
}

data class DocxTableRow(val cells: List<DocxTableCell>, val isHeader: Boolean = false)

sealed interface DocxBlock {
    data class ParagraphBlock(val paragraph: DocxParagraph) : DocxBlock
    data class TableBlock(val table: List<DocxTableRow>) : DocxBlock
}

data class DocxDocument(
    val blocks: List<DocxBlock> = emptyList(),
    val media: Map<String, ByteArray> = emptyMap(),
    val footnotes: Map<String, String> = emptyMap(),
    val headers: List<String> = emptyList(),
    val footers: List<String> = emptyList(),
    val title: String? = null
)

/**
 * Dependency-free DOCX codec (zip + XML, same approach as XlsxCodec).
 * Reads paragraphs/runs (bold/italic/underline/strike/super/subscript,
 * hyperlinks, images, tabs/line & page breaks), styles-driven headings,
 * lists with numbering, tables (incl. grid spans), footnotes/endnotes,
 * headers/footers. Writing emits a valid package with fresh styles +
 * numbering and can carry the source document's media over, so image
 * paragraphs survive an edit round-trip.
 */
object DocxCodec : ArtifactCodec {
    override val supportedExtensions: Set<String> = setOf("docx")

    override fun readText(file: File): String = toMarkdown(readDocument(file))

    override fun writeFromText(file: File, content: String) {
        writeDocument(file, docFromMarkdown(content))
    }

    private const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    // ---------------- reading ----------------

    fun readDocument(file: File): DocxDocument = readDocument(zipEntriesOf(file))

    fun readDocument(entries: Map<String, ByteArray>): DocxDocument {
        val docBytes = entries["word/document.xml"]
            ?: throw IllegalArgumentException("Not a DOCX package: word/document.xml missing")

        val rels = parseRelationships(entries["word/_rels/document.xml.rels"])
        val styles = parseStyles(entries["word/styles.xml"])
        val numbering = parseNumbering(entries["word/numbering.xml"])
        val media = entries.filterKeys { it.startsWith("word/media/") }
        val footnotes = parseNotes(entries["word/footnotes.xml"], "") +
            parseNotes(entries["word/endnotes.xml"], "e")

        val doc = XmlDom.parse(docBytes)
        val body = XmlDom.descendants(doc.documentElement, "body").firstOrNull()
            ?: return DocxDocument(media = media, footnotes = footnotes)

        val ctx = ReadCtx(rels, styles, numbering, media)
        val blocks = mutableListOf<DocxBlock>()
        collectBlocks(body, ctx, blocks)

        // Headers / footers referenced from section properties.
        val headers = mutableListOf<String>()
        val footers = mutableListOf<String>()
        for (sect in XmlDom.descendants(doc.documentElement, "sectPr")) {
            for (ref in XmlDom.children(sect)) {
                val ln = XmlDom.localName(ref)
                if (ln != "headerReference" && ln != "footerReference") continue
                val rid = XmlDom.attr(ref, "id") ?: continue
                val target = rels[rid]?.target ?: continue
                val path = if (target.startsWith("/")) target.trimStart('/') else "word/$target"
                val partBytes = entries[path] ?: continue
                val txt = extractPlainText(partBytes)
                if (txt.isNotBlank()) {
                    if (ln == "headerReference") headers.add(txt) else footers.add(txt)
                }
            }
        }

        return DocxDocument(
            blocks = blocks,
            media = media,
            footnotes = footnotes,
            headers = headers,
            footers = footers,
            title = coreTitle(entries["docProps/core.xml"])
        )
    }

    private data class Rel(val id: String, val target: String, val type: String, val external: Boolean)

    private fun parseRelationships(bytes: ByteArray?): Map<String, Rel> {
        if (bytes == null) return emptyMap()
        val out = mutableMapOf<String, Rel>()
        runCatching {
            val doc = XmlDom.parse(bytes)
            for (rel in XmlDom.descendants(doc.documentElement, "Relationship")) {
                val id = XmlDom.attr(rel, "Id") ?: continue
                out[id] = Rel(
                    id = id,
                    target = XmlDom.attr(rel, "Target").orEmpty(),
                    type = XmlDom.attr(rel, "Type").orEmpty(),
                    external = XmlDom.attr(rel, "TargetMode") == "External"
                )
            }
        }
        return out
    }

    private data class StyleInfo(val name: String?, val basedOn: String?, val outlineLvl: Int?)

    private fun parseStyles(bytes: ByteArray?): Map<String, StyleInfo> {
        if (bytes == null) return emptyMap()
        val out = mutableMapOf<String, StyleInfo>()
        runCatching {
            val doc = XmlDom.parse(bytes)
            for (st in XmlDom.descendants(doc.documentElement, "style")) {
                val id = XmlDom.attr(st, "styleId") ?: continue
                val name = XmlDom.firstChild(st, "name")?.let { XmlDom.attr(it, "val") }
                val basedOn = XmlDom.firstChild(st, "basedOn")?.let { XmlDom.attr(it, "val") }
                val outline = XmlDom.firstChild(st, "outlineLvl")?.let { XmlDom.attr(it, "val")?.toIntOrNull() }
                out[id] = StyleInfo(name, basedOn, outline)
            }
        }
        return out
    }

    private data class NumFmtInfo(val abstractId: String, val levels: Map<Int, Boolean>) // level -> ordered?

    private fun parseNumbering(bytes: ByteArray?): Map<String, NumFmtInfo> {
        if (bytes == null) return emptyMap()
        val abstracts = mutableMapOf<String, MutableMap<Int, Boolean>>()
        val numToAbstract = mutableMapOf<String, String>()
        runCatching {
            val doc = XmlDom.parse(bytes)
            for (abs in XmlDom.descendants(doc.documentElement, "abstractNum")) {
                val absId = XmlDom.attr(abs, "abstractNumId") ?: continue
                val lvls = mutableMapOf<Int, Boolean>()
                for (lvl in XmlDom.children(abs, "lvl")) {
                    val ilvl = XmlDom.attr(lvl, "ilvl")?.toIntOrNull() ?: 0
                    val fmt = XmlDom.firstChild(lvl, "numFmt")?.let { XmlDom.attr(it, "val") }.orEmpty()
                    lvls[ilvl] = fmt != "bullet" && fmt != "none" && fmt.isNotBlank()
                }
                abstracts[absId] = lvls
            }
            for (num in XmlDom.descendants(doc.documentElement, "num")) {
                val numId = XmlDom.attr(num, "numId") ?: continue
                val absId = XmlDom.firstChild(num, "abstractNumId")?.let { XmlDom.attr(it, "val") } ?: continue
                numToAbstract[numId] = absId
            }
        }
        return numToAbstract.mapValues { (_, absId) ->
            NumFmtInfo(absId, abstracts[absId] ?: emptyMap())
        }
    }

    private class ReadCtx(
        val rels: Map<String, Rel>,
        val styles: Map<String, StyleInfo>,
        val numbering: Map<String, NumFmtInfo>,
        val media: Map<String, ByteArray>
    ) {
        val counters = mutableMapOf<Pair<String, Int>, Int>()
    }

    private fun collectBlocks(parent: Element, ctx: ReadCtx, out: MutableList<DocxBlock>) {
        for (child in XmlDom.children(parent)) {
            when (XmlDom.localName(child)) {
                "p" -> parseParagraph(child, ctx)?.let { out.add(DocxBlock.ParagraphBlock(it)) }
                "tbl" -> parseTable(child, ctx)?.let { out.add(DocxBlock.TableBlock(it)) }
                "sectPr", "bookmarkStart", "bookmarkEnd", "proofErr" -> Unit
                // sdt / smartTag / customXml wrappers: descend into content.
                else -> collectBlocks(child, ctx, out)
            }
        }
    }

    private fun parseTable(tbl: Element, ctx: ReadCtx): List<DocxTableRow>? {
        val rows = mutableListOf<DocxTableRow>()
        for (tr in XmlDom.children(tbl, "tr")) {
            val trPr = XmlDom.firstChild(tr, "trPr")
            val isHeader = trPr != null &&
                (XmlDom.firstChild(trPr, "tblHeader") != null || XmlDom.firstChild(trPr, "cnfStyle") != null)
            val cells = mutableListOf<DocxTableCell>()
            for (tc in XmlDom.children(tr, "tc")) {
                val tcPr = XmlDom.firstChild(tc, "tcPr")
                val span = XmlDom.firstChild(tcPr ?: tc, "gridSpan")
                    ?.let { XmlDom.attr(it, "val")?.toIntOrNull() } ?: 1
                val paras = mutableListOf<DocxParagraph>()
                // Cells contain paragraphs (and possibly nested tables — flatten text).
                collectCellParagraphs(tc, ctx, paras)
                cells.add(DocxTableCell(paras.ifEmpty { listOf(DocxParagraph()) }, span.coerceAtLeast(1)))
            }
            if (cells.isNotEmpty()) rows.add(DocxTableRow(cells, isHeader))
        }
        return if (rows.isEmpty()) null else rows
    }

    private fun collectCellParagraphs(parent: Element, ctx: ReadCtx, out: MutableList<DocxParagraph>) {
        for (child in XmlDom.children(parent)) {
            when (XmlDom.localName(child)) {
                "p" -> parseParagraph(child, ctx)?.let { out.add(it) }
                "tcPr" -> Unit
                "tbl" -> {
                    // Nested table: flatten its cell texts into one paragraph per row.
                    parseTable(child, ctx)?.forEach { row ->
                        val text = row.cells.joinToString(" | ") { it.plainText.replace("\n", " ") }
                        out.add(DocxParagraph(runs = listOf(DocxRun(text))))
                    }
                }
                else -> collectCellParagraphs(child, ctx, out)
            }
        }
    }

    private fun parseParagraph(p: Element, ctx: ReadCtx): DocxParagraph? {
        val pPr = XmlDom.firstChild(p, "pPr")
        val styleId = pPr?.let { XmlDom.firstChild(it, "pStyle") }?.let { XmlDom.attr(it, "val") }
        val styleInfo = styleId?.let { ctx.styles[it] }
        val styleName = styleInfo?.name ?: styleId

        var align: String? = pPr?.let { XmlDom.firstChild(it, "jc") }?.let { XmlDom.attr(it, "val") }
        if (align == "both") align = "both"

        // List info: explicit numPr wins; else inherit from paragraph style's numPr.
        var numId: String? = null
        var ilvl = -1
        fun readNumPr(from: Element?) {
            val nPr = from ?: return
            XmlDom.firstChild(nPr, "numId")?.let { numId = XmlDom.attr(it, "val") }
            XmlDom.firstChild(nPr, "ilvl")?.let { ilvl = XmlDom.attr(it, "val")?.toIntOrNull() ?: ilvl }
        }
        readNumPr(pPr?.let { XmlDom.firstChild(it, "numPr") })
        if (numId == null && styleId != null) {
            // Style's pPr/numPr lives in styles.xml; we only kept basic info, so
            // fall back to heading-style detection below.
            val sn = styleName?.lowercase(Locale.US).orEmpty()
            if (sn.contains("list")) { numId = "style"; ilvl = if (ilvl < 0) 0 else ilvl }
        }

        val runs = mutableListOf<DocxRun>()
        collectRuns(p, ctx, link = null, linkAnchor = null, out = runs)

        val headingByOutline = styleInfo?.outlineLvl?.let { if (it in 0..5) it + 1 else 0 } ?: 0
        val effectiveStyleId = if (headingByOutline in 1..6 && styleId != null &&
            Regex("(?i)heading").containsMatchIn(styleId + (styleName ?: ""))
        ) styleId else styleId

        var ordered = false
        var number = 0
        var level = ilvl
        if (numId != null && numId != "0") {
            level = if (level < 0) 0 else level
            val info = ctx.numbering[numId]
            ordered = info?.levels?.get(level) ?: (numId != "style")
            if (numId == "style") ordered = false
            if (ordered) {
                val key = (numId as String) to level
                val next = (ctx.counters[key] ?: 0) + 1
                ctx.counters[key] = next
                number = next
                // Reset deeper levels of the same numbering.
                val deeper = ctx.counters.keys.filter { it.first == numId && it.second > level }
                deeper.forEach { ctx.counters.remove(it) }
            }
        } else {
            level = -1
        }

        val quote = styleName?.lowercase(Locale.US)?.contains("quote") == true ||
            styleId?.lowercase(Locale.US)?.contains("quote") == true

        return DocxParagraph(
            runs = runs,
            styleId = effectiveStyleId,
            styleName = styleName,
            align = align,
            listLevel = level,
            listOrdered = ordered,
            listNumber = number,
            quote = quote
        )
    }

    private fun collectRuns(
        node: Element,
        ctx: ReadCtx,
        link: String?,
        linkAnchor: String?,
        out: MutableList<DocxRun>
    ) {
        for (child in XmlDom.children(node)) {
            when (XmlDom.localName(child)) {
                "r" -> parseRun(child, ctx, link, linkAnchor)?.let { out.addAll(it) }
                "hyperlink" -> {
                    val rid = XmlDom.attr(child, "id")
                    val anchor = XmlDom.attr(child, "anchor")
                    val url = rid?.let { ctx.rels[it] }?.target
                    collectRuns(child, ctx, url, anchor, out)
                }
                "ins", "smartTag", "sdt", "sdtContent", "customXml", "fldSimple" ->
                    collectRuns(child, ctx, link, linkAnchor, out)
                "bookmarkStart", "bookmarkEnd", "proofErr", "pPr", "rPr" -> Unit
                "del" -> Unit // deleted revisions are not current text
                // Math (m:oMath / m:oMathPara): keep its text.
                "oMath", "oMathPara" -> collectRuns(child, ctx, link, linkAnchor, out)
                else -> collectRuns(child, ctx, link, linkAnchor, out)
            }
        }
    }

    private fun parseRun(
        r: Element,
        ctx: ReadCtx,
        link: String?,
        linkAnchor: String?
    ): List<DocxRun>? {
        val rPr = XmlDom.firstChild(r, "rPr")
        fun flag(name: String): Boolean {
            val el = rPr?.let { XmlDom.firstChild(it, name) } ?: return false
            val v = XmlDom.attr(el, "val")
            return v == null || v !in setOf("0", "false", "off", "none")
        }
        val vert = rPr?.let { XmlDom.firstChild(it, "vertAlign") }?.let { XmlDom.attr(it, "val") }
        val color = rPr?.let { XmlDom.firstChild(it, "color") }?.let { XmlDom.attr(it, "val") }
            ?.takeIf { it != "auto" }
        val styleIsLink = rPr?.let { XmlDom.firstChild(it, "rStyle") }
            ?.let { XmlDom.attr(it, "val") }?.contains("Hyperlink", ignoreCase = true) == true

        val base = DocxRun(
            bold = flag("b"),
            italic = flag("i"),
            underline = rPr?.let { XmlDom.firstChild(it, "u") } != null &&
                (rPr.let { XmlDom.firstChild(it, "u") }?.let { a -> XmlDom.attr(a, "val") } ?: "single") != "none",
            strike = flag("strike") || flag("dstrike"),
            superscript = vert == "superscript",
            subscript = vert == "subscript",
            linkUrl = link,
            linkAnchor = linkAnchor,
            colorHex = color?.takeIf { it.isNotBlank() }
        )

        val out = mutableListOf<DocxRun>()
        for (child in XmlDom.children(r)) {
            when (XmlDom.localName(child)) {
                "t" -> {
                    val t = XmlDom.textOf(child)
                    if (t.isNotEmpty()) out.add(base.copy(text = t))
                }
                "tab" -> out.add(base.copy(text = "\t"))
                "br", "cr" -> {
                    val type = XmlDom.attr(child, "type")
                    out.add(base.copy(breakType = if (type == "page") "page" else "line"))
                }
                "footnoteReference", "endnoteReference" -> {
                    val id = XmlDom.attr(child, "id").orEmpty()
                    val prefix = if (XmlDom.localName(child) == "endnoteReference") "e" else ""
                    out.add(base.copy(text = " [^$prefix$id]"))
                }
                "drawing", "pict", "object" -> {
                    imageTargetOf(child, ctx)?.let { (target, alt) ->
                        out.add(base.copy(imageTarget = target, imageAlt = alt))
                    }
                }
                "instrText", "delText", "delInstrText" -> Unit
            }
        }
        if (out.isEmpty()) return null
        // A run that is only a hyperlink style with no link target keeps its text.
        return out.map { if (styleIsLink && it.linkUrl == null && it.imageTarget == null) it else it }
    }

    private fun imageTargetOf(el: Element, ctx: ReadCtx): Pair<String, String>? {
        var target: String? = null
        var alt = ""
        fun walk(n: Element) {
            if (XmlDom.localName(n) == "blip") {
                val embed = XmlDom.attr(n, "embed") ?: XmlDom.attr(n, "link")
                if (embed != null) target = ctx.rels[embed]?.target
            }
            if (XmlDom.localName(n) == "docPr") {
                alt = XmlDom.attr(n, "descr").orEmpty().ifBlank { XmlDom.attr(n, "name").orEmpty() }
            }
            for (c in XmlDom.children(n)) walk(c)
        }
        walk(el)
        val t = target ?: return null
        val entry = when {
            t.startsWith("/") -> t.trimStart('/')
            t.startsWith("word/") -> t
            else -> "word/$t"
        }
        return entry to alt
    }

    private fun parseNotes(bytes: ByteArray?, idPrefix: String): Map<String, String> {
        if (bytes == null) return emptyMap()
        val out = mutableMapOf<String, String>()
        runCatching {
            val doc = XmlDom.parse(bytes)
            for (note in XmlDom.children(doc.documentElement)) {
                val type = XmlDom.attr(note, "type")
                if (type == "separator" || type == "continuationSeparator" || type == "continuationNotice") continue
                val id = XmlDom.attr(note, "id") ?: continue
                val text = XmlDom.descendants(note, "p")
                    .joinToString("\n") { p -> XmlDom.descendants(p, "t").joinToString("") { XmlDom.textOf(it) } }
                    .trim()
                if (text.isNotEmpty()) out["$idPrefix$id"] = text
            }
        }
        return out
    }

    private fun extractPlainText(xmlBytes: ByteArray): String {
        val doc = runCatching { XmlDom.parse(xmlBytes) }.getOrNull() ?: return ""
        return XmlDom.descendants(doc.documentElement, "p")
            .joinToString("\n") { p -> XmlDom.descendants(p, "t").joinToString("") { XmlDom.textOf(it) } }
            .trim()
    }

    private fun coreTitle(bytes: ByteArray?): String? {
        if (bytes == null) return null
        return runCatching {
            val doc = XmlDom.parse(bytes)
            XmlDom.descendants(doc.documentElement, "title").firstOrNull()?.let { XmlDom.textOf(it) }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    // ---------------- to markdown ----------------

    fun toMarkdown(doc: DocxDocument): String {
        val sb = StringBuilder()
        var first = true
        fun blockSeparator() {
            if (!first) sb.append("\n\n")
            first = false
        }
        for (block in doc.blocks) {
            when (block) {
                is DocxBlock.ParagraphBlock -> {
                    val p = block.paragraph
                    // Page-break-only paragraph.
                    if (p.runs.size == 1 && p.runs[0].breakType == "page") {
                        blockSeparator(); sb.append("[page-break]"); continue
                    }
                    if (p.runs.size == 1 && p.runs[0].imageTarget != null) {
                        blockSeparator()
                        val r = p.runs[0]
                        sb.append("![${escapeMdLabel(r.imageAlt)}](${r.imageTarget})")
                        continue
                    }
                    val inline = runsToMarkdown(p.runs)
                    if (inline.isBlank() && p.listLevel < 0) continue
                    blockSeparator()
                    val heading = p.headingLevel()
                    when {
                        heading in 1..6 -> sb.append("#".repeat(heading)).append(' ').append(inline.trim())
                        p.quote -> sb.append("> ").append(inline.trim())
                        p.listLevel >= 0 -> {
                            val indent = "  ".repeat(p.listLevel.coerceIn(0, 8))
                            if (p.listOrdered) sb.append(indent).append("${p.listNumber.coerceAtLeast(1)}. ").append(inline.trim())
                            else sb.append(indent).append("- ").append(inline.trim())
                        }
                        else -> sb.append(inline.trim())
                    }
                }
                is DocxBlock.TableBlock -> {
                    val rows = block.table
                    if (rows.isEmpty()) continue
                    blockSeparator()
                    val colCount = rows.maxOf { it.cells.sumOf { c -> c.gridSpan.coerceAtLeast(1) } }
                    rows.forEachIndexed { idx, row ->
                        // Expand spanned cells into columns (text in the first, blanks after).
                        val expanded = mutableListOf<String>()
                        for (cell in row.cells) {
                            val txt = cell.paragraphs.joinToString("<br>") { runsToMarkdown(it.runs).trim() }
                                .replace("|", "\\|")
                            expanded.add(txt)
                            repeat(cell.gridSpan.coerceAtLeast(1) - 1) { expanded.add("") }
                        }
                        while (expanded.size < colCount) expanded.add("")
                        val cells = expanded
                        sb.append("| ").append(cells.joinToString(" | ")).append(" |")
                        if (idx == 0) {
                            sb.append("\n|").append(" --- |".repeat(colCount))
                        }
                        if (idx != rows.lastIndex) sb.append("\n")
                    }
                }
            }
        }
        if (doc.footnotes.isNotEmpty()) {
            blockSeparator()
            doc.footnotes.entries.forEach { (id, text) ->
                sb.append("[^").append(id).append("]: ").append(text.replace("\n", " ")).append("\n\n")
            }
        }
        return sb.toString().trim()
    }

    private fun runsToMarkdown(runs: List<DocxRun>): String = buildString {
        for (r in runs) {
            when {
                r.breakType == "page" -> append("[page-break]")
                r.breakType == "line" -> append("\n")
                r.imageTarget != null -> append("![${escapeMdLabel(r.imageAlt)}](${r.imageTarget})")
                r.text.isEmpty() -> Unit
                else -> {
                    var s = escapeMdText(r.text)
                    if (r.superscript) s = "<sup>$s</sup>"
                    if (r.subscript) s = "<sub>$s</sub>"
                    if (r.strike) s = "~~$s~~"
                    val url = r.linkUrl ?: r.linkAnchor?.let { "#$it" }
                    // Links render underlined already; emitting <u> inside the
                    // label would corrupt the markdown link syntax.
                    if (r.underline && url == null) s = "<u>$s</u>"
                    if (r.bold && r.italic) s = "***$s***"
                    else if (r.bold) s = "**$s**"
                    else if (r.italic) s = "*$s*"
                    if (url != null) s = "[$s]($url)"
                    append(s)
                }
            }
        }
    }

    private fun escapeMdText(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            if (ch == '*' || ch == '`' || ch == '~' || ch == '\\') sb.append('\\')
            // '[' and ']' only need escaping when they would form a link;
            // escaping always is safe because our parser unescapes them.
            if (ch == '[' || ch == ']') sb.append('\\')
            sb.append(ch)
        }
        return sb.toString()
    }

    private fun escapeMdLabel(s: String): String = s.replace("]", "").replace("\n", " ")

    // ---------------- from markdown ----------------

    fun docFromMarkdown(markdown: String, preserve: DocxDocument? = null): DocxDocument {
        val lines = markdown.lines()
        val blocks = mutableListOf<DocxBlock>()
        val footnotes = mutableMapOf<String, String>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) { i++; continue }

            // Footnote definitions.
            val fnDef = Regex("^\\[\\^([^\\]]+)\\]:\\s*(.*)$").find(trimmed)
            if (fnDef != null) {
                footnotes[fnDef.groupValues[1]] = fnDef.groupValues[2]
                i++; continue
            }
            if (trimmed.equals("[page-break]", ignoreCase = true)) {
                blocks.add(DocxBlock.ParagraphBlock(DocxParagraph(runs = listOf(DocxRun(breakType = "page")))))
                i++; continue
            }
            val img = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)\\s*$").find(trimmed)
            if (img != null) {
                blocks.add(
                    DocxBlock.ParagraphBlock(
                        DocxParagraph(runs = listOf(DocxRun(imageTarget = normalizeMediaPath(img.groupValues[2]), imageAlt = img.groupValues[1])))
                    )
                )
                i++; continue
            }
            // Fenced code: keep as plain paragraph lines.
            if (trimmed.startsWith("```")) {
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (lines[i].isNotBlank()) {
                        blocks.add(DocxBlock.ParagraphBlock(DocxParagraph(runs = parseInline(lines[i].trim()))))
                    }
                    i++
                }
                i++; continue
            }
            // Table: header row + separator row.
            if (trimmed.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1].trim())) {
                val headerCells = splitTableRow(trimmed)
                i += 2
                val rows = mutableListOf<DocxTableRow>()
                rows.add(DocxTableRow(headerCells.map { cellPara(it, header = true) }, isHeader = true))
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    val cells = splitTableRow(lines[i].trim())
                    rows.add(DocxTableRow(cells.map { cellPara(it) }))
                    i++
                }
                blocks.add(DocxBlock.TableBlock(rows))
                continue
            }
            // Heading.
            val heading = Regex("^(#{1,6})\\s+(.*)$").find(trimmed)
            if (heading != null) {
                val lvl = heading.groupValues[1].length
                blocks.add(
                    DocxBlock.ParagraphBlock(
                        DocxParagraph(
                            runs = parseInline(heading.groupValues[2]),
                            styleId = "Heading$lvl", styleName = "heading $lvl"
                        )
                    )
                )
                i++; continue
            }
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
                blocks.add(DocxBlock.ParagraphBlock(DocxParagraph(runs = listOf(DocxRun(text = "")))))
                i++; continue
            }
            // Quote (consecutive > lines become one paragraph per line).
            if (trimmed.startsWith(">")) {
                val text = trimmed.removePrefix(">").trim()
                blocks.add(
                    DocxBlock.ParagraphBlock(
                        DocxParagraph(runs = parseInline(text), styleName = "Quote", quote = true)
                    )
                )
                i++; continue
            }
            // List item.
            val listM = Regex("^(\\s*)([-*+]|\\d+[.)])\\s+(.*)$").find(line)
            if (listM != null) {
                val indentSpaces = listM.groupValues[1].length
                val level = (indentSpaces / 2).coerceIn(0, 8)
                val marker = listM.groupValues[2]
                val ordered = marker.first().isDigit()
                val num = if (ordered) marker.trimEnd('.', ')').toIntOrNull() ?: 1 else 0
                blocks.add(
                    DocxBlock.ParagraphBlock(
                        DocxParagraph(
                            runs = parseInline(listM.groupValues[3]),
                            listLevel = level, listOrdered = ordered, listNumber = num
                        )
                    )
                )
                i++; continue
            }
            // Plain paragraph: gather until blank line / structural line.
            val paraLines = mutableListOf(line.trim())
            i++
            while (i < lines.size) {
                val next = lines[i]
                val nt = next.trim()
                if (nt.isEmpty()) break
                if (Regex("^(#{1,6})\\s+").containsMatchIn(nt)) break
                if (nt.startsWith("|") || nt.startsWith(">") || nt.equals("[page-break]", true)) break
                if (Regex("^(\\s*)([-*+]|\\d+[.)])\\s+").containsMatchIn(next)) break
                if (Regex("^!\\[[^\\]]*\\]\\([^)]+\\)\\s*$").matches(nt)) break
                paraLines.add(nt)
                i++
            }
            val text = paraLines.joinToString(" ")
            blocks.add(DocxBlock.ParagraphBlock(DocxParagraph(runs = parseInline(text))))
        }
        return DocxDocument(
            blocks = blocks,
            media = preserve?.media ?: emptyMap(),
            footnotes = if (footnotes.isNotEmpty()) footnotes else (preserve?.footnotes ?: emptyMap()),
            headers = preserve?.headers ?: emptyList(),
            footers = preserve?.footers ?: emptyList(),
            title = preserve?.title
        )
    }

    private fun cellPara(cellMarkdown: String, header: Boolean = false): DocxTableCell {
        val parasText = cellMarkdown.split("<br>").map { it.trim() }
        val paras = parasText.map { txt ->
            DocxParagraph(runs = parseInline(txt).map { if (header) it.copy(bold = true) else it })
        }
        return DocxTableCell(paras.ifEmpty { listOf(DocxParagraph()) })
    }

    private fun isTableSeparator(line: String): Boolean =
        Regex("^\\|?[\\s:|-]+\\|?$").matches(line) && line.contains('-') && line.contains('|')

    private fun splitTableRow(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|") && !s.endsWith("\\|")) s = s.dropLast(1)
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '\\' && i + 1 < s.length && s[i + 1] == '|') { cur.append('|'); i += 2; continue }
            if (ch == '|') { out.add(cur.toString().trim()); cur.clear() } else cur.append(ch)
            i++
        }
        out.add(cur.toString().trim())
        return out
    }

    private fun normalizeMediaPath(target: String): String {
        val t = target.trim()
        return when {
            t.startsWith("/") -> t.trimStart('/')
            t.startsWith("word/") -> t
            t.startsWith("media/") -> "word/$t"
            t.contains("/") -> t
            else -> "word/media/$t"
        }
    }

    /** Inline markdown -> runs. Supports **bold**, *italic*, ***both***,
     *  ~~strike~~, <u>/<sup>/<sub>, [text](url), ![alt](src), \| \* \\ escapes. */
    fun parseInline(text: String): List<DocxRun> {
        val out = mutableListOf<DocxRun>()
        val stack = mutableListOf<String>() // "b","i","s","u","sup","sub"
        val buf = StringBuilder()
        fun flags(): DocxRun = DocxRun(
            bold = "b" in stack, italic = "i" in stack, strike = "s" in stack,
            underline = "u" in stack, superscript = "sup" in stack, subscript = "sub" in stack
        )
        fun flush() {
            if (buf.isNotEmpty()) {
                out.add(flags().copy(text = buf.toString()))
                buf.clear()
            }
        }
        fun toggle(marker: String) {
            flush()
            val idx = stack.lastIndexOf(marker)
            if (idx >= 0) {
                // Pop this marker and anything opened after it.
                while (stack.size > idx) stack.removeAt(stack.lastIndex)
            } else stack.add(marker)
        }
        var i = 0
        while (i < text.length) {
            val rest = text.substring(i)
            when {
                rest.startsWith("\\") && rest.length > 1 && rest[1] in "*`~\\[]|<>#" -> {
                    buf.append(rest[1]); i += 2
                }
                rest.startsWith("![") -> {
                    val m = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)").find(rest)
                    if (m != null) {
                        flush()
                        val f = flags()
                        out.add(f.copy(imageTarget = normalizeMediaPath(m.groupValues[2]), imageAlt = m.groupValues[1]))
                        i += m.value.length
                    } else { buf.append('!'); i++ }
                }
                rest.startsWith("[") -> {
                    val m = Regex("^\\[([^\\]]+)\\]\\(([^)]+)\\)").find(rest)
                    if (m != null) {
                        flush()
                        val inner = parseInline(m.groupValues[1])
                        val url = m.groupValues[2]
                        val isAnchor = url.startsWith("#")
                        for (r in inner) {
                            out.add(
                                r.copy(
                                    bold = r.bold || "b" in stack, italic = r.italic || "i" in stack,
                                    strike = r.strike || "s" in stack, underline = true,
                                    linkUrl = if (isAnchor) null else url,
                                    linkAnchor = if (isAnchor) url.substring(1) else null
                                )
                            )
                        }
                        i += m.value.length
                    } else if (Regex("^\\[\\^[^\\]]+\\]").containsMatchIn(rest)) {
                        val m2 = Regex("^\\[\\^([^\\]]+)\\]").find(rest)!!
                        buf.append(" [^").append(m2.groupValues[1]).append("]")
                        i += m2.value.length
                    } else { buf.append('['); i++ }
                }
                rest.startsWith("***") -> { toggle("b"); toggle("i"); i += 3 }
                rest.startsWith("**") -> { toggle("b"); i += 2 }
                rest.startsWith("~~") -> { toggle("s"); i += 2 }
                rest.startsWith("*") -> { toggle("i"); i++ }
                rest.startsWith("<u>") -> { flush(); stack.add("u"); i += 3 }
                rest.startsWith("</u>") -> { toggle("u"); i += 4 }
                rest.startsWith("<sup>") -> { flush(); stack.add("sup"); i += 5 }
                rest.startsWith("</sup>") -> { toggle("sup"); i += 6 }
                rest.startsWith("<sub>") -> { flush(); stack.add("sub"); i += 5 }
                rest.startsWith("</sub>") -> { toggle("sub"); i += 6 }
                rest.startsWith("<br>") || rest.startsWith("<br/>") -> {
                    flush()
                    out.add(flags().copy(breakType = "line"))
                    i += if (rest.startsWith("<br/>")) 5 else 4
                }
                else -> { buf.append(rest[0]); i++ }
            }
        }
        flush()
        return out
    }

    // ---------------- writing ----------------

    fun writeDocument(file: File, doc: DocxDocument) {
        val entries = LinkedHashMap<String, ByteArray>()
        val referencedMedia = mutableSetOf<String>()
        for (block in doc.blocks) {
            when (block) {
                is DocxBlock.ParagraphBlock -> block.paragraph.runs.forEach { r ->
                    r.imageTarget?.let { referencedMedia.add(normalizeMediaPath(it)) }
                }
                is DocxBlock.TableBlock -> block.table.forEach { row ->
                    row.cells.forEach { cell -> cell.paragraphs.forEach { p ->
                        p.runs.forEach { r -> r.imageTarget?.let { referencedMedia.add(normalizeMediaPath(it)) } }
                    } }
                }
            }
        }
        val hasLists = doc.blocks.any {
            it is DocxBlock.ParagraphBlock && it.paragraph.listLevel >= 0
        } || doc.blocks.any {
            it is DocxBlock.TableBlock && it.table.any { r -> r.cells.any { c -> c.paragraphs.any { p -> p.listLevel >= 0 } } }
        }
        val hasImages = referencedMedia.isNotEmpty()

        // Relationship ids: fixed low ids, then links/images allocated sequentially.
        var nextRid = 10
        fun allocRid(): String = "rId${nextRid++}"
        val linkRels = linkedMapOf<String, String>() // url -> rid
        val imageRels = linkedMapOf<String, String>() // entry -> rid
        fun linkRid(url: String): String = linkRels.getOrPut(url) { allocRid() }
        fun imageRid(entry: String): String = imageRels.getOrPut(entry) { allocRid() }

        // Pre-allocate so document.xml generation can use them.
        fun scanRuns(runs: List<DocxRun>) {
            for (r in runs) {
                r.linkUrl?.let { linkRid(it) }
                r.imageTarget?.let { imageRid(normalizeMediaPath(it)) }
            }
        }
        for (block in doc.blocks) {
            when (block) {
                is DocxBlock.ParagraphBlock -> scanRuns(block.paragraph.runs)
                is DocxBlock.TableBlock -> block.table.forEach { row -> row.cells.forEach { c -> c.paragraphs.forEach { scanRuns(it.runs) } } }
            }
        }

        val w = StringBuilder()
        w.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        w.append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="$NS_R" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture"><w:body>""")
        for (block in doc.blocks) {
            when (block) {
                is DocxBlock.ParagraphBlock -> w.append(paragraphXml(block.paragraph, ::linkRid, ::imageRid))
                is DocxBlock.TableBlock -> w.append(tableXml(block.table, ::linkRid, ::imageRid))
            }
        }
        w.append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="720" w:footer="720" w:gutter="0"/></w:sectPr>""")
        w.append("</w:body></w:document>")

        val mediaExts = referencedMedia.mapNotNull { entry ->
            val ext = entry.substringAfterLast('.', "").lowercase(Locale.US)
            if (ext.isBlank()) null else ext to mimeForExt(ext)
        }.distinctBy { it.first }

        val ct = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            for ((ext, mime) in mediaExts) append("""<Default Extension="$ext" ContentType="$mime"/>""")
            append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
            append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
            if (hasLists) append("""<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>""")
            if (doc.title != null) append("""<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""")
            append("</Types>")
        }
        entries["[Content_Types].xml"] = ct.toByteArray(Charsets.UTF_8)

        val rootRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""")
            if (doc.title != null) append("""<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>""")
            append("</Relationships>")
        }
        entries["_rels/.rels"] = rootRels.toByteArray(Charsets.UTF_8)

        val docRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            append("""<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            if (hasLists) append("""<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>""")
            for ((url, rid) in linkRels) {
                append("""<Relationship Id="$rid" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="${XmlDom.escape(url)}" TargetMode="External"/>""")
            }
            for ((entry, rid) in imageRels) {
                val target = entry.removePrefix("word/")
                append("""<Relationship Id="$rid" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${XmlDom.escape(target)}"/>""")
            }
            append("</Relationships>")
        }
        entries["word/_rels/document.xml.rels"] = docRels.toByteArray(Charsets.UTF_8)
        entries["word/document.xml"] = w.toString().toByteArray(Charsets.UTF_8)
        entries["word/styles.xml"] = stylesXml().toByteArray(Charsets.UTF_8)
        if (hasLists) entries["word/numbering.xml"] = numberingXml().toByteArray(Charsets.UTF_8)
        if (doc.title != null) {
            entries["docProps/core.xml"] = coreXml(doc.title).toByteArray(Charsets.UTF_8)
        }
        for (entry in referencedMedia) {
            val bytes = doc.media[entry] ?: doc.media[entry.removePrefix("word/")]
            if (bytes != null) entries[entry] = bytes
        }
        // Keep write atomic via shared helper.
        writeZip(file, entries)
    }

    private fun mimeForExt(ext: String): String = when (ext.lowercase(Locale.US)) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "tif", "tiff" -> "image/tiff"
        "emf" -> "image/x-emf"
        "wmf" -> "image/x-wmf"
        else -> "image/$ext"
    }

    private fun paragraphXml(
        p: DocxParagraph,
        linkRid: (String) -> String,
        imageRid: (String) -> String
    ): String = buildString {
        append("<w:p>")
        val heading = p.headingLevel()
        val pStyle = when {
            heading in 1..6 -> "Heading$heading"
            p.quote -> "Quote"
            p.listLevel >= 0 -> "ListParagraph"
            !p.styleId.isNullOrBlank() && p.styleId in setOf("Normal", "Title") -> p.styleId
            else -> null
        }
        val needPPr = pStyle != null || p.listLevel >= 0 || p.align != null
        if (needPPr) {
            append("<w:pPr>")
            if (pStyle != null) append("""<w:pStyle w:val="$pStyle"/>""")
            if (p.listLevel >= 0) {
                val numId = if (p.listOrdered) 2 else 1
                append("""<w:numPr><w:ilvl w:val="${p.listLevel.coerceIn(0, 8)}"/><w:numId w:val="$numId"/></w:numPr>""")
            }
            if (p.align != null) append("""<w:jc w:val="${XmlDom.escape(p.align)}"/>""")
            append("</w:pPr>")
        }
        for (r in p.runs) append(runXml(r, linkRid, imageRid))
        append("</w:p>")
    }

    private fun runXml(r: DocxRun, linkRid: (String) -> String, imageRid: (String) -> String): String {
        if (r.breakType == "page") return """<w:r><w:br w:type="page"/></w:r>"""
        if (r.breakType == "line") return """<w:r><w:br/></w:r>"""
        if (r.imageTarget != null) {
            val rid = imageRid(normalizeMediaPath(r.imageTarget))
            val alt = XmlDom.escape(r.imageAlt.ifBlank { "image" })
            return """<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="1828800" cy="1371600"/><wp:docPr id="1" name="$alt" descr="$alt"/><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="0" name="$alt"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="$rid"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="1828800" cy="1371600"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>"""
        }
        val inner = buildString {
            append(runPrXml(r))
            // Split text on line breaks / tabs.
            val parts = r.text.split("\n")
            parts.forEachIndexed { idx, part ->
                if (idx > 0) append("<w:br/>")
                val tabParts = part.split("\t")
                tabParts.forEachIndexed { ti, tp ->
                    if (ti > 0) append("<w:tab/>")
                    if (tp.isNotEmpty()) append("""<w:t xml:space="preserve">${XmlDom.escape(tp)}</w:t>""")
                }
            }
        }
        val linkUrl = r.linkUrl
        val anchor = r.linkAnchor
        return if (linkUrl != null) {
            """<w:hyperlink r:id="${linkRid(linkUrl)}"><w:r>$inner</w:r></w:hyperlink>"""
        } else if (anchor != null) {
            """<w:hyperlink w:anchor="${XmlDom.escape(anchor)}"><w:r>$inner</w:r></w:hyperlink>"""
        } else "<w:r>$inner</w:r>"
    }

    private fun runPrXml(r: DocxRun): String {
        val sb = StringBuilder()
        if (r.bold) sb.append("<w:b/>")
        if (r.italic) sb.append("<w:i/>")
        if (r.strike) sb.append("<w:strike/>")
        r.colorHex?.takeIf { it.isNotBlank() }?.let { sb.append("""<w:color w:val="${XmlDom.escape(it)}"/>""") }
        if (r.underline) sb.append("""<w:u w:val="single"/>""")
        when {
            r.superscript -> sb.append("""<w:vertAlign w:val="superscript"/>""")
            r.subscript -> sb.append("""<w:vertAlign w:val="subscript"/>""")
        }
        return if (sb.isEmpty()) "" else "<w:rPr>$sb</w:rPr>"
    }

    private fun tableXml(
        rows: List<DocxTableRow>,
        linkRid: (String) -> String,
        imageRid: (String) -> String
    ): String = buildString {
        append("""<w:tbl><w:tblPr><w:tblStyle w:val="TableGrid"/><w:tblW w:w="0" w:type="auto"/></w:tblPr>""")
        val colCount = rows.maxOfOrNull { it.cells.sumOf { c -> c.gridSpan } } ?: 1
        append("<w:tblGrid>")
        repeat(colCount.coerceAtLeast(1)) { append("""<w:gridCol w:w="2500"/>""") }
        append("</w:tblGrid>")
        rows.forEachIndexed { rowIdx, row ->
            append("<w:tr>")
            if (row.isHeader || rowIdx == 0 && rows.size > 1 && row.cells.any { c -> c.paragraphs.any { p -> p.runs.any { it.bold } } }) {
                append("""<w:trPr><w:tblHeader w:val="true"/></w:trPr>""")
            }
            for (cell in row.cells) {
                append("<w:tc>")
                if (cell.gridSpan > 1) append("""<w:tcPr><w:gridSpan w:val="${cell.gridSpan}"/></w:tcPr>""")
                for (p in cell.paragraphs) append(paragraphXml(p, linkRid, imageRid))
                if (cell.paragraphs.isEmpty()) append("<w:p/>")
                append("</w:tc>")
            }
            append("</w:tr>")
        }
        append("</w:tbl>")
    }

    private fun coreXml(title: String): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>${XmlDom.escape(title)}</dc:title></cp:coreProperties>"""

    private fun stylesXml(): String {
        val heading = (1..6).joinToString("") { lvl ->
            val sz = when (lvl) { 1 -> 32; 2 -> 28; 3 -> 26; else -> 24 }
            val spaceBefore = if (lvl == 1) 480 else 240
            """<w:style w:type="paragraph" w:styleId="Heading$lvl"><w:name w:val="heading $lvl"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="$spaceBefore" w:after="80"/><w:outlineLvl w:val="${lvl - 1}"/></w:pPr><w:rPr><w:b/><w:sz w:val="$sz"/><w:szCs w:val="$sz"/></w:rPr></w:style>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri"/><w:sz w:val="22"/><w:szCs w:val="22"/></w:rPr></w:rPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style><w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:basedOn w:val="Normal"/><w:rPr><w:b/><w:sz w:val="52"/><w:szCs w:val="52"/></w:rPr></w:style>$heading<w:style w:type="paragraph" w:styleId="Quote"><w:name w:val="Quote"/><w:basedOn w:val="Normal"/><w:pPr><w:spacing w:before="120" w:after="120"/></w:pPr><w:rPr><w:i/></w:rPr></w:style><w:style w:type="paragraph" w:styleId="ListParagraph"><w:name w:val="List Paragraph"/><w:basedOn w:val="Normal"/></w:style><w:style w:type="table" w:styleId="TableGrid"><w:name w:val="Table Grid"/><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/><w:left w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/><w:right w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="BFBFBF"/></w:tblBorders></w:tblPr></w:style></w:styles>"""
    }

    private fun numberingXml(): String {
        fun levels(fmt: String, text: String): String = (0..8).joinToString("") { lvl ->
            val indent = 720 + lvl * 360
            """<w:lvl w:ilvl="$lvl"><w:start w:val="1"/><w:numFmt w:val="$fmt"/><w:lvlText w:val="$text"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="$indent" w:hanging="360"/></w:pPr></w:lvl>"""
        }
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:abstractNum w:abstractNumId="0">${levels("bullet", "•")}</w:abstractNum><w:abstractNum w:abstractNumId="1">${levels("decimal", "%1.")}</w:abstractNum><w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num><w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num></w:numbering>"""
    }
}
