package com.shado.localai.tools

import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalOutput
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient

/**
 * Renders raw PTY/daemon command output through Termux's terminal emulator
 * parser and returns the resulting plain-text screen (no colors/styles).
 *
 * This handles cursor-addressed redraws correctly — progress bars that
 * rewrite the current line, cursor-up repainting, alternate-screen churn —
 * where the previous regex stripper could only collapse `\r` per line.
 *
 * Stateless by design: each call feeds the daemon's whole retained output
 * buffer (<=64KB) into a fresh emulator and snapshots it. Polls happen at
 * most a few times per second, so re-parsing is negligible.
 *
 * Returns null on any failure so callers can fall back to regex stripping.
 */
object TerminalRender {

    private val NOOP_OUTPUT = object : TerminalOutput() {
        override fun write(data: ByteArray, offset: Int, count: Int) = Unit
        override fun titleChanged(oldTitle: String?, newTitle: String?) = Unit
        override fun onCopyTextToClipboard(text: String?) = Unit
        override fun onPasteTextFromClipboard() = Unit
        override fun onBell() = Unit
        override fun onColorsChanged() = Unit
    }

    private val NOOP_CLIENT = object : TerminalSessionClient {
        override fun onTextChanged(session: TerminalSession) = Unit
        override fun onTitleChanged(session: TerminalSession) = Unit
        override fun onSessionFinished(session: TerminalSession) = Unit
        override fun onCopyTextToClipboard(session: TerminalSession, text: String?) = Unit
        override fun onPasteTextFromClipboard(session: TerminalSession?) = Unit
        override fun onBell(session: TerminalSession) = Unit
        override fun onColorsChanged(session: TerminalSession) = Unit
        override fun onTerminalCursorStateChange(state: Boolean) = Unit
        override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
        override fun getTerminalCursorStyle(): Int? = null
        override fun logError(tag: String?, message: String?) = Unit
        override fun logWarn(tag: String?, message: String?) = Unit
        override fun logInfo(tag: String?, message: String?) = Unit
        override fun logDebug(tag: String?, message: String?) = Unit
        override fun logVerbose(tag: String?, message: String?) = Unit
        override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) = Unit
        override fun logStackTrace(tag: String?, e: Exception?) = Unit
    }

    // Daemon PTYs are created at 80x24; match the emulator width so wrapping
    // and cursor math line up with what the child program produced.
    private const val COLUMNS = 80
    private const val STREAMING_COLUMNS = 200
    private const val ROWS = 512

    fun render(raw: String): String? {
        if (raw.isEmpty()) return ""
        return runCatching {
            val emulator = newEmulator()
            val bytes = raw.toByteArray(Charsets.UTF_8)
            emulator.append(bytes, bytes.size)
            emulator.screen.getTranscriptTextWithoutJoinedLines().trimEnd()
        }.getOrNull()
    }

    private fun newEmulator(columns: Int = COLUMNS): TerminalEmulator = TerminalEmulator(
        NOOP_OUTPUT,
        columns,
        ROWS,
        10,
        20,
        null,
        NOOP_CLIENT
    )

    /**
     * Streaming counterpart to [render] for the sandbox installer: feed raw
     * pipe chunks in as they arrive (one emulator per stage command) and
     * snapshot the current screen lines. `\r` progress redraws collapse onto
     * the line they rewrite instead of flooding the UI line-by-line.
     */
    class StreamingRenderer {
        // Installer output is a pipe (no real terminal width), and apk
        // progress/fetch lines easily exceed the daemon PTYs' 80 cols.
        // A wider emulator avoids mid-line wraps shredding the transcript
        // into fragment lines.
        private val emulator: TerminalEmulator? =
            runCatching { newEmulator(columns = STREAMING_COLUMNS) }.getOrNull()

        fun append(raw: String) {
            if (raw.isEmpty()) return
            val emu = emulator ?: return
            runCatching {
                val bytes = raw.toByteArray(Charsets.UTF_8)
                emu.append(bytes, bytes.size)
            }
        }

        /**
         * Current visible transcript lines, cleaned for list display:
         * joined (wrapped continuations kept on their logical line),
         * trimmed, blank rows dropped. apk's progress redraws leave
         * space-padded and fragment rows that otherwise waste the
         * visible buffer and shift real lines right.
         */
        fun snapshotLines(): List<String> {
            val emu = emulator ?: return emptyList()
            return runCatching {
                emu.screen.getTranscriptText()
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            }.getOrDefault(emptyList())
        }
    }
}
