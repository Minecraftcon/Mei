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
        handleShareIntent(intent)
        setContent {
            val vm: ChatViewModel = viewModel()
            LocalAITheme(uiStyle = vm.uiStyle) {
                if (vm.showSandboxSetup) {
                    SandboxSetupScreen(
                        initialNetworking = vm.sandboxNetworking,
                        initialStorage = vm.mountAndroidDirs,
                        initialUserName = vm.userName,
                        onUserNameSet = { vm.setUserNameValue(it) },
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /** Route ACTION_SEND / SEND_MULTIPLE / VIEW payloads into the chat as
     *  pending attachments (same import path as gallery/file picks). */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        var sharedText: String? = null
        when (intent.action) {
            Intent.ACTION_SEND -> {
                streamUri(intent)?.let { uris.add(it) }
                if (uris.isEmpty()) {
                    sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                streamUris(intent).forEach { uris.add(it) }
            }
            Intent.ACTION_VIEW -> {
                intent.data?.let { uris.add(it) }
                if (uris.isEmpty()) {
                    sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
                }
            }
            else -> return
        }
        if (uris.isEmpty() && sharedText.isNullOrEmpty()) return
        val vm: ChatViewModel = androidx.lifecycle.ViewModelProvider(this)[ChatViewModel::class.java]
        if (uris.isNotEmpty()) {
            vm.pendingSharedUris = vm.pendingSharedUris + uris
        }
        if (!sharedText.isNullOrEmpty()) {
            vm.pendingSharedText = sharedText
        }
        // Consume the intent so rotation/process recreation does not re-import.
        setIntent(Intent())
    }

    private fun streamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        }

    private fun streamUris(intent: Intent): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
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
