package com.shado.localai.tools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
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
    private val mainHandler = Handler(Looper.getMainLooper())
    private val tabCounter = AtomicInteger(0)
    private val evalCounter = AtomicInteger(0)
    private val tabWebViews = LinkedHashMap<String, WebView>()
    private var appContext: Context? = null

    var activeTabId by mutableStateOf<String?>(null)
        private set

    var hasActiveSession by mutableStateOf(false)
        private set

    var desktopMode by mutableStateOf(false)
        private set

    val tabIds = mutableStateListOf<String>()

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
    }

    fun attach(webView: WebView, tabId: String? = null): String {
        val id = tabId ?: activeTabId ?: nextTabId()
        synchronized(tabWebViews) {
            tabWebViews[id] = webView
            if (!tabIds.contains(id)) tabIds.add(id)
        }
        activeTabId = id
        hasActiveSession = true
        return id
    }

    private fun nextTabId(): String = "tab_${tabCounter.incrementAndGet()}"

    fun closeTab(tabId: String): JSONObject {
        synchronized(tabWebViews) {
            val wv = tabWebViews.remove(tabId)
            (wv?.parent as? ViewGroup)?.removeView(wv)
            wv?.destroy()
            if (activeTabId == tabId) {
                activeTabId = tabWebViews.keys.firstOrNull()
            }
        }
        saveTabsState()
        return JSONObject().put("closed", tabId)
    }

    fun clearCache(): JSONObject {
        runOnMainSync { wv, _ ->
            wv.clearCache(true)
            JSONObject().put("cache_cleared", true)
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
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
        return JSONObject().put("cookies_cleared", true)
    }

    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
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
        val prefs = ctx.getSharedPreferences("mei_browser_tabs", Context.MODE_PRIVATE)
        val raw = prefs.getString("tabs_json", null) ?: return
        val savedActive = prefs.getString("active_tab_id", null)
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("tab_id").trim()
                val url = obj.optString("url").trim()
                if (id.isNotEmpty() && !tabWebViews.containsKey(id)) {
                    getOrCreateWebView(ctx, id)
                    if (url.isNotEmpty() && url != "about:blank") {
                        navigate(url, tabId = id)
                    }
                }
            }
            if (!savedActive.isNullOrBlank() && tabWebViews.containsKey(savedActive)) {
                activeTabId = savedActive
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(context: Context, tabId: String? = null): WebView {
        init(context)
        val targetId = tabId ?: activeTabId ?: nextTabId()
        synchronized(tabWebViews) {
            val existing = tabWebViews[targetId]
            if (existing != null) {
                (existing.parent as? ViewGroup)?.removeView(existing)
                activeTabId = targetId
                hasActiveSession = true
                return existing
            }
            val created = WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                applyDesktopSettings(this, desktopMode)
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                val w = if (desktopMode) 1280 else 1080
                val h = if (desktopMode) 800 else 1920
                measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
                )
                layout(0, 0, w, h)
            }
            tabWebViews[targetId] = created
            if (!tabIds.contains(targetId)) tabIds.add(targetId)
            activeTabId = targetId
            hasActiveSession = true
            return created
        }
    }

    private fun resolveTabId(tabId: String?): String {
        val cleaned = tabId?.trim().orEmpty()
        if (cleaned.isNotEmpty()) return cleaned
        return activeTabId ?: synchronized(tabWebViews) {
            tabWebViews.keys.firstOrNull() ?: nextTabId()
        }
    }

    private fun requireWebView(tabId: String?): WebView? {
        val id = resolveTabId(tabId)
        return synchronized(tabWebViews) { tabWebViews[id] }
    }

    private fun <T> runOnMainSync(
        tabId: String? = null,
        timeoutSec: Long = 10,
        block: (WebView, String) -> T
    ): Result<T> {
        val targetId = resolveTabId(tabId)
        val existing = requireWebView(targetId)
        val ctx = appContext
        if (existing == null && ctx == null) {
            return Result.failure(IllegalStateException("No active WebView context initialized."))
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            val wv = existing ?: getOrCreateWebView(ctx!!, targetId)
            return runCatching { block(wv, targetId) }
        }
        val latch = CountDownLatch(1)
        var result: Result<T> = Result.failure(IllegalStateException("Timed out"))
        mainHandler.post {
            val wv = requireWebView(targetId) ?: getOrCreateWebView(ctx!!, targetId)
            result = runCatching { block(wv, targetId) }
            latch.countDown()
        }
        latch.await(timeoutSec, TimeUnit.SECONDS)
        return result
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyDesktopSettings(wv: WebView, enabled: Boolean) {
        wv.settings.userAgentString = if (enabled) DESKTOP_USER_AGENT else null
        wv.settings.useWideViewPort = enabled
        wv.settings.loadWithOverviewMode = enabled
    }

    fun setDesktopMode(enabled: Boolean, tabId: String? = null): JSONObject {
        desktopMode = enabled
        val existing = requireWebView(tabId)
        if (existing == null) {
            return JSONObject()
                .put("desktop_mode", enabled)
                .put("applied_to_future_tabs", true)
        }
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            applyDesktopSettings(wv, enabled)
            val w = if (enabled) 1280 else 1080
            val h = if (enabled) 800 else 1920
            if (wv.parent == null) {
                wv.measure(
                    View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
                )
                wv.layout(0, 0, w, h)
            }
            if (!wv.url.isNullOrBlank()) {
                wv.reload()
            }
            JSONObject()
                .put("desktop_mode", enabled)
                .put("tab_id", id)
                .put("reloaded", !wv.url.isNullOrBlank())
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Failed to set desktop mode") }
    }

    override fun openTab(url: String): JSONObject {
        val target = url.trim()
        if (target.isEmpty()) return JSONObject().put("error", "Missing url")
        val newId = nextTabId()
        hasActiveSession = true
        val res = runOnMainSync(tabId = newId) { wv, id ->
            activeTabId = id
            wv.loadUrl(target)
            JSONObject()
                .put("tab_id", id)
                .put("url", target)
                .put("status", "opened")
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Failed to open tab") }
    }

    override fun switchTab(tabId: String): JSONObject {
        val id = tabId.trim()
        val exists = synchronized(tabWebViews) { tabWebViews.containsKey(id) }
        if (!exists) return JSONObject().put("error", "Tab not found: $id")
        activeTabId = id
        return JSONObject().put("active_tab", id)
    }

    fun listTabs(): List<BrowserTabMeta> {
        val ctx = appContext
        val ids = synchronized(tabWebViews) { tabWebViews.keys.toList() }
        if (ids.isEmpty() && ctx == null) return emptyList()
        if (ids.isEmpty()) return emptyList()
        val out = mutableListOf<BrowserTabMeta>()
        val collect = {
            synchronized(tabWebViews) {
                tabWebViews.forEach { (id, wv) ->
                    out.add(
                        BrowserTabMeta(
                            tabId = id,
                            url = wv.url.orEmpty(),
                            title = wv.title.orEmpty(),
                            isActive = id == activeTabId
                        )
                    )
                }
            }
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            collect()
            return out
        }
        val latch = CountDownLatch(1)
        mainHandler.post {
            collect()
            latch.countDown()
        }
        latch.await(5, TimeUnit.SECONDS)
        return out
    }

    private fun evalRawJs(rawScript: String, tabId: String? = null, timeoutSec: Long = 10): JSONObject {
        val targetId = resolveTabId(tabId)
        val existing = requireWebView(targetId)
        val ctx = appContext
        if (existing == null && ctx == null) {
            return JSONObject().put("error", "No active WebView context initialized.")
        }
        val latch = CountDownLatch(1)
        var rawResult = "null"
        mainHandler.post {
            val wv = requireWebView(targetId) ?: getOrCreateWebView(ctx!!, targetId)
            wv.evaluateJavascript(rawScript) { value ->
                rawResult = value ?: "null"
                latch.countDown()
            }
        }
        if (!latch.await(timeoutSec, TimeUnit.SECONDS)) {
            return JSONObject().put("error", "JavaScript evaluation timed out")
        }
        val parsed = runCatching {
            val unquoted = org.json.JSONTokener(rawResult).nextValue()
            when (unquoted) {
                is String -> JSONObject(unquoted)
                is JSONObject -> unquoted
                else -> JSONObject().put("result", rawResult)
            }
        }.getOrElse { JSONObject().put("result", rawResult) }
        return parsed.put("tab_id", targetId)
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
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            wv.loadUrl(target)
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
                    var nodes = document.querySelectorAll('a,button,input,textarea,select,[role=button],[role=link],[role=checkbox],[role=radio],[role=tab],[role=menuitem],[contenteditable=true]');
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
                    if (document.body) {
                        var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, null, false);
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
                        offset: $safeOffset,
                        text: pageText,
                        elements: matched.slice($safeOffset, $safeOffset + $safeLimit)
                    });
                } catch (e) {
                    return JSON.stringify({error: String(e && e.message ? e.message : e)});
                }
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun batchActions(actions: JSONArray, tabId: String? = null): JSONObject {
        val results = JSONArray()
        for (i in 0 until actions.length()) {
            val act = actions.optJSONObject(i) ?: continue
            val kind = act.optString("action").lowercase().trim()
            val ref = act.optString("ref")
            val res = when (kind) {
                "click" -> click(ref, tabId = tabId)
                "type" -> typeFast(ref, act.optString("text"), tabId = tabId)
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
                el.click();
                return JSON.stringify({clicked: $safe});
            })()
        """.trimIndent()
        return evalRawJs(js, tabId = tabId)
    }

    fun clickAt(x: Float, y: Float, tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            val downTime = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(downTime, downTime + 40, MotionEvent.ACTION_UP, x, y, 0)
            wv.dispatchTouchEvent(down)
            wv.dispatchTouchEvent(up)
            down.recycle()
            up.recycle()
            val cssX = (x / wv.resources.displayMetrics.density).toInt()
            val cssY = (y / wv.resources.displayMetrics.density).toInt()
            wv.evaluateJavascript(tapRippleJs(cssX.toString(), cssY.toString()), null)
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
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            if (wv.canGoBack()) {
                wv.goBack()
                JSONObject().put("backed", true).put("tab_id", id)
            } else {
                JSONObject().put("backed", false).put("error", "Cannot go back")
            }
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "back failed") }
    }

    fun goForward(tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            if (wv.canGoForward()) {
                wv.goForward()
                JSONObject().put("forwarded", true).put("tab_id", id)
            } else {
                JSONObject().put("forwarded", false).put("error", "Cannot go forward")
            }
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "forward failed") }
    }

    fun reload(tabId: String? = null): JSONObject {
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            wv.reload()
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
        val res = runOnMainSync(tabId = tabId) { wv, id ->
            if (wv.width <= 0 || wv.height <= 0) {
                wv.measure(
                    View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
                )
                wv.layout(0, 0, 1080, 1920)
            }
            val w = wv.width.coerceAtLeast(1)
            val h = wv.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            wv.draw(canvas)
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 85, baos)
            bmp.recycle()
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            JSONObject()
                .put("tab_id", id)
                .put("mimeType", "image/png")
                .put("width", w)
                .put("height", h)
                .put("base64", b64)
        }
        return res.getOrElse { JSONObject().put("error", it.message ?: "Screenshot failed") }
    }
}
