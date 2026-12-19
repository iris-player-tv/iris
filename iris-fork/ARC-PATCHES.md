# Fichiers d'Arc modifiés par IRIS

Registre tenu à la main. **Toute modification d'un fichier d'Arc ajoute ou met à jour sa ligne ici,
dans le même commit.** Un fichier d'Arc absent de ce registre ne doit pas différer de `ARC_BASE`.

Pour le vérifier : `git diff --name-status $ARC_BASE HEAD | awk '$1=="M"'` (voir `UPSTREAM`).

Légende du **type** de modification :
- **aiguillage** : un `if (IRIS_…_ENABLED)` qui appelle notre bloc à la place de celui d'Arc. Peu de lignes, se rejoue facilement.
- **défaut** : une valeur par défaut d'Arc changée pour Iris. Une ligne, se rejoue facilement.
- **branchement** : un appel ajouté vers `core/iris` ou `ui/iris`, ou une donnée exposée pour nous.
- **réécriture** : du code d'Arc modifié sur place. C'est **ce qu'il faut faire disparaître** progressivement.

**Conflit au 15/12** = le fichier est en conflit dans une fusion d'essai avec `arc/main` du 14/12
(`git merge-tree`, rien d'écrit). Mesure à refaire à chaque intégration.

## Intégration du 16/12 (`arc/main` 0a1a57708, 1.2.0-arc.6.1) — branche `integration/arc-2026-12-16`
13 fichiers en conflit, tous résolus en partant de la version d'Arc et en y reposant notre intention.
`verifie_fusion.py` signale 15 lignes, toutes **réécrites volontairement** sous une autre forme :
les défauts d'apparence (repassés dans la nouvelle structure d'Arc), la typographie du synopsis
(`bodyStyle`), les couleurs ambre du QR (nouveau format `LinearGradientShader`), le rail de saisons
(qui reçoit le `dismissReturnEpisodeFocus()` qu'Arc a ajouté au sien). Traductions : 12 627 écarts
de rendu, **tous** sur des textes qu'Arc a lui-même changés, aucun texte manuel à relire.
**Piège évité** : les migrations « premier lancement après mise à jour » d'Arc (`UiDefaultsUpgrade`,
`AppearanceTidyUpgrade`) auraient écrit thème GLASS → Silver et style Cinematic Glass sur une box
Iris. Neutralisées (voir `ThemeDataStore.kt` et `V2AppearancePreferenceStore.kt`).
Tests d'Arc qui échoueraient désormais sur nos défauts, hors de la sélection lancée par la CI :
`V2AppearancePreferenceStoreTest`, `UiDefaultsUpgradeTest`, `BackupAppearanceDefaultsTest`,
`MemberAccessRepositoryTest` (aperçu Supporter+ par défaut).

## Code Kotlin

