package com.nuvio.tv.ui.iris

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Les couleurs fixes du Design System d'Iris (tokens.json). Elles ne dependent d'aucun
 * reglage : ce sont les noirs, les gris et les etats, identiques pour tous les themes.
 */
object IrisColors {
    val bg = Color(0xFF000000)
    val bgSoft = Color(0xFF080808)
    val card = Color(0xFF141414)
    val panel = Color(0xFF101010)
    val border = Color(0xFF2D2D2D)
    val cardBorder = Color(0xFF353535)
    val t1 = Color(0xFFF5F5F5)
    val t2 = Color(0xFFB8B8B8)
    val t3 = Color(0xFF858585)
    val onAccent = Color(0xFF100D08)
    val success = Color(0xFF80D6A0)
    val warning = Color(0xFFF5B75B)
    val danger = Color(0xFFF06B6B)
    val info = Color(0xFF75BFFF)

    /** Les teintes des icones de « Ton espace », relevees sur la maquette. Fixes, hors accent. */
    val spaceOrange = Color(0xFFFF9B2C)
    val spaceCyan = Color(0xFF78DAFF)
    val spaceViolet = Color(0xFFBE9EF2)
    val spaceYellow = Color(0xFFFCC83A)
}

/**
 * Ce qui VARIE d'un profil a l'autre : l'accent, la couleur du logo, l'intensite du halo et
 * l'epaisseur des bordures de focus (1 = celles du Design System).
 *
 * L'accent est celui du theme de l'application (NuvioTheme.colors.Secondary) : le selecteur
 * de theme existant le change deja, on ne double pas le reglage. Le logo suit l'accent, ou
 * porte sa propre couleur si l'utilisateur les a detaches. Le halo va de 0 a 1.
 *
 * Les teintes claire et foncee sont DERIVEES de l'accent. Pour l'or du Design System, on
 * rend les valeurs exactes de la maquette plutot qu'une approximation.
 */
@Immutable
data class IrisTheme(
    val accent: Color = Gold,
    val logo: Color = Gold,
    val halo: Float = 0.35f,
    val border: Float = 1f,
    /** La taille choisie dans l'apparence d'Iris, 1 = la maquette. */
    val scale: Float = 1f
) {
    val accentLight: Color = if (accent == Gold) Color(0xFFFFE4AC) else lerp(accent, Color.White, 0.5f)
    val accentDark: Color = if (accent == Gold) Color(0xFFE79A32) else lerp(accent, Color.Black, 0.22f)
    val focusBorder: Color = if (accent == Gold) Color(0xFFFFE0A0) else lerp(accent, Color.White, 0.45f)

    companion object {
        val Gold = Color(0xFFFFC36B)

        /** Les six accents du Design System, pour les reglages. */
        val presets: List<Pair<String, Long>> = listOf(
            "Or" to 0xFFFFC36B,
            "Bleu glacier" to 0xFF67BBFF,
            "Violet" to 0xFFB18AFF,
            "Rouge" to 0xFFF05D65,
            "Émeraude" to 0xFF45C99B,
            "Blanc" to 0xFFEEEEEE
        )

        /** Les cinq couleurs d'Arc reservees a ses soutiens, ouvertes dans Iris (16/12). */
        val arcPresets: List<Pair<String, Long>> = listOf(
            "Doré" to 0xFFE8A91C,
            "Jade" to 0xFF22D37C,
            "Or rose" to 0xFFEC70A9,
            "Arctique" to 0xFF3185F5,
            "Graphite" to 0xFFAAB2BE
        )

        fun of(accent: Color, logoArgb: Long?, haloPercent: Int, borderPercent: Int = 100, scalePercent: Int = 100): IrisTheme {
            // Un theme sans accent exploitable (transparent, noir) retombe sur l'or.
            val a = if (accent.alpha < 0.5f || accent.luminanceApprox() < 0.08f) Gold else accent.copy(alpha = 1f)
            return IrisTheme(
                accent = a,
                logo = logoArgb?.let { Color(it.toInt()) } ?: a,
                halo = haloPercent.coerceIn(0, 100) / 100f,
                border = borderPercent.coerceIn(50, 200) / 100f,
                scale = scalePercent.coerceIn(70, 110) / 100f
            )
        }

        private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    }
}

val LocalIrisTheme = staticCompositionLocalOf { IrisTheme() }
