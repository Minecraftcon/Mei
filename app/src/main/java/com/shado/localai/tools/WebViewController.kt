package com.shado.localai.tools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

data class BrowserTabMeta(
    val tabId: String,
    val url: String,
    val title: String,
    val isActive: Boolean
)

object WebViewController : WebBrowserController {
    private class TabSessionState(
        val tabId: String,
        val session: GeckoSession
    ) {
        @Volatile var url: String = ""
        @Volatile var title: String = ""
        @Volatile var canGoBack: Boolean = false
        @Volatile var canGoForward: Boolean = false
        @Volatile var port: WebExtension.Port? = null
        @Volatile var activeFramePort: WebExtension.Port? = null
        val framePorts = java.util.concurrent.CopyOnWriteArrayList<WebExtension.Port>()
        @Volatile var view: GeckoView? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tabCounter = AtomicInteger(0)
    @Volatile
    private var tabsRestored = false
    private val evalCounter = AtomicInteger(0)
    private val tabSessions = LinkedHashMap<String, TabSessionState>()
    private val pendingJsCalls = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private var appContext: Context? = null
    @Volatile private var geckoRuntime: GeckoRuntime? = null
    @Volatile private var bridgeExtension: WebExtension? = null
    var onActiveUrlChanged: ((String, String) -> Unit)? = null

    var activeTabId by mutableStateOf<String?>(null)
        private set

    var hasActiveSession by mutableStateOf(false)
        private set

    var desktopMode by mutableStateOf(false)
        private set

    var jsEnabled by mutableStateOf(true)
        private set

    var domStorageEnabled by mutableStateOf(true)
        private set

    val tabIds = mutableStateListOf<String>()
    val tabPreviews = androidx.compose.runtime.mutableStateMapOf<String, android.graphics.Bitmap>()
    val tabFavicons = androidx.compose.runtime.mutableStateMapOf<String, android.graphics.Bitmap>()

    fun captureTabPreview(tabId: String? = activeTabId) {
        val id = tabId ?: return
        val gv = synchronized(tabSessions) { tabSessions[id]?.view } ?: return
        if (gv.width <= 0 || gv.height <= 0) return
        val runCapture = {
            runCatching {
                gv.capturePixels().accept(
                    { bmp ->
                        if (bmp != null) {
                            val scale = (360f / bmp.width.toFloat()).coerceAtMost(1f)
                            val bw = (bmp.width * scale).toInt().coerceAtLeast(1)
                            val bh = (bmp.height * scale).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(bmp, bw, bh, true)
                            if (scaled !== bmp) bmp.recycle()
                            tabPreviews[id] = scaled
                        }
                    },
                    { _ -> }
                )
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runCapture()
        } else {
            mainHandler.post { runCapture() }
        }
    }

    fun setTabFavicon(tabId: String?, icon: android.graphics.Bitmap?) {
        val id = tabId ?: return
        if (icon != null) {
            tabFavicons[id] = icon
        }
    }

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0"

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            loadPrivacySettings()
            loadPermissions()
            loadDownloadsAndBookmarks()
        }
        ensureRuntime(context.applicationContext)
    }

    var onionModeEnabled by mutableStateOf(false)
        private set

    var strictTrackingEnabled by mutableStateOf(false)
        private set

    var cookiePolicy by mutableStateOf("non_trackers") // "non_trackers", "first_party", "none"
        private set

    var fingerprintingProtectionEnabled by mutableStateOf(false)
        private set

    var httpsOnlyEnabled by mutableStateOf(false)
        private set

    var downloadGuardEnabled by mutableStateOf(true)
        private set

    val blockedDownloadHostsList = mutableStateListOf<String>()

    var activeLoadProgress by mutableStateOf(100)
        private set

    var activeDisplayUrl by mutableStateOf("")
        private set

