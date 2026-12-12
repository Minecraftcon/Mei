package com.shado.localai.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shado.localai.tools.AlpineSandbox
import com.shado.localai.ui.theme.AccentPrimary
import com.shado.localai.ui.theme.AccentSecondary
import com.shado.localai.ui.theme.ErrorRed
import com.shado.localai.ui.theme.ObsidianBackground
import com.shado.localai.ui.theme.OnAccentPrimary
import com.shado.localai.ui.theme.OutlineSubtle
import com.shado.localai.ui.theme.SlateSurfaceVariant
import com.shado.localai.ui.theme.TextPrimary
import com.shado.localai.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SandboxSetupPhase {
    PROMPT,
    RUNNING,
    RESULT
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SandboxSetupScreen(
    initialNetworking: Boolean,
    initialStorage: Boolean,
    onSkip: () -> Unit,
    onComplete: (networking: Boolean, storage: Boolean, success: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Saveable setup state: survives rotation/recreation instead of resetting
    // to the PROMPT screen with default toggles mid-install.
    var phaseOrdinal by rememberSaveable { mutableIntStateOf(SandboxSetupPhase.PROMPT.ordinal) }
    var networkingEnabled by rememberSaveable { mutableStateOf(initialNetworking) }
    var storageEnabled by rememberSaveable { mutableStateOf(initialStorage) }
    var installUtilities by rememberSaveable { mutableStateOf(true) }
    var installPython by rememberSaveable { mutableStateOf(false) }

    var stageText by rememberSaveable { mutableStateOf("Fetching") }
    var archiveName by rememberSaveable { mutableStateOf("alpine-minirootfs-aarch64.tar.gz") }
    var downloadSizeLabel by rememberSaveable { mutableStateOf("") }
    var downloadProgressState by rememberSaveable { mutableFloatStateOf(-1f) }
    val updatingLines = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { mutableStateListOf<String>().apply { addAll(it) } })
    ) { mutableStateListOf<String>() }
    val utilityLines = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { mutableStateListOf<String>().apply { addAll(it) } })
    ) { mutableStateListOf<String>() }
    val pythonLines = rememberSaveable(
        saver = listSaver(save = { it.toList() }, restore = { mutableStateListOf<String>().apply { addAll(it) } })
    ) { mutableStateListOf<String>() }
    var dotCount by remember { mutableIntStateOf(0) }

    // SandboxTestResult fields encoded as: -1 unknown/null, 0 false, 1 true.
    var resultSuccessCode by rememberSaveable { mutableIntStateOf(-1) }
    var resultNetworkCode by rememberSaveable { mutableIntStateOf(-1) }
    var resultStorageCode by rememberSaveable { mutableIntStateOf(-1) }
    var resultUtilitiesCode by rememberSaveable { mutableIntStateOf(-1) }
    var resultPythonCode by rememberSaveable { mutableIntStateOf(-1) }
    var resultLogs by rememberSaveable { mutableStateOf("") }

    fun codeToBool(code: Int): Boolean? = when (code) {
        1 -> true
        0 -> false
        else -> null
    }
    fun boolToCode(value: Boolean?): Int = when (value) {
        true -> 1
        false -> 0
        null -> -1
    }

    val testResult: AlpineSandbox.SandboxTestResult? = if (resultSuccessCode < 0) {
        null
    } else {
        AlpineSandbox.SandboxTestResult(
            success = resultSuccessCode == 1,
            networkOk = codeToBool(resultNetworkCode),
            storageOk = codeToBool(resultStorageCode),
            utilitiesOk = codeToBool(resultUtilitiesCode),
            pythonOk = codeToBool(resultPythonCode),
            logs = resultLogs
        )
    }

    LaunchedEffect(phaseOrdinal) {
        if (phaseOrdinal == SandboxSetupPhase.RUNNING.ordinal) {
            while (true) {
                delay(380)
                dotCount = (dotCount + 1) % 4
            }
        }
    }

    // The install job lives in LaunchedEffect(phaseOrdinal): if the composition
    // is recreated while RUNNING (e.g. rotation), the effect restarts the job
    // instead of dropping back to a dead prompt screen.
    LaunchedEffect(phaseOrdinal) {
        if (phaseOrdinal == SandboxSetupPhase.RUNNING.ordinal) {
            val res = withContext(Dispatchers.IO) {
                AlpineSandbox.runSelfTest(
                    context = context,
                    enableNetworking = networkingEnabled,
                    mountAndroidDirs = storageEnabled,
                    installUtilities = installUtilities,
                    installPython = installPython,
                    onArchiveName = { name -> archiveName = name },
                    onStage = { stage -> stageText = stage },
                    onProgress = { prog -> downloadProgressState = prog ?: -1f },
                    onStepLine = { key, line ->
                        scope.launch(Dispatchers.Main) {
                            if (key == "download_size") downloadSizeLabel = line
                        }
                    },
                    onStepSnapshot = { key, lines ->
                        // termEmu-rendered screen snapshot: replace (not append)
                        // so `\r` progress redraws collapse onto their line.
                        scope.launch(Dispatchers.Main) {
                            val tail = lines.takeLast(7)
                            when (key) {
                                "updating" -> {
                                    updatingLines.clear()
                                    updatingLines.addAll(tail)
                                }
                                "utilities" -> {
                                    utilityLines.clear()
                                    utilityLines.addAll(tail)
                                }
                                "python" -> {
                                    pythonLines.clear()
                                    pythonLines.addAll(tail)
                                }
                            }
                        }
                    }
                )
            }
            resultSuccessCode = boolToCode(res.success)
            resultNetworkCode = boolToCode(res.networkOk)
            resultStorageCode = boolToCode(res.storageOk)
            resultUtilitiesCode = boolToCode(res.utilitiesOk)
            resultPythonCode = boolToCode(res.pythonOk)
            resultLogs = res.logs
            phaseOrdinal = SandboxSetupPhase.RESULT.ordinal
        }
    }

    fun startSetup() {
        stageText = "Fetching"
        archiveName = "alpine-minirootfs-aarch64.tar.gz"
        downloadSizeLabel = ""
        downloadProgressState = -1f
        updatingLines.clear()
        utilityLines.clear()
        pythonLines.clear()
        resultSuccessCode = -1
        resultNetworkCode = -1
        resultStorageCode = -1
        resultUtilitiesCode = -1
        resultPythonCode = -1
        resultLogs = ""
        phaseOrdinal = SandboxSetupPhase.RUNNING.ordinal
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        val phase = SandboxSetupPhase.entries[phaseOrdinal]
        when (phase) {
            SandboxSetupPhase.PROMPT -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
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

                        Spacer(modifier = Modifier.height(12.dp))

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

                        SandboxToggleRow(
                            title = "Install Basic Utilities",
                            subtitle = "bash, curl, wget, git, jq, coreutils, unzip",
                            checked = installUtilities,
                            onCheckedChange = { installUtilities = it }
                        )

                        SandboxToggleRow(
                            title = "Install Python",
                            subtitle = "python3, pip, numpy, pillow, matplotlib",
                            checked = installPython,
                            onCheckedChange = { installPython = it }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp),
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
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        LoadingIndicator(
                            modifier = Modifier.size(64.dp),
                            color = AccentPrimary
                        )
                        Text(
                            text = "$stageText ${".".repeat(dotCount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    AnimatedContent(
                        targetState = stageText,
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 4 })
                                .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
                        },
                        label = "setupStage",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .animateContentSize(tween(220))
                    ) { stage ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (stage) {
                                "Fetching" -> {
                                    Text(
                                        text = "> Fetching ... Config",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                                "Downloading" -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "> Downloading $archiveName",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (downloadSizeLabel.isNotBlank()) {
                                            Text(
                                                text = " $downloadSizeLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                "Extracting" -> {
                                    Text(
                                        text = "> Extracting ...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                                "Updating" -> {
                                    StepStreamBuffer(
                                        title = "> Updating",
                                        lines = updatingLines
                                    )
                                }
                                "Downloading Utilities" -> {
                                    StepStreamBuffer(
                                        title = "> Downloading Utilities",
                                        lines = utilityLines
                                    )
                                }
                                "Downloading Python" -> {
                                    StepStreamBuffer(
                                        title = "> Downloading Python",
                                        lines = pythonLines
                                    )
                                }
                                "Downloading Doc Libraries" -> {
                                    StepStreamBuffer(
                                        title = "> Downloading Doc Libraries",
                                        lines = pythonLines
                                    )
                                }
                                else -> {
                                    Text(
                                        text = "> $stage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            val prog = if (stage == "Downloading" && downloadProgressState >= 0f) downloadProgressState else null
                            if (prog != null) {
                                LinearWavyProgressIndicator(
                                    progress = { prog },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = AccentPrimary,
                                    trackColor = SlateSurfaceVariant
                                )
                            } else {
                                LinearWavyProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = AccentPrimary,
                                    trackColor = SlateSurfaceVariant
                                )
                            }
                        }
                    }
                }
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
                        StatusCheckRow(label = "Network", state = res?.networkOk)
                        StatusCheckRow(label = "Storage", state = res?.storageOk)
                        StatusCheckRow(label = "Utilities", state = res?.utilitiesOk)
                        StatusCheckRow(label = "Python", state = res?.pythonOk)
                    }

                    if (!succeeded && !res?.logs.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(OutlineSubtle)
                            )
                            Text(
                                text = res?.logs.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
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
                            Text(
                                "Continue",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepStreamBuffer(
    title: String,
    lines: List<String>
) {
    Column(
        modifier = Modifier.animateContentSize(tween(200)),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            fontSize = 12.sp
        )
        AnimatedVisibility(
            visible = lines.isNotEmpty(),
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(start = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(OutlineSubtle)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .animateContentSize(tween(160)),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    lines.takeLast(7).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
            .padding(vertical = 8.dp),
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
