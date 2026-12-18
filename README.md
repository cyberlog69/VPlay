# VPlay

An original, offline Android video player built with Kotlin, Jetpack Compose and
AndroidX Media3 (ExoPlayer). It is inspired by the feature set people expect from
a modern local player (MX Player style: gesture controls, zoom, speed, subtitles,
resume, PiP) but contains only original code and open-source libraries. It does not
use, modify or bypass any third-party paid app, DRM or licensing.

## Features

**Library**
- Scans on-device videos through MediaStore (API 26+), with the right runtime
  permission flow for Android 8–15+.
- Grid and list layouts, thumbnails decoded by Coil's video frame decoder.
- Search by title/file/folder, filter by folder, sort by newest, name, duration or size.
- Shows duration, resolution and file size; marks unfinished videos with a progress bar.
- Opens videos shared/opened from other apps (`VIEW` intents for `content://` and `file://`).
- Adaptive launcher icon ("Film-Play Ring") with vector background/foreground layers and a
  themed monochrome layer for Android 13+.
- Settings sheet: auto-resume, resume notice, software decoder, default playback speed,
  clear watch history.
- Settings → **Codec support**: lists every video and audio codec with `Hardware`,
  `Software` and `FFmpeg` badges based on the phone's actual `MediaCodec` decoders
  and the bundled FFmpeg build, plus the supported containers.

**Player**
- ExoPlayer playback on a hardware `SurfaceView` (so HDR10, HLG and Dolby Vision video
  reach the display untouched); pinch zoom and pan transform the surface directly.
- HDR badge (HDR10 / HLG / Dolby Vision) in the player top bar next to the title.
- Play/pause, replay at end, skip ±10 s, previous/next in the library playlist,
  auto-advance to the next video when one finishes.
- Resumable playback: remembers position per video, skips videos watched to the end,
  restores position after switching decoders or orientation.
- Playback speed 0.25×–2×, persisted as the default from the settings sheet.
- Temporary 2× speed boost on long press.
- Gestures:
  - Tap: show/hide controls.
  - Double tap left/right: seek ∓10 s.
  - Horizontal drag: seek preview with time HUD, committed on release.
  - Vertical drag (left half): brightness; (right half): media volume.
  - Two-finger pinch/drag: zoom (1×–3×) and pan, with reset option.
  - Lock button: blocks touches and gestures; tap reveals "Tap to unlock".
- Aspect modes: Fit, Crop, Stretch, Fill width, Fill height.
- Tracks sheet ("Tracks" pill → Audio & subtitles): switch between all embedded audio
  tracks (each shown with label/language, channel layout, sample rate and codec) and
  subtitles (Off, every embedded track, or a loaded external file), plus "Open subtitle
  file" (.srt, .vtt, .ass, .ssa, .ttml). Loading a subtitle keeps the current position
  and play state; unsupported tracks are shown disabled.
- Built-in FFmpeg software audio decoder: E-AC-3 (Dolby Digital Plus), AC-3, DTS,
  TrueHD, AAC, FLAC, ALAC, Opus, Vorbis, MP3, AMR and PCM play even when the device
  has no platform decoder for them. Hardware decoders keep priority; in software
  decoder mode FFmpeg audio is preferred.
- Software decoder toggle (`MediaCodecSelector.PREFER_SOFTWARE` for video, FFmpeg
  preferred for audio) with automatic fallback, plus "Try software decoder" on
  playback errors.
- Immersive full screen, keep-screen-on, screen rotation toggle, Picture-in-Picture
  button and automatic PiP when leaving the app while playing.
- Pauses and saves progress when the app goes to the background.

## Controls cheat sheet

| Action | Gesture / control |
| --- | --- |
| Show/hide controls | Tap video |
| Seek ±10 s | Double tap left / right half, or rewind/forward buttons |
| Free seek | Drag horizontally anywhere on the video, or drag the seek bar |
| Brightness | Drag vertically on the left half |
| Volume | Drag vertically on the right half |
| 2× speed boost | Long press anywhere, release to restore |
| Zoom / pan | Pinch with two fingers; drag with two fingers while zoomed |
| Lock / unlock | "Lock" pill → tap screen → "Tap to unlock" |
| Speed, tracks, aspect | Bottom pills; overflow menu has subtitle file + decoder |

## Build

