# Security Policy

VPlay is an offline Android video player. It requests no network permission and has no
accounts, telemetry, ads or DRM components. Security reports are still welcome for the
app code itself and for the way it handles local media and files.

## Supported Versions

| Version | Supported          |
| ------- | ------------------ |
| 1.0.x   | :white_check_mark: |
| < 1.0   | :x:                |

Security fixes are shipped in the latest `1.0.x` release on the `main` branch.

## Reporting a Vulnerability

Please **do not open a public issue** for an undisclosed vulnerability.

Use GitHub's private vulnerability reporting:

1. Open the repository's **Security** tab.
2. Click **Report a vulnerability**.
3. Describe the issue with as much detail as you can.

Private vulnerability reporting is enabled for this repository, so reports stay visible
only to you and the maintainer until a fix is released.

Helpful details:

- VPlay version (version name and `versionCode`), commit or build type
- Android version, device model and ABI
- Steps to reproduce, or a minimal proof-of-concept file/intent
- Affected area (for example: library scanning, `VIEW` intent handling, subtitle
  loading, playback/track state, playback history storage)
- Expected impact and any suggested fix

## What to Expect

- **Acknowledgement:** usually within 3–5 days.
- **Initial assessment:** within about 10 days, including whether the issue is in
  scope and a rough fix timeline.
- **Updates:** as investigation progresses, or when a report is declined.
- **Fix and disclosure:** a fix is prepared privately and released in a new version;
  details are published after the fix ships. Reporters are credited in the release
  notes unless they prefer to stay anonymous.

## In Scope

- VPlay's own Kotlin/Compose code: library scanning and MediaStore queries, `VIEW`
  intent handling (`content://` and `file://`), subtitle file loading and parsing flow,
  settings and playback-history storage, and the FFmpeg decoder integration.
- Crashes or resource-exhaustion issues that can be triggered by a malicious or
  malformed local media or subtitle file inside the app's own code.

## Out of Scope

- Bugs in the platform video/audio decoders, GPU drivers or Android itself. Report
  those to Google or the device vendor; VPlay uses platform `MediaCodec` for video.
- Vulnerabilities in upstream dependencies (AndroidX Media3, Compose, FFmpeg, Coil,
  etc.) that have no VPlay-specific impact or exploit path. Report them upstream;
  VPlay will update dependencies as fixes become available.
- Issues that require a rooted device, a compromised OS, developer/debug options
  enabled by the owner, or a tampered build of the APK.
- Denial of service from intentionally playing a huge file on a device with limited
  memory or storage.

## Security Notes

- The app declares only `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE` (Android ≤ 12),
  `WAKE_LOCK` and `MODIFY_AUDIO_SETTINGS`; it does not request `INTERNET`.
- Playback history and settings are stored locally on the device in the app's private
  storage.
- The bundled FFmpeg audio decoder is used for audio only; video is decoded by the
  device's hardware or platform software codecs.
