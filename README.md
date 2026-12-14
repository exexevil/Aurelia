# Aurelia Music Player

<p align="center">
  <img src="https://raw.githubusercontent.com/exexevil/Aurelia/main/app/src/main/res/drawable/ic_aurelia_primary.jpg" alt="Aurelia app icon" width="112">
</p>

<h2 align="center">Aurelia — Your music. Your atmosphere.</h2>

<p align="center">
  A customizable, offline-first Android music player built with Kotlin and Jetpack Compose.
  Designed around your local music library, a Liquid Glass-inspired interface, and detailed playback customization.
</p>

<p align="center">
  <a href="https://github.com/exexevil/Aurelia/releases/latest"><img src="https://img.shields.io/github/v/release/exexevil/Aurelia?display_name=tag&style=for-the-badge&color=9b8cff" alt="Latest release"></a>
  <a href="https://github.com/exexevil/Aurelia/actions/workflows/android-build.yml"><img src="https://img.shields.io/github/actions/workflow/status/exexevil/Aurelia/android-build.yml?branch=main&style=for-the-badge&label=Android%20build" alt="Android build status"></a>
  <a href="https://github.com/exexevil/Aurelia"><img src="https://img.shields.io/github/stars/exexevil/Aurelia?style=for-the-badge&color=8bdde8" alt="GitHub stars"></a>
  <a href="https://github.com/exexevil/Aurelia/blob/main/LICENSE"><img src="https://img.shields.io/badge/license-not%20specified-lightgrey?style=for-the-badge" alt="License not specified"></a>
</p>

<p align="center">
  <a href="https://exexevil.github.io/Aurelia/"><strong>Official Website</strong></a> ·
  <a href="https://github.com/exexevil/Aurelia/releases/latest"><strong>Download APK</strong></a> ·
  <a href="https://github.com/exexevil/Aurelia/releases"><strong>All Releases</strong></a>
</p>

---

## About

Aurelia is a native Android music player for listening to audio stored on your device. It combines a local music library and background playback with customizable player controls, audio effects, navigation, and launcher icons.

The project aims to keep the listening experience focused while giving users meaningful control over how the app looks and behaves.

## Screenshots

These images are original screenshots attached to the Aurelia **v.1000.2** GitHub release.

<p align="center">
  <img src="https://github.com/user-attachments/assets/e3612675-7142-4491-bf0c-e8895bf44ba7" alt="Aurelia app screenshot 1" width="30%">
  <img src="https://github.com/user-attachments/assets/c7a81846-70b6-47b7-8bf1-a10ac7e8d9af" alt="Aurelia app screenshot 2" width="30%">
  <img src="https://github.com/user-attachments/assets/37121966-ad2b-4d49-ae5d-52f52124dfbb" alt="Aurelia app screenshot 3" width="30%">
</p>
<p align="center">
  <img src="https://github.com/user-attachments/assets/905844b6-9008-4ada-936f-456cf96ac328" alt="Aurelia app screenshot 4" width="30%">
  <img src="https://github.com/user-attachments/assets/70de9de7-b1fe-4602-8f79-2e9f361027b7" alt="Aurelia app screenshot 5" width="30%">
  <img src="https://github.com/user-attachments/assets/22f0ee60-d84d-44c5-979c-684d3dcae449" alt="Aurelia app screenshot 6" width="30%">
</p>

## Features

### Music library and playback
- Browse songs, albums, artists, playlists, folders, and favorites.
- Discover device audio through Android MediaStore.
- Add selected folders through Android's Storage Access Framework (SAF).
- Enable or disable managed folders and control which tracks appear in the library.
- Hide individual tracks and restore hidden tracks from Settings.
- Play local audio in the background using AndroidX Media3.
- Media session integration, audio-focus handling, and lock-screen/media notification controls.
- Supported local formats documented by the project: MP3, FLAC, WAV, AAC, OGG, and M4A.

### Audio controls and effects
- Playback speed control from **0.5× to 2.0×**.
- Pitch adjustment from **−12 to +12 semitones**.
- Built-in equalizer with 11 presets: Normal, Flat, Bass Boost, Classical, Dance, Electronic, Hip-Hop, Jazz, Pop, Rock, and Vocal.
- Custom equalizer presets that can be created, edited, and deleted.
- Bass Boost, Virtualizer, and Loudness Enhancer controls.
- Left/right stereo balance control.

*Audio effect availability and behavior can depend on the Android device and its audio implementation.*

