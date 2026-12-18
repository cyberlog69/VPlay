package com.vplay.player.data

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val fileName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val folderName: String,
    val relativePath: String,
    val mimeType: String?,
) {
    /** Stable key used for resume positions and list identity. */
    val key: String
        get() = if (id >= 0) "ms_$id" else "uri_${uri.toString().hashCode()}"

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else ""

    val isPortraitVideo: Boolean
        get() = height > width
}

data class PlaybackSession(
    val video: VideoItem,
    val playlist: List<VideoItem>,
)
