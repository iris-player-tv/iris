package com.nuvio.tv.core.iris

import android.content.Context
import com.nuvio.tv.core.aitranslate.AiSubtitleService
import com.nuvio.tv.core.aitranslate.TranslateConnectors
import com.nuvio.tv.core.aitranslate.TranslateHttpTransport
import com.nuvio.tv.core.aitranslate.TranslateLanguages
import com.nuvio.tv.core.aitranslate.TranslatePrompt
import com.nuvio.tv.core.aitranslate.TranslateReply
import com.nuvio.tv.core.aitranslate.withinLimit
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/**
 * Iris : les avis Trakt en francais d'abord (Trakt filtre par langue, `?language=fr`), puis les
 * autres. Decision du 18/12.
 */
const val IRIS_COMMENTS_FRENCH_FIRST = true

/**
 * LA TRADUCTION D'UN AVIS, A LA DEMANDE (OK dans le lecteur d'avis). Elle passe par la cle d'IA
 * qu'Arc utilise deja pour traduire les sous-titres (Gemini, Claude, OpenRouter, Groq) : rien de
 * neuf a regler. Sans cle, la traduction n'est pas proposee.
 *
 * Une traduction faite est gardee le temps de la session : on ne repaie pas un avis relu. Le
 * plafond de depense du jour reglé pour les sous-titres est respecte.
 */
object IrisCommentTranslator {
    private val cache = ConcurrentHashMap<Long, String>()
    private val transport by lazy { TranslateHttpTransport() }

    /** Une estimation large d'un avis traduit, en millioniemes de dollar, pour le plafond du jour. */
    private const val ESTIMATE_MICRO_USD = 2_000L

    private fun french() = TranslateLanguages.forPreference("fr")

    fun cached(id: Long): String? = cache[id]

    fun isAvailable(context: Context): Boolean {
        val language = french() ?: return false
        return runCatching { AiSubtitleService.get(context).configFor(language) != null }.getOrDefault(false)
    }

    /** La traduction en francais de [text], ou null si elle n'a pas pu se faire. */
    suspend fun translate(context: Context, id: Long, text: String, title: String?): String? {
        cache[id]?.let { return it }
        val language = french() ?: return null
        val service = AiSubtitleService.get(context)
        val config = service.configFor(language) ?: return null
        if (!withinLimit(service.spentTodayMicroUsd(), ESTIMATE_MICRO_USD, service.dailyLimitCents)) return null
        val prompt = prompt(text, title)
        for (model in service.models(config, language)) {
            val response = try {
                transport.send(TranslateConnectors.request(config, model, prompt))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return null
            }
            val line = when (val reply = TranslateConnectors.parse(config, response, 1)) {
                is TranslateReply.Lines -> reply.lines.firstOrNull()
                is TranslateReply.Unnumbered -> reply.lines.firstOrNull()
                is TranslateReply.Busy, TranslateReply.ModelRefused, TranslateReply.BadAnswer -> null
                else -> return null
            }
            val clean = line?.replace("\\n", "\n")?.trim()
            if (!clean.isNullOrEmpty()) {
                cache[id] = clean
                return clean
            }
        }
        return null
    }

    private fun prompt(text: String, title: String?): TranslatePrompt {
        val name = title?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
        val system = buildString {
            append("You translate a viewer's review of a film or TV series into natural French, as written in France. ")
            if (name != null) append("The title is ").append(name).append(". ")
            append("Keep the tone, the humour, the slang and the swearing at the same strength. ")
            append("Keep names, titles and quotes as they are. Keep paragraph breaks. ")
            append("If the review is already in French, return it unchanged. ")
            append("Reply with JSON only: {\"lines\": [{\"n\": 1, \"t\": \"...\"}]} with exactly 1 item, ")
            append("t being the whole translated review, with \\n for a line break.")
        }
        return TranslatePrompt(system, "1. " + text.take(6_000))
    }
}
