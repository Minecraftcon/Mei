package com.shado.localai.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.util.LruCache
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.viewinterop.AndroidView
import com.composables.icons.lucide.ArrowDown
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.ArrowUp
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.GitFork
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize2
import com.composables.icons.lucide.Menu
import com.composables.icons.lucide.MessageSquare
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.Square
import com.composables.icons.lucide.MessageCircleDashed
import com.composables.icons.lucide.MessageCirclePlus
import com.composables.icons.lucide.Terminal
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.X
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shado.localai.data.ChatMessage
import com.shado.localai.data.ToolLogEntry
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.tools.ToolDaemon
import com.shado.localai.ui.theme.AccentPrimary
import com.termux.terminal.TextStyle
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

private val AURA_BG_STOPS = arrayOf(
    0.48f to Color.Transparent,
    0.76f to Color(0x220D235C),
    0.92f to Color(0x4416388C),
    1.0f to Color(0x661C46AD)
)
private val AURA_PRIMARY_COLORS = listOf(Color(0x662454C9), Color(0x36143582), Color.Transparent)
private val AURA_SECONDARY_COLORS = listOf(Color(0x484C6FFF), Color(0x285B3FD9), Color.Transparent)
private val AURA_CORE_COLORS = listOf(Color(0x308BB2FF), Color.Transparent)

private val AURA_STAR_HALO_COLORS = listOf(Color(0x555B8CFF), Color(0x2A7B5CFF), Color.Transparent)
private val AURA_STAR_OUTER_COLORS = listOf(Color(0x668BB2FF), Color(0x336C4FFF), Color.Transparent)
private val AURA_STAR_MAIN_COLORS = listOf(Color(0xFF9AC2FF), Color(0xFF4F7CFF), Color(0xFF5D46E8))
private val AURA_STAR_COUNTER_COLORS = listOf(Color(0xCC6AE2FF), Color(0x557E5BFF), Color.Transparent)
private val AURA_STAR_CORE_COLORS = listOf(Color(0xE6EAF4FF), Color(0x44A8C7FA), Color.Transparent)

@Composable
private fun DynamicAuraStar(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "auraStar")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auraStarPhase"
    )
    val outerPath = remember { androidx.compose.ui.graphics.Path() }
    val mainPath = remember { androidx.compose.ui.graphics.Path() }
    val corePath = remember { androidx.compose.ui.graphics.Path() }

    Canvas(modifier = modifier) {
        val p = phaseState.value.toDouble()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val pulse = (1.0 + 0.06 * kotlin.math.sin(p * 2.0)).toFloat()
        val starR = size.minDimension * 0.34f * pulse

        val haloShiftX = cx + (size.width * 0.05f * kotlin.math.cos(p)).toFloat()
        val haloShiftY = cy + (size.height * 0.05f * kotlin.math.sin(p)).toFloat()
        val haloRadius = size.minDimension * 0.52f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = AURA_STAR_HALO_COLORS,
                center = Offset(haloShiftX, haloShiftY),
                radius = haloRadius
            ),
            radius = haloRadius,
            center = Offset(haloShiftX, haloShiftY)
        )

        fun buildStar(path: androidx.compose.ui.graphics.Path, r: Float) {
            path.reset()
            path.moveTo(cx, cy - r)
            path.quadraticTo(cx, cy, cx + r, cy)
            path.quadraticTo(cx, cy, cx, cy + r)
            path.quadraticTo(cx, cy, cx - r, cy)
            path.quadraticTo(cx, cy, cx, cy - r)
            path.close()
        }

        buildStar(outerPath, starR * 1.18f)
        buildStar(mainPath, starR)
        buildStar(corePath, starR * 0.62f)

        val glowOffset = Offset(
            cx + starR * 0.38f * kotlin.math.cos(p).toFloat(),
            cy + starR * 0.38f * kotlin.math.sin(p).toFloat()
        )
        val counterOffset = Offset(
            cx - starR * 0.38f * kotlin.math.cos(p * 0.8 + 1.2).toFloat(),
            cy - starR * 0.38f * kotlin.math.sin(p * 0.8 + 1.2).toFloat()
        )

        drawPath(
            path = outerPath,
            brush = Brush.radialGradient(
                colors = AURA_STAR_OUTER_COLORS,
                center = Offset(cx, cy),
                radius = starR * 1.25f
            )
        )
        drawPath(
            path = mainPath,
            brush = Brush.radialGradient(
                colors = AURA_STAR_MAIN_COLORS,
                center = glowOffset,
                radius = starR * 1.45f
            )
        )
        drawPath(
            path = mainPath,
            brush = Brush.radialGradient(
                colors = AURA_STAR_COUNTER_COLORS,
                center = counterOffset,
                radius = starR * 1.15f
            )
        )
        drawPath(
            path = corePath,
            brush = Brush.radialGradient(
                colors = AURA_STAR_CORE_COLORS,
                center = Offset(cx, cy),
                radius = starR * 0.65f
            )
        )
    }
}

private enum class GhostEyeState { CENTER, LEFT, RIGHT, UP_LEFT, DOWN_RIGHT, BLINK }

