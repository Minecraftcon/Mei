package com.shado.localai.ui

import android.graphics.Color
import android.graphics.Typeface
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.util.LruCache
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.latex.JLatexMathPlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.inlineparser.MarkwonInlineParserPlugin
import androidx.compose.ui.graphics.Color as ComposeColor

private sealed class MdSegment {
    data class Prose(val text: String) : MdSegment()
    data class Table(val rows: List<List<String>>) : MdSegment()
    data class Code(val code: String, val lang: String) : MdSegment()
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
    textColor: Int = Color.parseColor("#E3E3E3")
) {
    val context = LocalContext.current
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
                                movementMethod = LinkMovementMethod.getInstance()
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
                    ComposeMarkdownTable(seg.rows)
                }

                is MdSegment.Code -> {
                    Surface(
                        color = ComposeColor(0xFF141517),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ComposeColor(0xFF232426)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = seg.code,
                                color = ComposeColor(0xFFE3E3E3),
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

@Composable
private fun ComposeMarkdownTable(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    val colCount = rows.maxOf { it.size }
    val colWidths: List<Dp> = remember(rows) {
        (0 until colCount).map { col ->
            val maxChars = rows.maxOf { row -> row.getOrElse(col) { "" }.length }
            (maxChars * 10 + 28).coerceIn(90, 260).dp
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
                        Box(
                            modifier = Modifier
                                .width(colWidths[col])
                                .padding(end = 16.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Text(
                                text = cell,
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
            proseBuf.appendLine(line)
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
