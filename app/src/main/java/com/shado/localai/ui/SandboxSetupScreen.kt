package com.shado.localai.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.ui.theme.AccentPrimary
import com.shado.localai.ui.theme.AccentSecondary
import com.shado.localai.ui.theme.ErrorRed
import com.shado.localai.ui.theme.ObsidianBackground
import com.shado.localai.ui.theme.OnAccentPrimary
import com.shado.localai.ui.theme.OutlineSubtle
import com.shado.localai.ui.theme.SlateSurface
import com.shado.localai.ui.theme.SlateSurfaceVariant
import com.shado.localai.ui.theme.TextPrimary
import com.shado.localai.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class SandboxSetupPhase {
    PROMPT,
    RUNNING,
    RESULT
}

@Composable
fun SandboxSetupScreen(
    initialNetworking: Boolean,
    initialStorage: Boolean,
    onSkip: () -> Unit,
    onComplete: (networking: Boolean, storage: Boolean, success: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(SandboxSetupPhase.PROMPT) }
    var networkingEnabled by remember { mutableStateOf(initialNetworking) }
    var storageEnabled by remember { mutableStateOf(initialStorage) }
    var statusText by remember { mutableStateOf("extracting ...") }
    var testResult by remember { mutableStateOf<AlpineSandbox.SandboxTestResult?>(null) }

    fun startSetup() {
        phase = SandboxSetupPhase.RUNNING
        statusText = "extracting ..."
        testResult = null
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                AlpineSandbox.runSelfTest(
                    context = context,
                    enableNetworking = networkingEnabled,
                    mountAndroidDirs = storageEnabled
                ) { step ->
                    statusText = step
                }
            }
            testResult = res
            phase = SandboxSetupPhase.RESULT
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        when (phase) {
            SandboxSetupPhase.PROMPT -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Setup Alpine Sandbox",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "This allows the AI to use sandbox for calculation, tool usage and so on",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        SandboxToggleRow(
                            title = "Sandbox Networking",
                            subtitle = "Allow DNS and internet access inside Alpine",
                            checked = networkingEnabled,
                            onCheckedChange = { networkingEnabled = it }
                        )

                        SandboxToggleRow(
                            title = "Sandbox Storage Access",
                            subtitle = "Mount internal storage & sdcard (/storage/emulated/0)",
                            checked = storageEnabled,
                            onCheckedChange = { storageEnabled = it }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary)
                        ) {
                            Text("No", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = { startSetup() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentPrimary,
                                contentColor = OnAccentPrimary
                            )
                        ) {
                            Text("Yes", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            SandboxSetupPhase.RUNNING -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SquigglyLoadingWheel(
                        modifier = Modifier.size(64.dp),
                        color = AccentPrimary,
                        trackColor = SlateSurfaceVariant
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                WavyLinearProgress(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(10.dp)
                        .padding(bottom = 4.dp),
                    color = AccentPrimary,
                    trackColor = SlateSurfaceVariant
                )
            }

            SandboxSetupPhase.RESULT -> {
                val res = testResult
                val succeeded = res?.success == true
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (succeeded) "Setup Complete" else "Setup failed",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (succeeded) TextPrimary else ErrorRed
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusCheckRow(
                            label = "Network",
                            state = res?.networkOk
                        )
                        StatusCheckRow(
                            label = "Storage",
                            state = res?.storageOk
                        )
                    }

                    if (!succeeded && !res?.logs.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SlateSurface)
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = res?.logs.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!succeeded) {
                            OutlinedButton(
                                onClick = { startSetup() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                            ) {
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Button(
                            onClick = { onComplete(networkingEnabled, storageEnabled, succeeded) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentPrimary,
                                contentColor = OnAccentPrimary
                            )
                        ) {
                            Text(if (succeeded) "Continue" else "Continue anyway", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SandboxToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAccentPrimary,
                checkedTrackColor = AccentPrimary,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SlateSurfaceVariant
            )
        )
    }
}

@Composable
private fun StatusCheckRow(
    label: String,
    state: Boolean?
) {
    val (statusText, statusColor) = when (state) {
        true -> "OK" to AccentSecondary
        false -> "BAD" to ErrorRed
        null -> "OFF" to TextSecondary
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label :",
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = statusColor
        )
    }
}

@Composable
private fun SquigglyLoadingWheel(
    modifier: Modifier = Modifier,
    color: Color = AccentPrimary,
    trackColor: Color = SlateSurfaceVariant
) {
    val infiniteTransition = rememberInfiniteTransition(label = "squiggly")
    val phaseState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val rotationState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Canvas(modifier = modifier) {
        val phase = phaseState.value
        val rotation = rotationState.value
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = (size.minDimension / 2f) * 0.72f
        val amplitude = (size.minDimension / 2f) * 0.14f
        val lobes = 8
        val steps = 120
        val arcFraction = 0.78f
        val rotRad = Math.toRadians(rotation.toDouble()).toFloat()

        drawCircle(
            color = trackColor,
            radius = baseRadius,
            style = Stroke(width = 3.dp.toPx())
        )

        val path = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val angle = rotRad + t * (2f * PI.toFloat()) * arcFraction
            val wave = sin(lobes * (angle - rotRad) + phase * 2f) * amplitude
            val r = baseRadius + wave
            val x = cx + r * cos(angle)
            val y = cy + r * sin(angle)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun WavyLinearProgress(
    modifier: Modifier = Modifier,
    color: Color = AccentPrimary,
    trackColor: Color = SlateSurfaceVariant
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wavyLinear")
    val shiftState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shift"
    )

    Canvas(modifier = modifier) {
        val shift = shiftState.value
        val cy = size.height / 2f
        val strokeW = 3.dp.toPx()
        drawLine(
            color = trackColor,
            start = androidx.compose.ui.geometry.Offset(0f, cy),
            end = androidx.compose.ui.geometry.Offset(size.width, cy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        val segWidth = size.width * 0.42f
        val startX = (shift * (size.width + segWidth)) - segWidth
        val endX = (startX + segWidth).coerceAtMost(size.width)
        val clampedStart = startX.coerceAtLeast(0f)
        if (endX > clampedStart) {
            val amp = (size.height * 0.32f).coerceAtMost(3.dp.toPx())
            val waveLen = 18.dp.toPx()
            val phase = shift * (2f * PI.toFloat()) * 2f
            val path = Path()
            val steps = 48
            for (i in 0..steps) {
                val x = clampedStart + (endX - clampedStart) * (i.toFloat() / steps)
                val y = cy + sin((x / waveLen) * (2f * PI.toFloat()) + phase) * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
    }
}
