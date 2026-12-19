# Décisions, refus et pièges d'IRIS

À lire en début de session, avec `MAINTENANCE.md`. Tout ce qui est ici a déjà été tranché par le
propriétaire de l'appli : **ne pas le reproposer**. Si une idée contredit une ligne de ce fichier,
le dire et demander, ne pas l'appliquer.

## Règles de travail
- **La télé valide, pas le build ni l'émulateur.** Un écran n'est fini qu'après retour sur la vraie
  box. Un écran à la fois : « trois écrans impeccables plutôt que dix approximatifs ».
- **Respecter la DA, ne jamais inventer une mise en page.** Pas de maquette = en dessiner une
  (HTML 1920×1080, vraies données TMDB, composants IRIS existants), la faire valider, puis coder.
- **Maquettes générées par une IA** (ChatGPT…) : n'en prendre que la pièce qui manque. Ne pas
  refaire l'écran autour, ne pas changer la DA d'après elles.
- **Reprendre l'existant d'Arc avant de créer** (réglages, thèmes, packs fournis). Ne pas toucher à
  la fluidité sans raison mesurée.
- **Travailler sur `main`**, pas de branche parallèle (chaque branche coûte une compilation).
  Exception : une intégration d'Arc (voir `MAINTENANCE.md`). Plusieurs sessions poussent sur ce
  dépôt : `git pull --ff-only` avant de travailler et avant de pousser.
- **Pas de build pour une ligne** (~30 min avec R8). Pousser, regrouper, compiler pour un vrai lot
  ou sur demande. Toujours dire ce qui attend le prochain build.
- **Dépôt public et anonyme** : commits en `IRIS <369644877+iris-player-tv-build[bot]@users.noreply.github.com>`,
  `TZ=UTC`. Aucune donnée personnelle, aucun compte, aucune URL d'addon, aucune clé.

## Réglages du compte qu'il ne faut PAS demander de changer
- **Enrichissement TMDB : coupé volontairement.** Sans lui, les mentions VFF / VFQ du bandeau
  viennent de l'addon de métadonnées ; avec lui, elles disparaissent. Le réglage est en plus
  synchronisé avec Arc (même compte). **Si une fonction d'IRIS a besoin de TMDB, IRIS va le chercher
  elle-même avec `BuildConfig.TMDB_API_KEY`** (comme Univers, et l'onglet Saga depuis le 19/12),
  sans dépendre de `tmdb_enabled`.
- IRIS et Arc partagent le même compte et les mêmes réglages de plateforme `tv` : tout réglage
  synchronisé modifié dans IRIS change aussi Arc.
- Moteur ExoPlayer forcé, lecture tunnelisée, fréquence d'images : réglages locaux de la box,
  choisis et mesurés. Ne pas les « corriger » dans le code.
- **Trakt sert aux recommandations de films.** Ne jamais le présenter comme inutile.

## Design
- Noir OLED, doré `#FFC36B` par défaut, Inter, icônes Lucide. Thème Pure Black sur la box.
- **Pas de flou dynamique / flou de verre** : il faisait passer le jank de 1,19 % à 2,69 %.
- Logo Dolby (double D) **en image** (`IrisIcons.DolbyMark`), y compris sur les pastilles des sources.
- Logos de production / chaîne : **tuiles claires** avec le logo dans ses couleurs d'origine
  (refusé : logo recoloré en blanc).
- Titres de saga et de film : **le logo (sa typo)**, le texte seulement en repli.

## Navigation
- Barre : Accueil / Recherche / Univers / Bibliothèque / Live ; Paramètres par son bouton.
- Onglets de la barre (validé en .125) : depuis un autre onglet, le 1er appui reprend la page où on
  l'avait laissé (ex. la fiche ouverte depuis l'Accueil) ; le 2e appui ramène à la racine.
  Refusé : « toujours la racine ».
- Onglets internes (fiche, etc.) : sélection **au clic**, pas au focus (sinon l'onglet change tout
  seul en remontant) ; `focusRestorer` qui revient sur l'onglet actif.

## Refusés ou clos — ne pas reproposer
- Bibliothèque : pas de Calendrier, pas de cloud debrid, pas de listes Trakt.
- Live : pas de sous-onglets Événements / Chaînes / Favoris.
- « Ce soir » : une rangée de l'accueil et sa page de réglage des envies, pas une page indépendante.
- Fiche série : pas d'onglet Notes (les notes sont déjà sur les cartes d'épisode).
- Badge « Recommandé » : mis de côté.
- Intégrer Arc : pas avant que l'interface soit stabilisée (voir `MAINTENANCE.md`).

