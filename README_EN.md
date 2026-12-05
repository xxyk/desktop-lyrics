<div align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_art.png" width="104" alt="Desktop Lyrics app icon">

# Desktop Lyrics for Android

**A polished, real-time, touch-friendly floating lyrics overlay for Android.**

[Download](https://github.com/xxyk/desktop-lyrics/releases/latest) · [简体中文](./README.md) · [Privacy](./PRIVACY.md) · [Changelog](./CHANGELOG.md)

[![Latest Release](https://img.shields.io/github/v/release/xxyk/desktop-lyrics?display_name=tag&sort=semver&label=release)](https://github.com/xxyk/desktop-lyrics/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/xxyk/desktop-lyrics/total?label=downloads)](https://github.com/xxyk/desktop-lyrics/releases)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
</div>

## What is Desktop Lyrics?

Desktop Lyrics is a real-time Android floating lyrics overlay. It reads the active player's public Android MediaSession locally, keeping track metadata and playback progress in sync even when the music app's own notification is hidden.

The app queries public lyrics providers directly without a private backend. This edition features a Material 3 orange interface, System/Light/Dark theme support, separated expanded/compact configuration, and touch ergonomics tailored for 1280×720 10-inch displays as well as phones.

## Highlights

- **Material 3 Orange Design**: Full Material 3 DayNight UI with **System / Light / Dark** theme switching.
- **Two-Tab Main Interface**: Separates **Lyrics Settings** from **System & Guide** (permissions, theme selector, update checker targeting `github.com/xxyk/desktop-lyrics`, and usage notes).
- **Dedicated Expanded / Compact Tabs**: Configure width, height, size lock/reset, background style, background transparency, solid background color, font size, lyric color, and text stroke independently for Expanded and Compact modes.
- **5 Static Background Styles + Transparency**: Choose **Transparent / Light (浅) / Medium (中) / Rich (浓) / Solid (单色)** where Light/Medium/Rich statically adjust album-tinted color tone only; adjust background transparency from **0% (opaque, default)** to **100% (fully transparent)**, with custom RGB solid colors.
- **1280×720 10-inch Touch Ergonomics & Edge Resizing**: Removed play/pause/next/prev transport controls and volume indicator from the overlay; source button shows fixed-width provider names (`网易云音乐` / `QQ音乐` / `LRCLIB`) clipped cleanly when narrow without scrolling or window distortion. Drag window edges/corners directly or use settings sliders to resize both width and height, with per-mode lock and reset.
- **Auto-Hiding Controls**: Both Expanded top-right buttons and split Compact left/right buttons hide automatically by default and reveal on touch; fixes slight unintended horizontal scroll on short non-overflowing compact lines.
- **Friendly Fallback**: Displays **`Track - Artist`** when no lyrics are found.
- **Hidden Startup Monitoring & Priority Controls**: Starts background media monitoring on launch with the overlay hidden by default—showing automatically when playback starts and staying hidden when idle or paused—with **force-open** in MainActivity and higher-priority quick show/hide controls in both the **notification bar** and **Quick Settings tile**.
- **Lyric Source Priority**: Automatic matching prioritizes **QQ Music → NetEase Cloud Music → LRCLIB**, with optional manual default source selection (`Auto`, `QQ Music`, `NetEase`, `LRCLIB`).
- **Third-Party Launcher Shortcut (`StartLyricsShortcutActivity`)**: Supports `ACTION_CREATE_SHORTCUT` and one-tap launching for third-party launchers such as 嘟嘟桌面.

## Permissions and privacy

| Permission | Purpose |
| --- | --- |
| Notification Access | Read public MediaSession metadata and playback state; notification bodies are not read |
| Display over other apps | Render the floating lyrics overlay above other apps |
| Post Notifications (Android 13+) | Show foreground service notification with quick show/hide actions |
| Network access | Query LRCLIB, QQ Music, NetEase, iTunes alias bridge, optional translation APIs, and GitHub Releases (`xxyk/desktop-lyrics`) |
| Foreground service | Keep the user-started overlay active |

See [PRIVACY.md](./PRIVACY.md) for full details.

## Build from source

Open in Android Studio or run with JDK 17 and Android SDK (`compileSdk 34`):

```bash
./gradlew assembleRelease
```

## Project information

- Current version: `1.02` (`versionCode 102`)
- Android package: `com.xyzxyz.desktoplyrics`
- Repository: <https://github.com/xxyk/desktop-lyrics>
