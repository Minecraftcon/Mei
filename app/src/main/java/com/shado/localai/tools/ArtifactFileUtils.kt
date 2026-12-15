package com.shado.localai.tools

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.floor

object ArtifactFileUtils {

    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    fun isImageSource(source: String): Boolean {
        val cleaned = source.substringBefore('?').substringBefore('#').trim().lowercase()
        val ext = cleaned.substringAfterLast('.', "")
        if (ext in IMAGE_EXTS) return true
        // HTTP(S) URLs without an explicit non-image extension default to image rendering
        if ((cleaned.startsWith("http://") || cleaned.startsWith("https://")) &&
            ext !in setOf("pdf", "xlsx", "xls", "csv", "txt", "md", "json", "py", "kt", "js", "ts", "html", "xml", "zip", "docx", "doc", "pptx", "ppt", "odt", "ods")
        ) {
            return true
        }
        return false
    }

    fun resolveLocalArtifactFile(source: String, conversationId: Long): File? {
        val cleaned = decodePercent(source.removePrefix("file://").trim())
        if (cleaned.startsWith("http://", ignoreCase = true) || cleaned.startsWith("https://", ignoreCase = true)) {
            return null
        }
        val candidates = buildList {
            if (conversationId > 0L && (cleaned == "/artifacts" || cleaned.startsWith("/artifacts/"))) {
                val rel = cleaned.removePrefix("/artifacts").trimStart('/')
                add(File(AlpineSandbox.artifactDirForId(conversationId), rel))
            }
            if (cleaned.startsWith("~/")) {
                val rel = cleaned.removePrefix("~/")
                add(File(ToolDaemon.homeDir, rel))
                add(File(AlpineSandbox.alpineRootDir, "root/$rel"))
            } else if (File(cleaned).isAbsolute) {
                add(File(cleaned))
                add(File(AlpineSandbox.alpineRootDir, cleaned.removePrefix("/")))
            } else {
                if (conversationId > 0L) {
                    add(File(AlpineSandbox.artifactDirForId(conversationId), cleaned))
                }
                add(File(ToolDaemon.homeDir, cleaned))
                add(File(AlpineSandbox.alpineRootDir, "root/$cleaned"))
            }
        }
        return candidates.firstOrNull { it.exists() && it.isFile }
    }

    /** Percent-decode a path segment (`%20` -> space, `%26` -> &, ...).
     *  '+' is left alone (it is literal in path segments, not form encoding). */
    fun decodePercent(s: String): String {
        if (!s.contains('%')) return s
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length) {
                val hex = s.substring(i + 1, i + 3)
                val v = hex.toIntOrNull(16)
                if (v != null) { bytes.write(v); i += 3; continue }
            }
            bytes.write(c.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return bytes.toString("UTF-8")
    }

