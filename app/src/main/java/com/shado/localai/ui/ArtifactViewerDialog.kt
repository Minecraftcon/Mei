package com.shado.localai.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Eye
import com.composables.icons.lucide.Highlighter
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MapPin
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Palette
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Redo2
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.Type
import com.composables.icons.lucide.Undo2
import com.composables.icons.lucide.X
import com.shado.localai.tools.ArtifactFileUtils
import com.shado.localai.tools.CsvCodec
import com.shado.localai.tools.XlsxCodec
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.event.ScrollEvent
import io.github.rosemoe.sora.event.SelectionChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private enum class PdfToolMode {
    VIEW, TEXT, DRAW, HIGHLIGHT, PIN
}

private data class PdfPin(
    val id: Long = System.nanoTime(),
    val pageIndex: Int,
    val xFrac: Float,
    val yFrac: Float
)

private data class PdfStroke(
    val pageIndex: Int,
    val points: List<Offset>, // normalized 0f..1f
    val isHighlight: Boolean,
    val colorArgb: Int
)

private data class PdfTextOverlay(
    val id: Long = System.nanoTime(),
    val pageIndex: Int,
    val xFrac: Float,
    val yFrac: Float,
    val text: String,
    val colorArgb: Int
)

private enum class ArtifactKind {
    PDF, XLSX, CSV, TEXT, BINARY
}

private enum class TextTabMode {
    EDIT, DIFF, PREVIEW
}

private enum class DiffKind {
    SAME, ADDED, REMOVED
}

private data class DiffLine(
    val kind: DiffKind,
    val text: String,
    val oldLine: Int?,
    val newLine: Int?
)

private data class TextComment(
    val id: Long = System.nanoTime(),
    val snippet: String,
    val comment: String
)

