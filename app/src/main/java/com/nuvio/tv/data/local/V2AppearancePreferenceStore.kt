package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.core.DataStore
import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import com.nuvio.tv.domain.model.GlassPreset
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nuvio.tv.domain.model.AccentMode
import com.nuvio.tv.domain.model.FocusStyle
import com.nuvio.tv.domain.model.GlassTintMode
import com.nuvio.tv.domain.model.NavigationStyle
import com.nuvio.tv.domain.model.PlayerChromeStyle
import com.nuvio.tv.domain.model.SettingsBackground
import com.nuvio.tv.domain.model.SettingsPresentation
import com.nuvio.tv.domain.model.V2AppearancePreferences
import com.nuvio.tv.domain.model.VisualStyle
import java.io.IOException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

// Device-level appearance also acts as the pre-profile snapshot. No hardware values go here.
private val Context.v2AppearanceDataStore by preferencesDataStore(
    name = "appearance_v2",
    corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { androidx.datastore.preferences.core.emptyPreferences() }
)

object V2AppearancePreferenceStore {
    private val style = stringPreferencesKey("visual_style")
    private val navigation = stringPreferencesKey("navigation_style")
    private val focus = stringPreferencesKey("focus_style")
    private val accent = stringPreferencesKey("accent_mode")
    private val tint = stringPreferencesKey("glass_tint_mode")
    private val background = stringPreferencesKey("settings_background")
    private val settings = stringPreferencesKey("settings_presentation")
    private val player = stringPreferencesKey("player_chrome_style")
    private val intro = booleanPreferencesKey("intro_animation_enabled")
    private val introSound = booleanPreferencesKey("intro_sound_enabled")
    private val pickerPosters = booleanPreferencesKey("profile_picker_posters")
    private val obsidianTexture = booleanPreferencesKey("obsidian_texture")
    private val obsidianEdge = booleanPreferencesKey("obsidian_edge")
    private val cutEdges = booleanPreferencesKey("cut_edges")
    private val originalObsidian = booleanPreferencesKey("original_obsidian")

    private val glassPreset = stringPreferencesKey("glass_preset")
    private val transparency = intPreferencesKey("glass_transparency_percent")
    private val blurStrength = intPreferencesKey("glass_blur_strength_percent")
    private val irisLogoColor = androidx.datastore.preferences.core.longPreferencesKey("iris_logo_color")
    private val irisHalo = intPreferencesKey("iris_halo_percent")
    private val irisBorder = intPreferencesKey("iris_border_percent")
    private val irisScale = intPreferencesKey("iris_scale_percent")

    internal fun decode(p: androidx.datastore.preferences.core.Preferences): V2AppearancePreferences {
        // Iris : CLEAR = transparence 85, flou 0. Le flou du verre est ce qui faisait tomber
        // la fluidite sur box Android TV (jank 2,69 % -> 1,19 % une fois coupe) ; la transparence,
        // elle, ne coute presque rien. Chaque `p[...] ?: ...` ci-dessous n'est qu'un repli :
        // une valeur deja enregistree par l'utilisateur gagne toujours.
        val preset = GlassPreset.entries.firstOrNull { it.name == p[glassPreset] } ?: GlassPreset.CLEAR
        return V2AppearancePreferences(
            visualStyle = VisualStyle.entries.firstOrNull { it.name == p[style] } ?: VisualStyle.PURE_BLACK,
            navigationStyle = NavigationStyle.entries.firstOrNull { it.name == p[navigation] } ?: NavigationStyle.TOP_NAVIGATION,
            focusStyle = FocusStyle.entries.firstOrNull { it.name == p[focus] } ?: FocusStyle.CINEMATIC_FOCUS,
            accentMode = AccentMode.entries.firstOrNull { it.name == p[accent] } ?: AccentMode.FIXED_THEME,
            glassTintMode = GlassTintMode.entries.firstOrNull { it.name == p[tint] } ?: GlassTintMode.ACCENT,
            settingsBackground = SettingsBackground.entries.firstOrNull { it.name == p[background] } ?: SettingsBackground.POSTERS,
            settingsPresentation = SettingsPresentation.entries.firstOrNull { it.name == p[settings] } ?: SettingsPresentation.GLASS,
            playerChromeStyle = PlayerChromeStyle.entries.firstOrNull { it.name == p[player] } ?: PlayerChromeStyle.INVISIBLE,
            introAnimationEnabled = p[intro] ?: true,
            introSoundEnabled = p[introSound] ?: true,
            glassPreset = preset,
            glassTransparencyPercent = (p[transparency] ?: preset.transparencyPercent).coerceIn(0, 100),
            glassBlurStrengthPercent = (p[blurStrength] ?: preset.blurStrengthPercent).coerceIn(0, 100),
            profilePickerPosters = p[pickerPosters] ?: true,
            obsidianTexture = p[obsidianTexture] ?: true,
            obsidianEdge = p[obsidianEdge] ?: true,
            cutEdges = p[cutEdges],
            originalObsidian = p[originalObsidian] ?: false,
            irisLogoColor = p[irisLogoColor],
            irisHaloPercent = (p[irisHalo] ?: 35).coerceIn(0, 100),
            irisBorderPercent = (p[irisBorder] ?: 100).coerceIn(50, 200),
            irisScalePercent = (p[irisScale] ?: 100).coerceIn(70, 110)
        )
    }

    fun flow(context: Context) = context.v2AppearanceDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::decode)

    suspend fun update(context: Context, transform: (V2AppearancePreferences) -> V2AppearancePreferences) {
        context.v2AppearanceDataStore.edit { p ->
            encode(p, transform(decode(p)))
        }
    }

    internal fun encode(p: MutablePreferences, next: V2AppearancePreferences) {
        p[style] = next.visualStyle.name
        p[navigation] = next.navigationStyle.name
        p[focus] = next.focusStyle.name
        p[accent] = next.accentMode.name
        p[tint] = next.glassTintMode.name
        p[settings] = next.settingsPresentation.name
        p[background] = next.settingsBackground.name
        p[player] = next.playerChromeStyle.name
        p[intro] = next.introAnimationEnabled
        p[introSound] = next.introSoundEnabled
        p[glassPreset] = next.glassPreset.name
        p[transparency] = next.glassTransparencyPercent.coerceIn(0, 100)
        p[blurStrength] = next.glassBlurStrengthPercent.coerceIn(0, 100)
        p[pickerPosters] = next.profilePickerPosters
        p[obsidianTexture] = next.obsidianTexture
        p[obsidianEdge] = next.obsidianEdge
        next.cutEdges?.let { p[cutEdges] = it } ?: p.remove(cutEdges)
        p[originalObsidian] = next.originalObsidian
        next.irisLogoColor?.let { p[irisLogoColor] = it } ?: p.remove(irisLogoColor)
        p[irisHalo] = next.irisHaloPercent.coerceIn(0, 100)
        p[irisBorder] = next.irisBorderPercent.coerceIn(50, 200)
        p[irisScale] = next.irisScalePercent.coerceIn(70, 110)
    }
}

internal fun Context.backupAppearanceStore(): DataStore<Preferences> = v2AppearanceDataStore
