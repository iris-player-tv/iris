package com.nuvio.tv.ui.iris.voice

import android.util.Log
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.iris.voice.IrisVoiceCommand
import com.nuvio.tv.core.iris.voice.IrisVoiceCommand.Episode
import com.nuvio.tv.core.iris.voice.IrisVoiceCommand.Kind
import com.nuvio.tv.core.iris.voice.IrisVoiceEpisodePick
import com.nuvio.tv.core.iris.voice.IrisVoiceEpisodePicker
import com.nuvio.tv.core.iris.voice.IrisVoiceMatch
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.data.local.LayoutPreferenceDataStore
import com.nuvio.tv.data.local.WatchedItemsPreferences
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.Meta
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.domain.model.enabledAddons
import com.nuvio.tv.domain.model.watchableEpisodes
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.domain.repository.CatalogRepository
import com.nuvio.tv.domain.repository.MetaRepository
import com.nuvio.tv.domain.repository.WatchProgressRepository
import com.nuvio.tv.ui.iris.live.buildChannels
import com.nuvio.tv.ui.iris.live.channelKey
import com.nuvio.tv.ui.iris.live.liveChannelsSource
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Un titre qui correspond a la phrase. [seen] : deja dans l'historique du profil. */
data class IrisVoiceTitle(
    val id: String,
    val type: String,
    val name: String,
    val year: String?,
    val image: String?,
    val logo: String?,
    val addonBaseUrl: String? = null,
    val seen: WatchProgress? = null,
    val score: Float = 0f
) {
    val isSeries: Boolean get() = !type.equals("movie", ignoreCase = true)
}

/** Ce qui sera lance : le titre, et pour une serie l'episode exact affiche a l'ecran. */
data class IrisVoiceTarget(
    val title: IrisVoiceTitle,
    val videoId: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeName: String? = null,
    val image: String? = null,
    val logo: String? = null,
    val minutes: Int? = null,
    val resume: WatchProgress? = null,
    val upNext: Boolean = false
)

sealed interface IrisVoiceAnswer {
    data class Found(val target: IrisVoiceTarget) : IrisVoiceAnswer
    data class Several(val titles: List<IrisVoiceTitle>) : IrisVoiceAnswer
    data class CaughtUp(val title: IrisVoiceTitle, val nextReleased: String?) : IrisVoiceAnswer
    data class MissingEpisode(val title: IrisVoiceTitle) : IrisVoiceAnswer
    data class Channel(val id: String) : IrisVoiceAnswer
    data class Open(val title: IrisVoiceTitle) : IrisVoiceAnswer
    data class Person(val id: Int, val name: String) : IrisVoiceAnswer
    data class Search(val query: String) : IrisVoiceAnswer
    data class NotFound(val title: String) : IrisVoiceAnswer
}

/**
 * Du sens de la phrase a ce qu'il faut lancer. L'historique d'abord (c'est ce qu'on regarde, et il
 * rattrape un nom mal entendu), puis la recherche des addons du profil, comme la page Recherche.
 */
