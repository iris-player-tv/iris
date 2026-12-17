package com.nuvio.tv.ui.iris

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * L'echelle d'Iris : un facteur unique, tire de la largeur reellement disponible et du
 * referentiel 1920 x 1080 du prototype.
 *
 * POURQUOI. La premiere reproduction posait des dp absolus, calcules en supposant une
 * television en densite 320, soit deux pixels par dp. L'emulateur a rendu a 240 : tout est
 * sorti un tiers trop petit, positions ET tailles. Une maquette en pixels ne se convertit
 * donc pas une fois pour toutes -- elle se MESURE sur l'ecran du moment.
 *
 * Le facteur s'applique a TOUT, sans exception : largeurs, hauteurs, marges, espacements,
 * rayons, epaisseurs de trait, icones et typographie. Un seul chiffre a corriger si le
 * referentiel change, et la page reste juste sur n'importe quelle densite.
 *
 * Les tailles de texte passent par Dp.toSp(), qui divise par l'echelle de police du systeme :
 * le texte sort alors exactement a la taille voulue, comme dans le prototype.
 */
@Immutable
class IrisScale(
    /** Largeur disponible, en dp. */
    val widthDp: Float,
    /** Hauteur disponible, en dp. */
    val heightDp: Float,
    /**
     * Le choix de l'utilisateur, 1 = la maquette. Il vient du reglage d'Arc « Echelle de
     * l'interface » : sans lui, ce reglage n'avait aucun effet sur Iris, puisque la mesure
     * de la fenetre annulait le changement de densite.
     */
    val user: Float = 1f
) {
    /** Combien de dp vaut un pixel du prototype. */
    val k: Float = widthDp / REFERENCE_WIDTH * user

    /**
     * La largeur de l'ecran en pixels du prototype : 1920 a l'echelle 1, davantage quand
     * l'interface est reduite. Tout ce qui est cale sur le bord DROIT se place par rapport a
     * elle, pas par rapport a 1920.
     */
    val w: Float = widthDp / k

    /** Un nombre de pixels du prototype, en dp. */
    fun d(px: Number): Dp = (px.toFloat() * k).dp

    companion object {
        const val REFERENCE_WIDTH = 1920f
        const val REFERENCE_HEIGHT = 1080f
    }
}

/** Un nombre de pixels du prototype, en taille de texte. */
@Composable
@ReadOnlyComposable
fun IrisScale.s(px: Number): TextUnit = with(LocalDensity.current) { d(px).toSp() }

/**
 * L'echelle, mesuree sur la fenetre reelle.
 *
 * On passe par les pixels de la fenetre divises par la densite, et NON par
 * Configuration.screenWidthDp : Arc applique un facteur d'echelle d'interface que la
 * Configuration ignore, ce qui gonflerait les dp. C'est la meme regle que celle que le
 * fichier des rangees applique deja pour son budget de hauteur.
 */
@Composable
fun rememberIrisScale(): IrisScale {
    val metrics = androidx.compose.ui.platform.LocalContext.current.resources.displayMetrics
    val density = LocalDensity.current.density
    return rememberIrisScale(metrics.widthPixels / density, metrics.heightPixels / density)
}

/** L'echelle pour une zone mesuree (BoxWithConstraints), reglage de l'utilisateur compris. */
@Composable
fun rememberIrisScale(widthDp: Float, heightDp: Float): IrisScale {
    val user = irisUserScale()
    return androidx.compose.runtime.remember(widthDp, heightDp, user) { IrisScale(widthDp, heightDp, user) }
}

/**
 * La part UTILISATEUR de l'echelle : la taille choisie dans l'apparence d'Iris, multipliee par
 * celle d'Arc. En automatique, Arc multiplie un calage sur l'ecran par l'« ajustement fin » :
 * Iris se cale deja sur l'ecran, elle ne garde que l'ajustement. En manuel, le pourcentage.
 *
 * L'ajustement fin est lu DANS LE REGLAGE, pas dans le pourcentage final d'Arc : celui-ci est
 * borne a 72 %, et une box 1080p en densite 320 se cale deja a 75 %. -10 n'y donnait que -4 %
 * (75 x 0,9 = 67,5, remonte a 72) -- d'ou « j'ai beau mettre -10, c'est toujours gros ».
 */
@Composable
@ReadOnlyComposable
private fun irisUserScale(): Float {
    val decision = com.nuvio.tv.ui.v2.appearance.LocalUiScaleDecision.current
    val device = com.nuvio.tv.ui.v2.appearance.LocalDeviceUiPreferences.current
    val arc = when {
        decision.reason.startsWith("Logical canvas") ->
            1f + device.autoScaleFineTunePercent.coerceIn(-10, 10) / 100f
        else -> {
            val calibration = decision.calibrationPercent.takeIf { it > 0 } ?: 100
            decision.percent.toFloat() / calibration
        }
    }
    return (arc * LocalIrisTheme.current.scale).coerceIn(0.6f, 1.2f)
}

/**
 * La densite des ecrans d'Arc (reglages, dialogues, sources...), alignee sur celle d'Iris.
 *
 * POURQUOI. Trois reglages de taille cohabitaient et ne disaient pas la meme chose :
 *  - en MANUEL, Arc lit son pourcentage par rapport a « Nuvio d'origine » : sur une box 1080p
 *    en densite 320, l'automatique cale a 75 %, donc choisir 90 % GROSSISSAIT les ecrans d'Arc
 *    pendant qu'Iris, qui lit 90 % comme « 90 % de la taille calee », les reduisait ;
 *  - en AUTOMATIQUE, Arc borne a 72 % : l'ajustement fin -10 n'y donnait que -4 %, alors qu'Iris
 *    descendait bien de 10 % ;
 *  - la « Taille » de l'apparence Iris ne touchait que les ecrans d'Iris.
 * Ici, un seul sens pour tout le monde : (taille calee sur l'ecran) x (souhait) x (taille Iris).
 * La decision d'Arc reste intacte pour le reste (affiches, diagnostics) ; seule la densite change.
 */
fun irisArcDensityPercent(
    canvas: com.nuvio.tv.ui.v2.diagnostics.UiCanvasSnapshot,
    device: com.nuvio.tv.domain.model.DeviceUiPreferences,
    decision: com.nuvio.tv.ui.v2.scale.UiScaleDecision,
    irisScalePercent: Int
): Int {
    val manual = device.uiScaleMode == com.nuvio.tv.domain.model.UiScaleMode.MANUAL
    val calibration = if (manual) {
        com.nuvio.tv.ui.v2.scale.UiScaleResolver().resolve(
            canvas,
            device.copy(uiScaleMode = com.nuvio.tv.domain.model.UiScaleMode.AUTOMATIC, autoScaleFineTunePercent = 0)
        ).calibrationPercent
    } else {
        decision.calibrationPercent.takeIf { it > 0 } ?: decision.percent
    }
    val wish = if (manual) decision.percent / 100f
    else 1f + device.autoScaleFineTunePercent.coerceIn(-10, 10) / 100f
    val iris = irisScalePercent.coerceIn(70, 110) / 100f
    return (calibration * wish * iris).roundToInt().coerceIn(50, 130)
}
