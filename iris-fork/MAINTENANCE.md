# IRIS — un fork maintenable d'Arc

## La philosophie (à respecter dans toute session de travail)

```
Nuvio TV (NuvioMedia)  →  Nuvio Arc (ysosrs123)  →  IRIS (iris-player-tv)
```

- IRIS est une application **personnelle**. Elle sera peut-être publiée sur GitHub, sans
  ambition commerciale ni obligation de maintenance envers une communauté.
- **IRIS est une interface posée sur Arc, pas un moteur de streaming indépendant.** Le moteur de
  lecture, les décodeurs, les addons, le debrid, la synchronisation, les correctifs de compatibilité
  et les performances viennent d'Arc. On ne les redéveloppe pas, on les récupère.
- Ce qui appartient à IRIS : l'identité visuelle, le design system, les écrans redessinés, la
  navigation, et quelques fonctions propres (lecture VFF/VFQ d'un lien, version recommandée,
  contrôle d'identité d'un fichier).
- **Objectif mesurable** : si Arc publie une grosse mise à jour, l'intégrer en une séance, sans
  reconstruire la moitié de l'application.
- Indépendant d'Arc et à garder ainsi : le paquet `com.nuvio.tv.test.iris`, la signature (keystore
  hors du dépôt), les releases et l'updater sur `iris-player-tv/iris`.

## Les règles de code qui en découlent

1. **Construire à côté, pas sur place.** Un écran Iris est un nouveau fichier dans `ui/iris/…`
   (interface) ou `core/iris/…` (logique), qui lit les données et appelle les actions d'Arc.
2. Dans un fichier d'Arc, on n'ajoute qu'un **aiguillage** (`if (IRIS_…_ENABLED) NotreBloc(…) else
   …code d'Arc intact…`) ou un **branchement** d'une ou deux lignes. Jamais de code d'Arc réécrit sur
   place quand un aiguillage suffit.
3. Ne pas supprimer le code d'Arc remplacé : il reste dans la branche `else`. Il continue de compiler,
   donc une intégration montre tout de suite si Arc a changé l'API qu'on utilise.
4. Chaque fichier d'Arc touché a sa ligne dans `ARC-PATCHES.md`, **dans le même commit**.
5. Pas de logique de lecture chez nous. Un besoin sur le moteur (buffer, décodeur, fréquence, piste)
   se signale à l'auteur d'Arc (en anglais, un problème par signalement) avant d'être contourné.
6. Les nouveaux textes vont dans `values/iris.xml` et `values-fr/iris.xml`, jamais dans les
   `strings.xml` d'Arc.

## L'état au 15/12/2026 (bilan d'architecture)

Mesuré sur `ARC_BASE` = `b5d115a` (Arc du 08/12) contre notre `main`, puis par une fusion d'essai
avec `arc/main` du 14/12 (`git merge-tree`, sans rien écrire).

**Ce qui va bien :**
- 32 fichiers neufs, tous à nous (`ui/iris/`, `core/iris/`, `Iris*.kt`), et 4 fichiers de tests.
  Arc ne les touchera jamais.
- Le paquet, la version et la signature passent par des options Gradle et la CI, pas par le code.
- Le lecteur, la pause, l'accueil, les paramètres sont des **aiguillages** : peu de lignes dans Arc.
- En 6 jours, Arc a changé **1 493 fichiers** (+66 781 / −22 952). La fusion d'essai ne donne que
  **9 fichiers Kotlin en conflit**, alors que 25 de nos fichiers Kotlin modifiés ont aussi bougé chez
  Arc. Git a absorbé les autres tout seul.

**Ce qui coûte :**
- **88 fichiers en conflit**, dont **74 sont des traductions** (`strings.xml`,
  `strings_error_cards.xml` × 37 langues). Cause : « Nuvio Arc » remplacé par « Nuvio Iris » à la main
  dans ~700 fichiers de ressources. Chaque fois qu'Arc touche une traduction, conflit.
