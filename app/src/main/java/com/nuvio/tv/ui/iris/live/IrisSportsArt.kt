package com.nuvio.tv.ui.iris.live

import java.text.Normalizer
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Les images d'un match, trouvees sur TheSportsDB (cle gratuite publique « 123 »).
 *
 * L'addon du Live ne donne qu'une carte generee ; la maquette 14 montre des joueurs. TheSportsDB
 * a, par equipe, des photos (`strFanart1`) et, par affiche, un visuel aux deux ecussons
 * (`strThumb`). La recherche par nom renvoie UNE rencontre entre ces deux equipes, pas forcement
 * celle du jour : on n'en prend donc que des images d'EQUIPES, jamais la date, le score ou la
 * competition.
 */
data class IrisMatchArt(
    val thumb: String?,
    val homeBadge: String?,
    val awayBadge: String?,
    val homeFanart: String? = null,
    val awayFanart: String? = null,
    /** Couleurs officielles (`strColour1` / `strColour2`), en #RRGGBB, pour le visuel « VS ». */
    val homeColors: List<String> = emptyList(),
    val awayColors: List<String> = emptyList(),
    /** L'ecusson de la competition (`strBadge` de la ligue). */
    val leagueBadge: String? = null,
    internal val homeId: String? = null,
    internal val awayId: String? = null,
    internal val leagueId: String? = null,
    internal val detailed: Boolean = false
)

/** Les deux equipes d'un nom d'evenement « A vs B » ; null si ce n'est pas un match. */
internal fun liveTeams(name: String): Pair<String, String>? {
    val parts = liveName(name).split(Regex("\\s+(?:vs\\.?|v)\\s+", RegexOption.IGNORE_CASE))
    if (parts.size != 2) return null
    val home = parts[0].trim()
    val away = parts[1].trim()
    return if (home.length >= 2 && away.length >= 2) home to away else null
}

internal object IrisSportsArt {
    private const val BASE = "https://www.thesportsdb.com/api/v1/json/123/"
    /** La cle gratuite tolere 30 requetes par minute ; on garde une marge. */
    private const val PER_MINUTE = 24

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
    private val mutex = Mutex()
    private val sent = ArrayDeque<Long>()
    /** Les reponses deja obtenues, absences comprises, pour toute la vie de l'appli. */
    private val matches = HashMap<String, IrisMatchArt?>()

    /** Les images d'un match ; `withFanart` ajoute les photos des deux equipes (2 requetes). */
    suspend fun match(home: String, away: String, withFanart: Boolean): IrisMatchArt? = mutex.withLock {
        val key = norm(home) + "|" + norm(away)
        val cached: IrisMatchArt? = if (matches.containsKey(key)) matches[key] else {
            if (!allowed()) return@withLock null
            val found = runCatching { search(home, away) }.getOrElse { return@withLock null }
            matches[key] = found
            found
        }
        // La rencontre est inconnue (universitaires, petites ligues) : les deux equipes par leur nom.
        val base = cached ?: if (!withFanart) return@withLock null else {
            val h = teamByName(home)
            val a = teamByName(away)
            if (h == null || a == null) return@withLock null
            IrisMatchArt(thumb = null, homeBadge = h.badge, awayBadge = a.badge, homeId = h.id, awayId = a.id)
                .also { matches[key] = it }
        }
        if (!withFanart || base.detailed) return@withLock base
        val h = team(base.homeId)
        val a = team(base.awayId)
        val withArt = base.copy(
            homeFanart = h?.fanart, awayFanart = a?.fanart,
            homeColors = h?.colors.orEmpty(), awayColors = a?.colors.orEmpty(),
            homeBadge = base.homeBadge ?: h?.badge, awayBadge = base.awayBadge ?: a?.badge,
            leagueBadge = league(base.leagueId ?: h?.leagueId),
            detailed = true
        )
        matches[key] = withArt
        withArt
    }

    private class Team(val id: String?, val badge: String?, val fanart: String?, val colors: List<String>, val leagueId: String?)
    private val teams = HashMap<String, Team?>()
    private val leagues = HashMap<String, String?>()
    private val names = HashMap<String, Team?>()

    private fun teamOf(t: JSONObject?): Team? = t?.let {
        Team(
            id = it.optString("idTeam").takeIf { v -> v.isNotBlank() },
            badge = it.optString("strBadge").takeIf(::isImage),
            fanart = listOf("strFanart1", "strFanart2", "strFanart3", "strFanart4")
                .firstNotNullOfOrNull { k -> it.optString(k).takeIf(::isImage) },
            colors = listOf("strColour1", "strColour2", "strColour3").mapNotNull { k ->
                it.optString(k).trim().takeIf { c -> Regex("^#?[0-9a-fA-F]{6}$").matches(c) }?.removePrefix("#")
            },
            leagueId = it.optString("idLeague").takeIf { v -> v.isNotBlank() }
        )
    }

