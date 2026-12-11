package com.shado.localai.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val TutorialCard = Color(0xFF1A73E8)
private val TutorialBody = Color(0xFFEAF2FF)
private val TutorialScrim = Color(0x22000000)

/** Records the on-screen bounds of tutorial targets (in root/window coordinates). */
class TutorialAnchorRegistry {
    val rects = mutableStateMapOf<String, Rect>()

    fun modifier(id: String): Modifier = Modifier.onGloballyPositioned { coords ->
        rects[id] = coords.boundsInRoot()
    }
}

private data class TutorialStep(
    val title: String,
    val body: String,
    val anchorId: String,
    /** true: bubble sits below the target and the tail points up; false: above, tail down. */
    val belowTarget: Boolean,
    /** Where along the target (0f..1f of its width) the arrow should aim. */
    val pointFraction: Float = 0.5f
)

private val tutorialSteps = listOf(
    TutorialStep(
        title = "Start with the menu",
        body = "New chats, recent conversations and Settings all live here. Tap OK and the menu will open for you.",
        anchorId = "menu",
        belowTarget = true
    ),
    TutorialStep(
        title = "Open Settings",
        body = "API keys, models, voice and appearance are all under Settings. Tap OK to go there.",
        anchorId = "drawer_settings",
        belowTarget = false,
        pointFraction = 0.5f
    ),
    TutorialStep(
        title = "API Management",
        body = "Add your AI providers here — OpenAI, Anthropic, Google or any OpenAI-compatible endpoint. Each provider keeps its own API key.",
        anchorId = "api_management",
        belowTarget = true,
        pointFraction = 0.5f
    ),
    TutorialStep(
        title = "Add an API",
        body = "Tap Add API, choose a provider and paste its key. You can add several providers and switch between them whenever you like.",
        anchorId = "add_api",
        belowTarget = true,
        pointFraction = 0.5f
    ),
    TutorialStep(
        title = "Choose your models",
        body = "Pick an API here to fetch and enable its models. The enabled model becomes active for new messages.",
        anchorId = "models_first_api",
        belowTarget = true,
        pointFraction = 0.5f
    ),
    TutorialStep(
        title = "Switch models anytime",
        body = "Tap the model name in the top bar to change model or provider instantly. That's the tour — have fun!",
        anchorId = "model_selector",
        belowTarget = true
    )
)

@Composable
fun TutorialOverlay(
    stepIndex: Int,
    anchors: TutorialAnchorRegistry,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val index = stepIndex.coerceIn(0, tutorialSteps.lastIndex)
    val step = tutorialSteps[index]
    val isLast = index == tutorialSteps.lastIndex
    var bubbleVisible by remember { mutableStateOf(index == 0) }
    var bubbleHeightPx by remember { mutableStateOf(0f) }

    LaunchedEffect(index) {
        // Hide the bubble while the drawer/settings panel animates in, so it
        // doesn't pop over the transition; then fade it in at the measured spot.
        if (index == 0) {
            bubbleVisible = true
        } else {
            bubbleVisible = false
            delay(1000)
            bubbleVisible = true
        }
    }

    var overlayX by remember { mutableStateOf(0f) }
    var overlayY by remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TutorialScrim)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                overlayX = pos.x
                overlayY = pos.y
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
    ) {
        val density = LocalDensity.current
        val statusTopPx = with(density) {
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
        }
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val bubbleWidthDp = minOf(340.dp, maxWidth - 28.dp)
        val bubbleWidthPx = with(density) { bubbleWidthDp.toPx() }
        val marginPx = with(density) { 14.dp.toPx() }
        val gapPx = with(density) { 15.dp.toPx() } // tail tip sits ~this far off the bubble edge
        val estHeightPx = if (bubbleHeightPx > 0f) bubbleHeightPx
            else with(density) { 200.dp.toPx() }

        // Anchor rect relative to this overlay (overlay fills the root, but be safe).
        val rawAnchor = anchors.rects[step.anchorId]
        val anchor = rawAnchor?.let {
            Rect(it.left - overlayX, it.top - overlayY, it.right - overlayX, it.bottom - overlayY)
        }
        val pointX = anchor?.let { it.left + it.width * step.pointFraction }

        val leftPx = if (pointX != null && bubbleWidthPx < maxWidthPx) {
            (pointX - bubbleWidthPx / 2f)
                .coerceIn(marginPx, (maxWidthPx - bubbleWidthPx - marginPx).coerceAtLeast(marginPx))
        } else {
            marginPx
        }
        val tailCenterPx = if (pointX != null) {
            (pointX - leftPx).coerceIn(
                with(density) { 20.dp.toPx() },
                (bubbleWidthPx - with(density) { 20.dp.toPx() }).coerceAtLeast(with(density) { 20.dp.toPx() })
            )
        } else {
            bubbleWidthPx / 2f
        }
        val topPx = when {
            anchor != null && step.belowTarget -> anchor.bottom + gapPx
            anchor != null -> (anchor.top - estHeightPx - gapPx).coerceAtLeast(marginPx)
            step.belowTarget -> statusTopPx + with(density) { 62.dp.toPx() }
            else -> (maxHeightPx - estHeightPx - with(density) { 96.dp.toPx() })
                .coerceAtLeast(marginPx)
        }

        AnimatedVisibility(
            visible = bubbleVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.offset {
                IntOffset(leftPx.roundToInt(), topPx.roundToInt())
            }
        ) {
            TutorialBubble(
                step = step,
                index = index,
                total = tutorialSteps.size,
                isLast = isLast,
                tailAtTop = step.belowTarget,
                tailCenterPx = tailCenterPx,
                bubbleWidthDp = bubbleWidthDp,
                onNext = onNext,
                onSkip = onSkip,
                onMeasuredHeight = { bubbleHeightPx = it.toFloat() }
            )
        }
    }
}

@Composable
private fun TutorialBubble(
    step: TutorialStep,
    index: Int,
    total: Int,
    isLast: Boolean,
    tailAtTop: Boolean,
    tailCenterPx: Float,
    bubbleWidthDp: androidx.compose.ui.unit.Dp,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    onMeasuredHeight: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    val tailSize = 18.dp
    val density = LocalDensity.current
    val tailSizePx = with(density) { tailSize.toPx() }
    val tailAlign = if (tailAtTop) Alignment.TopStart else Alignment.BottomStart

    Box(
        modifier = modifier.onGloballyPositioned { onMeasuredHeight(it.size.height) }
    ) {
        Box(
            modifier = Modifier
                .align(tailAlign)
                .offset {
                    IntOffset(
                        (tailCenterPx - tailSizePx / 2f).roundToInt(),
                        if (tailAtTop) (-tailSizePx / 2f).roundToInt()
                        else (tailSizePx / 2f).roundToInt()
                    )
                }
                .size(tailSize)
                .rotate(45f)
                .background(TutorialCard)
        )

        Column(
            modifier = Modifier
                .width(bubbleWidthDp)
                .shadow(18.dp, shape)
                .background(TutorialCard, shape)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STEP ${index + 1}/$total",
                    color = Color(0xFFD7E7FF),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Skip",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSkip() }
                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = step.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 24.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = step.body,
                color = TutorialBody,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(4.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onNext() }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isLast) "Done" else "OK",
                        color = Color(0xFF0B3D91),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
