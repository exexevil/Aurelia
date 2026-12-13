# Changelog

## [2.0.0] - 2026-12-13

### Added
- **Three-Dot Speed & Pitch Menu**: Relocated Playback Speed (`0.5x–2.0x`) and Pitch Engine (`-12..+12` st + Independent Pitch Preservation) from the main Now Playing canvas into the top-right `⋮` overflow menu with dedicated modal bottom sheets and Reset actions.
- **Built-in Equalizer & Audio Effects**: Integrated hardware `Equalizer`, `BassBoost`, `Virtualizer`, `LoudnessEnhancer` preamp, and a custom Media3 `StereoBalanceAudioProcessor`, complete with 11 built-in presets, custom preset CRUD, and real-time persistence.
- **Custom Application Icon System**: Added Aurelia's primary cat-headphones launcher icon, 16 built-in gallery icons across `Glass`, `Modern`, `Aesthetic`, and `Creative` collections via manifest `<activity-alias>` switching, Photo Picker import with 1:1 square pan/zoom cropping, home shortcut pinning, and Restore Original Icon.
- **Mini Player Customization + Live Preview**: Added 5 presets (`Style A`–`E`), real-time top preview, and fine-grained customization for layout, artwork, text, transport buttons, progress bar styles, themes, and animations.
- **Navigation Customization + Live Preview**: Added live navigation bar preview, drag-and-drop & arrow reordering, destination visibility toggles (`Settings` protected), 5 icon pack styles, custom labels, per-item icons, indicator styles, and sizing sliders.
- **Library Destinations & Collections**: Added dedicated `Home`, `Artists`, `Playlists` (create/rename/delete/add tracks), and `Favorites` views alongside `Songs`, `Albums`, and `Folders`.
- **Reorganized Settings Screen**: Structured Settings into 4 categories (`Playback Settings`, `Mini Player`, `Appearance & Personalization`, `General Settings`) persisted in Jetpack DataStore Preferences.

### Changed
- Updated `applicationId` to `com.exevil.aureliamusic`, `versionCode` to `2`, and `versionName` to `2.0.0`.
- Restyled UI theme to Aurelia Music's dark obsidian-purple Liquid Glass palette (`#090A10`, `#211A30`, `#B9A4FF`).