    private suspend fun team(teamId: String?): Team? {
        if (teamId.isNullOrBlank()) return null
        if (teams.containsKey(teamId)) return teams[teamId]
        if (!allowed()) return null
        val found = teamOf(runCatching { get("lookupteam.php", "id", teamId) }.getOrNull()
            ?.optJSONArray("teams")?.optJSONObject(0))
        teams[teamId] = found
        return found
    }

    /** Une equipe par son nom, seulement si le nom renvoye est bien le meme. */
    private suspend fun teamByName(name: String): Team? {
        val key = norm(name)
        if (names.containsKey(key)) return names[key]
        if (!allowed()) return null
        val list = runCatching { get("searchteams.php", "t", name.replace(' ', '_')) }.getOrNull()?.optJSONArray("teams")
        var found: Team? = null
        for (i in 0 until (list?.length() ?: 0)) {
            val t = list?.optJSONObject(i) ?: continue
            if (norm(t.optString("strTeam")) == key || t.optString("strTeamAlternate").split(',').any { norm(it) == key }) {
                found = teamOf(t); break
            }
        }
        names[key] = found
        found?.id?.let { teams[it] = found }
        return found
    }

    private suspend fun league(leagueId: String?): String? {
        if (leagueId.isNullOrBlank()) return null
        if (leagues.containsKey(leagueId)) return leagues[leagueId]
        if (!allowed()) return null
        val l = runCatching { get("lookupleague.php", "id", leagueId) }.getOrNull()?.optJSONArray("leagues")?.optJSONObject(0)
        val badge = l?.optString("strBadge")?.takeIf(::isImage)
        leagues[leagueId] = badge
        return badge
    }

    private suspend fun search(home: String, away: String): IrisMatchArt? {
        val query = "${home}_vs_${away}".replace(' ', '_')
        val events = get("searchevents.php", "e", query).optJSONArray("event") ?: return null
        for (i in 0 until events.length()) {
            val e = events.optJSONObject(i) ?: continue
            val h = e.optString("strHomeTeam")
            val a = e.optString("strAwayTeam")
            // La bonne affiche, dans un sens ou dans l'autre ; sinon rien plutot qu'un autre match.
            val straight = sameTeam(home, h) && sameTeam(away, a)
            val reversed = sameTeam(home, a) && sameTeam(away, h)
            if (!straight && !reversed) continue
            return IrisMatchArt(
                thumb = e.optString("strThumb").takeIf(::isImage),
                homeBadge = e.optString(if (straight) "strHomeTeamBadge" else "strAwayTeamBadge").takeIf(::isImage),
                awayBadge = e.optString(if (straight) "strAwayTeamBadge" else "strHomeTeamBadge").takeIf(::isImage),
                homeId = e.optString(if (straight) "idHomeTeam" else "idAwayTeam").takeIf { it.isNotBlank() },
                awayId = e.optString(if (straight) "idAwayTeam" else "idHomeTeam").takeIf { it.isNotBlank() },
                leagueId = e.optString("idLeague").takeIf { it.isNotBlank() }
            )
        }
        return null
    }

    private suspend fun get(path: String, param: String, value: String): JSONObject = withContext(Dispatchers.IO) {
        sent.addLast(System.currentTimeMillis())
        val url = (BASE + path).toHttpUrl().newBuilder().addQueryParameter(param, value).build()
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("TheSportsDB ${response.code}")
            JSONObject(response.body?.string().orEmpty().ifBlank { "{}" })
        }
    }

    /** Sous la limite gratuite ; au-dela, on se passe d'image plutot que de se faire bloquer. */
    private fun allowed(): Boolean {
        val now = System.currentTimeMillis()
        while (sent.isNotEmpty() && now - sent.first() > 60_000L) sent.removeFirst()
        return sent.size < PER_MINUTE
    }

    private fun isImage(url: String?): Boolean = !url.isNullOrBlank() && url.startsWith("https://")

    /** « Paris SG » et « Paris Saint-Germain » partagent « paris » ; « Bhutan » et « Bahrain » rien. */
    private fun sameTeam(a: String, b: String): Boolean {
        val ta = tokens(a)
        val tb = tokens(b)
        if (ta.isEmpty() || tb.isEmpty()) return false
        return norm(a) == norm(b) || ta.any { it in tb }
    }

    private val COMMON = setOf("fc", "cf", "sc", "ac", "afc", "club", "united", "city", "real", "sporting", "the", "de", "of")

    private fun tokens(s: String): Set<String> =
        norm(s).split(' ').filter { it.length >= 3 && it !in COMMON }.toSet()

    private fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()
}
