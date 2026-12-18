package com.vplay.player.data

/** How a codec can be decoded on this device. */
enum class DecoderKind {
    HARDWARE,
    SOFTWARE,
    FFMPEG,
}

data class CodecSpec(
    val name: String,
    val detail: String,
    val mimes: List<String>,
    val audio: Boolean,
)

data class DeviceDecoder(
    val mime: String,
    val name: String,
    val hardware: Boolean,
)

data class CodecSupportRow(
    val name: String,
    val detail: String,
    val kinds: List<DecoderKind>,
    val decoderNames: List<String>,
) {
    val supported: Boolean get() = kinds.isNotEmpty()
}

data class ContainerSupport(
    val name: String,
    val extensions: String,
)

data class CodecSupportReport(
    val video: List<CodecSupportRow>,
    val audio: List<CodecSupportRow>,
)

object CodecCatalog {
    val videoCodecs: List<CodecSpec> = listOf(
        CodecSpec("H.264 / AVC", "Baseline, Main, High · the most common video codec", listOf("video/avc"), audio = false),
        CodecSpec("H.265 / HEVC", "8-bit and 10-bit (Main 10), 4K", listOf("video/hevc"), audio = false),
        CodecSpec("VP8", "WebM video", listOf("video/x-vnd.on2.vp8"), audio = false),
        CodecSpec("VP9", "WebM, up to 10-bit", listOf("video/x-vnd.on2.vp9"), audio = false),
        CodecSpec("AV1", "Royalty-free next-gen codec", listOf("video/av01"), audio = false),
        CodecSpec("MPEG-4 Part 2", "Xvid / DivX in AVI, MP4", listOf("video/mp4v-es"), audio = false),
        CodecSpec("MPEG-2", "DVD, MPEG-TS broadcasts", listOf("video/mpeg2"), audio = false),
        CodecSpec("H.263", "Legacy 3GP video", listOf("video/3gpp"), audio = false),
        CodecSpec("VC-1 / WMV", "Windows Media Video, Blu-ray", listOf("video/x-ms-wmv", "video/wvc1"), audio = false),
        CodecSpec("MJPEG", "Motion JPEG in AVI / MOV", listOf("video/mjpeg"), audio = false),
        CodecSpec("Dolby Vision", "Profile 5 / 8, needs a Dolby Vision decoder and display", listOf("video/dolby-vision"), audio = false),
    )

    val audioCodecs: List<CodecSpec> = listOf(
        CodecSpec("AAC", "LC, HE-AAC, xHE-AAC · MP4, TS, ADTS", listOf("audio/mp4a-latm"), audio = true),
        CodecSpec("MP3", "MPEG audio layers 1–3", listOf("audio/mpeg"), audio = true),
        CodecSpec("Opus", "WebM, MKV, Ogg", listOf("audio/opus"), audio = true),
        CodecSpec("Vorbis", "WebM, Ogg", listOf("audio/vorbis"), audio = true),
        CodecSpec("FLAC", "Lossless", listOf("audio/flac"), audio = true),
        CodecSpec("ALAC", "Apple Lossless", listOf("audio/alac"), audio = true),
        CodecSpec("E-AC-3 (Dolby Digital Plus)", "5.1 / 7.1 surround, Dolby Atmos bed", listOf("audio/eac3", "audio/eac3-joc"), audio = true),
        CodecSpec("AC-3 (Dolby Digital)", "Classic DVD surround", listOf("audio/ac3"), audio = true),
        CodecSpec("DTS", "Digital Theater Systems surround", listOf("audio/vnd.dts"), audio = true),
        CodecSpec("DTS-HD", "High Resolution / Master Audio", listOf("audio/vnd.dts.hd"), audio = true),
        CodecSpec("Dolby TrueHD", "Lossless Blu-ray audio", listOf("audio/true-hd"), audio = true),
        CodecSpec("AMR-NB", "Voice recordings", listOf("audio/amr"), audio = true),
        CodecSpec("AMR-WB", "HD voice recordings", listOf("audio/amr-wb"), audio = true),
        CodecSpec("AC-4", "Next-generation broadcast audio", listOf("audio/ac4"), audio = true),
    )

    val containers: List<ContainerSupport> = listOf(
        ContainerSupport("MP4 / MOV", "mp4, m4v, mov, 3gp"),
        ContainerSupport("MKV", "mkv"),
        ContainerSupport("WebM", "webm"),
        ContainerSupport("MPEG-TS", "ts, m2ts, mts"),
        ContainerSupport("MPEG-PS", "mpg, mpeg, vob"),
        ContainerSupport("AVI", "avi"),
        ContainerSupport("FLV", "flv"),
        ContainerSupport("OGG", "ogg, ogv"),
        ContainerSupport("Audio files", "mp3, aac, flac, wav, amr, ac3, ac4"),
    )
}

/**
 * Matches catalog entries against the platform decoders reported by MediaCodec plus the
 * bundled FFmpeg audio decoders. Pure so it can be unit-tested on the JVM.
 */
fun buildCodecRows(
    specs: List<CodecSpec>,
    decoders: List<DeviceDecoder>,
    ffmpegSupports: (String) -> Boolean,
): List<CodecSupportRow> {
    return specs.map { spec ->
        val matching = decoders.filter { it.mime in spec.mimes }
        val kinds = ArrayList<DecoderKind>(3)
        if (matching.any { it.hardware }) kinds.add(DecoderKind.HARDWARE)
        if (matching.any { !it.hardware }) kinds.add(DecoderKind.SOFTWARE)
        if (spec.audio && spec.mimes.any { mime ->
                runCatching { ffmpegSupports(mime) }.getOrDefault(false)
            }
        ) {
            kinds.add(DecoderKind.FFMPEG)
        }
        CodecSupportRow(
            name = spec.name,
            detail = spec.detail,
            kinds = kinds,
            decoderNames = matching.map { it.name }.distinct(),
        )
    }
}
