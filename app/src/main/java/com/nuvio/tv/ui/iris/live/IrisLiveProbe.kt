package com.nuvio.tv.ui.iris.live

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * TESTER UN LIEN DE CHAINE AVANT DE LE DONNER AU LECTEUR (16/12).
 *
 * La source donne 2 a 4 liens par chaine, et selon la chaine certains repondent 403 (ou 502, ou
 * rien) pendant que les autres marchent. Mesure sur 30 chaines le 16/12 : beIN Sports 1 et Arte
 * ont leurs deux PREMIERS liens en 403 et les deux suivants bons ; Canal+, RMC Sport, France 2…
 * l'inverse. Prendre toujours le premier donnait donc des 403 sur des chaines qui marchent.
 *
 * Le test lit le debut de la playlist, avec l'identite du lecteur ; sur un 403 / 428 il reessaie
 * avec celle que le lecteur prend dans ce cas (meme regle que lui), pour ne pas ecarter un lien
 * qu'il aurait su lire.
 */
internal object IrisLiveProbe {
    /** Les identites du lecteur : navigateur d'abord, puis la sienne quand l'hote refuse. */
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
    private const val PLAYER_UA = "NuvioPlayer/1.0"
    private const val PEEK_BYTES = 1024L

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .build()

    /** Vrai si le lien repond et donne bien une playlist (ou un flux, pour un lien direct). */
    suspend fun works(url: String, headers: Map<String, String>?): Boolean = withContext(Dispatchers.IO) {
        val given = headers.orEmpty()
        val ownUa = given.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
        when (val first = attempt(url, given, ownUa ?: BROWSER_UA)) {
            403, 428 -> if (ownUa == null) attempt(url, given, PLAYER_UA) == OK else false
            else -> first == OK
        }
    }

    private const val OK = 200

    /** Le code HTTP, ramene a [OK] quand le contenu est lisible ; -1 = pas de reponse. */
    private fun attempt(url: String, headers: Map<String, String>, ua: String): Int = runCatching {
        val request = Request.Builder().url(url).apply {
            headers.forEach { (key, value) -> if (!key.equals("User-Agent", ignoreCase = true)) header(key, value) }
            header("User-Agent", ua)
        }.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use response.code
            val type = response.header("Content-Type").orEmpty().lowercase()
            val head = response.peekBody(PEEK_BYTES).string()
            val playlist = "mpegurl" in type || ".m3u8" in url.substringBefore('?').lowercase()
            // Une playlist vide ou une page d'erreur servie en 200 ne compte pas.
            if (playlist && !head.trimStart().startsWith("#EXTM3U")) -2 else OK
        }
    }.getOrDefault(-1)
}
