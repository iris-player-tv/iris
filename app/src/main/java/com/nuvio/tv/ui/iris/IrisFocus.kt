package com.nuvio.tv.ui.iris

import android.view.KeyEvent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.unit.Dp

/** Le Design System : entree 180 ms, sortie 120 ms, courbe (0.2, 0, 0, 1). */
internal val IrisEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal const val IRIS_FOCUS_IN_MS = 180
internal const val IRIS_FOCUS_OUT_MS = 120

/** 0 hors focus, 1 en focus, anime selon le Design System. */
@Composable
internal fun irisFocusProgress(focused: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (focused) 1f else 0f,
    animationSpec = tween(if (focused) IRIS_FOCUS_IN_MS else IRIS_FOCUS_OUT_MS, easing = IrisEasing),
    label = "irisFocus"
)

/**
 * Le halo d'Iris : des anneaux concentriques de plus en plus transparents, dessines DERRIERE
 * l'element. Aucun flou dynamique -- c'est la regle du Design System, et c'est ce flou-la qui
 * faisait tomber la fluidite sur box Android TV. Huit rectangles arrondis ne coutent rien.
 *
 * Modifier.shadow ne convenait pas : c'est une ombre portee, decalee vers le bas et dont la
 * couleur depend de la version d'Android. Ici le halo est regulier sur les quatre cotes.
 *
 * `amount` va de 0 a 1 : c'est l'intensite reglee par l'utilisateur multipliee par la
 * progression de l'animation de focus. A 0 rien n'est dessine.
 */
internal fun Modifier.irisHalo(
    color: Color,
    amount: () -> Float,
    cornerRadius: Dp,
    spread: Dp
): Modifier = drawBehind {
    val a = amount()
    if (a <= 0.01f) return@drawBehind
    val s = spread.toPx()
    val r = cornerRadius.toPx()
    val steps = 8
    for (i in steps downTo 1) {
        val f = i / steps.toFloat()
        val grow = s * f
        val alpha = (a * (1f - f) * (1f - f) * 0.42f + a * 0.012f).coerceIn(0f, 1f)
        drawRoundRect(
            color = color.copy(alpha = alpha),
            topLeft = Offset(-grow, -grow),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(r + grow, r + grow)
        )
    }
}

/**
 * La touche OK de la telecommande : appui court = onClick, appui long = onLongClick.
 *
 * Le clic part au RELACHEMENT, et seulement si l'appui a commence sur cet element : sinon le
 * relachement d'un OK donne sur l'ecran precedent declencherait la carte sous le focus.
 * Se place AVANT focusable() dans la chaine.
 */
internal fun Modifier.irisPress(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
): Modifier = composed {
    var down by remember { mutableStateOf(false) }
    var long by remember { mutableStateOf(false) }
    onKeyEvent { e ->
        val native = e.nativeKeyEvent
        when (native.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Unit
            else -> return@onKeyEvent false
        }
        when (native.action) {
            KeyEvent.ACTION_DOWN -> {
                if (native.repeatCount == 0) {
                    down = true
                    long = false
                } else if (down && !long && onLongClick != null &&
                    native.eventTime - native.downTime >= 450L
                ) {
                    long = true
                    onLongClick()
                }
                true
            }
            KeyEvent.ACTION_UP -> {
                val click = down && !long
                down = false
                long = false
                if (click) onClick()
                true
            }
            else -> false
        }
    }
}

/** Focalisable + OK, dans le bon ordre. */
internal fun Modifier.irisFocusable(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
): Modifier = this.irisPress(onClick, onLongClick).focusable()
