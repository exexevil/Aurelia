package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

// =====================================================================
// Equalizer & Audio Effects Models
// =====================================================================

@Immutable
data class CustomEqPreset(
    val id: String,
    val name: String,
    val bandLevelsMb: List<Int>,
)

@Immutable
data class HardwareEqCapabilities(
    val isBoundToAudioSession: Boolean = false,
    val audioSessionId: Int = 0,
    val bandCount: Int = 5,
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val centerFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bassBoostSupported: Boolean = true,
    val virtualizerSupported: Boolean = true,
    val loudnessSupported: Boolean = true,
) {
    fun formatFreqLabel(bandIndex: Int): String {
        val hz = centerFreqsHz.getOrElse(bandIndex) { 1000 }
        return if (hz >= 1000) {
            val khz = hz / 1000f
            if (khz % 1f < 0.05f) "${khz.roundToInt()}kHz" else "${"%.1f".format(khz)}kHz"
        } else {
            "${hz}Hz"
        }
    }
}

@Immutable
data class EqualizerSettings(
    val enabled: Boolean = false,
    val activePresetId: String = "normal",
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,     // 0..1000
    val virtualizerStrength: Int = 0,   // 0..1000
    val preampGainDb: Float = 0f,       // -12f..+12f
    val balance: Float = 0f,            // -1f (Left) .. 0f .. +1f (Right)
    val customPresets: List<CustomEqPreset> = emptyList(),
)

object BuiltInEqPresets {
    data class EqPresetSpec(
        val id: String,
        val displayName: String,
        // Anchor pairs of (frequencyHz, gainDb) mapped smoothly onto any device's band frequencies
        val curveAnchors: List<Pair<Int, Float>>,
    )

    val all: List<EqPresetSpec> = listOf(
        EqPresetSpec("normal", "Normal", listOf(60 to 0f, 230 to 0f, 910 to 0f, 3600 to 0f, 14000 to 0f)),
        EqPresetSpec("flat", "Flat", listOf(60 to 0f, 230 to 0f, 910 to 0f, 3600 to 0f, 14000 to 0f)),
        EqPresetSpec("bass_boost", "Bass Boost", listOf(60 to 6.5f, 230 to 4.5f, 910 to 0.5f, 3600 to -0.5f, 14000 to 0f)),
        EqPresetSpec("classical", "Classical", listOf(60 to 4.5f, 230 to 2.5f, 910 to -1.5f, 3600 to 3.5f, 14000 to 4.5f)),
        EqPresetSpec("dance", "Dance", listOf(60 to 5.5f, 230 to 4.0f, 910 to 1.0f, 3600 to 3.0f, 14000 to 4.0f)),
        EqPresetSpec("electronic", "Electronic", listOf(60 to 6.0f, 230 to 3.5f, 910 to -0.5f, 3600 to 4.0f, 14000 to 5.5f)),
        EqPresetSpec("hip_hop", "Hip-Hop", listOf(60 to 6.5f, 230 to 4.5f, 910 to 0.0f, 3600 to 2.5f, 14000 to 3.0f)),
        EqPresetSpec("jazz", "Jazz", listOf(60 to 3.5f, 230 to 2.0f, 910 to -1.5f, 3600 to 2.5f, 14000 to 4.0f)),
        EqPresetSpec("pop", "Pop", listOf(60 to -1.0f, 230 to 2.5f, 910 to 4.0f, 3600 to 3.0f, 14000 to -1.0f)),
        EqPresetSpec("rock", "Rock", listOf(60 to 4.5f, 230 to 2.5f, 910 to -1.0f, 3600 to 3.5f, 14000 to 5.0f)),
        EqPresetSpec("vocal", "Vocal", listOf(60 to -2.5f, 230 to -1.0f, 910 to 4.5f, 3600 to 4.0f, 14000 to 1.5f)),
    )

