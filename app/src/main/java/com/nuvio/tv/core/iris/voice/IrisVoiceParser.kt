package com.nuvio.tv.core.iris.voice

/**
 * COMMANDE VOCALE (maquette voix-1 a 4, validee le 19/12) : ce que veut dire la phrase entendue.
 * Des regles simples, sans IA ni cle : un verbe, un episode eventuel, un type, et le titre qui reste.
 */
sealed interface IrisVoiceCommand {
    /** Lancer un titre. [named] : « regarde », « mets »… peuvent aussi viser une chaine. */
    data class Play(
        val title: String,
        val episode: Episode = Episode.Unspecified,
        val kind: Kind? = null,
        val channelPossible: Boolean = false,
        /** La phrase sans y lire d'episode : « Star Wars episode 4 » est un film. */
        val wholeTitle: String? = null
    ) : IrisVoiceCommand

    /** « Reprends Dune » : seulement ce qui est deja commence. */
    data class Resume(val title: String) : IrisVoiceCommand
    data class Channel(val name: String) : IrisVoiceCommand
    data class Open(val title: String, val kind: Kind? = null) : IrisVoiceCommand
    data class Person(val name: String) : IrisVoiceCommand
    data class Search(val query: String) : IrisVoiceCommand
    /** « L'episode ou Gon se transforme dans Hunter x Hunter » : un episode decrit, pas nomme. */
    data class Scene(val description: String) : IrisVoiceCommand

    enum class Kind { MOVIE, SERIES }

    sealed interface Episode {
        data object Unspecified : Episode
        /** Le prochain a voir : « le prochain episode », « le dernier episode que je dois regarder ». */
        data object Next : Episode
        /** Le dernier SORTI : seulement si la phrase le dit. */
        data object Latest : Episode
        data class Exact(val season: Int?, val episode: Int) : Episode
    }
}

object IrisVoiceParser {
    private val I = RegexOption.IGNORE_CASE
    private val POLITE = Regex("""^\s*(?:(?:ok|dis|hey|eh|iris|alors|euh|bon)[\s,]+)*(?:(?:est-ce que )?tu peux |peux-tu |je (?:veux|voudrais|aimerais)(?: bien)? |j'aimerais(?: bien)? |can you |i want to |please )?(?:me |m')?""", I)
    private val POLITE_END = Regex("""[\s,]*(?:s'il (?:te|vous) pla[iî]t|stp|merci|please|maintenant|sur iris)\s*[.!?]*\s*$""", I)

    private val RESUME = Regex("""^(?:reprend(?:s|re|ez)?|continue[rz]?|resume)\s+(?:à regarder\s+|la lecture de\s+|watching\s+)?(.+)$""", I)
    private val CHANNEL = Regex("""^(?:(?:met(?:s|tre|tez)?|lance[rz]?|zappe[rz]?|passe[rz]?|va|ouvre|regarder?)\s+)?(?:sur\s+)?(?:la\s+)?(?:cha[iî]ne|channel)\s+(.+)$""", I)
    private val ZAP = Regex("""^(?:zappe[rz]?|passe[rz]?|va)\s+sur\s+(.+)$""", I)
    private val OPEN = Regex("""^(?:ouvr(?:e|ir|ez)|montre[rz]?|affiche[rz]?|open|show)(?:-moi)?\s+(?:moi\s+)?(?:(?:la|une)\s+fiche\s+(?:de\s+la\s+|de\s+l'|de\s+|du\s+|des\s+|d'))?(.+)$""", I)
    private val PERSON = Regex("""^(?:cherche[rz]?|trouve[rz]?|montre[rz]?|affiche[rz]?|mets|lance|find|search(?: for)?|show)(?:-moi)?\s+(?:moi\s+)?(?:(?:un|une|des|les|le|la|a|the)\s+)?(?:films?|s[ée]ries?|movies?|shows?)\s+(?:avec|de l'acteur|de l'actrice|with|starring)\s+(.+)$""", I)
    private val SEARCH = Regex("""^(?:(?:re)?cherche[rz]?|trouve[rz]?|search(?: for)?|find)(?:-moi)?\s+(?:moi\s+)?(.+)$""", I)
    private val PLAY = Regex("""^(lance[rz]?|relance[rz]?|joue[rz]?|lis|lire|d[ée]marre[rz]?|met(?:s|tre|tez)?|regarde[rz]?|voir|play|watch|start|put on)(?:-moi)?\s+(?:moi\s+)?(.+)$""", I)
    /** « l'episode ou… », « l'episode dans lequel… », « l'episode quand… » : une scene a retrouver. */
    private val SCENE = Regex("""(?:^|\s)(?:l'|le\s+|un\s+|the\s+)?(?:[ée]pisode|episode)\s+(?:o[uù]\s+|dans\s+lequel\s+|quand\s+|lorsque\s+|where\s+|when\s+|avec\s+|qui\s+)?(?!(?:\d|de\s|du\s|des\s|d'|suivant|pr[ée]c[ée]dent|d'apr[èe]s|num[ée]ro|n°|final|finale|pilote|sorti|paru|diffus\p{L}*|que\s|qu'|[àa]\s|of\s|after|next|last|[ivxlc]+\b)\b)\p{L}""", I)
    private val MAYBE_CHANNEL = Regex("""^(?:met|regarde|lance|put|watch)""", I)

