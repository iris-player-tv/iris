package com.nuvio.tv.ui.iris.live

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Le zapping : CH+ / CH- (ou Page haut / bas) pendant qu'une chaine du Live joue passe a la chaine
 * voisine, dans l'ordre du guide (la TNT par numero, puis les themes).
 *
 * Le Live tient la liste et sait demander un flux ; la navigation sait relancer le lecteur. Ce
 * module ne fait que relier les deux, sans toucher au lecteur d'Arc : les touches sont prises
 * au-dessus de lui, avant qu'il ne les voie. Hors d'une chaine du Live (film, serie, match), ou si
 * le Live n'est plus dans la pile, les touches gardent leur role d'Arc.
 *
 * Plusieurs appuis rapides s'enchainent : le bandeau suit chaque appui, et le flux n'est demande
 * qu'une fois la main levee ([SETTLE_MS]).
 */
internal object IrisZap {
    /** La chaine visee et son etat, pour le bandeau ; null = rien a afficher. */
    data class Banner(val channel: IrisChannel, val failed: Boolean = false)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settleJob: Job? = null
    private var hideJob: Job? = null

    @Volatile private var channels: List<IrisChannel> = emptyList()
    private var resolver: ((IrisChannel, (IrisLivePlay) -> Unit) -> Unit)? = null
    private var owner: Any? = null
    private var launcher: ((IrisLivePlay.Ready) -> Unit)? = null
    /** La chaine ou l'on va : les appuis suivants partent d'elle, pas de celle qui joue encore. */
    private var targetId: String? = null

    private val _banner = MutableStateFlow<Banner?>(null)
    val banner: StateFlow<Banner?> = _banner.asStateFlow()

    /** Le Live s'inscrit : sa liste rangee et sa facon de demander un flux. */
    fun attach(owner: Any, resolve: (IrisChannel, (IrisLivePlay) -> Unit) -> Unit) {
        this.owner = owner
        resolver = resolve
    }

    fun detach(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        resolver = null
        channels = emptyList()
    }

    fun update(list: List<IrisChannel>) {
        channels = list
    }

    private var launcherOwner: Any? = null

    /**
     * Chaque lecteur ouvert s'inscrit : comment le remplacer par un autre flux. Au zapping, l'ancien
     * lecteur se ferme APRES l'ouverture du nouveau : il ne defait que sa propre inscription.
     */
    fun setLauncher(owner: Any, launch: (IrisLivePlay.Ready) -> Unit) {
        launcherOwner = owner
        launcher = launch
    }

    fun release(owner: Any) {
        if (launcherOwner !== owner) return
        launcherOwner = null
        launcher = null
        reset()
    }

    private fun isZapKey(keyCode: Int) = keyCode == KeyEvent.KEYCODE_CHANNEL_UP ||
        keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN || keyCode == KeyEvent.KEYCODE_PAGE_UP ||
        keyCode == KeyEvent.KEYCODE_PAGE_DOWN

    /**
     * Une touche du lecteur. Vrai = c'est un zapping, la touche (appui, repetitions, relache)
     * n'ira pas au lecteur. [playingId] = l'identifiant du contenu qui joue.
     */
    fun onKey(event: KeyEvent, playingId: String?): Boolean {
        if (!isZapKey(event.keyCode)) return false
        val list = channels
        if (resolver == null || launcher == null || list.isEmpty()) return false
        val fromId = targetId ?: playingId
        val from = list.indexOfFirst { it.item.id == fromId }
        if (from < 0) return false
        if (event.action != KeyEvent.ACTION_DOWN) return true
        val up = event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP || event.keyCode == KeyEvent.KEYCODE_PAGE_UP
        val next = list[Math.floorMod(from + if (up) 1 else -1, list.size)]
        targetId = next.item.id
        _banner.value = Banner(next)
        hideJob?.cancel()
        settleJob?.cancel()
        settleJob = scope.launch {
            delay(SETTLE_MS)
            if (next.item.id == playingId) return@launch done()
            val resolve = resolver ?: return@launch done()
            resolve(next) onResult@{ result ->
                if (targetId != next.item.id) return@onResult
                when (result) {
                    is IrisLivePlay.Ready -> {
                        launcher?.invoke(result)
                        done()
                    }
                    is IrisLivePlay.Failed -> {
                        // On reste sur la chaine qui joue ; le prochain appui part de celle-ci.
                        _banner.value = Banner(next, failed = true)
                        hideJob = scope.launch { delay(FAILED_SHOWN_MS); _banner.value = null }
                    }
                }
            }
        }
        return true
    }

    private fun done() {
        targetId = null
        hideJob = scope.launch { delay(SHOWN_MS); _banner.value = null }
    }

    /** Le lecteur quitte : plus de bandeau ni de zapping en attente. */
    private fun reset() {
        settleJob?.cancel()
        hideJob?.cancel()
        targetId = null
        _banner.value = null
    }

    private const val SETTLE_MS = 700L
    private const val SHOWN_MS = 2_500L
    private const val FAILED_SHOWN_MS = 3_000L
}

/** Le bandeau du zapping, en haut a gauche du lecteur : numero, logo, nom, emission. */
@Composable
internal fun IrisZapBanner() {
    val banner by IrisZap.banner.collectAsState()
    val current = banner ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
        Row(
            Modifier.align(Alignment.TopStart)
                .padding(start = sc.d(68), top = sc.d(56))
                .clip(RoundedCornerShape(sc.d(16)))
                .background(IrisColors.card)
                .border(sc.d(1), IrisColors.border, RoundedCornerShape(sc.d(16)))
                .padding(horizontal = sc.d(28), vertical = sc.d(18)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val channel = current.channel
            channel.number?.let {
                Text(
                    it.toString(), color = IrisColors.t1, fontFamily = IrisFont,
                    fontSize = sc.s(34), letterSpacing = sc.s(0), maxLines = 1
                )
                Spacer(Modifier.width(sc.d(20)))
            }
            Box(Modifier.size(sc.d(72), sc.d(48)), contentAlignment = Alignment.Center) {
                ChannelLogo(sc, channel, Modifier.fillMaxSize(), fallbackSize = sc.s(18))
            }
            Spacer(Modifier.width(sc.d(20)))
            Text(
                if (current.failed) stringResource(R.string.iris_live_play_failed, channel.name) else channel.name,
                color = if (current.failed) IrisColors.t2 else IrisColors.t1, fontFamily = IrisFont,
                fontSize = sc.s(26), letterSpacing = sc.s(0), maxLines = 1
            )
        }
    }
}
