package com.nuvio.tv.ui.iris.voice

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.iris.voice.IrisVoiceCommand
import com.nuvio.tv.core.iris.voice.IrisVoiceMatch
import com.nuvio.tv.core.iris.voice.IrisVoiceParser
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.navigation.Screen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Ce que montre le panneau (maquettes voix-1 a 4). */
sealed interface IrisVoiceState {
    data object Closed : IrisVoiceState
    data class Listening(val words: String = "") : IrisVoiceState
    data class Searching(val phrase: String) : IrisVoiceState
    data class Found(val phrase: String, val target: IrisVoiceTarget) : IrisVoiceState
    /** [sure] faux : aucun nom ne correspond vraiment, ce sont des propositions. */
    data class Several(val phrase: String, val titles: List<IrisVoiceTitle>, val sure: Boolean) : IrisVoiceState
    data class Message(val phrase: String, val kind: Kind, val title: IrisVoiceTitle? = null, val detail: String? = null) : IrisVoiceState

    enum class Kind { NOT_FOUND, SILENCE, CAUGHT_UP, MISSING_EPISODE }
}

/** Ou aller ensuite. [tab] : un onglet de la barre, a ouvrir comme elle le fait. */
data class IrisVoiceGo(val route: String, val tab: Boolean = false)

@HiltViewModel
class IrisVoiceViewModel @Inject constructor(private val resolver: IrisVoiceResolver) : ViewModel() {
    private val _state = MutableStateFlow<IrisVoiceState>(IrisVoiceState.Closed)
    val state: StateFlow<IrisVoiceState> = _state.asStateFlow()
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()
    private val _go = MutableStateFlow<IrisVoiceGo?>(null)
    val go: StateFlow<IrisVoiceGo?> = _go.asStateFlow()
    private var job: Job? = null
    private var command: IrisVoiceCommand? = null

    fun listening() {
        job?.cancel()
        _state.value = IrisVoiceState.Listening()
    }

    fun partial(words: String) {
        if (_state.value is IrisVoiceState.Listening) _state.value = IrisVoiceState.Listening(words)
    }

    fun level(value: Float) {
        _level.value = value
    }

    fun silence() {
        _state.value = IrisVoiceState.Message("", IrisVoiceState.Kind.SILENCE)
    }

    fun heard(phrase: String) {
        val understood = IrisVoiceParser.parse(phrase)
        command = understood
        if (understood == null) {
            _state.value = IrisVoiceState.Message(phrase, IrisVoiceState.Kind.NOT_FOUND)
            return
        }
        answer(phrase) { resolver.answer(understood) }
    }

    /** Le bouton « Trouver l'episode avec l'IA » de la Recherche : la phrase telle quelle, sans deviner la commande. */
    fun scene(phrase: String) {
        val asked = IrisVoiceCommand.Scene(phrase)
        command = asked
        answer(phrase) { resolver.answer(asked) }
    }

    /** Un choix dans « Lequel veux-tu ? ». */
    fun pick(phrase: String, title: IrisVoiceTitle) {
        val asked = command
        if (asked is IrisVoiceCommand.Open) return openDetail(title)
        val episode = (asked as? IrisVoiceCommand.Play)?.episode ?: IrisVoiceCommand.Episode.Unspecified
        answer(phrase) { resolver.target(title, episode) }
    }

    private fun answer(phrase: String, ask: suspend () -> IrisVoiceAnswer) {
        job?.cancel()
        _state.value = IrisVoiceState.Searching(phrase)
        job = viewModelScope.launch {
            val answer = try {
                ask()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("IrisVoice", "recherche en echec", e)
                IrisVoiceAnswer.NotFound(phrase)
            }
            show(phrase, answer)
        }
    }

    private fun show(phrase: String, answer: IrisVoiceAnswer) {
        when (answer) {
            is IrisVoiceAnswer.Found -> _state.value = IrisVoiceState.Found(phrase, answer.target)
            is IrisVoiceAnswer.Several -> _state.value =
                IrisVoiceState.Several(phrase, answer.titles, answer.titles.any { it.score >= IrisVoiceMatch.SURE })
            is IrisVoiceAnswer.CaughtUp -> _state.value =
                IrisVoiceState.Message(phrase, IrisVoiceState.Kind.CAUGHT_UP, answer.title, answer.nextReleased)
            is IrisVoiceAnswer.MissingEpisode -> _state.value =
                IrisVoiceState.Message(phrase, IrisVoiceState.Kind.MISSING_EPISODE, answer.title)
            is IrisVoiceAnswer.NotFound -> _state.value = IrisVoiceState.Message(phrase, IrisVoiceState.Kind.NOT_FOUND)
            is IrisVoiceAnswer.Open -> openDetail(answer.title)
            is IrisVoiceAnswer.Person -> leave(IrisVoiceGo(Screen.CastDetail.createRoute(answer.id, answer.name)))
            is IrisVoiceAnswer.Search -> openSearch(answer.query)
            is IrisVoiceAnswer.Channel -> {
                IrisVoice.pendingChannel.value = answer.id
                leave(IrisVoiceGo(Screen.IrisLive.route, tab = true))
            }
        }
    }

    /** Le film passe par sa fiche (lecture directe d'Arc) ; la serie lance l'episode affiche, comme « Reprendre ». */
    fun play(target: IrisVoiceTarget) {
        val title = target.title
        val videoId = target.videoId
        val route = if (videoId == null) {
            Screen.Detail.createRoute(itemId = title.id, itemType = title.type, addonBaseUrl = title.addonBaseUrl, playOnLoad = true)
        } else {
            Screen.Stream.createRoute(
                videoId = videoId, contentType = title.type, title = title.name,
                poster = title.seen?.poster, backdrop = title.image, logo = target.logo,
                season = target.season, episode = target.episode, episodeName = target.episodeName,
                contentId = title.id, contentName = title.name, runtime = target.minutes,
                returnToDetailOnBack = true
            )
        }
        leave(IrisVoiceGo(route))
    }

    fun openDetail(title: IrisVoiceTitle, season: Int? = null, episode: Int? = null) = leave(
        IrisVoiceGo(Screen.Detail.createRoute(
            itemId = title.id, itemType = title.type, addonBaseUrl = title.addonBaseUrl,
            returnFocusSeason = season, returnFocusEpisode = episode
        ))
    )

    /** La page Recherche avec ce qu'on a compris, sans le verbe. */
    fun openSearch(phrase: String) {
        IrisVoice.pendingSearch.value = when (val c = command) {
            is IrisVoiceCommand.Play -> c.title
            is IrisVoiceCommand.Resume -> c.title
            is IrisVoiceCommand.Open -> c.title
            is IrisVoiceCommand.Channel -> c.name
            else -> phrase
        }
        leave(IrisVoiceGo(Screen.Search.route, tab = true))
    }

    private fun leave(go: IrisVoiceGo) {
        close()
        _go.value = go
    }

    fun gone() {
        _go.value = null
    }

    fun close() {
        job?.cancel()
        _state.value = IrisVoiceState.Closed
    }
}

/** Les minutes deja vues d'un titre commence ; null si la position n'est pas connue. */
internal fun WatchProgress.seenMinutes(): Int? = (position / 60_000L).toInt().takeIf { it > 0 && duration > 60_000L }