    private val NUMBERS = listOf(
        "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze",
        "treize", "quatorze", "quinze", "seize"
    )
    private val ORDINALS = mapOf("premier" to 1, "première" to 1, "deuxième" to 2, "seconde" to 2, "second" to 2,
        "troisième" to 3, "quatrième" to 4, "cinquième" to 5, "sixième" to 6, "septième" to 7, "huitième" to 8)
    private const val NUM = """(\d+|une?|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize)"""
    private const val ORD = """(premi[eè]re?|deuxi[eè]me|seconde?|troisi[eè]me|quatri[eè]me|cinqui[eè]me|sixi[eè]me|septi[eè]me|huiti[eè]me)"""
    private const val EP = """[ée]pisode"""

    private val SEASON_EPISODE = Regex("""[\s,]*(?:la\s+)?(?:saison|season)\s+$NUM[\s,]+(?:l')?$EP\s+$NUM""", I)
    private val EPISODE_SEASON = Regex("""[\s,]*(?:l')?$EP\s+$NUM[\s,]+(?:de\s+)?(?:la\s+)?(?:saison|season)\s+$NUM""", I)
    private val ORD_EPISODE_SEASON = Regex("""(?:le\s+)?$ORD\s+$EP\s+(?:de\s+)?(?:la\s+)?(?:saison|season)\s+$NUM""", I)
    private val ONLY_EPISODE = Regex("""[\s,]*(?:l')?$EP\s+$NUM""", I)
    private val ORD_EPISODE = Regex("""(?:le\s+)?$ORD\s+$EP""", I)
    private val TO_SEE = Regex("""[\s,]+(?:que\s+|qu'|qui\s+)(?:je|il|j')\s*(?:me\s+)?(?:dois|doit|devais|ai|reste|faut|n'ai).*$""", I)
    private val LATEST = Regex("""(?:le\s+)?(?:tout\s+)?dernier\s+$EP\s+(?:sorti|paru|diffus[ée])|(?:the\s+)?latest\s+$EP""", I)
    private val NEXT = Regex("""(?:le\s+|l'|mon\s+|the\s+)?(?:prochain|dernier|nouvel|next|last)\s+$EP|(?:l')?$EP\s+(?:suivant|d'après)|la\s+suite""", I)

    private val KIND_MOVIE = Regex("""^(?:le\s+|un\s+|the\s+)?(?:film|movie)\s+(?:de\s+)?""", I)
    private val KIND_SERIES = Regex("""^(?:la\s+|l'|une?\s+|the\s+)?(?:s[ée]rie|animé|anime|show)\s+(?:de\s+)?""", I)
    private val LINK = Regex("""^(?:de\s+la\s+(?=s[ée]rie)|de\s+l'(?=anim)|de\s+|du\s+(?=film)|d'|of\s+|à\s+regarder\s+)""", I)

