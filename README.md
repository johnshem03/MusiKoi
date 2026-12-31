# MusiKoi

Minimalist, lyrics-first, zero-telemetry local music player for **Android** and **iOS** (`xtool` / SwiftPM), engineered in **Matte Black & Hot Rod Red**.

---

## Highlights & Features

- **Matte Black & Hot Rod Red Design System**
  - Satin `#111113` canvas, `#1A1A1E` matte charcoal dock, `#2A2A30` hairline dividers, and sharp `#D90429` Hot Rod Red / `#FF2A2A` Racing Red accents.
  - Strict **80/20** viewport split: distraction-free scrolling lyrics canvas on top, precision control dock anchored cleanly at the bottom.
  - Custom geometric vector icons (`GriddyIcons`), tactile recessed controls (`TactileButtons`), and a frosted-glass `SlidingGlassSidebar` powered by `Haze`.
  - Dynamic footer attribution (`Engineered by uKoi`) with automatic current-year copyright.

- **Smart Synced Lyrics Engine**
  - Automatic metadata extraction and filename noise sanitization (`InputSanitizer`) for tracks with missing or incomplete ID3 tags.
  - Local `.lrc` sidecar check before hitting the network.
  - Multi-stage **LRCLIB** matching (`LrcLibApi` + `MatchLyricsUseCase`): exact lookup (`/api/get`) followed by duration-ranked fuzzy search (`/api/search`), with clean `FallbackLyricsScraper` extensibility.
  - `[mm:ss.xx]` LRC parser (`ParseLrcUseCase`) with graceful plain-lyrics fallback.
  - Offline-first **Room** cache (`LyricsDatabase` / `LyricsDao`) for instant loads without re-fetching.
  - Auto-centering, **tap-to-seek** `LyricsCanvas`, plus **long-press** manual search override (`ManualLyricsDialog`).

- **Real-Time Bass-Reactive Edge Glow**
  - Zero-allocation, pass-through Media3 `BaseAudioProcessor` (`BassAnalyzerAudioProcessor`) measuring stereo sub-bass and kick energy (`< 135 Hz`) via per-channel 2nd-order Butterworth low-pass filtering, adaptive peak tracking, transient punch detection, and stereo tilt.
  - Lock-free 32-slot circular delay ring (`BassEnergyBus`) with `115 ms` output-latency compensation to align visual pulses with audible kicks.
  - Draw-phase-only Compose `Canvas` perimeter glow (`BassEdgeGlowOverlay`) rendering at 60/120fps without recomposing parent screens or requiring `RECORD_AUDIO`.

- **Dual-Deck Crossfade & Automix**
  - Dual synchronized ExoPlayer decks (`DualDeckController`) managed by `MusicPlaybackService` (`MediaSessionService`).
  - Equal-power `cos`/`sin` crossfade curves (`1–12s`, configurable via `AudioSettingsSheet`) to prevent mid-transition volume dips.
  - Trailing silence detection (`SilenceDetectorAudioProcessor`) triggering early deck handoff when end-of-track RMS drops below `-45 dBFS`.

- **Strict `/Music` Library & Session Continuity**
  - Scoped `MediaStore` scanner (`MusicFolderScanner`) strictly reading `Music/` and nested subfolders (`.mp3`, `.flac`, `.m4a`, `.wav`, `.ogg`, `.opus`) while ignoring ringtones, notifications, and voice memos.
  - Auto-generated subfolder filter chips (`FolderFilterChips`), live search (`FreeFormSongList`), and `QueuePanel` for Up-Next playback.
  - Full resume-where-you-left-off session persistence (last track, folder, queue/position, and playback modes) via Jetpack DataStore (`PreferencesStore`).

- **Privacy & Security Hardening**
  - Zero telemetry, zero analytics, zero ad SDKs.
  - HTTPS-only networking enforced by `app/src/main/res/xml/network_security_config.xml` (`cleartextTrafficPermitted="false"`).
  - Scoped read-only audio permissions only (`READ_MEDIA_AUDIO` on Android 13+, `READ_EXTERNAL_STORAGE` on Android 10–12). Never requests `MANAGE_EXTERNAL_STORAGE` or `RECORD_AUDIO`.
  - `android:allowBackup="false"`.
  - Release signing driven purely by environment variables (no credentials or keystores committed to source control).

