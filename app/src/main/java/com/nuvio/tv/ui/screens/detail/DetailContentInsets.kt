package com.nuvio.tv.ui.screens.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nuvio.tv.ui.theme.NuvioTheme
import com.nuvio.tv.ui.v2.appearance.LocalV2Appearance

internal val detailStartInset: Dp
    @Composable get() = when {
        // Iris : les rangees s'alignent sur le bloc de titre (x = 84 sur la maquette 02).
        IRIS_DETAIL_ENABLED -> com.nuvio.tv.ui.iris.rememberIrisScale().d(84)
        LocalV2Appearance.current != null -> 24.dp
        else -> NuvioTheme.spacing.xxxl
    }
