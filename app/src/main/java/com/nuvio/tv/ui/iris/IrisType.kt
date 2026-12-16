package com.nuvio.tv.ui.iris

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalTextStyle
import com.nuvio.tv.R

/**
 * LA POLICE D'IRIS : Inter Display, en quatre fichiers STATIQUES (400, 500, 600, 700).
 *
 * POURQUOI PAS LA POLICE VARIABLE D'ARC. Mesure sur la capture du 14/12 : un titre de section
 * demande en 600 sortait avec exactement le meme trait que le synopsis en 400. La graisse de
 * la police variable n'etait pas appliquee, donc TOUT Iris etait en Regular -- boutons, titres,
 * cartes. C'etait le premier ecart avec la maquette, avant toute question de mesure. Un
 * fichier par graisse ne depend d'aucun mecanisme de variation : la graisse est dans le fichier.
 *
 * POURQUOI « DISPLAY ». La police variable d'Arc reste sur sa coupe de texte (axe optique a
 * 14), plus large et plus espacee ; la maquette est composee serre, c'est la coupe Display.
 */
val IrisFont = FontFamily(
    Font(R.font.iris_inter_regular, FontWeight.Normal),
    Font(R.font.iris_inter_medium, FontWeight.Medium),
    Font(R.font.iris_inter_semibold, FontWeight.SemiBold),
    Font(R.font.iris_inter_bold, FontWeight.Bold)
)

/**
 * Le style de base de tout texte d'Iris. A poser a la racine de chaque ecran d'Iris.
 *
 * Sans lui, un Text herite du style courant d'Arc : son interlettrage (jusqu'a 0,5 sp) et
 * son interligne. C'est ce qui ecartait les lettres du synopsis et de la barre du haut. Ici
 * l'interlettrage vaut zero sauf si le texte en demande un, et l'interligne est celui de la
 * police sauf si le texte en fixe un.
 */
@Composable
fun IrisText(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(
            fontFamily = IrisFont,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.sp,
            color = IrisColors.t1
        ),
        content = content
    )
}