class IrisVoiceResolver @Inject constructor(
    private val addonRepository: AddonRepository,
    private val catalogRepository: CatalogRepository,
    private val metaRepository: MetaRepository,
    private val watchProgress: WatchProgressRepository,
    private val watchedItems: WatchedItemsPreferences,
    private val layout: LayoutPreferenceDataStore,
    private val scene: IrisVoiceScene
) {
    suspend fun answer(command: IrisVoiceCommand): IrisVoiceAnswer = withContext(Dispatchers.Default) {
        when (command) {
            is IrisVoiceCommand.Search -> IrisVoiceAnswer.Search(command.query)
            is IrisVoiceCommand.Scene -> scene(command.description)
            is IrisVoiceCommand.Person -> person(command.name) ?: IrisVoiceAnswer.Search(command.name)
            is IrisVoiceCommand.Channel -> channel(command.name)?.let { IrisVoiceAnswer.Channel(it) }
                ?: IrisVoiceAnswer.NotFound(command.name)
            is IrisVoiceCommand.Open -> {
                val titles = titles(command.title, command.kind)
                choose(titles)?.let { IrisVoiceAnswer.Open(it) } ?: several(titles, command.title)
            }
            is IrisVoiceCommand.Resume -> {
                val started = history(command.title, null)
                choose(started)?.let { target(it, Episode.Next) } ?: if (started.isNotEmpty()) several(started, command.title)
                else play(IrisVoiceCommand.Play(command.title))
            }
            is IrisVoiceCommand.Play -> play(command)
        }
    }

    private suspend fun play(command: IrisVoiceCommand.Play): IrisVoiceAnswer {
        if (command.channelPossible) channel(command.title)?.let { return IrisVoiceAnswer.Channel(it) }
        var titles = titles(command.title, command.kind)
        // « Star Wars episode 4 » : rien en serie sous ce nom, ou un film qui porte la phrase entiere.
        command.wholeTitle?.let { whole ->
            if (titles.none { it.score >= IrisVoiceMatch.SURE }) titles(whole, Kind.MOVIE).takeIf { it.isNotEmpty() }?.let { titles = it }
        }
        val one = choose(titles) ?: return several(titles, command.title)
        return target(one, command.episode)
    }

    /**
     * Aucun titre a ce nom : la phrase part dans la Recherche, qui interroge aussi la recherche IA de
     * Catalogue FR (« le film du mec bloque dans une cabine telephonique » -> Phone Game). Avant, le
     * panneau disait « Je n'ai pas trouve ce titre » et il fallait appuyer sur « Ouvrir la recherche ».
     */
    /**
     * Un episode decrit (IrisVoiceScene) : l'IA donne la serie et un numero, la fiche donne les vrais episodes
     * autour, l'IA choisit parmi eux. Au moindre doute, la phrase part dans la Recherche, comme avant.
     */
    private suspend fun scene(description: String): IrisVoiceAnswer {
        val fallback = IrisVoiceAnswer.Search(description)
        if (!scene.available()) return fallback
        val guess = withTimeoutOrNull(SCENE_TIMEOUT_MS) { scene.guess(description) } ?: return fallback
        val found = titles(guess.series, Kind.SERIES)
        // A annee egale, l'identifiant IMDb d'abord : sa fiche (AIOMetadata) a tous les episodes, celle en
        // tmdb: de Catalogue FR en perd (136 sur 148 pour Hunter x Hunter 2011).
        val title = found.filter { t -> guess.year != null && t.year == guess.year.toString() }
            .sortedByDescending { it.id.startsWith("tt") }.firstOrNull()
            ?: found.firstOrNull { it.score >= IrisVoiceMatch.SURE } ?: found.firstOrNull() ?: return fallback
        val meta = withTimeoutOrNull(META_TIMEOUT_MS) { meta(title) } ?: return fallback
        val video = withTimeoutOrNull(SCENE_TIMEOUT_MS) { scene.confirm(description, meta.name.ifBlank { title.name }, meta.videos, guess) }
            ?: return fallback
        val full = title.copy(
            name = meta.name.ifBlank { title.name },
            image = meta.background ?: title.image,
            logo = meta.logo ?: title.logo
        )
        val progress = watchProgress.getAllEpisodeProgress(title.id).first()
        return IrisVoiceAnswer.Found(
            IrisVoiceTarget(
                title = full,
                videoId = video.id,
                season = video.season,
                episode = video.episode,
                episodeName = video.title.takeIf { it.isNotBlank() },
                image = video.thumbnail ?: full.image,
                logo = full.logo,
                minutes = video.runtime,
                resume = (if (video.season != null && video.episode != null) progress[video.season to video.episode] else null)
                    ?.takeIf { it.isInProgress() }
            )
        )
    }

    private fun several(titles: List<IrisVoiceTitle>, heard: String): IrisVoiceAnswer =
        if (titles.isEmpty()) IrisVoiceAnswer.Search(heard) else IrisVoiceAnswer.Several(titles.take(MAX_CHOICES))

    /** Un seul titre possible, ou null s'il faut demander. */
    private fun choose(titles: List<IrisVoiceTitle>): IrisVoiceTitle? =
        titles.singleOrNull()?.takeIf { it.score >= IrisVoiceMatch.SURE }

    /** L'episode a lancer pour ce titre ; un film se lance tel quel. */
    suspend fun target(title: IrisVoiceTitle, wanted: Episode): IrisVoiceAnswer {
        if (!title.isSeries) {
            val started = (title.seen ?: watchProgress.getProgress(title.id).first())?.takeIf { it.isInProgress() }
            return IrisVoiceAnswer.Found(IrisVoiceTarget(title, image = title.image, logo = title.logo, resume = started))
        }
        val meta = withTimeoutOrNull(META_TIMEOUT_MS) { meta(title) } ?: run {
            Log.w("IrisVoice", "pas d'episodes pour ${title.type} ${title.id}")
            return IrisVoiceAnswer.Open(title)
        }
        val progress = watchProgress.getAllEpisodeProgress(title.id).first()
        val watched = watchedItems.getWatchedEpisodesForContent(title.id).first()
        val pick = IrisVoiceEpisodePicker.pick(
            wanted, meta.videos, meta.videos.watchableEpisodes(), progress, watched,
            furthest = layout.nextUpFromFurthestEpisode.first()
        )
        val full = title.copy(
            name = meta.name.ifBlank { title.name },
            image = meta.background ?: title.image,
            logo = meta.logo ?: title.logo
        )
        return when (pick) {
            is IrisVoiceEpisodePick.Found -> IrisVoiceAnswer.Found(
                IrisVoiceTarget(
                    title = full,
                    videoId = pick.video.id,
                    season = pick.video.season,
                    episode = pick.video.episode,
                    episodeName = pick.video.title.takeIf { it.isNotBlank() },
                    image = pick.video.thumbnail ?: full.image,
                    logo = full.logo,
                    minutes = pick.video.runtime,
                    resume = pick.progress,
                    upNext = wanted == Episode.Next || wanted == Episode.Unspecified
                )
            )
            is IrisVoiceEpisodePick.CaughtUp -> IrisVoiceAnswer.CaughtUp(full, pick.next?.released)
            IrisVoiceEpisodePick.Missing -> IrisVoiceAnswer.MissingEpisode(full)
        }
    }

    private suspend fun meta(title: IrisVoiceTitle): Meta? =
        // Sans dire d'ou vient le titre : sinon Arc repond « la source suffit » et ne donne pas les episodes.
        (metaRepository.getMetaFromAllAddons(title.type, title.id)
            .first { it !is NetworkResult.Loading } as? NetworkResult.Success)?.data

    /**
     * Les titres possibles, le meilleur d'abord. Un nom exact dans l'historique ou la recherche ne
     * cache pas les autres (« Jujutsu Kaisen » : la serie et ses films) : c'est a l'ecran de demander.
     */
    private suspend fun titles(heard: String, kind: Kind?): List<IrisVoiceTitle> = coroutineScope {
        val known = async { history(heard, kind) }
        val found = async { search(heard, kind) }
        // Meme oeuvre sous deux identifiants (historique et recherche) : on garde celle de l'historique.
        val all = (known.await() + found.await()).distinctBy { IrisVoiceMatch.fold(it.name) to it.isSeries to if (it.isSeries) null else it.year }
        val merged = all.filter { title ->
            title.seen != null || title.isSeries || all.none { it.seen != null && !it.isSeries && it.score >= title.score && IrisVoiceMatch.fold(it.name) == IrisVoiceMatch.fold(title.name) }
        }
        val sure = merged.filter { it.score >= IrisVoiceMatch.SURE }
        val longer = merged.filter { it !in sure && IrisVoiceMatch.extends(heard, it.name) }
        val shown = (sure + longer).ifEmpty { merged.filter { it.score >= IrisVoiceMatch.POSSIBLE } }
        shown.sortedWith(compareByDescending<IrisVoiceTitle> { it.score >= IrisVoiceMatch.SURE }
            .thenByDescending { it.seen != null }.thenByDescending { it.score })
    }

    private suspend fun history(heard: String, kind: Kind?): List<IrisVoiceTitle> {
        val rows = withTimeoutOrNull(HISTORY_TIMEOUT_MS) { watchProgress.allProgress.first() }.orEmpty()
        return rows.asSequence().filter { it.name.isNotBlank() }.distinctBy { it.contentId }.map { p ->
            IrisVoiceTitle(
                id = p.contentId, type = p.contentType, name = p.name, year = null, image = p.backdrop ?: p.poster, logo = p.logo,
                seen = p, score = score(heard, p.name)
            )
        }.filter { it.fits(kind) && it.score >= IrisVoiceMatch.POSSIBLE }.toList()
    }

    private suspend fun search(heard: String, kind: Kind?): List<IrisVoiceTitle> = coroutineScope {
        addonRepository.getInstalledAddons().first().enabledAddons()
            .flatMap { addon -> addon.catalogs.filter { it.answersSearch() && it.holds(kind) }.map { addon to it } }
            .distinctBy { (addon, catalog) -> Triple(addon.baseUrl, catalog.apiType, catalog.id) }
            .take(MAX_CATALOGS)
            .map { (addon, catalog) -> async { withTimeoutOrNull(SEARCH_TIMEOUT_MS) { page(addon, catalog, heard) }.orEmpty() } }
            .awaitAll().flatten()
            .distinctBy { it.id }
            .filter { it.fits(kind) && (it.score >= IrisVoiceMatch.POSSIBLE || IrisVoiceMatch.extends(heard, it.name)) }
    }

    private suspend fun page(addon: Addon, catalog: CatalogDescriptor, heard: String): List<IrisVoiceTitle> {
        val result = try {
            catalogRepository.getCatalog(
                addonBaseUrl = addon.baseUrl, addonId = addon.id, addonName = addon.displayName,
                catalogId = catalog.id, catalogName = catalog.name, type = catalog.apiType,
                extraArgs = mapOf("search" to heard)
            ).first { it !is NetworkResult.Loading }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return emptyList()
        }
        return (result as? NetworkResult.Success)?.data?.items.orEmpty().take(MAX_PER_CATALOG).map { it.toTitle(addon.baseUrl, heard) }
    }

    private fun MetaPreview.toTitle(addonBaseUrl: String, heard: String) = IrisVoiceTitle(
        id = id, type = apiType, name = name, year = releaseInfo?.take(4)?.takeIf { it.toIntOrNull() != null },
        image = background ?: landscapePoster ?: poster, logo = logo, addonBaseUrl = addonBaseUrl, score = score(heard, name)
    )

    private fun score(heard: String, name: String) = IrisVoiceMatch.score(heard, name)

    private fun IrisVoiceTitle.fits(kind: Kind?) = type.lowercase() in PLAYABLE_TYPES && when (kind) {
        Kind.MOVIE -> !isSeries
        Kind.SERIES -> isSeries
        null -> true
    }

    private fun CatalogDescriptor.holds(kind: Kind?) = apiType.lowercase() in PLAYABLE_TYPES && when (kind) {
        Kind.MOVIE -> apiType.equals("movie", ignoreCase = true)
        Kind.SERIES -> !apiType.equals("movie", ignoreCase = true)
        null -> true
    }

    /** Meme regle que la page Recherche : rien d'autre que « search » ne doit etre obligatoire. */
    private fun CatalogDescriptor.answersSearch() =
        (extra.any { it.name.equals("search", ignoreCase = true) } || extraSupported.any { it.equals("search", ignoreCase = true) }) &&
            extra.none { it.isRequired && !it.name.equals("search", ignoreCase = true) }

    /** La chaine du Live qui porte ce nom, toutes orthographes confondues ; son identifiant. */
    private suspend fun channel(heard: String): String? {
        val source = liveChannelsSource(addonRepository.getInstalledAddons().first()) ?: return null
        val descriptor = source.addon.catalogs.firstOrNull { it.id == source.catalogId } ?: return null
        val row = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
            catalogRepository.getCatalog(
                addonBaseUrl = source.addon.baseUrl, addonId = source.addon.id, addonName = source.addon.displayName,
                catalogId = descriptor.id, catalogName = descriptor.name, type = descriptor.apiType,
                extraArgs = source.extra, supportsSkip = true
            ).first { it !is NetworkResult.Loading }
        }
        val items = (row as? NetworkResult.Success)?.data?.items ?: return null
        val key = channelKey(heard)
        if (key.isBlank()) return null
        return buildChannels(items, null).firstOrNull { channelKey(it.name) == key }?.item?.id
    }

    /** « avec Zendaya » : la personne sur TMDB, avec la cle de l'appli (sans l'enrichissement du compte). */
    private suspend fun person(name: String): IrisVoiceAnswer.Person? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.themoviedb.org/3/search/person".toHttpUrl().newBuilder()
                .addQueryParameter("api_key", BuildConfig.TMDB_API_KEY)
                .addQueryParameter("language", "fr-FR").addQueryParameter("query", name).build()
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                val results = JSONObject(response.body?.string().orEmpty()).optJSONArray("results") ?: return@use null
                val best = (0 until results.length()).map { results.getJSONObject(it) }
                    .firstOrNull { IrisVoiceMatch.score(name, it.optString("name")) >= IrisVoiceMatch.POSSIBLE }
                best?.let { IrisVoiceAnswer.Person(it.getInt("id"), it.getString("name")) }
            }
        }.getOrNull()
    }

    private companion object {
        const val MAX_CHOICES = 3
        const val MAX_CATALOGS = 16
        const val MAX_PER_CATALOG = 20
        const val SEARCH_TIMEOUT_MS = 6_000L
        const val META_TIMEOUT_MS = 8_000L
        /** Une question a l'IA : Gemini repond en 2 a 6 s ; au-dela, la Recherche. */
        const val SCENE_TIMEOUT_MS = 20_000L
        const val HISTORY_TIMEOUT_MS = 2_000L
        /** Pas « tv » ni « sport » : les chaines et les matchs passent par le Live. */
        val PLAYABLE_TYPES = setOf("movie", "series", "anime")
        val client: OkHttpClient by lazy {
            OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
        }
    }
}
