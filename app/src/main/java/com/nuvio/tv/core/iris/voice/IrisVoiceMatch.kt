package com.nuvio.tv.core.iris.voice

import java.text.Normalizer
import java.util.Locale

/**
 * A quel point un titre ressemble a ce qui a ete entendu, de 0 a 1. La reconnaissance coupe et ecrit
 * les noms a sa facon (« Jujutsu Kais, Zen ») : on compare sans espaces ni accents, puis au son.
 */
object IrisVoiceMatch {
    /** Au-dela, le titre est celui qu'on a dit. */
    const val SURE = 0.86f
    /** En dessous, ce n'est pas lui. */
    const val POSSIBLE = 0.66f

    private val MARKS = Regex("\\p{Mn}+")
    private val ARTICLE = Regex("""^(le|la|les|l|the|un|une|a)\s+""")

    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARKS, "").lowercase(Locale.ROOT)
            .replace("&", " et ").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun compact(folded: String) = folded.replace(ARTICLE, "").replace(" ", "")

    private fun sound(compact: String): String = compact
        .replace("ph", "f").replace("qu", "k").replace(Regex("c(?=[eiy])"), "s").replace("ch", "\$").replace("c", "k")
        .replace("\$", "ch").replace("y", "i").replace("z", "s").replace("ou", "u").replace("oo", "u").replace("w", "v")
        .replace(Regex("(?<![cs])h"), "").replace(Regex("(.)\\1+"), "$1")

    fun score(heard: String, title: String): Float {
        val a = compact(fold(heard))
        val b = compact(fold(title))
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (a == b) return 1f
        val sa = sound(a)
        val sb = sound(b)
        val bySound = if (sa.isEmpty() || sb.isEmpty()) 0f else ratio(sa, sb) * 0.97f
        return maxOf(ratio(a, b), bySound)
    }

    /** Le titre commence par les mots entendus (« Dune » → « Dune : Deuxieme partie »). */
    fun extends(heard: String, title: String): Boolean {
        val a = fold(heard).replace(ARTICLE, "")
        val b = fold(title).replace(ARTICLE, "")
        return a.length >= 3 && b.startsWith("$a ")
    }

    private fun ratio(a: String, b: String): Float = 1f - distance(a, b).toFloat() / maxOf(a.length, b.length)

    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                row[j] = minOf(previous[j] + 1, row[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = row
        }
        return previous[b.length]
    }
}
