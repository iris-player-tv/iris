package com.nuvio.tv.ui.v2.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.LocalIrisTheme

/**
 * Le logo d'Iris (v2) : le croissant, teinte par la couleur du logo, et le lettrage en blanc
 * casse. Deux couches vectorielles de meme viewport (214 x 100), superposees a taille egale.
 * La hauteur vient du `modifier` ; la largeur suit le rapport du dessin.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun V2Wordmark(modifier: Modifier = Modifier, size: TextUnit = 32.sp) {
    Box(modifier.aspectRatio(IRIS_LOGO_RATIO)) {
        Icon(
            painter = painterResource(R.drawable.iris_crescent_mask),
            contentDescription = stringResource(R.string.cd_nuvio_logo),
            tint = LocalIrisTheme.current.logo,
            modifier = Modifier.matchParentSize()
        )
        Icon(
            painter = painterResource(R.drawable.iris_wordmark_mask),
            contentDescription = null,
            tint = IrisColors.t1,
            modifier = Modifier.matchParentSize()
        )
    }
}

/** Largeur / hauteur du logo v2. */
const val IRIS_LOGO_RATIO = 2.14f
