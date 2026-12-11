package com.shado.localai.tools

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Xml
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArtifactFileUtils {

    private val IMAGE_EXTS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")

    fun isImageSource(source: String): Boolean {
        val cleaned = source.substringBefore('?').substringBefore('#').trim().lowercase()
        val ext = cleaned.substringAfterLast('.', "")
        if (ext in IMAGE_EXTS) return true
        // HTTP(S) URLs without an explicit non-image extension default to image rendering
        if ((cleaned.startsWith("http://") || cleaned.startsWith("https://")) &&
            ext !in setOf("pdf", "xlsx", "xls", "csv", "txt", "md", "json", "py", "kt", "js", "ts", "html", "xml", "zip", "docx", "doc")
        ) {
            return true
        }
        return false
    }

    fun resolveLocalArtifactFile(source: String, conversationId: Long): File? {
        val cleaned = source.removePrefix("file://").trim()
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

    fun mimeTypeFor(file: File): String {
        val ext = file.extension.lowercase()
        return when (ext) {
            "pdf" -> "application/pdf"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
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

object CsvCodec {
    fun readGrid(file: File): List<List<String>> {
        val lines = runCatching { file.readLines() }.getOrElse { return listOf(listOf("")) }
        if (lines.isEmpty()) return listOf(listOf(""))
        val rows = lines.map { parseCsvLine(it) }
        val maxCols = (rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        return rows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
        }
    }

    fun writeGrid(file: File, grid: List<List<String>>) {
        val text = grid.joinToString("\n") { row ->
            row.joinToString(",") { cell ->
                if (cell.contains(',') || cell.contains('"') || cell.contains('\n')) {
                    "\"${cell.replace("\"", "\"\"")}\""
                } else {
                    cell
                }
            }
        }
        file.writeText(text)
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        out.add(cur.toString())
                        cur.clear()
                    }
                    else -> cur.append(ch)
                }
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}

object XlsxCodec {
    fun readGrid(file: File): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return listOf(listOf(""))
        return parseSheet(sheetBytes, sharedStrings)
    }

    fun writeGrid(file: File, grid: List<List<String>>) {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            fun putEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            putEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            putEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            putEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Sheet1" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )
            putEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                grid.forEachIndexed { rIdx, row ->
                    val rNum = rIdx + 1
                    append("""<row r="$rNum">""")
                    row.forEachIndexed { cIdx, rawVal ->
                        val ref = "${colIndexToName(cIdx)}$rNum"
                        val num = rawVal.toDoubleOrNull()
                        if (rawVal.isNotEmpty() && num != null && !rawVal.startsWith("0") || rawVal == "0") {
                            append("""<c r="$ref"><v>$rawVal</v></c>""")
                        } else if (rawVal.isNotEmpty()) {
                            append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(rawVal)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            putEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        FileOutputStream(file).use { it.write(out.toByteArray()) }
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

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
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
            } else break
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> {
                        inSi = false
                        list.add(current.toString())
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rowsMap = sortedMapOf<Int, MutableMap<Int, String>>()
        var maxRow = 0
        var maxCol = 0

        val parser = Xml.newPullParser().apply {
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
        var curRow = 0
        var curCol = 0
        var curType = ""
        var inV = false
        var inT = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        val rAttr = parser.getAttributeValue(null, "r")?.toIntOrNull()
                        curRow = if (rAttr != null) rAttr - 1 else maxRow
                        if (curRow > maxRow) maxRow = curRow
                    }
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        curCol = if (ref.isNotEmpty()) parseColIndex(ref) else curCol
                        if (curCol > maxCol) maxCol = curCol
                        curType = parser.getAttributeValue(null, "t").orEmpty()
                        valueBuf.clear()
                    }
                    "v" -> inV = true
                    "t" -> inT = true
                }
                XmlPullParser.TEXT -> if (inV || inT) valueBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "c" -> {
                        val raw = valueBuf.toString()
                        val resolved = when (curType) {
                            "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            else -> raw
                        }
                        rowsMap.getOrPut(curRow) { mutableMapOf() }[curCol] = resolved
                        curCol++
                    }
                }
            }
            event = parser.next()
        }

        if (rowsMap.isEmpty()) return listOf(listOf(""))
        val totalRows = (maxRow + 1).coerceAtLeast(1)
        val totalCols = (maxCol + 1).coerceAtLeast(1)
        return List(totalRows) { r ->
            val rMap = rowsMap[r] ?: emptyMap()
            List(totalCols) { c -> rMap[c].orEmpty() }
        }
    }
}
