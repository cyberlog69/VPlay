@file:OptIn(UnstableApi::class)

package com.vplay.player.data

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import java.util.Locale

/** Queries Android's MediaCodec registry and the bundled FFmpeg decoders for this device. */
object CodecSupportRepository {

    fun collect(): CodecSupportReport {
        val decoders = deviceDecoders()
        val ffmpegSupports: (String) -> Boolean = { mime ->
            runCatching { FfmpegLibrary.supportsFormat(mime) }.getOrDefault(false)
        }
        return CodecSupportReport(
            video = buildCodecRows(CodecCatalog.videoCodecs, decoders, ffmpegSupports),
            audio = buildCodecRows(CodecCatalog.audioCodecs, decoders, ffmpegSupports),
        )
    }

    private fun deviceDecoders(): List<DeviceDecoder> {
        val result = ArrayList<DeviceDecoder>()
        val infos = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        }.getOrDefault(emptyArray())
        for (info in infos) {
            if (info.isEncoder) continue
            val hardware = isHardwareAccelerated(info)
            for (mime in info.supportedTypes) {
                result.add(
                    DeviceDecoder(
                        mime = mime.lowercase(Locale.US),
                        name = info.name,
                        hardware = hardware,
                    ),
                )
            }
        }
        return result
    }

    private fun isHardwareAccelerated(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return info.isHardwareAccelerated
        }
        // Pre-Android 10 fallback: Google's software codecs use these name prefixes.
        val lower = info.name.lowercase(Locale.US)
        return !(lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.contains(".sw.") ||
            lower.contains("software"))
    }
}
