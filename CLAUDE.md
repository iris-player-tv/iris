# CLAUDE.md — IRIS (fork d'Arc)

IRIS est un **fork maintenable de Nuvio Arc**, pas un moteur de streaming indépendant.
Chaîne : Nuvio TV → Nuvio Arc (ysosrs123) → IRIS (iris-player-tv).

Avant toute modification, lire `iris-fork/MAINTENANCE.md` **et `iris-fork/DECISIONS.md`** (choix déjà
tranchés, refus, pièges, publication : ne rien reproposer qui y est écarté). L'essentiel de la maintenance :

- Construire **à côté** d'Arc : nos écrans dans `ui/iris/…`, notre logique dans `core/iris/…`, posés
  sur les données et les actions d'Arc. Dans un fichier d'Arc, seulement un **aiguillage**
  `if (IRIS_…_ENABLED)` ou un **branchement** d'une ou deux lignes ; le code d'Arc reste dans le `else`.
- Tout fichier d'Arc touché a sa ligne dans `iris-fork/ARC-PATCHES.md`, dans le même commit.
- Le dernier commit d'Arc intégré est dans `iris-fork/UPSTREAM`. Les mises à jour d'Arc arrivent par
  `git merge` de la remote `arc` (procédure dans `MAINTENANCE.md`), jamais par une réécriture.
- On ne redéveloppe ni le moteur de lecture, ni les décodeurs, ni la synchronisation : un problème
  là-dessus se signale à l'auteur d'Arc.
- Nouveaux textes : `values/iris.xml` et `values-fr/iris.xml`. **Jamais** les `values*/*.xml` d'Arc :
  le nom « Iris » y est posé par superposition (`iris-fork/identite/genere.py`, à relancer après
  chaque fusion d'Arc).
- Paquet `com.nuvio.tv.test.iris` (option Gradle `-PnuvioAppIdSuffix=.iris`), signature, releases et
  updater restent les nôtres.
- On ne suit pas Arc commit par commit : on intègre quand ça vaut le coup, sur une branche dédiée,
  avec un point de restauration ; `UPSTREAM` ne bouge qu'après validation sur un vrai appareil.
- Priorité actuelle : terminer et stabiliser l'interface d'IRIS. La maintenance reste légère, pas de
  refonte préventive.

Attention : le `.gitignore` d'Arc ignore aujourd'hui `CLAUDE.md` et `docs/`. Ce fichier est suivi avec
`git add -f` ; la documentation d'IRIS vit dans `iris-fork/`, pas dans `docs/`. Rien ne garantit
qu'Arc ne suivra pas un `CLAUDE.md` un jour : à vérifier à chaque intégration (voir `MAINTENANCE.md`).
