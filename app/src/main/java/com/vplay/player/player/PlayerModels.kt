@file:OptIn(UnstableApi::class)

package com.vplay.player.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import java.util.Locale

enum class ResizeMode(
    val shortLabel: String,
    val label: String,
    val description: String,
    val media3Mode: Int,
) {
    FIT("Fit", "Fit to screen", "Show the whole video frame", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    CROP("Crop", "Crop to fill", "Fill the screen and trim the edges", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", "Stretch", "Fill the screen, ignoring aspect ratio", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    FILL_WIDTH("Width", "Fill width", "Match the screen width, keep ratio", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH),
    FILL_HEIGHT("Height", "Fill height", "Match the screen height, keep ratio", AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT),
}

data class ExternalSubtitle(
    val uri: Uri,
    val name: String,
    val mime: String,
    val id: String,
)

data class PlayerHud(
    val id: Int = 0,
    val kind: HudKind,
    val title: String,
    val subtitle: String? = null,
    val progress: Float? = null,
)

enum class HudKind(val icon: ImageVector) {
    SEEK(Icons.Rounded.Replay10),
    VOLUME(Icons.Rounded.VolumeUp),
    MUTE(Icons.Rounded.VolumeOff),
    BRIGHTNESS(Icons.Rounded.Brightness6),
    ZOOM(Icons.Rounded.ZoomIn),
    SPEED(Icons.Rounded.FastForward),
    RESUME(Icons.Rounded.PlayArrow),
    TEXT(Icons.Rounded.Subtitles),
}

data class TrackRow(
    val title: String,
    val subtitle: String,
    val selected: Boolean,
    val supported: Boolean,
)

fun audioGroups(tracks: Tracks?): List<Tracks.Group> =
    tracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO } ?: emptyList()

fun textGroups(tracks: Tracks?): List<Tracks.Group> =
    tracks?.groups?.filter { it.type == C.TRACK_TYPE_TEXT } ?: emptyList()

fun buildAudioRows(groups: List<Tracks.Group>): List<TrackRow> {
    val rows = ArrayList<TrackRow>()
    var counter = 0
    groups.forEach { group ->
        for (ti in 0 until group.length) {
            val format = group.getTrackFormat(ti)
            counter++
            rows.add(
                TrackRow(
                    title = audioTitle(format, counter),
                    subtitle = audioDetails(format),
                    selected = group.isSelected && group.isTrackSelected(ti),
                    supported = group.isSupported,
                ),
            )
        }
    }
    return rows
}

fun buildTextRows(groups: List<Tracks.Group>): List<TrackRow> {
    val rows = ArrayList<TrackRow>()
    var counter = 0
    groups.forEach { group ->
        for (ti in 0 until group.length) {
            val format = group.getTrackFormat(ti)
            counter++
            rows.add(
                TrackRow(
                    title = subtitleTitle(format, counter),
                    subtitle = subtitleDetails(format),
                    selected = group.isSelected && group.isTrackSelected(ti),
                    supported = group.isSupported,
                ),
            )
        }
    }
    return rows
}

fun isAnyTextSelected(groups: List<Tracks.Group>): Boolean = groups.any { it.isSelected }

/** What kind of HDR a video track carries; null means SDR. */
enum class HdrKind(val label: String) {
    DOLBY_VISION("Dolby Vision"),
    HDR10("HDR10"),
    HLG("HLG"),
    HDR("HDR"),
}

/** The selected (or first) video track format from a Tracks snapshot. */
fun selectedVideoFormat(tracks: Tracks?): Format? {
    val group = tracks?.groups?.firstOrNull { it.type == C.TRACK_TYPE_VIDEO } ?: return null
    for (i in 0 until group.length) {
        if (group.isTrackSelected(i)) return group.getTrackFormat(i)
    }
    return if (group.length > 0) group.getTrackFormat(0) else null
}

/** Identifies HDR video from the track's MIME, codec string and color info. */
fun hdrKindFor(format: Format?): HdrKind? {
    if (format == null) return null
    val mime = format.sampleMimeType?.lowercase(Locale.US).orEmpty()
    val codecs = format.codecs?.lowercase(Locale.US).orEmpty()
    if (mime == MimeTypes.VIDEO_DOLBY_VISION ||
        codecs.startsWith("dvhe") || codecs.startsWith("dvh1") ||
        codecs.startsWith("dvav") || codecs.startsWith("dva1") ||
        codecs.startsWith("dav1")
    ) {
        return HdrKind.DOLBY_VISION
    }
    val color = format.colorInfo ?: return null
    if (!ColorInfo.isTransferHdr(color)) return null
    return when (color.colorTransfer) {
        C.COLOR_TRANSFER_HLG -> HdrKind.HLG
        C.COLOR_TRANSFER_ST2084 -> HdrKind.HDR10
        else -> HdrKind.HDR
    }
}

private fun languageName(tag: String?): String? {
    if (tag.isNullOrBlank() || tag.equals("und", ignoreCase = true)) return null
    val locale = Locale.forLanguageTag(tag)
    val name = locale.getDisplayLanguage(Locale.getDefault())
    if (name.isBlank() || name.equals(tag, ignoreCase = true)) return tag
    return name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

private fun friendlyCodec(codecs: String?): String {
    if (codecs.isNullOrBlank()) return ""
    val c = codecs.lowercase(Locale.US)
    return when {
        c.startsWith("mp4a") || c.contains("aac") -> "AAC"
        c.contains("ac-3") || c.contains("ac3") -> "AC-3"
        c.contains("ec-3") || c.contains("eac3") -> "E-AC-3"
        c.contains("opus") -> "Opus"
        c.contains("vorbis") -> "Vorbis"
        c.contains("flac") -> "FLAC"
        c.contains("dts") -> "DTS"
        c.contains("truehd") -> "TrueHD"
        c.contains("mp3") -> "MP3"
        c.contains("subrip") || c.contains("srt") -> "SubRip"
        c.contains("vtt") || c.contains("webvtt") -> "WebVTT"
        c.contains("ssa") || c.contains("ass") -> "ASS/SSA"
        c.contains("ttml") -> "TTML"
        c.contains("pgs") -> "PGS"
        c.contains("dvbsubs") -> "DVB"
        else -> codecs.uppercase(Locale.US).substringBefore('.').take(12)
    }
}

private fun audioTitle(format: Format, number: Int): String {
    return format.label?.takeIf { it.isNotBlank() }
        ?: languageName(format.language)
        ?: "Audio $number"
}

private fun audioDetails(format: Format): String {
    val parts = ArrayList<String>()
    val lang = languageName(format.language)
    if (lang != null && format.label?.isNotBlank() == true) parts.add(lang)
    if (format.channelCount > 0) {
        parts.add(
            when (format.channelCount) {
                1 -> "Mono"
                2 -> "Stereo"
                6 -> "5.1 surround"
                8 -> "7.1 surround"
                else -> "${format.channelCount} channels"
            },
        )
    }
    if (format.sampleRate > 0) {
        val khz = format.sampleRate / 1000f
        parts.add(if (khz == khz.toInt().toFloat()) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz))
    }
    friendlyCodec(format.codecs).takeIf { it.isNotBlank() }?.let { parts.add(it) }
    return parts.joinToString(" · ")
}

private fun isExternalFormat(format: Format): Boolean = format.id?.startsWith("ext_") == true

private fun subtitleTitle(format: Format, number: Int): String {
    return format.label?.takeIf { it.isNotBlank() }
        ?: languageName(format.language)
        ?: "Subtitle $number"
}

private fun subtitleDetails(format: Format): String {
    val parts = ArrayList<String>()
    if (isExternalFormat(format)) parts.add("External file")
    val lang = languageName(format.language)
    if (lang != null && format.label?.isNotBlank() == true) parts.add(lang)
    if (format.selectionFlags and C.SELECTION_FLAG_FORCED != 0) parts.add("Forced")
    friendlyCodec(format.codecs).takeIf { it.isNotBlank() }?.let { parts.add(it) }
    return parts.joinToString(" · ")
}

fun subtitleMimeFor(fileName: String): String? {
    return when (fileName.substringAfterLast('.', "").lowercase(Locale.US)) {
        "srt" -> MimeTypes.APPLICATION_SUBRIP
        "vtt", "webvtt" -> MimeTypes.TEXT_VTT
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        "ttml", "xml" -> MimeTypes.APPLICATION_TTML
        else -> null
    }
}

fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Exception) {
        null
    }
}
