package com.nuvio.tv.ui.iris.universes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.local.CollectionsDataStore
import com.nuvio.tv.domain.model.Collection
import com.nuvio.tv.domain.model.CollectionFolder
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.ui.iris.IrisButton
import com.nuvio.tv.ui.iris.IrisCard
import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisScale
import com.nuvio.tv.ui.iris.IrisSectionTitle
import com.nuvio.tv.ui.iris.s
import com.nuvio.tv.ui.iris.IrisFont
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * « Univers » et « Live » : les deux destinations que la navigation d'Iris ajoute.
 *
 * Elles lisent les COLLECTIONS du profil -- celles qu'on gere deja sur nuvio.tv, rien de code
 * en dur. Un dossier dont les sources sont des catalogues de direct (types tv / channel /
 * events) va dans Live ; tous les autres vont dans Univers. Ouvrir un dossier mene a l'ecran
 * de dossier existant.
 *
 * Premiere version : la navigation et le dessin d'Iris. L'index d'univers a grande image de
 * la maquette 04 et la page Live de la maquette 14 viendront par-dessus ces fondations.
 */
private val LIVE_TYPES = setOf("tv", "channel", "events")

private fun CollectionFolder.isLive(): Boolean =
    catalogSources.isNotEmpty() && catalogSources.all { it.type.lowercase() in LIVE_TYPES }

@HiltViewModel
class IrisCollectionsViewModel @Inject constructor(
    collectionsDataStore: CollectionsDataStore
) : ViewModel() {
    /** Null tant que le profil n'a pas repondu : on n'affiche pas « aucune collection » a tort. */
    val collections: StateFlow<List<Collection>?> = collectionsDataStore.collections
        .map<List<Collection>, List<Collection>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun IrisUniversesScreen(
    live: Boolean,
    onOpenFolder: (collectionId: String, folderId: String) -> Unit,
    onManage: () -> Unit,
    onOpenSaga: (sagaKey: String) -> Unit = {},
    onOpenFilm: (itemId: String, play: Boolean) -> Unit = { _, _ -> },
    viewModel: IrisCollectionsViewModel = hiltViewModel()
) {
    if (!live) {
        // La maquette 04 : une carte par saga, les autres collections en filtres.
        IrisUniversesIndex(
            viewModel = hiltViewModel<IrisUniversesViewModel>(),
            onOpenSaga = onOpenSaga,
            onOpenFolder = onOpenFolder,
            onOpenFilm = onOpenFilm,
            empty = { sc -> EmptyWall(sc, false, onManage) }
        )
        return
    }
    val all by viewModel.collections.collectAsStateWithLifecycle()
    val sections = remember(all, live) {
        all?.mapNotNull { collection ->
            val folders = collection.folders.filter { it.isLive() == live }
            if (folders.isEmpty()) null else collection to folders
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(IrisColors.bg)) {
        val sc = com.nuvio.tv.ui.iris.rememberIrisScale(maxWidth.value, maxHeight.value)
        when {
            sections == null -> Unit
            sections.isEmpty() -> EmptyWall(sc, live, onManage)
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = sc.d(124), bottom = sc.d(56)),
                verticalArrangement = Arrangement.spacedBy(sc.d(28))
            ) {
                item(key = "__title__") {
                    Text(
                        text = stringResource(if (live) R.string.iris_nav_live else R.string.iris_nav_universes),
                        color = IrisColors.t1,
                        fontFamily = IrisFont,
                        fontSize = sc.s(44),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = sc.d(68))
                    )
                }
                items(sections, key = { it.first.id }) { (collection, folders) ->
                    Column {
                        IrisSectionTitle(sc, collection.title, Modifier.padding(start = sc.d(68)))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = sc.d(68), vertical = sc.d(12)),
                            horizontalArrangement = Arrangement.spacedBy(sc.d(16))
                        ) {
                            items(folders, key = { it.id }) { folder ->
                                val (w, h) = when (folder.tileShape) {
                                    PosterShape.LANDSCAPE -> 344 to 194
                                    PosterShape.SQUARE -> 240 to 240
                                    PosterShape.POSTER -> 240 to 360
                                }
                                IrisCard(
                                    sc = sc,
                                    width = w,
                                    height = h,
                                    image = folder.coverImageUrl,
                                    title = folder.title,
                                    emoji = folder.coverEmoji,
                                    caption = !folder.hideTitle && !folder.coverImageUrl.isNullOrBlank(),
                                    onClick = { onOpenFolder(collection.id, folder.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyWall(sc: IrisScale, live: Boolean, onManage: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(if (live) R.string.iris_live_empty else R.string.iris_universes_empty),
            color = IrisColors.t1,
            fontFamily = IrisFont,
            fontSize = sc.s(28),
            fontWeight = FontWeight.SemiBold
        )
        if (live) {
            Text(
                text = stringResource(R.string.iris_live_empty_hint),
                color = IrisColors.t2,
                fontFamily = IrisFont,
                fontSize = sc.s(22),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = sc.d(12)).widthIn(max = sc.d(760))
            )
        }
        Spacer(Modifier.height(sc.d(28)))
        IrisButton(
            sc,
            stringResource(if (live) R.string.iris_home_open_addons else R.string.iris_universes_manage),
            null, true, onClick = onManage
        )
    }
}
