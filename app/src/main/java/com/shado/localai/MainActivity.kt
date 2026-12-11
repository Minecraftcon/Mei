package com.shado.localai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shado.localai.ui.ChatScreen
import com.shado.localai.ui.ChatViewModel
import com.shado.localai.ui.SandboxSetupScreen
import com.shado.localai.ui.UiStyle
import com.shado.localai.ui.theme.LocalAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestStorageAccessIfNeeded()
        setContent {
            val vm: ChatViewModel = viewModel()
            LocalAITheme(useGeminiStyle = vm.uiStyle == UiStyle.GEMINI) {
                if (vm.showSandboxSetup) {
                    SandboxSetupScreen(
                        initialNetworking = vm.sandboxNetworking,
                        initialStorage = vm.mountAndroidDirs,
                        onSkip = { vm.skipSandboxSetup() },
                        onComplete = { networking, storageAccess, success ->
                            vm.completeSandboxSetup(networking, storageAccess, success)
                        }
                    )
                } else {
                    ChatScreen(viewModel = vm)
                }
            }
        }
    }

    private fun requestStorageAccessIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val intent = runCatching {
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                }.getOrElse {
                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                }
                runCatching { startActivity(intent) }
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    1001
                )
            }
        }
    }
}