    fun parse(raw: String): IrisVoiceCommand? {
        var s = raw.replace('’', '\'').replace(Regex("""\s+"""), " ").trim().trimEnd('.', '!', '?').trim()
        s = s.replace(POLITE_END, "").replace(POLITE, "").trim()
        if (s.isEmpty()) return null
        RESUME.find(s)?.let { return clean(it.groupValues[1])?.let { t -> IrisVoiceCommand.Resume(t) } }
        CHANNEL.find(s)?.let { return IrisVoiceCommand.Channel(it.groupValues[1].trim()) }
        ZAP.find(s)?.let { return IrisVoiceCommand.Channel(it.groupValues[1].trim()) }
        // Une scene, avec ou sans verbe devant (« cherche / lance / mets l'episode ou… »).
        // « l'episode cinq de la saison deux » reste un numero : seulement sans episode precis ni « prochain ».
        if (SCENE.containsMatchIn(s) && episodeOf(s).second == IrisVoiceCommand.Episode.Unspecified) {
            val rest = SEARCH.find(s)?.groupValues?.get(1) ?: PLAY.find(s)?.groupValues?.get(2) ?: s
            return IrisVoiceCommand.Scene(rest.trim())
        }
        PERSON.find(s)?.let { return IrisVoiceCommand.Person(it.groupValues[1].trim()) }
        SEARCH.find(s)?.let { return IrisVoiceCommand.Search(it.groupValues[1].trim()) }
        OPEN.find(s)?.let { m ->
            val (title, kind) = kindOf(m.groupValues[1])
            return title?.let { IrisVoiceCommand.Open(it, kind) }
        }
        val play = PLAY.find(s)
        // Sans verbe (« Jujutsu Kaisen ») : le titre seul se lance comme « lance ».
        return play(play?.groupValues?.get(2) ?: s, channel = play == null || MAYBE_CHANNEL.containsMatchIn(play.groupValues[1]))
    }

    private fun play(rest: String, channel: Boolean): IrisVoiceCommand? {
        val (without, episode) = episodeOf(rest)
        val (title, kind) = kindOf(without)
        if (title == null) return null
        val wantsEpisode = episode != IrisVoiceCommand.Episode.Unspecified
        return IrisVoiceCommand.Play(
            title = title,
            episode = episode,
            kind = if (wantsEpisode) IrisVoiceCommand.Kind.SERIES else kind,
            channelPossible = channel && !wantsEpisode && kind == null,
            wholeTitle = if (episode is IrisVoiceCommand.Episode.Exact && episode.season == null) clean(rest) else null
        )
    }

    private fun episodeOf(text: String): Pair<String, IrisVoiceCommand.Episode> {
        fun cut(r: Regex, make: (MatchResult) -> IrisVoiceCommand.Episode?): Pair<String, IrisVoiceCommand.Episode>? {
            val m = r.find(text) ?: return null
            val ep = make(m) ?: return null
            val before = text.substring(0, m.range.first).trim(' ', ',')
            val after = text.substring(m.range.last + 1).trim(' ', ',')
            return "$before $after".trim().replace(TO_SEE, "") to ep
        }
        fun exact(season: String?, episode: String): IrisVoiceCommand.Episode? {
            val e = number(episode) ?: return null
            return IrisVoiceCommand.Episode.Exact(season?.let { number(it) }, e)
        }
        return cut(SEASON_EPISODE) { exact(it.groupValues[1], it.groupValues[2]) }
            ?: cut(EPISODE_SEASON) { exact(it.groupValues[2], it.groupValues[1]) }
            ?: cut(ORD_EPISODE_SEASON) { exact(it.groupValues[2], it.groupValues[1]) }
            ?: cut(ONLY_EPISODE) { exact(null, it.groupValues[1]) }
            ?: cut(ORD_EPISODE) { exact(null, it.groupValues[1]) }
            ?: cut(LATEST) { IrisVoiceCommand.Episode.Latest }
            ?: cut(NEXT) { IrisVoiceCommand.Episode.Next }
            ?: (text to IrisVoiceCommand.Episode.Unspecified)
    }

    private fun kindOf(text: String): Pair<String?, IrisVoiceCommand.Kind?> {
        val s = text.trim().replace(LINK, "")
        return when {
            KIND_MOVIE.containsMatchIn(s) -> clean(s.replace(KIND_MOVIE, "")) to IrisVoiceCommand.Kind.MOVIE
            KIND_SERIES.containsMatchIn(s) -> clean(s.replace(KIND_SERIES, "")) to IrisVoiceCommand.Kind.SERIES
            else -> clean(s) to null
        }
    }

    private fun clean(text: String): String? = text.trim(' ', ',', '.', '"', '«', '»').ifBlank { null }

    private fun number(word: String): Int? {
        word.toIntOrNull()?.let { return it }
        val w = word.lowercase().replace("premiere", "première").replace(Regex("ieme$"), "ième")
        if (w == "une") return 1
        return NUMBERS.indexOf(w).takeIf { it >= 0 } ?: ORDINALS[w]
    }
}