    fun mimeTypeFor(file: File): String {
        val ext = file.extension.lowercase()
        return when (ext) {
            "pdf" -> "application/pdf"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "odt" -> "application/vnd.oasis.opendocument.text"
            "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "md" -> "text/markdown"
            "html", "htm" -> "text/html"
            "txt", "log", "py", "kt", "java", "js", "ts", "sh", "xml", "yaml", "yml" -> "text/plain"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    private fun uriForFile(context: Context, file: File): Uri {
        val target = if (file.absolutePath.startsWith(context.filesDir.absolutePath) ||
            file.absolutePath.startsWith(context.cacheDir.absolutePath)
        ) {
            file
        } else {
            val sharedDir = File(context.cacheDir, "shared_artifacts").apply { mkdirs() }
            val copy = File(sharedDir, file.name)
            file.copyTo(copy, overwrite = true)
            copy
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    }

    fun shareFile(context: Context, file: File) {
        val uri = uriForFile(context, file)
        val mime = mimeTypeFor(file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    fun openWithExternalApp(context: Context, file: File): Boolean {
        return runCatching {
            val uri = uriForFile(context, file)
            val mime = mimeTypeFor(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${file.name}"))
            true
        }.getOrDefault(false)
    }

    fun saveToDownloads(context: Context, file: File): String? {
        return runCatching {
            val mime = mimeTypeFor(file)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Downloads/${file.name}"
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
                val dest = File(dir, file.name)
                file.copyTo(dest, overwrite = true)
                dest.absolutePath
            }
        }.getOrNull()
    }
}

object CsvCodec : ArtifactCodec {
    override val supportedExtensions: Set<String> = setOf("csv", "tsv")

    override fun readText(file: File): String = gridToText(readGrid(file))

    override fun writeFromText(file: File, content: String) {
        writeGrid(file, parseText(content))
    }

    fun readGrid(file: File): List<List<String>> {
        val text = runCatching { file.readText(Charsets.UTF_8) }.getOrElse { return listOf(listOf("")) }
        return parseText(text)
    }

    fun parseText(textIn: String): List<List<String>> {
        var text = textIn
        if (text.startsWith("\uFEFF")) text = text.substring(1) // BOM
        if (text.isBlank()) return listOf(listOf(""))
        val delim = sniffDelimiter(text)
        val rows = parseRows(text, delim)
        if (rows.isEmpty()) return listOf(listOf(""))
        val maxCols = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        return rows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
        }
    }

    /** Full RFC-4180-ish parser: quoted fields may contain delimiters,
     *  doubled quotes and embedded newlines. */
    private fun parseRows(text: String, delim: Char): List<List<String>> {
        val rows = mutableListOf<MutableList<String>>()
        var row = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var fieldStarted = false
        var i = 0
        fun endField() {
            row.add(cur.toString()); cur.clear(); fieldStarted = false
        }
        fun endRow() {
            endField(); rows.add(row); row = mutableListOf()
        }
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cur.append('"'); i++ }
                    else inQuotes = false
                } else cur.append(ch)
            } else {
                when {
                    ch == '"' && !fieldStarted -> { inQuotes = true; fieldStarted = true }
                    ch == delim -> endField()
                    ch == '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        endRow()
                    }
                    ch == '\n' -> endRow()
                    else -> { cur.append(ch); if (ch != ' ') fieldStarted = true }
                }
            }
            i++
        }
        // Trailing field/row (skip a phantom empty row after a final newline).
        if (cur.isNotEmpty() || row.isNotEmpty() || fieldStarted) endRow()
        return rows
    }

    private fun sniffDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return ','
        val counts = mutableMapOf(',' to 0, ';' to 0, '\t' to 0)
        var inQuotes = false
        for (ch in firstLine) {
            if (ch == '"') inQuotes = !inQuotes
            else if (!inQuotes && counts.containsKey(ch)) counts[ch] = counts.getValue(ch) + 1
        }
        val best = counts.maxByOrNull { it.value }
        return if (best != null && best.value > 0) best.key else ','
    }

    fun writeGrid(file: File, grid: List<List<String>>) {
        file.writeText(gridToText(grid))
    }

    fun gridToText(grid: List<List<String>>): String = grid.joinToString("\n") { row ->
        row.joinToString(",") { cell ->
            if (cell.contains(',') || cell.contains('"') || cell.contains('\n') || cell.contains('\r')) {
                "\"${cell.replace("\"", "\"\"")}\""
            } else cell
        }
    }
}

/** One worksheet of an XLSX workbook: display-formatted values plus the
 *  structural metadata (merges / column widths) needed to write it back. */
data class XlsxSheetData(
    val name: String,
    val grid: List<List<String>>,
    val mergedRanges: List<String> = emptyList(),
    val colWidths: Map<Int, Float> = emptyMap()
)

object XlsxCodec : ArtifactCodec {
    override val supportedExtensions: Set<String> = setOf("xlsx")

    override fun readText(file: File): String = CsvCodec.gridToText(readGrid(file))

    override fun writeFromText(file: File, content: String) {
        writeGrid(file, CsvCodec.parseText(content))
    }