    fun computeBandLevelsMb(
        presetId: String,
        centerFreqsHz: List<Int>,
        minMb: Int,
        maxMb: Int,
    ): List<Int> {
        val spec = all.firstOrNull { it.id == presetId } ?: all.first()
        return centerFreqsHz.map { freq ->
            val gainDb = interpolateDb(freq.coerceAtLeast(20), spec.curveAnchors)
            (gainDb * 100f).roundToInt().coerceIn(minMb, maxMb)
        }
    }

    private fun interpolateDb(freqHz: Int, anchors: List<Pair<Int, Float>>): Float {
        if (anchors.isEmpty()) return 0f
        if (freqHz <= anchors.first().first) return anchors.first().second
        if (freqHz >= anchors.last().first) return anchors.last().second

        val logF = log10(freqHz.toDouble())
        for (i in 0 until anchors.lastIndex) {
            val (f0, g0) = anchors[i]
            val (f1, g1) = anchors[i + 1]
            if (freqHz in f0..f1) {
                val log0 = log10(f0.toDouble())
                val log1 = log10(f1.toDouble())
                val t = ((logF - log0) / (log1 - log0).coerceAtLeast(0.0001)).toFloat()
                return g0 + (g1 - g0) * t
            }
        }
        return 0f
    }

    fun computeStereoBalanceGains(balance: Float): Pair<Float, Float> {
        val clamped = balance.coerceIn(-1f, 1f)
        val left = if (clamped > 0f) 1f - clamped else 1f
        val right = if (clamped < 0f) 1f + clamped else 1f
        return left.coerceIn(0f, 1f) to right.coerceIn(0f, 1f)
    }

    fun normalizeBandCount(levels: List<Int>, targetCount: Int): List<Int> {
        if (targetCount <= 0) return emptyList()
        if (levels.size == targetCount) return levels
        if (levels.isEmpty()) return List(targetCount) { 0 }
        return List(targetCount) { index ->
            val mapped = if (targetCount == 1) 0 else {
                (index.toFloat() / (targetCount - 1) * (levels.size - 1)).roundToInt()
            }
            levels[mapped.coerceIn(0, levels.lastIndex)]
        }
    }

    fun findMatchingBuiltInPresetId(
        levelsMb: List<Int>,
        centerFreqsHz: List<Int>,
        minMb: Int,
        maxMb: Int,
    ): String? {
        return all.firstOrNull { spec ->
            val expected = computeBandLevelsMb(spec.id, centerFreqsHz, minMb, maxMb)
            expected.size == levelsMb.size && expected.zip(levelsMb).all { (a, b) -> abs(a - b) <= 35 }
        }?.id
    }
}

// =====================================================================
// Mini Player Customization Models
// =====================================================================

enum class MiniPlayerPreset(val label: String, val subtitle: String) {
    STYLE_A_MINIMAL("Style A — Minimal", "Clean flat hairline strip"),
    STYLE_B_GLASS("Style B — Glass", "Aurelia translucent prism card"),
    STYLE_C_FLOATING("Style C — Floating", "Elevated pill with glow border"),
    STYLE_D_ARTWORK_FOCUSED("Style D — Artwork Focused", "Large animated vinyl cover"),
    STYLE_E_COMPACT("Style E — Compact", "Slim one-hand travel bar"),
}

enum class MiniPlayerLayoutMode(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    EXPANDED("Expanded"),
    FLOATING("Floating"),
}

enum class MiniArtworkPosition(val label: String) {
    LEFT("Left"),
    RIGHT("Right"),
}

enum class MiniArtworkAnimation(val label: String) {
    NONE("None"),
    PULSE("Pulse"),
    ROTATE("Rotate"),
}

enum class MiniTextAlignment(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
}

enum class MiniProgressStyle(val label: String) {
    LINE("Thin Line"),
    THICK_GLOW("Glow Bar"),
    NONE("Hidden"),
}

enum class MiniPlayerTheme(val label: String) {
    AURELIA_PURPLE("Aurelia Plum"),
    OBSIDIAN("Obsidian Dark"),
    MIDNIGHT_BLUE("Midnight Indigo"),
    ROSE_QUARTZ("Rose Velvet"),
    EMERALD_GLASS("Aurora Jade"),
}

