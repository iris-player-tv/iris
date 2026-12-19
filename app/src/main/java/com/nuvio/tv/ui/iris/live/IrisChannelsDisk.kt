package com.nuvio.tv.ui.iris.live

import android.content.Context
import android.util.Log
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Les chaines de la derniere ouverture, gardees sur la box. Sans elles, relancer l'appli faisait
 * attendre la liste des addons puis les pages de la source (100 chaines par page, l'une apres
 * l'autre) avant de montrer quoi que ce soit. On ne garde que ce que le Live affiche et ce qu'il
 * faut pour demander le flux (identifiant, type) ; la source repond ensuite et remplace la liste.
 */
internal object IrisChannelsDisk {
    private const val FILE = "iris-live-channels.json"
    private const val TAG = "IrisLive"

    fun read(context: Context): List<MetaPreview>? = runCatching {
        val file = File(context.cacheDir, FILE)
        if (!file.exists()) return null
        val array = JSONArray(file.readText())
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val rawType = o.getString("type")
            MetaPreview(
                id = o.getString("id"),
                type = ContentType.fromString(rawType),
                rawType = rawType,
                name = o.getString("name"),
                poster = o.str("poster"),
                posterShape = PosterShape.fromString(o.str("shape")),
                background = o.str("background"),
                logo = o.str("logo"),
                description = o.str("description"),
                releaseInfo = o.str("releaseInfo"),
                imdbRating = null,
                genres = o.optJSONArray("genres")?.let { g -> List(g.length()) { g.getString(it) } }.orEmpty(),
                released = o.str("released"),
                rawPosterUrl = o.str("rawPoster")
            )
        }.takeIf { it.isNotEmpty() }
    }.onFailure { Log.w(TAG, "chaines gardees illisibles", it) }.getOrNull()

    fun write(context: Context, items: List<MetaPreview>) {
        runCatching {
            val array = JSONArray()
            for (item in items) {
                array.put(
                    JSONObject()
                        .put("id", item.id).put("type", item.rawType).put("name", item.name)
                        .putOpt("poster", item.poster).put("shape", item.posterShape.name)
                        .putOpt("background", item.background).putOpt("logo", item.logo)
                        .putOpt("description", item.description).putOpt("releaseInfo", item.releaseInfo)
                        .put("genres", JSONArray(item.genres))
                        .putOpt("released", item.released).putOpt("rawPoster", item.rawPosterUrl)
                )
            }
            val tmp = File(context.cacheDir, "$FILE.tmp")
            tmp.writeText(array.toString())
            tmp.renameTo(File(context.cacheDir, FILE))
        }.onFailure { Log.w(TAG, "chaines non gardees", it) }
    }

    private fun JSONObject.str(key: String): String? =
        if (isNull(key)) null else optString(key).ifEmpty { null }
}