    // ---------- reading ----------

    fun readWorkbook(file: File): List<XlsxSheetData> {
        val entries = zipEntriesOf(file)
        return readWorkbook(entries)
    }

    fun readWorkbook(entries: Map<String, ByteArray>): List<XlsxSheetData> {
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val styleFmts = entries["xl/styles.xml"]?.let { parseStyleFormats(it) } ?: emptyList()
        val sheetsMeta = parseWorkbookSheets(entries)

        if (sheetsMeta.isEmpty()) {
            val fallback = entries.entries.firstOrNull {
                it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml")
            } ?: return listOf(XlsxSheetData("Sheet1", listOf(listOf(""))))
            return listOf(parseSheet(fallback.value, sharedStrings, styleFmts, "Sheet1"))
        }
        return sheetsMeta.map { (name, target) ->
            val bytes = entries[target]
            if (bytes == null) XlsxSheetData(name, listOf(listOf("")))
            else parseSheet(bytes, sharedStrings, styleFmts, name)
        }
    }

    fun readGrid(file: File): List<List<String>> =
        runCatching { readWorkbook(file).firstOrNull()?.grid ?: listOf(listOf("")) }
            .getOrElse { listOf(listOf("")) }

    /** Sheet name -> worksheet part path, honoring workbook.xml + its rels
     *  (sheet order and rIds in real files rarely match sheetN.xml numbering). */
    private fun parseWorkbookSheets(entries: Map<String, ByteArray>): List<Pair<String, String>> {
        val wbBytes = entries["xl/workbook.xml"] ?: return emptyList()
        val rels = mutableMapOf<String, String>()
        entries["xl/_rels/workbook.xml.rels"]?.let { relBytes ->
            runCatching {
                val doc = XmlDom.parse(relBytes)
                for (rel in XmlDom.descendants(doc.documentElement, "Relationship")) {
                    val id = XmlDom.attr(rel, "Id") ?: continue
                    val target = XmlDom.attr(rel, "Target") ?: continue
                    rels[id] = normalizePartPath("xl", target)
                }
            }
        }
        val out = mutableListOf<Pair<String, String>>()
        runCatching {
            val doc = XmlDom.parse(wbBytes)
            val sheetsEl = XmlDom.descendants(doc.documentElement, "sheet")
            for (sh in sheetsEl) {
                val name = XmlDom.attr(sh, "name") ?: "Sheet${out.size + 1}"
                val state = XmlDom.attr(sh, "state")
                if (state == "veryHidden") continue
                val rid = XmlDom.attr(sh, "id") ?: continue
                val target = rels[rid] ?: continue
                out.add(name to target)
            }
        }
        return out
    }

    private fun normalizePartPath(baseDir: String, target: String): String {
        val t = target.trim()
        if (t.startsWith("/")) return t.trimStart('/')
        if (t.startsWith("xl/")) return t
        return "$baseDir/$t"
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val doc = runCatching { XmlDom.parse(bytes) }.getOrNull() ?: return list
        for (si in XmlDom.children(doc.documentElement, "si")) {
            val sb = StringBuilder()
            // Concatenate every <t> except phonetic guides (<rPh> subtrees).
            fun walk(node: org.w3c.dom.Node, inPhonetic: Boolean) {
                val ln = XmlDom.localName(node)
                val phon = inPhonetic || ln == "rPh"
                if (!phon && ln == "t") sb.append(XmlDom.textOf(node as org.w3c.dom.Element))
                var c = node.firstChild
                while (c != null) { if (!phon) walk(c, phon); c = c.nextSibling }
            }
            walk(si, false)
            list.add(sb.toString())
        }
        return list
    }