---

## Tech Stack

| Layer | Library / Technology | Version |
| :--- | :--- | :--- |
| Language | Kotlin | `2.1.0` |
| UI | Jetpack Compose BOM | `2025.02.00` |
| Build Tooling | Android Gradle Plugin (AGP) | `8.7.3` |
| Android Target | `minSdk 29` / `targetSdk 35` / `compileSdk 35` | Android 10–15 |
| Glass Blur | Haze (`dev.chrisbanes.haze:haze`) | `1.5.4` |
| Audio Playback | AndroidX Media3 (`exoplayer`, `session`, `common`) | `1.5.1` |
| Dependency Injection | Hilt (+ KSP `2.1.0-1.0.29`) | `2.54` |
| Local Database | Room (`runtime`, `ktx`, `compiler`) | `2.6.1` |
| Preferences | Jetpack DataStore (`datastore-preferences`) | `1.1.2` |
| Networking | Ktor Client (`core`, `okhttp`, `content-negotiation`) | `3.0.3` |
| Serialization | Kotlinx Serialization JSON | `1.7.3` |
| Concurrency | Kotlinx Coroutines Android | `1.9.0` |

---

## Project Architecture

```text
app/src/main/java/com/ukoi/musikoi/
├── MainActivity.kt
├── MusiKoiApp.kt
├── audio/
│   ├── DualDeckController.kt
│   ├── MusicPlaybackService.kt
│   ├── PlaybackController.kt
│   └── dsp/
│       ├── BassAnalyzerAudioProcessor.kt
│       ├── BassEnergyBus.kt
│       └── SilenceDetectorAudioProcessor.kt
├── core/
│   ├── security/
│   │   └── InputSanitizer.kt
│   ├── theme/
│   │   ├── Color.kt
│   │   ├── MatteBlackRedTheme.kt
│   │   └── Type.kt
│   └── ui/
│       ├── GriddyIcons.kt
│       ├── SlidingGlassSidebar.kt
│       ├── TactileButtons.kt
│       └── UkoiFooter.kt
├── data/
│   ├── local/
│   │   ├── LyricsDao.kt
│   │   ├── LyricsDatabase.kt
│   │   ├── MusicFolderScanner.kt
│   │   └── PreferencesStore.kt
│   └── remote/
│       ├── FallbackLyricsScraper.kt
│       └── LrcLibApi.kt
├── di/
│   └── AppModule.kt
├── domain/
│   ├── model/
│   │   ├── LyricLine.kt
│   │   ├── PlaybackState.kt
│   │   ├── RepeatMode.kt
│   │   └── Track.kt
│   └── usecase/
│       ├── MatchLyricsUseCase.kt
│       └── ParseLrcUseCase.kt
└── presentation/
    ├── MainViewModel.kt
    ├── library/
    │   ├── AudioSettingsSheet.kt
    │   ├── AudioSettingsViewModel.kt
    │   ├── FolderFilterChips.kt
    │   ├── FreeFormSongList.kt
    │   └── QueuePanel.kt
    └── player/
        ├── AudioPermissionCard.kt
        ├── BassEdgeGlowOverlay.kt
        ├── ControlDock.kt
        ├── LyricsCanvas.kt
        ├── ManualLyricsDialog.kt
        └── PlayerScreen.kt
```

---

## Building from Source

### Prerequisites
- **JDK 17**
- **Android SDK 35** (Build Tools `35.0.0`)
- **Android Studio (Ladybug or newer)** or **Gradle 8.9**

> Note: This repository ignores `local.properties`, `keystore/`, `*.jks`, `*.keystore`, and local toolchain/build folders via `.gitignore`. Open the project in Android Studio to generate `local.properties` automatically, or provide `ANDROID_HOME` and `JAVA_HOME` in your environment.