| fichier (sous `app/src/main/java/com/nuvio/tv/`) | lignes | type | pourquoi | conflit au 15/12 |
|---|---|---|---|---|
| `ui/screens/detail/MetaDetailsScreen.kt` | 458 | **réécriture** + aiguillage | Fiche : premier écran Iris, onglets, épisodes, voiles (maquette 02) ; **hero épinglé** (`LocalPinnableContainer.pin()`) pour ne plus le recomposer en remontant des épisodes (17/12) ; nom de saga et film ouvert passés à `CollectionSection` (17/12) ; onglet « Notes » retiré en Iris, les notes sont déjà sur les cartes d'épisode (17/12) | **oui** |
| `ui/v2/navigation/V2TopNavigation.kt` | 371 | **réécriture** | Barre du haut redessinée (logo, onglets, échelle) ; Bibliothèque en plein écran | non |
| `ui/screens/stream/StreamScreen.kt` | 143 | aiguillage + réécriture | Page Sources Iris (maquettes 09 et 10), mode Cinéma / Précision mémorisé ; lignes d'un autre titre signalées | non |
| `MainActivity.kt` | 76 | branchement | Intro, pack d'apparence, extras de l'émulateur (`irisPlayerUrl`, `irisPauseOverlay`) ; **densité d'Arc alignée sur l'échelle d'Iris** (`irisArcDensityPercent` : le manuel ne grossit plus sous 100 %, plus de plancher à 72 %, la Taille Iris s'applique aussi aux écrans d'Arc, 17/12) ; **onglets** (`navigateToDrawerRoute`, 18/12) : depuis un autre onglet, on reprend l'onglet là où on l'a laissé (fiche comprise) ; un appui sur l'onglet où l'on est déjà ramène à sa page racine | **oui** |
| `ui/screens/detail/MoreLikeThisSection.kt` | 65 | réécriture | Rangée « Similaires » au format de la maquette 02 ; image de La Régie au logo québécois → fond + bon logo (`IrisLogoGuard`, 17/12) | non |
| `ui/screens/detail/CastSection.kt` | 36 | aiguillage | Distribution : portraits arrondis + rubriques « Équipe » / « Avec » (`IrisPersonCard`, maquette validée le 17/12) ; focus et retours d'Arc intacts | non |
| `ui/screens/detail/CollectionSection.kt` | 133 | aiguillage | Saga : en-tête nom + « n films · n vus » + barre, cartes paysage numérotées, ✓, « CE FILM », logo TMDB (`IrisLogoGuard.fetchLogo`) — maquette validée le 17/12 | non |
| `ui/screens/detail/TrailerSection.kt` | 48 | aiguillage | Bandes-annonces : VF puis VOST, vignette 16:9 + ▶ doré, pastille de langue (`IrisTrailerCard`, maquette validée le 17/12) | non |
| `ui/screens/detail/CommentsSection.kt` | 49 | aiguillage | Avis : en-tête « Avis » + cartes IRIS (`IrisCommentCard`), révélations masquées ; le lecteur d'avis reste celui d'Arc (17/12) ; dans le lecteur, OK traduit l'avis en français via la clé d'IA des sous-titres (`IrisCommentTranslator`, 18/12) | non |
| `data/repository/TraktCommentsService.kt` | 60 | aiguillage | Avis en français d'abord (`?language=fr`, `IRIS_COMMENTS_FRENCH_FIRST`) ; requête factorisée dans `requestComments` (18/12) | non |
| `data/remote/api/TraktApi.kt` | 6 | ajout | Paramètre `language` optionnel sur les 3 appels d'avis (18/12) | non |
| `data/remote/dto/trakt/TraktCommentsDtos.kt` · `domain/model/TraktCommentReview.kt` | 4 | ajout | Champ `language` de l'avis (18/12) | non |
| `ui/screens/detail/ParentalGuideSection.kt` | 30 | aiguillage | Guide parental : cartes à jauge 3 crans (`IrisParentalCard`), rubrique en capitales or (17/12) | non |
| `ui/screens/detail/CompanyLogosSection.kt` | 29 | aiguillage | Production / Chaîne : tuiles claires IRIS, logo d'origine, nom dessous (`IrisCompanyTile`) ; focus et retours d'Arc conservés (17/12) | non |
| `ui/screens/player/PlayerScreen.kt` | 67 | aiguillage | Contrôles Iris, écran de pause Iris, Retour des menus, style de la barre ; bloc fréquence / résolution du coin haut droit masqué sauf avertissement (16/12) | non |
| `ui/navigation/NuvioNavHost.kt` | 153 | branchement + aiguillage | Routes Iris (accueil, univers, saga, Ce soir, direct, paramètres), actions du hero ; Recherche Iris (`IRIS_SEARCH_ENABLED`) avec Demande à Scout ; **Bibliothèque Iris** (maquette 12) à la place de celle d'Arc, gardée sur la route morte `arc_library` (15/12) ; **Live Iris** (maquette 14), OK lance le flux sans page des sources ; **zapping CH+ / CH-** : le lecteur est enveloppé d'un `Box` qui donne ces touches à `IrisZap` quand une chaîne du Live joue, + bandeau `IrisZapBanner` (16/12) ; **relance auto d'un direct coupé** : `IrisLiveWatchdog` posé à côté du bandeau, lit l'état du lecteur et le remplace par la même navigation que le zapping (17/12) | non |
| `ui/screens/detail/HeroSection.kt` | 50 | aiguillage | Le hero de fiche devient `IrisDetailHero` | **oui** |
| `ui/screens/detail/MetaDetailsViewModel.kt` | 66 | branchement | Version recommandée, contrôle d'identité du fichier, genre du titre pour « Mes préférences » ; onglet Saga chargé même quand l'enrichissement TMDB est coupé (19/12) | non |
| `core/stream/PrefetchSelectionSupplier.kt` | 58 | branchement | Lecture VFF/VFQ/VOSTFR d'un lien, préférence de langue (et préférences par genre) ; contrôle d'identité ; « aucun lien » | non |
| `ui/screens/stream/StreamScreenViewModel.kt` | 21 | branchement | Genre du titre (film / série / animé) pour « Mes préférences » ; titre attendu (contrôle d'identité) | non |
| `ui/screens/player/PlayerRuntimeControllerStreams.kt` | 9 | branchement | Épisode suivant : contrôle d'identité (saison / épisode) | `À VÉRIFIER` |
| `ui/screens/settings/UiDiagnosticsSettingsRow.kt` | 3 | branchement | Ligne « Iris intro » : fichier choisi (4K60 / 1080p) et chemin de rendu | non |
| `ui/v2/components/V2Wordmark.kt` | 34 | réécriture | Logo Iris (pack v2) | non |
| `data/local/V2AppearancePreferenceStore.kt` | 30 | défaut + branchement | Défauts d'apparence Iris (Pure Black, navigation en haut, Frost Clear, taille de l'interface), sans écraser un réglage existant. **16/12** : les migrations d'Arc (`keepPreviousDefaults`, `keepOlderBackupLook`, `backupDefaults`) écrivent Pure Black au lieu de Cinematic/Liquid Glass ; `startOnClear` neutralisé ; focus Glow et verre accent gardés (anciens défauts d'Arc = rendu validé sur la télé) | **oui** |
| `ui/screens/library/LibraryScreen.kt` | 19 | branchement | Calendrier depuis la bibliothèque | non |
| `ui/screens/home/HomeScreen.kt` | 16 | aiguillage | L'accueil devient `IrisHomeRoute` | non |
| `ui/screens/account/AuthQrSignInScreen.kt` | 14 | réécriture | Restes de la marque Arc | **oui** |
| `ui/screens/settings/V2PreferenceControls.kt` | 13 | branchement | Réglages Iris (langue, apparence) ; ajustement fin de l'échelle par pas de **1** au lieu de 2 (17/12) | non |
| `ui/components/Synopsis.kt` | 12 | réécriture | Proportions de la maquette 02 (16/12 : reposées sur la mesure de texte d'Arc, variable locale `bodyStyle`) | **oui** |
| `core/stream/SourcePrefetchSignal.kt` | 14 | branchement | Signal de version recommandée ; « aucun lien » pour « Me prévenir » | non |
| `domain/model/CustomThemeColors.kt` | 11 | défaut | Couleurs Iris | non |
| `domain/model/LandscapePosterScope.kt` | 10 | défaut | Cartes paysage par défaut | non |
| `domain/model/V2Appearance.kt` | 10 | défaut | Apparence Iris (halo, bordures, taille de l'interface) | **oui** |
| `data/repository/TraktAuthService.kt` | 8 | réécriture | Connexion Trakt PKCE sans secret | non |
| `ui/screens/detail/DetailContentInsets.kt` | 7 | défaut | Marges de la fiche Iris | non |
| `ui/theme/Theme.kt` | 7 | branchement | Thème Iris (dont la taille de l'interface) | non |
| `ui/screens/settings/SettingsScreen.kt` | 6 | aiguillage | Page de paramètres Iris (maquette 13) | non |
| `ui/navigation/Screen.kt` | 14 | branchement | Déclaration des routes Iris (dont `iris_saga/{sagaKey}`, `iris_tonight/{envie}`) | non |
| `core/scout/ScoutPicksFinder.kt` | 4 | branchement | `discoverMovies` : le moteur de Scout pour les films de « Ce soir » (maquettes 15/16) | non |
| `domain/model/ThemeAccess.kt` | 4 | défaut | Thème Iris accessible | **oui** |
| `data/local/ThemeDataStore.kt` | 2 | défaut | **16/12** : la migration d'Arc n'écrit plus le thème GLASS (qui serait ensuite passé en Silver) : sans thème, Iris garde son doré | — |
| `core/player/AutoPlaySelection.kt` | 9 | branchement | Version recommandée sans lecture automatique ; contrôle d'identité (un lien d'un autre titre n'est pas lancé) | non |
| `ui/screens/detail/MetaDetailsUiState.kt` | 2 | branchement | Champ exposé à la fiche Iris | non |
| `data/local/LayoutPreferenceDataStore.kt` | 2 | défaut | Cartes paysage par défaut | non |
| `data/local/ScoutStore.kt` | 9 | défaut | Scout : onglet du menu, rangées d'accueil et « Comment c'était ? » éteints par défaut (`IRIS_SCOUT_EXTRAS_DEFAULT`, 15/12), sauf « Parce que vous avez regardé » qui reste allumée | à voir |
| `ui/screens/settings/ThemeSettingsScreen.kt` | 2 | branchement | Entrée apparence Iris, et sa place dans `AppearanceV2ItemOrder` (16/12 : manquait, `AppearanceItemOrderTest` d'Arc l'aurait vu) | **oui** |
| `ui/screens/home/ModernHomeModels.kt` | 1 | défaut | Suffixe de type retiré | non |
| `NuvioApplication.kt` | 1 | branchement | Chargement des préférences de langue Iris | non |
| `app/src/full/…/updater/UpdateViewModel.kt` | 7 | réécriture | Mise à jour proposée au lancement | non |
| `app/src/full/…/core/build/AppFeaturePolicy.kt` | 3 | défaut | **16/12** : `supportNuvioEnabled = false`, l'interrupteur prévu par Arc : aucun écran de soutien ni d'abonnement | — |
| `data/repository/MemberAccessRepository.kt` | 4 | défaut | **16/12** : sans choix dans le menu Debug, l'aperçu Supporter+ d'Arc est actif → thèmes, fonds et avatars ouverts | — |
| `ui/screens/settings/LicensesAttributionsScreen.kt` | 6 | ajout | **16/12** : attribution fanart.tv (CC BY 3.0) pour les logos de sagas de l'Univers | — |
| `app/build.gradle.kts` | 2 | ajout | **16/12** : `FANART_API_KEY` lue dans `local.properties` (vide = noms de sagas en texte) | — |
| `app/build.gradle.kts` | 9 | ajout | **17/12** : `-PirisMinify=true` passe la version debug d'Iris par R8 (règles de la release d'Arc) : fluidité de l'accueil | — |
| `ui/screens/settings/AboutScreen.kt` | 1 | branchement | **17/12** : la ligne de crédits d'« À propos » lit `iris_about_credits` (merci Nuvio et Arc, fait par Le J) | non |
| `app/src/full/…/updater/ApkInstaller.kt` | 4 | ajout | **17/12** : la session d'installation reçoit le nom et l'icône de l'appli (`setAppLabel`/`setAppIcon`, dans des `runCatching`) → plus de « com.nuvio.tv.NuvioApplication » sur l'écran « Application installée » | non |
| `ui/screens/player/PlayerScreen.kt` (pastille miniatures) | 3 | aiguillage | **17/12** : `SeekThumbnailProgressHint` reçoit `covered = IRIS_PLAYER_ENABLED || …` → la pastille « Miniatures x % » ne s'affiche plus, l'écran reste allumé pendant la génération en pause | oui, si Arc retouche cet appel |
| `core/player/thumbnail/MemoryGovernor.kt` | 3 | aiguillage | **17/12, essai** : `fullLimits()` vrai aussi pour un processus 32 bits sur une box 4 Go (`IRIS_THUMBS_STRONG_32BIT_4GB`) → miniatures 4K pendant la lecture sur la G2 ; les autres garde-fous mémoire d'Arc restent | oui, si Arc retouche `fullLimits` |
| `ui/screens/player/PauseOnTimeline.kt` + `SeekThumbnailPane.kt` | 4 | ajout | **17/12** : paramètre `awaitingOk` de `thumbnailPositionMs` (vrai en mode `SeekingMode.CONFIRM`) → la miniature du repère reste jusqu'à OK au lieu de disparaître au relâchement ; test dans `PauseOnTimelineTest` ; en attente du OK, **la bande entière reste** au lieu de se réduire à une image (17/12) | oui, si Arc retouche `thumbnailPositionMs` |

Les tests d'Arc ajustés : `AppRootRoutesTest`, `LayoutProfileDefaultsTest`, `LandscapePosterScopeTest`,
`ForkUpdateRepositoryTest`, `ScoutStoreGenreRowsTest`. Ils suivent les fichiers ci-dessus.
`NewznabClientTest` (15/12) : une réponse de plus dans « film and TV searches… use one name ».
Bug du test d'Arc, pas d'Iris : une série lance deux requêtes en parallèle (épisode + saison)
pour une seule réponse préparée, et le test échouait une fois sur deux. Toujours présent sur
`arc/main` au 15/12 — à signaler à l'auteur.

## Build et distribution

| fichier | pourquoi | conflit au 15/12 |
|---|---|---|
| `app/build.gradle.kts` | Updater sur **notre** dépôt (`GITHUB_OWNER`), keystore de debug permanent (`IRIS_DEBUG_KEYSTORE`) | non |
| `gradle.properties` | Cache Gradle et build parallèle (CI) | non |
| `.github/workflows/pr-full-debug-build.yml` | Paquet `.iris`, numéro de version `1.1.1-iris.<n>`, contrôle du paquet et de la signature, brouillon de release, tests `core.iris`, **`SCOUT_ENABLED=true`** (15/12) | non |

Le paquet `com.nuvio.tv.test.iris` ne demande **aucune** modification de code : c'est
`-PnuvioAppIdSuffix=.iris`, une option qu'Arc prévoit déjà. À garder ainsi.

## Ressources

| quoi | pourquoi | conflit au 15/12 |
|---|---|---|
| Nom « Iris » dans les 42 langues : **superposition** `app/src/full/res/values*/iris_identite.xml`, générée par `iris-fork/identite/genere.py` (6 125 textes) | Identité | **jamais** : les `values*/*.xml` d'Arc sont intacts depuis le 16/12 |
| Logos et bannière : **superposition** `app/src/full/res/drawable-nodpi/` et `mipmap-*/` (mêmes noms que ceux d'Arc). **17/12** : les 16 couleurs d'icône d'Arc = l'œil IRIS recoloré (avant-plans, icônes anciennes, bannières) ; les looks carte / lettrage reprennent la bannière classique, et leurs versions « sans fond » la même rendue transparente (alpha = luminosité) | Identité | **jamais** : les images d'Arc sont intactes |
| `values/iris.xml`, `values-fr/iris.xml`, `drawable-nodpi/iris_*` | Nouveaux, à nous | jamais |

Chantier 1 fait le 16/12/2026 : une fusion d'Arc passe de **94 conflits à 13** (que du Kotlin). Rendu vérifié identique au caractère près sur 234 285 textes.
