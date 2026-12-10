package com.shado.localai.ui

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ClickableSpan
import android.util.LruCache
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.tools.ToolDaemon
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.latex.JLatexMathPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.LaunchedEffect
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import androidx.compose.ui.graphics.Color as ComposeColor

private sealed class MdSegment {
    data class Prose(val text: String) : MdSegment()
    @Immutable
    data class Table(val rows: List<List<String>>) : MdSegment()
    data class Code(val code: String, val lang: String) : MdSegment()
    @Immutable
    data class ImageRow(val images: List<Pair<String, String>>) : MdSegment()
}

private object MarkwonCache {
    @Volatile
    private var fullInstance: Markwon? = null
    @Volatile
    private var proseInstance: Markwon? = null

    private val parsedCache = LruCache<String, Spanned>(64)

    fun get(context: android.content.Context, textColor: Int, enableLatex: Boolean): Markwon {
        if (enableLatex) {
            return fullInstance ?: synchronized(this) {
                fullInstance ?: build(context, textColor, true).also { fullInstance = it }
            }
        }
        return proseInstance ?: synchronized(this) {
            proseInstance ?: build(context, textColor, false).also { proseInstance = it }
        }
    }

    fun getOrParse(markwon: Markwon, text: String, useCache: Boolean): Spanned {
        if (!useCache) return markwon.toMarkdown(text)
        return parsedCache.get(text) ?: markwon.toMarkdown(text).also {
            parsedCache.put(text, it)
        }
    }

    private fun build(context: android.content.Context, textColor: Int, enableLatex: Boolean): Markwon {
        val appCtx = context.applicationContext
        val textSizePx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            16f,
            appCtx.resources.displayMetrics
        )
        val builder = Markwon.builder(appCtx)
            .usePlugin(MarkwonInlineParserPlugin.create())
            .usePlugin(StrikethroughPlugin.create())
        if (enableLatex) {
            builder.usePlugin(
                JLatexMathPlugin.create(textSizePx) { b ->
                    b.inlinesEnabled(true)
                    b.blocksEnabled(true)
                    b.theme().textColor(textColor)
                }
            )
        }
        val density = appCtx.resources.displayMetrics.density
        return builder
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureTheme(b: MarkwonTheme.Builder) {
                    b
                        .codeTextColor(Color.parseColor("#A8C7FA"))
                        .codeBackgroundColor(Color.parseColor("#1E1F20"))
                        .codeTypeface(Typeface.MONOSPACE)
                        .blockQuoteColor(Color.parseColor("#3A4254"))
                        .linkColor(Color.parseColor("#A8C7FA"))
                        .bulletWidth((4 * density).toInt())
                        .bulletListItemStrokeWidth((1.2f * density).toInt())
                        .listItemColor(Color.parseColor("#8E918F"))
                        .blockMargin((20 * density).toInt())
                }
            })
            .build()
    }
}

