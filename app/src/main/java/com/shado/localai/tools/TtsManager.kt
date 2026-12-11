package com.shado.localai.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

class TtsManager(context: Context) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var initialized = false
    private var pendingSpeak: (() -> Unit)? = null

    var isReady by mutableStateOf(false)
        private set
    var engineName by mutableStateOf("Android System TTS")
        private set
    var speakingMessageId by mutableStateOf<Long?>(null)
        private set

    init {
        ensureInit()
    }

    private fun ensureInit() {
        if (tts != null) return
        tts = TextToSpeech(appCtx) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    engine?.language = Locale.getDefault()
                    engineName = engine?.defaultEngine?.substringAfterLast('.')?.ifBlank { "Android System TTS" }
                        ?: "Android System TTS"
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            if (utteranceId?.endsWith("_last") == true) {
                                mainHandler.post { speakingMessageId = null }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post { speakingMessageId = null }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post { speakingMessageId = null }
                        }
                    })
                    initialized = true
                    isReady = true
                    pendingSpeak?.invoke()
                    pendingSpeak = null
                } else {
                    isReady = false
                    speakingMessageId = null
                }
            }
        }
    }

    fun speak(messageId: Long?, rawText: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        val clean = stripMarkdownForSpeech(rawText)
        if (clean.isBlank()) return

        if (messageId != null && speakingMessageId == messageId) {
            stop()
            return
        }

        lateinit var action: () -> Unit
        action = {
            val engine = tts
            if (engine != null && initialized) {
                engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
                engine.setPitch(pitch.coerceIn(0.5f, 1.5f))
                speakingMessageId = messageId ?: -1L
                val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceAtLeast(1000)
                val chunks = splitIntoChunks(clean, maxLen - 100)
                var ok = true
                chunks.forEachIndexed { idx, chunk ->
                    val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val uid = "localai_${messageId ?: 0L}_${idx}${if (idx == chunks.lastIndex) "_last" else ""}"
                    if (engine.speak(chunk, mode, null, uid) != TextToSpeech.SUCCESS) {
                        ok = false
                    }
                }
                if (!ok) {
                    speakingMessageId = null
                    runCatching { engine.shutdown() }
                    tts = null
                    initialized = false
                    isReady = false
                    pendingSpeak = action
                    ensureInit()
                }
            }
        }

        if (initialized) {
            action()
        } else {
            pendingSpeak = action
            ensureInit()
        }
    }

    fun stop() {
        pendingSpeak = null
        tts?.stop()
        speakingMessageId = null
    }

    fun shutdown() {
        pendingSpeak = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        initialized = false
        isReady = false
        speakingMessageId = null
    }

    private fun splitIntoChunks(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val out = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            val end = (start + maxLen).coerceAtMost(text.length)
            if (end == text.length) {
                out.add(text.substring(start).trim())
                break
            }
            val splitAt = text.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', ' '), startIndex = end)
            val cut = if (splitAt > start + maxLen / 2) splitAt + 1 else end
            out.add(text.substring(start, cut).trim())
            start = cut
        }
        return out.filter { it.isNotEmpty() }
    }

    private fun stripMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), " ")
            .replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s+"), "")
            .replace(Regex("(?m)^\\s*>+\\s?"), "")
            .replace(Regex("[*_~]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
