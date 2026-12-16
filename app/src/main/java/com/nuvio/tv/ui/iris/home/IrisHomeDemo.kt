package com.nuvio.tv.ui.iris.home

import com.nuvio.tv.ui.iris.IrisColors
import com.nuvio.tv.ui.iris.IrisIcons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * L'accueil d'Iris en DONNEES DE DEMONSTRATION : la maquette 01, telle qu'elle a ete validee.
 *
 * Ce n'est plus un ecran a part. C'est une SOURCE de donnees pour IrisHomeContent, le meme
 * ecran que l'accueil reel : ce qu'on valide ici est, au pixel pres, ce que l'utilisateur
 * aura avec son compte. Ouvert par « am start ... --ez irisPreview true », jamais en usage
 * normal -- ces donnees ne doivent jamais servir en production.
 */
private const val TMDB = "https://image.tmdb.org/t/p"

private fun demoHero(
    title: String, logo: String?, backdrop: String, year: String, genres: String, runtime: Int,
    synopsis: String, badges: List<Pair<String, Boolean>> = emptyList(), kind: IrisHeroKind = IrisHeroKind.MOVIE
) = IrisHeroModel(
    title = title, logo = logo, backdrop = backdrop,
    meta = listOf(year, genres, "${runtime / 60} h ${"%02d".format(runtime % 60)}"),
    badges = badges, synopsis = synopsis, kind = kind, runtimeMinutes = runtime
)

internal fun irisDemoHome(): IrisHomeModel {
    val dune = demoHero(
        "Dune : Deuxième partie", "$TMDB/w500/tzMKt98RSQFzQ3yuVqCEhAqcM3K.png",
        "$TMDB/w1280/f6ahdeUZPwUVirr86gcZ1QmiasQ.jpg", "2024", "Science-Fiction / Aventure", 165,
        "Le voyage mythique de Paul Atreides qui s'allie à Chani et aux Fremen dans sa quête de " +
            "vengeance envers les conspirateurs qui ont anéanti sa famille.",
        listOf("4K" to true, "Dolby Vision" to false, "Atmos" to false), IrisHeroKind.RESUME
    )
    fun other(title: String, image: String, year: String, genres: String, runtime: Int) =
        demoHero(title, null, "$TMDB/w1280/$image", year, genres, runtime, "")

    val resume = listOf(
        IrisCardModel("r0", "Dune : Deuxième partie", IrisCardKind.RESUME, dune,
            image = "$TMDB/w500/eZ239CUp1d6OryZEBPnO2n87gMG.jpg", subtitle = "1 h 12 sur 2 h 46", progress = 0.44f),
        IrisCardModel("r1", "Matrix", IrisCardKind.RESUME,
            other("Matrix", "tlm8UkiQsitc8rSuIAscQDCnP8d.jpg", "1999", "Science-Fiction / Action", 136)
                .copy(kind = IrisHeroKind.RESUME),
            image = "$TMDB/w500/tlm8UkiQsitc8rSuIAscQDCnP8d.jpg", subtitle = "Vu il y a 3 jours", progress = 1f),
        IrisCardModel("r2", "Le Seigneur des anneaux : La Communauté de l'anneau", IrisCardKind.RESUME,
            other("Le Seigneur des anneaux : La Communauté de l'anneau", "oiwc338EoBgS4sEI2ixAny4KQKg.jpg",
                "2001", "Fantastique / Aventure", 179).copy(kind = IrisHeroKind.RESUME),
            image = "$TMDB/w500/oiwc338EoBgS4sEI2ixAny4KQKg.jpg", subtitle = "2 h 14 sur 2 h 59", progress = 0.75f),
        IrisCardModel("r3", "La Guerre des étoiles", IrisCardKind.RESUME,
            other("La Guerre des étoiles", "zqkmTXzjkAgXmEWLRsY4UpTWCeo.jpg", "1977", "Science-Fiction / Aventure", 121),
            image = "$TMDB/w500/zqkmTXzjkAgXmEWLRsY4UpTWCeo.jpg", subtitle = "Nouveau")
    )
    val picks = listOf(
        "87MCmGEJHWg8cc1Ha0rUeEybBWG.jpg", "ygksy1vwcudJLscSD0tk6cLJiIQ.jpg", "9yjQAChzKS2kvPK8Ci7zoXbuIoq.jpg",
        "jVu8oo7wJutvTMKxxiL2xrzuEvw.jpg", "e0WY2Y5ED4KvAY1QXdroyMDHVwu.jpg", "6OEtkkzoyusZDm2uMJojlWZSLR9.jpg",
        "87MCmGEJHWg8cc1Ha0rUeEybBWG.jpg", "ygksy1vwcudJLscSD0tk6cLJiIQ.jpg"
    ).mapIndexed { index, image ->
        IrisCardModel("p$index", "Sélection ${index + 1}", IrisCardKind.RECO,
            other("Sélection ${index + 1}", image, "2023", "Drame", 118),
            image = "$TMDB/w500/$image", imageBias = -0.76f)
    }
    return IrisHomeModel(
        rows = listOf(
            IrisRowModel("resume", "Reprendre ma séance", resume),
            IrisRowModel("picks", "Parce que tu as regardé Dune", picks, seeAll = true),
            IrisRowModel("picks2", "Films cultes", picks.map { it.copy(key = "c" + it.key, kind = IrisCardKind.LANDSCAPE_TITLED) })
        ),
        spaceTitle = "Ton espace",
        space = listOf(
            IrisSpaceEntry("s0", IrisIcons.Resume, "Reprendre", "4 séances en cours", rowKey = "resume", tint = IrisColors.spaceOrange),
            IrisSpaceEntry("s1", IrisIcons.Calendar, "Le grand froid", "6 films · ambiance neige", tint = IrisColors.spaceCyan),
            IrisSpaceEntry("s2", IrisIcons.Layers, "Sagas & collections", "29 univers", tint = IrisColors.spaceViolet),
            IrisSpaceEntry("s3", IrisIcons.Bookmark, "Nouveautés", "3 depuis hier", tint = IrisColors.spaceYellow)
        )
    )
}

@Composable
fun IrisHomeDemoScreen() {
    val model = remember { irisDemoHome() }
    IrisHomeContent(model = model, actions = remember { IrisHomeActions() })
}