@Composable
fun MarkdownLatexText(
    markdown: String,
    modifier: Modifier = Modifier,
    isStreaming: Boolean = false,
    textColor: Int = Color.parseColor("#E3E3E3"),
    conversationId: Long = 0L,
    onTap: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentOnTap = rememberUpdatedState(onTap)
    val markwon = remember(context, isStreaming) {
        MarkwonCache.get(context, textColor, enableLatex = !isStreaming)
    }

    val segments = remember(markdown) {
        splitMarkdownSegments(normalizeLatexDelimiters(markdown))
    }

    Column(modifier = modifier) {
        segments.forEachIndexed { idx, seg ->
            if (idx > 0) Spacer(modifier = Modifier.height(8.dp))
            when (seg) {
                is MdSegment.Prose -> {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = { ctx ->
                            TextView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT
                                )
                                setTextColor(textColor)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                                typeface = Typeface.MONOSPACE
                                setLineSpacing(0f, 1.25f)
                                val tv = this
                                val detector = GestureDetector(
                                    ctx,
                                    object : GestureDetector.SimpleOnGestureListener() {
                                        override fun onDown(e: MotionEvent): Boolean = true
                                        override fun onSingleTapUp(e: MotionEvent): Boolean {
                                            val spanned = tv.text as? Spanned
                                            val layout = tv.layout
                                            if (spanned != null && layout != null) {
                                                val x = (e.x - tv.totalPaddingLeft + tv.scrollX).toInt()
                                                val y = (e.y - tv.totalPaddingTop + tv.scrollY).toInt()
                                                val line = layout.getLineForVertical(y)
                                                val off = layout.getOffsetForHorizontal(line, x.toFloat())
                                                val links = spanned.getSpans(off, off, ClickableSpan::class.java)
                                                if (links.isNotEmpty()) {
                                                    links[0].onClick(tv)
                                                    return true
                                                }
                                            }
                                            currentOnTap.value?.invoke()
                                            return true
                                        }
                                    }
                                )
                                setOnTouchListener { _, event -> detector.onTouchEvent(event) }
                            }
                        },
                        update = { view ->
                            val tagKey = "${!isStreaming}:${seg.text}"
                            if (view.tag != tagKey) {
                                view.tag = tagKey
                                view.setTextColor(textColor)
                                val spanned = MarkwonCache.getOrParse(markwon, seg.text, useCache = !isStreaming)
                                markwon.setParsedMarkdown(view, spanned)
                            }
                        }
                    )
                }

                is MdSegment.Table -> {
                    ComposeMarkdownTable(seg.rows, conversationId)
                }

                is MdSegment.Code -> {
                    CodeBlockCard(code = seg.code, lang = seg.lang)
                }

                is MdSegment.ImageRow -> {
                    if (seg.images.size == 1) {
                        val (alt, src) = seg.images[0]
                        ComposeMarkdownImage(alt = alt, source = src, maxHeight = 360.dp, conversationId = conversationId)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            seg.images.forEach { (alt, src) ->
                                Box(modifier = Modifier.weight(1f)) {
                                    ComposeMarkdownImage(alt = alt, source = src, maxHeight = 200.dp, conversationId = conversationId)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private object MarkdownImageCache {
    private val cache = LruCache<String, ImageBitmap>(20)

    suspend fun load(source: String, conversationId: Long = 0L): ImageBitmap? {
        val cacheKey = "$conversationId|$source"
        cache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes: ByteArray? = when {
                    source.startsWith("http://", ignoreCase = true) ||
                        source.startsWith("https://", ignoreCase = true) -> {
                        val conn = (URL(source).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 10_000
                            readTimeout = 20_000
                            setRequestProperty("User-Agent", "LocalAI/1.0")
                        }
                        try {
                            if (conn.responseCode in 200..299) {
                                conn.inputStream.use { it.readBytes() }
                            } else null
                        } finally {
                            conn.disconnect()
                        }
                    }
                    else -> {
                        val cleaned = source.removePrefix("file://").trim()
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
                        val file = candidates.firstOrNull { it.exists() && it.isFile }
                        file?.readBytes()
                    }
                }
                if (bytes == null || bytes.isEmpty()) return@runCatching null

                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                var sample = 1
                while (opts.outWidth / sample > 1024 || opts.outHeight / sample > 1024) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()?.also {
                    cache.put(cacheKey, it)
                }
            }.getOrNull()
        }
    }
}

@Composable
private fun ComposeMarkdownImage(
    alt: String,
    source: String,
    maxHeight: Dp = 360.dp,
    conversationId: Long = 0L
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = source, key2 = conversationId) {
        value = MarkdownImageCache.load(source, conversationId)
    }
    var showFullscreen by remember { mutableStateOf(false) }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = alt.ifBlank { "Image" },
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(14.dp))
                .clickable { showFullscreen = true }
        )
        if (showFullscreen) {
            Dialog(
                onDismissRequest = { showFullscreen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ComposeColor(0xFF000000))
                        .clickable { showFullscreen = false }
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = alt.ifBlank { "Fullscreen image" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                    IconButton(
                        onClick = { showFullscreen = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ComposeColor(0x99000000))
                    ) {
                        Icon(
                            Lucide.X,
                            contentDescription = "Close",
                            tint = ComposeColor(0xFFE3E3E3)
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ComposeColor(0xFF141517))
                .padding(12.dp)
        ) {
            Text(
                text = alt.ifBlank { source },
                style = MaterialTheme.typography.bodySmall,
                color = ComposeColor(0xFF8E918F)
            )
        }
    }
}

@Composable
private fun ComposeMarkdownTable(rows: List<List<String>>, conversationId: Long = 0L) {
    if (rows.isEmpty()) return
    val colCount = rows.maxOf { it.size }
    val imgRegex = remember { Regex("^!\\[([^\\]]*)\\]\\(([^)\\s]+)\\)$") }
    val colWidths: List<Dp> = remember(rows) {
        (0 until colCount).map { col ->
            val hasImage = rows.any { row -> imgRegex.matches(row.getOrElse(col) { "" }.trim()) }
            if (hasImage) {
                160.dp
            } else {
                val maxChars = rows.maxOf { row -> row.getOrElse(col) { "" }.length }
                (maxChars * 10 + 28).coerceIn(90, 260).dp
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Column {
            rows.forEachIndexed { rowIdx, row ->
                val isHeader = rowIdx == 0
                Row {
                    for (col in 0 until colCount) {
                        val cell = row.getOrElse(col) { "" }
                        val imgMatch = imgRegex.find(cell.trim())
                        Box(
                            modifier = Modifier
                                .width(colWidths[col])
                                .padding(end = 16.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            if (imgMatch != null) {
                                ComposeMarkdownImage(
                                    alt = imgMatch.groupValues[1],
                                    source = imgMatch.groupValues[2],
                                    maxHeight = 160.dp,
                                    conversationId = conversationId
                                )
                            } else {
                                val formattedCell = remember(cell, isHeader) {
                                    parseInlineMarkdown(cell, baseBold = isHeader)
                                }
                                Text(
                                    text = formattedCell,
                                    color = if (isHeader) ComposeColor(0xFFE3E3E3) else ComposeColor(0xFFBDC1C6),
                                    fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(code: String, lang: String) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Surface(
        color = ComposeColor(0xFF141517),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ComposeColor(0xFF232426)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ComposeColor(0xFF1B1C1F))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lang.ifBlank { "code" },
                    color = ComposeColor(0xFF8E918F),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            clipboardManager.setText(AnnotatedString(code))
                            copied = true
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Lucide.Check else Lucide.Copy,
                        contentDescription = "Copy code",
                        tint = if (copied) ComposeColor(0xFFA8C7FA) else ComposeColor(0xFF8E918F),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        color = if (copied) ComposeColor(0xFFA8C7FA) else ComposeColor(0xFF8E918F),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = code,
                        color = ComposeColor(0xFFE3E3E3),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

private val INLINE_MD_REGEX = Regex(
    "`([^`]+)`|\\[([^\\]]+)\\]\\(([^)]+)\\)|\\*\\*([^*]+)\\*\\*|~~([^~]+)~~|\\*([^*]+)\\*"
)

private fun parseInlineMarkdown(text: String, baseBold: Boolean): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (m in INLINE_MD_REGEX.findAll(text)) {
        if (m.range.first > cursor) {
            append(text.substring(cursor, m.range.first))
        }
        val code = m.groups[1]?.value
        val linkLabel = m.groups[2]?.value
        val bold = m.groups[4]?.value
        val strike = m.groups[5]?.value
        val italic = m.groups[6]?.value
        when {
            code != null -> withStyle(
                SpanStyle(
                    color = ComposeColor(0xFFA8C7FA),
                    background = ComposeColor(0xFF1E1F20),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (baseBold) FontWeight.Bold else FontWeight.Normal
                )
            ) { append(code) }
            linkLabel != null -> withStyle(
                SpanStyle(
                    color = ComposeColor(0xFFA8C7FA),
                    textDecoration = TextDecoration.Underline
                )
            ) { append(linkLabel) }
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            strike != null -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(strike) }
            italic != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
        }
        cursor = m.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

private fun splitMarkdownSegments(input: String): List<MdSegment> {
    val lines = input.lines()
    val result = mutableListOf<MdSegment>()
    val proseBuf = StringBuilder()
    val codeBuf = StringBuilder()
    var codeLang = ""
    val tableLines = mutableListOf<String>()
    var inCodeBlock = false

    fun flushProse() {
        val text = proseBuf.toString().trimEnd()
        if (text.isNotEmpty()) result.add(MdSegment.Prose(text))
        proseBuf.clear()
    }

    fun flushTable() {
        if (tableLines.isNotEmpty()) {
            val parsed = parseTableRows(tableLines)
            if (parsed.isNotEmpty()) {
                result.add(MdSegment.Table(parsed))
            } else {
                proseBuf.append(tableLines.joinToString("\n")).append("\n")
                flushProse()
            }
            tableLines.clear()
        }
    }

    for (line in lines) {
        val trimmed = line.trim()
        if (trimmed.startsWith("```")) {
            if (!inCodeBlock) {
                flushTable()
                flushProse()
                inCodeBlock = true
                codeLang = trimmed.removePrefix("```").trim()
                codeBuf.clear()
            } else {
                result.add(MdSegment.Code(codeBuf.toString().trimEnd(), codeLang))
                codeBuf.clear()
                inCodeBlock = false
            }
            continue
        }

        if (inCodeBlock) {
            codeBuf.appendLine(line)
            continue
        }

        val isTableLine = trimmed.startsWith("|") && trimmed.indexOf('|', startIndex = 1) > 0
        if (isTableLine) {
            flushProse()
            tableLines.add(trimmed)
        } else {
            flushTable()
            val imgRegex = Regex("!\\[([^\\]]*)\\]\\(([^)\\s]+)\\)")
            val matches = imgRegex.findAll(line).toList()
            if (matches.isEmpty()) {
                proseBuf.appendLine(line)
            } else {
                val lineImages = mutableListOf<Pair<String, String>>()
                var cursor = 0
                for (m in matches) {
                    val before = line.substring(cursor, m.range.first)
                    if (before.isNotBlank()) {
                        if (lineImages.isNotEmpty()) {
                            result.add(MdSegment.ImageRow(lineImages.toList()))
                            lineImages.clear()
                        }
                        proseBuf.appendLine(before)
                    }
                    flushProse()
                    lineImages.add(m.groupValues[1] to m.groupValues[2])
                    cursor = m.range.last + 1
                }
                if (lineImages.isNotEmpty()) {
                    result.add(MdSegment.ImageRow(lineImages.toList()))
                }
                val after = line.substring(cursor)
                if (after.isNotBlank()) proseBuf.appendLine(after)
            }
        }
    }

    if (inCodeBlock && codeBuf.isNotEmpty()) {
        result.add(MdSegment.Code(codeBuf.toString().trimEnd(), codeLang))
    }
    flushTable()
    flushProse()

    return if (result.isEmpty()) listOf(MdSegment.Prose(input)) else result
}

private fun parseTableRows(lines: List<String>): List<List<String>> {
    val separatorRegex = Regex("^\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?$")
    return lines
        .filterNot { separatorRegex.matches(it.trim()) }
        .map { line ->
            line.trim()
                .removePrefix("|")
                .removeSuffix("|")
                .split("|")
                .map { it.trim() }
        }
}

private fun normalizeLatexDelimiters(input: String): String {
    var out = input
        .replace("\\[", "$$")
        .replace("\\]", "$$")
        .replace("\\(", "$$")
        .replace("\\)", "$$")
    // Convert single $...$ inline LaTeX to $$...$$ (which Markwon JLatexMathPlugin expects)
    val singleDollarRegex = Regex("(?<!\\$)\\$(?!\\$)([^\\n$]+?)(?<!\\$)\\$(?!\\$)")
    out = singleDollarRegex.replace(out) { m ->
        val inner = m.groupValues[1]
        if (inner.isBlank() || inner.first().isDigit() && !inner.contains('\\') && !inner.contains('^') && !inner.contains('_')) {
            m.value // keep currency like $5 or $10
        } else {
            "$$${inner}$$"
        }
    }
    return out
}
