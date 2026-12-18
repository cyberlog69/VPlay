package com.vplay.player.util

import java.util.Locale
import kotlin.math.abs

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatDurationLong(ms: Long): String {
    val totalMin = ms / 60000
    if (totalMin < 1) return "${ms / 1000}s"
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return if (idx == 0) "${value.toLong()} ${units[idx]}"
    else String.format(Locale.US, "%.1f %s", value, units[idx])
}

fun formatSpeed(speed: Float): String {
    return if (abs(speed - speed.toInt()) < 0.001f) "${speed.toInt()}x"
    else String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.') + "x"
}

fun formatBitrate(bitsPerSecond: Int): String {
    if (bitsPerSecond <= 0) return ""
    return if (bitsPerSecond >= 1_000_000) String.format(Locale.US, "%.1f Mbps", bitsPerSecond / 1_000_000f)
    else "${bitsPerSecond / 1000} kbps"
}

fun formatSeekDelta(deltaMs: Long): String {
    val sign = if (deltaMs >= 0) "+" else "−"
    val abs = abs(deltaMs)
    return sign + formatDuration(abs)
}

fun formatDate(epochSec: Long): String {
    if (epochSec <= 0) return ""
    return java.text.SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .format(java.util.Date(epochSec * 1000L))
}

fun resolutionBadge(width: Int, height: Int): String {
    val shortSide = minOf(width, height)
    return when {
        shortSide >= 4320 -> "8K"
        shortSide >= 2160 -> "4K"
        shortSide >= 1440 -> "1440p"
        shortSide >= 1080 -> "1080p"
        shortSide >= 720 -> "720p"
        shortSide >= 480 -> "480p"
        shortSide > 0 -> "${shortSide}p"
        else -> ""
    }
}

fun prettyFileName(raw: String): String {
    val noExt = raw.substringBeforeLast('.', raw)
    return noExt.replace('_', ' ').replace('.', ' ').trim().ifBlank { raw }
}