    private fun loadPrivacySettings() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences("mei_browser_privacy", Context.MODE_PRIVATE)
        onionModeEnabled = prefs.getBoolean("onion_mode", false)
        strictTrackingEnabled = prefs.getBoolean("strict_tracking", false)
        cookiePolicy = prefs.getString("cookie_policy", "non_trackers") ?: "non_trackers"
        fingerprintingProtectionEnabled = prefs.getBoolean("rfp", false)
        httpsOnlyEnabled = prefs.getBoolean("https_only", false)
        downloadGuardEnabled = prefs.getBoolean("download_guard", true)
    }

    private fun savePrivacySettings() {
        appContext?.getSharedPreferences("mei_browser_privacy", Context.MODE_PRIVATE)?.edit()
            ?.putBoolean("onion_mode", onionModeEnabled)
            ?.putBoolean("strict_tracking", strictTrackingEnabled)
            ?.putString("cookie_policy", cookiePolicy)
            ?.putBoolean("rfp", fingerprintingProtectionEnabled)
            ?.putBoolean("https_only", httpsOnlyEnabled)
            ?.putBoolean("download_guard", downloadGuardEnabled)
            ?.apply()
    }

    private fun applyPrivacyRuntimeSettings() {
        val rt = geckoRuntime ?: return
        val strict = onionModeEnabled || strictTrackingEnabled
        val rfp = onionModeEnabled || fingerprintingProtectionEnabled
        val httpsOnly = onionModeEnabled || httpsOnlyEnabled
        val cookies = when {
            onionModeEnabled || cookiePolicy == "first_party" ->
                org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
            cookiePolicy == "none" ->
                org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_NONE
            else ->
                org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }
        runCatching {
            rt.settings.setFingerprintingProtection(rfp)
            rt.settings.setAllowInsecureConnections(
                if (httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.ALLOW_ALL
            )
            rt.settings.contentBlocking.setAntiTracking(
                if (strict) org.mozilla.geckoview.ContentBlocking.AntiTracking.STRICT
                else org.mozilla.geckoview.ContentBlocking.AntiTracking.DEFAULT
            )
            rt.settings.contentBlocking.setCookieBehavior(cookies)
        }
    }

    fun setStrictTrackingProtection(enabled: Boolean) {
        strictTrackingEnabled = enabled
        savePrivacySettings()
        applyPrivacyRuntimeSettings()
    }

    fun updateCookiePolicy(policy: String) {
        cookiePolicy = policy
        savePrivacySettings()
        applyPrivacyRuntimeSettings()
    }

    fun updateFingerprintingProtection(enabled: Boolean) {
        fingerprintingProtectionEnabled = enabled
        savePrivacySettings()
        applyPrivacyRuntimeSettings()
    }

    fun setHttpsOnlyModeEnabled(enabled: Boolean) {
        httpsOnlyEnabled = enabled
        savePrivacySettings()
        applyPrivacyRuntimeSettings()
    }

    fun updateDownloadGuardEnabled(enabled: Boolean) {
        downloadGuardEnabled = enabled
        savePrivacySettings()
    }

    fun unblockDownloadHost(host: String) {
        blockedDownloadHosts.remove(host)
        blockedDownloadHostsList.remove(host)
    }

    fun setOnionMode(enabled: Boolean) {
        onionModeEnabled = enabled
        savePrivacySettings()
        applyPrivacyRuntimeSettings()
        val ctx = appContext
        if (ctx != null) {
            com.shado.localai.tools.browser.TorManager.writeGeckoProxyPrefs(ctx, enabled)
            if (enabled) {
                Thread {
                    kotlinx.coroutines.runBlocking {
                        com.shado.localai.tools.browser.TorManager.ensureTorRunning(ctx)
                        navigate("https://duckduckgogg42xjoc72x3sjasowoarfbgcmvfimaftt6twagswzczad.onion/", activeTabId)
                    }
                }.start()
            } else {
                com.shado.localai.tools.browser.TorManager.stopTor()
            }
        }
        if (!enabled) {
            val activeId = activeTabId
            if (activeId != null) {
                runOnMainSync(tabId = activeId) { st, _ ->
                    st.session.reload()
                    JSONObject().put("ok", true)
                }
            }
            clearCookies()
        }
    }

    private fun ensureRuntime(ctx: Context): GeckoRuntime {
        geckoRuntime?.let { return it }
        synchronized(this) {
            geckoRuntime?.let { return it }
            val proxyConfigPath = com.shado.localai.tools.browser.TorManager.writeGeckoProxyPrefs(
                ctx.applicationContext,
                onionModeEnabled
            )
            if (onionModeEnabled) {
                Thread {
                    kotlinx.coroutines.runBlocking {
                        com.shado.localai.tools.browser.TorManager.ensureTorRunning(ctx.applicationContext)
                    }
                }.start()
            }
            val settings = GeckoRuntimeSettings.Builder()
                .javaScriptEnabled(true)
                .apply {
                    if (proxyConfigPath != null) configFilePath(proxyConfigPath)
                }
                .build()
            val rt = GeckoRuntime.create(ctx.applicationContext, settings)
            rt.webExtensionController.ensureBuiltIn(
                "resource://android/assets/mei_bridge/",
                "mei-bridge@localai.shado"
            ).accept(
                { ext ->
                    android.util.Log.d("MeiGecko", "ensureBuiltIn ok: ${ext?.id}")
                    bridgeExtension = ext
                    if (ext != null) {
                        mainHandler.post {
                            synchronized(tabSessions) {
                                tabSessions.values.forEach { attachExtensionToSession(it, ext) }
                            }
                        }
                    }
                },
                { err ->
                    android.util.Log.e("MeiGecko", "ensureBuiltIn failed", err)
                }
            )
            geckoRuntime = rt
            applyPrivacyRuntimeSettings()
            return rt
        }
    }

    private fun attachExtensionToSession(state: TabSessionState, ext: WebExtension) {
        state.session.webExtensionController.setMessageDelegate(
            ext,
            object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    state.framePorts.addIfAbsent(port)
                    if (state.port == null) state.port = port
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, p: WebExtension.Port) {
                            val obj = when (message) {
                                is JSONObject -> message
                                else -> runCatching { JSONObject(message.toString()) }.getOrNull()
                            } ?: return
                            if (obj.optString("type") == "hello") {
                                if (obj.optBoolean("isTop", false)) {
                                    state.port = p
                                    state.activeFramePort = null
                                }
                                return
                            }
                            val id = obj.optString("id")
                            if (id.isBlank()) return
                            val out = JSONObject()
                            if (obj.has("error")) {
                                out.put("error", obj.optString("error"))
                            } else {
                                val resStr = obj.optString("result", "null")
                                val parsed = runCatching {
                                    val tok = org.json.JSONTokener(resStr).nextValue()
                                    when (tok) {
                                        is JSONObject -> tok
                                        is String -> runCatching { JSONObject(tok) }.getOrElse { JSONObject().put("result", tok) }
                                        else -> JSONObject().put("result", tok)
                                    }
                                }.getOrElse { JSONObject().put("result", resStr) }
                                parsed.keys().forEach { k -> out.put(k, parsed.get(k)) }
                            }
                            pendingJsCalls.remove(id)?.complete(out)
                        }

                        override fun onDisconnect(p: WebExtension.Port) {
                            state.framePorts.remove(p)
                            if (state.port === p) state.port = null
                            if (state.activeFramePort === p) state.activeFramePort = null
                        }
                    })
                }
            },
            "mei_bridge"
        )
    }

    private fun nextTabId(): String = "tab_${tabCounter.incrementAndGet()}"

    fun closeTab(tabId: String): JSONObject {
        synchronized(tabSessions) {
            val st = tabSessions.remove(tabId)
            st?.framePorts?.forEach { runCatching { it.disconnect() } }
            st?.framePorts?.clear()
            st?.activeFramePort = null
            st?.port?.disconnect()
            (st?.view?.parent as? ViewGroup)?.removeView(st?.view)
            st?.session?.close()
            tabPreviews.remove(tabId)
            tabFavicons.remove(tabId)
            tabIds.remove(tabId)
            if (activeTabId == tabId) {
                activeTabId = tabSessions.keys.firstOrNull()
            }
        }
        saveTabsState()
        return JSONObject().put("closed", tabId)
    }

    fun clearCache(): JSONObject {
        mainHandler.post {
            geckoRuntime?.storageController?.clearData(StorageController.ClearFlags.ALL_CACHES)
        }
        return JSONObject().put("cache_cleared", true)
    }

    fun recordVisitedUrl(url: String, title: String = "") {
        val clean = url.trim()
        if (clean.isEmpty() || clean == "about:blank") return
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences("mei_browser_history", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString("urls_json", "[]")) }.getOrElse { JSONArray() }
        arr.put(
            JSONObject()
                .put("url", clean)
                .put("title", title)
                .put("ts", System.currentTimeMillis())
        )
        // Keep last 500 entries
        val trimmed = JSONArray()
        val start = (arr.length() - 500).coerceAtLeast(0)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        prefs.edit().putString("urls_json", trimmed.toString()).apply()
    }

    fun getVisitedHistory(): List<JSONObject> {
        val ctx = appContext ?: return emptyList()
        val prefs = ctx.getSharedPreferences("mei_browser_history", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString("urls_json", "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.reversed()
    }

    fun clearCookies(): JSONObject {
        mainHandler.post {
            geckoRuntime?.storageController?.clearData(
                StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.SITE_DATA
            )
        }
        return JSONObject().put("cookies_cleared", true)
    }

    data class BrowserPermissionGrant(
        val origin: String,
        val permission: String,
        val grantedAtMs: Long,
        val allowed: Boolean = true
    )

    var allowCamera by mutableStateOf(false)
        private set
    var allowMicrophone by mutableStateOf(false)
        private set
    var allowLocation by mutableStateOf(false)
        private set
    var allowNotifications by mutableStateOf(false)
        private set
    var allowClipboard by mutableStateOf(true)
        private set
    val allowedPermissionHistory = mutableStateListOf<BrowserPermissionGrant>()

    private fun loadPermissions() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences("mei_browser_permissions", Context.MODE_PRIVATE)
        allowCamera = prefs.getBoolean("allow_camera", false)
        allowMicrophone = prefs.getBoolean("allow_mic", false)
        allowLocation = prefs.getBoolean("allow_location", false)
        allowNotifications = prefs.getBoolean("allow_notifications", false)
        allowClipboard = prefs.getBoolean("allow_clipboard", true)
        val arr = runCatching { JSONArray(prefs.getString("grants_json", "[]")) }.getOrNull() ?: return
        allowedPermissionHistory.clear()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            allowedPermissionHistory.add(
                BrowserPermissionGrant(
                    origin = obj.optString("origin"),
                    permission = obj.optString("permission"),
                    grantedAtMs = obj.optLong("grantedAtMs", 0L),
                    allowed = obj.optBoolean("allowed", true)
                )
            )
        }
    }

    fun setPermissionEnabled(kind: String, enabled: Boolean) {
        when (kind) {
            "camera" -> allowCamera = enabled
            "mic" -> allowMicrophone = enabled
            "location" -> allowLocation = enabled
            "notifications" -> allowNotifications = enabled
            "clipboard" -> allowClipboard = enabled
        }
        appContext?.getSharedPreferences("mei_browser_permissions", Context.MODE_PRIVATE)?.edit()
            ?.putBoolean("allow_camera", allowCamera)
            ?.putBoolean("allow_mic", allowMicrophone)
            ?.putBoolean("allow_location", allowLocation)
            ?.putBoolean("allow_notifications", allowNotifications)
            ?.putBoolean("allow_clipboard", allowClipboard)
            ?.apply()
    }

    fun removeSitePermission(origin: String, permission: String) {
        mainHandler.post {
            allowedPermissionHistory.removeAll { it.origin == origin && it.permission == permission }
            savePermissionHistory()
        }
    }

    fun recordAllowedPermission(origin: String, permission: String, allowed: Boolean = true) {
        val cleanOrigin = origin.trim().ifBlank { "unknown" }
        val entry = BrowserPermissionGrant(cleanOrigin, permission, System.currentTimeMillis(), allowed)
        mainHandler.post {
            allowedPermissionHistory.removeAll { it.origin == cleanOrigin && it.permission == permission }
            allowedPermissionHistory.add(0, entry)
            if (allowedPermissionHistory.size > 100) {
                allowedPermissionHistory.removeAt(allowedPermissionHistory.lastIndex)
            }
            savePermissionHistory()
        }
    }

    fun setSitePermission(origin: String, permission: String, allowed: Boolean) {
        recordAllowedPermission(origin, permission, allowed)
    }

    fun isSitePermissionAllowed(origin: String, permission: String, defaultAllow: Boolean): Boolean {
        val cleanOrigin = origin.trim().ifBlank { "unknown" }
        val existing = allowedPermissionHistory.firstOrNull { it.origin == cleanOrigin && it.permission == permission }
        return existing?.allowed ?: defaultAllow
    }

    fun clearPermissionHistory() {
        allowedPermissionHistory.clear()
        savePermissionHistory()
    }

    private fun savePermissionHistory() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        allowedPermissionHistory.forEach { g ->
            arr.put(
                JSONObject()
                    .put("origin", g.origin)
                    .put("permission", g.permission)
                    .put("grantedAtMs", g.grantedAtMs)
                    .put("allowed", g.allowed)
            )
        }
        ctx.getSharedPreferences("mei_browser_permissions", Context.MODE_PRIVATE)
            .edit()
            .putString("grants_json", arr.toString())
            .apply()
    }

    data class BrowserDownloadItem(
        val id: String,
        val filename: String,
        val url: String,
        val host: String,
        val contentLength: Long,
        val status: String,
        val localPath: String = "",
        val timestampMs: Long = System.currentTimeMillis()
    )

    data class PendingDownloadPrompt(
        val id: String,
        val filename: String,
        val url: String,
        val host: String,
        val userAgent: String,
        val mimetype: String,
        val contentLength: Long,
        val reason: String,
        val isRepeated: Boolean
    )

    data class BrowserBookmark(
        val url: String,
        val title: String,
        val addedAtMs: Long = System.currentTimeMillis()
    )

    val downloads = mutableStateListOf<BrowserDownloadItem>()
    val bookmarks = mutableStateListOf<BrowserBookmark>()
    var pendingDownloadPrompt by mutableStateOf<PendingDownloadPrompt?>(null)
        private set
    private val blockedDownloadHosts = mutableSetOf<String>()
    private val recentHostDownloads = HashMap<String, MutableList<Long>>()
    private val FIVE_MB_BYTES = 5L * 1024L * 1024L

    private fun loadDownloadsAndBookmarks() {
        val ctx = appContext ?: return
        val dlPrefs = ctx.getSharedPreferences("mei_browser_downloads", Context.MODE_PRIVATE)
        val dlArr = runCatching { JSONArray(dlPrefs.getString("downloads_json", "[]")) }.getOrNull()
        if (dlArr != null) {
            downloads.clear()
            for (i in 0 until dlArr.length()) {
                val o = dlArr.optJSONObject(i) ?: continue
                downloads.add(
                    BrowserDownloadItem(
                        id = o.optString("id"),
                        filename = o.optString("filename"),
                        url = o.optString("url"),
                        host = o.optString("host"),
                        contentLength = o.optLong("contentLength", -1L),
                        status = o.optString("status", "Done"),
                        localPath = o.optString("localPath"),
                        timestampMs = o.optLong("timestampMs", 0L)
                    )
                )
            }
        }
        val bmPrefs = ctx.getSharedPreferences("mei_browser_bookmarks", Context.MODE_PRIVATE)
        val bmArr = runCatching { JSONArray(bmPrefs.getString("bookmarks_json", "[]")) }.getOrNull()
        if (bmArr != null) {
            bookmarks.clear()
            for (i in 0 until bmArr.length()) {
                val o = bmArr.optJSONObject(i) ?: continue
                val u = o.optString("url").trim()
                if (u.isNotEmpty()) {
                    bookmarks.add(
                        BrowserBookmark(
                            url = u,
                            title = o.optString("title", u),
                            addedAtMs = o.optLong("addedAtMs", 0L)
                        )
                    )
                }
            }
        }
    }

    private fun saveDownloads() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        downloads.take(100).forEach { d ->
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("filename", d.filename)
                    .put("url", d.url)
                    .put("host", d.host)
                    .put("contentLength", d.contentLength)
                    .put("status", d.status)
                    .put("localPath", d.localPath)
                    .put("timestampMs", d.timestampMs)
            )
        }
        ctx.getSharedPreferences("mei_browser_downloads", Context.MODE_PRIVATE)
            .edit().putString("downloads_json", arr.toString()).apply()
    }

    private fun saveBookmarks() {
        val ctx = appContext ?: return
        val arr = JSONArray()
        bookmarks.forEach { b ->
            arr.put(
                JSONObject()
                    .put("url", b.url)
                    .put("title", b.title)
                    .put("addedAtMs", b.addedAtMs)
            )
        }
        ctx.getSharedPreferences("mei_browser_bookmarks", Context.MODE_PRIVATE)
            .edit().putString("bookmarks_json", arr.toString()).apply()
    }

    fun isBookmarked(url: String?): Boolean {
        val clean = url?.trim().orEmpty()
        if (clean.isEmpty()) return false
        return bookmarks.any { it.url == clean }
    }

    fun toggleBookmark(url: String?, title: String?) {
        val clean = url?.trim().orEmpty()
        if (clean.isEmpty() || clean == "about:blank") return
        val existingIdx = bookmarks.indexOfFirst { it.url == clean }
        if (existingIdx >= 0) {
            bookmarks.removeAt(existingIdx)
        } else {
            val label = title?.trim()?.takeIf { it.isNotBlank() }
                ?: runCatching { android.net.Uri.parse(clean).host }.getOrNull()
                ?: clean
            bookmarks.add(0, BrowserBookmark(url = clean, title = label))
        }
        saveBookmarks()
    }

    fun removeBookmark(url: String) {
        bookmarks.removeAll { it.url == url }
        saveBookmarks()
    }

    fun clearDownloads() {
        downloads.clear()
        saveDownloads()
    }

    fun handleDownloadRequest(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimetype: String?,
        contentLength: Long
    ) {
        val host = runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "unknown"
        val guessed = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimetype)
            .ifBlank { "download_${System.currentTimeMillis()}" }

        val now = System.currentTimeMillis()
        val recent = recentHostDownloads.getOrPut(host) { mutableListOf() }
        recent.removeAll { now - it > 20_000L }
        val isRepeated = host in blockedDownloadHosts || recent.isNotEmpty()
        val isLarge = contentLength > FIVE_MB_BYTES

        if (host in blockedDownloadHosts) {
            downloads.add(
                0,
                BrowserDownloadItem(
                    id = "dl_${System.nanoTime()}",
                    filename = guessed,
                    url = url,
                    host = host,
                    contentLength = contentLength,
                    status = "Blocked"
                )
            )
            saveDownloads()
            pendingDownloadPrompt = PendingDownloadPrompt(
                id = "dlp_${System.nanoTime()}",
                filename = guessed,
                url = url,
                host = host,
                userAgent = userAgent,
                mimetype = mimetype.orEmpty(),
                contentLength = contentLength,
                reason = "Blocked repeated downloads from $host",
                isRepeated = true
            )
            return
        }

        recent.add(now)
        if (downloadGuardEnabled && (isRepeated || isLarge)) {
            val sizeMb = if (contentLength > 0) String.format("%.1f MB", contentLength / (1024f * 1024f)) else "Unknown size"
            val reason = when {
                isRepeated && isLarge -> "Repeated download ($sizeMb) from $host"
                isRepeated -> "Repeated download from $host"
                else -> "Large file ($sizeMb > 5 MB)"
            }
            pendingDownloadPrompt = PendingDownloadPrompt(
                id = "dlp_${System.nanoTime()}",
                filename = guessed,
                url = url,
                host = host,
                userAgent = userAgent,
                mimetype = mimetype.orEmpty(),
                contentLength = contentLength,
                reason = reason,
                isRepeated = isRepeated
            )
        } else {
            startDownload(guessed, url, host, userAgent, contentLength)
        }
    }

    fun resolveDownloadPrompt(allow: Boolean, blockHost: Boolean = false) {
        val prompt = pendingDownloadPrompt ?: return
        pendingDownloadPrompt = null
        if (allow) {
            blockedDownloadHosts.remove(prompt.host)
            startDownload(prompt.filename, prompt.url, prompt.host, prompt.userAgent, prompt.contentLength)
        } else {
            if (blockHost || prompt.isRepeated) {
                blockedDownloadHosts.add(prompt.host)
                if (prompt.host !in blockedDownloadHostsList) {
                    blockedDownloadHostsList.add(prompt.host)
                }
            }
            downloads.add(
                0,
                BrowserDownloadItem(
                    id = "dl_${System.nanoTime()}",
                    filename = prompt.filename,
                    url = prompt.url,
                    host = prompt.host,
                    contentLength = prompt.contentLength,
                    status = "Blocked"
                )
            )
            saveDownloads()
        }
    }

    private fun startDownload(
        filename: String,
        url: String,
        host: String,
        userAgent: String,
        contentLength: Long
    ) {
        val id = "dl_${System.nanoTime()}"
        downloads.add(
            0,
            BrowserDownloadItem(
                id = id,
                filename = filename,
                url = url,
                host = host,
                contentLength = contentLength,
                status = "Downloading"
            )
        )
        saveDownloads()
        val ctx = appContext ?: return
        Thread {
            var finalStatus = "Failed"
            var savedPath = ""
            var totalBytes = contentLength
            try {
                val dir = java.io.File(ctx.filesDir, "browser_downloads").apply { mkdirs() }
                val outFile = java.io.File(dir, filename)
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    if (userAgent.isNotBlank()) setRequestProperty("User-Agent", userAgent)
                }
                conn.connect()
                if (conn.responseCode in 200..299) {
                    if (totalBytes <= 0 && conn.contentLengthLong > 0) totalBytes = conn.contentLengthLong
                    conn.inputStream.use { inp ->
                        outFile.outputStream().use { out ->
                            inp.copyTo(out)
                        }
                    }
                    savedPath = outFile.absolutePath
                    finalStatus = "Done"
                }
                conn.disconnect()
            } catch (_: Throwable) {
                finalStatus = "Failed"
            }
            mainHandler.post {
                val idx = downloads.indexOfFirst { it.id == id }
                if (idx >= 0) {
                    downloads[idx] = downloads[idx].copy(
                        status = finalStatus,
                        localPath = savedPath,
                        contentLength = totalBytes
                    )
                    saveDownloads()
                }
            }
        }.start()
    }

    fun clearHistory(): JSONObject {
        appContext?.getSharedPreferences("mei_browser_history", Context.MODE_PRIVATE)
            ?.edit()?.remove("urls_json")?.apply()
        mainHandler.post {
            geckoRuntime?.storageController?.clearData(StorageController.ClearFlags.SITE_SETTINGS)
        }
        return JSONObject().put("history_cleared", true)
    }

    fun flushCookies() = Unit

    fun updateJavaScriptEnabled(enabled: Boolean) {
        jsEnabled = enabled
        mainHandler.post {
            synchronized(tabSessions) {
                tabSessions.values.forEach { it.session.settings.allowJavascript = enabled }
            }
        }
    }

    fun updateDomStorageEnabled(enabled: Boolean) {
        domStorageEnabled = enabled
    }

    fun saveTabsState() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences("mei_browser_tabs", Context.MODE_PRIVATE)
        val arr = JSONArray()
        listTabs().forEach { tab ->
            arr.put(
                JSONObject()
                    .put("tab_id", tab.tabId)
                    .put("url", tab.url)
            )
        }
        prefs.edit()
            .putString("tabs_json", arr.toString())
            .putString("active_tab_id", activeTabId)
            .apply()
    }

    fun restoreTabsState() {
        val ctx = appContext ?: return
        if (tabsRestored) return
        tabsRestored = true
        val prefs = ctx.getSharedPreferences("mei_browser_tabs", Context.MODE_PRIVATE)
        val raw = prefs.getString("tabs_json", null) ?: return
        val savedActive = prefs.getString("active_tab_id", null)
        runCatching {
            val arr = JSONArray(raw)
            var maxNum = tabCounter.get()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("tab_id").trim()
                val url = obj.optString("url").trim()
                if (id.isNotEmpty() && !tabSessions.containsKey(id)) {
                    val num = id.removePrefix("tab_").toIntOrNull()
                    if (num != null && num > maxNum) maxNum = num
                    val st = getOrCreateSessionState(ctx, id)
                    if (url.isNotEmpty() && url != "about:blank") {
                        st.url = url
                        navigate(url, tabId = id)
                    }
                }
            }
            if (maxNum > tabCounter.get()) tabCounter.set(maxNum)
            if (!savedActive.isNullOrBlank() && tabSessions.containsKey(savedActive)) {
                activeTabId = savedActive
                activeDisplayUrl = tabSessions[savedActive]?.url.orEmpty()
            }
        }
    }

    private fun createSessionState(ctx: Context, targetId: String): TabSessionState {
        val rt = ensureRuntime(ctx.applicationContext)
        val sessionSettings = GeckoSessionSettings.Builder()
            .useTrackingProtection(true)
            .usePrivateMode(onionModeEnabled)
            .allowJavascript(jsEnabled)
            .userAgentMode(
                if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .apply {
                if (desktopMode) userAgentOverride(DESKTOP_USER_AGENT)
            }
            .build()
        val session = GeckoSession(sessionSettings)
        val state = TabSessionState(tabId = targetId, session = session)
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                s: GeckoSession,
                uri: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val clean = uri.orEmpty()
                state.url = clean
                if (clean.isNotBlank() && clean != "about:blank") {
                    saveTabsState()
                }
                if (activeTabId == targetId && clean.isNotBlank()) {
                    activeDisplayUrl = clean
                    onActiveUrlChanged?.invoke(targetId, clean)
                }
            }

            override fun onCanGoBack(s: GeckoSession, canGoBack: Boolean) {
                state.canGoBack = canGoBack
            }

            override fun onCanGoForward(s: GeckoSession, canGoForward: Boolean) {
                state.canGoForward = canGoForward
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(s: GeckoSession, title: String?) {
                state.title = title.orEmpty()
            }

            override fun onExternalResponse(s: GeckoSession, response: WebResponse) {
                val length = response.headers["content-length"]?.toLongOrNull() ?: -1L
                val disp = response.headers["content-disposition"]
                val mime = response.headers["content-type"]
                handleDownloadRequest(
                    url = response.uri,
                    userAgent = DESKTOP_USER_AGENT,
                    contentDisposition = disp,
                    mimetype = mime,
                    contentLength = length
                )
            }
        }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, progress: Int) {
                if (activeTabId == targetId) {
                    activeLoadProgress = progress.coerceIn(0, 100)
                }
            }

            override fun onPageStart(session: GeckoSession, url: String) {
                if (activeTabId == targetId) {
                    activeLoadProgress = 10
                }
            }

            override fun onPageStop(s: GeckoSession, success: Boolean) {
                if (activeTabId == targetId) {
                    activeLoadProgress = 100
                }
                if (state.url.isNotBlank()) {
                    recordVisitedUrl(state.url, state.title)
                }
                saveTabsState()
                captureTabPreview(targetId)
            }
        }
        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                s: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int>? {
                val origin = runCatching { android.net.Uri.parse(perm.uri).host }.getOrNull() ?: perm.uri
                val allow = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                        val decision = isSitePermissionAllowed(origin, "Location", allowLocation)
                        recordAllowedPermission(origin, "Location", decision)
                        decision
                    }
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> {
                        val decision = isSitePermissionAllowed(origin, "Notifications", allowNotifications)
                        recordAllowedPermission(origin, "Notifications", decision)
                        decision
                    }
                    else -> true
                }
                val v = if (allow) {
                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                } else {
                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                }
                return GeckoResult.fromValue(v)
            }

            override fun onMediaPermissionRequest(
                s: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                val origin = runCatching { android.net.Uri.parse(uri).host }.getOrNull() ?: uri
                val camAllowed = isSitePermissionAllowed(origin, "Camera", allowCamera)
                val micAllowed = isSitePermissionAllowed(origin, "Microphone", allowMicrophone)
                val vSrc = if (!video.isNullOrEmpty()) {
                    recordAllowedPermission(origin, "Camera", camAllowed)
                    if (camAllowed) video[0] else null
                } else null
                val aSrc = if (!audio.isNullOrEmpty()) {
                    recordAllowedPermission(origin, "Microphone", micAllowed)
                    if (micAllowed) audio[0] else null
                } else null
                if (vSrc != null || aSrc != null) {
                    callback.grant(vSrc, aSrc)
                } else {
                    callback.reject()
                }
            }
        }
        bridgeExtension?.let { attachExtensionToSession(state, it) }
        session.open(rt)
        return state
    }

    private fun getOrCreateSessionState(context: Context, tabId: String? = null): TabSessionState {
        init(context)
        if (!tabsRestored && tabId == null && tabSessions.isEmpty()) {
            restoreTabsState()
        }
        val targetId = tabId ?: activeTabId ?: nextTabId()
        synchronized(tabSessions) {
            tabSessions[targetId]?.let {
                activeTabId = targetId
                hasActiveSession = true
                return it
            }
            val created = createSessionState(context.applicationContext, targetId)
            tabSessions[targetId] = created
            if (!tabIds.contains(targetId)) tabIds.add(targetId)
            activeTabId = targetId
            hasActiveSession = true
            return created
        }
    }

    fun getOrCreateGeckoView(context: Context, tabId: String? = null): GeckoView {
        val state = getOrCreateSessionState(context, tabId)
        val existingView = state.view
        if (existingView != null) {
            (existingView.parent as? ViewGroup)?.removeView(existingView)
            if (existingView.session !== state.session) {
                existingView.setSession(state.session)
            }
            return existingView
        }
        val gv = GeckoView(context.applicationContext).apply {
            setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW)
            setDynamicToolbarMaxHeight(0)
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            isNestedScrollingEnabled = false
            coverUntilFirstPaint(android.graphics.Color.parseColor("#131314"))
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            setSession(state.session)
        }
        state.view = gv
        return gv
    }

    fun currentUrl(tabId: String? = activeTabId): String {
        val id = resolveTabId(tabId)
        return synchronized(tabSessions) { tabSessions[id]?.url.orEmpty() }
    }

    fun currentTitle(tabId: String? = activeTabId): String {
        val id = resolveTabId(tabId)
        return synchronized(tabSessions) { tabSessions[id]?.title.orEmpty() }
    }

    private fun resolveTabId(tabId: String?): String {
        val cleaned = tabId?.trim().orEmpty()
        if (cleaned.isNotEmpty()) return cleaned
        return activeTabId ?: synchronized(tabSessions) {
            tabSessions.keys.firstOrNull() ?: nextTabId()
        }
    }

    private fun requireSessionState(tabId: String?): TabSessionState? {
        val id = resolveTabId(tabId)
        return synchronized(tabSessions) { tabSessions[id] }
    }

    private fun <T> runOnMainSync(
        tabId: String? = null,
        timeoutSec: Long = 10,
        block: (TabSessionState, String) -> T
    ): Result<T> {
        val targetId = resolveTabId(tabId)
        val existing = requireSessionState(targetId)
        val ctx = appContext
        if (existing == null && ctx == null) {
            return Result.failure(IllegalStateException("No active GeckoView context initialized."))
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val st = existing ?: getOrCreateSessionState(ctx!!, targetId)
            return runCatching { block(st, targetId) }
        }
        val latch = CountDownLatch(1)
        var result: Result<T> = Result.failure(IllegalStateException("Timed out"))
        mainHandler.post {
            val st = requireSessionState(targetId) ?: getOrCreateSessionState(ctx!!, targetId)
            result = runCatching { block(st, targetId) }
            latch.countDown()
        }
        latch.await(timeoutSec, TimeUnit.SECONDS)
        return result
    }

    private fun applyDesktopSettings(st: TabSessionState, enabled: Boolean) {
        st.session.settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        st.session.settings.userAgentOverride = if (enabled) DESKTOP_USER_AGENT else null
    }

    fun setDesktopMode(enabled: Boolean, tabId: String? = null): JSONObject {
        desktopMode = enabled
        val existing = requireSessionState(tabId)
        if (existing == null) {
            return JSONObject()
                .put("desktop_mode", enabled)
                .put("applied_to_future_tabs", true)
        }
        val res = runOnMainSync(tabId = tabId) { st, id ->
            applyDesktopSettings(st, enabled)
            if (st.url.isNotBlank()) {
                st.session.reload()
            }
            JSONObject()
                .put("desktop_mode", enabled)
                .put("tab_id", id)
                .put("reloaded", st.url.isNotBlank())
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Failed to set desktop mode") }
    }

    override fun openTab(url: String): JSONObject {
        val target = url.trim()
        if (target.isEmpty()) return JSONObject().put("error", "Missing url")
        val newId = nextTabId()
        hasActiveSession = true
        val res = runOnMainSync(tabId = newId) { st, id ->
            activeTabId = id
            st.url = target
            activeDisplayUrl = target
            st.session.loadUri(target)
            saveTabsState()
            JSONObject()
                .put("tab_id", id)
                .put("url", target)
                .put("status", "opened")
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Failed to open tab") }
    }

    override fun switchTab(tabId: String): JSONObject {
        val id = tabId.trim()
        val exists = synchronized(tabSessions) { tabSessions.containsKey(id) }
        if (!exists) return JSONObject().put("error", "Tab not found: $id")
        if (activeTabId != null && activeTabId != id) {
            captureTabPreview(activeTabId)
        }
        activeTabId = id
        saveTabsState()
        return JSONObject().put("active_tab", id)
    }

    fun listTabs(): List<BrowserTabMeta> {
        val out = mutableListOf<BrowserTabMeta>()
        synchronized(tabSessions) {
            tabSessions.forEach { (id, st) ->
                out.add(
                    BrowserTabMeta(
                        tabId = id,
                        url = st.url,
                        title = st.title,
                        isActive = id == activeTabId
                    )
                )
            }
        }
        return out
    }

    private fun evalRawJs(
        rawScript: String,
        tabId: String? = null,
        timeoutSec: Long = 10,
        targetPort: WebExtension.Port? = null
    ): JSONObject {
        val targetId = resolveTabId(tabId)
        val st = requireSessionState(targetId)
            ?: return JSONObject().put("error", "No active GeckoView tab: $targetId")

        val waitEnd = SystemClock.uptimeMillis() + 2500L
        while (targetPort == null && st.port == null && st.framePorts.isEmpty() && SystemClock.uptimeMillis() < waitEnd) {
            try {
                Thread.sleep(50L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
        }
        val port = targetPort ?: st.activeFramePort ?: st.port ?: st.framePorts.firstOrNull()
            ?: return JSONObject().put("error", "Page bridge not connected yet (tab $targetId)").put("tab_id", targetId)

        val reqId = "js_${evalCounter.incrementAndGet()}"
        val deferred = CompletableDeferred<JSONObject>()
        pendingJsCalls[reqId] = deferred
        val payload = JSONObject()
            .put("id", reqId)
            .put("script", "return ($rawScript);")
        mainHandler.post {
            runCatching { port.postMessage(payload) }.onFailure {
                pendingJsCalls.remove(reqId)?.complete(JSONObject().put("error", it.message ?: "Bridge post failed"))
            }
        }
        val result = runBlocking {
            withTimeoutOrNull(timeoutSec.coerceIn(1, 30) * 1000L) { deferred.await() }
        }
        pendingJsCalls.remove(reqId)
        return (result ?: JSONObject().put("error", "JavaScript evaluation timed out")).put("tab_id", targetId)
    }

    /**
     * Evaluates arbitrary JS directly via WebView.evaluateJavascript (no `new Function` / `eval`)
     * so pages with strict Content-Security-Policy (`script-src` without `'unsafe-eval'`) never block it.
     * Supports `await` / `Promise` return values and captures `console.log` output.
     */
    fun evalJs(script: String, tabId: String? = null, timeoutSec: Long = 10): JSONObject {
        val trimmed = script.trim()
        if (trimmed.isEmpty()) return JSONObject().put("error", "Empty script")
        val targetId = resolveTabId(tabId)
        val asyncId = "mei_${evalCounter.incrementAndGet()}"
        val looksLikeExpression = !trimmed.contains("return ") &&
            !trimmed.contains("return;") &&
            !trimmed.contains(";") &&
            !trimmed.contains("\n") &&
            !trimmed.contains("await ")
        val bodyCode = if (looksLikeExpression) "return ($trimmed);" else trimmed
        val directJs = """
            (function() {
                window.__meiAsync = window.__meiAsync || {};
                var __logs = [];
                var __origLog = console.log;
                console.log = function() {
                    __logs.push(Array.prototype.slice.call(arguments).map(function(a) {
                        return typeof a === 'object' ? JSON.stringify(a) : String(a);
                    }).join(' '));
                    __origLog.apply(console, arguments);
                };
                try {
                    var __ret = (async function() {
                        $bodyCode
                    })();
                    if (__ret && typeof __ret.then === 'function') {
                        __ret.then(function(val) {
                            console.log = __origLog;
                            window.__meiAsync['$asyncId'] = JSON.stringify({
                                done: true,
                                result: val === undefined ? (__logs.length ? __logs.join('\n') : null) : val
                            });
                        }, function(err) {
                            console.log = __origLog;
                            window.__meiAsync['$asyncId'] = JSON.stringify({
                                done: true,
                                error: String(err && err.message ? err.message : err)
                            });
                        });
                        return JSON.stringify({pending: true, async_id: '$asyncId'});
                    }
                    console.log = __origLog;
                    return JSON.stringify({
                        result: __ret === undefined ? (__logs.length ? __logs.join('\n') : null) : __ret
                    });
                } catch (__e) {
                    console.log = __origLog;
                    return JSON.stringify({error: String(__e && __e.message ? __e.message : __e)});
                }
            })()
        """.trimIndent()

        val initial = evalRawJs(directJs, tabId = targetId, timeoutSec = timeoutSec)
        if (!initial.optBoolean("pending", false)) return initial

        val deadline = SystemClock.uptimeMillis() + (timeoutSec.coerceIn(1, 30) * 1000L)
        while (SystemClock.uptimeMillis() < deadline) {
            try {
                Thread.sleep(100L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            val poll = evalRawJs(
                "(function(){ var v = window.__meiAsync && window.__meiAsync['$asyncId']; if (v) { delete window.__meiAsync['$asyncId']; return v; } return JSON.stringify({pending:true}); })()",
                tabId = targetId,
                timeoutSec = 5
            )
            if (!poll.optBoolean("pending", false)) {
                return poll
            }
        }
        evalRawJs("(function(){ if (window.__meiAsync) delete window.__meiAsync['$asyncId']; return JSON.stringify({ok:true}); })()", tabId = targetId)
        return JSONObject().put("error", "Async JavaScript timed out").put("tab_id", targetId)
    }

    fun navigate(url: String, tabId: String? = null): JSONObject {
        val target = url.trim()
        if (target.isEmpty()) return JSONObject().put("error", "Missing url")
        hasActiveSession = true
        recordVisitedUrl(target)
        val res = runOnMainSync(tabId = tabId) { st, id ->
            st.activeFramePort = null
            st.session.loadUri(target)
            JSONObject().put("navigated", target).put("tab_id", id)
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Navigate failed") }
    }

    override fun tabs(): JSONObject {
        val arr = JSONArray()
        listTabs().forEach { t ->
            arr.put(
                JSONObject()
                    .put("tab_id", t.tabId)
                    .put("url", t.url)
                    .put("title", t.title)
                    .put("active", t.isActive)
            )
        }
        return JSONObject().put("tabs", arr).put("active_tab", activeTabId.orEmpty())
    }

    fun snapshot(
        tabId: String? = null,
        offset: Int = 0,
        limit: Int = 60,
        onlyVisible: Boolean = true
    ): JSONObject {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(10, 120)
        val js = """
            (function() {
                try {
                    var vh = window.innerHeight || 800;
                    var sy = window.scrollY || 0;
                    var sh = Math.max(document.documentElement.scrollHeight || 0, document.body ? document.body.scrollHeight : 0);
                    var selector = 'a,button,input,textarea,select,[role=button],[role=link],[role=checkbox],[role=radio],[role=tab],[role=menuitem],[contenteditable=true]';
                    var nodes = [];
                    var roots = [document];
                    var iframeCount = 0;
                    var crossOriginIframes = 0;
                    function collectRoots(root) {
                        try {
                            var els = root.querySelectorAll(selector);
                            for (var k = 0; k < els.length; k++) nodes.push(els[k]);
                        } catch (_) {}
                        try {
                            var all = root.querySelectorAll('*');
                            for (var j = 0; j < all.length; j++) {
                                if (all[j].shadowRoot) {
                                    roots.push(all[j].shadowRoot);
                                    collectRoots(all[j].shadowRoot);
                                }
                            }
                        } catch (_) {}
                        try {
                            var frames = root.querySelectorAll('iframe,frame');
                            iframeCount += frames.length;
                            for (var f = 0; f < frames.length; f++) {
                                try {
                                    var fd = frames[f].contentDocument;
                                    if (fd) {
                                        roots.push(fd);
                                        collectRoots(fd);
                                    } else {
                                        crossOriginIframes++;
                                    }
                                } catch (_) {
                                    crossOriginIframes++;
                                }
                            }
                        } catch (_) {}
                    }
                    collectRoots(document);
                    var matched = [];
                    var visibleTextChunks = [];
                    for (var i = 0; i < nodes.length; i++) {
                        var el = nodes[i];
                        var ref = 'r' + i;
                        el.setAttribute('data-mei-ref', ref);
                        var rect = el.getBoundingClientRect();
                        var inView = rect.width > 0 && rect.height > 0 && rect.bottom >= -200 && rect.top <= (vh + 450);
                        if ($onlyVisible && !inView) continue;

                        var wrapLabel = el.closest ? el.closest('label') : null;
                        var forLabel = el.id ? document.querySelector('label[for="' + el.id.replace(/"/g, '\\"') + '"]') : null;
                        var labelText = (
                            (wrapLabel ? wrapLabel.innerText : '') ||
                            (forLabel ? forLabel.innerText : '') ||
                            el.innerText ||
                            el.placeholder ||
                            el.getAttribute('aria-label') ||
                            el.name ||
                            el.value ||
                            ''
                        ).trim().replace(/\s+/g, ' ').slice(0, 90);

                        var item = {
                            ref: ref,
                            tag: el.tagName.toLowerCase(),
                            type: el.type || '',
                            name: el.name || '',
                            label: labelText,
                            disabled: !!el.disabled
                        };
                        if (el.type === 'radio' || el.type === 'checkbox') {
                            item.checked = !!el.checked;
                            item.value = el.value || '';
                        } else if (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.tagName === 'SELECT') {
                            item.value = (el.value || '').slice(0, 60);
                        }
                        matched.push(item);
                    }

                    // Capture text nodes currently near the viewport (avoiding outer wrapper divs)
                    var seenText = {};
                    var totalLen = 0;
                    for (var ri = 0; ri < roots.length && totalLen < 3500; ri++) {
                        var rootDoc = roots[ri];
                        var textRoot = rootDoc.body || rootDoc;
                        if (!textRoot) continue;
                        var walker = document.createTreeWalker(textRoot, NodeFilter.SHOW_TEXT, null, false);
                        var tNode;
                        while ((tNode = walker.nextNode()) && totalLen < 3500) {
                            var txt = (tNode.nodeValue || '').trim().replace(/\s+/g, ' ');
                            if (txt.length < 2) continue;
                            var parent = tNode.parentElement;
                            if (!parent) continue;
                            var tag = parent.tagName;
                            if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') continue;
                            var r2 = parent.getBoundingClientRect();
                            if (r2.width > 0 && r2.height > 0 && r2.bottom >= -120 && r2.top <= vh + 280) {
                                if (!seenText[txt]) {
                                    seenText[txt] = true;
                                    visibleTextChunks.push(txt);
                                    totalLen += txt.length + 1;
                                }
                            }
                        }
                    }
                    var pageText = visibleTextChunks.join('\n').slice(0, 3500);

                    return JSON.stringify({
                        title: document.title,
                        url: location.href,
                        scroll_y: Math.round(sy),
                        max_scroll_y: Math.max(0, Math.round(sh - vh)),
                        total_elements: nodes.length,
                        matched_count: matched.length,
                        iframe_count: iframeCount,
                        cross_origin_iframes: crossOriginIframes,
                        offset: $safeOffset,
                        text: pageText,
                        elements: matched.slice($safeOffset, $safeOffset + $safeLimit)
                    });
                } catch (e) {
                    return JSON.stringify({error: String(e && e.message ? e.message : e)});
                }
            })()
        """.trimIndent()
        val targetId = resolveTabId(tabId)
        val st = requireSessionState(targetId)
            ?: return JSONObject().put("error", "No active GeckoView tab: $targetId")
        val topPort = st.port ?: st.framePorts.firstOrNull()
        val topRes = evalRawJs(js, tabId = tabId, targetPort = topPort)
        val topMatched = topRes.optInt("matched_count", 0)
        val topText = topRes.optString("text", "")
        if (topMatched > 0 || topText.isNotBlank()) {
            st.activeFramePort = null
            return topRes
        }
        val subFrames = st.framePorts.filter { it !== topPort }
        var bestRes: JSONObject? = null
        var bestPort: WebExtension.Port? = null
        var bestScore = 0
        for ((idx, fp) in subFrames.withIndex()) {
            val fRes = evalRawJs(js, tabId = tabId, timeoutSec = 3, targetPort = fp)
            if (fRes.has("error")) continue
            val score = fRes.optInt("matched_count", 0) * 10 + fRes.optString("text", "").length
            if (score > bestScore) {
                bestScore = score
                bestRes = fRes.put("frame_index", idx)
                bestPort = fp
            }
        }
        if (bestRes != null && bestPort != null) {
            st.activeFramePort = bestPort
            bestRes.put("iframe_count", topRes.optInt("iframe_count", subFrames.size))
            bestRes.put("cross_origin_iframes", topRes.optInt("cross_origin_iframes", subFrames.size))
            return bestRes
        }
        return topRes
    }

    fun batchActions(actions: JSONArray, tabId: String? = null): JSONObject {
        val results = JSONArray()
        for (i in 0 until actions.length()) {
            val act = actions.optJSONObject(i) ?: continue
            val kind = act.optString("action").lowercase().trim()
            val ref = act.optString("ref")
            val res = when (kind) {
                "click" -> click(ref, tabId = tabId)
                "type" -> type(ref, act.optString("text"), tabId = tabId)
                "select" -> selectOption(ref, act.optString("value"), tabId = tabId)
                "press_key" -> pressKey(act.optString("key", "Enter"), ref.ifBlank { null }, tabId = tabId)
                "scroll" -> scroll(act.optString("direction", "down"), act.optInt("amount", 500), tabId = tabId)
                else -> JSONObject().put("error", "Unknown batch action: $kind")
            }
            results.put(JSONObject().put("index", i).put("action", kind).put("result", res))
        }
        return JSONObject()
            .put("completed", results.length())
            .put("results", results)
    }

    private fun typeFast(ref: String, text: String, tabId: String? = null): JSONObject {
        val safeRef = JSONObject.quote(ref.trim())
        val safeText = JSONObject.quote(text)
        val js = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                if (!el) return JSON.stringify({error: 'Element not found: ' + $safeRef});
                el.scrollIntoView({behavior: 'smooth', block: 'center', inline: 'center'});
                el.focus();
                var val = $safeText;
                var proto = el.tagName === 'TEXTAREA'
                    ? window.HTMLTextAreaElement.prototype
                    : window.HTMLInputElement.prototype;
                var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                var prev = el.value;
                if (desc && desc.set) desc.set.call(el, val); else el.value = val;
                if (el._valueTracker) el._valueTracker.setValue(prev);
                el.dispatchEvent(new InputEvent('input', {bubbles: true, inputType: 'insertText', data: val}));
                el.dispatchEvent(new Event('change', {bubbles: true}));
                el.dispatchEvent(new Event('blur', {bubbles: true}));
                return JSON.stringify({typed: true, ref: $safeRef, value: el.value});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    private fun highlightAndScrollJs(elVar: String): String = """
        $elVar.scrollIntoView({behavior: 'smooth', block: 'center', inline: 'center'});
        (function(__target) {
            var __prevOutline = __target.style.outline;
            var __prevShadow = __target.style.boxShadow;
            var __prevOffset = __target.style.outlineOffset;
            var __prevTrans = __target.style.transition;
            __target.style.transition = 'outline-color 320ms ease, box-shadow 320ms ease';
            __target.style.outline = '2px solid #4C8DF6';
            __target.style.outlineOffset = '2px';
            __target.style.boxShadow = '0 0 0 5px rgba(76, 141, 246, 0.22)';
            setTimeout(function() {
                __target.style.outlineColor = 'transparent';
                __target.style.boxShadow = '0 0 0 8px rgba(76, 141, 246, 0)';
                setTimeout(function() {
                    __target.style.outline = __prevOutline;
                    __target.style.boxShadow = __prevShadow;
                    __target.style.outlineOffset = __prevOffset;
                    __target.style.transition = __prevTrans;
                }, 320);
            }, 260);
        })($elVar);
    """.trimIndent()

    private fun tapRippleJs(xExpr: String, yExpr: String): String = """
        (function(__rx, __ry) {
            if (!document.body) return;
            var __ring = document.createElement('div');
            __ring.style.cssText = 'position:fixed;left:' + (__rx - 14) + 'px;top:' + (__ry - 14) +
                'px;width:28px;height:28px;border-radius:9999px;border:2px solid #4C8DF6;' +
                'background:rgba(76,141,246,0.14);pointer-events:none;z-index:2147483647;' +
                'transform:scale(0.5);opacity:0.95;transition:transform 360ms ease-out,opacity 360ms ease-out;';
            document.body.appendChild(__ring);
            requestAnimationFrame(function() {
                __ring.style.transform = 'scale(1.7)';
                __ring.style.opacity = '0';
            });
            setTimeout(function() { __ring.remove(); }, 400);
        })($xExpr, $yExpr);
    """.trimIndent()

    fun click(ref: String, tabId: String? = null): JSONObject {
        val safe = JSONObject.quote(ref.trim())
        val js = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safe + ']') || document.querySelector($safe);
                if (!el) return JSON.stringify({error: 'Element not found: ' + $safe});
                ${highlightAndScrollJs("el")}
                var __r = el.getBoundingClientRect();
                ${tapRippleJs("__r.left + __r.width / 2", "__r.top + __r.height / 2")}
                setTimeout(function() { try { el.click(); } catch (_) {} }, 90);
                return JSON.stringify({clicked: $safe});
            })()
        """.trimIndent()
        val res = evalRawJs(js, tabId = tabId)
        if (!res.has("error")) {
            try { Thread.sleep(130L) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
        }
        return res
    }

    fun clickAt(x: Float, y: Float, tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { st, id ->
            val gv = st.view
            if (gv != null) {
                val downTime = SystemClock.uptimeMillis()
                val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
                val up = MotionEvent.obtain(downTime, downTime + 40, MotionEvent.ACTION_UP, x, y, 0)
                gv.dispatchTouchEvent(down)
                gv.dispatchTouchEvent(up)
                down.recycle()
                up.recycle()
            }
            JSONObject().put("clicked_at", "$x,$y").put("tab_id", id)
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "click_at failed") }
    }

    fun selectOption(ref: String, value: String, tabId: String? = null): JSONObject {
        val safeRef = JSONObject.quote(ref.trim())
        val safeVal = JSONObject.quote(value)
        val js = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                if (!el) return JSON.stringify({error: 'Element not found: ' + $safeRef});
                ${highlightAndScrollJs("el")}
                el.focus();
                var target = $safeVal;
                var matched = false;
                if (el.options) {
                    for (var i = 0; i < el.options.length; i++) {
                        if (el.options[i].value === target || el.options[i].text.trim() === target) {
                            el.selectedIndex = i;
                            matched = true;
                            break;
                        }
                    }
                }
                if (!matched) el.value = target;
                el.dispatchEvent(new Event('input', {bubbles: true}));
                el.dispatchEvent(new Event('change', {bubbles: true}));
                return JSON.stringify({selected: el.value, ref: $safeRef});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun uploadFile(ref: String, filename: String, tabId: String? = null): JSONObject {
        val ctx = appContext ?: return JSONObject().put("error", "WebViewController not initialized")
        val uploadDir = java.io.File(ctx.filesDir, "browser_uploads").apply { mkdirs() }
        val homeDir = runCatching { ToolDaemon.homeDir }.getOrElse { java.io.File(ctx.filesDir, "home") }
        val homeUploadsDir = java.io.File(homeDir, "browser_uploads")
        val alpineRootDir = java.io.File(ctx.filesDir, "alpine/root")
        val alpineUploadsDir = java.io.File(alpineRootDir, "browser_uploads")
        val cleanName = filename.trim().substringAfterLast('/')
        if (cleanName.isBlank()) return JSONObject().put("error", "Empty filename")
        val candidates = listOf(uploadDir, alpineUploadsDir, homeUploadsDir, alpineRootDir, homeDir).mapNotNull { dir ->
            val f = java.io.File(dir, cleanName)
            if (f.canonicalPath.startsWith(dir.canonicalPath) && f.exists() && f.isFile) f else null
        }
        val artifactCandidate = java.io.File(ctx.filesDir, "Artifact")
            .listFiles()
            ?.filter { it.isDirectory }
            ?.mapNotNull { dir ->
                val f = java.io.File(dir, cleanName)
                if (f.canonicalPath.startsWith(dir.canonicalPath) && f.exists() && f.isFile) f else null
            }
            ?.maxByOrNull { it.lastModified() }
        val file = candidates.firstOrNull() ?: artifactCandidate
            ?: return JSONObject().put(
                "error",
                "File not found: $cleanName (checked ${uploadDir.absolutePath}, ${alpineUploadsDir.absolutePath}, ${homeUploadsDir.absolutePath}, Artifact/*)"
            )
        val bytes = file.readBytes()
        val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        val mime = java.net.URLConnection.guessContentTypeFromName(file.name) ?: "application/octet-stream"
        val safeRef = JSONObject.quote(ref.trim())
        val safeName = JSONObject.quote(file.name)
        val safeMime = JSONObject.quote(mime)
        val safeB64 = JSONObject.quote(b64)
        val js = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                if (!el) return JSON.stringify({error: 'Element not found: ' + $safeRef});
                if (el.tagName !== 'INPUT' || el.type !== 'file') return JSON.stringify({error: 'Target is not <input type="file">'});
                ${highlightAndScrollJs("el")}
                var bin = atob($safeB64);
                var arr = new Uint8Array(bin.length);
                for (var i = 0; i < bin.length; i++) arr[i] = bin.charCodeAt(i);
                var f = new File([arr], $safeName, {type: $safeMime});
                var dt = new DataTransfer();
                dt.items.add(f);
                el.files = dt.files;
                el.dispatchEvent(new Event('input', {bubbles: true}));
                el.dispatchEvent(new Event('change', {bubbles: true}));
                return JSON.stringify({uploaded: $safeName, size: arr.length, mime: $safeMime, ref: $safeRef});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun dragAndDrop(fromRef: String, toRef: String, tabId: String? = null): JSONObject {
        val safeFrom = JSONObject.quote(fromRef.trim())
        val safeTo = JSONObject.quote(toRef.trim())
        val js = """
            (function() {
                try {
                    var src = document.querySelector('[data-mei-ref=' + $safeFrom + ']') || document.querySelector($safeFrom);
                    var dst = document.querySelector('[data-mei-ref=' + $safeTo + ']') || document.querySelector($safeTo);
                    if (!src) return JSON.stringify({error: 'Source element not found: ' + $safeFrom});
                    if (!dst) return JSON.stringify({error: 'Target element not found: ' + $safeTo});
                    ${highlightAndScrollJs("src")}
                    var rect = dst.getBoundingClientRect();
                    var cx = rect.left + rect.width / 2;
                    var cy = rect.top + rect.height / 2;
                    var dt = typeof DataTransfer !== 'undefined' ? new DataTransfer() : null;
                    var makeEv = function(type) {
                        try {
                            return new DragEvent(type, {bubbles: true, cancelable: true, clientX: cx, clientY: cy, dataTransfer: dt});
                        } catch (_) {
                            var ev = new CustomEvent(type, {bubbles: true, cancelable: true});
                            ev.dataTransfer = dt;
                            ev.clientX = cx;
                            ev.clientY = cy;
                            return ev;
                        }
                    };
                    src.dispatchEvent(makeEv('dragstart'));
                    dst.dispatchEvent(makeEv('dragenter'));
                    dst.dispatchEvent(makeEv('dragover'));
                    dst.dispatchEvent(makeEv('drop'));
                    src.dispatchEvent(makeEv('dragend'));
                    ${tapRippleJs("cx", "cy")}
                    return JSON.stringify({dragged_from: $safeFrom, dropped_on: $safeTo});
                } catch (e) {
                    return JSON.stringify({error: String(e)});
                }
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun pressKey(key: String, ref: String? = null, tabId: String? = null): JSONObject {
        val safeKey = JSONObject.quote(key.trim().ifEmpty { "Enter" })
        val safeRef = JSONObject.quote(ref?.trim().orEmpty())
        val js = """
            (function() {
                var r = $safeRef;
                var el = r ? (document.querySelector('[data-mei-ref=' + r + ']') || document.querySelector(r)) : (document.activeElement || document.body);
                if (!el) return JSON.stringify({error: 'Element not found'});
                var k = $safeKey;
                el.dispatchEvent(new KeyboardEvent('keydown', {key: k, bubbles: true, cancelable: true}));
                el.dispatchEvent(new KeyboardEvent('keypress', {key: k, bubbles: true, cancelable: true}));
                el.dispatchEvent(new KeyboardEvent('keyup', {key: k, bubbles: true, cancelable: true}));
                if (k === 'Enter' && el.form && typeof el.form.requestSubmit === 'function') {
                    el.form.requestSubmit();
                } else if (k === 'Enter' && el.form) {
                    el.form.submit();
                }
                return JSON.stringify({pressed: k});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun goBack(tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { st, id ->
            if (st.canGoBack) {
                st.session.goBack()
                JSONObject().put("backed", true).put("tab_id", id)
            } else {
                JSONObject().put("backed", false).put("error", "Cannot go back")
            }
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "back failed") }
    }

    fun goForward(tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { st, id ->
            if (st.canGoForward) {
                st.session.goForward()
                JSONObject().put("forwarded", true).put("tab_id", id)
            } else {
                JSONObject().put("forwarded", false).put("error", "Cannot go forward")
            }
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "forward failed") }
    }

    fun reload(tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { st, id ->
            st.session.reload()
            JSONObject().put("reloaded", true).put("tab_id", id)
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "reload failed") }
    }

    fun waitFor(selector: String?, text: String?, timeoutMs: Int, tabId: String? = null): JSONObject {
        val deadline = SystemClock.uptimeMillis() + timeoutMs.coerceIn(250, 20000)
        val sel = selector?.trim().orEmpty()
        val txt = text?.trim().orEmpty()
        val safeSel = JSONObject.quote(sel)
        val safeTxt = JSONObject.quote(txt)
        while (SystemClock.uptimeMillis() < deadline) {
            val check = evalRawJs(
                """
                (function() {
                    var s = $safeSel;
                    var t = $safeTxt;
                    var hasSel = !s || !!document.querySelector(s);
                    var bodyText = document.body ? document.body.innerText : '';
                    var hasTxt = !t || bodyText.indexOf(t) !== -1;
                    return JSON.stringify({matched: hasSel && hasTxt});
                })()
                """.trimIndent(),
                tabId = tabId
            )
            if (check.optBoolean("matched", false)) {
                return JSONObject().put("matched", true).put("selector", sel).put("text", txt)
            }
            try {
                Thread.sleep(250L)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
        }
        return JSONObject().put("matched", false).put("error", "Timed out waiting for selector/text")
    }

    fun type(ref: String, text: String, tabId: String? = null): JSONObject {
        val safeRef = JSONObject.quote(ref.trim())
        val prepJs = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                if (!el) return JSON.stringify({error: 'Element not found: ' + $safeRef});
                ${highlightAndScrollJs("el")}
                el.focus();
                var proto = el.tagName === 'TEXTAREA'
                    ? window.HTMLTextAreaElement.prototype
                    : window.HTMLInputElement.prototype;
                var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                if (desc && desc.set) desc.set.call(el, ''); else el.value = '';
                if (el._valueTracker) el._valueTracker.setValue('');
                return JSON.stringify({ready: true});
            })()
        """.trimIndent()
        val prepRes = evalRawJs(prepJs, tabId = tabId)
        if (prepRes.has("error")) return prepRes

        // ~50 chars/sec with human-like jitter (12..28ms per step); chunk slightly for very long text
        val stepSize = if (text.length > 120) 3 else 1
        val sb = StringBuilder()
        var idx = 0
        while (idx < text.length) {
            val end = (idx + stepSize).coerceAtMost(text.length)
            val chunk = text.substring(idx, end)
            sb.append(chunk)
            val safeAcc = JSONObject.quote(sb.toString())
            val safeChunk = JSONObject.quote(chunk)
            val charJs = """
                (function() {
                    var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                    if (!el) return JSON.stringify({error: 'Element lost'});
                    var proto = el.tagName === 'TEXTAREA'
                        ? window.HTMLTextAreaElement.prototype
                        : window.HTMLInputElement.prototype;
                    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                    var prev = el.value;
                    if (desc && desc.set) desc.set.call(el, $safeAcc); else el.value = $safeAcc;
                    if (el._valueTracker) el._valueTracker.setValue(prev);
                    el.dispatchEvent(new KeyboardEvent('keydown', {key: $safeChunk, bubbles: true}));
                    el.dispatchEvent(new InputEvent('input', {bubbles: true, inputType: 'insertText', data: $safeChunk}));
                    el.dispatchEvent(new KeyboardEvent('keyup', {key: $safeChunk, bubbles: true}));
                    return JSON.stringify({ok: true});
                })()
            """.trimIndent()
            evalRawJs(charJs, tabId = tabId)
            try {
                Thread.sleep(Random.nextLong(12L, 28L))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            idx = end
        }

        val finishJs = """
            (function() {
                var el = document.querySelector('[data-mei-ref=' + $safeRef + ']') || document.querySelector($safeRef);
                if (!el) return JSON.stringify({error: 'Element not found'});
                el.dispatchEvent(new Event('change', {bubbles: true}));
                el.dispatchEvent(new Event('blur', {bubbles: true}));
                return JSON.stringify({typed: true, ref: $safeRef, value: el.value});
            })()
        """.trimIndent()
        return evalRawJs(finishJs, tabId = tabId)
    }

    fun scroll(direction: String, amount: Int, tabId: String? = null): JSONObject {
        val dy = when (direction.lowercase()) {
            "up" -> -amount
            "down" -> amount
            else -> amount
        }
        evalRawJs("JSON.stringify({started: (window.scrollBy({top: $dy, behavior: 'smooth'}), true)})", tabId = tabId)
        try {
            Thread.sleep(280L)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        return evalRawJs("JSON.stringify({scrolled: $dy, y: Math.round(window.scrollY)})", tabId = tabId)
    }

    fun readText(offset: Int = 0, limit: Int = 6000, tabId: String? = null): JSONObject {
        val safeOff = offset.coerceAtLeast(0)
        val safeLim = limit.coerceIn(500, 12000)
        val js = """
            (function() {
                var full = document.body ? document.body.innerText : '';
                var chunk = full.slice($safeOff, $safeOff + $safeLim);
                return JSON.stringify({
                    offset: $safeOff,
                    limit: $safeLim,
                    total_length: full.length,
                    has_more: ($safeOff + $safeLim) < full.length,
                    text: chunk
                });
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun scrollTo(target: String, tabId: String? = null): JSONObject {
        val cleaned = target.trim()
        val safe = JSONObject.quote(cleaned)
        val js = """
            (function() {
                var t = $safe;
                if (t === 'top') {
                    window.scrollTo({top: 0, behavior: 'instant'});
                } else if (t === 'bottom') {
                    window.scrollTo({top: document.body ? document.body.scrollHeight : 0, behavior: 'instant'});
                } else if (/^-?\d+$/.test(t)) {
                    window.scrollTo({top: Number(t), behavior: 'instant'});
                } else {
                    var el = document.querySelector('[data-mei-ref=' + t + ']') || document.querySelector(t);
                    if (!el) return JSON.stringify({error: 'Target not found: ' + t});
                    el.scrollIntoView({behavior: 'instant', block: 'center', inline: 'center'});
                }
                return JSON.stringify({scroll_y: Math.round(window.scrollY)});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun queryElements(selector: String, limit: Int = 50, tabId: String? = null): JSONObject {
        val safeSel = JSONObject.quote(selector.trim())
        val safeLim = limit.coerceIn(1, 100)
        val js = """
            (function() {
                try {
                    var list = document.querySelectorAll($safeSel);
                    var out = [];
                    for (var i = 0; i < list.length && out.length < $safeLim; i++) {
                        var el = list[i];
                        var ref = el.getAttribute('data-mei-ref') || '';
                        out.push({
                            ref: ref,
                            tag: el.tagName.toLowerCase(),
                            id: el.id || '',
                            name: el.name || '',
                            type: el.type || '',
                            value: (el.value || '').slice(0, 60),
                            checked: (el.type === 'radio' || el.type === 'checkbox') ? !!el.checked : undefined,
                            text: (el.innerText || '').trim().slice(0, 80)
                        });
                    }
                    return JSON.stringify({total_matched: list.length, elements: out});
                } catch (e) {
                    return JSON.stringify({error: String(e && e.message ? e.message : e)});
                }
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun screenshot(tabId: String? = null): JSONObject {
        val targetId = resolveTabId(tabId)
        val st = requireSessionState(targetId)
            ?: return JSONObject().put("error", "No active GeckoView tab: $targetId")
        val gv = st.view ?: return JSONObject().put("error", "GeckoView not attached to screen")
        val latch = CountDownLatch(1)
        var out = JSONObject().put("error", "Screenshot timed out")
        mainHandler.post {
            gv.capturePixels().accept(
                { bmp ->
                    if (bmp != null) {
                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.PNG, 85, baos)
                        val w = bmp.width
                        val h = bmp.height
                        bmp.recycle()
                        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                        out = JSONObject()
                            .put("tab_id", targetId)
                            .put("mimeType", "image/png")
                            .put("width", w)
                            .put("height", h)
                            .put("base64", b64)
                    } else {
                        out = JSONObject().put("error", "Empty pixel buffer")
                    }
                    latch.countDown()
                },
                { err ->
                    out = JSONObject().put("error", err?.message ?: "Screenshot failed")
                    latch.countDown()
                }
            )
        }
        latch.await(10, TimeUnit.SECONDS)
        return out
    }
}
