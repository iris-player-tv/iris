package com.nuvio.tv.ui.iris.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Locale

/**
 * L'oreille : la reconnaissance vocale de la box, sans sa fenetre. Deux services possibles (celui
 * choisi par le systeme, puis celui de la recherche Google TV) ; si aucun n'ecoute, l'appelant
 * ouvre la fenetre de Google, celle de la page Recherche.
 */
internal class IrisVoiceEar(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onLevel: (Float) -> Unit,
    private val onHeard: (String) -> Unit,
    private val onSilence: () -> Unit,
    private val onUnavailable: () -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var partial = ""
    /** Chaque ecoute a son numero : les rappels d'une ecoute abandonnee sont ignores. */
    private var turn = 0

    fun start() {
        stop()
        tryService(firstWorking)
    }

    fun stop() {
        turn++
        recognizer?.let { old -> runCatching { old.cancel() }; runCatching { old.destroy() } }
        recognizer = null
        partial = ""
        onLevel(0f)
    }

    private fun tryService(index: Int) {
        val services = listOf(null, GOOGLE_TV)
        if (index >= services.size) {
            firstWorking = 0
            return onUnavailable()
        }
        val mine = ++turn
        val service = services[index]
        val started = runCatching {
            val made = if (service == null) SpeechRecognizer.createSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context, service)
            recognizer = made
            made.setRecognitionListener(Listener(mine, index))
            made.startListening(intent())
        }
        if (started.isFailure) next(mine, index)
    }

    private fun next(mine: Int, index: Int) {
        if (mine != turn) return
        recognizer?.let { old -> runCatching { old.destroy() } }
        recognizer = null
        tryService(index + 1)
    }

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, PAUSE_MS)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, PAUSE_MS)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)

    private inner class Listener(private val mine: Int, private val index: Int) : RecognitionListener {
        private val current get() = mine == turn

        override fun onReadyForSpeech(params: Bundle?) {
            if (current) firstWorking = index
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onRmsChanged(rmsdB: Float) {
            // -2 (silence) a 10 (voix forte), comme la recherche d'Arc.
            if (current) onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val words = words(partialResults) ?: return
            if (!current) return
            partial = words
            onPartial(words)
        }

        override fun onResults(results: Bundle?) {
            if (!current) return
            finish(words(results) ?: partial)
        }

        override fun onError(error: Int) {
            if (!current) return
            Log.i(TAG, "erreur $error, service $index")
            when {
                partial.isNotBlank() -> finish(partial)
                error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> finish("")
                else -> next(mine, index)
            }
        }

        private fun finish(words: String) {
            stop()
            if (words.isBlank()) onSilence() else onHeard(words.trim())
        }

        private fun words(bundle: Bundle?) =
            bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
    }

    companion object {
        private const val TAG = "IrisVoice"
        private const val PAUSE_MS = 1_500L
        private val GOOGLE_TV = ComponentName(
            "com.google.android.katniss",
            "com.google.android.apps.tvsearch.voice.recognition.KatnissRecognitionService"
        )
        /** Le service qui a marche la derniere fois, pour ne pas refaire un essai rate a chaque appui. */
        private var firstWorking = 0
    }
}
