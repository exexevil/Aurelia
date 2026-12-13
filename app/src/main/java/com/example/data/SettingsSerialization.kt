package com.example.data

import com.example.model.CustomEqPreset
import com.example.model.EqualizerSettings
import com.example.model.MiniArtworkAnimation
import com.example.model.MiniArtworkPosition
import com.example.model.MiniButtonAnimation
import com.example.model.MiniEntryAnimation
import com.example.model.MiniPlayerConfig
import com.example.model.MiniPlayerLayoutMode
import com.example.model.MiniPlayerPreset
import com.example.model.MiniPlayerTheme
import com.example.model.MiniProgressStyle
import com.example.model.MiniTextAlignment
import com.example.model.NavAnimationStyle
import com.example.model.NavBackgroundStyle
import com.example.model.NavConfig
import com.example.model.NavDestination
import com.example.model.NavIconStyle
import com.example.model.NavIconVariant
import com.example.model.NavIndicatorStyle
import com.example.model.NavItemConfig
import com.example.model.NavLabelMode
import com.example.model.UserPlaylist
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Pure-Kotlin structured key=value serializer (UTF-8 URL-safe strings) so settings
 * and playlists persist reliably across restarts and pass both JVM & Android unit tests
 * without Android framework stub dependencies.
 */
object SettingsSerialization {

    private fun esc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun unesc(value: String): String = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun encodeMap(entries: List<Pair<String, String>>): String =
        entries.joinToString("&") { (k, v) -> "${esc(k)}=${esc(v)}" }