enum class MiniEntryAnimation(val label: String) {
    SLIDE("Slide Up"),
    FADE("Smooth Fade"),
    SCALE("Spring Pop"),
}

enum class MiniButtonAnimation(val label: String) {
    SPRING("Spring Tap"),
    GLOW("Aura Pulse"),
    NONE("Static"),
}

@Immutable
data class MiniPlayerConfig(
    val preset: MiniPlayerPreset = MiniPlayerPreset.STYLE_B_GLASS,
    // Layout
    val layoutMode: MiniPlayerLayoutMode = MiniPlayerLayoutMode.STANDARD,
    val heightDp: Int = 72,
    val widthFraction: Float = 0.94f,
    val horizontalPaddingDp: Int = 12,
    val verticalPaddingDp: Int = 10,
    val bottomSpacingDp: Int = 6,
    // Artwork
    val showArtwork: Boolean = true,
    val artworkSizeDp: Int = 46,
    val artworkCornerRadiusDp: Int = 14,
    val artworkAnimation: MiniArtworkAnimation = MiniArtworkAnimation.PULSE,
    val artworkPosition: MiniArtworkPosition = MiniArtworkPosition.LEFT,
    // Text
    val showTitle: Boolean = true,
    val showArtist: Boolean = true,
    val textAlignment: MiniTextAlignment = MiniTextAlignment.LEFT,
    val titleFontSizeSp: Int = 15,
    val artistFontSizeSp: Int = 12,
    val textMaxLines: Int = 1,
    // Controls
    val showPlayPause: Boolean = true,
    val showPrevious: Boolean = false,
    val showNext: Boolean = true,
    val showProgressBar: Boolean = true,
    val progressStyle: MiniProgressStyle = MiniProgressStyle.THICK_GLOW,
    val controlIconSizeDp: Int = 24,
    val buttonSpacingDp: Int = 4,
    // Appearance
    val backgroundTheme: MiniPlayerTheme = MiniPlayerTheme.AURELIA_PURPLE,
    val backgroundAlpha: Float = 0.80f,
    val cornerRadiusDp: Int = 24,
    val glassEffect: Boolean = true,
    val blurIntensityDp: Int = 12,
    val gradientBackground: Boolean = true,
    val borderEnabled: Boolean = true,
    val shadowElevationDp: Int = 8,
    // Animation
    val entryAnimation: MiniEntryAnimation = MiniEntryAnimation.SLIDE,
    val buttonAnimation: MiniButtonAnimation = MiniButtonAnimation.SPRING,
) {
    companion object {
        fun fromPreset(preset: MiniPlayerPreset): MiniPlayerConfig = when (preset) {
            MiniPlayerPreset.STYLE_A_MINIMAL -> MiniPlayerConfig(
                preset = preset,
                layoutMode = MiniPlayerLayoutMode.COMPACT,
                heightDp = 62,
                widthFraction = 0.96f,
                horizontalPaddingDp = 12,
                verticalPaddingDp = 8,
                showArtwork = true,
                artworkSizeDp = 40,
                artworkCornerRadiusDp = 10,
                artworkAnimation = MiniArtworkAnimation.NONE,
                showPrevious = false,
                showNext = true,
                progressStyle = MiniProgressStyle.LINE,
                backgroundTheme = MiniPlayerTheme.OBSIDIAN,
                backgroundAlpha = 0.92f,
                cornerRadiusDp = 16,
                glassEffect = false,
                gradientBackground = false,
                borderEnabled = true,
                shadowElevationDp = 2,
                entryAnimation = MiniEntryAnimation.FADE,
                buttonAnimation = MiniButtonAnimation.NONE,
            )

            MiniPlayerPreset.STYLE_B_GLASS -> MiniPlayerConfig(preset = preset)

            MiniPlayerPreset.STYLE_C_FLOATING -> MiniPlayerConfig(
                preset = preset,
                layoutMode = MiniPlayerLayoutMode.FLOATING,
                heightDp = 76,
                widthFraction = 0.90f,
                horizontalPaddingDp = 16,
                verticalPaddingDp = 10,
                bottomSpacingDp = 12,
                artworkSizeDp = 48,
                artworkCornerRadiusDp = 24,
                artworkAnimation = MiniArtworkAnimation.ROTATE,
                showPrevious = true,
                showNext = true,
                progressStyle = MiniProgressStyle.THICK_GLOW,
                backgroundTheme = MiniPlayerTheme.MIDNIGHT_BLUE,
                backgroundAlpha = 0.72f,
                cornerRadiusDp = 34,
                glassEffect = true,
                blurIntensityDp = 18,
                gradientBackground = true,
                borderEnabled = true,
                shadowElevationDp = 14,
                entryAnimation = MiniEntryAnimation.SCALE,
                buttonAnimation = MiniButtonAnimation.SPRING,
            )

            MiniPlayerPreset.STYLE_D_ARTWORK_FOCUSED -> MiniPlayerConfig(
                preset = preset,
                layoutMode = MiniPlayerLayoutMode.EXPANDED,
                heightDp = 88,
                widthFraction = 0.95f,
                horizontalPaddingDp = 14,
                verticalPaddingDp = 10,
                artworkSizeDp = 64,
                artworkCornerRadiusDp = 18,
                artworkAnimation = MiniArtworkAnimation.ROTATE,
                textAlignment = MiniTextAlignment.LEFT,
                titleFontSizeSp = 16,
                artistFontSizeSp = 13,
                textMaxLines = 2,
                showPrevious = true,
                showNext = true,
                progressStyle = MiniProgressStyle.THICK_GLOW,
                backgroundTheme = MiniPlayerTheme.ROSE_QUARTZ,
                backgroundAlpha = 0.84f,
                cornerRadiusDp = 26,
                glassEffect = true,
                gradientBackground = true,
                borderEnabled = true,
                shadowElevationDp = 10,
            )

            MiniPlayerPreset.STYLE_E_COMPACT -> MiniPlayerConfig(
                preset = preset,
                layoutMode = MiniPlayerLayoutMode.COMPACT,
                heightDp = 58,
                widthFraction = 0.88f,
                horizontalPaddingDp = 10,
                verticalPaddingDp = 6,
                artworkSizeDp = 38,
                artworkCornerRadiusDp = 19,
                artworkAnimation = MiniArtworkAnimation.NONE,
                showPrevious = false,
                showNext = false,
                showProgressBar = true,
                progressStyle = MiniProgressStyle.LINE,
                controlIconSizeDp = 22,
                backgroundTheme = MiniPlayerTheme.AURELIA_PURPLE,
                backgroundAlpha = 0.86f,
                cornerRadiusDp = 29,
                glassEffect = true,
                borderEnabled = true,
                shadowElevationDp = 6,
            )
        }
    }
}