- **5 images** en conflit (logo, bannière) : triviales, on garde les nôtres.
- **Trois réécritures sur place** concentrent le risque fonctionnel :
  `MetaDetailsScreen.kt` (458 lignes, 33 morceaux), `V2TopNavigation.kt` (370 lignes),
  `StreamScreen.kt` (142 lignes). Ce sont les écrans qu'Arc modifie le plus souvent.
- Le dépôt local était un clone superficiel sans lien vers Arc : aucun moyen de savoir d'où on
  partait. Corrigé par `UPSTREAM` et la remote `arc`.

**Verdict :** l'architecture est **adaptée** à la stratégie. Le principe « blocs neufs + aiguillages »
fonctionne et limite déjà les conflits de code à 9 fichiers. Le vrai frein est l'identité (le
renommage dans les traductions), puis trois écrans réécrits sur place.

## Rythme (décidé le 15/12/2026)

- **On ne suit pas Arc commit par commit.** On intègre quand une version apporte assez
  d'améliorations intéressantes (lecture, compatibilité, perfs, fonctions utiles).
- **Priorité actuelle : terminer et stabiliser l'interface d'IRIS.** Les ~200 commits d'Arc arrivés
  depuis le 08/12 attendent.
- La maintenance doit rester légère : **elle ne doit pas devenir un projet en soi.** Pas de refonte
  pour anticiper des conflits hypothétiques.

## Chantiers progressifs (par ordre de rentabilité, aucun n'est urgent)