    /** cellXfs index -> number-format code (built-in or custom). */
    private fun parseStyleFormats(bytes: ByteArray): List<String> {
        val doc = runCatching { XmlDom.parse(bytes) }.getOrNull() ?: return emptyList()
        val custom = mutableMapOf<Int, String>()
        for (nf in XmlDom.descendants(doc.documentElement, "numFmt")) {
            val id = XmlDom.attr(nf, "numFmtId")?.toIntOrNull() ?: continue
            val code = XmlDom.attr(nf, "formatCode") ?: continue
            custom[id] = code
        }
        val xfs = mutableListOf<String>()
        val cellXfs = XmlDom.descendants(doc.documentElement, "cellXfs").firstOrNull() ?: return xfs
        for (xf in XmlDom.children(cellXfs, "xf")) {
            val id = XmlDom.attr(xf, "numFmtId")?.toIntOrNull() ?: 0
            xfs.add(custom[id] ?: builtinFormat(id))
        }
        return xfs
    }

    private fun builtinFormat(id: Int): String = when (id) {
        0 -> "General"
        1 -> "0"
        2 -> "0.00"
        3 -> "#,##0"
        4 -> "#,##0.00"
        9 -> "0%"
        10 -> "0.00%"
        11 -> "0.00E+00"
        12 -> "# ?/?"
        13 -> "#,##0_);\\(#,##0\\)"
        14 -> "mm-dd-yy"
        15, 16 -> "d-mmm-yy"
        17 -> "mmm-yy"
        18, 19, 20 -> "h:mm AM/PM"
        21 -> "h:mm:ss AM/PM"
        22 -> "m/d/yy h:mm"
        37, 38 -> "#,##0_);\\(#,##0\\)"
        39, 40 -> "#,##0.00_);\\(#,##0.00\\)"
        44 -> "_(\"$\"* #,##0.00_);_(\"$\"* \\(#,##0.00\\);_(\"$\"* \"-\"??_);_(@_)"
        45 -> "mm:ss"
        46 -> "[h]:mm:ss"
        47 -> "mmss.0"
        48 -> "##0.0E+0"
        49 -> "@"
        else -> "General"
    }

    private fun parseSheet(
        bytes: ByteArray,
        sharedStrings: List<String>,
        styleFmts: List<String>,
        name: String
    ): XlsxSheetData {
        val doc = runCatching { XmlDom.parse(bytes) }.getOrNull()
            ?: return XlsxSheetData(name, listOf(listOf("")))

        val merged = mutableListOf<String>()
        for (mc in XmlDom.descendants(doc.documentElement, "mergeCell")) {
            XmlDom.attr(mc, "ref")?.let { merged.add(it) }
        }

        val colWidths = mutableMapOf<Int, Float>()
        for (col in XmlDom.descendants(doc.documentElement, "col")) {
            val min = XmlDom.attr(col, "min")?.toIntOrNull() ?: continue
            val w = XmlDom.attr(col, "width")?.toFloatOrNull() ?: continue
            val max = XmlDom.attr(col, "max")?.toIntOrNull() ?: min
            for (c in min..max) colWidths[c - 1] = w
        }

        val rowsMap = sortedMapOf<Int, MutableMap<Int, String>>()
        var maxRow = -1
        var maxCol = -1

        val sheetData = XmlDom.descendants(doc.documentElement, "sheetData").firstOrNull()
            ?: return XlsxSheetData(name, listOf(listOf("")), merged, colWidths)

        var prevRow = 0
        for (rowEl in XmlDom.children(sheetData, "row")) {
            val rAttr = XmlDom.attr(rowEl, "r")?.toIntOrNull()
            val curRow = if (rAttr != null) rAttr - 1 else prevRow
            prevRow = curRow + 1
            var prevCol = 0
            for (cEl in XmlDom.children(rowEl, "c")) {
                val ref = XmlDom.attr(cEl, "r").orEmpty()
                val colIdx = if (ref.isNotEmpty()) parseColIndex(ref) else prevCol
                prevCol = colIdx + 1
                val type = XmlDom.attr(cEl, "t").orEmpty()
                val styleIdx = XmlDom.attr(cEl, "s")?.toIntOrNull() ?: -1
                val fmt = styleFmts.getOrNull(styleIdx).orEmpty()

                val fEl = XmlDom.firstChild(cEl, "f")
                val vText = XmlDom.firstChild(cEl, "v")?.let { XmlDom.textOf(it) }
                val isEl = XmlDom.firstChild(cEl, "is")

                val value = when (type) {
                    "s" -> vText?.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: vText.orEmpty()
                    "inlineStr" -> isEl?.let { concatT(it) } ?: ""
                    "str" -> vText.orEmpty()             // formula string result
                    "b" -> if (vText == "1" || vText.equals("true", true)) "TRUE" else "FALSE"
                    "e" -> vText.orEmpty()               // error literal, e.g. #DIV/0!
                    "d" -> formatIsoDate(vText.orEmpty()) // ISO-8601 date cells (newer writers)
                    else -> when {
                        isEl != null -> concatT(isEl)
                        vText != null -> formatNumeric(vText, fmt)
                        fEl != null -> "=" + XmlDom.textOf(fEl) // formula with no cached value
                        else -> ""
                    }
                }
                if (value.isNotEmpty() || ref.isNotEmpty()) {
                    rowsMap.getOrPut(curRow) { mutableMapOf() }[colIdx] = value
                    if (curRow > maxRow) maxRow = curRow
                    if (colIdx > maxCol) maxCol = colIdx
                }
            }
        }

        if (rowsMap.isEmpty()) return XlsxSheetData(name, listOf(listOf("")), merged, colWidths)
        val totalRows = (maxRow + 1).coerceAtLeast(1)
        val totalCols = (maxCol + 1).coerceAtLeast(1)
        val grid = List(totalRows) { r ->
            val rMap = rowsMap[r] ?: emptyMap()
            List(totalCols) { c -> rMap[c].orEmpty() }
        }
        return XlsxSheetData(name, grid, merged, colWidths)
    }

