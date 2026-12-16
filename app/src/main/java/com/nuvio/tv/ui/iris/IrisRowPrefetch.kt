@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.nuvio.tv.ui.iris

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListPrefetchScope
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.layout.LazyLayoutPrefetchState
import androidx.compose.foundation.lazy.layout.NestedPrefetchScope

/**
 * Repris d'Arc (ModernHomeContent) : dans une colonne de rangees, celles d'un ecran au-dessus et
 * d'un ecran en dessous sont construites pendant les images libres. Sans ca, monter ou descendre
 * construisait la rangee d'arrivee sur l'appui meme, d'ou l'accroc en vertical.
 */
internal val IRIS_ROWS_CACHE_WINDOW = LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 1f)

/** Les cartes visibles d'un coup dans une rangee de [width] unites, cartes de [card] unites espacees de [gap]. */
internal fun irisVisibleCards(width: Int, card: Int, gap: Int): Int {
    val step = card + gap
    if (width <= 0 || step <= 0) return 2
    return ((width + step - 1) / step).coerceIn(2, 12)
}

/**
 * Le prechargement d'une rangee : la carte suivante dans le sens du defilement, comme celui de
 * Compose, et surtout TOUTES les cartes visibles quand la rangee est preparee d'avance (Compose
 * n'en prepare que 2). Meme principe que RowTravelPrefetchStrategy d'Arc.
 */
internal class IrisRowPrefetch(var cards: Int) : LazyListPrefetchStrategy {
    private var handle: LazyLayoutPrefetchState.PrefetchHandle? = null
    private var handleIndex = -1

    override fun LazyListPrefetchScope.onScroll(delta: Float, layoutInfo: LazyListLayoutInfo) {
        val visible = layoutInfo.visibleItemsInfo
        if (delta == 0f || visible.isEmpty()) return
        val next = if (delta < 0f) visible.last().index + 1 else visible.first().index - 1
        if (next !in 0 until layoutInfo.totalItemsCount || next == handleIndex) return
        handle?.cancel()
        handle = schedulePrefetch(next)
        handleIndex = next
    }

    override fun LazyListPrefetchScope.onVisibleItemsUpdated(layoutInfo: LazyListLayoutInfo) {
        if (handleIndex >= 0 && layoutInfo.visibleItemsInfo.any { it.index == handleIndex }) {
            handle = null
            handleIndex = -1
        }
    }

    override fun NestedPrefetchScope.onNestedPrefetch(firstVisibleItemIndex: Int) {
        repeat(cards) { schedulePrecomposition(firstVisibleItemIndex + it) }
    }
}