private fun computeLineDiff(oldText: String, newText: String): List<DiffLine> {
    if (oldText == newText) {
        return newText.lines().mapIndexed { idx, line ->
            DiffLine(DiffKind.SAME, line, idx + 1, idx + 1)
        }
    }
    val a = oldText.lines()
    val b = newText.lines()
    if (a.size * b.size > 400_000) {
        // Fallback for very large files: show removed then added
        val out = mutableListOf<DiffLine>()
        a.forEachIndexed { idx, line -> out.add(DiffLine(DiffKind.REMOVED, line, idx + 1, null)) }
        b.forEachIndexed { idx, line -> out.add(DiffLine(DiffKind.ADDED, line, null, idx + 1)) }
        return out
    }
    val m = a.size
    val n = b.size
    val dp = Array(m + 1) { IntArray(n + 1) }
    for (i in m - 1 downTo 0) {
        for (j in n - 1 downTo 0) {
            dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1
            else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
    }
    val out = mutableListOf<DiffLine>()
    var i = 0
    var j = 0
    while (i < m && j < n) {
        when {
            a[i] == b[j] -> {
                out.add(DiffLine(DiffKind.SAME, a[i], i + 1, j + 1))
                i++
                j++
            }
            dp[i + 1][j] >= dp[i][j + 1] -> {
                out.add(DiffLine(DiffKind.REMOVED, a[i], i + 1, null))
                i++
            }
            else -> {
                out.add(DiffLine(DiffKind.ADDED, b[j], null, j + 1))
                j++
            }
        }
    }
    while (i < m) {
        out.add(DiffLine(DiffKind.REMOVED, a[i], i + 1, null))
        i++
    }
    while (j < n) {
        out.add(DiffLine(DiffKind.ADDED, b[j], null, j + 1))
        j++
    }
    return out
}

private fun detectArtifactKind(file: File): ArtifactKind {
    return when (file.extension.lowercase()) {
        "pdf" -> ArtifactKind.PDF
        "xlsx" -> ArtifactKind.XLSX
        "csv" -> ArtifactKind.CSV
        "txt", "md", "json", "py", "kt", "kts", "java", "js", "ts", "tsx", "jsx",
        "html", "htm", "xml", "css", "sh", "yaml", "yml", "toml", "ini", "log",
        "c", "cpp", "h", "hpp", "rs", "go", "sql" -> ArtifactKind.TEXT
        else -> ArtifactKind.BINARY
    }
}

private val PRESET_INK_COLORS = listOf(
    Color(0xFF1A73E8), // Blue
    Color(0xFFEA4335), // Red
    Color(0xFF34A853), // Green
    Color(0xFFFBBC04), // Yellow
    Color(0xFF141414), // Black
    Color(0xFFFFFFFF)  // White
)

@Composable
fun ArtifactViewerDialog(
    file: File,
    displayPath: String,
    conversationId: Long,
    isGenerating: Boolean,
    aiStatus: String?,
    onStopGeneration: () -> Unit,
    onSendAiEdit: (instruction: String, focusSummary: String, focusImagesBase64: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kind = remember(file.absolutePath) { detectArtifactKind(file) }

    var showMenu by remember { mutableStateOf(false) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isDirty by remember { mutableStateOf(false) }
    var isInputCollapsed by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var lastSelfSaveMs by remember { mutableLongStateOf(0L) }
    var lastObservedSig by remember { mutableStateOf("${file.lastModified()}_${file.length()}") }

    // Text / HTML / Markdown editor state
    val isHtml = remember(file.absolutePath) { file.extension.lowercase() in setOf("html", "htm") }
    val isMarkdown = remember(file.absolutePath) { file.extension.lowercase() in setOf("md", "markdown") }
    val hasPreview = isHtml || isMarkdown
    var textContent by remember(file.absolutePath) { mutableStateOf("") }
    var diffBaselineText by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var textLoadedOnce by remember(file.absolutePath) { mutableStateOf(false) }
    val undoStack = remember(file.absolutePath) { mutableStateListOf<String>() }
    val redoStack = remember(file.absolutePath) { mutableStateListOf<String>() }
    var textTabMode by remember(file.absolutePath) {
        mutableStateOf(if (hasPreview) TextTabMode.PREVIEW else TextTabMode.EDIT)
    }
    var textMenuExpanded by remember { mutableStateOf(false) }
    val textComments = remember(file.absolutePath) { mutableStateListOf<TextComment>() }
    var soraSelectionText by remember { mutableStateOf<String?>(null) }
    var soraEditor by remember { mutableStateOf<CodeEditor?>(null) }
    var pendingCommentSnippet by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }

    // Spreadsheet state
    var gridRows by remember(file.absolutePath) { mutableStateOf<List<List<String>>>(listOf(listOf(""))) }
    var selectedCell by remember { mutableStateOf(0 to 0) }
    var cellInput by remember { mutableStateOf("") }
    val markedRows = remember(file.absolutePath) { mutableStateMapOf<Int, Boolean>() }

    // PDF state
    var pdfMode by remember { mutableStateOf(PdfToolMode.VIEW) }
    var penMenuExpanded by remember { mutableStateOf(false) }
    var activeInkColor by remember { mutableStateOf(Color(0xFF1A73E8)) }
    var showCustomColorDialog by remember { mutableStateOf(false) }
    var customHexInput by remember { mutableStateOf("#1A73E8") }
    var pdfPageAspects by remember(file.absolutePath) { mutableStateOf<List<Float>>(emptyList()) }
    val pdfPageCache = remember(file.absolutePath) { android.util.LruCache<String, ImageBitmap>(5) }
    val pdfStrokes = remember { mutableStateListOf<PdfStroke>() }
    val pdfTexts = remember { mutableStateListOf<PdfTextOverlay>() }
    val pdfPins = remember { mutableStateListOf<PdfPin>() }
    var pendingTextTarget by remember { mutableStateOf<Pair<Int, Offset>?>(null) }
    var editingTextOverlay by remember { mutableStateOf<PdfTextOverlay?>(null) }
    var dialogTextInput by remember { mutableStateOf("") }

    // Pinch-to-zoom & pan for fullscreen PDF
    var pdfScale by remember { mutableFloatStateOf(1f) }
    var pdfPanX by remember { mutableFloatStateOf(0f) }
    var pdfPanY by remember { mutableFloatStateOf(0f) }

    fun loadFromDisk() {
        scope.launch {
            withContext(Dispatchers.IO) {
                when (kind) {
                    ArtifactKind.TEXT -> {
                        val txt = runCatching { file.readText() }.getOrDefault("")
                        withContext(Dispatchers.Main) {
                            if (!textLoadedOnce) {
                                textContent = txt
                                diffBaselineText = txt
                                textLoadedOnce = true
                            } else if (txt != textContent) {
                                if (undoStack.size >= 80) undoStack.removeAt(0)
                                undoStack.add(textContent)
                                redoStack.clear()
                                diffBaselineText = textContent
                                textContent = txt
                                if (!hasPreview) textTabMode = TextTabMode.DIFF
                            }
                            isDirty = false
                        }
                    }
                    ArtifactKind.CSV -> {
                        val grid = CsvCodec.readGrid(file)
                        withContext(Dispatchers.Main) {
                            gridRows = grid
                            selectedCell = 0 to 0
                            cellInput = grid.firstOrNull()?.firstOrNull().orEmpty()
                            isDirty = false
                        }
                    }
                    ArtifactKind.XLSX -> {
                        val grid = runCatching { XlsxCodec.readGrid(file) }.getOrElse { listOf(listOf("")) }
                        withContext(Dispatchers.Main) {
                            gridRows = grid
                            selectedCell = 0 to 0
                            cellInput = grid.firstOrNull()?.firstOrNull().orEmpty()
                            isDirty = false
                        }
                    }
                    ArtifactKind.PDF -> {
                        val aspects = mutableListOf<Float>()
                        runCatching {
                            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                PdfRenderer(pfd).use { renderer ->
                                    for (i in 0 until renderer.pageCount) {
                                        renderer.openPage(i).use { page ->
                                            aspects.add(page.width.toFloat() / page.height.coerceAtLeast(1).toFloat())
                                        }
                                    }
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            pdfPageCache.evictAll()
                            pdfPageAspects = aspects
                            pdfStrokes.clear()
                            pdfTexts.clear()
                            pdfPins.clear()
                            isDirty = false
                        }
                    }
                    ArtifactKind.BINARY -> Unit
                }
            }
        }
    }

    LaunchedEffect(file.absolutePath, reloadNonce) {
        loadFromDisk()
    }

    // Watch for real-time AI file updates on disk
    LaunchedEffect(file.absolutePath) {
        while (true) {
            delay(450L)
            val sig = "${file.lastModified()}_${file.length()}"
            if (sig != lastObservedSig) {
                lastObservedSig = sig
                val now = System.currentTimeMillis()
                if (now - lastSelfSaveMs > 1200L) {
                    reloadNonce++
                    statusBanner = "Updated by AI"
                }
            }
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2200L)
            statusBanner = null
        }
    }

    fun saveToDisk(onSaved: (() -> Unit)? = null) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    when (kind) {
                        ArtifactKind.TEXT -> file.writeText(textContent)
                        ArtifactKind.CSV -> CsvCodec.writeGrid(file, gridRows)
                        ArtifactKind.XLSX -> XlsxCodec.writeGrid(file, gridRows)
                        ArtifactKind.PDF -> {
                            val tempFile = File(file.parentFile, "${file.name}.tmp")
                            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                PdfRenderer(pfd).use { renderer ->
                                    val doc = PdfDocument()
                                    for (i in 0 until renderer.pageCount) {
                                        renderer.openPage(i).use { page ->
                                            val scale = 2
                                            val pw = (page.width * scale).coerceAtLeast(1)
                                            val ph = (page.height * scale).coerceAtLeast(1)
                                            val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
                                            bmp.eraseColor(android.graphics.Color.WHITE)
                                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                            val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, i + 1).create()
                                            val outPage = doc.startPage(pageInfo)
                                            val canvas: AndroidCanvas = outPage.canvas
                                            val srcRect = android.graphics.Rect(0, 0, pw, ph)
                                            val dstRect = android.graphics.Rect(0, 0, page.width, page.height)
                                            canvas.drawBitmap(bmp, srcRect, dstRect, null)
                                            bmp.recycle()

                                            // Draw strokes
                                            pdfStrokes.filter { it.pageIndex == i }.forEach { stroke ->
                                                if (stroke.points.size >= 2) {
                                                    val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                                        style = AndroidPaint.Style.STROKE
                                                        strokeCap = AndroidPaint.Cap.ROUND
                                                        strokeJoin = AndroidPaint.Join.ROUND
                                                        if (stroke.isHighlight) {
                                                            val r = android.graphics.Color.red(stroke.colorArgb)
                                                            val g = android.graphics.Color.green(stroke.colorArgb)
                                                            val b = android.graphics.Color.blue(stroke.colorArgb)
                                                            color = android.graphics.Color.argb(105, r, g, b)
                                                            strokeWidth = 14f
                                                        } else {
                                                            color = stroke.colorArgb
                                                            strokeWidth = 2.6f
                                                        }
                                                    }
                                                    val path = AndroidPath()
                                                    stroke.points.forEachIndexed { idx, pt ->
                                                        val x = pt.x * page.width
                                                        val y = pt.y * page.height
                                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                                    }
                                                    canvas.drawPath(path, p)
                                                }
                                            }

                                            // Draw text overlays
                                            pdfTexts.filter { it.pageIndex == i }.forEach { ov ->
                                                val textPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                                    color = ov.colorArgb
                                                    textSize = 14f
                                                }
                                                val x = ov.xFrac * page.width
                                                val y = ov.yFrac * page.height
                                                ov.text.lines().forEachIndexed { lineIdx, line ->
                                                    canvas.drawText(line, x, y + lineIdx * 17f, textPaint)
                                                }
                                            }
                                            doc.finishPage(outPage)
                                        }
                                    }
                                    FileOutputStream(tempFile).use { fos -> doc.writeTo(fos) }
                                    doc.close()
                                }
                            }
                            if (tempFile.exists()) {
                                tempFile.copyTo(file, overwrite = true)
                                tempFile.delete()
                            }
                        }
                        ArtifactKind.BINARY -> Unit
                    }
                    true
                }.getOrDefault(false)
            }
            if (ok) {
                lastSelfSaveMs = System.currentTimeMillis()
                lastObservedSig = "${file.lastModified()}_${file.length()}"
                isDirty = false
                if (kind == ArtifactKind.PDF) reloadNonce++
                statusBanner = "Saved"
                onSaved?.invoke()
            } else {
                statusBanner = "Save failed"
            }
        }
    }

    fun requestClose() {
        if (isDirty) {
            showCloseConfirm = true
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { requestClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF000000))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { requestClose() }) {
                        Icon(Lucide.ArrowLeft, contentDescription = "Close", tint = Color(0xFFE3E3E3))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFE3E3E3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = statusBanner ?: aiStatus?.takeIf { isGenerating } ?: if (isDirty) "Unsaved edits" else displayPath
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (statusBanner != null || (isGenerating && aiStatus != null)) Color(0xFFA8C7FA) else Color(0xFF8E918F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (kind != ArtifactKind.BINARY) {
                        IconButton(onClick = { saveToDisk() }) {
                            Icon(
                                Lucide.Save,
                                contentDescription = "Save",
                                tint = if (isDirty) Color(0xFFA8C7FA) else Color(0xFF8E918F)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Lucide.EllipsisVertical, contentDescription = "More", tint = Color(0xFFE3E3E3))
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = Color(0xFF1E1F20)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Share", color = Color(0xFFE3E3E3)) },
                                leadingIcon = { Icon(Lucide.Share2, null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMenu = false
                                    ArtifactFileUtils.shareFile(context, file)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Download", color = Color(0xFFE3E3E3)) },
                                leadingIcon = { Icon(Lucide.Download, null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMenu = false
                                    val saved = ArtifactFileUtils.saveToDownloads(context, file)
                                    statusBanner = if (saved != null) "Saved to $saved" else "Download failed"
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open with", color = Color(0xFFE3E3E3)) },
                                leadingIcon = { Icon(Lucide.ExternalLink, null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMenu = false
                                    if (!ArtifactFileUtils.openWithExternalApp(context, file)) {
                                        statusBanner = "No app found"
                                    }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E2025))

                // Main Fullscreen Editable Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (kind) {
                        ArtifactKind.PDF -> {
                            val listState = rememberLazyListState()
                            LaunchedEffect(listState.isScrollInProgress) {
                                if (listState.isScrollInProgress) {
                                    isInputCollapsed = true
                                    penMenuExpanded = false
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(pdfMode) {
                                        if (pdfMode == PdfToolMode.VIEW) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                isInputCollapsed = true
                                                penMenuExpanded = false
                                                val nextScale = (pdfScale * zoom).coerceIn(1f, 4f)
                                                pdfScale = nextScale
                                                if (nextScale > 1f) {
                                                    val maxX = size.width * (nextScale - 1f) / 2f
                                                    val maxY = size.height * (nextScale - 1f) / 2f
                                                    pdfPanX = (pdfPanX + pan.x).coerceIn(-maxX, maxX)
                                                    pdfPanY = (pdfPanY + pan.y).coerceIn(-maxY, maxY)
                                                } else {
                                                    pdfPanX = 0f
                                                    pdfPanY = 0f
                                                }
                                            }
                                        }
                                    }
                                    .pointerInput(pdfMode) {
                                        if (pdfMode == PdfToolMode.VIEW) {
                                            detectTapGestures(
                                                onDoubleTap = {
                                                    isInputCollapsed = true
                                                    penMenuExpanded = false
                                                    if (pdfScale > 1.1f) {
                                                        pdfScale = 1f
                                                        pdfPanX = 0f
                                                        pdfPanY = 0f
                                                    } else {
                                                        pdfScale = 2f
                                                    }
                                                },
                                                onTap = {
                                                    penMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                            ) {
                                LazyColumn(
                                    state = listState,
                                    userScrollEnabled = pdfMode == PdfToolMode.VIEW,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = pdfScale
                                            scaleY = pdfScale
                                            translationX = pdfPanX
                                            translationY = pdfPanY
                                        },
                                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 110.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(
                                        items = pdfPageAspects,
                                        key = { pageIdx, _ -> pageIdx },
                                        contentType = { _, _ -> "pdf_page" }
                                    ) { pageIdx, aspect ->
                                        val pageBmpState = produceState<ImageBitmap?>(
                                            initialValue = pdfPageCache.get("${reloadNonce}_$pageIdx"),
                                            pageIdx,
                                            reloadNonce
                                        ) {
                                            val key = "${reloadNonce}_$pageIdx"
                                            val cached = pdfPageCache.get(key)
                                            if (cached != null) {
                                                value = cached
                                            } else {
                                                value = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                                            PdfRenderer(pfd).use { renderer ->
                                                                if (pageIdx in 0 until renderer.pageCount) {
                                                                    renderer.openPage(pageIdx).use { page ->
                                                                        val scale = minOf(1440f / page.width.coerceAtLeast(1), 1440f / page.height.coerceAtLeast(1), 2f)
                                                                        val w = (page.width * scale).toInt().coerceAtLeast(320)
                                                                        val h = (page.height * scale).toInt().coerceAtLeast(320)
                                                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                                                        bmp.eraseColor(android.graphics.Color.WHITE)
                                                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                                        bmp.asImageBitmap().also { pdfPageCache.put(key, it) }
                                                                    }
                                                                } else null
                                                            }
                                                        }
                                                    }.getOrNull()
                                                }
                                            }
                                        }
                                        val pageBmp = pageBmpState.value
                                        var activeStrokePoints by remember(pageIdx) { mutableStateOf<List<Offset>>(emptyList()) }

                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(aspect)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color.White)
                                                .pointerInput(pdfMode, pageIdx, activeInkColor) {
                                                    if (pdfMode == PdfToolMode.TEXT) {
                                                        detectTapGestures { offset ->
                                                            isInputCollapsed = true
                                                            penMenuExpanded = false
                                                            val frac = Offset(
                                                                (offset.x / size.width).coerceIn(0.02f, 0.92f),
                                                                (offset.y / size.height).coerceIn(0.04f, 0.96f)
                                                            )
                                                            pendingTextTarget = pageIdx to frac
                                                            editingTextOverlay = null
                                                            dialogTextInput = ""
                                                        }
                                                    } else if (pdfMode == PdfToolMode.PIN) {
                                                        detectTapGestures { offset ->
                                                            isInputCollapsed = true
                                                            penMenuExpanded = false
                                                            val frac = Offset(
                                                                (offset.x / size.width).coerceIn(0.02f, 0.98f),
                                                                (offset.y / size.height).coerceIn(0.02f, 0.98f)
                                                            )
                                                            pdfPins.add(PdfPin(pageIndex = pageIdx, xFrac = frac.x, yFrac = frac.y))
                                                        }
                                                    } else if (pdfMode == PdfToolMode.DRAW || pdfMode == PdfToolMode.HIGHLIGHT) {
                                                        detectDragGestures(
                                                            onDragStart = { start ->
                                                                isInputCollapsed = true
                                                                penMenuExpanded = false
                                                                activeStrokePoints = listOf(
                                                                    Offset(
                                                                        (start.x / size.width).coerceIn(0f, 1f),
                                                                        (start.y / size.height).coerceIn(0f, 1f)
                                                                    )
                                                                )
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                activeStrokePoints = activeStrokePoints + Offset(
                                                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                                                )
                                                            },
                                                            onDragEnd = {
                                                                if (activeStrokePoints.size >= 2) {
                                                                    pdfStrokes.add(
                                                                        PdfStroke(
                                                                            pageIndex = pageIdx,
                                                                            points = activeStrokePoints,
                                                                            isHighlight = pdfMode == PdfToolMode.HIGHLIGHT,
                                                                            colorArgb = activeInkColor.toArgb()
                                                                        )
                                                                    )
                                                                    isDirty = true
                                                                }
                                                                activeStrokePoints = emptyList()
                                                            },
                                                            onDragCancel = {
                                                                activeStrokePoints = emptyList()
                                                            }
                                                        )
                                                    }
                                                }
                                        ) {
                                            val boxW = constraints.maxWidth.toFloat()
                                            val boxH = constraints.maxHeight.toFloat()

                                            if (pageBmp != null) {
                                                Image(
                                                    bitmap = pageBmp,
                                                    contentDescription = "Page ${pageIdx + 1}",
                                                    contentScale = ContentScale.FillBounds,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                fun drawStroke(pts: List<Offset>, highlight: Boolean, cArgb: Int) {
                                                    if (pts.size < 2) return
                                                    val p = Path()
                                                    pts.forEachIndexed { idx, pt ->
                                                        val x = pt.x * size.width
                                                        val y = pt.y * size.height
                                                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                                                    }
                                                    val baseColor = Color(cArgb)
                                                    drawPath(
                                                        path = p,
                                                        color = if (highlight) baseColor.copy(alpha = 0.38f) else baseColor,
                                                        style = Stroke(
                                                            width = if (highlight) 46f else 5f,
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )
                                                }
                                                pdfStrokes.filter { it.pageIndex == pageIdx }.forEach {
                                                    drawStroke(it.points, it.isHighlight, it.colorArgb)
                                                }
                                                if (activeStrokePoints.size >= 2) {
                                                    drawStroke(activeStrokePoints, pdfMode == PdfToolMode.HIGHLIGHT, activeInkColor.toArgb())
                                                }
                                            }

                                            pdfTexts.filter { it.pageIndex == pageIdx }.forEach { ov ->
                                                Text(
                                                    text = ov.text,
                                                    color = Color(ov.colorArgb),
                                                    fontSize = 13.sp,
                                                    modifier = Modifier
                                                        .offset {
                                                            IntOffset(
                                                                (ov.xFrac * boxW).roundToInt(),
                                                                (ov.yFrac * boxH).roundToInt()
                                                            )
                                                        }
                                                        .background(Color(0xB3FFFFFF), RoundedCornerShape(4.dp))
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        .clickable {
                                                            isInputCollapsed = true
                                                            editingTextOverlay = ov
                                                            pendingTextTarget = null
                                                            dialogTextInput = ov.text
                                                        }
                                                )
                                            }
                                            pdfPins.forEachIndexed { globalIdx, pin ->
                                                if (pin.pageIndex == pageIdx) {
                                                    Box(
                                                        modifier = Modifier
                                                            .offset {
                                                                IntOffset(
                                                                    (pin.xFrac * boxW).roundToInt() - 14,
                                                                    (pin.yFrac * boxH).roundToInt() - 14
                                                                )
                                                            }
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFFFBBC04))
                                                            .border(1.5.dp, Color(0xFF141414), CircleShape)
                                                            .clickable { pdfPins.remove(pin) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "${globalIdx + 1}",
                                                            color = Color(0xFF141414),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ArtifactKind.XLSX, ArtifactKind.CSV -> {
                            val expandedRows = remember(file.absolutePath) { mutableStateMapOf<Int, Boolean>() }
                            val colWidths = remember(file.absolutePath) { mutableStateMapOf<Int, Float>() }

                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF141518))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(3.dp),
                                        color = Color(0xFF202227)
                                    ) {
                                        Text(
                                            text = "${XlsxCodec.colIndexToName(selectedCell.second)}${selectedCell.first + 1}",
                                            color = Color(0xFFA8C7FA),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                    BasicTextField(
                                        value = cellInput,
                                        onValueChange = { newVal ->
                                            cellInput = newVal
                                            isInputCollapsed = true
                                            isDirty = true
                                            val (r, c) = selectedCell
                                            gridRows = gridRows.mapIndexed { ri, row ->
                                                if (ri == r) row.mapIndexed { ci, v -> if (ci == c) newVal else v } else row
                                            }
                                        },
                                        textStyle = TextStyle(color = Color(0xFFE3E3E3), fontSize = 14.sp),
                                        cursorBrush = SolidColor(Color(0xFFA8C7FA)),
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(Color(0xFF1C1E22), RoundedCornerShape(3.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                    val selRowMarked = markedRows[selectedCell.first] == true
                                    IconButton(
                                        onClick = {
                                            isInputCollapsed = true
                                            markedRows[selectedCell.first] = !selRowMarked
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Lucide.MapPin,
                                            contentDescription = "Mark row for AI",
                                            tint = if (selRowMarked) Color(0xFFFBBC04) else Color(0xFF8E918F),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            isInputCollapsed = true
                                            val cols = (gridRows.firstOrNull()?.size ?: 1).coerceAtLeast(1)
                                            gridRows = gridRows + listOf(List(cols) { "" })
                                            isDirty = true
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Lucide.Plus, contentDescription = "Add row", tint = Color(0xFFA8C7FA), modifier = Modifier.size(16.dp))
                                    }
                                }

                                val hScroll = rememberScrollState()
                                val gridListState = rememberLazyListState()
                                LaunchedEffect(gridListState.isScrollInProgress, hScroll.isScrollInProgress) {
                                    if (gridListState.isScrollInProgress || hScroll.isScrollInProgress) isInputCollapsed = true
                                }

                                val colCount = remember(gridRows) { gridRows.maxOfOrNull { it.size } ?: 1 }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(hScroll)
                                ) {
                                    // Sticky Column Header Row
                                    Row {
                                        Box(
                                            modifier = Modifier
                                                .width(42.dp)
                                                .height(32.dp)
                                                .background(Color(0xFF191B20))
                                                .border(0.5.dp, Color(0xFF2B2E36))
                                        )
                                        for (c in 0 until colCount) {
                                            val colW = (colWidths[c] ?: 120f).dp
                                            Box(
                                                modifier = Modifier
                                                    .width(colW)
                                                    .height(32.dp)
                                                    .background(Color(0xFF191B20))
                                                    .border(0.5.dp, Color(0xFF2B2E36))
                                                    .clickable {
                                                        isInputCollapsed = true
                                                        val cur = colWidths[c] ?: 120f
                                                        colWidths[c] = if (cur < 180f) 200f else 120f
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = XlsxCodec.colIndexToName(c),
                                                    color = Color(0xFF8E918F),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                // Right-edge drag handle for column resize
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.CenterEnd)
                                                        .width(12.dp)
                                                        .fillMaxHeight()
                                                        .pointerInput(c) {
                                                            detectDragGestures { change, dragAmount ->
                                                                change.consume()
                                                                val cur = colWidths[c] ?: 120f
                                                                colWidths[c] = (cur + dragAmount.x / density).coerceIn(64f, 340f)
                                                            }
                                                        }
                                                )
                                            }
                                        }
                                    }

                                    LazyColumn(
                                        state = gridListState,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(bottom = 110.dp)
                                    ) {
                                        itemsIndexed(
                                            items = gridRows,
                                            key = { rIdx, _ -> rIdx },
                                            contentType = { _, _ -> "grid_row" }
                                        ) { rIdx, row ->
                                            val isRowExpanded = expandedRows[rIdx] == true
                                            val isRowMarked = markedRows[rIdx] == true
                                            Row(
                                                modifier = if (isRowExpanded) Modifier.height(IntrinsicSize.Min) else Modifier.height(38.dp)
                                            ) {
                                                @OptIn(ExperimentalFoundationApi::class)
                                                Box(
                                                    modifier = Modifier
                                                        .width(42.dp)
                                                        .fillMaxHeight()
                                                        .defaultMinSize(minHeight = 38.dp)
                                                        .background(
                                                            when {
                                                                isRowMarked -> Color(0xFF332914)
                                                                isRowExpanded -> Color(0xFF202530)
                                                                else -> Color(0xFF191B20)
                                                            }
                                                        )
                                                        .border(0.5.dp, if (isRowMarked) Color(0xFFFBBC04) else Color(0xFF2B2E36))
                                                        .combinedClickable(
                                                            onClick = {
                                                                isInputCollapsed = true
                                                                expandedRows[rIdx] = !isRowExpanded
                                                            },
                                                            onLongClick = {
                                                                isInputCollapsed = true
                                                                markedRows[rIdx] = !isRowMarked
                                                            }
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = if (isRowMarked) "•${rIdx + 1}" else "${rIdx + 1}",
                                                        color = when {
                                                            isRowMarked -> Color(0xFFFBBC04)
                                                            isRowExpanded -> Color(0xFFA8C7FA)
                                                            else -> Color(0xFF8E918F)
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isRowMarked) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                }
                                                for (cIdx in 0 until colCount) {
                                                    val colW = (colWidths[cIdx] ?: 120f).dp
                                                    val valStr = row.getOrElse(cIdx) { "" }
                                                    val isSel = selectedCell.first == rIdx && selectedCell.second == cIdx
                                                    @OptIn(ExperimentalFoundationApi::class)
                                                    Box(
                                                        modifier = Modifier
                                                            .width(colW)
                                                            .fillMaxHeight()
                                                            .defaultMinSize(minHeight = 38.dp)
                                                            .background(
                                                                when {
                                                                    isSel -> Color(0xFF1E293B)
                                                                    isRowMarked -> Color(0xFF1E1A12)
                                                                    else -> Color(0xFF121316)
                                                                }
                                                            )
                                                            .border(
                                                                if (isSel) 1.2.dp else 0.5.dp,
                                                                if (isSel) Color(0xFFA8C7FA) else Color(0xFF252830)
                                                            )
                                                            .combinedClickable(
                                                                onClick = {
                                                                    isInputCollapsed = true
                                                                    selectedCell = rIdx to cIdx
                                                                    cellInput = valStr
                                                                },
                                                                onLongClick = {
                                                                    isInputCollapsed = true
                                                                    markedRows[rIdx] = !isRowMarked
                                                                }
                                                            )
                                                            .padding(horizontal = 8.dp, vertical = if (isRowExpanded) 8.dp else 0.dp),
                                                        contentAlignment = if (isRowExpanded) Alignment.TopStart else Alignment.CenterStart
                                                    ) {
                                                        Text(
                                                            text = valStr,
                                                            color = Color(0xFFE3E3E3),
                                                            fontSize = 13.sp,
                                                            maxLines = if (isRowExpanded) Int.MAX_VALUE else 1,
                                                            overflow = if (isRowExpanded) TextOverflow.Clip else TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ArtifactKind.TEXT -> {
                            when (textTabMode) {
                                TextTabMode.EDIT -> {
                                    var soraSyncing by remember { mutableStateOf(false) }
                                    AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { ctx ->
                                            CodeEditor(ctx).apply {
                                                soraEditor = this
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                                typefaceText = android.graphics.Typeface.MONOSPACE
                                                typefaceLineNumber = android.graphics.Typeface.MONOSPACE
                                                setTextSize(13.5f)
                                                isWordwrap = true
                                                setLineSpacing(2f, 1.15f)
                                                val density = ctx.resources.displayMetrics.density
                                                // Give the gutter a little breathing room so the
                                                // line numbers and divider do not look cramped.
                                                setLineNumberMarginLeft(8f * density)
                                                setDividerMargin(8f * density, 10f * density)
                                                setDividerWidth(1f * density)
                                                val bottomPad = (110 * density).toInt()
                                                setPadding(0, 0, 0, bottomPad)
                                                colorScheme = EditorColorScheme().apply {
                                                    setColor(EditorColorScheme.WHOLE_BACKGROUND, android.graphics.Color.BLACK)
                                                    setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, android.graphics.Color.parseColor("#0A0B0E"))
                                                    setColor(EditorColorScheme.LINE_NUMBER, android.graphics.Color.parseColor("#6E7175"))
                                                    setColor(EditorColorScheme.LINE_NUMBER_CURRENT, android.graphics.Color.parseColor("#A8C7FA"))
                                                    setColor(EditorColorScheme.LINE_DIVIDER, android.graphics.Color.parseColor("#1E2025"))
                                                    setColor(EditorColorScheme.TEXT_NORMAL, android.graphics.Color.parseColor("#E3E3E3"))
                                                    setColor(EditorColorScheme.CURRENT_LINE, android.graphics.Color.parseColor("#14161B"))
                                                    setColor(EditorColorScheme.SELECTION_INSERT, android.graphics.Color.parseColor("#A8C7FA"))
                                                    setColor(EditorColorScheme.SELECTION_HANDLE, android.graphics.Color.parseColor("#A8C7FA"))
                                                    setColor(EditorColorScheme.SELECTED_TEXT_BACKGROUND, android.graphics.Color.parseColor("#2A4A7F"))
                                                }
                                                subscribeEvent(ContentChangeEvent::class.java) { _, _ ->
                                                    if (soraSyncing) return@subscribeEvent
                                                    val updated = text.toString()
                                                    if (updated != textContent) {
                                                        if (undoStack.size >= 80) undoStack.removeAt(0)
                                                        undoStack.add(textContent)
                                                        redoStack.clear()
                                                        textContent = updated
                                                        isDirty = true
                                                        isInputCollapsed = true
                                                        textMenuExpanded = false
                                                    }
                                                }
                                                subscribeEvent(ScrollEvent::class.java) { _, _ ->
                                                    isInputCollapsed = true
                                                    textMenuExpanded = false
                                                }
                                                subscribeEvent(SelectionChangeEvent::class.java) { event, _ ->
                                                    if (!event.isSelected) {
                                                        soraSelectionText = null
                                                        return@subscribeEvent
                                                    }
                                                    val content = text
                                                    val a = minOf(event.left.index, event.right.index).coerceAtLeast(0)
                                                    val b = maxOf(event.left.index, event.right.index)
                                                        .coerceAtMost(content.length)
                                                    soraSelectionText = if (b > a) {
                                                        runCatching { content.substring(a, b) }.getOrNull()
                                                    } else null
                                                }
                                            }
                                        },
                                        update = { editor ->
                                            if (editor.text.toString() != textContent) {
                                                soraSyncing = true
                                                editor.setText(textContent)
                                                soraSyncing = false
                                            }
                                        }
                                    )
                                }

                                TextTabMode.DIFF -> {
                                    val diffLinesState = produceState<List<DiffLine>>(
                                        initialValue = emptyList(),
                                        diffBaselineText,
                                        textContent
                                    ) {
                                        value = withContext(Dispatchers.Default) {
                                            computeLineDiff(diffBaselineText ?: textContent, textContent)
                                        }
                                    }
                                    val diffLines = diffLinesState.value
                                    val diffListState = rememberLazyListState()
                                    LaunchedEffect(diffListState.isScrollInProgress) {
                                        if (diffListState.isScrollInProgress) {
                                            isInputCollapsed = true
                                            textMenuExpanded = false
                                        }
                                    }
                                    LazyColumn(
                                        state = diffListState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .horizontalScroll(rememberScrollState()),
                                        contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp)
                                    ) {
                                        itemsIndexed(diffLines) { _, dLine ->
                                            val bg = when (dLine.kind) {
                                                DiffKind.ADDED -> Color(0x2E34A853)
                                                DiffKind.REMOVED -> Color(0x2EEA4335)
                                                DiffKind.SAME -> Color.Transparent
                                            }
                                            val prefix = when (dLine.kind) {
                                                DiffKind.ADDED -> "+"
                                                DiffKind.REMOVED -> "-"
                                                DiffKind.SAME -> " "
                                            }
                                            val prefixColor = when (dLine.kind) {
                                                DiffKind.ADDED -> Color(0xFF34A853)
                                                DiffKind.REMOVED -> Color(0xFFEA4335)
                                                DiffKind.SAME -> Color(0xFF6E7175)
                                            }
                                            val lineColor = when (dLine.kind) {
                                                DiffKind.ADDED -> Color(0xFFB7F0C5)
                                                DiffKind.REMOVED -> Color(0xFFFFB4AB)
                                                DiffKind.SAME -> Color(0xFFC4C7C5)
                                            }
                                            val lineNumStr = (dLine.newLine ?: dLine.oldLine)?.toString()?.padStart(3, ' ') ?: "   "
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(bg)
                                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = lineNumStr,
                                                    color = Color(0xFF5F6368),
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.width(30.dp)
                                                )
                                                Text(
                                                    text = prefix,
                                                    color = prefixColor,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    modifier = Modifier.width(16.dp)
                                                )
                                                Text(
                                                    text = dLine.text,
                                                    color = lineColor,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                TextTabMode.PREVIEW -> {
                                    if (isHtml) {
                                        val baseUrl = remember(file.absolutePath) {
                                            "file://${file.parentFile?.absolutePath ?: ""}/"
                                        }
                                        AndroidView(
                                            modifier = Modifier.fillMaxSize(),
                                            factory = { ctx ->
                                                WebView(ctx).apply {
                                                    layoutParams = ViewGroup.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT
                                                    )
                                                    settings.javaScriptEnabled = true
                                                    settings.domStorageEnabled = true
                                                    settings.allowFileAccess = true
                                                    settings.builtInZoomControls = true
                                                    settings.displayZoomControls = false
                                                    webViewClient = WebViewClient()
                                                    setOnScrollChangeListener { _, _, _, _, _ ->
                                                        isInputCollapsed = true
                                                        textMenuExpanded = false
                                                    }
                                                }
                                            },
                                            update = { webView ->
                                                val contentHash = textContent.hashCode()
                                                if (webView.tag != contentHash) {
                                                    webView.tag = contentHash
                                                    webView.loadDataWithBaseURL(
                                                        baseUrl,
                                                        textContent,
                                                        "text/html",
                                                        "UTF-8",
                                                        null
                                                    )
                                                }
                                            }
                                        )
                                    } else {
                                        val mdScroll = rememberScrollState()
                                        LaunchedEffect(mdScroll.isScrollInProgress) {
                                            if (mdScroll.isScrollInProgress) {
                                                isInputCollapsed = true
                                                textMenuExpanded = false
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(mdScroll)
                                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp)
                                        ) {
                                            MarkdownLatexText(
                                                markdown = textContent,
                                                isStreaming = false,
                                                useGeminiStyle = true,
                                                conversationId = conversationId,
                                                onAddComment = { selected ->
                                                    if (selected.isNotBlank()) {
                                                        pendingCommentSnippet = selected
                                                        commentDraft = ""
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ArtifactKind.BINARY -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE3E3E3)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${file.length() / 1024} KB • ${ArtifactFileUtils.mimeTypeFor(file)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F)
                                )
                                Spacer(Modifier.height(16.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF1B3A6B),
                                    modifier = Modifier.clickable {
                                        ArtifactFileUtils.openWithExternalApp(context, file)
                                    }
                                ) {
                                    Text(
                                        text = "Open with external app",
                                        color = Color(0xFFA8C7FA),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom-Right Expanding Floating Ball for Text / HTML / Markdown
                    if (kind == ArtifactKind.TEXT) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = 16.dp,
                                    bottom = if (isInputCollapsed) 52.dp else 94.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimatedVisibility(
                                visible = textMenuExpanded,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color(0xFF1E1F20),
                                    shadowElevation = 8.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                textTabMode = TextTabMode.EDIT
                                                textMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (textTabMode == TextTabMode.EDIT) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Icon(
                                                Lucide.Code,
                                                contentDescription = "Edit",
                                                tint = if (textTabMode == TextTabMode.EDIT) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                textTabMode = TextTabMode.DIFF
                                                textMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (textTabMode == TextTabMode.DIFF) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Text(
                                                text = "±",
                                                color = if (textTabMode == TextTabMode.DIFF) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (hasPreview) {
                                            IconButton(
                                                onClick = {
                                                    textTabMode = TextTabMode.PREVIEW
                                                    textMenuExpanded = false
                                                },
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(if (textTabMode == TextTabMode.PREVIEW) Color(0xFF1B3A6B) else Color.Transparent)
                                            ) {
                                                Icon(
                                                    Lucide.Eye,
                                                    contentDescription = "Preview",
                                                    tint = if (textTabMode == TextTabMode.PREVIEW) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (undoStack.isNotEmpty() || redoStack.isNotEmpty()) {
                                            HorizontalDivider(
                                                color = Color(0xFF2D3139),
                                                modifier = Modifier.width(24.dp)
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (undoStack.isNotEmpty()) {
                                                        if (redoStack.size >= 80) redoStack.removeAt(0)
                                                        redoStack.add(textContent)
                                                        textContent = undoStack.removeAt(undoStack.lastIndex)
                                                        isDirty = true
                                                    }
                                                },
                                                enabled = undoStack.isNotEmpty(),
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    Lucide.Undo2,
                                                    contentDescription = "Undo",
                                                    tint = if (undoStack.isNotEmpty()) Color(0xFFE3E3E3) else Color(0xFF44474E),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (redoStack.isNotEmpty()) {
                                                        if (undoStack.size >= 80) undoStack.removeAt(0)
                                                        undoStack.add(textContent)
                                                        textContent = redoStack.removeAt(redoStack.lastIndex)
                                                        isDirty = true
                                                    }
                                                },
                                                enabled = redoStack.isNotEmpty(),
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(
                                                    Lucide.Redo2,
                                                    contentDescription = "Redo",
                                                    tint = if (redoStack.isNotEmpty()) Color(0xFFE3E3E3) else Color(0xFF44474E),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = if (textMenuExpanded) Color(0xFF1B3A6B) else Color(0xFF1E1F20),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { textMenuExpanded = !textMenuExpanded }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (textTabMode) {
                                        TextTabMode.DIFF -> Text(
                                            text = "±",
                                            color = Color(0xFFA8C7FA),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextTabMode.PREVIEW -> Icon(
                                            Lucide.Eye,
                                            contentDescription = "View tools",
                                            tint = Color(0xFFA8C7FA),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        TextTabMode.EDIT -> Icon(
                                            Lucide.Code,
                                            contentDescription = "View tools",
                                            tint = Color(0xFFA8C7FA),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom-Right Expanding Pen Pill for PDF
                    if (kind == ArtifactKind.PDF) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = 16.dp,
                                    bottom = if (isInputCollapsed) 52.dp else 94.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnimatedVisibility(
                                visible = penMenuExpanded,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color(0xFF1E1F20),
                                    shadowElevation = 8.dp
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        // Pen tool
                                        IconButton(
                                            onClick = {
                                                val next = if (pdfMode == PdfToolMode.DRAW) PdfToolMode.VIEW else PdfToolMode.DRAW
                                                if (next == PdfToolMode.DRAW && activeInkColor == Color(0xFFFBBC04)) {
                                                    activeInkColor = Color(0xFF1A73E8)
                                                }
                                                pdfMode = next
                                                penMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (pdfMode == PdfToolMode.DRAW) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Icon(
                                                Lucide.Pencil,
                                                contentDescription = "Pen",
                                                tint = if (pdfMode == PdfToolMode.DRAW) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        // Highlighter tool
                                        IconButton(
                                            onClick = {
                                                val next = if (pdfMode == PdfToolMode.HIGHLIGHT) PdfToolMode.VIEW else PdfToolMode.HIGHLIGHT
                                                if (next == PdfToolMode.HIGHLIGHT && activeInkColor == Color(0xFF1A73E8)) {
                                                    activeInkColor = Color(0xFFFBBC04)
                                                }
                                                pdfMode = next
                                                penMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (pdfMode == PdfToolMode.HIGHLIGHT) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Icon(
                                                Lucide.Highlighter,
                                                contentDescription = "Highlighter",
                                                tint = if (pdfMode == PdfToolMode.HIGHLIGHT) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        // Text tool
                                        IconButton(
                                            onClick = {
                                                pdfMode = if (pdfMode == PdfToolMode.TEXT) PdfToolMode.VIEW else PdfToolMode.TEXT
                                                penMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (pdfMode == PdfToolMode.TEXT) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Icon(
                                                Lucide.Type,
                                                contentDescription = "Text",
                                                tint = if (pdfMode == PdfToolMode.TEXT) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        // Pin / Point tool
                                        IconButton(
                                            onClick = {
                                                pdfMode = if (pdfMode == PdfToolMode.PIN) PdfToolMode.VIEW else PdfToolMode.PIN
                                                penMenuExpanded = false
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (pdfMode == PdfToolMode.PIN) Color(0xFF1B3A6B) else Color.Transparent)
                                        ) {
                                            Icon(
                                                Lucide.MapPin,
                                                contentDescription = "Point / Pin",
                                                tint = if (pdfMode == PdfToolMode.PIN) Color(0xFFFBBC04) else Color(0xFFE3E3E3),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        // Undo
                                        if (pdfPins.isNotEmpty() || pdfStrokes.isNotEmpty() || pdfTexts.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    when {
                                                        pdfPins.isNotEmpty() -> pdfPins.removeAt(pdfPins.lastIndex)
                                                        pdfStrokes.isNotEmpty() -> pdfStrokes.removeAt(pdfStrokes.lastIndex)
                                                        pdfTexts.isNotEmpty() -> pdfTexts.removeAt(pdfTexts.lastIndex)
                                                    }
                                                    isDirty = true
                                                },
                                                modifier = Modifier.size(38.dp)
                                            ) {
                                                Icon(Lucide.Undo2, contentDescription = "Undo", tint = Color(0xFFE3E3E3), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        HorizontalDivider(
                                            color = Color(0xFF2D3139),
                                            modifier = Modifier.width(24.dp)
                                        )
                                        // Color swatches
                                        PRESET_INK_COLORS.forEach { swatch ->
                                            val selected = activeInkColor == swatch
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch)
                                                    .border(
                                                        width = if (selected) 2.dp else 1.dp,
                                                        color = if (selected) Color(0xFFA8C7FA) else Color(0xFF44474E),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { activeInkColor = swatch }
                                            )
                                        }
                                        // Custom hex color
                                        IconButton(
                                            onClick = {
                                                customHexInput = String.format("#%06X", 0xFFFFFF and activeInkColor.toArgb())
                                                showCustomColorDialog = true
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Lucide.Palette, contentDescription = "Custom color", tint = Color(0xFFA8C7FA), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            // Pen FAB button
                            Surface(
                                shape = CircleShape,
                                color = if (pdfMode != PdfToolMode.VIEW || penMenuExpanded) Color(0xFF1B3A6B) else Color(0xFF1E1F20),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (pdfMode != PdfToolMode.VIEW && !penMenuExpanded) {
                                            pdfMode = PdfToolMode.VIEW
                                        } else {
                                            penMenuExpanded = !penMenuExpanded
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (pdfMode) {
                                            PdfToolMode.HIGHLIGHT -> Lucide.Highlighter
                                            PdfToolMode.TEXT -> Lucide.Type
                                            PdfToolMode.PIN -> Lucide.MapPin
                                            else -> Lucide.Pencil
                                        },
                                        contentDescription = "Edit tools",
                                        tint = when {
                                            pdfMode == PdfToolMode.PIN -> Color(0xFFFBBC04)
                                            pdfMode != PdfToolMode.VIEW -> Color(0xFFA8C7FA)
                                            else -> activeInkColor
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Input Box (identical to main chat screen without + button) / Collapsible wide-short pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x66000000),
                                Color(0xD9000000),
                                Color(0xFF000000)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (kind == ArtifactKind.TEXT) {
                        val selectedForComment = soraSelectionText
                        if (textTabMode == TextTabMode.EDIT && !selectedForComment.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1B3A6B),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        val liveSelection = soraEditor?.let { ed ->
                                            if (ed.cursor.isSelected) {
                                                val a = minOf(ed.cursor.left, ed.cursor.right).coerceAtLeast(0)
                                                val b = maxOf(ed.cursor.left, ed.cursor.right)
                                                    .coerceAtMost(ed.text.length)
                                                if (b > a) runCatching { ed.text.substring(a, b) }.getOrNull() else null
                                            } else null
                                        }
                                        pendingCommentSnippet = liveSelection ?: selectedForComment
                                        commentDraft = ""
                                        soraSelectionText = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Lucide.MessageSquare,
                                        contentDescription = null,
                                        tint = Color(0xFFA8C7FA),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Comment selection",
                                        color = Color(0xFFA8C7FA),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        if (textComments.isNotEmpty()) {
                            TextCommentTray(
                                comments = textComments,
                                onRemove = { textComments.remove(it) }
                            )
                        }
                    }
                    AnimatedContent(
                        targetState = isInputCollapsed,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "artifact_input_pill"
                    ) { collapsed ->
                        if (collapsed) {
                            // Wide-but-short collapsed pill over the bottom navbar
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1E1F20),
                                tonalElevation = 0.dp,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .width(148.dp)
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .clickable { isInputCollapsed = false }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (isGenerating) {
                                        Text(
                                            text = aiStatus ?: "Updating...",
                                            color = Color(0xFFA8C7FA),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF6E7175))
                                        )
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(36.dp),
                                color = Color(0xFF1E1F20),
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.94f)
                                    .heightIn(min = 64.dp, max = 260.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    TextField(
                                        value = aiPrompt,
                                        onValueChange = { aiPrompt = it },
                                        placeholder = {
                                            Text(
                                                "Ask LocalAI...",
                                                color = Color(0xFF8E918F)
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp, max = 164.dp),
                                        singleLine = false,
                                        maxLines = 6,
                                        colors = TextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFFE3E3E3),
                                            unfocusedTextColor = Color(0xFFE3E3E3),
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            disabledContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            disabledIndicatorColor = Color.Transparent
                                        )
                                    )
                                    FilledIconButton(
                                        onClick = {
                                            if (isGenerating) {
                                                onStopGeneration()
                                            } else if (aiPrompt.isNotBlank() || textComments.isNotEmpty()) {
                                                val instruction = aiPrompt.trim()
                                                    .ifBlank { "Apply my comments to the document." }
                                                val commentsSnapshot = textComments.toList()
                                                val markedRowsSnapshot = markedRows.filterValues { it }.keys.sorted()
                                                aiPrompt = ""
                                                isInputCollapsed = true
                                                textComments.clear()
                                                scope.launch {
                                                    val (focusSummary, focusImages) = withContext(Dispatchers.IO) {
                                                        buildArtifactFocusForAi(
                                                            kind = kind,
                                                            file = file,
                                                            gridRows = gridRows,
                                                            selectedCell = selectedCell,
                                                            markedRowIndices = markedRowsSnapshot,
                                                            pdfStrokes = pdfStrokes.toList(),
                                                            pdfTexts = pdfTexts.toList(),
                                                            pdfPins = pdfPins.toList(),
                                                            textComments = commentsSnapshot
                                                        )
                                                    }
                                                    onSendAiEdit(instruction, focusSummary, focusImages)
                                                }
                                            }
                                        },
                                        enabled = isGenerating || aiPrompt.isNotBlank() || textComments.isNotEmpty(),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = Color(0xFF1B3A6B),
                                            contentColor = Color(0xFFA8C7FA),
                                            disabledContainerColor = Color(0xFF2B2D30),
                                            disabledContentColor = Color(0xFF6E7175)
                                        ),
                                        modifier = Modifier
                                            .padding(bottom = 6.dp)
                                            .size(44.dp)
                                    ) {
                                        if (isGenerating) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(Color(0xFFA8C7FA))
                                            )
                                        } else {
                                            Icon(
                                                Lucide.ArrowUp,
                                                contentDescription = "Send",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Ask before closing when there are unsaved local changes (typing, undo/redo, annotations)
    if (showCloseConfirm) {
        AlertDialog(
            onDismissRequest = { showCloseConfirm = false },
            containerColor = Color(0xFF1E1F20),
            title = { Text("Save changes?", color = Color(0xFFE3E3E3)) },
            text = {
                Text(
                    "You have unsaved changes. Save them before closing?",
                    color = Color(0xFFC4C7C5)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCloseConfirm = false
                        saveToDisk { onDismiss() }
                    }
                ) {
                    Text("Save", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showCloseConfirm = false }) {
                        Text("Cancel", color = Color(0xFF8E918F))
                    }
                    TextButton(
                        onClick = {
                            showCloseConfirm = false
                            onDismiss()
                        }
                    ) {
                        Text("Discard", color = Color(0xFFF28B82))
                    }
                }
            }
        )
    }

    // Custom Ink Color Dialog
    if (showCustomColorDialog) {
        AlertDialog(
            onDismissRequest = { showCustomColorDialog = false },
            containerColor = Color(0xFF1E1F20),
            title = { Text("Custom color", color = Color(0xFFE3E3E3)) },
            text = {
                OutlinedTextField(
                    value = customHexInput,
                    onValueChange = { customHexInput = it },
                    placeholder = { Text("#RRGGBB", color = Color(0xFF8E918F)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        runCatching {
                            val parsed = android.graphics.Color.parseColor(customHexInput.trim())
                            activeInkColor = Color(parsed)
                        }
                        showCustomColorDialog = false
                    }
                ) {
                    Text("Apply", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomColorDialog = false }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    // Add text comment on the current selection
    val commentTarget = pendingCommentSnippet
    if (commentTarget != null) {
        AlertDialog(
            onDismissRequest = {
                pendingCommentSnippet = null
                commentDraft = ""
            },
            containerColor = Color(0xFF1E1F20),
            title = { Text("Add comment", color = Color(0xFFE3E3E3)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Selected text",
                        color = Color(0xFF8E918F),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "\u201C${commentTarget.trim()}\u201D",
                        color = Color(0xFFC4C7C5),
                        fontSize = 12.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("Make this a little better...", color = Color(0xFF8E918F)) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = commentDraft.isNotBlank(),
                    onClick = {
                        textComments.add(
                            TextComment(
                                snippet = commentTarget.trim(),
                                comment = commentDraft.trim()
                            )
                        )
                        pendingCommentSnippet = null
                        commentDraft = ""
                        isInputCollapsed = false
                    }
                ) {
                    Text(
                        "Add comment",
                        color = if (commentDraft.isNotBlank()) Color(0xFFA8C7FA) else Color(0xFF6E7175)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingCommentSnippet = null
                        commentDraft = ""
                    }
                ) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    // PDF Text Overlay Input Dialog
    if (pendingTextTarget != null || editingTextOverlay != null) {
        AlertDialog(
            onDismissRequest = {
                pendingTextTarget = null
                editingTextOverlay = null
            },
            containerColor = Color(0xFF1E1F20),
            title = {
                Text(
                    if (editingTextOverlay != null) "Edit PDF text" else "Add PDF text",
                    color = Color(0xFFE3E3E3)
                )
            },
            text = {
                OutlinedTextField(
                    value = dialogTextInput,
                    onValueChange = { dialogTextInput = it },
                    placeholder = { Text("Enter text...", color = Color(0xFF8E918F)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val txt = dialogTextInput.trim()
                        val existing = editingTextOverlay
                        val target = pendingTextTarget
                        if (existing != null) {
                            val idx = pdfTexts.indexOfFirst { it.id == existing.id }
                            if (idx >= 0) {
                                if (txt.isEmpty()) pdfTexts.removeAt(idx)
                                else pdfTexts[idx] = existing.copy(text = txt, colorArgb = activeInkColor.toArgb())
                                isDirty = true
                            }
                        } else if (target != null && txt.isNotEmpty()) {
                            pdfTexts.add(
                                PdfTextOverlay(
                                    pageIndex = target.first,
                                    xFrac = target.second.x,
                                    yFrac = target.second.y,
                                    text = txt,
                                    colorArgb = activeInkColor.toArgb()
                                )
                            )
                            isDirty = true
                        }
                        pendingTextTarget = null
                        editingTextOverlay = null
                    }
                ) {
                    Text("Apply", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingTextTarget = null
                        editingTextOverlay = null
                    }
                ) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }
}

@Composable
private fun TextModeChip(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF1B3A6B) else Color(0xFF1A1C21),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (selected) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                color = if (selected) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

private fun buildArtifactFocusForAi(
    kind: ArtifactKind,
    file: File,
    gridRows: List<List<String>>,
    selectedCell: Pair<Int, Int>,
    markedRowIndices: List<Int>,
    pdfStrokes: List<PdfStroke>,
    pdfTexts: List<PdfTextOverlay>,
    pdfPins: List<PdfPin>,
    textComments: List<TextComment> = emptyList()
): Pair<String, List<String>> {
    val commentSummary = if (textComments.isNotEmpty()) {
        buildString {
            appendLine("[User comments on the document:]")
            textComments.forEachIndexed { idx, c ->
                val snippet = c.snippet.trim().replace("\n", " \u23CE ")
                appendLine("${idx + 1}. Selected text: \"$snippet\"")
                appendLine("   Comment: ${c.comment.trim()}")
            }
            appendLine("Apply each comment to the matching selected text. Treat them as one combined revision request.")
        }.trim()
    } else ""
    return when (kind) {
        ArtifactKind.XLSX, ArtifactKind.CSV -> {
            val summary = buildString {
                val (r, c) = selectedCell
                val selRef = "${XlsxCodec.colIndexToName(c)}${r + 1}"
                val selVal = gridRows.getOrNull(r)?.getOrNull(c).orEmpty()
                appendLine("[Selected cell: $selRef = \"$selVal\"]")
                if (markedRowIndices.isNotEmpty()) {
                    appendLine("[User marked rows:]")
                    markedRowIndices.take(40).forEach { rowIdx ->
                        val rowVals = gridRows.getOrNull(rowIdx).orEmpty()
                        appendLine("Row ${rowIdx + 1}: ${rowVals.joinToString(" | ")}")
                    }
                }
            }.trim()
            val combined = listOf(summary, commentSummary)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            combined to emptyList()
        }
        ArtifactKind.PDF -> {
            val hasMarks = pdfPins.isNotEmpty() || pdfStrokes.isNotEmpty() || pdfTexts.isNotEmpty()
            if (!hasMarks) return commentSummary to emptyList()
            val summary = buildString {
                appendLine("[User annotations/pointers on PDF:]")
                pdfPins.forEachIndexed { idx, pin ->
                    appendLine("Pin #${idx + 1} on page ${pin.pageIndex + 1} at (x=${"%.2f".format(pin.xFrac)}, y=${"%.2f".format(pin.yFrac)})")
                }
                pdfStrokes.forEach { st ->
                    val minX = st.points.minOf { it.x }
                    val maxX = st.points.maxOf { it.x }
                    val minY = st.points.minOf { it.y }
                    val maxY = st.points.maxOf { it.y }
                    val kindLabel = if (st.isHighlight) "Highlight" else "Pen stroke"
                    appendLine("$kindLabel on page ${st.pageIndex + 1} box (x=${"%.2f".format(minX)}..${"%.2f".format(maxX)}, y=${"%.2f".format(minY)}..${"%.2f".format(maxY)})")
                }
                pdfTexts.forEach { ov ->
                    appendLine("Text note on page ${ov.pageIndex + 1} at (x=${"%.2f".format(ov.xFrac)}, y=${"%.2f".format(ov.yFrac)}): \"${ov.text}\"")
                }
            }.trim()

            val targetPages = (pdfPins.map { it.pageIndex } + pdfStrokes.map { it.pageIndex } + pdfTexts.map { it.pageIndex })
                .distinct()
                .sorted()
                .take(2)
            val images = mutableListOf<String>()
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (pageIdx in targetPages) {
                            if (pageIdx !in 0 until renderer.pageCount) continue
                            renderer.openPage(pageIdx).use { page ->
                                val maxDim = 1024f
                                val scale = minOf(maxDim / page.width.coerceAtLeast(1), maxDim / page.height.coerceAtLeast(1), 2f)
                                val w = (page.width * scale).toInt().coerceAtLeast(200)
                                val h = (page.height * scale).toInt().coerceAtLeast(200)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                val canvas = AndroidCanvas(bmp)
                                pdfStrokes.filter { it.pageIndex == pageIdx }.forEach { st ->
                                    if (st.points.size >= 2) {
                                        val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                            style = AndroidPaint.Style.STROKE
                                            strokeCap = AndroidPaint.Cap.ROUND
                                            strokeJoin = AndroidPaint.Join.ROUND
                                            if (st.isHighlight) {
                                                val r = android.graphics.Color.red(st.colorArgb)
                                                val g = android.graphics.Color.green(st.colorArgb)
                                                val b = android.graphics.Color.blue(st.colorArgb)
                                                color = android.graphics.Color.argb(115, r, g, b)
                                                strokeWidth = 18f * scale
                                            } else {
                                                color = st.colorArgb
                                                strokeWidth = 3f * scale
                                            }
                                        }
                                        val path = AndroidPath()
                                        st.points.forEachIndexed { i, pt ->
                                            val px = pt.x * w
                                            val py = pt.y * h
                                            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                        }
                                        canvas.drawPath(path, p)
                                    }
                                }
                                pdfTexts.filter { it.pageIndex == pageIdx }.forEach { ov ->
                                    val tp = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                        color = ov.colorArgb
                                        textSize = 14f * scale
                                    }
                                    canvas.drawText(ov.text, ov.xFrac * w, ov.yFrac * h, tp)
                                }
                                pdfPins.forEachIndexed { globalIdx, pin ->
                                    if (pin.pageIndex == pageIdx) {
                                        val cx = pin.xFrac * w
                                        val cy = pin.yFrac * h
                                        val radius = 14f * scale
                                        val fillP = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.rgb(251, 188, 4)
                                            style = AndroidPaint.Style.FILL
                                        }
                                        val ringP = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.rgb(20, 20, 20)
                                            style = AndroidPaint.Style.STROKE
                                            strokeWidth = 2f * scale
                                        }
                                        val numP = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                            color = android.graphics.Color.rgb(20, 20, 20)
                                            textSize = 12f * scale
                                            textAlign = AndroidPaint.Align.CENTER
                                            isFakeBoldText = true
                                        }
                                        canvas.drawCircle(cx, cy, radius, fillP)
                                        canvas.drawCircle(cx, cy, radius, ringP)
                                        canvas.drawText("${globalIdx + 1}", cx, cy + 4f * scale, numP)
                                    }
                                }
                                val out = java.io.ByteArrayOutputStream()
                                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                                bmp.recycle()
                                images.add(android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP))
                            }
                        }
                    }
                }
            }
            val combined = listOf(summary, commentSummary)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
            combined to images
        }
        else -> commentSummary to emptyList()
    }
}

@Composable
private fun TextCommentTray(
    comments: List<TextComment>,
    onRemove: (TextComment) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF141518)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (comments.size == 1) "1 comment" else "${comments.size} comments",
                color = Color(0xFF8E918F),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            comments.forEach { c ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1F20)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.widthIn(max = 190.dp)) {
                            Text(
                                text = "\u201C${c.snippet.replace("\n", " ").trim()}\u201D",
                                color = Color(0xFF8E918F),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = c.comment,
                                color = Color(0xFFE3E3E3),
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onRemove(c) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                Lucide.X,
                                contentDescription = "Remove comment",
                                tint = Color(0xFF8E918F),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
