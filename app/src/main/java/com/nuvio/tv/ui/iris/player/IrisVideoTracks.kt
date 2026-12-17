package com.nuvio.tv.ui.iris.player

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

/**
 * Les pistes VIDEO d'un fichier, pour les changer a la volee comme les pistes audio. Arc ne propose
 * pas ce choix ; on le pose a cote, sur le lecteur ExoPlayer d'Arc, sans toucher a son moteur : une
 * substitution de piste dans `trackSelectionParameters`, exactement ce qu'Arc fait pour l'audio.
 * Rare en pratique (la plupart des fichiers n'ont qu'une piste video, le Dolby Vision et son image
 * HDR10 de base vivent dans la MEME piste) ; la ligne n'apparait que s'il y en a au moins deux.
 */
internal class IrisVideoTrack(
    val group: Tracks.Group,
    val index: Int,
    val label: String,
    val detail: String?,
    val selected: Boolean
)

internal fun irisVideoTracks(player: ExoPlayer?, unsupported: String? = null): List<IrisVideoTrack> {
    val groups = player?.currentTracks?.groups.orEmpty().filter { it.type == C.TRACK_TYPE_VIDEO }
    return groups.flatMap { group ->
        (0 until group.length).map { i ->
            val f = group.getTrackFormat(i)
            val dv = f.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION || f.codecs.orEmpty().startsWith("dv")
            val hdr = when (f.colorInfo?.colorTransfer) {
                C.COLOR_TRANSFER_ST2084 -> "HDR10"
                C.COLOR_TRANSFER_HLG -> "HLG"
                else -> null
            }
            val codec = when (f.sampleMimeType) {
                MimeTypes.VIDEO_H265 -> "HEVC"
                MimeTypes.VIDEO_H264 -> "H.264"
                MimeTypes.VIDEO_AV1 -> "AV1"
                MimeTypes.VIDEO_VP9 -> "VP9"
                MimeTypes.VIDEO_DOLBY_VISION -> "HEVC"
                "video/wvc1" -> "VC-1"
                else -> null
            }
            val size = if (f.height > 0) "${f.height}p" else null
            val name = f.label?.takeIf { it.isNotBlank() }
            val label = listOfNotNull(name ?: size, if (dv) "Dolby Vision" else hdr)
                .joinToString(" · ").ifBlank { "#${i + 1}" }
            val detail = listOfNotNull(
                size.takeIf { name != null }, codec,
                f.bitrate.takeIf { it > 0 }?.let { String.format(Locale.FRANCE, "%.1f Mb/s", it / 1_000_000.0) },
                if (!group.isTrackSupported(i)) unsupported else null
            ).joinToString("  ·  ").ifBlank { null }
            IrisVideoTrack(group, i, label, detail, group.isTrackSelected(i))
        }
    }
}

internal fun selectIrisVideoTrack(player: ExoPlayer, track: IrisVideoTrack) {
    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
        .setOverrideForType(TrackSelectionOverride(track.group.mediaTrackGroup, track.index))
        .build()
}
