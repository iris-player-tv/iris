package com.nuvio.tv.ui.iris.home

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.R
import com.nuvio.tv.core.iris.IrisSourceWatch
import com.nuvio.tv.ui.components.ArcNotice
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@HiltViewModel
class IrisSourceWatchViewModel @Inject constructor(private val watch: IrisSourceWatch) : ViewModel() {
    val arrivals = watch.arrivals

    /** Une fois par lancement, apres le demarrage : l'accueil passe d'abord. */
    fun check() {
        viewModelScope.launch {
            delay(START_DELAY_MS)
            watch.checkOnce()
        }
    }

    fun consumed() = watch.consumeArrivals()

    private companion object {
        const val START_DELAY_MS = 15_000L
    }
}

/**
 * Pose sur l'accueil : lance la verification des titres guettes et annonce ceux qui ont enfin
 * une source, dans la bulle de message d'Arc (pas d'element d'interface nouveau).
 */
@Composable
fun IrisSourceWatchNotice(viewModel: IrisSourceWatchViewModel = hiltViewModel()) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.check() }
    LaunchedEffect(Unit) {
        viewModel.arrivals.collect { titles ->
            if (titles.isEmpty()) return@collect
            val text = if (titles.size == 1) {
                context.getString(R.string.iris_source_watch_found, titles.first().name)
            } else {
                context.getString(R.string.iris_source_watch_found_many, titles.size)
            }
            ArcNotice.makeText(context, text, Toast.LENGTH_LONG).show()
            viewModel.consumed()
        }
    }
}
