package com.nuvio.tv.ui.iris.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisFont
import com.nuvio.tv.ui.iris.rememberIrisScale
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.screens.player.PlayerViewModel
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
 * Le direct qui se relance tout seul. Les liens de TvVoo sont signes pour 30 a 60 minutes (sa page
 * de configuration le dit : « reload the channel if it stops ») ; ceux de Sports Streams peuvent
 * aussi tomber. Quand le lecteur d'une chaine ou d'un match du Live s'arrete en erreur, arrive en
 * fin de flux, ou reste bloque en chargement apres avoir joue, on redemande un lien NEUF a la meme
 * source (premier bon lien, variantes comprises) et on remplace le lecteur, comme au zapping.
 *
 * Rien n'est touche dans le lecteur d'Arc : on lit son etat, et on le remplace par la navigation
 * deja utilisee par IrisZap. Au plus [MAX_TRIES] relances en [WINDOW_MS] : au-dela, la source est
 * vraiment coupee et on laisse le message d'erreur d'Arc.
 */
internal object IrisLiveReconnect {
    enum class Notice { RECONNECTING, FAILED }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var owner: Any? = null
    private var find: ((String) -> MetaPreview?)? = null
    private var play: ((MetaPreview, (IrisLivePlay) -> Unit) -> Unit)? = null
    private val tries = ArrayDeque<Long>()
    private var busy = false
    private var hideJob: Job? = null

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    /** Le Live s'inscrit : retrouver une carte par son identifiant, et en demander le flux. */
    fun attach(owner: Any, find: (String) -> MetaPreview?, play: (MetaPreview, (IrisLivePlay) -> Unit) -> Unit) {
        this.owner = owner
        this.find = find
        this.play = play
    }

    fun detach(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        find = null
        play = null
    }

    /** Vrai si ce contenu vient du Live (chaine ou match) et peut etre relance. */
    fun knows(contentId: String?): Boolean = contentId != null && find?.invoke(contentId) != null

    fun reconnect(contentId: String, launch: (IrisLivePlay.Ready) -> Unit) {
        if (busy) return
        val item = find?.invoke(contentId) ?: return
        val request = play ?: return
        val now = System.currentTimeMillis()
        while (tries.isNotEmpty() && now - tries.first() > WINDOW_MS) tries.removeFirst()
        if (tries.size >= MAX_TRIES) return show(Notice.FAILED)
        tries.addLast(now)
        busy = true
        hideJob?.cancel()
        _notice.value = Notice.RECONNECTING
        request(item) { result ->
            busy = false
            when (result) {
                is IrisLivePlay.Ready -> {
                    launch(result)
                    hideJob = scope.launch { delay(SHOWN_MS); _notice.value = null }
                }
                is IrisLivePlay.Failed -> show(Notice.FAILED)
            }
        }
    }

    private fun show(notice: Notice) {
        hideJob?.cancel()
        _notice.value = notice
        hideJob = scope.launch { delay(FAILED_SHOWN_MS); _notice.value = null }
    }

    private const val MAX_TRIES = 3
    private const val WINDOW_MS = 3 * 60_000L
    private const val SHOWN_MS = 2_500L
    private const val FAILED_SHOWN_MS = 5_000L
}

/**
 * Pose dans la route du lecteur : surveille l'etat du lecteur d'Arc quand il joue un direct du Live,
 * et affiche « Reconnexion… ». Sans effet pour un film, une serie, ou un direct hors du Live.
 */
@Composable
internal fun IrisLiveWatchdog(contentId: String?, launch: (IrisLivePlay.Ready) -> Unit) {
    if (contentId != null && IrisLiveReconnect.knows(contentId)) {
        val viewModel: PlayerViewModel = hiltViewModel()
        val state by viewModel.uiState.collectAsState()
        var started by remember { mutableStateOf(false) }
        LaunchedEffect(state.isPlaying) { if (state.isPlaying) started = true }
        val broken = state.error != null || state.errorCard != null || state.playbackEnded
        // Bloque en chargement apres avoir joue : le jeton a expire sans erreur franche.
        val stalled = started && state.isBuffering && !broken
        LaunchedEffect(broken) {
            if (broken) IrisLiveReconnect.reconnect(contentId, launch)
        }
        LaunchedEffect(stalled) {
            if (stalled) {
                delay(STALL_MS)
                IrisLiveReconnect.reconnect(contentId, launch)
            }
        }
    }
    val notice by IrisLiveReconnect.notice.collectAsState()
    val current = notice ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sc = rememberIrisScale(maxWidth.value, maxHeight.value)
        Box(
            Modifier.align(Alignment.TopCenter)
                .padding(top = sc.d(56))
                .clip(RoundedCornerShape(sc.d(16)))
                .background(IrisColors.card)
                .border(sc.d(1), IrisColors.border, RoundedCornerShape(sc.d(16)))
                .padding(horizontal = sc.d(28), vertical = sc.d(16))
        ) {
            Text(
                stringResource(
                    if (current == IrisLiveReconnect.Notice.RECONNECTING) R.string.iris_live_reconnecting
                    else R.string.iris_live_reconnect_failed
                ),
                color = IrisColors.t1, fontFamily = IrisFont, fontSize = sc.s(22), letterSpacing = sc.s(0), maxLines = 1
            )
        }
    }
}

private const val STALL_MS = 20_000L
