package com.nuvio.tv.ui.iris.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.tv.ui.iris.IrisText
import java.util.Locale

/**
 * La commande vocale, posee une fois au-dessus des pages (MainActivity). Elle attend [IrisVoice],
 * ecoute, puis montre le panneau dans sa propre fenetre : la page dessous garde son focus et le
 * reprend quand on ferme.
 */
@Composable
fun IrisVoiceHost(onGo: (IrisVoiceGo) -> Unit, viewModel: IrisVoiceViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val go by viewModel.go.collectAsStateWithLifecycle()
    val request by IrisVoice.requests.collectAsStateWithLifecycle()
    // Une demande deja servie ne l'est pas deux fois quand l'activite se recree.
    var served by rememberSaveable { mutableIntStateOf(IrisVoice.requests.value) }
    val navigate by rememberUpdatedState(onGo)

    LaunchedEffect(go) {
        go?.let {
            viewModel.gone()
            navigate(it)
        }
    }

    // Le repli : la fenetre de Google, celle de la page Recherche.
    val window = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val words = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        when {
            !words.isNullOrBlank() -> viewModel.heard(words)
            result.resultCode == Activity.RESULT_CANCELED -> viewModel.close()
            else -> viewModel.silence()
        }
    }
    val openWindow = {
        viewModel.close()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        runCatching { window.launch(intent) }.onFailure { viewModel.silence() }
        Unit
    }
    val ear = remember(context) {
        IrisVoiceEar(
            context,
            onPartial = viewModel::partial,
            onLevel = viewModel::level,
            onHeard = viewModel::heard,
            onSilence = viewModel::silence,
            onUnavailable = { openWindow() }
        )
    }
    DisposableEffect(ear) { onDispose { ear.stop() } }

    val hear = {
        viewModel.listening()
        ear.start()
    }
    // Sans le micro pour IRIS, la fenetre de Google ecoute quand meme (elle a le sien).
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) hear() else openWindow()
    }
    val listen = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) hear() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }
    val typed by IrisVoice.typed.collectAsStateWithLifecycle()
    LaunchedEffect(typed) {
        val phrase = typed ?: return@LaunchedEffect
        IrisVoice.typed.value = null
        viewModel.heard(phrase)
    }
    LaunchedEffect(request) {
        if (request != served) {
            served = request
            listen()
        }
    }

    if (state == IrisVoiceState.Closed) return
    val close = {
        ear.stop()
        viewModel.close()
    }
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        // Le voile est dessine par le panneau (degrade), pas par le systeme.
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
        IrisText {
            Box(
                Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                    val key = event.nativeKeyEvent
                    if (!IrisVoice.isKey(key.keyCode)) return@onPreviewKeyEvent false
                    if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) listen()
                    true
                }
            ) {
                IrisVoicePanel(state, viewModel, onRetry = { listen() }, onClose = close)
            }
        }
    }
}
