package com.vplay.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecCatalogTest {

    private val videoSpecs = listOf(
        CodecSpec("H.264", "h264", listOf("video/avc"), audio = false),
        CodecSpec("H.265", "hevc", listOf("video/hevc"), audio = false),
    )
    private val audioSpecs = listOf(
        CodecSpec("AAC", "", listOf("audio/mp4a-latm"), audio = true),
        CodecSpec("E-AC-3", "", listOf("audio/eac3", "audio/eac3-joc"), audio = true),
        CodecSpec("AC-4", "", listOf("audio/ac4"), audio = true),
    )
    private val decoders = listOf(
        DeviceDecoder("video/avc", "c2.qti.avc.decoder", hardware = true),
        DeviceDecoder("video/avc", "c2.android.avc.decoder", hardware = false),
        DeviceDecoder("audio/mp4a-latm", "c2.android.aac.decoder", hardware = false),
        DeviceDecoder("audio/eac3-joc", "vendor.eac3.decoder", hardware = true),
    )

    @Test
    fun buildCodecRows_combinesPlatformAndFfmpegDecoders() {
        val queried = mutableListOf<String>()
        val ffmpegMimes = setOf("audio/mp4a-latm", "audio/eac3-joc")
        val rows = buildCodecRows(videoSpecs + audioSpecs, decoders) { mime ->
            queried.add(mime)
            mime in ffmpegMimes
        }.associateBy { it.name }

        assertEquals(listOf(DecoderKind.HARDWARE, DecoderKind.SOFTWARE), rows.getValue("H.264").kinds)
        assertEquals(2, rows.getValue("H.264").decoderNames.size)
        assertTrue(rows.getValue("H.265").kinds.isEmpty())
        assertFalse(rows.getValue("H.265").supported)

        // Software-only platform decoder + FFmpeg.
        assertEquals(listOf(DecoderKind.SOFTWARE, DecoderKind.FFMPEG), rows.getValue("AAC").kinds)

        // Hardware decoder is registered under the JOC alias; FFmpeg matches either alias.
        assertEquals(listOf(DecoderKind.HARDWARE, DecoderKind.FFMPEG), rows.getValue("E-AC-3").kinds)
        assertEquals(listOf("vendor.eac3.decoder"), rows.getValue("E-AC-3").decoderNames)

        // Neither platform nor FFmpeg.
        assertTrue(rows.getValue("AC-4").kinds.isEmpty())
        assertFalse(rows.getValue("AC-4").supported)

        // FFmpeg is only consulted for audio codecs.
        assertTrue(queried.none { it.startsWith("video/") })
    }

    @Test
    fun buildCodecRows_ffmpegFailureCountsAsUnsupported() {
        val rows = buildCodecRows(audioSpecs, emptyList()) { throw UnsatisfiedLinkError("no native lib") }
        assertTrue(rows.all { it.kinds.isEmpty() })
    }

    @Test
    fun buildCodecRows_deduplicatesDecoderNames() {
        val dupes = listOf(
            DeviceDecoder("video/hevc", "c2.qti.hevc.decoder", hardware = true),
            DeviceDecoder("video/hevc", "c2.qti.hevc.decoder", hardware = true),
        )
        val rows = buildCodecRows(videoSpecs, dupes) { false }.associateBy { it.name }
        assertEquals(listOf("c2.qti.hevc.decoder"), rows.getValue("H.265").decoderNames)
        assertEquals(listOf(DecoderKind.HARDWARE), rows.getValue("H.265").kinds)
    }

    @Test
    fun catalog_has_expected_video_and_audio_entries() {
        val videoNames = CodecCatalog.videoCodecs.map { it.name }
        assertTrue(videoNames.containsAll(listOf("H.264 / AVC", "H.265 / HEVC", "VP8", "VP9", "AV1", "MPEG-4 Part 2", "Dolby Vision")))
        assertTrue(CodecCatalog.videoCodecs.all { !it.audio })

        val audioNames = CodecCatalog.audioCodecs.map { it.name }
        assertTrue(audioNames.containsAll(listOf("AAC", "FLAC", "E-AC-3 (Dolby Digital Plus)", "AC-3 (Dolby Digital)", "DTS", "DTS-HD", "Dolby TrueHD")))
        assertTrue(CodecCatalog.audioCodecs.all { it.audio })

        val eac3 = CodecCatalog.audioCodecs.first { it.name.startsWith("E-AC-3") }
        assertTrue(eac3.mimes.containsAll(listOf("audio/eac3", "audio/eac3-joc")))

        (CodecCatalog.videoCodecs + CodecCatalog.audioCodecs).forEach { spec ->
            assertTrue("${spec.name} has no MIME types", spec.mimes.isNotEmpty())
            assertEquals("${spec.name} has duplicate MIME types", spec.mimes.size, spec.mimes.distinct().size)
        }
    }

    @Test
    fun catalog_containers_cover_bundled_extractors() {
        val names = CodecCatalog.containers.map { it.name }
        assertTrue(names.containsAll(listOf("MP4 / MOV", "MKV", "WebM", "MPEG-TS", "MPEG-PS", "AVI", "FLV", "OGG")))
        assertTrue(CodecCatalog.containers.all { it.extensions.isNotBlank() })
    }
}
