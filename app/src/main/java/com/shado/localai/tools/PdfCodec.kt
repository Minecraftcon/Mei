package com.shado.localai.tools

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream

data class PdfDrawStroke(
    val pageIndex: Int,
    val points: List<Pair<Float, Float>>, // normalized 0..1 (x from left, y from top)
    val isHighlight: Boolean,
    val colorArgb: Int
)

data class PdfDrawText(
    val pageIndex: Int,
    val xFrac: Float,
    val yFrac: Float,
    val text: String,
    val colorArgb: Int
)

data class PdfDrawPin(
    val pageIndex: Int,
    val xFrac: Float,
    val yFrac: Float,
    val label: String
)

data class PdfOutlineEntry(val title: String, val pageIndex: Int?, val depth: Int)

data class PdfInfo(
    val pageCount: Int = 0,
    val outline: List<PdfOutlineEntry> = emptyList(),
    val title: String? = null,
    val author: String? = null
)

/**
 * PdfBox-Android backed PDF capabilities PdfRenderer cannot provide:
 * text-layer extraction, document outline/metadata, and vector annotation
 * saving (appends a content stream to the original pages instead of
 * rasterizing the whole document). Display still uses PdfRenderer.
 */
object PdfCodec : ArtifactCodec {
    override val supportedExtensions: Set<String> = setOf("pdf")

    override fun readText(file: File): String = extractTextByPage(file).joinToString("\n\n")