@Composable
private fun GhostToggleIcon(
    isIncognito: Boolean,
    isConversing: Boolean,
    isGenerating: Boolean,
    modifier: Modifier = Modifier
) {
    var eyeState by remember { mutableStateOf(GhostEyeState.CENTER) }

    LaunchedEffect(isIncognito, isConversing, isGenerating) {
        if (!isIncognito || !isConversing) {
            eyeState = GhostEyeState.CENTER
            return@LaunchedEffect
        }
        val rng = java.util.Random()
        while (true) {
            eyeState = if (isGenerating) {
                when (rng.nextInt(6)) {
                    0 -> GhostEyeState.LEFT
                    1 -> GhostEyeState.RIGHT
                    2 -> GhostEyeState.UP_LEFT
                    3 -> GhostEyeState.DOWN_RIGHT
                    4 -> GhostEyeState.BLINK
                    else -> GhostEyeState.CENTER
                }
            } else {
                when (rng.nextInt(7)) {
                    0, 1 -> GhostEyeState.LEFT
                    2, 3 -> GhostEyeState.RIGHT
                    4 -> GhostEyeState.BLINK
                    else -> GhostEyeState.CENTER
                }
            }
            val holdMs = when {
                eyeState == GhostEyeState.BLINK -> 120L
                isGenerating -> 450L + rng.nextInt(550)
                else -> 950L + rng.nextInt(1500)
            }
            delay(holdMs)
            if (eyeState == GhostEyeState.BLINK) {
                eyeState = GhostEyeState.CENTER
                delay(240L)
            }
        }
    }

    val targetX = when (eyeState) {
        GhostEyeState.LEFT, GhostEyeState.UP_LEFT -> -1.55f
        GhostEyeState.RIGHT, GhostEyeState.DOWN_RIGHT -> 1.55f
        GhostEyeState.CENTER, GhostEyeState.BLINK -> 0f
    }
    val targetY = when (eyeState) {
        GhostEyeState.UP_LEFT -> -0.7f
        GhostEyeState.DOWN_RIGHT -> 0.7f
        else -> 0f
    }
    val targetScaleY = if (eyeState == GhostEyeState.BLINK) 0.14f else 1f

    val eyeDx by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(durationMillis = 190, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ghostEyeX"
    )
    val eyeDy by animateFloatAsState(
        targetValue = targetY,
        animationSpec = tween(durationMillis = 190, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ghostEyeY"
    )
    val eyeScaleY by animateFloatAsState(
        targetValue = targetScaleY,
        animationSpec = tween(durationMillis = 85),
        label = "ghostEyeScaleY"
    )
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = if (isIncognito) Color(0xFFA8C7FA) else Color(0xFF8E918F),
        animationSpec = tween(220),
        label = "ghostTint"
    )

    val ghostOutline = remember {
        androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString("M4 22L8 19.5L12 22L16 19.5L20 22V10A8 8 0 0 0 4 10Z")
            .toPath()
    }
    val scaledOutline = remember { androidx.compose.ui.graphics.Path() }
    val matrix = remember { android.graphics.Matrix() }

    Canvas(modifier = modifier) {
        val s = size.minDimension / 24f
        scaledOutline.reset()
        scaledOutline.addPath(ghostOutline)
        matrix.reset()
        matrix.setScale(s, s)
        scaledOutline.asAndroidPath().transform(matrix)

        if (isIncognito) {
            drawPath(
                path = scaledOutline,
                color = tint.copy(alpha = 0.16f)
            )
        }
        drawPath(
            path = scaledOutline,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 1.9.dp.toPx(),
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )

        val eyeRadius = 1.35f * s
        val leftX = (9.2f + eyeDx) * s
        val rightX = (14.8f + eyeDx) * s
        val eyeY = (10.5f + eyeDy) * s
        val rx = eyeRadius
        val ry = (eyeRadius * 1.25f * eyeScaleY).coerceAtLeast(0.4f)

        drawOval(
            color = tint,
            topLeft = Offset(leftX - rx, eyeY - ry),
            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
        )
        drawOval(
            color = tint,
            topLeft = Offset(rightX - rx, eyeY - ry),
            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    var inputText by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val rightDrawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var openBrowserTrigger by remember { mutableIntStateOf(0) }
    var showTerminal by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var selectedTaskIndex by remember { mutableStateOf(0) }
    var showCameraOverlay by remember { mutableStateOf(false) }
    var expandedMessageId by remember { mutableStateOf<Long?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var openArtifact by remember { mutableStateOf<Pair<java.io.File, String>?>(null) }
    var menuForConvId by remember { mutableStateOf<Long?>(null) }
    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
    var tutorialStep by remember { mutableStateOf(0) }
    var settingsRequestedPage by remember { mutableStateOf<SettingsPage?>(null) }
    val tutorialAnchors = remember { TutorialAnchorRegistry() }
    val pendingAttachments = remember { mutableStateListOf<PendingAttachment>() }
    val context = LocalContext.current

    // ModalBottomSheet anchors to the window height at show time; opening it
    // while the keyboard is up and then dismissing the IME leaves the sheet
    // stretched over the freed space (content pinned at the sheet top, big
    // empty void below). On attach tap we clear focus (keyboard dismisses)
    // and show the sheet after a short delay so the IME hide animation has
    // settled and the sheet anchors against the full-height window.
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerProgressState = animateFloatAsState(
        targetValue = if (drawerState.targetValue == DrawerValue.Open) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "drawerProgress"
    )
    val scope = rememberCoroutineScope()

    // In landscape the drawer is a fixed-width left panel (not most of the
    // screen), and Settings opens in that same left panel space.
    val configuration = LocalConfiguration.current
    val isLandscapePanel =
        configuration.screenWidthDp >= 600 && configuration.screenWidthDp > configuration.screenHeightDp
    val panelWidthDp = 360.dp
    val chatPushDp by animateDpAsState(
        targetValue = if (isLandscapePanel && showSettings) panelWidthDp else 0.dp,
        animationSpec = tween(240),
        label = "chatPush"
    )

    fun finishTutorial() {
        showSettings = false
        showModelMenu = false
        settingsRequestedPage = null
        scope.launch { drawerState.close() }
        viewModel.finishTutorial()
    }

    fun advanceTutorial() {
        if (!viewModel.showTutorial) return
        when (tutorialStep) {
            0 -> {
                tutorialStep = 1
                scope.launch { drawerState.open() }
            }
            1 -> {
                tutorialStep = 2
                settingsRequestedPage = SettingsPage.MAIN
                scope.launch { drawerState.close() }
                showSettings = true
            }
            2 -> {
                tutorialStep = 3
                settingsRequestedPage = SettingsPage.API_MANAGEMENT
            }
            3 -> {
                tutorialStep = 4
                settingsRequestedPage = SettingsPage.MODELS
            }
            4 -> {
                tutorialStep = 5
                settingsRequestedPage = null
                showSettings = false
            }
            else -> finishTutorial()
        }
    }

    LaunchedEffect(viewModel.showTutorial) {
        if (viewModel.showTutorial) {
            tutorialStep = 0
        } else {
            settingsRequestedPage = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            showCameraOverlay = true
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        saveUriToArtifact(
                            context = context,
                            uri = uri,
                            conversationId = viewModel.activeConversationId,
                            enableSandbox = viewModel.enableSandbox,
                            encodeImage = true
                        )
                    }
                }
                pendingAttachments.addAll(loaded)
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        saveUriToArtifact(
                            context = context,
                            uri = uri,
                            conversationId = viewModel.activeConversationId,
                            enableSandbox = viewModel.enableSandbox,
                            encodeImage = true
                        )
                    }
                }
                pendingAttachments.addAll(loaded)
            }
        }
    }

    // Files shared into the app from other apps (ACTION_SEND / VIEW): import
    // them exactly like gallery/file picks so they land as input attachments.
    LaunchedEffect(viewModel.pendingSharedUris) {
        val uris = viewModel.pendingSharedUris
        if (uris.isNotEmpty()) {
            viewModel.pendingSharedUris = emptyList()
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    saveUriToArtifact(
                        context = context,
                        uri = uri,
                        conversationId = viewModel.activeConversationId,
                        enableSandbox = viewModel.enableSandbox,
                        encodeImage = true
                    )
                }
            }
            pendingAttachments.addAll(loaded)
        }
    }

    LaunchedEffect(viewModel.pendingSharedText) {
        val text = viewModel.pendingSharedText
        if (!text.isNullOrEmpty()) {
            if (inputText.isBlank()) inputText = text
            viewModel.pendingSharedText = null
        }
    }

    var stickToBottom by remember { mutableStateOf(true) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .distinctUntilChanged()
            .collect { (scrolling, canFwd) ->
                if (scrolling && canFwd) {
                    stickToBottom = false
                } else if (!canFwd) {
                    stickToBottom = true
                }
            }
    }

    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) {
            stickToBottom = true
            listState.animateScrollToItem(viewModel.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    val lastMsg = viewModel.messages.lastOrNull()
    LaunchedEffect(lastMsg?.thinking?.length, lastMsg?.content?.length) {
        if (viewModel.messages.isNotEmpty() && viewModel.isGenerating && stickToBottom && !listState.isScrollInProgress) {
            listState.scrollToItem(viewModel.messages.lastIndex, scrollOffset = 100_000)
        }
    }

    BackHandler(enabled = drawerState.isOpen && !showSettings) {
        scope.launch { drawerState.close() }
    }

    // Right-side full-screen ModalNavigationDrawer (Rtl layout direction)
    if (rightDrawerState.isOpen) {
        BackHandler {
            scope.launch { rightDrawerState.close() }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
    ) {
        LaunchedEffect(viewModel.activeConversationId, viewModel.conversations.size) {
            val cid = viewModel.activeConversationId
            val title = viewModel.conversations.firstOrNull { it.id == cid }?.title
            com.shado.localai.tools.browser.BrowserAgentManager.setMainChatContext(cid, title)
        }
        LaunchedEffect(Unit) {
            com.shado.localai.tools.browser.BrowserAgentManager.onOpenAgentPaneRequest = { tabId, agentId ->
                if (!tabId.isNullOrBlank()) {
                    com.shado.localai.tools.WebViewController.switchTab(tabId)
                }
                if (!agentId.isNullOrBlank() && !tabId.isNullOrBlank()) {
                    com.shado.localai.tools.browser.BrowserAgentManager.selectAgentForTab(tabId, agentId)
                }
                openBrowserTrigger++
                scope.launch { rightDrawerState.open() }
            }
        }
        LaunchedEffect(viewModel.activeApi, viewModel.activeModel, viewModel.reasoningEffort) {
            val api = viewModel.activeApi
            val model = viewModel.activeModel
            if (api != null && model != null) {
                com.shado.localai.tools.browser.BrowserAgentManager.setModelContext(
                    api = api,
                    modelId = model.modelId,
                    reasoningEffort = if (model.reasoningControl && !viewModel.reasoningEffort.equals("off", ignoreCase = true)) {
                        viewModel.reasoningEffort
                    } else null,
                    isMultimodal = model.isMultimodal,
                    contextLimit = model.contextLimit
                )
            }
        }
        ModalNavigationDrawer(
            drawerState = rightDrawerState,
            gesturesEnabled = !showSettings && drawerState.isClosed,
            drawerContent = {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                ) {
                    ModalDrawerSheet(
                        drawerContainerColor = Color(0xFF0A0B0E),
                        drawerShape = RoundedCornerShape(0.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        RightWorkspaceDrawer(
                            useAlpineSandbox = AlpineSandbox.isInstalled(context),
                            conversationId = viewModel.activeConversationId ?: 0L,
                            mountAndroidDirs = viewModel.mountAndroidDirs,
                            openBrowserTrigger = openBrowserTrigger,
                            onClose = { scope.launch { rightDrawerState.close() } }
                        )
                    }
                }
            }
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LaunchedEffect(viewModel.activeConversationId, viewModel.conversations.size) {
            val cid = viewModel.activeConversationId
            val title = viewModel.conversations.firstOrNull { it.id == cid }?.title
            com.shado.localai.tools.browser.BrowserAgentManager.setMainChatContext(cid, title)
        }
        LaunchedEffect(Unit) {
            com.shado.localai.tools.browser.BrowserAgentManager.onOpenAgentPaneRequest = { tabId, agentId ->
                if (!tabId.isNullOrBlank()) {
                    com.shado.localai.tools.WebViewController.switchTab(tabId)
                }
                if (!agentId.isNullOrBlank() && !tabId.isNullOrBlank()) {
                    com.shado.localai.tools.browser.BrowserAgentManager.selectAgentForTab(tabId, agentId)
                }
                openBrowserTrigger++
                scope.launch { rightDrawerState.open() }
            }
        }
        LaunchedEffect(viewModel.activeApi, viewModel.activeModel, viewModel.reasoningEffort) {
            val api = viewModel.activeApi
            val model = viewModel.activeModel
            if (api != null && model != null) {
                com.shado.localai.tools.browser.BrowserAgentManager.setModelContext(
                    api = api,
                    modelId = model.modelId,
                    reasoningEffort = if (model.reasoningControl && !viewModel.reasoningEffort.equals("off", ignoreCase = true)) {
                        viewModel.reasoningEffort
                    } else null,
                    isMultimodal = model.isMultimodal,
                    contextLimit = model.contextLimit
                )
            }
        }
        ModalNavigationDrawer(
        modifier = Modifier.padding(start = chatPushDp),
        drawerState = drawerState,
        gesturesEnabled = true,
        scrimColor = Color(0xBF000000),
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(),
                drawerShape = androidx.compose.ui.graphics.RectangleShape,
                drawerContainerColor = Color(0xFF000000),
                drawerContentColor = Color(0xFFE3E3E3)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .graphicsLayer {
                            val p = drawerProgressState.value
                            translationX = (1f - p) * -36f
                            alpha = 0.25f + 0.75f * p
                        }
                ) {
                    // Flat row, no background highlight (same for Terminal below).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.newChat()
                                scope.launch { drawerState.close() }
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Lucide.MessageCirclePlus,
                                    contentDescription = "New chat",
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "New chat",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                scope.launch { drawerState.close() }
                                showTerminal = true
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Lucide.Terminal,
                            contentDescription = "Terminal",
                            tint = Color(0xFFA8C7FA),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Terminal",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFFE3E3E3)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val savedChats = viewModel.conversations.filter { it.id >= 0L && (!it.messagesLoaded || it.messages.isNotEmpty()) }
                    if (savedChats.isNotEmpty()) {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6E7175),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (savedChats.isEmpty()) {
                            item {
                                Text(
                                    text = "No conversations yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF5A5D63),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = savedChats,
                                key = { _, conv -> conv.id },
                                contentType = { _, _ -> "chat_row" }
                            ) { index, conv ->
                                val selected = conv.id == viewModel.activeConversationId
                                val shiftBase = -(18f + index.coerceAtMost(6) * 8f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            val p = drawerProgressState.value
                                            translationX = (1f - p) * shiftBase
                                            alpha = p
                                        }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) Color(0xFF171A21) else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.selectConversation(conv.id)
                                                    scope.launch { drawerState.close() }
                                                },
                                                onLongClick = { menuForConvId = conv.id }
                                            )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                Lucide.MessageSquare,
                                                contentDescription = null,
                                                tint = if (selected) Color(0xFFA8C7FA) else Color(0xFF6E7175),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = conv.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (selected) Color(0xFFE3E3E3) else Color(0xFFBDC1C6),
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = menuForConvId == conv.id,
                                        onDismissRequest = { menuForConvId = null },
                                        containerColor = Color(0xFF14161B)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename", color = Color(0xFFE3E3E3)) },
                                            leadingIcon = {
                                                Icon(Lucide.Pencil, contentDescription = null, tint = Color(0xFFE3E3E3), modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                renamingConv = conv
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Fork", color = Color(0xFFE3E3E3)) },
                                            leadingIcon = {
                                                Icon(Lucide.GitFork, contentDescription = null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                viewModel.forkConversation(conv.id)
                                                scope.launch { drawerState.close() }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(Lucide.Trash2, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            },
                                            onClick = {
                                                menuForConvId = null
                                                viewModel.deleteConversation(conv.id)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettings = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF13151A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(tutorialAnchors.modifier("drawer_settings"))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Lucide.Settings,
                                    contentDescription = "Settings",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Settings",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFFE3E3E3)
                                )
                            }
                            viewModel.activeApi?.let { api ->
                                Text(
                                    text = api.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF6E7175),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 110.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
    Scaffold(
        modifier = Modifier.graphicsLayer {
            val p = drawerProgressState.value
            translationX = p * 28f
            val s = 1f - p * 0.025f
            scaleX = s
            scaleY = s
        },
        containerColor = Color(0xFF000000),
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF000000),
                                Color(0xF2000000),
                                Color(0x99000000),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(bottom = 12.dp)
            ) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color(0xFFE3E3E3)
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = tutorialAnchors.modifier("menu")
                        ) {
                            Icon(Lucide.Menu, contentDescription = "Menu", tint = Color(0xFFE3E3E3))
                        }
                    },
                    title = {
                        val activeApi = viewModel.activeApi
                        val shortModel = (viewModel.activeModel?.displayName ?: "No model")
                            .substringAfterLast('/')
                        val chevronRotationState = animateFloatAsState(
                            targetValue = if (showModelMenu) 180f else 0f,
                            label = "chevronRot"
                        )
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = tutorialAnchors.modifier("model_selector")
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showModelMenu = !showModelMenu }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = shortModel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8E918F),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                                Icon(
                                    Lucide.ChevronDown,
                                    contentDescription = "Select model",
                                    tint = Color(0xFF8E918F),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .graphicsLayer { rotationZ = chevronRotationState.value }
                                )
                            }

                            DropdownMenu(
                                expanded = showModelMenu,
                                onDismissRequest = { showModelMenu = false },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = Color(0xFF1E1F20),
                                modifier = Modifier
                                    .widthIn(min = 240.dp, max = 290.dp)
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                            ) {
                                var browsingApiId by remember(showModelMenu, activeApi?.id) {
                                    mutableStateOf(activeApi?.id ?: viewModel.apis.firstOrNull()?.id)
                                }
                                val providerModels = browsingApiId?.let { id ->
                                    viewModel.models.filter { it.apiId == id }
                                } ?: viewModel.models

                                if (viewModel.apis.isEmpty()) {
                                    Text(
                                        text = "No providers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF8E918F),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        viewModel.apis.forEach { api ->
                                            val isSelectedApi = api.id == browsingApiId
                                            Surface(
                                                onClick = {
                                                    browsingApiId = api.id
                                                    viewModel.selectApi(api.id)
                                                },
                                                shape = CircleShape,
                                                color = if (isSelectedApi) Color(0xFF2E323B) else Color(0xFF141518)
                                            ) {
                                                Text(
                                                    text = api.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelectedApi) Color(0xFFA8C7FA) else Color(0xFF9AA0A6),
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (providerModels.isEmpty()) {
                                    Text(
                                        text = "No models saved",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF6E7175),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 132.dp) // 3 models max visible, scrollable
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        providerModels.forEach { m ->
                                            val isSelected = m.id == viewModel.activeModelId
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        viewModel.selectModel(m.id)
                                                        showModelMenu = false
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = m.displayName.substringAfterLast('/'),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isSelected) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isSelected) {
                                                    Icon(
                                                        Lucide.Check,
                                                        contentDescription = "Active",
                                                        tint = Color(0xFFA8C7FA),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                val reasoningLevels = viewModel.activeReasoningLevels()
                                AnimatedVisibility(
                                    visible = reasoningLevels.isNotEmpty(),
                                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Reasoning",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9AA0A6)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            reasoningLevels.forEach { level ->
                                                val isChosen = level.equals(viewModel.reasoningEffort, ignoreCase = true)
                                                Surface(
                                                    onClick = { viewModel.reasoningEffort = level },
                                                    shape = CircleShape,
                                                    color = if (isChosen) Color(0xFF1B3A6B) else Color(0xFF141518)
                                                ) {
                                                    Text(
                                                        text = level,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isChosen) Color(0xFFA8C7FA) else Color(0xFFBDC1C6),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.setWebSearchEnabled(!viewModel.enableWebSearch) }
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Web Search",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE3E3E3)
                                    )
                                    Switch(
                                        checked = viewModel.enableWebSearch,
                                        onCheckedChange = { viewModel.setWebSearchEnabled(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color(0xFFA8C7FA),
                                            checkedTrackColor = Color(0xFF1B3A6B),
                                            uncheckedThumbColor = Color(0xFF8E918F),
                                            uncheckedTrackColor = Color(0xFF232426)
                                        )
                                    )
                                }

                                AnimatedVisibility(
                                    visible = viewModel.activeModel?.supportsTools == true,
                                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                    exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.enableTools = !viewModel.enableTools }
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Tools",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE3E3E3)
                                        )
                                        Switch(
                                            checked = viewModel.enableTools,
                                            onCheckedChange = { viewModel.enableTools = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color(0xFFA8C7FA),
                                                checkedTrackColor = Color(0xFF1B3A6B),
                                                uncheckedThumbColor = Color(0xFF8E918F),
                                                uncheckedTrackColor = Color(0xFF232426)
                                            )
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = viewModel.enableTools,
                                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                        exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            onClick = { viewModel.setSandboxEnabled(!viewModel.enableSandbox) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (viewModel.enableSandbox) Color(0xFF1B3A6B) else Color(0xFF141518),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                                .animateContentSize(tween(240))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = "Sandbox",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (viewModel.enableSandbox) Color(0xFFA8C7FA) else Color(0xFFE3E3E3)
                                                    )
                                                    Text(
                                                        text = if (viewModel.enableSandbox) "Alpine" else "System utils",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (viewModel.enableSandbox) Color(0xFFA8C7FA).copy(alpha = 0.8f) else Color(0xFF8E918F)
                                                    )
                                                }
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (viewModel.enableSandbox) Color(0xFFA8C7FA) else Color(0xFF232426)
                                                ) {
                                                    Text(
                                                        text = if (viewModel.enableSandbox) "Alpine" else "SYS",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (viewModel.enableSandbox) Color(0xFF0A1B4D) else Color(0xFF8E918F),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = viewModel.enableSandbox,
                                            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { viewModel.setMountAndroidDirsEnabled(!viewModel.mountAndroidDirs) }
                                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                    Text(
                                                        text = "Storage Access",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = Color(0xFFE3E3E3)
                                                    )
                                                    Text(
                                                        text = if (viewModel.mountAndroidDirs) "Storage mounted in /mnt" else "Isolated (/mnt empty)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color(0xFF8E918F)
                                                    )
                                                }
                                                Switch(
                                                    checked = viewModel.mountAndroidDirs,
                                                    onCheckedChange = { viewModel.setMountAndroidDirsEnabled(it) },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color(0xFFA8C7FA),
                                                        checkedTrackColor = Color(0xFF1B3A6B),
                                                        uncheckedThumbColor = Color(0xFF8E918F),
                                                        uncheckedTrackColor = Color(0xFF232426)
                                                    )
                                                )
                                            }
                                        }
                                        }
                                    }
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (com.shado.localai.tools.WebViewController.hasActiveSession) {
                            IconButton(onClick = {
                                openBrowserTrigger++
                                scope.launch { rightDrawerState.open() }
                            }) {
                                Icon(
                                    Lucide.Globe,
                                    contentDescription = "Open Browser Session",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (viewModel.messages.isEmpty() || viewModel.isIncognito) {
                            IconButton(
                                onClick = {
                                    if (viewModel.messages.isEmpty()) {
                                        if (viewModel.isIncognito) viewModel.newChat()
                                        else viewModel.newIncognitoChat()
                                    }
                                }
                            ) {
                                GhostToggleIcon(
                                    isIncognito = viewModel.isIncognito,
                                    isConversing = viewModel.messages.isNotEmpty(),
                                    isGenerating = viewModel.isGenerating,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (viewModel.uiStyle == UiStyle.GEMINI && viewModel.messages.isNotEmpty()) {
                            IconButton(onClick = { viewModel.newChat() }) {
                                Icon(
                                    Lucide.MessageCirclePlus,
                                    contentDescription = "New chat",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            // Gradient tiers with background-task state: while tasks run the
            // gradient is bumped UP — extra ramp space above the status row
            // (Spacer in the Column below) plus stops that reach near-opaque
            // before the status/panel, so chat text doesn't bleed through.
            // Bumped back down when finished, normal gradient otherwise.
            val runningCount = viewModel.runningTaskIds.size
            val finishedCount = viewModel.finishedTaskOutputs.size
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (viewModel.messages.isEmpty()) Modifier
                        else Modifier.background(
                            when {
                                runningCount > 0 -> Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.45f to Color(0xE6000000),
                                        1f to Color(0xFF000000)
                                    )
                                )
                                finishedCount > 0 -> Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        0.55f to Color(0x99000000),
                                        1f to Color(0xFF000000)
                                    )
                                )
                                else -> Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0x66000000),
                                        Color(0xD9000000),
                                        Color(0xFF000000)
                                    )
                                )
                            }
                        )
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(modifier = Modifier.fillMaxWidth(0.94f)) {
                // Gradient ramp space: raises the fade zone above the status
                // row while tasks run (40dp), halfway when finished (16dp).
                if (runningCount > 0) {
                    Spacer(modifier = Modifier.height(40.dp))
                } else if (finishedCount > 0) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
                // Background-task status as plain text above the input (same
                // shimmer treatment as Thinking, no pill/background). Stays
                // anchored here across responses until outputs are viewed.
                if (runningCount > 0 || finishedCount > 0) {
                    fun togglePanel() {
                        viewModel.taskPanelExpanded = !viewModel.taskPanelExpanded
                        // Closing the panel after viewing finished output marks it seen
                        // (only when finished output was what the panel could show).
                        if (!viewModel.taskPanelExpanded && runningCount == 0) {
                            viewModel.clearFinishedTaskOutputs()
                        }
                    }
                    Column(modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)) {
                        if (finishedCount > 0) {
                            Text(
                                text = "Output finished",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF81C995),
                                modifier = Modifier
                                    .clickable { togglePanel() }
                                    .padding(vertical = 2.dp)
                            )
                        }
                        val selIndex = if (runningCount > 0)
                            selectedTaskIndex.coerceIn(0, runningCount - 1) else 0
                        if (runningCount > 0) {
                            // Follow the newest task whenever the running set
                            // changes size (spawn/finish); manual pager taps
                            // stick until the next change.
                            LaunchedEffect(runningCount) {
                                selectedTaskIndex = (runningCount - 1).coerceAtLeast(0)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clickable { togglePanel() }
                                        .padding(vertical = 2.dp)
                                ) {
                                    ShimmerThinkingText(
                                        text = "$runningCount task${if (runningCount == 1) "" else "s"} running"
                                    )
                                }
                                if (runningCount > 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "<",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AccentPrimary,
                                        modifier = Modifier
                                            .clickable {
                                                selectedTaskIndex =
                                                    (selIndex - 1 + runningCount) % runningCount
                                            }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "${selIndex + 1}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AccentPrimary,
                                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = ">",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = AccentPrimary,
                                        modifier = Modifier
                                            .clickable {
                                                selectedTaskIndex =
                                                    (selIndex + 1) % runningCount
                                            }
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        // Inline live buffer in the gradient zone: expands when
                        // the status text is tapped, collapses on re-tap.
                        // Vertically scrollable (bounded to ~4 lines tall,
                        // pinned to the bottom as output grows) so earlier
                        // lines stay reachable; horizontal scroll retained.
                        AnimatedVisibility(visible = viewModel.taskPanelExpanded) {
                            val panelOutput = if (viewModel.runningTaskIds.isNotEmpty()) {
                                viewModel.runningTaskOutputs[viewModel.runningTaskIds.getOrNull(selIndex)]
                            } else {
                                viewModel.finishedTaskOutputs.firstOrNull()?.output
                            }
                            val panelScroll = rememberScrollState()
                            LaunchedEffect(panelOutput) {
                                panelScroll.animateScrollTo(Int.MAX_VALUE)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 60.dp)
                                    .verticalScroll(panelScroll)
                            ) {
                                Text(
                                    text = if (panelOutput.isNullOrBlank()) "(no output yet)" else panelOutput,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = MaterialTheme.typography.bodySmall.fontSize * 0.8f,
                                        lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 0.8f
                                    ),
                                    color = Color(0xFFC4C7C5),
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = Color(0xFF1E1F20),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp, max = 260.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        if (pendingAttachments.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(pendingAttachments) { index, att ->
                                    if (att.thumb != null) {
                                        Box(modifier = Modifier.size(58.dp)) {
                                            Image(
                                                bitmap = att.thumb,
                                                contentDescription = att.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xCC000000))
                                                    .clickable { pendingAttachments.removeAt(index) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Lucide.X,
                                                    contentDescription = "Remove attachment",
                                                    tint = Color(0xFFE3E3E3),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF141518)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Lucide.FileText,
                                                    contentDescription = null,
                                                    tint = Color(0xFFA8C7FA),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = att.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFE3E3E3),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 140.dp)
                                                )
                                                Icon(
                                                    Lucide.X,
                                                    contentDescription = "Remove attachment",
                                                    tint = Color(0xFF8E918F),
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable { pendingAttachments.removeAt(index) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            IconButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    scope.launch {
                                        delay(450)
                                        showAttachSheet = true
                                    }
                                },
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                                    .size(40.dp)
                            ) {
                                Icon(
                                    Lucide.Plus,
                                    contentDescription = "Attach",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it },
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
                                    if (viewModel.isGenerating) {
                                        viewModel.stopGeneration()
                                    } else {
                                        val imgs = if (viewModel.activeModel?.isMultimodal == true) {
                                            pendingAttachments.mapNotNull { it.imageBase64 }
                                        } else emptyList()
                                        val paths = pendingAttachments.map { it.path }
                                        viewModel.sendPrompt(inputText, imgs, paths)
                                        inputText = ""
                                        pendingAttachments.clear()
                                    }
                                },
                                enabled = viewModel.isGenerating || inputText.isNotBlank() || pendingAttachments.isNotEmpty(),
                                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFF1B3A6B),
                                    contentColor = Color(0xFFA8C7FA),
                                    disabledContainerColor = Color(0xFF2B2D30),
                                    disabledContentColor = Color(0xFF6E7175)
                                ),
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .size(44.dp)
                            ) {
                                if (viewModel.isGenerating) {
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(drawerState.isClosed, rightDrawerState.isClosed, showSettings) {
                    if (drawerState.isClosed && rightDrawerState.isClosed && !showSettings) {
                        var dragTotal = 0f
                        var triggered = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragTotal = 0f
                                triggered = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                if (triggered) return@detectHorizontalDragGestures
                                dragTotal += dragAmount
                                if (dragTotal > 72f) {
                                    triggered = true
                                    scope.launch { drawerState.open() }
                                } else if (dragTotal < -72f) {
                                    triggered = true
                                    scope.launch { rightDrawerState.open() }
                                }
                            }
                        )
                    }
                }
        ) {
            if (viewModel.messages.isEmpty()) {
                AnimatedVisibility(
                    visible = !viewModel.isIncognito,
                    enter = fadeIn(tween(360)),
                    exit = fadeOut(tween(320)),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val auraTransition = rememberInfiniteTransition(label = "startupAura")
                    val auraPhaseState = auraTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = (2.0 * Math.PI).toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 14000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "startupAuraPhase"
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val p = auraPhaseState.value.toDouble()
                        val primaryX = (0.50 + 0.30 * kotlin.math.sin(p)).toFloat()
                        val primaryY = (0.94 + 0.035 * kotlin.math.cos(p * 2.0)).toFloat()
                        val secondaryX = (0.50 - 0.32 * kotlin.math.cos(p * 0.75 + 0.8)).toFloat()
                        val secondaryY = (0.96 - 0.03 * kotlin.math.sin(p * 1.5)).toFloat()
                        val breath = (1.0 + 0.12 * kotlin.math.sin(p * 2.0)).toFloat()

                        drawRect(brush = Brush.verticalGradient(colorStops = AURA_BG_STOPS))
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = AURA_PRIMARY_COLORS,
                                center = Offset(size.width * primaryX, size.height * primaryY),
                                radius = size.width * 1.15f * breath
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = AURA_SECONDARY_COLORS,
                                center = Offset(size.width * secondaryX, size.height * secondaryY),
                                radius = size.width * 0.95f * (2.05f - breath)
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = AURA_CORE_COLORS,
                                center = Offset(size.width * primaryX, size.height * 0.99f),
                                radius = size.width * 0.65f
                            )
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = innerPadding.calculateTopPadding(),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = viewModel.isIncognito,
                        transitionSpec = {
                            fadeIn(tween(320)) togetherWith fadeOut(tween(320))
                        },
                        contentAlignment = Alignment.Center,
                        label = "incognitoTransition"
                    ) { isIncognito ->
                    if (isIncognito) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .drawWithCache {
                                    val s = size.width / 24f
                                    val ghostPath = androidx.compose.ui.graphics.vector.PathParser()
                                        .parsePathString("M4 22L8 19.5L12 22L16 19.5L20 22V10A8 8 0 0 0 4 10Z")
                                        .toPath()
                                    val androidPath = ghostPath.asAndroidPath().apply {
                                        transform(android.graphics.Matrix().apply { setScale(s, s) })
                                    }
                                    val pm = android.graphics.PathMeasure(androidPath, false)
                                    val totalLen = pm.length
                                    val stepTarget = 9.dp.toPx()
                                    val count = kotlin.math.round(totalLen / stepTarget).toInt().coerceAtLeast(1)
                                    val step = totalLen / count
                                    val dotSize = 3.dp.toPx()
                                    val half = dotSize / 2f
                                    val pos = FloatArray(2)
                                    val dots = ArrayList<Offset>(count)
                                    for (i in 0 until count) {
                                        pm.getPosTan(i * step, pos, null)
                                        dots.add(Offset(pos[0] - half, pos[1] - half))
                                    }
                                    val dotDim = androidx.compose.ui.geometry.Size(dotSize, dotSize)
                                    val eyeStroke = 12.dp.toPx()
                                    val leftStart = Offset(9f * s, 10f * s)
                                    val leftEnd = Offset(9f * s, 11f * s)
                                    val rightStart = Offset(15f * s, 10f * s)
                                    val rightEnd = Offset(15f * s, 11f * s)
                                    onDrawBehind {
                                        for (pt in dots) {
                                            drawRect(color = Color(0xFF9AA0A6), topLeft = pt, size = dotDim)
                                        }
                                        drawLine(
                                            color = Color(0xFFE3E3E3),
                                            start = leftStart,
                                            end = leftEnd,
                                            strokeWidth = eyeStroke,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                        drawLine(
                                            color = Color(0xFFE3E3E3),
                                            start = rightStart,
                                            end = rightEnd,
                                            strokeWidth = eyeStroke,
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    }
                                }
                        )
                    } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DynamicAuraStar(modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "What can I help you with?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFE3E3E3),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        if (viewModel.activeApi == null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Open drawer → Settings to add an API",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = viewModel.messages,
                        key = { it.id },
                        contentType = { msg -> "${msg.role}_${msg.isError}_${msg.id == viewModel.streamingMessageId}" }
                    ) { message ->
                        MessageBubble(
                            message = message,
                            conversationId = viewModel.activeConversationId,
                            isStreaming = message.id == viewModel.streamingMessageId,
                            isLastMessage = message.id == viewModel.messages.lastOrNull()?.id,
                            enableReasoning = viewModel.enableReasoning,
                            useGeminiStyle = viewModel.uiStyle == UiStyle.GEMINI,
                            isExpanded = expandedMessageId == message.id,
                            onToggle = {
                                expandedMessageId = if (expandedMessageId == message.id) null else message.id
                            },
                            onCopy = {
                                clipboard.setText(AnnotatedString(message.content))
                                expandedMessageId = null
                            },
                            onEdit = {
                                editingMessage = message
                                expandedMessageId = null
                            },
                            onRegen = {
                                viewModel.regenerateFromMessage(message.id)
                                expandedMessageId = null
                            },
                            isSpeaking = message.id == viewModel.ttsManager.speakingMessageId,
                            onSpeak = {
                                viewModel.speakMessage(message.id, message.content)
                            },
                            onFollowupClick = { prompt ->
                                expandedMessageId = null
                                viewModel.sendPrompt(prompt)
                            },
                            onOpenArtifact = { file, displayPath ->
                                openArtifact = file to displayPath
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = listState.canScrollForward && viewModel.messages.isNotEmpty(),
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(240)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 8.dp)
            ) {
                Surface(
                    onClick = {
                        scope.launch {
                            stickToBottom = true
                            if (viewModel.messages.isNotEmpty()) {
                                listState.animateScrollToItem(viewModel.messages.lastIndex, scrollOffset = 100_000)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = Color(0xFF1E1F20),
                    tonalElevation = 2.dp,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Lucide.ArrowDown,
                            contentDescription = "Scroll to bottom",
                            tint = Color(0xFFE3E3E3),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
        if (showCameraOverlay) {
            CameraOverlay(
                conversationId = viewModel.activeConversationId,
                onDismiss = { showCameraOverlay = false },
                onCaptured = { destFile ->
                    showCameraOverlay = false
                    scope.launch {
                        val att = withContext(Dispatchers.IO) {
                            val encoded = encodeImageFile(
                                destFile,
                                includeBase64 = true
                            )
                            val folderName = destFile.parentFile?.name ?: destFile.nameWithoutExtension
                            val path = if (viewModel.enableSandbox) {
                                "/artifacts/$folderName/${destFile.name}"
                            } else {
                                destFile.absolutePath
                            }
                            PendingAttachment(
                                displayName = destFile.name,
                                path = path,
                                imageBase64 = encoded?.first,
                                thumb = encoded?.second
                            )
                        }
                        pendingAttachments.add(att)
                    }
                }
            )
        }
        openArtifact?.let { (artFile, artDisplayPath) ->
            ArtifactViewerDialog(
                file = artFile,
                displayPath = artDisplayPath,
                conversationId = viewModel.activeConversationId,
                isGenerating = viewModel.isEditingArtifact,
                aiStatus = viewModel.artifactEditStatus,
                onStopGeneration = { viewModel.stopArtifactEdit() },
                onSendAiEdit = { instruction, focusSummary, focusImages ->
                    viewModel.editArtifactWithAi(
                        conversationId = viewModel.activeConversationId,
                        displayPath = artDisplayPath,
                        filePath = artFile.absolutePath,
                        instruction = instruction,
                        focusSummary = focusSummary,
                        focusImagesBase64 = focusImages
                    )
                },
                onDismiss = {
                    viewModel.resetArtifactEditSession()
                    openArtifact = null
                }
            )
        }
    }

    if (showAttachSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        // Re-anchor against the current window height in case the IME
        // changed size between measure and show.
        LaunchedEffect(sheetState) { sheetState.expand() }
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF1E1F20),
            contentColor = Color(0xFFE3E3E3)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = {
                            showAttachSheet = false
                            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                showCameraOverlay = true
                            } else {
                                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF141518),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Lucide.Camera,
                                contentDescription = "Camera",
                                tint = Color(0xFFE3E3E3),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Camera",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE3E3E3)
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            showAttachSheet = false
                            galleryLauncher.launch("image/*")
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF141518),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Lucide.Image,
                                contentDescription = "Gallery",
                                tint = Color(0xFFE3E3E3),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE3E3E3)
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        showAttachSheet = false
                        fileLauncher.launch(arrayOf("*/*"))
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Lucide.FileText,
                            contentDescription = "Add an attachment",
                            tint = Color(0xFFE3E3E3),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Add an attachment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE3E3E3)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    var isEditExpanded by remember(editingMessage?.id) { mutableStateOf(false) }
    var editDraft by remember(editingMessage?.id) { mutableStateOf(editingMessage?.content.orEmpty()) }
    var lastExpandedMsg by remember { mutableStateOf<ChatMessage?>(null) }
    if (editingMessage != null) {
        lastExpandedMsg = editingMessage
    }

    val activePopupMsg = editingMessage
    if (activePopupMsg != null && !isEditExpanded) {
        AlertDialog(
            containerColor = Color(0xFF121316),
            onDismissRequest = { editingMessage = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Edit Message", color = Color(0xFFE3E3E3))
                    IconButton(
                        onClick = { isEditExpanded = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Lucide.Maximize2,
                            contentDescription = "Expand editor",
                            tint = Color(0xFF8E918F),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 10,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFE3E3E3),
                        unfocusedTextColor = Color(0xFFE3E3E3),
                        focusedBorderColor = Color(0xFF3A4254),
                        unfocusedBorderColor = Color(0xFF232426)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.editMessage(activePopupMsg.id, editDraft)
                        editingMessage = null
                    }
                ) {
                    Text("Save", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    val isExpandedPanelVisible = editingMessage != null && isEditExpanded
    AnimatedVisibility(
        visible = isExpandedPanelVisible,
        enter = fadeIn(tween(220)) + androidx.compose.animation.slideInVertically(
            animationSpec = tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        ) { it / 16 },
        exit = fadeOut(tween(200)) + androidx.compose.animation.slideOutVertically(
            animationSpec = tween(200, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        ) { it / 16 },
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        val msg = editingMessage ?: lastExpandedMsg
        if (msg != null) {
            BackHandler(enabled = isExpandedPanelVisible) {
                isEditExpanded = false
                editingMessage = null
            }
            var editorRef by remember(msg.id) { mutableStateOf<io.github.rosemoe.sora.widget.CodeEditor?>(null) }
            Surface(
                color = Color(0xFF0E0F12),
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .navigationBarsPadding()
                    .statusBarsPadding()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    isEditExpanded = false
                                    editingMessage = null
                                },
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Text("Cancel", color = Color(0xFF8E918F))
                            }
                            Text(
                                text = "Edit Message",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFE3E3E3),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        androidx.compose.material3.HorizontalDivider(
                            color = Color(0xFF232426),
                            thickness = 1.dp
                        )
                        if (pendingAttachments.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(pendingAttachments.size) { index ->
                                    val att = pendingAttachments[index]
                                    if (att.thumb != null) {
                                        Box(modifier = Modifier.size(64.dp)) {
                                            Image(
                                                bitmap = att.thumb,
                                                contentDescription = att.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(2.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xCC000000))
                                                    .clickable { pendingAttachments.removeAt(index) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Lucide.X,
                                                    contentDescription = "Remove attachment",
                                                    tint = Color(0xFFE3E3E3),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF1A1B1E)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = att.displayName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color(0xFFE3E3E3),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 140.dp)
                                                )
                                                Icon(
                                                    Lucide.X,
                                                    contentDescription = "Remove attachment",
                                                    tint = Color(0xFF8E918F),
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clickable { pendingAttachments.removeAt(index) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            factory = { ctx ->
                                io.github.rosemoe.sora.widget.CodeEditor(ctx).apply {
                                    editorRef = this
                                    layoutParams = android.view.ViewGroup.LayoutParams(
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    isLineNumberEnabled = false
                                    setDividerWidth(0f)
                                    setLineNumberMarginLeft(0f)
                                    setDividerMargin(0f, 0f)
                                    isWordwrap = true
                                    setTextSize(15f)
                                    setLineSpacing(2f, 1.2f)
                                    colorScheme = io.github.rosemoe.sora.widget.schemes.EditorColorScheme().apply {
                                        setColor(
                                            io.github.rosemoe.sora.widget.schemes.EditorColorScheme.WHOLE_BACKGROUND,
                                            android.graphics.Color.parseColor("#0E0F12")
                                        )
                                        setColor(
                                            io.github.rosemoe.sora.widget.schemes.EditorColorScheme.TEXT_NORMAL,
                                            android.graphics.Color.parseColor("#E3E3E3")
                                        )
                                        setColor(
                                            io.github.rosemoe.sora.widget.schemes.EditorColorScheme.CURRENT_LINE,
                                            android.graphics.Color.parseColor("#0E0F12")
                                        )
                                        setColor(
                                            io.github.rosemoe.sora.widget.schemes.EditorColorScheme.SELECTION_INSERT,
                                            android.graphics.Color.parseColor("#A8C7FA")
                                        )
                                        setColor(
                                            io.github.rosemoe.sora.widget.schemes.EditorColorScheme.SELECTION_HANDLE,
                                            android.graphics.Color.parseColor("#A8C7FA")
                                        )
                                    }
                                    setText(editDraft)
                                }
                            }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showAttachSheet = true },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Lucide.Plus,
                                    contentDescription = "Attach",
                                    tint = Color(0xFFE3E3E3),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            FilledIconButton(
                                onClick = {
                                    val updated = editorRef?.text?.toString() ?: editDraft
                                    viewModel.editMessage(msg.id, updated)
                                    isEditExpanded = false
                                    editingMessage = null
                                },
                                colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFF1B3A6B),
                                    contentColor = Color(0xFFA8C7FA)
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Icon(
                                    Lucide.ArrowUp,
                                    contentDescription = "Send",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renamingConv?.let { conv ->
        var titleDraft by remember(conv.id) { mutableStateOf(conv.title) }
        AlertDialog(
            containerColor = Color(0xFF121316),
            onDismissRequest = { renamingConv = null },
            title = { Text("Rename Chat", color = Color(0xFFE3E3E3)) },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color(0xFFE3E3E3),
                        unfocusedTextColor = Color(0xFFE3E3E3),
                        focusedBorderColor = Color(0xFF3A4254),
                        unfocusedBorderColor = Color(0xFF232426)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameConversation(conv.id, titleDraft)
                        renamingConv = null
                    }
                ) {
                    Text("Save", color = Color(0xFFA8C7FA))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingConv = null }) {
                    Text("Cancel", color = Color(0xFF8E918F))
                }
            }
        )
    }

    AnimatedVisibility(
        visible = showTerminal,
        enter = slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180))
    ) {
        ProotTerminalScreen(
            conversationId = viewModel.activeConversationId ?: 0L,
            mountAndroidDirs = viewModel.mountAndroidDirs,
            onDismiss = { showTerminal = false }
        )
    }

    AnimatedVisibility(
        visible = showSettings,
        enter = if (isLandscapePanel) {
            slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(220))
        } else {
            slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220))
        },
        exit = if (isLandscapePanel) {
            slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(180))
        } else {
            slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180))
        }
    ) {
        if (isLandscapePanel) {
            // Settings lives in the same left panel as the drawer. The chat is
            // pushed to the right (via chatPushDp) and stays fully functional.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxHeight()
                    .width(panelWidthDp)
                    .background(Color(0xFF000000))
            ) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { showSettings = false },
                    requestedPage = settingsRequestedPage,
                    tutorialAnchors = tutorialAnchors
                )
            }
        } else {
            SettingsScreen(
                viewModel = viewModel,
                onBack = { showSettings = false },
                requestedPage = settingsRequestedPage,
                tutorialAnchors = tutorialAnchors
            )
        }
    }

    if (viewModel.showTutorial) {
        BackHandler { finishTutorial() }
        TutorialOverlay(
            stepIndex = tutorialStep,
            anchors = tutorialAnchors,
            onNext = { advanceTutorial() },
            onSkip = { finishTutorial() }
        )
    }

    }
    }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    conversationId: Long,
    isStreaming: Boolean,
    isLastMessage: Boolean,
    enableReasoning: Boolean,
    useGeminiStyle: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRegen: () -> Unit,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onFollowupClick: (String) -> Unit,
    onOpenArtifact: (java.io.File, String) -> Unit
) {
    val isUser = message.role == "user"
    val interactionSource = remember { MutableInteractionSource() }
    var showCopyMenu by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            ),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            val (cleanUserText, userAttachments) = remember(message.id, message.content) {
                parseUserAttachments(message.content)
            }
            val imageAttachments = remember(userAttachments) {
                userAttachments.filter { isImagePath(it) }
            }
            val fileChips = remember(userAttachments) {
                userAttachments.filter { !isImagePath(it) }
            }
            val context = LocalContext.current
            if (message.imagesBase64.isNotEmpty() || imageAttachments.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.imagesBase64.isNotEmpty()) {
                        items(
                            items = message.imagesBase64,
                            contentType = { "sent_thumb" }
                        ) { b64 ->
                            val bmp = remember(b64) { ThumbnailCache.get(b64) }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Sent image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                        }
                    } else {
                        items(
                            items = imageAttachments,
                            contentType = { "sent_thumb_file" }
                        ) { path ->
                            val bmpState = produceState<ImageBitmap?>(initialValue = null, path, conversationId) {
                                value = withContext(Dispatchers.IO) {
                                    val file = com.shado.localai.tools.AlpineSandbox.resolveArtifactFile(
                                        context,
                                        conversationId,
                                        path
                                    )
                                    if (file.exists()) ThumbnailCache.getFile(file) else null
                                }
                            }
                            val bmp = bmpState.value
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Sent image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                        }
                    }
                }
            }
            if (fileChips.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = fileChips,
                        contentType = { "sent_file" }
                    ) { path ->
                        val fileName = path.substringAfterLast('/')
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1E1F20),
                            modifier = Modifier.clickable {
                                val resolved = com.shado.localai.tools.AlpineSandbox.resolveArtifactFile(
                                    context,
                                    conversationId,
                                    path
                                )
                                if (resolved.exists()) {
                                    onOpenArtifact(resolved, path)
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Lucide.FileText,
                                    contentDescription = null,
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE3E3E3),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (cleanUserText.isNotBlank()) {
                var isUserTextExpanded by remember(message.id) { mutableStateOf(false) }
                var isLongUserText by remember(message.id, cleanUserText) { mutableStateOf(false) }
                val expandChevronRot = animateFloatAsState(
                    targetValue = if (isUserTextExpanded) 180f else 0f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    label = "userExpandRot"
                )

                Surface(
                    color = Color(0xFF1E1F20),
                    contentColor = Color(0xFFE3E3E3),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = cleanUserText,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = if (isUserTextExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { res ->
                                if (res.hasVisualOverflow) isLongUserText = true
                            },
                            modifier = Modifier.padding(
                                end = if (isLongUserText && !isUserTextExpanded) 34.dp else 0.dp,
                                bottom = if (isLongUserText && isUserTextExpanded) 28.dp else 0.dp
                            )
                        )
                        if (isLongUserText) {
                            Surface(
                                onClick = { isUserTextExpanded = !isUserTextExpanded },
                                shape = CircleShape,
                                color = Color(0xFF2B2D32),
                                modifier = Modifier.align(Alignment.BottomEnd)
                            ) {
                                Icon(
                                    Lucide.ChevronDown,
                                    contentDescription = if (isUserTextExpanded) "Collapse" else "Expand",
                                    tint = Color(0xFFA8C7FA),
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .size(14.dp)
                                        .graphicsLayer {
                                            rotationZ = expandChevronRot.value
                                        }
                                )
                            }
                        }
                    }
                }
            }
        } else if (message.isError) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1A1B1E),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
                Text(
                    text = "This request failed",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF8E918F),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        } else if (isStreaming && message.content.isEmpty()) {
            if (enableReasoning) {
                ThinkingIndicator(
                    thinking = message.thinking,
                    toolLogs = message.toolLogs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            } else {
                ThreeDotsCrossingLoader(
                    modifier = Modifier
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .size(28.dp)
                )
                if (message.toolLogs.isNotEmpty()) {
                    ReasoningBuffer(
                        thinking = "",
                        toolLogs = message.toolLogs,
                        autoScroll = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            val hasThinking = enableReasoning && message.thinking.isNotBlank()
            val hasTools = message.toolLogs.isNotEmpty()
            if (hasThinking || hasTools) {
                var showThought by remember(message.id) { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    val thoughtLabel = buildString {
                        if (hasThinking) {
                            append(if (showThought) "Hide thought" else "Thought")
                            if (message.thoughtSeconds > 0) append(" • ${message.thoughtSeconds}s")
                            if (hasTools) {
                                val n = message.toolLogs.size
                                append(" • $n ${if (n == 1) "tool" else "tools"}")
                            }
                        } else {
                            val n = message.toolLogs.size
                            append(if (showThought) "Hide tools" else "$n ${if (n == 1) "tool" else "tools"}")
                        }
                    }
                    Text(
                        text = thoughtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6E7175),
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { showThought = !showThought }
                            .padding(vertical = 4.dp)
                    )
                    AnimatedVisibility(visible = showThought) {
                        ReasoningBuffer(
                            thinking = if (hasThinking) message.thinking else "",
                            toolLogs = message.toolLogs,
                            autoScroll = false,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            }
            MarkdownLatexText(
                markdown = message.content,
                isStreaming = isStreaming,
                useGeminiStyle = useGeminiStyle,
                conversationId = conversationId,
                onOpenArtifact = onOpenArtifact,
                onTap = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(visible = isExpanded) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .combinedClickable(
                                onClick = onCopy,
                                onLongClick = { showCopyMenu = true }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Lucide.Copy,
                            contentDescription = "Copy",
                            tint = Color(0xFF8E918F),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showCopyMenu,
                        onDismissRequest = { showCopyMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copy Response") },
                            onClick = {
                                showCopyMenu = false
                                clipboardManager.setText(AnnotatedString(message.content))
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy Reasoning") },
                            enabled = message.thinking.isNotBlank(),
                            onClick = {
                                showCopyMenu = false
                                clipboardManager.setText(
                                    AnnotatedString(buildReasoningExport(message, includeTools = false))
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copy Reasoning + Tools") },
                            enabled = message.thinking.isNotBlank() || message.toolLogs.isNotEmpty(),
                            onClick = {
                                showCopyMenu = false
                                clipboardManager.setText(
                                    AnnotatedString(buildReasoningExport(message, includeTools = true))
                                )
                            }
                        )
                    }
                }
                if (!message.isError) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Lucide.Pencil,
                            contentDescription = "Edit",
                            tint = Color(0xFF8E918F),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                IconButton(onClick = onRegen, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Lucide.RotateCcw,
                        contentDescription = "Regenerate",
                        tint = Color(0xFF8E918F),
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (!isUser && !message.isError && message.content.isNotBlank()) {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = if (isSpeaking) Lucide.Square else Lucide.Volume2,
                            contentDescription = if (isSpeaking) "Stop speaking" else "Speak",
                            tint = if (isSpeaking) Color(0xFFA8C7FA) else Color(0xFF8E918F),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (!isUser && isLastMessage && !isStreaming && !message.isError && message.followups.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 2.dp, end = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.followups.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pair.forEach { prompt ->
                            Surface(
                                onClick = { onFollowupClick(prompt) },
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF17181B),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                                        color = Color(0xFFE3E3E3),
                                        maxLines = 2
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Canvas(modifier = Modifier.size(16.dp)) {
                                        val sw = 1.6.dp.toPx()
                                        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        val p = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(size.width * 0.22f, size.height * 0.18f)
                                            lineTo(size.width * 0.22f, size.height * 0.44f)
                                            quadraticTo(
                                                size.width * 0.22f,
                                                size.height * 0.62f,
                                                size.width * 0.40f,
                                                size.height * 0.62f
                                            )
                                            lineTo(size.width * 0.80f, size.height * 0.62f)
                                            moveTo(size.width * 0.60f, size.height * 0.42f)
                                            lineTo(size.width * 0.80f, size.height * 0.62f)
                                            lineTo(size.width * 0.60f, size.height * 0.82f)
                                        }
                                        drawPath(p, color = Color(0xFFC4C7C5), style = stroke)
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

@Composable
private fun ThinkingIndicator(
    thinking: String,
    toolLogs: List<ToolLogEntry>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThreeDotsCrossingLoader(modifier = Modifier.size(28.dp))
            ShimmerThinkingText(text = extractLatestReasoningHeader(thinking))
        }
        if (thinking.isNotBlank() || toolLogs.isNotEmpty()) {
            ReasoningBuffer(thinking = thinking, toolLogs = toolLogs, autoScroll = true)
        }
    }

}
private val REASONING_HEADER_REGEX =
    Regex("""^\s*\*\*([^\n*]{2,80}?)\*\*\s*$""", RegexOption.MULTILINE)

private fun extractLatestReasoningHeader(thinking: String): String {
    if (thinking.isBlank()) return "Thinking"
    return REASONING_HEADER_REGEX.findAll(thinking)
        .lastOrNull()
        ?.groupValues
        ?.getOrNull(1)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: "Thinking"

}
@Composable
private fun ShimmerThinkingText(text: String = "Thinking") {
    val transition = rememberInfiniteTransition(label = "thinkingShimmer")
    val shimmerXState = transition.animateFloat(
        initialValue = -180f,
        targetValue = 420f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )

    var currentText by remember { mutableStateOf(text) }
    var previousText by remember { mutableStateOf<String?>(null) }
    val sweepAnim = remember { androidx.compose.animation.core.Animatable(1f) }

    LaunchedEffect(text) {
        if (text != currentText) {
            previousText = currentText
            currentText = text
            sweepAnim.snapTo(0f)
            sweepAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
            )
            previousText = null
        }
    }

    val sweep = sweepAnim.value
    Box(modifier = Modifier.animateContentSize(animationSpec = tween(260))) {
        val outgoing = previousText
        if (outgoing != null && sweep < 1f) {
            Text(
                text = outgoing,
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFF6E7175),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val w = size.width.coerceAtLeast(1f)
                        val feather = w * 0.25f
                        val edge = (w + feather) * sweep - feather * 0.5f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.White),
                                startX = edge - feather * 0.5f,
                                endX = edge + feather * 0.5f
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )
        }

        Text(
            text = currentText,
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFF6E7175),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val x = shimmerXState.value
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFFFFFF),
                                Color.Transparent
                            ),
                            start = Offset(x, 0f),
                            end = Offset(x + 140f, 0f)
                        ),
                        blendMode = BlendMode.SrcAtop
                    )
                    if (sweep < 1f) {
                        val w = size.width.coerceAtLeast(1f)
                        val feather = w * 0.25f
                        val edge = (w + feather) * sweep - feather * 0.5f
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.White, Color.Transparent),
                                startX = edge - feather * 0.5f,
                                endX = edge + feather * 0.5f
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
        )
    }

}
private sealed interface ReasoningTimelineItem {
    data class TextPart(val text: String) : ReasoningTimelineItem
    data class ToolPart(val entry: ToolLogEntry) : ReasoningTimelineItem

}
private fun xmlEscapeText(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private fun xmlEscapeAttr(s: String): String =
    xmlEscapeText(s).replace("\"", "&quot;").replace("\n", " ").replace("\r", " ")

private fun toolExportBlock(entry: ToolLogEntry): String {
    val (name, attrName) = when (entry.icon) {
        "globe" -> "web_search" to "query"
        "clock" -> "wait" to "detail"
        "terminal" -> "run_command" to "command"
        else -> "tool" to "detail"
    }
    val attrs = mutableListOf("label=\"${xmlEscapeAttr(entry.label)}\"")
    val detail = entry.detail.trim()
    if (detail.isNotEmpty()) attrs.add("$attrName=\"${xmlEscapeAttr(detail)}\"")
    return "<tool $name ${attrs.joinToString(" ")}>\n${xmlEscapeText(entry.output.trim())}\n</tool>"

/**
 * Exports a message for copy: reasoning (optionally with interleaved tool
 * calls/outputs as XML) followed by the markdown response.
 * <reasoning_start> … </reasoning_stop>\n\n<response markdown>
 */
}
private fun buildReasoningExport(message: ChatMessage, includeTools: Boolean): String {
    val thinking = message.thinking
    val hasTools = includeTools && message.toolLogs.isNotEmpty()
    if (thinking.isBlank() && !hasTools) return message.content
    val sb = StringBuilder()
    sb.append("<reasoning_start>\n")
    if (!hasTools) {
        sb.append(thinking.trim()).append("\n")
    } else {
        var cursor = 0
        for (entry in message.toolLogs) {
            val rel = if (entry.thinkOffset < 0) cursor
            else entry.thinkOffset.coerceIn(cursor, thinking.length)
            if (rel > cursor) {
                val slice = thinking.substring(cursor, rel).trim()
                if (slice.isNotEmpty()) sb.append(slice).append("\n")
            }
            sb.append(toolExportBlock(entry)).append("\n")
            cursor = rel
        }
        if (cursor < thinking.length) {
            val tail = thinking.substring(cursor).trim()
            if (tail.isNotEmpty()) sb.append(tail).append("\n")
        }
    }
    sb.append("</reasoning_stop>\n\n")
    sb.append(message.content)
    return sb.toString()

}
@Composable
internal fun ReasoningBuffer(
    thinking: String,
    toolLogs: List<ToolLogEntry>,
    autoScroll: Boolean,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val items = remember(thinking, toolLogs, autoScroll) {
        val trimStart = if (autoScroll && thinking.length > 4000) {
            val cut = thinking.indexOf('\n', thinking.length - 4000)
            if (cut > 0) cut + 1 else (thinking.length - 4000)
        } else {
            0
        }
        val visibleText = if (trimStart > 0) thinking.substring(trimStart) else thinking

        if (toolLogs.isEmpty()) {
            if (visibleText.isNotBlank()) listOf(ReasoningTimelineItem.TextPart(visibleText)) else emptyList()
        } else {
            val out = mutableListOf<ReasoningTimelineItem>()
            var cursor = 0
            for (entry in toolLogs) {
                if (entry.thinkOffset >= 0 && entry.thinkOffset < trimStart) continue
                val relOffset = if (entry.thinkOffset < 0) 0 else (entry.thinkOffset - trimStart).coerceIn(cursor, visibleText.length)
                if (relOffset > cursor) {
                    val slice = visibleText.substring(cursor, relOffset).trim()
                    if (slice.isNotEmpty()) out.add(ReasoningTimelineItem.TextPart(slice))
                }
                out.add(ReasoningTimelineItem.ToolPart(entry))
                cursor = relOffset
            }
            if (cursor < visibleText.length) {
                val tail = visibleText.substring(cursor).trim()
                if (tail.isNotEmpty()) out.add(ReasoningTimelineItem.TextPart(tail))
            }
            out
        }
    }

    if (autoScroll) {
        LaunchedEffect(scrollState.maxValue) {
            scrollState.animateScrollTo(
                value = scrollState.maxValue,
                animationSpec = tween(durationMillis = 120, easing = LinearEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 266.dp) // ~14 lines
            .drawBehind {
                drawLine(
                    color = Color(0xFF3A4254),
                    start = Offset(7.dp.toPx(), 2.dp.toPx()),
                    end = Offset(7.dp.toPx(), size.height - 2.dp.toPx()),
                    strokeWidth = 2.dp.toPx()
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState, enabled = !autoScroll)
                .padding(vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                when (item) {
                    is ReasoningTimelineItem.TextPart -> {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8E918F),
                            modifier = Modifier.padding(start = 20.dp)
                        )
                    }
                    is ReasoningTimelineItem.ToolPart -> {
                        val entry = item.entry
                        var expanded by remember(entry) { mutableStateOf(false) }
                        val hasBody = !autoScroll && (entry.detail.isNotBlank() || entry.output.isNotBlank())
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable(
                                        enabled = hasBody,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { expanded = !expanded }
                                    .padding(vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier.width(20.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Icon(
                                        when (entry.icon) {
                                            "globe" -> Lucide.Globe
                                            "clock" -> Lucide.Clock
                                            else -> Lucide.Terminal
                                        },
                                        contentDescription = null,
                                        tint = Color(0xFFA8C7FA),
                                        modifier = Modifier
                                            .offset(x = 0.5.dp)
                                            .background(Color.Black)
                                            .padding(vertical = 1.dp)
                                            .size(13.dp)
                                    )
                                }
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFC4C7C5),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (hasBody) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Lucide.ChevronDown,
                                        contentDescription = if (expanded) "Collapse" else "Expand",
                                        tint = Color(0xFF6E7175),
                                        modifier = Modifier
                                            .size(12.dp)
                                            .graphicsLayer { rotationZ = if (expanded) 180f else 0f }
                                    )
                                }
                            }
                            val isLiveRunning = autoScroll && entry.label.startsWith("Running ") && entry.output.isNotBlank()
                            if (isLiveRunning) {
                                val tailLines = remember(entry.output) {
                                    entry.output.lines().takeLast(5).joinToString("\n")
                                }
                                Text(
                                    text = tailLines,
                                    // Outputs at 0.8x the reasoning text size so
                                    // long-running output fits without crowding.
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = MaterialTheme.typography.bodySmall.fontSize * 0.8f,
                                        lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 0.8f
                                    ),
                                    color = Color(0xFF8E918F),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, top = 2.dp, bottom = 4.dp)
                                )
                            }
                            AnimatedVisibility(visible = expanded && hasBody) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, top = 2.dp, bottom = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (entry.detail.isNotBlank()) {
                                        Text(
                                            text = entry.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFE3E3E3)
                                        )
                                    }
                                    if (entry.output.isNotBlank()) {
                                        Text(
                                            text = entry.output,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = MaterialTheme.typography.bodySmall.fontSize * 0.8f,
                                                lineHeight = MaterialTheme.typography.bodySmall.lineHeight * 0.8f
                                            ),
                                            color = Color(0xFF8E918F)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF000000),
                            Color(0xCC000000),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xCC000000),
                            Color(0xFF000000)
                        )
                    )
                )
        )
    }

}
@Composable
private fun ThreeDotsCrossingLoader(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dotsLoader")
    val uState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "u"
    )
    val vx = remember { FloatArray(3) }
    val vy = remember { FloatArray(3) }
    val lx = remember { FloatArray(3) }

    fun easeInOut(t: Float): Float =
        if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) / 2f

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    Canvas(modifier = modifier) {
        val u = uState.value
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.27f
        val baseDotR = size.minDimension * 0.085f

        vx[0] = 0f; vx[1] = r * 0.866f; vx[2] = -r * 0.866f
        vy[0] = -r; vy[1] = r * 0.5f; vy[2] = r * 0.5f
        lx[0] = -r; lx[1] = 0f; lx[2] = r

        for (i in 0 until 3) {
            var x: Float
            var y: Float
            var scale = 1f
            var alpha = 1f

            if (u < 0.34f) {
                val p = (u / 0.34f) * 3f
                val step = p.toInt().coerceAtMost(2)
                val f = easeInOut(p - step)
                val fromIdx = (i + step) % 3
                val toIdx = (i + step + 1) % 3
                x = lerp(vx[fromIdx], vx[toIdx], f)
                y = lerp(vy[fromIdx], vy[toIdx], f)
                val s = kotlin.math.sin(Math.PI * f).toFloat()
                scale = 1f - 0.14f * s
                alpha = 0.78f + 0.22f * (1f - s)
            } else if (u < 0.64f) {
                val q = (u - 0.34f) / 0.30f
                val k = kotlin.math.cos(2.0 * Math.PI * q).toFloat()
                x = vx[i] * k
                y = vy[i] * k
                val dist = kotlin.math.abs(k)
                scale = 0.68f + 0.32f * dist
                alpha = 0.6f + 0.4f * dist
            } else {
                val w = (u - 0.64f) / 0.36f
                val blend = when {
                    w < 0.2f -> easeInOut(w / 0.2f)
                    w > 0.8f -> easeInOut((1f - w) / 0.2f)
                    else -> 1f
                }
                val baseX = lerp(vx[i], lx[i], blend)
                val baseY = lerp(vy[i], 0f, blend)
                val amp = r * 0.54f * blend
                val wave = kotlin.math.sin(w * Math.PI * 4.0 - i * 0.9).toFloat()
                x = baseX
                y = baseY + wave * amp
                scale = 0.9f + 0.12f * kotlin.math.abs(wave)
                alpha = 0.8f + 0.2f * (1f - kotlin.math.abs(wave) * 0.5f)
            }

            drawCircle(
                color = Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
                radius = baseDotR * scale,
                center = Offset(cx + x, cy + y)
            )
        }
    }

}
private object ThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(24)

    fun get(b64: String): ImageBitmap? {
        val key = b64.hashCode().toString() + "_" + b64.length
        cache.get(key)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            var sample = 1
            while (opts.outWidth / sample > 256 || opts.outHeight / sample > 256) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)?.asImageBitmap()?.also {
                cache.put(key, it)
            }
        }.getOrNull()
    }

    fun getFile(file: java.io.File): ImageBitmap? {
        val key = "file_${file.absolutePath}_${file.lastModified()}"
        cache.get(key)?.let { return it }
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > 256 || opts.outHeight / sample > 256) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()?.also {
                cache.put(key, it)
            }
        }.getOrNull()
    }

}
internal fun isImagePath(path: String): Boolean =
    path.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif")

