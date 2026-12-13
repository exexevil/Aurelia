# Aurelia Music Player

**Aurelia Music** (`com.exevil.aureliamusic`) is an offline Android music player built with Kotlin, Jetpack Compose (Material 3), and Jetpack Media3. It preserves a distraction-free local music experience while adding deep customization, hardware-backed audio DSP, and Liquid Glass visuals.

## Key Features (v2.0.0)

- **Offline Media3 Playback Engine**: Plays local `MP3`, `FLAC`, `WAV`, `AAC`, `OGG`, and `M4A` tracks scanned automatically from `MediaStore`, with background `MediaSessionService`, lock-screen controls, and audio focus handling.
- **Three-Dot Speed & Pitch Engine (Now Playing)**: Playback Speed (`0.5x`–`2.0x`) and Pitch Engine (`-12` to `+12` semitones with Independent Pitch Preservation) are tucked cleanly into the vertical `⋮` menu on the Now Playing screen alongside modal bottom sheets and reset controls.
- **Built-in Equalizer & Audio Effects**: Hardware-bound `Equalizer` sliders matching device frequency bands, 11 built-in presets (`Normal`, `Flat`, `Bass Boost`, `Classical`, `Dance`, `Electronic`, `Hip-Hop`, `Jazz`, `Pop`, `Rock`, `Vocal`), custom preset create/edit/delete, `BassBoost`, `Virtualizer`, `LoudnessEnhancer` preamp, and a custom Media3 `StereoBalanceAudioProcessor` for Left/Right balance.
- **Advanced Mini Player Customization + Live Preview**: 5 curated presets (`Style A`–`E`), real-time interactive preview synced to Media3 playback, and granular controls for layout, artwork size/radius/position/animation, text styling, buttons, progress bar styles, surface theme/opacity, and animations.
- **Advanced Navigation Customization + Live Preview**: Reorderable destinations (`Home`, `Songs`, `Albums`, `Artists`, `Playlists`, `Folders`, `Favorites`, `Settings`), visibility toggles (protecting essential Settings access), 5 icon pack styles, custom labels & per-tab icons, indicator styles, and finger-following drag scrubbing.
- **Custom Application Icon Gallery & Cropper**: Primary Aurelia launcher icon plus 16 built-in AI icons (`Glass`, `Modern`, `Aesthetic`, `Creative` collections) switched via manifest `<activity-alias>` components, plus Photo Picker image import with 1:1 interactive pan/zoom cropping and home-screen shortcut pinning.
- **Organized 4-Category Settings**: `Playback Settings`, `Mini Player`, `Appearance & Personalization`, and `General Settings`, persisted via Jetpack DataStore Preferences.

## Build & Toolchain Configuration

- **Application ID:** `com.exevil.aureliamusic` (`namespace = "com.example"`)
- **Version:** `2.0.0` (`versionCode = 2`)
- **Compile SDK:** `36.1` (`release(36) { minorApiLevel = 1 }`)
- **Target SDK:** `36` | **Min SDK:** `24`
- **Build Tools:** `36.0.0` | **AGP:** `9.1.1` | **Gradle:** `9.3.1` | **Java:** JDK `21` (JVM bytecode `11`)

## Building Locally & CI Automation

```bash
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Output Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions (`.github/workflows/android-build.yml`) compiles Kotlin, runs unit tests, builds `app-debug.apk`, verifies APK manifest metadata with `apkanalyzer`, and uploads the downloadable artifact **`aurelia-music-debug-apk`**.
