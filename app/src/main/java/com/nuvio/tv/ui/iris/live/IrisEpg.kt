package com.nuvio.tv.ui.iris.live

import android.content.Context
import android.util.Log
import android.util.Xml
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser

/**
 * LE GUIDE DES PROGRAMMES DU LIVE.
 *
 * Les addons de chaines ne donnent aucun programme (TvVoo declare `epgProvider: false`). Le guide
 * vient de XML TV Fr (xmltvfr.fr), un service public et gratuit, celui qu'utilisent Kodi ou
 * TiviMate : environ 400 chaines accessibles en France, cinq jours de programmes, avec resume et
 * image de chaque emission.
 *
 * Le fichier compresse pese une dizaine de Mo. Il est lu AU FIL DE L'EAU, sans jamais etre
 * decompresse en entier. Le cache de la box garde tout ce que la source donne (environ 5 jours) et
 * n'est retelecharge que tous les 3 jours, ou plus tot s'il ne couvre plus le lendemain (decision
 * du 21/12). En memoire, seule la fenetre utile (2 h avant maintenant, 36 h apres) est chargee.
 * Parametres > General > Guide des programmes le retelecharge a la demande.
 */
data class IrisProgramme(
    val start: Long,
    val stop: Long,
    val title: String,
    val subtitle: String?,
    val description: String?,
    val category: String?,
    val image: String?
)

class IrisEpgData(
    val fetchedAt: Long,
    /** Identifiant XMLTV -> noms affiches (« TF1 », « beIN SPORTS 1 »). */
    val channels: Map<String, List<String>>,
    /** Identifiant XMLTV -> programmes, tries par heure de debut. */
    val programmes: Map<String, List<IrisProgramme>>,
    /** La fin de la derniere emission gardee (dans le fichier, pas seulement en memoire). */
    val until: Long = programmes.values.maxOfOrNull { list -> list.lastOrNull()?.stop ?: 0L } ?: 0L
) {
    /** Cle normalisee (« beinsports1 ») -> identifiant XMLTV, les chaines « .fr » d'abord. */
    val index: Map<String, String> by lazy {
        val out = HashMap<String, String>()
        val ordered = channels.keys.sortedBy { if (it.endsWith(".fr", ignoreCase = true)) 0 else 1 }
        for (id in ordered) {
            val keys = channels[id].orEmpty() + id.substringBeforeLast('.')
            for (name in keys) {
                val key = epgKey(name)
                if (key.isNotEmpty()) out.putIfAbsent(key, id)
            }
        }
        out
    }

    /** L'emission en cours et la suivante d'une chaine XMLTV. */
    fun nowNext(epgId: String, now: Long): Pair<IrisProgramme?, IrisProgramme?> {
        val list = programmes[epgId] ?: return null to null
        val at = list.indexOfFirst { it.stop > now }
        if (at < 0) return null to null
        val first = list[at]
        return if (first.start <= now) first to list.getOrNull(at + 1) else null to first
    }
}

/** « beIN SPORTS 1 » -> « beinsports1 » ; « Canal+ Cinéma » -> « canalpluscinema ». */
internal fun epgKey(name: String): String {
    // Appelee des milliers de fois a l'ouverture du Live : lettre a lettre, sans expression reguliere.
    val lower = name.lowercase(Locale.ROOT)
    val plain = if (lower.all { it.code < 128 }) lower else Normalizer.normalize(lower, Normalizer.Form.NFD)
    return buildString(plain.length + 4) {
        for (c in plain) when {
            c in 'a'..'z' || c in '0'..'9' -> append(c)
            c == '+' -> append("plus")
            c == '&' -> append("et")
        }
    }
}

internal object IrisEpg {
    private const val TAG = "IrisEpg"
    private const val URL = "https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz"
    private const val FILE = "iris-epg-v1.bin"
    private const val VERSION = 1
    private const val HOUR = 60 * 60 * 1000L
    private const val MAX_AGE_MS = 72 * HOUR
    /** Moins que ca devant soi : on retelecharge sans attendre les 3 jours. */
    private const val MIN_AHEAD_MS = 24 * HOUR
    private const val BEFORE_MS = 2 * HOUR
    /** Garde dans le fichier : tout ce que la source donne (elle en donne 5 jours). */
    private const val FILE_AFTER_MS = 7 * 24 * HOUR
    /** Charge en memoire : de quoi remplir le Live et son guide. */
    private const val MEMORY_AFTER_MS = 36 * HOUR
    /** La fenetre en memoire est refaite depuis le fichier au-dela : il reste toujours 24 h devant soi. */
    private const val WINDOW_MAX_AGE_MS = 12 * HOUR
    private const val DESCRIPTION_MAX = 420

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val mutex = Mutex()
    @Volatile private var memory: IrisEpgData? = null
    /** Quand la fenetre en memoire a ete decoupee. L'appli reste des jours en veille sur la box. */
    @Volatile private var memoryAt = 0L
    /** Le telechargement ne depend pas de l'ecran : quitter le Live ou les Parametres ne l'arrete pas. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    internal fun windowIsGood(cutAt: Long, now: Long): Boolean = now - cutAt in 0 until WINDOW_MAX_AGE_MS

    /** Ce que la page Parametres affiche : date du guide, telechargement en cours, echec. */
    data class Status(val fetchedAt: Long? = null, val busy: Boolean = false, val failed: Boolean = false)
    private val _status = kotlinx.coroutines.flow.MutableStateFlow(Status())
    val status: kotlinx.coroutines.flow.StateFlow<Status> = _status

