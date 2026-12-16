package com.nuvio.tv.ui.iris.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.Text
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.LocalIrisTheme
import com.nuvio.tv.ui.iris.irisFocusable
import com.nuvio.tv.ui.iris.s

/** Un onglet : son identifiant (celui d'Arc), son libelle et son point de focus. */
class IrisDetailTab(val id: Any, val label: String, val focusRequester: FocusRequester)

/**
 * Les onglets du bas de fiche (maquette 07) : du texte, l'onglet courant en accent souligne,
 * un filet sous toute la rangee. Le contrat est celui des onglets d'Arc : le focus choisit
 * l'onglet, Haut et Bas suivent les requesters qu'Arc fournit.
 */
@Composable
fun IrisDetailTabs(
    sc: IrisScale,
    tabs: List<IrisDetailTab>,
    activeId: Any,
    canFocus: Boolean,
    upFocusRequester: FocusRequester?,
    contentFocusRequester: FocusRequester?,
    onTabFocused: (Any) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(sc.d(18)), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { tab ->
                IrisDetailTabButton(
                    sc = sc,
                    label = tab.label,
                    selected = tab.id == activeId,
                    canFocus = canFocus,
                    focusRequester = tab.focusRequester,
                    upFocusRequester = upFocusRequester,
                    downFocusRequester = contentFocusRequester,
                    onFocused = { onTabFocused(tab.id) }
                )
            }
        }
        Box(Modifier.fillMaxWidth().padding(end = sc.d(84)).height(sc.d(1)).background(Color.White.copy(alpha = .10f)))
    }
}

@Composable
private fun IrisDetailTabButton(
    sc: IrisScale,
    label: String,
    selected: Boolean,
    canFocus: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    onFocused: () -> Unit
) {
    val theme = LocalIrisTheme.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(sc.d(14))
    val accent = theme.accent
    Box(
        Modifier
            .focusRequester(focusRequester)
            .focusProperties {
                this.canFocus = canFocus
                if (upFocusRequester != null) up = upFocusRequester
                if (downFocusRequester != null) down = downFocusRequester
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .irisFocusable(onFocused)
            .clip(shape)
            .background(
                when {
                    focused -> Color.White.copy(alpha = .10f)
                    selected -> Color.White.copy(alpha = .05f)
                    else -> Color.Transparent
                }
            )
            .then(if (focused) Modifier.border(sc.d(2) * theme.border, theme.focusBorder, shape) else Modifier)
            .drawWithContent {
                drawContent()
                // Le soulignement d'accent de l'onglet courant, pose sur le filet de la rangee.
                if (selected) {
                    val t = sc.d(3).toPx()
                    drawRect(accent, Offset(0f, size.height - t), Size(size.width, t))
                }
            }
            .padding(horizontal = sc.d(24), vertical = sc.d(12))
    ) {
        Text(
            label,
            color = when {
                selected -> accent
                focused -> IrisColors.t1
                else -> IrisColors.t2
            },
            fontFamily = IrisFont,
            fontSize = sc.s(26),
            fontWeight = if (selected || focused) FontWeight.Medium else FontWeight.Normal,
            letterSpacing = sc.s(0),
            maxLines = 1
        )
    }
}
