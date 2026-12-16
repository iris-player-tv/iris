#!/usr/bin/env python3
"""Apres une fusion d'Arc : nos modifications VOLONTAIRES des fichiers d'Arc sont-elles toujours la ?

Pour chaque fichier d'Arc que nous avions modifie (ARC_BASE -> AVANT), chaque ligne que nous avions
ajoutee doit encore exister dans la version fusionnee (APRES, par defaut l'arbre de travail).
Une ligne disparue = un conflit resolu « en prenant Arc » qui a efface une de nos intentions.
Nos fichiers a nous (ui/iris, core/iris, iris-fork, superposition) ne sont pas concernes.

Usage : python3 iris-fork/verifie_fusion.py AVANT [APRES]
  AVANT : le commit IRIS d'avant la fusion (ex. le tag avant-arc-<date>)
  APRES : un commit, ou rien pour l'arbre de travail
"""
import os, re, subprocess, sys

RACINE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A_NOUS = re.compile(r"(/iris/|iris-fork/|^app/src/full/res/|/iris[^/]*\.xml$|/Iris[A-Z][^/]*\.kt$)")


def git(*a):
    return subprocess.run(["git", "-C", RACINE, *a], capture_output=True).stdout.decode("utf-8", "replace")


def base():
    for l in open(os.path.join(RACINE, "iris-fork/UPSTREAM")):
        if l.startswith("ARC_BASE="):
            return l.split("=", 1)[1].strip()
    sys.exit("ARC_BASE introuvable")


def contenu(rev, chemin):
    if rev is None:
        p = os.path.join(RACINE, chemin)
        return open(p, encoding="utf-8", errors="replace").read() if os.path.exists(p) else None
    out = subprocess.run(["git", "-C", RACINE, "show", f"{rev}:{chemin}"], capture_output=True)
    return out.stdout.decode("utf-8", "replace") if out.returncode == 0 else None


def norm(l):
    return re.sub(r"\s+", " ", l).strip()


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    avant, apres = sys.argv[1], (sys.argv[2] if len(sys.argv) > 2 else None)
    arc = base()
    fichiers = [f for f in git("diff", "--name-only", "--diff-filter=M", arc, avant).split()
                if not A_NOUS.search(f)]
    perdus_total = 0
    for f in fichiers:
        ajouts = [norm(l[1:]) for l in git("diff", "-U0", arc, avant, "--", f).splitlines()
                  if l.startswith("+") and not l.startswith("+++")]
        ajouts = [l for l in ajouts if len(l) > 3 and l not in ("}", ")", "},", "),", "{")]
        if not ajouts:
            continue
        txt = contenu(apres, f)
        if txt is None:
            print(f"DISPARU   {f}  (le fichier n'existe plus)")
            perdus_total += len(ajouts)
            continue
        present = {norm(l) for l in txt.splitlines()}
        perdus = [l for l in ajouts if l not in present]
        if perdus:
            perdus_total += len(perdus)
            print(f"A VERIFIER {f} : {len(perdus)}/{len(ajouts)} de nos lignes ont disparu")
            for l in perdus[:4]:
                print(f"    - {l[:110]}")
    print(f"{len(fichiers)} fichiers d'Arc modifies par IRIS controles, {perdus_total} ligne(s) a verifier")
    sys.exit(1 if perdus_total else 0)


if __name__ == "__main__":
    main()