// =====================================================================
// Navigation Customization Models
// =====================================================================

enum class NavDestination(
    val defaultLabel: String,
    val isEssential: Boolean = false,
) {
    HOME("Home"),
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    FAVORITES("Favorites"),
    SETTINGS("Settings", isEssential = true),
}

enum class NavIconStyle(val label: String) {
    MINIMAL("Minimal"),
    OUTLINE("Outline"),
    FILLED("Filled"),
    MODERN_ROUNDED("Modern Rounded"),
    AESTHETIC("Aesthetic"),
}

enum class NavLabelMode(val label: String) {
    ICON_AND_TEXT("Icon + Text"),
    ICON_ONLY("Icon Only"),
    SELECTED_ONLY("Active Label Only"),
}

enum class NavBackgroundStyle(val label: String) {
    LIQUID_GLASS("Liquid Glass"),
    AURELIA_DARK("Aurelia Dark"),
    GRADIENT_PRISM("Gradient Prism"),
    SOLID_MINIMAL("Solid Minimal"),
}

enum class NavIndicatorStyle(val label: String) {
    CAPSULE("Floating Capsule"),
    UNDERLINE("Neon Underline"),
    PILL_GLOW("Aura Pill"),
    NONE("Subtle Tint"),
}

enum class NavAnimationStyle(val label: String) {
    SPRING("Bouncy Spring"),
    SMOOTH("Smooth Slide"),
    INSTANT("Snappy"),
}

