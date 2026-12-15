package com.shado.localai.tools

import android.content.Context
import java.io.File

object ToolDaemon : ProcessDaemon {
    init {
        System.loadLibrary("toold")
    }

    lateinit var homeDir: File
        private set

    private var initialized = false

    fun ensureInit(context: Context) {
        if (!initialized) {
            homeDir = File(context.filesDir, "home").apply { mkdirs() }
            nativeInit(homeDir.absolutePath)
            initialized = true
        }
    }

    fun runCommand(
        id: String,
        command: String,
        path: String = "",
        waitMs: Int = 5000,
        timeoutSec: Int = 0
    ): String = nativeRunCommand(id, command, path, waitMs, timeoutSec)

    fun sendInput(id: String, rawInput: String): String {
        val decoded = decodeControlSequences(rawInput)
        return nativeSendInput(id, decoded)
    }

    fun kill(id: String): String = nativeKill(id)

    fun inspect(id: String): String = nativeInspect(id)

    fun listTasks(): String = nativeListTasks()

    fun attachTaskPtyFd(taskId: String): Int =
        runCatching { nativeAttachTaskPty(taskId) }.getOrDefault(-1)

    /** Like [inspect] but does not consume the model's notification queue. */
    fun peek(id: String): String = nativePeekTask(id)

    fun pollNotifications(): String = nativePollNotifications()

    private fun decodeControlSequences(input: String): String {
        return when (input.trim().lowercase()) {
            "<enter>", "enter" -> "\n"
            "<ctrl+c>", "ctrl+c", "^c" -> "\u0003"
            "<ctrl+d>", "ctrl+d", "^d" -> "\u0004"
            "<ctrl+z>", "ctrl+z", "^z" -> "\u001A"
            "<esc>", "esc" -> "\u001B"
            "<tab>", "tab" -> "\t"
            else -> input
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\x03", "\u0003")
                .replace("\\x04", "\u0004")
        }
    }

    private external fun nativeInit(homeDir: String)
    private external fun nativeRunCommand(id: String, command: String, path: String, waitMs: Int, timeoutSec: Int): String
    private external fun nativeSendInput(id: String, input: String): String
    private external fun nativeKill(id: String): String
    private external fun nativeInspect(id: String): String
    private external fun nativeListTasks(): String
    private external fun nativeAttachTaskPty(taskId: String): Int
    private external fun nativePeekTask(id: String): String
    private external fun nativePollNotifications(): String
}