    /** Ce qu'on a deja, sans reseau : la memoire, sinon le fichier du cache. */
    suspend fun cached(context: Context): IrisEpgData? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val have = memory
        (have?.takeIf { windowIsGood(memoryAt, now) }
            ?: runCatching { read(File(context.cacheDir, FILE), now) }.getOrNull()?.also { memory = it; memoryAt = now }
            ?: have)
            ?.also { data -> _status.value = _status.value.copy(fetchedAt = data.fetchedAt) }
    }

    /** Le guide a jour : retelecharge s'il a plus de 3 jours ou ne couvre plus le lendemain. */
    suspend fun fresh(context: Context, force: Boolean = false): IrisEpgData? {
        val app = context.applicationContext
        return scope.async { update(app, force) }.await()
    }

    private suspend fun update(context: Context, force: Boolean): IrisEpgData? = mutex.withLock {
        val have = cached(context)
        val now = System.currentTimeMillis()
        if (!force && have != null && now - have.fetchedAt < MAX_AGE_MS && have.until - now > MIN_AHEAD_MS) return@withLock have
        _status.value = _status.value.copy(busy = true, failed = false)
        val fetched = withContext(Dispatchers.IO) {
            runCatching { download(now) }.onFailure { Log.w(TAG, "guide indisponible", it) }.getOrNull()
        }
        if (fetched == null || fetched.programmes.isEmpty()) {
            _status.value = _status.value.copy(busy = false, failed = true)
            return@withLock have
        }
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(context.cacheDir, "$FILE.tmp")
                write(tmp, fetched)
                tmp.renameTo(File(context.cacheDir, FILE))
            }.onFailure { Log.w(TAG, "cache du guide non ecrit", it) }
        }
        // En memoire : la fenetre utile seulement (le fichier garde tout).
        val kept = window(fetched, now)
        memory = kept
        memoryAt = now
        _status.value = Status(fetchedAt = fetched.fetchedAt)
        kept
    }

    private fun window(data: IrisEpgData, now: Long): IrisEpgData {
        val from = now - BEFORE_MS
        val to = now + MEMORY_AFTER_MS
        val programmes = data.programmes.mapValues { (_, list) -> list.filter { it.stop > from && it.start < to } }
            .filterValues { it.isNotEmpty() }
        return IrisEpgData(data.fetchedAt, data.channels, programmes, data.until)
    }

    private fun download(now: Long): IrisEpgData? {
        val request = Request.Builder().url(URL).header("User-Agent", "IRIS-TV").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            return parse(GZIPInputStream(BufferedInputStream(body.byteStream(), 64 * 1024)), now)
        }
    }

    /**
     * « 20261216211000 +0100 » -> millisecondes. Calcul direct : 230 000 dates par fichier, un
     * SimpleDateFormat y passerait plusieurs secondes sur une box.
     */
    internal fun time(raw: String?): Long? {
        val s = raw?.trim() ?: return null
        if (s.length < 14) return null
        fun num(from: Int, to: Int): Int? = s.substring(from, to).toIntOrNull()
        val year = num(0, 4) ?: return null
        val month = num(4, 6) ?: return null
        val day = num(6, 8) ?: return null
        val hour = num(8, 10) ?: return null
        val minute = num(10, 12) ?: return null
        val second = num(12, 14) ?: return null
        val zone = s.substring(14).trim()
        val offsetSeconds = if (zone.length >= 5 && (zone[0] == '+' || zone[0] == '-')) {
            val h = zone.substring(1, 3).toIntOrNull() ?: 0
            val m = zone.substring(3, 5).toIntOrNull() ?: 0
            (if (zone[0] == '-') -1 else 1) * (h * 3600 + m * 60)
        } else 0
        val local = runCatching {
            java.time.LocalDateTime.of(year, month, day, hour, minute, second)
        }.getOrNull() ?: return null
        return (local.toEpochSecond(java.time.ZoneOffset.UTC) - offsetSeconds) * 1000L
    }

    /** Lecture au fil de l'eau : seules les chaines et la fenetre utile sont gardees. */
    internal fun parse(input: InputStream, now: Long): IrisEpgData {
        val from = now - BEFORE_MS
        val until = now + FILE_AFTER_MS
        val channels = LinkedHashMap<String, MutableList<String>>()
        val programmes = HashMap<String, MutableList<IrisProgramme>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var channelId: String? = null
        var progChannel: String? = null
        var progStart = 0L
        var progStop = 0L
        var keep = false
        var title: String? = null
        var subtitle: String? = null
        var description: String? = null
        var category: String? = null
        var image: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> {
                        channelId = parser.getAttributeValue(null, "id")
                        if (channelId != null) channels.getOrPut(channelId) { ArrayList(2) }
                    }
                    "display-name" -> {
                        val cid = channelId
                        if (cid != null && progChannel == null) {
                            val name = parser.nextText().trim()
                            if (name.isNotEmpty()) channels[cid]?.add(name)
                        }
                    }
                    "programme" -> {
                        progChannel = parser.getAttributeValue(null, "channel")
                        val start = time(parser.getAttributeValue(null, "start"))
                        val stop = time(parser.getAttributeValue(null, "stop"))
                        keep = progChannel != null && start != null && stop != null && stop > from && start < until
                        progStart = start ?: 0L
                        progStop = stop ?: 0L
                        title = null; subtitle = null; description = null; category = null; image = null
                    }
                    "title" -> if (keep && title == null) title = parser.nextText().trim()
                    "sub-title" -> if (keep && subtitle == null) subtitle = parser.nextText().trim().takeIf { it.isNotEmpty() }
                    "desc" -> if (keep && description == null) {
                        description = parser.nextText().trim().takeIf { it.isNotEmpty() }?.let {
                            if (it.length <= DESCRIPTION_MAX) it else it.take(DESCRIPTION_MAX).substringBeforeLast(' ') + "…"
                        }
                    }
                    "category" -> if (keep && category == null) category = parser.nextText().trim().takeIf { it.isNotEmpty() }
                    "icon" -> if (keep && image == null && progChannel != null) {
                        image = parser.getAttributeValue(null, "src")?.let(::secureImage)
                    }
                }
            } else if (event == XmlPullParser.END_TAG) {
                when (parser.name) {
                    "channel" -> channelId = null
                    "programme" -> {
                        val id = progChannel
                        val name = title
                        if (keep && id != null && !name.isNullOrEmpty()) {
                            programmes.getOrPut(id) { ArrayList() }.add(
                                IrisProgramme(progStart, progStop, name, subtitle, description, category, image)
                            )
                        }
                        progChannel = null
                        keep = false
                    }
                }
            }
            event = parser.next()
        }
        programmes.values.forEach { list -> list.sortBy { it.start } }
        return IrisEpgData(now, channels, programmes)
    }

    /** Les images de SFR sont annoncees en http ; le meme serveur les sert en https. */
    private fun secureImage(url: String): String? = when {
        url.startsWith("https://") -> url
        url.startsWith("http://static-cdn.tv.sfr.net/") -> "https://" + url.removePrefix("http://")
        url.startsWith("http://") -> url
        else -> null
    }

    private fun DataOutputStream.writeText(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeUTF(value)
    }

    private fun DataInputStream.readText(): String? = if (readBoolean()) readUTF() else null

    private fun write(file: File, data: IrisEpgData) {
        DataOutputStream(BufferedOutputStream(FileOutputStream(file), 64 * 1024)).use { out ->
            out.writeInt(VERSION)
            out.writeLong(data.fetchedAt)
            out.writeInt(data.channels.size)
            data.channels.forEach { (id, names) ->
                out.writeUTF(id)
                out.writeInt(names.size)
                names.forEach(out::writeUTF)
            }
            out.writeInt(data.programmes.size)
            data.programmes.forEach { (id, list) ->
                out.writeUTF(id)
                out.writeInt(list.size)
                list.forEach { p ->
                    out.writeLong(p.start)
                    out.writeLong(p.stop)
                    out.writeUTF(p.title)
                    out.writeText(p.subtitle)
                    out.writeText(p.description)
                    out.writeText(p.category)
                    out.writeText(p.image)
                }
            }
        }
    }

    private fun read(file: File, now: Long): IrisEpgData? {
        if (!file.exists()) return null
        val from = now - BEFORE_MS
        val to = now + MEMORY_AFTER_MS
        var lastStop = 0L
        DataInputStream(BufferedInputStream(FileInputStream(file), 64 * 1024)).use { input ->
            if (input.readInt() != VERSION) return null
            val fetchedAt = input.readLong()
            val channels = LinkedHashMap<String, List<String>>()
            repeat(input.readInt()) {
                val id = input.readUTF()
                channels[id] = List(input.readInt()) { input.readUTF() }
            }
            val programmes = HashMap<String, List<IrisProgramme>>()
            repeat(input.readInt()) {
                val id = input.readUTF()
                // Tout est lu (le format n'a pas d'index), seule la fenetre utile est gardee.
                val kept = ArrayList<IrisProgramme>()
                repeat(input.readInt()) {
                    val p = IrisProgramme(
                        start = input.readLong(),
                        stop = input.readLong(),
                        title = input.readUTF(),
                        subtitle = input.readText(),
                        description = input.readText(),
                        category = input.readText(),
                        image = input.readText()
                    )
                    if (p.stop > lastStop) lastStop = p.stop
                    if (p.stop > from && p.start < to) kept += p
                }
                if (kept.isNotEmpty()) programmes[id] = kept
            }
            return IrisEpgData(fetchedAt, channels, programmes, lastStop)
        }
    }
}