enum class NavIconVariant(val label: String) {
    DEFAULT("Destination Default"),
    MUSIC_NOTE("Music Note"),
    DISC("Vinyl Disc"),
    WAVE("Waveform"),
    HEART("Heart"),
    STAR("Sparkle Star"),
    COMPASS("Compass"),
    HEADPHONES("Headphones"),
}

@Immutable
data class NavItemConfig(
    val destination: NavDestination,
    val visible: Boolean = true,
    val customLabel: String = "",
    val iconVariant: NavIconVariant = NavIconVariant.DEFAULT,
) {
    val resolvedLabel: String
        get() = customLabel.trim().ifEmpty { destination.defaultLabel }
}

@Immutable
data class NavConfig(
    val items: List<NavItemConfig> = defaultItems(),
    val iconStyle: NavIconStyle = NavIconStyle.FILLED,
    val labelMode: NavLabelMode = NavLabelMode.ICON_AND_TEXT,
    val backgroundStyle: NavBackgroundStyle = NavBackgroundStyle.LIQUID_GLASS,
    val indicatorStyle: NavIndicatorStyle = NavIndicatorStyle.CAPSULE,
    val animationStyle: NavAnimationStyle = NavAnimationStyle.SPRING,
    val iconSizeDp: Int = 22,
    val labelSizeSp: Int = 11,
    val itemSpacingDp: Int = 2,
    val barHeightDp: Int = 64,
    val cornerRadiusDp: Int = 32,
) {
    val visibleItems: List<NavItemConfig>
        get() = items.filter { it.visible || it.destination.isEssential }

    fun sanitized(): NavConfig {
        val seen = HashSet<NavDestination>()
        val normalized = mutableListOf<NavItemConfig>()
        items.forEach { item ->
            if (seen.add(item.destination)) {
                normalized.add(
                    if (item.destination.isEssential) item.copy(visible = true) else item
                )
            }
        }
        NavDestination.entries.forEach { dest ->
            if (seen.add(dest)) {
                normalized.add(NavItemConfig(destination = dest, visible = defaultVisibility(dest)))
            }
        }
        // Guarantee at least 2 visible tabs including SETTINGS
        val visibleCount = normalized.count { it.visible }
        val finalList = if (visibleCount < 2) {
            normalized.map {
                if (it.destination == NavDestination.SONGS || it.destination.isEssential) {
                    it.copy(visible = true)
                } else it
            }
        } else {
            normalized
        }
        return copy(
            items = finalList,
            iconSizeDp = iconSizeDp.coerceIn(18, 28),
            labelSizeSp = labelSizeSp.coerceIn(9, 13),
            itemSpacingDp = itemSpacingDp.coerceIn(0, 12),
            barHeightDp = barHeightDp.coerceIn(56, 78),
            cornerRadiusDp = cornerRadiusDp.coerceIn(14, 38),
        )
    }

    companion object {
        private fun defaultVisibility(dest: NavDestination): Boolean = when (dest) {
            NavDestination.HOME,
            NavDestination.SONGS,
            NavDestination.ALBUMS,
            NavDestination.PLAYLISTS,
            NavDestination.SETTINGS,
            -> true
            NavDestination.ARTISTS,
            NavDestination.FOLDERS,
            NavDestination.FAVORITES,
            -> false
        }

        fun defaultItems(): List<NavItemConfig> = NavDestination.entries.map { dest ->
            NavItemConfig(destination = dest, visible = defaultVisibility(dest))
        }
    }
}

// =====================================================================
// App Icon Gallery Models
// =====================================================================

enum class IconCollection(val title: String, val description: String) {
    PRIMARY("Primary Identity", "Signature Aurelia Music icon"),
    GLASS("Glass Collection", "Translucent & refractive glass emblems"),
    MODERN("Modern Collection", "Minimal & sleek contemporary geometry"),
    AESTHETIC("Aesthetic Collection", "Atmospheric glow & vibrant gradients"),
    CREATIVE("Creative Collection", "Audio spectrum, 3D & futuristic waves"),
    CUSTOM("Custom Image", "Imported & cropped from your photo gallery"),
}