    private fun decodeMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("&").mapNotNull { token ->
            val idx = token.indexOf('=')
            if (idx <= 0) null
            else unesc(token.substring(0, idx)) to unesc(token.substring(idx + 1))
        }.toMap()
    }

    fun encodeEqualizer(eq: EqualizerSettings): String {
        val customEncoded = eq.customPresets.joinToString(";") { p ->
            listOf(esc(p.id), esc(p.name), p.bandLevelsMb.joinToString(",")).joinToString("|")
        }
        return encodeMap(
            listOf(
                "enabled" to eq.enabled.toString(),
                "activePresetId" to eq.activePresetId,
                "bands" to eq.bandLevelsMb.joinToString(","),
                "bassBoost" to eq.bassBoostStrength.toString(),
                "virtualizer" to eq.virtualizerStrength.toString(),
                "preampDb" to eq.preampGainDb.toString(),
                "balance" to eq.balance.toString(),
                "customPresets" to customEncoded,
            )
        )
    }

    fun decodeEqualizer(raw: String?): EqualizerSettings {
        val m = decodeMap(raw)
        if (m.isEmpty()) return EqualizerSettings()
        return try {
            val bands = m["bands"].orEmpty()
                .split(",")
                .mapNotNull { it.toIntOrNull() }
                .ifEmpty { listOf(0, 0, 0, 0, 0) }

            val customPresets = m["customPresets"].orEmpty()
                .split(";")
                .filter { it.isNotBlank() }
                .mapNotNull { chunk ->
                    val parts = chunk.split("|")
                    if (parts.size < 3) null
                    else {
                        val id = unesc(parts[0])
                        val name = unesc(parts[1])
                        val levels = parts[2].split(",").mapNotNull { it.toIntOrNull() }
                        if (id.isBlank() || name.isBlank()) null
                        else CustomEqPreset(id = id, name = name, bandLevelsMb = levels)
                    }
                }

            EqualizerSettings(
                enabled = m["enabled"]?.toBooleanStrictOrNull() ?: false,
                activePresetId = m["activePresetId"] ?: "normal",
                bandLevelsMb = bands,
                bassBoostStrength = (m["bassBoost"]?.toIntOrNull() ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (m["virtualizer"]?.toIntOrNull() ?: 0).coerceIn(0, 1000),
                preampGainDb = (m["preampDb"]?.toFloatOrNull() ?: 0f).coerceIn(-12f, 12f),
                balance = (m["balance"]?.toFloatOrNull() ?: 0f).coerceIn(-1f, 1f),
                customPresets = customPresets,
            )
        } catch (_: Exception) {
            EqualizerSettings()
        }
    }

    fun encodeMiniPlayer(cfg: MiniPlayerConfig): String = encodeMap(
        listOf(
            "preset" to cfg.preset.name,
            "layoutMode" to cfg.layoutMode.name,
            "heightDp" to cfg.heightDp.toString(),
            "widthFraction" to cfg.widthFraction.toString(),
            "hPad" to cfg.horizontalPaddingDp.toString(),
            "vPad" to cfg.verticalPaddingDp.toString(),
            "bSpace" to cfg.bottomSpacingDp.toString(),
            "showArt" to cfg.showArtwork.toString(),
            "artSize" to cfg.artworkSizeDp.toString(),
            "artRadius" to cfg.artworkCornerRadiusDp.toString(),
            "artAnim" to cfg.artworkAnimation.name,
            "artPos" to cfg.artworkPosition.name,
            "showTitle" to cfg.showTitle.toString(),
            "showArtist" to cfg.showArtist.toString(),
            "textAlign" to cfg.textAlignment.name,
            "titleSp" to cfg.titleFontSizeSp.toString(),
            "artistSp" to cfg.artistFontSizeSp.toString(),
            "maxLines" to cfg.textMaxLines.toString(),
            "showPlayPause" to cfg.showPlayPause.toString(),
            "showPrev" to cfg.showPrevious.toString(),
            "showNext" to cfg.showNext.toString(),
            "showProgress" to cfg.showProgressBar.toString(),
            "progressStyle" to cfg.progressStyle.name,
            "iconSize" to cfg.controlIconSizeDp.toString(),
            "btnSpacing" to cfg.buttonSpacingDp.toString(),
            "bgTheme" to cfg.backgroundTheme.name,
            "bgAlpha" to cfg.backgroundAlpha.toString(),
            "corner" to cfg.cornerRadiusDp.toString(),
            "glass" to cfg.glassEffect.toString(),
            "blur" to cfg.blurIntensityDp.toString(),
            "gradient" to cfg.gradientBackground.toString(),
            "border" to cfg.borderEnabled.toString(),
            "shadow" to cfg.shadowElevationDp.toString(),
            "entryAnim" to cfg.entryAnimation.name,
            "btnAnim" to cfg.buttonAnimation.name,
        )
    )

    fun decodeMiniPlayer(raw: String?): MiniPlayerConfig {
        val m = decodeMap(raw)
        if (m.isEmpty()) return MiniPlayerConfig()
        return MiniPlayerConfig(
            preset = enumOrDefault(m["preset"], MiniPlayerPreset.STYLE_B_GLASS),
            layoutMode = enumOrDefault(m["layoutMode"], MiniPlayerLayoutMode.STANDARD),
            heightDp = (m["heightDp"]?.toIntOrNull() ?: 72).coerceIn(54, 118),
            widthFraction = (m["widthFraction"]?.toFloatOrNull() ?: 0.94f).coerceIn(0.80f, 1.0f),
            horizontalPaddingDp = (m["hPad"]?.toIntOrNull() ?: 12).coerceIn(4, 28),
            verticalPaddingDp = (m["vPad"]?.toIntOrNull() ?: 10).coerceIn(4, 20),
            bottomSpacingDp = (m["bSpace"]?.toIntOrNull() ?: 6).coerceIn(0, 20),
            showArtwork = m["showArt"]?.toBooleanStrictOrNull() ?: true,
            artworkSizeDp = (m["artSize"]?.toIntOrNull() ?: 46).coerceIn(32, 72),
            artworkCornerRadiusDp = (m["artRadius"]?.toIntOrNull() ?: 14).coerceIn(0, 36),
            artworkAnimation = enumOrDefault(m["artAnim"], MiniArtworkAnimation.PULSE),
            artworkPosition = enumOrDefault(m["artPos"], MiniArtworkPosition.LEFT),
            showTitle = m["showTitle"]?.toBooleanStrictOrNull() ?: true,
            showArtist = m["showArtist"]?.toBooleanStrictOrNull() ?: true,
            textAlignment = enumOrDefault(m["textAlign"], MiniTextAlignment.LEFT),
            titleFontSizeSp = (m["titleSp"]?.toIntOrNull() ?: 15).coerceIn(12, 20),
            artistFontSizeSp = (m["artistSp"]?.toIntOrNull() ?: 12).coerceIn(10, 16),
            textMaxLines = (m["maxLines"]?.toIntOrNull() ?: 1).coerceIn(1, 2),
            showPlayPause = m["showPlayPause"]?.toBooleanStrictOrNull() ?: true,
            showPrevious = m["showPrev"]?.toBooleanStrictOrNull() ?: false,
            showNext = m["showNext"]?.toBooleanStrictOrNull() ?: true,
            showProgressBar = m["showProgress"]?.toBooleanStrictOrNull() ?: true,
            progressStyle = enumOrDefault(m["progressStyle"], MiniProgressStyle.THICK_GLOW),
            controlIconSizeDp = (m["iconSize"]?.toIntOrNull() ?: 24).coerceIn(18, 32),
            buttonSpacingDp = (m["btnSpacing"]?.toIntOrNull() ?: 4).coerceIn(0, 14),
            backgroundTheme = enumOrDefault(m["bgTheme"], MiniPlayerTheme.AURELIA_PURPLE),
            backgroundAlpha = (m["bgAlpha"]?.toFloatOrNull() ?: 0.80f).coerceIn(0.35f, 0.98f),
            cornerRadiusDp = (m["corner"]?.toIntOrNull() ?: 24).coerceIn(8, 36),
            glassEffect = m["glass"]?.toBooleanStrictOrNull() ?: true,
            blurIntensityDp = (m["blur"]?.toIntOrNull() ?: 12).coerceIn(0, 24),
            gradientBackground = m["gradient"]?.toBooleanStrictOrNull() ?: true,
            borderEnabled = m["border"]?.toBooleanStrictOrNull() ?: true,
            shadowElevationDp = (m["shadow"]?.toIntOrNull() ?: 8).coerceIn(0, 18),
            entryAnimation = enumOrDefault(m["entryAnim"], MiniEntryAnimation.SLIDE),
            buttonAnimation = enumOrDefault(m["btnAnim"], MiniButtonAnimation.SPRING),
        )
    }

    fun encodeNavConfig(cfg: NavConfig): String {
        val clean = cfg.sanitized()
        val itemsStr = clean.items.joinToString(";") { item ->
            listOf(
                item.destination.name,
                item.visible.toString(),
                esc(item.customLabel),
                item.iconVariant.name
            ).joinToString("|")
        }
        return encodeMap(
            listOf(
                "iconStyle" to clean.iconStyle.name,
                "labelMode" to clean.labelMode.name,
                "bgStyle" to clean.backgroundStyle.name,
                "indicatorStyle" to clean.indicatorStyle.name,
                "animStyle" to clean.animationStyle.name,
                "iconSize" to clean.iconSizeDp.toString(),
                "labelSize" to clean.labelSizeSp.toString(),
                "itemSpacing" to clean.itemSpacingDp.toString(),
                "barHeight" to clean.barHeightDp.toString(),
                "cornerRadius" to clean.cornerRadiusDp.toString(),
                "items" to itemsStr,
            )
        )
    }

    fun decodeNavConfig(raw: String?): NavConfig {
        val m = decodeMap(raw)
        if (m.isEmpty()) return NavConfig()
        val items = m["items"].orEmpty()
            .split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { chunk ->
                val p = chunk.split("|")
                if (p.size < 4) null
                else {
                    val dest = runCatching { NavDestination.valueOf(p[0]) }.getOrNull() ?: return@mapNotNull null
                    NavItemConfig(
                        destination = dest,
                        visible = p[1].toBooleanStrictOrNull() ?: true,
                        customLabel = unesc(p[2]),
                        iconVariant = enumOrDefault(p[3], NavIconVariant.DEFAULT),
                    )
                }
            }
        return NavConfig(
            items = if (items.isNotEmpty()) items else NavConfig.defaultItems(),
            iconStyle = enumOrDefault(m["iconStyle"], NavIconStyle.FILLED),
            labelMode = enumOrDefault(m["labelMode"], NavLabelMode.ICON_AND_TEXT),
            backgroundStyle = enumOrDefault(m["bgStyle"], NavBackgroundStyle.LIQUID_GLASS),
            indicatorStyle = enumOrDefault(m["indicatorStyle"], NavIndicatorStyle.CAPSULE),
            animationStyle = enumOrDefault(m["animStyle"], NavAnimationStyle.SPRING),
            iconSizeDp = m["iconSize"]?.toIntOrNull() ?: 22,
            labelSizeSp = m["labelSize"]?.toIntOrNull() ?: 11,
            itemSpacingDp = m["itemSpacing"]?.toIntOrNull() ?: 2,
            barHeightDp = m["barHeight"]?.toIntOrNull() ?: 64,
            cornerRadiusDp = m["cornerRadius"]?.toIntOrNull() ?: 32,
        ).sanitized()
    }

    fun encodePlaylists(playlists: List<UserPlaylist>): String =
        playlists.joinToString(";") { p ->
            listOf(
                esc(p.id),
                esc(p.name),
                p.trackIds.joinToString(","),
                p.createdAtMs.toString()
            ).joinToString("|")
        }

    fun decodePlaylists(raw: String?): List<UserPlaylist> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { chunk ->
                val p = chunk.split("|")
                if (p.size < 4) null
                else {
                    val id = unesc(p[0])
                    val name = unesc(p[1])
                    if (id.isBlank() || name.isBlank()) null
                    else UserPlaylist(
                        id = id,
                        name = name,
                        trackIds = p[2].split(",").mapNotNull { it.toLongOrNull() }.filter { it > 0L },
                        createdAtMs = p[3].toLongOrNull() ?: System.currentTimeMillis()
                    )
                }
            }
    }

    fun encodeIdSet(ids: Set<Long>): String = ids.joinToString(",")

    fun decodeIdSet(raw: String?): Set<Long> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.toLongOrNull() }.filter { it > 0L }.toSet()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
