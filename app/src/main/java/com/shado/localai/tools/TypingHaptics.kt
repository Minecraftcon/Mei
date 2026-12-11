package com.shado.localai.tools

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.random.Random

/**
 * Generates dynamic, rapid soft-and-hard keypress haptics as final response words stream in.
 */
class TypingHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val hasVibrator: Boolean = vibrator?.hasVibrator() == true
    private val hasAmplitude: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        (vibrator?.hasAmplitudeControl() == true)

    private var nextAllowedMs: Long = 0L

    fun reset() {
        nextAllowedMs = 0L
    }

    fun onStreamDelta(delta: String) {
        if (!hasVibrator || delta.isBlank()) return
        val v = vibrator ?: return

        val now = SystemClock.uptimeMillis()
        if (now < nextAllowedMs) return

        val words = delta.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        val pulseCount = words.size.coerceIn(1, 3)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (pulseCount == 1) {
                    val (dur, amp) = pickKeypress(words.firstOrNull().orEmpty(), delta)
                    val effect = VibrationEffect.createOneShot(
                        dur,
                        if (hasAmplitude) amp else VibrationEffect.DEFAULT_AMPLITUDE
                    )
                    v.vibrate(effect)
                    nextAllowedMs = now + dur + 32L
                } else {
                    val timings = LongArray(pulseCount * 2 - 1)
                    val amplitudes = IntArray(pulseCount * 2 - 1)
                    var totalMs = 0L
                    for (i in 0 until pulseCount) {
                        val word = words.getOrElse(i) { "" }
                        val (dur, amp) = pickKeypress(word, delta)
                        val tIdx = i * 2
                        timings[tIdx] = dur
                        amplitudes[tIdx] = amp
                        totalMs += dur
                        if (i < pulseCount - 1) {
                            val gap = Random.nextLong(18L, 32L)
                            timings[tIdx + 1] = gap
                            amplitudes[tIdx + 1] = 0
                            totalMs += gap
                        }
                    }
                    val effect = if (hasAmplitude) {
                        VibrationEffect.createWaveform(timings, amplitudes, -1)
                    } else {
                        VibrationEffect.createWaveform(timings, -1)
                    }
                    v.vibrate(effect)
                    nextAllowedMs = now + totalMs + 28L
                }
            } else {
                val (dur, _) = pickKeypress(words.firstOrNull().orEmpty(), delta)
                @Suppress("DEPRECATION")
                v.vibrate(dur)
                nextAllowedMs = now + dur + 35L
            }
        }
    }

    private fun pickKeypress(word: String, rawDelta: String): Pair<Long, Int> {
        val isHard = rawDelta.contains('\n') ||
            word.any { it == '.' || it == '!' || it == '?' || it == ':' } ||
            (word.firstOrNull()?.isUpperCase() == true && Random.nextFloat() < 0.55f) ||
            Random.nextFloat() < 0.22f

        val isSoft = !isHard && (word.length <= 3 || Random.nextFloat() < 0.45f)

        return when {
            isHard -> Random.nextLong(13L, 18L) to Random.nextInt(165, 236)
            isSoft -> Random.nextLong(6L, 10L) to Random.nextInt(38, 82)
            else -> Random.nextLong(9L, 13L) to Random.nextInt(95, 148)
        }
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
