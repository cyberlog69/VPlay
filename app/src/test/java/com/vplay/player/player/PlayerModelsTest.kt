package com.vplay.player.player

import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerModelsTest {

    @Test
    fun subtitleMime_mapsSupportedExtensions() {
        assertEquals(MimeTypes.APPLICATION_SUBRIP, subtitleMimeFor("movie.en.srt"))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, subtitleMimeFor("MOVIE.SRT"))
        assertEquals(MimeTypes.TEXT_VTT, subtitleMimeFor("captions.vtt"))
        assertEquals(MimeTypes.TEXT_VTT, subtitleMimeFor("captions.webvtt"))
        assertEquals(MimeTypes.TEXT_SSA, subtitleMimeFor("fansub.ass"))
        assertEquals(MimeTypes.TEXT_SSA, subtitleMimeFor("fansub.ssa"))
        assertEquals(MimeTypes.APPLICATION_TTML, subtitleMimeFor("netflix.ttml"))
        assertEquals(MimeTypes.APPLICATION_TTML, subtitleMimeFor("netflix.xml"))
    }

    @Test
    fun subtitleMime_rejectsUnknownAndMissingExtensions() {
        assertNull(subtitleMimeFor("notes.txt"))
        assertNull(subtitleMimeFor("subtitle"))
        assertNull(subtitleMimeFor(""))
        assertNull(subtitleMimeFor("archive.srt.zip"))
    }

    @Test
    fun resizeModes_coverMedia3Constants() {
        assertEquals(5, ResizeMode.entries.size)
        assertEquals(ResizeMode.FIT, ResizeMode.entries.first())
        assertEquals(5, ResizeMode.entries.map { it.shortLabel }.distinct().size)
    }

    private fun hdrFormat(
        mime: String,
        transfer: Int,
        codecs: String? = null,
    ): Format {
        var builder = Format.Builder()
            .setSampleMimeType(mime)
            .setColorInfo(
                ColorInfo.Builder()
                    .setColorSpace(C.COLOR_SPACE_BT2020)
                    .setColorRange(C.COLOR_RANGE_LIMITED)
                    .setColorTransfer(transfer)
                    .setLumaBitdepth(10)
                    .setChromaBitdepth(10)
                    .build(),
            )
        if (codecs != null) builder = builder.setCodecs(codecs)
        return builder.build()
    }

    @Test
    fun hdrKind_detectsHdr10HlgAndDolbyVision() {
        assertEquals(HdrKind.HDR10, hdrKindFor(hdrFormat("video/hevc", C.COLOR_TRANSFER_ST2084)))
        assertEquals(HdrKind.HDR10, hdrKindFor(hdrFormat("video/av01", C.COLOR_TRANSFER_ST2084)))
        assertEquals(HdrKind.HLG, hdrKindFor(hdrFormat("video/hevc", C.COLOR_TRANSFER_HLG)))

        val dvMime = Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs("dvhe.05.06")
            .build()
        assertEquals(HdrKind.DOLBY_VISION, hdrKindFor(dvMime))

        // Dolby Vision codec strings are recognised even when the sample MIME is the base codec.
        val dvCodec = Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H265)
            .setCodecs("dvh1.08.06")
            .build()
        assertEquals(HdrKind.DOLBY_VISION, hdrKindFor(dvCodec))
    }

    @Test
    fun hdrKind_returnsNullForSdrOrMissingInfo() {
        assertNull(hdrKindFor(null))
        assertNull(hdrKindFor(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build()))
        val sdr = Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_H264)
            .setColorInfo(ColorInfo.SDR_BT709_LIMITED)
            .build()
        assertNull(hdrKindFor(sdr))
        assertNull(selectedVideoFormat(null))
    }
}
