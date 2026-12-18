package com.vplay.player.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persistent playback preferences and per-video resume points.
 * Backed by SharedPreferences; Compose observes [revision] so reads stay reactive.
 */
class PlayerPrefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("vplay_prefs", Context.MODE_PRIVATE)

    private var revision by mutableIntStateOf(0)

    var autoResume by mutableStateOf(sp.getBoolean(KEY_AUTO_RESUME, true))
        private set

    var defaultSpeed by mutableFloatStateOf(sp.getFloat(KEY_DEFAULT_SPEED, 1f))
        private set

    var softwareDecoder by mutableStateOf(sp.getBoolean(KEY_SOFTWARE_DECODER, false))
        private set

    var resumeNotice by mutableStateOf(sp.getBoolean(KEY_RESUME_NOTICE, true))
        private set

    fun updateAutoResume(enabled: Boolean) {
        autoResume = enabled
        sp.edit().putBoolean(KEY_AUTO_RESUME, enabled).apply()
    }

    fun updateDefaultSpeed(speed: Float) {
        defaultSpeed = speed
        sp.edit().putFloat(KEY_DEFAULT_SPEED, speed).apply()
    }

    fun updateSoftwareDecoder(enabled: Boolean) {
        softwareDecoder = enabled
        sp.edit().putBoolean(KEY_SOFTWARE_DECODER, enabled).apply()
    }

    fun updateResumeNotice(enabled: Boolean) {
        resumeNotice = enabled
        sp.edit().putBoolean(KEY_RESUME_NOTICE, enabled).apply()
    }

    fun resumePosition(key: String): Long {
        revision // observe changes
        return sp.getLong("resume_$key", 0L)
    }

    fun resumeDuration(key: String): Long {
        revision
        return sp.getLong("dur_$key", 0L)
    }

    fun resumeFraction(key: String, fallbackDurationMs: Long): Float {
        val pos = resumePosition(key)
        if (pos <= 0L) return 0f
        val dur = resumeDuration(key).takeIf { it > 0L } ?: fallbackDurationMs
        if (dur <= 0L) return 0f
        return (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

    /** Saves progress; near-start and near-end positions are cleared instead. */
    fun saveProgress(key: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        if (positionMs < MIN_RESUME_MS || positionMs >= durationMs - END_THRESHOLD_MS) {
            clearProgress(key)
            return
        }
        val existing = sp.getLong("resume_$key", -1L)
        if (existing == positionMs && sp.getLong("dur_$key", 0L) == durationMs) return
        sp.edit()
            .putLong("resume_$key", positionMs)
            .putLong("dur_$key", durationMs)
            .apply()
        revision++
    }

    fun clearProgress(key: String) {
        if (sp.contains("resume_$key") || sp.contains("dur_$key")) {
            sp.edit().remove("resume_$key").remove("dur_$key").apply()
            revision++
        }
    }

    fun clearAllProgress() {
        val editor = sp.edit()
        sp.all.keys
            .filter { it.startsWith("resume_") || it.startsWith("dur_") }
            .forEach { editor.remove(it) }
        editor.apply()
        revision++
    }

    companion object {
        const val MIN_RESUME_MS = 3_000L
        const val END_THRESHOLD_MS = 5_000L

        private const val KEY_AUTO_RESUME = "auto_resume"
        private const val KEY_DEFAULT_SPEED = "default_speed"
        private const val KEY_SOFTWARE_DECODER = "software_decoder"
        private const val KEY_RESUME_NOTICE = "resume_notice"
    }
}