    private fun concatT(el: org.w3c.dom.Element): String {
        val sb = StringBuilder()
        fun walk(n: org.w3c.dom.Node) {
            if (XmlDom.localName(n) == "t") sb.append(XmlDom.textOf(n as org.w3c.dom.Element))
            var c = n.firstChild
            while (c != null) { walk(c); c = c.nextSibling }
        }
        walk(el)
        return sb.toString()
    }

    // ---------- value formatting ----------

    private fun formatNumeric(raw: String, fmt: String): String {
        val num = raw.toDoubleOrNull() ?: return raw
        val code = fmt.substringBefore(';').trim()
        if (code.isEmpty() || code == "General" || code == "@") return trimNumber(num, raw)
        if (code.contains('%')) {
            val decimals = decimalsIn(code)
            val pct = num * 100.0
            return (if (decimals > 0) String.format(Locale.US, "%.${decimals}f", pct) else trimNumber(pct, raw)) + "%"
        }
        if (isDateFormat(code)) return formatExcelDate(num, code)
        if (code.contains("E+", ignoreCase = true) || code.contains("E-", ignoreCase = true)) {
            val decimals = decimalsIn(code).coerceAtLeast(0)
            return String.format(Locale.US, "%.${decimals}E", num)
        }
        if (code.contains("#,##0")) {
            val decimals = decimalsIn(code)
            val grouped = String.format(Locale.US, "%,.${decimals}f", num)
            return grouped
        }
        if (code.contains("0.00") || code.matches(Regex("0+\\.0+"))) {
            return String.format(Locale.US, "%.${decimalsIn(code)}f", num)
        }
        return trimNumber(num, raw)
    }

    private fun decimalsIn(code: String): Int {
        val dot = code.indexOf('.')
        if (dot < 0) return 0
        var n = 0
        var i = dot + 1
        while (i < code.length && (code[i] == '0' || code[i] == '#')) { n++; i++ }
        return n
    }

    private fun trimNumber(num: Double, raw: String): String {
        return try {
            BigDecimal(raw).stripTrailingZeros().toPlainString()
        } catch (e: Exception) {
            if (num == floor(num) && num.isFinite()) num.toLong().toString() else raw
        }
    }