### Mini Player personalization
- Five starting Mini Player styles (Style A–E).
- Live preview connected to the current playback state.
- Customize layout, artwork size and shape, artwork position and animation, text, buttons, progress bar, surface appearance, opacity, and animations.

### Navigation and appearance
- Reorder navigation destinations and control their visibility.
- Customize navigation labels, per-tab icons, icon-pack style, and selected indicator.
- Choose from the built-in launcher icon collection.
- Import a personal launcher image using the system Photo Picker and crop it.
- Four organized settings areas: Playback Settings, Mini Player, Appearance & Personalization, and General Settings.

## Latest Release

The latest published GitHub release currently linked by this repository is **[v.1000.2 — Aurelia Final Update](https://github.com/exexevil/Aurelia/releases/tag/v.1000.2)**.

### Download

<p align="center">
  <a href="https://github.com/exexevil/Aurelia/releases/download/v.1000.2/Aurelia2.apk">
    <img src="https://img.shields.io/badge/Download-Aurelia2.apk-8d7cf6?style=for-the-badge&logo=android&logoColor=white" alt="Download Aurelia APK">
  </a>
</p>

Or visit **[GitHub Releases](https://github.com/exexevil/Aurelia/releases/latest)** to see the release notes and available assets.

### What's new in v.1000.2
- Improved overall speed, responsiveness, navigation, and screen transitions.
- Reduced unnecessary loading screens and delays.
- Improved first-open music library refresh and local file scanning.
- Added folder and file access controls so users can choose what appears in the library.
- Added an option to hide file-selection controls in Settings.
- Improved full-screen player closing gestures; pulling down from the playback screen opens the Mini Player.
- Added a simple music visibility toggle.
- Improved interface consistency and fixed various UI and interaction issues.

See the **[full changelog](https://github.com/exexevil/Aurelia/compare/v.0.0.0.3...v.1000.2)** for the complete changes.

## Compatibility

| Item | Value |
|---|---|
| Platform | Android |
| Minimum Android version | Android 7.0 (API 24) |
| Target SDK | 36 |
| Application ID | `com.exevil.aureliamusic` |
| Gradle `versionName` | `2.0.0` |
| Gradle `versionCode` | `2` |

The GitHub release tag (`v.1000.2`) is the published release identifier; the Android app's Gradle version name is `2.0.0`. They are separate version labels.

## Technology

Aurelia is a native Android project. The current Gradle configuration and source tree use:

- **Kotlin** for application code.
- **Jetpack Compose** and **Material 3** for the UI.
- **AndroidX Media3** (ExoPlayer and Media3 Session) for playback and media-session integration.
- **Room** for structured local persistence.
- **Jetpack DataStore Preferences** for saved preferences.
- **Coil Compose** for image loading in Compose UI.
- **KSP** with the Room compiler.
- **Gradle Kotlin DSL** for project configuration.

The app is organized around Compose screens and UI state/ViewModel logic, with dedicated playback and data/repository components. Room and DataStore provide local persistence for their respective data and preferences.

## Build from Source

### Requirements

Use the project toolchain configured in the repository:

- JDK 21
- Android SDK / Build Tools 36.0.0
- Android Gradle Plugin 9.1.1
- Gradle 9.3.1 (the Gradle Wrapper is included)

### Build commands

From the repository root:

```bash
# Compile Kotlin sources
./gradlew :app:compileDebugKotlin

# Run local unit tests
./gradlew :app:testDebugUnitTest

# Build the debug APK
./gradlew :app:assembleDebug
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Continuous Integration

The GitHub Actions workflow at `.github/workflows/android-build.yml` runs the Android debug build pipeline. It compiles Kotlin, runs unit tests, builds the debug APK, checks APK manifest metadata with `apkanalyzer`, and uploads the workflow artifact named **`aurelia-music-debug-apk`**.

- [View build workflow](https://github.com/exexevil/Aurelia/actions/workflows/android-build.yml)
- [View workflow runs](https://github.com/exexevil/Aurelia/actions)

## Project Links

- **Official website:** https://exexevil.github.io/Aurelia/
- **Source repository:** https://github.com/exexevil/Aurelia
- **Latest release:** https://github.com/exexevil/Aurelia/releases/latest
- **All releases:** https://github.com/exexevil/Aurelia/releases
- **Issues and bug reports:** https://github.com/exexevil/Aurelia/issues

## License

A license file has not been identified in the repository. Unless a license is added, do not assume that the source code is available for unrestricted reuse, modification, or redistribution.