private val ATTACHMENT_TAG_REGEX = Regex("<attachment>(.*?)</attachment>")

private fun parseUserAttachments(raw: String): Pair<String, List<String>> {
    val paths = ATTACHMENT_TAG_REGEX.findAll(raw).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
    val clean = ATTACHMENT_TAG_REGEX.replace(raw, "").trim()
    return clean to paths

}
private data class PendingAttachment(
    val displayName: String,
    val path: String,
    val imageBase64: String? = null,
    val thumb: ImageBitmap? = null
)

private fun resolveUriFileName(context: android.content.Context, uri: Uri): String {
    var name: String? = null
    runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0)
        }
    }
    val raw = name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    return (raw ?: "attachment_${System.currentTimeMillis()}").replace(Regex("[/\\\\]"), "_")

}
private fun saveUriToArtifact(
    context: android.content.Context,
    uri: Uri,
    conversationId: Long,
    enableSandbox: Boolean,
    encodeImage: Boolean
): PendingAttachment? {
    return runCatching {
        val fileName = resolveUriFileName(context, uri)
        val folderName = fileName.substringBeforeLast('.').ifBlank { fileName }
        val artRoot = com.shado.localai.tools.AlpineSandbox.artifactDir(context, conversationId)
        val targetDir = java.io.File(artRoot, folderName).apply { mkdirs() }
        val destFile = java.io.File(targetDir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            destFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return null

        val mime = context.contentResolver.getType(uri).orEmpty()
        val isImg = mime.startsWith("image/") || fileName.lowercase().substringAfterLast('.', "") in setOf("png", "jpg", "jpeg", "webp", "gif")
        val encoded = if (isImg) encodeImageFile(destFile, encodeImage) else null
        val path = if (enableSandbox) "/artifacts/$folderName/$fileName" else destFile.absolutePath
        PendingAttachment(
            displayName = fileName,
            path = path,
            imageBase64 = encoded?.first,
            thumb = encoded?.second
        )
    }.getOrNull()

}
private fun saveBitmapToArtifact(
    context: android.content.Context,
    bitmap: Bitmap,
    conversationId: Long,
    enableSandbox: Boolean,
    encodeImage: Boolean
): PendingAttachment? {
    return runCatching {
        val ts = System.currentTimeMillis()
        val folderName = "camera_$ts"
        val fileName = "$folderName.png"
        val artRoot = com.shado.localai.tools.AlpineSandbox.artifactDir(context, conversationId)
        val targetDir = java.io.File(artRoot, folderName).apply { mkdirs() }
        val destFile = java.io.File(targetDir, fileName)
        destFile.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        val encoded = encodeImageFile(destFile, encodeImage)
        val path = if (enableSandbox) "/artifacts/$folderName/$fileName" else destFile.absolutePath
        PendingAttachment(
            displayName = fileName,
            path = path,
            imageBase64 = encoded?.first,
            thumb = encoded?.second
        )
    }.getOrNull()

}
private fun encodeImageFile(file: java.io.File, includeBase64: Boolean): Pair<String?, ImageBitmap>? {
    return runCatching {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val maxDim = 1024
        val scale = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
        } else {
            raw
        }
        val b64 = if (includeBase64) encodeScaledBitmapToBase64(scaled) else null
        b64 to scaled.asImageBitmap()
    }.getOrNull()

}
private fun encodeScaledBitmapToBase64(scaled: Bitmap): String {
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

}
internal fun encodeImageFileToBase64(file: java.io.File): String? =
    encodeImageFile(file, includeBase64 = true)?.first