    private fun isDateFormat(code: String): Boolean {
        val cleaned = Regex("\"[^\"]*\"").replace(code, "")
            .replace("\\.", "")
            .lowercase(Locale.US)
        if (cleaned.contains("am/pm") || cleaned.contains("a/p")) return true
        // Needs a date/time token; plain numbers contain none of y/d.
        return cleaned.any { it == 'y' || it == 'd' } ||
            Regex("(^|[^a-z])m{1,4}([^a-z]|$)").containsMatchIn(cleaned) && cleaned.any { it == 'h' || it == 's' || it == 'y' || it == 'd' } ||
            cleaned.contains("yyyy") || cleaned.contains("yy") ||
            (cleaned.contains('h') && cleaned.contains(':')) ||
            (cleaned.contains('m') && cleaned.contains(':') && cleaned.contains('s'))
    }

    private fun formatExcelDate(serial: Double, codeHint: String): String {
        val days = floor(serial).toLong()
        val frac = serial - days
        val cal = Calendar.getInstance().apply {
            clear()
            set(1899, Calendar.DECEMBER, 30)
            add(Calendar.DAY_OF_YEAR, days.toInt())
            val secs = Math.round(frac * 86400.0)
            add(Calendar.SECOND, secs.toInt())
        }
        val pattern = excelPatternToSimpleDate(codeHint)
        val onlyTime = !codeHint.lowercase(Locale.US).any { it == 'y' || it == 'd' } &&
            !Regex("m{3,4}").containsMatchIn(codeHint.lowercase(Locale.US))
        return try {
            SimpleDateFormat(pattern, Locale.US).format(cal.time)
        } catch (e: Exception) {
            if (onlyTime) SimpleDateFormat("HH:mm:ss", Locale.US).format(cal.time)
            else SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
    }

    private fun excelPatternToSimpleDate(codeIn: String): String {
        var code = codeIn.substringBefore(';').trim()
        code = Regex("\"[^\"]*\"").replace(code, "")
        code = code.replace("\\", "")
        code = code.replace(Regex("\\[[^\\]]*\\]"), "") // [Red], [$-409] etc.
        if (code.trim().equals("General", true) || code.isEmpty()) return "yyyy-MM-dd"
        val lower = code.lowercase(Locale.US)
        val hasDate = lower.any { it == 'y' || it == 'd' } || Regex("m{3,4}").containsMatchIn(lower)
        val hasTime = lower.contains('h') || (lower.contains(':') && lower.contains('m'))
        return buildString {
            // Token-replace longest-first on the lowercased pattern.
            var rest = code.lowercase(Locale.US)
            rest = rest.replace("am/pm", "a").replace("a/p", "a")
            rest = rest.replace("yyyy", "yyyy").replace("yy", "yy")
            rest = rest.replace("mmmm", "MMMM").replace("mmm", "MMM")
            // mm: month if date present (or a lone mm means month), else minutes.
            rest = rest.replace("mm", if (hasDate || !hasTime) "MM" else "mm")
            rest = rest.replace("m", if (hasDate || !hasTime) "M" else "m")
            rest = rest.replace("dd", "dd").replace("d", "d")
            rest = rest.replace("hh", "HH").replace("h", "H")
            rest = rest.replace("ss", "ss").replace("s", "s")
            append(rest)
        }
    }

    private fun formatIsoDate(raw: String): String {
        // e.g. 2024-03-05T13:45:00 — keep the readable date/time part.
        val m = Regex("^(\\d{4}-\\d{2}-\\d{2})[T ](\\d{2}:\\d{2}).*").find(raw)
        return when {
            m != null -> "${m.groupValues[1]} ${m.groupValues[2]}"
            raw.length >= 10 -> raw.substring(0, 10)
            else -> raw
        }
    }

    // ---------- writing ----------

    fun writeGrid(file: File, grid: List<List<String>>) {
        writeWorkbook(file, listOf(XlsxSheetData("Sheet1", grid)))
    }

    fun writeWorkbook(file: File, sheets: List<XlsxSheetData>) {
        val useSheets = sheets.ifEmpty { listOf(XlsxSheetData("Sheet1", listOf(listOf("")))) }
        val entries = LinkedHashMap<String, ByteArray>()
        fun put(name: String, content: String) { entries[name] = content.toByteArray(Charsets.UTF_8) }

        val ctOverrides = useSheets.indices.joinToString("") { i ->
            """<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        put(
            "[Content_Types].xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>$ctOverrides<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/></Types>"""
        )
        put(
            "_rels/.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
        )
        val sheetTags = useSheets.mapIndexed { i, s ->
            val nm = XmlDom.escape(sanitizeSheetName(s.name, i))
            """<sheet name="$nm" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
        }.joinToString("")
        put(
            "xl/workbook.xml",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheetTags</sheets></workbook>"""
        )
        val wbRels = useSheets.indices.joinToString("") { i ->
            """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
        }
        put(
            "xl/_rels/workbook.xml.rels",
            """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$wbRels</Relationships>"""
        )
        useSheets.forEachIndexed { i, sheet ->
            put("xl/worksheets/sheet${i + 1}.xml", sheetToXml(sheet))
        }
        writeZip(file, entries)
    }

    private fun sanitizeSheetName(name: String, idx: Int): String {
        val cleaned = name.replace(Regex("[\\[\\]:*?/\\\\]"), "").trim().take(31)
        return cleaned.ifBlank { "Sheet${idx + 1}" }
    }

    private fun sheetToXml(sheet: XlsxSheetData): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (sheet.colWidths.isNotEmpty()) {
            append("<cols>")
            for ((cIdx, w) in sheet.colWidths.entries.sortedBy { it.key }) {
                val n = cIdx + 1
                append("""<col min="$n" max="$n" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        sheet.grid.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            append("""<row r="$rNum">""")
            row.forEachIndexed { cIdx, rawVal ->
                if (rawVal.isEmpty()) return@forEachIndexed
                val ref = "${colIndexToName(cIdx)}$rNum"
                when {
                    rawVal == "TRUE" || rawVal == "FALSE" ->
                        append("""<c r="$ref" t="b"><v>${if (rawVal == "TRUE") 1 else 0}</v></c>""")
                    isNumericLiteral(rawVal) ->
                        append("""<c r="$ref"><v>${trimNumber(rawVal.toDouble(), rawVal)}</v></c>""")
                    rawVal.startsWith("=") && rawVal.length > 1 ->
                        append("""<c r="$ref"><f>${XmlDom.escape(rawVal.substring(1))}</f></c>""")
                    else ->
                        append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${XmlDom.escape(rawVal)}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        val merges = sheet.mergedRanges.filter { it.contains(':') }
        if (merges.isNotEmpty()) {
            append("""<mergeCells count="${merges.size}">""")
            for (m in merges) append("""<mergeCell ref="${XmlDom.escape(m)}"/>""")
            append("</mergeCells>")
        }
        append("</worksheet>")
    }

    private fun isNumericLiteral(s: String): Boolean {
        if (!Regex("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?").matches(s)) return false
        // Keep identifiers like 007 / 0123 as text, as spreadsheets users expect.
        val intPart = s.substringBefore('.').substringBefore('e').substringBefore('E').trimStart('-')
        if (intPart.length > 1 && intPart.startsWith("0")) return false
        return s.toDoubleOrNull() != null
    }

    private fun escapeXml(s: String): String = XmlDom.escape(s)

    fun colIndexToName(idx: Int): String {
        var n = idx + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun parseColIndex(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') col = col * 26 + (ch - 'A' + 1)
            else if (ch in 'a'..'z') col = col * 26 + (ch - 'a' + 1)
            else break
        }
        return (col - 1).coerceAtLeast(0)
    }
}