@Immutable
data class AppIconOption(
    val key: String,
    val title: String,
    val collection: IconCollection,
    val aliasClassName: String, // Relative to packageName, e.g. ".LauncherDefault"
    val previewDrawableName: String,
)

@Immutable
data class AppIconConfig(
    val activeIconKey: String = AppIconCatalog.DEFAULT_KEY,
    val customIconPath: String? = null,
    val customCropZoom: Float = 1f,
)

object AppIconCatalog {
    const val DEFAULT_KEY = "default_aurelia"
    const val CUSTOM_KEY = "custom_gallery"

    val defaultOption = AppIconOption(
        key = DEFAULT_KEY,
        title = "Aurelia Classic",
        collection = IconCollection.PRIMARY,
        aliasClassName = ".LauncherDefault",
        previewDrawableName = "ic_aurelia_primary",
    )

    val builtInGallery: List<AppIconOption> = listOf(
        // Glass Collection (4)
        AppIconOption("dark_glass", "Dark Glass", IconCollection.GLASS, ".LauncherDarkGlass", "ic_gallery_dark_glass"),
        AppIconOption("transparent_glass", "Transparent Glass", IconCollection.GLASS, ".LauncherTransparentGlass", "ic_gallery_transparent_glass"),
        AppIconOption("frosted_glass", "Frosted Glass", IconCollection.GLASS, ".LauncherFrostedGlass", "ic_gallery_frosted_glass"),
        AppIconOption("neon_glass", "Neon Glass", IconCollection.GLASS, ".LauncherNeonGlass", "ic_gallery_neon_glass"),
        // Modern Collection (4)
        AppIconOption("minimal_music", "Minimal Music", IconCollection.MODERN, ".LauncherMinimalMusic", "ic_gallery_minimal_music"),
        AppIconOption("modern_gradient", "Modern Gradient", IconCollection.MODERN, ".LauncherModernGradient", "ic_gallery_modern_gradient"),
        AppIconOption("premium_dark", "Premium Dark", IconCollection.MODERN, ".LauncherPremiumDark", "ic_gallery_premium_dark"),
        AppIconOption("abstract_music", "Abstract Music", IconCollection.MODERN, ".LauncherAbstractMusic", "ic_gallery_abstract_music"),
        // Aesthetic Collection (4)
        AppIconOption("purple_glow", "Purple Glow", IconCollection.AESTHETIC, ".LauncherPurpleGlow", "ic_gallery_purple_glow"),
        AppIconOption("blue_neon", "Blue Neon", IconCollection.AESTHETIC, ".LauncherBlueNeon", "ic_gallery_blue_neon"),
        AppIconOption("pink_gradient", "Pink Gradient", IconCollection.AESTHETIC, ".LauncherPinkGradient", "ic_gallery_pink_gradient"),
        AppIconOption("black_silver", "Black & Silver", IconCollection.AESTHETIC, ".LauncherBlackSilver", "ic_gallery_black_silver"),
        // Creative Collection (4)
        AppIconOption("3d_music", "3D Music", IconCollection.CREATIVE, ".Launcher3dMusic", "ic_gallery_3d_music"),
        AppIconOption("futuristic_music", "Futuristic Music", IconCollection.CREATIVE, ".LauncherFuturisticMusic", "ic_gallery_futuristic_music"),
        AppIconOption("waveform", "Waveform", IconCollection.CREATIVE, ".LauncherWaveform", "ic_gallery_waveform"),
        AppIconOption("audio_spectrum", "Audio Spectrum", IconCollection.CREATIVE, ".LauncherAudioSpectrum", "ic_gallery_audio_spectrum"),
    )

    val allManifestOptions: List<AppIconOption> = listOf(defaultOption) + builtInGallery

    fun findByKey(key: String): AppIconOption =
        allManifestOptions.firstOrNull { it.key == key } ?: defaultOption
}