## Pièges déjà rencontrés
**Box de référence** (Amlogic S905X5M, 4 Go)
- Android compilé en **32 bits** : seul l'APK `armeabi-v7a` s'installe (l'arm64 sert à l'émulateur).
- Interface rendue en 1920×1080, ~3,4 Go de RAM vus.
- Un démarrage lent n'est pas forcément IRIS : le Wi-Fi de la box décroche parfois. Tester une autre
  appli (YouTube) avant d'accuser le code.

**Performances**
- **Toujours compiler avec R8** (`-PirisMinify=true`) : sans R8, jank de l'accueil 6,76 % contre
  0,92 %. Si la fluidité chute d'un coup, vérifier que `minifyFullDebugWithR8` est dans le log.
- Mesurer avec `Device UI diagnostics` d'Arc sur la box, et comparer à Arc sur le même profil.
- Ne pas recomposer une page à chaque donnée qui arrive ; préparer rangées et logos avant l'entrée
  à l'écran. Pas de décodeur vidéo matériel ouvert pendant un déplacement de focus.

**Compose / focus**
- Le recentrage automatique d'Android TV (pivot des listes, défilement doux d'Arc dans
  `MainActivity`) se bat avec le calage d'IRIS : `BringIntoViewSpec` neutre sur l'accueil.
- Le hero n'est pas focalisable en soi : il faut le faire entrer dans le graphe de focus.
- Colonnes non paresseuses : `focusRestorer(premier élément)` (cas vécu : Gauche depuis les sources
  tombait sur « 720p » en bas de colonne).
- Sources en mode Cinéma : la clé d'une ligne est sa **version**, pas son lien, pour garder le focus
  quand les liens arrivent.
- Liste maintenue (touche enfoncée) : vérifier que le focus ne saute pas (vécu sur les saisons).
- Hero de série : rester composé sous les épisodes, sinon il saccade en remontant.

**Mise en page**
- `IrisScale` : `sc.w` = largeur d'écran en pixels de maquette (plus que 1920 quand l'échelle est
  réduite). Tout élément calé à droite part de `sc.w`, jamais de 1920 en dur.
- L'émulateur fait **984 px** de haut, pas 1080.

**Code**
- Jamais éditer les `values*/*.xml` d'Arc ; textes dans `values*/iris.xml` ; nom posé par
  `python3 iris-fork/identite/genere.py` (le build échoue si ce n'est pas à jour).
- Test `NewznabClientTest` d'Arc instable : contourné chez nous.
- Logo québécois étiqueté France sur TMDB : remplacé, garder ce filtre.
- Sources : les addons qui lisent les vraies pistes audio (✓) font foi ; des sous-titres ou une
  langue devinée ne doivent jamais passer pour une VF.

**Build et signature**
- Gradle 8.13 ne tourne pas sous Java 25 : utiliser un Java 21 ou 17.
- Ne pas accepter la mise à jour AGP proposée par Android Studio.
- Signature : clé `CN=IRIS` (SHA-256 `F3:E8:DF:EE…AF:AA`). Avec une autre clé, la box répond
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. **Ne jamais désinstaller IRIS pour contourner** : les
  réglages locaux seraient perdus.
- Ne jamais pousser un fichier `.github/workflows/` pendant qu'un build tourne : la release est
  alors refusée (403).

## Publier, tester
Version : `N = 73 + numéro d'exécution du workflow` ; versionCode `1568 + N` ; nom `1.1.1-iris.N`.
Un build annulé consomme quand même un numéro.

**Release (GitHub)**
1. Tout pousser sur `main`, workflows compris, avant de lancer.
2. `gh workflow run pr-full-debug-build.yml --ref main --repo iris-player-tv/iris` (~30 min, R8).
   Crée `v1.1.1-iris.N` **en brouillon** (la box ignore les brouillons).
3. Build vert → publier sans attendre l'émulateur :
   `gh release edit v1.1.1-iris.N --repo iris-player-tv/iris --draft=false --latest`.
4. La box propose la mise à jour au lancement d'IRIS.
5. Release refusée (403) : les APK sont dans les artefacts ; créer la release à la main en
   brouillon, puis publier.

**Test**
- `emulateur.yml` (`run_id` du build) : captures dans un émulateur, sans recompiler. Garde-fou,
  pas validation. `perf-accueil.yml` : cadence de l'accueil à la télécommande.
- Comparer les captures à l'image de la maquette (découpes, couleurs échantillonnées).
- **Sur PC** : `iris-fork\pc\iris.bat` récupère, compile avec R8 et installe par ADB
  (`1.1.1-iris.N-pc`, même versionCode que la dernière release). Pour tester sans publier.
  Plantages : `adb logcat`. Fluidité : `adb shell dumpsys gfxinfo com.nuvio.tv.test.iris`.