### Debug Build
```bash
gradle :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Signed Release Build
Release signing in `app/build.gradle.kts` reads credentials strictly from environment variables. Keystore files are excluded from version control.

Set the following variables before running the release build (PowerShell example):
```powershell
$env:MUSIKOI_KEYSTORE_PATH  = "C:\path\to\your-release-key.jks"
$env:MUSIKOI_STORE_PASSWORD = "<store-password>"
$env:MUSIKOI_KEY_ALIAS      = "<key-alias>"
$env:MUSIKOI_KEY_PASSWORD   = "<key-password>"

gradle :app:assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`

If `MUSIKOI_KEYSTORE_PATH` is unset, Gradle builds an unsigned minified release APK using R8/ProGuard shrinking.

---

## iOS (`xtool` / SwiftPM)

The native iOS port lives inside `ios/` and targets **iOS 16+** using 100% first-party Apple frameworks (`SwiftUI`, `AVFoundation`, `MediaPlayer`, `SQLite3`, `UniformTypeIdentifiers`) with zero third-party dependencies and zero telemetry.

### iOS Feature Parity
- **Matte Black & Hot Rod Red 80/20 UI:** Custom geometric `GriddyIcons`, tactile buttons, frosted-glass `SlidingGlassSidebar` (`.ultraThinMaterial` + `#CC141418`), and dynamic `uKoi` footer.
- **Files App & Linked Folders:** Exposes `On My iPhone → MusiKoi` directly in Apple's Files app (`UIFileSharingEnabled`), plus a **`+ Folder`** document picker with persistent security-scoped bookmarks and recursive subfolder filter chips (`.mp3`, `.flac`, `.m4a`, `.wav`, `.ogg`, `.opus`, `.aac`, `.alac`, `.aiff`).
- **Dual-Deck `AVAudioEngine` Crossfade & Automix:** Equal-power `cos`/`sin` crossfade (`1–12s`), `-45 dBFS` trailing silence detection, and Lock Screen / Control Center integration (`MPNowPlayingInfoCenter` + `MPRemoteCommandCenter`).
- **Real-Time Bass-Reactive Edge Glow:** Zero-allocation 2nd-order Butterworth LPF (`135 Hz`) tapping internal `AVAudioEngine` mixer buffers (zero microphone permission required) feeding a latency-compensated `BassEnergyBus` and 60fps `Canvas` overlay.
- **Smart Synced Lyrics & SQLite Cache:** Metadata sanitization, local `.lrc` sidecar loading, multi-stage HTTPS-only LRCLIB matching, parameterized SQLite offline cache (`LyricsDatabase`), tap-to-seek `LyricsCanvas`, and long-press `ManualLyricsDialog`.

### Building iOS with `xtool`
1. **GitHub Actions (Automated CI from Windows/Linux/macOS):**
   - Push changes under `ios/` or trigger **Build iOS (xtool)** manually in the **Actions** tab (`.github/workflows/ios-build.yml`).
   - GitHub Actions (`macos-15`) installs `xtool`, runs `MusiKoiTests` on an iPhone Simulator, builds a Release bundle via `xtool dev build --configuration release`, and uploads **`MusiKoi-iOS-unsigned-ipa`** (`ios/MusiKoi-unsigned.ipa`) for sideloading via **AltStore**, **SideStore**, or **Sideloadly**.
2. **Local `xtool` CLI:**
   ```bash
   cd ios
   xtool dev build --configuration release
   # Or sign & deploy directly to a USB-connected iPhone:
   xtool dev
   ```

```text
ios/
├── Package.swift
├── xtool.yml
├── MusiKoi/
│   ├── Resources/
│   │   ├── Info.plist
│   │   └── Assets.xcassets/
│   └── Sources/
│       ├── App/MusiKoiApp.swift
│       ├── Audio/DualDeckAudioEngine.swift
│       ├── Audio/DSP/
│       ├── Core/ (Security/, Theme/, UI/)
│       ├── Data/ (Local/, Remote/)
│       ├── Domain/ (Models/, UseCases/)
│       └── Presentation/ (Library/, Player/, PlayerViewModel.swift)
└── MusiKoiTests/
    └── MusiKoiCoreTests.swift
```

---

Engineered by **uKoi**