1. ~~Renommage par superposition~~ **FAIT le 16/12/2026.** Les traductions et images d'Arc sont
   intactes ; le nom « Iris » est posé par-dessus dans `app/src/full/res/` (la variante `full` passe
   avant `main`), généré par `python3 iris-fork/identite/genere.py`. Règle : « Arc » → « Iris » ;
   exceptions dans `iris-fork/identite/manuel.json` (crédits gardés, 114 formulations réécrites à
   la main, chacune liée à l'empreinte du texte d'Arc d'origine). Le build échoue si la
   superposition n'est pas à jour. Une fusion d'Arc passe de 94 conflits à 13.
   **Ne jamais éditer un `values*/*.xml` d'Arc** : nos textes vont dans `values*/iris.xml`.
2. **Barre du haut, fiche, Sources** (`V2TopNavigation.kt`, `MetaDetailsScreen.kt`,
   `StreamScreen.kt`) : sortir ce qui est réécrit dans des blocs `ui/iris/…`, avec un aiguillage dans
   le fichier d'Arc remis à l'identique. **Uniquement quand on retravaille cet écran** pour une autre
   raison, jamais en refonte préventive.
3. **Un seul fichier d'interrupteurs** (`ui/iris/IrisFlags.kt`) qui regroupe les `IRIS_*_ENABLED`
   aujourd'hui dispersés dans 5 fichiers. Rôle : **le diagnostic** (« c'est Iris ou c'est Arc ? »).
   Ce n'est **pas** une seconde architecture à entretenir : la branche `else` est le code d'Arc tel
   qu'Arc le livre, on ne la teste pas et on ne la corrige pas. Si un écran d'Arc d'origine ne marche
   plus derrière un interrupteur coupé, ce n'est pas notre problème tant qu'Iris marche.

## Procédure d'intégration d'une mise à jour d'Arc

```bash
cd /home/ubuntu/iris
git remote add arc https://github.com/ysosrs123/NuvioTV-Fork   # une seule fois
git fetch arc main
. iris-fork/UPSTREAM                                            # charge ARC_BASE
git log --oneline $ARC_BASE..arc/main | less                    # ce qui arrive
git merge-tree --write-tree --name-only --no-messages HEAD arc/main   # conflits prévus, sans rien écrire
```

1. Lire les notes de version d'Arc et repérer ce qui touche nos fichiers (`ARC-PATCHES.md`).
2. **Point de restauration avant toute fusion** : `git tag avant-arc-<date> main && git push origin
   avant-arc-<date>`, et noter le numéro de la dernière release IRIS validée (l'APK reste
   téléchargeable : c'est le retour arrière sur la box).
3. Fusionner sur une branche **dédiée** `integration/arc-<date>`, jamais directement sur `main`
   (seul cas où on sort de `main`) : `git merge arc/main`.
4. Résoudre les conflits :
   - **fichiers d'Arc avec aiguillage** : prendre la version d'Arc, puis remettre notre aiguillage ;
   - **traductions et images d'Arc** : il n'y a plus de conflit. Après la fusion, lancer
     `python3 iris-fork/identite/genere.py` et commiter la superposition régénérée. Le script liste
     les textes « À RELIRE » : formulations écrites à la main dont Arc a changé l'original ;
     vérifier, puis mettre à jour `manuel.json` si la nouvelle phrase mérite une retouche ;
   - **réécritures** : partir de la version d'Arc et rejouer notre intention, pas l'inverse ;
   - **`CLAUDE.md`** : aujourd'hui le `.gitignore` d'Arc l'ignore, mais **rien ne garantit qu'Arc
     n'en suivra pas un un jour**. Avant la fusion : `git ls-tree arc/main CLAUDE.md`. S'il existe,
     garder le nôtre à la racine et ranger celui d'Arc ailleurs (ou l'inverse : nos règles dans
     `iris-fork/CLAUDE.md`, importé depuis la racine par une ligne `@iris-fork/CLAUDE.md`).
5. **Contrôle anti-écrasement** : `python3 iris-fork/verifie_fusion.py avant-arc-<date>`. Il vérifie
   que chaque ligne que nous avions ajoutée dans un fichier d'Arc existe toujours après la fusion.
   Une ligne signalée = un conflit résolu en prenant Arc qui a effacé une de nos intentions : la
   remettre (ou noter pourquoi elle n'a plus lieu d'être). Ne pas continuer tant qu'il signale.
6. Vérifier que nos blocs compilent contre la nouvelle API d'Arc (la CI le dit), build CI depuis la
   branche d'intégration, publication.
7. Validation ci-dessous, **y compris sur un vrai appareil**.
8. **Seulement après cette validation** : mettre à jour `UPSTREAM` (nouveau `ARC_BASE`) et
   `ARC-PATCHES.md` (refaire la colonne conflit), puis fusionner dans `main`. Si la validation
   échoue : on corrige sur la branche, ou on l'abandonne ; `main` et `UPSTREAM` n'ont pas bougé.

**Ne jamais faire `cherry-pick` au coup par coup** sauf pour un correctif urgent isolé : on perdrait le
lien avec l'historique d'Arc et la fusion suivante serait plus lourde. Un cherry-pick se note dans
`UPSTREAM` (commentaire).

## Validation après chaque intégration

Automatique (CI) :
- le build passe et les tests d'Arc retenus dans `pr-full-debug-build.yml` sont verts ;
- le paquet est `com.nuvio.tv.test.iris` et la signature est la nôtre (contrôlés par la CI) ;
- l'émulateur (`emulateur.yml`) refait ses captures : accueil, fiche film, fiche série, sources,
  lecteur et son menu « … », pause. À comparer aux captures de l'intégration précédente.

À la main, sur la box (c'est la télé qui valide, pas le build) :

| domaine | vérification |
|---|---|
| Lecture | un REMUX 4K DV (DV profil 8 dans le panneau de stats, 23,976 Hz, `tunnelled`), un fichier DTS avec du son, un animé |
| Lecteur Iris | chaque bouton ouvre son menu, piste audio et sous-titres changent vraiment, Retour referme dans l'ordre |
| Navigation | accueil → fiche → sources → lecture → retour, sans focus perdu |
| Synchronisation | « Continuer à regarder » à jour, progression reprise sur un autre appareil |
| Mise à jour | l'updater propose bien **nos** releases, pas celles d'Arc |
| Performances | diagnostics d'Arc (`Device UI diagnostics`) : jank et P95 du même ordre qu'avant |

Si une régression vient d'Arc et pas d'Iris (vérifiable en coupant l'interrupteur Iris concerné), on
la signale à l'auteur d'Arc au lieu de la corriger chez nous.