    override fun writeFromText(file: File, content: String) {
        throw UnsupportedOperationException("Direct PDF text overwrite is not supported")
    }

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                PDFBoxResourceLoader.init(context.applicationContext)
                initialized = true
            }
        }
    }

    fun loadInfo(file: File): PdfInfo {
        val outline = mutableListOf<PdfOutlineEntry>()
        var count = 0
        var title: String? = null
        var author: String? = null
        PDDocument.load(file).use { doc ->
            count = doc.numberOfPages
            doc.documentInformation?.let {
                title = it.title?.takeIf { t -> t.isNotBlank() }
                author = it.author?.takeIf { a -> a.isNotBlank() }
            }
            runCatching {
                val root = doc.documentCatalog.documentOutline ?: run {
                    android.util.Log.w("PdfCodec", "No document outline in ${file.name}")
                    return@runCatching
                }
                fun walkOutline(
                    first: com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem?,
                    depth: Int
                ) {
                    var item = first
                    while (item != null) {
                        val destPage = runCatching {
                            item.findDestinationPage(doc)
                                ?.let { p -> doc.pages.indexOf(p) }
                                ?.takeIf { idx -> idx >= 0 }
                        }.getOrNull()
                        outline.add(PdfOutlineEntry(item.title.orEmpty(), destPage, depth))
                        walkOutline(item.firstChild, depth + 1)
                        item = item.nextSibling
                    }
                }
                walkOutline(root.firstChild, 0)
            }
        }
        return PdfInfo(count, outline, title, author)
    }

    fun extractTextByPage(file: File, maxCharsPerPage: Int = 20_000): List<String> {
        val stripper = PDFTextStripper()
        val out = mutableListOf<String>()
        PDDocument.load(file).use { doc ->
            stripper.startPage = 1
            stripper.endPage = doc.numberOfPages
            for (p in 1..doc.numberOfPages) {
                stripper.startPage = p
                stripper.endPage = p
                val text = runCatching { stripper.getText(doc) }.getOrDefault("")
                out.add(text.take(maxCharsPerPage).trim())
            }
        }
        return out
    }

    /**
     * Appends annotation drawings/text/pins as vector content on the original
     * pages and writes to [outFile]. Returns false if there is nothing to add.
     */
    fun appendAnnotations(
        source: File,
        outFile: File,
        strokes: List<PdfDrawStroke>,
        texts: List<PdfDrawText>,
        pins: List<PdfDrawPin>
    ): Boolean {
        if (strokes.isEmpty() && texts.isEmpty() && pins.isEmpty()) return false
        PDDocument.load(source).use { doc ->
            val strokesAsc = strokes.withIndex().groupBy({ it.value.pageIndex }, { it })
            for (pageIdx in 0 until doc.numberOfPages) {
                val pageStrokes = strokes.filter { it.pageIndex == pageIdx }
                val pageTexts = texts.filter { it.pageIndex == pageIdx }
                val pagePins = pins.filter { it.pageIndex == pageIdx }
                if (pageStrokes.isEmpty() && pageTexts.isEmpty() && pagePins.isEmpty()) continue
                val page = doc.getPage(pageIdx)
                val box: PDRectangle = page.mediaBox ?: PDRectangle.A4
                val w = box.width
                val h = box.height
                val scale = (w / 612f).coerceIn(0.6f, 2.5f)

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    // Strokes / highlights
                    for (stroke in pageStrokes) {
                        if (stroke.points.size < 2) continue
                        if (stroke.isHighlight) {
                            val gs = PDExtendedGraphicsState()
                            gs.nonStrokingAlphaConstant = 0.35f
                            gs.strokingAlphaConstant = 0.35f
                            runCatching { cs.setGraphicsStateParameters(gs) }
                        }
                        val (r, g, b) = argb(stroke.colorArgb)
                        cs.setStrokingColor(r, g, b)
                        cs.setLineCapStyle(1) // round
                        cs.setLineJoinStyle(1) // round
                        cs.setLineWidth(if (stroke.isHighlight) 16f * scale else 2.2f * scale)
                        cs.moveTo(stroke.points[0].first * w, h - stroke.points[0].second * h)
                        for (pt in stroke.points.drop(1)) {
                            cs.lineTo(pt.first * w, h - pt.second * h)
                        }
                        cs.stroke()
                        if (stroke.isHighlight) {
                            runCatching {
                                val reset = PDExtendedGraphicsState()
                                reset.nonStrokingAlphaConstant = 1f
                                reset.strokingAlphaConstant = 1f
                                cs.setGraphicsStateParameters(reset)
                            }
                        }
                    }

                    // Text overlays
                    for (ov in pageTexts) {
                        val (r, g, b) = argb(ov.colorArgb)
                        cs.setNonStrokingColor(r, g, b)
                        cs.setFont(PDType1Font.HELVETICA, 13f * scale)
                        val x = ov.xFrac * w
                        var y = h - ov.yFrac * h
                        for (line in ov.text.lines()) {
                            cs.beginText()
                            cs.newLineAtOffset(x, y)
                            runCatching { cs.showText(sanitizeForStandardFont(line)) }
                            cs.endText()
                            y -= 16f * scale
                        }
                    }

                    // Pins: filled circle + number
                    val pinList = pins.withIndex().filter { it.value.pageIndex == pageIdx }.toList()
                    for ((globalIdx, pin) in pinList) {
                        val cx = pin.xFrac * w
                        val cy = h - pin.yFrac * h
                        val radius = 11f * scale
                        cs.setNonStrokingColor(0.984f, 0.737f, 0.016f) // #FBBC04
                        cs.setStrokingColor(0.08f, 0.08f, 0.08f)      // #141414
                        cs.setLineWidth(1.2f * scale)
                        addCircle(cs, cx, cy, radius)
                        cs.closeAndFillAndStroke()
                        cs.setNonStrokingColor(0.08f, 0.08f, 0.08f)
                        cs.setFont(PDType1Font.HELVETICA_BOLD, 10f * scale)
                        val label = sanitizeForStandardFont("#${globalIdx + 1}")
                        val labelW = runCatching {
                            PDType1Font.HELVETICA_BOLD.getStringWidth(label) / 1000f * 10f * scale
                        }.getOrDefault(label.length * 5f * scale)
                        cs.beginText()
                        cs.newLineAtOffset(cx - labelW / 2f, cy - 3.5f * scale)
                        runCatching { cs.showText(label) }
                        cs.endText()
                    }
                }
            }
            FileOutputStream(outFile).use { doc.save(it) }
        }
        return true
    }

    private fun addCircle(cs: PDPageContentStream, cx: Float, cy: Float, r: Float) {
        val c = 0.5523f * r
        cs.moveTo(cx + r, cy)
        cs.curveTo(cx + r, cy + c, cx + c, cy + r, cx, cy + r)
        cs.curveTo(cx - c, cy + r, cx - r, cy + c, cx - r, cy)
        cs.curveTo(cx - r, cy - c, cx - c, cy - r, cx, cy - r)
        cs.curveTo(cx + c, cy - r, cx + r, cy - c, cx + r, cy)
        cs.closePath()
    }

    private fun argb(argb: Int): Triple<Float, Float, Float> = Triple(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )

    private fun sanitizeForStandardFont(s: String): String =
        s.map { ch -> if (ch.code in 32..255 && ch != '\n' && ch != '\r') ch else '?' }.joinToString("")
}