@Composable
private fun TerminalExtraKey(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (active) Color(0xFF1B3A6B) else Color(0xFF1E1F20)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
            ),
            color = if (active) Color(0xFFA8C7FA) else Color(0xFFE3E3E3),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }

}
@Composable
private fun ProotTerminalScreen(
    conversationId: Long,
    mountAndroidDirs: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    var restartKey by remember { mutableIntStateOf(0) }
    var sessionFinished by remember { mutableStateOf(false) }
    var sessionError by remember { mutableStateOf<String?>(null) }
    val terminalViewRef = remember { mutableStateOf<TerminalView?>(null) }

    // Termux TerminalSessionClient: session callbacks arrive on the main thread.
    val sessionClient = remember {
        object : TerminalSessionClient {
            override fun onTextChanged(session: TerminalSession) {
                terminalViewRef.value?.onScreenUpdated()
            }

            override fun onTitleChanged(session: TerminalSession) = Unit

            override fun onSessionFinished(session: TerminalSession) {
                sessionFinished = true
            }

            override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
                if (text.isNullOrEmpty()) return
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("terminal", text))
            }

            override fun onPasteTextFromClipboard(session: TerminalSession?) = Unit
            override fun onBell(session: TerminalSession) = Unit
            override fun onColorsChanged(session: TerminalSession) = Unit
            override fun onTerminalCursorStateChange(state: Boolean) = Unit
            override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
            override fun getTerminalCursorStyle(): Int? = null
            override fun logError(tag: String?, message: String?) { Log.e(tag ?: "Terminal", message ?: "") }
            override fun logWarn(tag: String?, message: String?) { Log.w(tag ?: "Terminal", message ?: "") }
            override fun logInfo(tag: String?, message: String?) { Log.i(tag ?: "Terminal", message ?: "") }
            override fun logDebug(tag: String?, message: String?) { Log.d(tag ?: "Terminal", message ?: "") }
            override fun logVerbose(tag: String?, message: String?) { Log.v(tag ?: "Terminal", message ?: "") }
            override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {
                Log.e(tag ?: "Terminal", message ?: "", e)
            }
            override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag ?: "Terminal", "", e) }
        }
    }

    // Sticky Ctrl for the extra-keys strip: TerminalView polls readControlKey()
    // per code point; cleared in onCodePoint after the captured char is sent.
    val ctrlHeld = remember { mutableStateOf(false) }

    val viewClient = remember {
        object : TerminalViewClient {
            override fun onScale(scale: Float): Float = scale.coerceIn(0.5f, 3f)
            override fun onSingleTapUp(e: MotionEvent?) = Unit
            override fun shouldBackButtonBeMappedToEscape(): Boolean = false
            override fun shouldEnforceCharBasedInput(): Boolean = false
            override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
            override fun isTerminalViewSelected(): Boolean = true
            override fun copyModeChanged(copyMode: Boolean) = Unit
            override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TerminalSession?): Boolean = false
            override fun onKeyUp(keyCode: Int, e: KeyEvent?): Boolean = keyCode == KeyEvent.KEYCODE_BACK
            override fun onLongPress(event: MotionEvent?): Boolean = false
            override fun readControlKey(): Boolean = ctrlHeld.value
            override fun readAltKey(): Boolean = false
            override fun readShiftKey(): Boolean = false
            override fun readFnKey(): Boolean = false
            override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession?): Boolean {
                // TerminalView already captured ctrlActive into its local before
                // calling us, so clearing here only affects the next character.
                if (ctrlHeld.value) ctrlHeld.value = false
                return false
            }
            override fun onEmulatorSet() {
                // Grey terminal theme. Cell styles store color indices, and the
                // renderer resolves them through mColors at draw time, so this
                // recolors already-written cells too.
                terminalViewRef.value?.mEmulator?.mColors?.let { colors ->
                    colors.mCurrentColors[TextStyle.COLOR_INDEX_BACKGROUND] = 0xFF424242.toInt()
                    colors.mCurrentColors[TextStyle.COLOR_INDEX_FOREGROUND] = 0xFFF1F1F1.toInt()
                    colors.mCurrentColors[TextStyle.COLOR_INDEX_CURSOR] = 0xFFA8C7FA.toInt()
                }
            }
            override fun logError(tag: String?, message: String?) { Log.e(tag ?: "TerminalView", message ?: "") }
            override fun logWarn(tag: String?, message: String?) { Log.w(tag ?: "TerminalView", message ?: "") }
            override fun logInfo(tag: String?, message: String?) { Log.i(tag ?: "TerminalView", message ?: "") }
            override fun logDebug(tag: String?, message: String?) { Log.d(tag ?: "TerminalView", message ?: "") }
            override fun logVerbose(tag: String?, message: String?) { Log.v(tag ?: "TerminalView", message ?: "") }
            override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {
                Log.e(tag ?: "TerminalView", message ?: "", e)
            }
            override fun logStackTrace(tag: String?, e: Exception?) { Log.e(tag ?: "TerminalView", "", e) }
        }
    }

    // One real PTY session per dialog (restartKey recreates it): the session
    // process is the proot-wrapped interactive Alpine shell, so TerminalView
    // renders live colored output, cursor redraws and scrollback itself.
    val session: TerminalSession? = remember(restartKey) {
        sessionFinished = false
        sessionError = null
        runCatching {
            ToolDaemon.ensureInit(context)
            if (!AlpineSandbox.isInstalled(context)) {
                sessionError = "Alpine sandbox is not installed yet. Finish sandbox setup first."
                null
            } else {
                val interactiveCmd = AlpineSandbox.wrapCommand(
                    rawCommand = "",
                    guestWorkDir = "/root",
                    mountAndroidDirs = mountAndroidDirs,
                    enableNetworking = true,
                    conversationId = conversationId,
                    interactive = true
                )
                TerminalSession(
                    "/system/bin/sh",
                    ToolDaemon.homeDir.absolutePath,
                    // Args must include argv[0]: JNI execvp()s with this array as-is,
                    // and a leading "-c" is parsed as a login-shell flag, which makes
                    // the script string get treated as a filename (ENOENT).
                    arrayOf("/system/bin/sh", "-c", interactiveCmd),
                    arrayOf(
                        "TERM=xterm-256color",
                        "HOME=/root",
                        "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
                    ),
                    java.lang.Integer.valueOf(4096),
                    sessionClient
                )
            }
        }.onFailure { sessionError = "Failed to start terminal: ${it.message}" }.getOrNull()
    }

    DisposableEffect(session) {
        onDispose { session?.finishIfRunning() }
    }

    // Type directly into the terminal (Termux-style): focus the view and bring
    // up the keyboard as soon as the session/screen is ready.
    LaunchedEffect(session) {
        if (session == null) return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        terminalViewRef.value?.let { view ->
            view.requestFocus()
            val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(view, 0)
        }
    }

    // Full-screen terminal page (not a popup dialog), mirroring the Settings
    // overlay: black chrome with an edge-to-edge grey TerminalView.
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF000000)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Lucide.ArrowLeft, contentDescription = "Back", tint = Color(0xFFE3E3E3))
                }
                Icon(Lucide.Terminal, contentDescription = null, tint = Color(0xFFA8C7FA), modifier = Modifier.size(18.dp))
                Text(
                    text = "Alpine Terminal",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE3E3E3),
                    modifier = Modifier.padding(start = 10.dp).weight(1f)
                )
                if (sessionFinished) {
                    TextButton(onClick = { restartKey++ }) {
                        Text("Restart", color = Color(0xFFA8C7FA))
                    }
                }
            }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF424242))
                        .navigationBarsPadding()
                        .padding(8.dp)
                ) {
                    if (session != null) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                TerminalView(ctx, null).apply {
                                    // Programmatic TerminalViews are not focusable by
                                    // default (Termux sets this in XML); without it taps
                                    // can't focus the view and the IME never targets it.
                                    isFocusable = true
                                    isFocusableInTouchMode = true
                                    setTerminalViewClient(viewClient)
                                    // Renderer must exist before attachSession/updateSize reads font metrics.
                                    setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 13f, ctx.resources.displayMetrics).toInt().coerceAtLeast(8))
                                    setBackgroundColor(android.graphics.Color.parseColor("#424242"))
                                    attachSession(session)
                                    terminalViewRef.value = this
                                }
                            },
                            update = { view ->
                                terminalViewRef.value = view
                                if (view.getCurrentSession() !== session) view.attachSession(session)
                            }
                        )
                    } else {
                        Text(
                            text = sessionError ?: "Terminal unavailable.",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = Color(0xFFE3E3E3),
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                }
                // Termux-style extra keys: no separate command line — typing goes
                // straight into TerminalView. This strip only sends the keys a
                // soft keyboard can't: Esc/Tab/sticky Ctrl/arrows/Home/End/PgUp/PgDn/^C.
                if (session != null && !sessionFinished) {
                    fun arrowKey(normal: String, app: String): String =
                        if (terminalViewRef.value?.mEmulator?.isCursorKeysApplicationMode() == true) app else normal

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF000000))
                            .imePadding()
                            .navigationBarsPadding()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TerminalExtraKey("ESC") { session.write("\u001B") }
                        TerminalExtraKey("TAB") { session.write("\t") }
                        TerminalExtraKey("CTRL", active = ctrlHeld.value) { ctrlHeld.value = !ctrlHeld.value }
                        TerminalExtraKey("↑") { session.write(arrowKey("\u001B[A", "\u001BOA")) }
                        TerminalExtraKey("↓") { session.write(arrowKey("\u001B[B", "\u001BOB")) }
                        TerminalExtraKey("←") { session.write(arrowKey("\u001B[D", "\u001BOD")) }
                        TerminalExtraKey("→") { session.write(arrowKey("\u001B[C", "\u001BOC")) }
                        TerminalExtraKey("HOME") { session.write(arrowKey("\u001B[H", "\u001BOH")) }
                        TerminalExtraKey("END") { session.write(arrowKey("\u001B[F", "\u001BOF")) }
                        TerminalExtraKey("PGUP") { session.write("\u001B[5~") }
                        TerminalExtraKey("PGDN") { session.write("\u001B[6~") }
                        TerminalExtraKey("^C") { session.write("\u0003") }
                    }
                }
        }
    }


}