Requirements: Android SDK (platform 37), JDK 17+ (Android Studio's JBR works).

```bat
build-android.bat
```

or

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug
```

APK output: `app\build\outputs\apk\debug\app-debug.apk`

Unit tests:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Install to a connected device:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Project layout

```
app/src/main/java/com/vplay/player/
  MainActivity.kt          Edge-to-edge host, VIEW intents, PiP
  VPlayApp.kt              Application, Coil image loader, shared prefs
  data/
    VideoItem.kt           Video and playback session models
    VideoRepository.kt     MediaStore scan + external URI resolution
    PlayerPrefs.kt         Settings, per-video resume positions
    CodecCatalog.kt        Codec/container catalog + pure support-row builder
    CodecSupportRepository.kt  MediaCodecList + FFmpeg capability probe
  player/
    PlayerBridge.kt        Playing state / PiP flag / aspect ratio bridge
    PlayerModels.kt        Resize modes, track row helpers, subtitle MIME mapping
    PlayerScreen.kt        Player lifecycle, gestures, overlays, sheets host
    PlayerControls.kt      Seek bar, top/bottom bars, HUD, error overlay
    PlayerSheets.kt        Speed, tracks, aspect ratio bottom sheets
  ui/
    VPlayRoot.kt           State-based navigation (library ↔ player)
    LibraryScreen.kt       Library UI, permission flow, settings sheet
    LibraryViewModel.kt    Library loading/filtering state
    CodecSupportSheet.kt   In-app codec support report sheet
    theme/Theme.kt         Dark Material3 palette
  util/                    Formatting helpers
```

## Tech stack

- Kotlin 2.4.x, AGP 9.4.1, Gradle 9.8.0
- Jetpack Compose (BOM 2026.09.00), Material3, Material icons extended
- AndroidX Media3 1.11.1: ExoPlayer, UI, Extractor
- `io.put:media3-ffmpeg-decoder:1.11.1+2`: Media3 FFmpeg audio decoder extension
  (arm64-v8a, armeabi-v7a, x86, x86_64)
- Coil 3.6.3 with `coil-video` for thumbnails
- minSdk 26, targetSdk 36, compileSdk 37

## Third-party components and licenses

The APK bundles `io.put:media3-ffmpeg-decoder:1.11.1+2` (Apache-2.0 Java/JNI code;
FFmpeg `libavcodec`, `libavutil`, `libswresample` under LGPL-2.1-or-later, built
without GPL/nonfree components). The decoder exposes Media3's
`androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer`, which `DefaultRenderersFactory`
loads automatically.

- Notices and license texts: `third_party/media3-ffmpeg-decoder/` and inside the APK
  at `META-INF/media3-ffmpeg-decoder/` (do not add packaging excludes that match
  that folder).
- Corresponding FFmpeg source for the shipped binary:
  https://repo1.maven.org/maven2/io/put/media3-ffmpeg-decoder/1.11.1+2/media3-ffmpeg-decoder-1.11.1+2-ffmpeg-source.tar.xz
- Exact FFmpeg commit, per-ABI configure flags and rebuild commands:
  `third_party/media3-ffmpeg-decoder/ffmpeg-build.txt` and the source archive.

## Known limitations

- Verified on a physical iQOO I2306 (Android 16, arm64): playback, FFmpeg E-AC-3
  5.1 decoding, codec support report, software decoder mode and multi-track files.
- HDR10 / HLG / HDR10+ playback depends on the phone's decoder and HDR display; HDR10+
  dynamic metadata is handled by the device decoder, and Dolby Vision plays only on
  phones with a Dolby Vision decoder and display.
- PGS / VobSub image subtitles are not decoded (Media3 supports text subtitles only);
  they appear disabled in the Tracks sheet.
- E-AC-3 with Dolby Atmos (E-AC-3 JOC) is decoded by FFmpeg as its base E-AC-3
  channel bed; immersive object metadata is ignored.
- Video decoding is platform-only: the bundled FFmpeg build contains audio decoders
  only. AV1 and codecs missing from the device's `MediaCodec` list (e.g. VP6, VC-1
  on many phones) therefore don't play; adding them would require building Media3's
  libdav1d / FFmpeg video extensions from source with the NDK.
- PiP shows the video plus the system's expand/close controls; no MediaSession is
  registered yet for play/pause from PiP or external media controls.
- Loading an external subtitle re-opens the media item internally, which may cause
  a brief buffering flash.
- No network/streaming support (local and SAF-opened files only).
