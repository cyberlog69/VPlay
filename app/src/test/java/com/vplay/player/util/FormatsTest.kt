package com.vplay.player.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {

    @Test
    fun duration_short() {
        assertEquals("0:00", formatDuration(-5_000))
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:59", formatDuration(59_999))
        assertEquals("1:00", formatDuration(60_000))
        assertEquals("12:34", formatDuration(754_000))
    }

    @Test
    fun duration_long() {
        assertEquals("1:01:01", formatDuration(3_661_000))
        assertEquals("10:00:00", formatDuration(36_000_000))
    }

    @Test
    fun durationLong_humanized() {
        assertEquals("59s", formatDurationLong(59_000))
        assertEquals("1m", formatDurationLong(60_000))
        assertEquals("45m", formatDurationLong(45 * 60_000L))
        assertEquals("1h", formatDurationLong(60 * 60_000L))
        assertEquals("1h 30m", formatDurationLong(90 * 60_000L))
    }

    @Test
    fun size() {
        assertEquals("0 B", formatSize(0))
        assertEquals("512 B", formatSize(512))
        assertEquals("1.0 KB", formatSize(1024))
        assertEquals("1.5 KB", formatSize(1536))
        assertEquals("2.5 MB", formatSize(2_621_440))
        assertEquals("1.0 GB", formatSize(1024L * 1024 * 1024))
    }

    @Test
    fun speed() {
        assertEquals("1x", formatSpeed(1f))
        assertEquals("2x", formatSpeed(2f))
        assertEquals("0.25x", formatSpeed(0.25f))
        assertEquals("0.5x", formatSpeed(0.5f))
        assertEquals("1.5x", formatSpeed(1.5f))
    }

    @Test
    fun seekDelta() {
        assertEquals("+0:10", formatSeekDelta(10_000))
        assertEquals("\u22120:10", formatSeekDelta(-10_000))
        assertEquals("+1:00:00", formatSeekDelta(3_600_000))
    }

    @Test
    fun resolution_badge() {
        assertEquals("", resolutionBadge(0, 0))
        assertEquals("360p", resolutionBadge(640, 360))
        assertEquals("480p", resolutionBadge(854, 480))
        assertEquals("720p", resolutionBadge(1280, 720))
        assertEquals("1080p", resolutionBadge(1920, 1080))
        assertEquals("1080p", resolutionBadge(1080, 1920))
        assertEquals("1440p", resolutionBadge(2560, 1440))
        assertEquals("4K", resolutionBadge(3840, 2160))
        assertEquals("8K", resolutionBadge(7680, 4320))
    }

    @Test
    fun prettyFileName_stripsExtensionAndSeparators() {
        assertEquals("My video final", prettyFileName("My_video.final.mp4"))
        assertEquals("clip", prettyFileName("clip"))
        assertEquals("noext", prettyFileName("noext"))
    }
}
