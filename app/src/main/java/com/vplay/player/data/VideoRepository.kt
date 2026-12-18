package com.vplay.player.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoRepository(private val context: Context) {

    suspend fun loadVideos(): List<VideoItem> = withContext(Dispatchers.IO) {
        val videos = ArrayList<VideoItem>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        try {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val bucketIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME) else -1
                val relIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH) else -1
                val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val fileName = cursor.getString(nameIdx) ?: "video_$id"
                    val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() }
                        ?: fileName.substringBeforeLast('.', fileName)
                    val relativePath = if (relIdx >= 0) cursor.getString(relIdx).orEmpty() else ""
                    val legacyPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val folder = when {
                        bucketIdx >= 0 && !cursor.getString(bucketIdx).isNullOrBlank() -> cursor.getString(bucketIdx)!!
                        relativePath.isNotBlank() -> relativePath.trim('/').substringBefore('/')
                        legacyPath.isNotBlank() -> File(legacyPath).parentFile?.name ?: ""
                        else -> "Other"
                    }.ifBlank { "Other" }

                    videos.add(
                        VideoItem(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            title = title,
                            fileName = fileName,
                            durationMs = cursor.getLong(durIdx).coerceAtLeast(0L),
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L),
                            width = cursor.getInt(wIdx),
                            height = cursor.getInt(hIdx),
                            dateAddedSec = cursor.getLong(dateIdx),
                            folderName = folder,
                            relativePath = relativePath.ifBlank {
                                if (legacyPath.isNotBlank()) File(legacyPath).parent ?: ""
                                else folder
                            },
                            mimeType = cursor.getString(mimeIdx),
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked mid-query; the caller will surface the permission screen.
        }
        videos
    }

    /** Resolves a VIEW intent URI (from a file manager, browser download, etc.) into a playable item. */
    suspend fun resolveExternalUri(uri: Uri): VideoItem? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName: String? = null
        var size = 0L
        var duration = 0L
        var width = 0
        var height = 0
        val mime = runCatching { resolver.getType(uri) }.getOrNull()

        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val s = c.getColumnIndex(OpenableColumns.SIZE)
                        if (n >= 0) displayName = c.getString(n)
                        if (s >= 0) size = c.getLong(s)
                    }
                }
        } catch (_: Exception) {
        }

        try {
            resolver.query(
                uri,
                arrayOf(
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Video.Media.WIDTH,
                    MediaStore.Video.Media.HEIGHT,
                ),
                null,
                null,
                null,
            )?.use { c ->
                if (c.moveToFirst()) {
                    duration = c.getLong(0)
                    width = c.getInt(1)
                    height = c.getInt(2)
                }
            }
        } catch (_: Exception) {
        }

        if (duration <= 0 || width <= 0 || height <= 0) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (duration <= 0) {
                    duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
                if (width <= 0 || height <= 0) {
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }
        }

        val fileName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val title = fileName.substringBeforeLast('.', fileName)
        VideoItem(
            id = -1,
            uri = uri,
            title = title,
            fileName = fileName,
            durationMs = duration,
            sizeBytes = size,
            width = width,
            height = height,
            dateAddedSec = System.currentTimeMillis() / 1000,
            folderName = "External",
            relativePath = "",
            mimeType = mime,
        )
    }

    companion object {
        fun hasViewIntent(intent: Intent?): Boolean =
            intent?.action == Intent.ACTION_VIEW && intent.data != null
    }
}
