#!/usr/bin/env python3
"""Resume la cadence d'affichage mesuree par `dumpsys gfxinfo <paquet> framestats`.

Android ne garde que les 120 dernieres images : le script de mesure vide donc les
statistiques apres chaque appui de touche, et on fusionne ici les extraits en
ecartant les doublons (meme IntendedVsync).

Pour chaque image, le temps est decoupe en etapes :
  - entree + animation : touche, animations, et la recomposition de Compose ;
  - mise en page       : mesure et placement ;
  - dessin             : enregistrement des commandes de dessin ;
  - rendu              : le travail du RenderThread et du GPU.

Usage : python3 cadence.py <nom:fichier> [<nom:fichier> ...]
"""
import sys


def frames(path):
    out = {}
    header = None
    with open(path, encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.strip()
            if line.startswith("Flags,"):
                header = [h for h in line.split(",") if h]
                continue
            if header is None or not line or not line[0].isdigit():
                if line.startswith("---PROFILEDATA---"):
                    continue
                continue
            cells = line.split(",")
            if len(cells) < len(header):
                continue
            row = dict(zip(header, cells))
            try:
                if int(row["Flags"]) != 0:
                    continue
                row = {k: int(v) for k, v in row.items() if v.lstrip("-").isdigit()}
            except (KeyError, ValueError):
                continue
            out[row["IntendedVsync"]] = row
    return list(out.values())


def ms(a, b):
    return max(0.0, (b - a) / 1e6)


def pct(values, p):
    if not values:
        return 0.0
    s = sorted(values)
    return s[min(len(s) - 1, int(round(p / 100 * (len(s) - 1))))]


def summary(name, rows):
    if not rows:
        return [f"### {name}", "aucune image mesuree", ""]
    total = [ms(r["IntendedVsync"], r["FrameCompleted"]) for r in rows]
    phases = {
        "entree+animation (recomposition)": [ms(r["HandleInputStart"], r["PerformTraversalsStart"]) for r in rows],
        "mise en page": [ms(r["PerformTraversalsStart"], r["DrawStart"]) for r in rows],
        "dessin": [ms(r["DrawStart"], r["SyncQueued"]) for r in rows],
        "rendu (RenderThread + GPU)": [ms(r["SyncStart"], r["FrameCompleted"]) for r in rows],
    }
    lines = [f"### {name}", f"{len(rows)} images ; > 16,7 ms : {sum(t > 16.7 for t in total)} ; "
             f"> 33 ms : {sum(t > 33.4 for t in total)} ; > 100 ms : {sum(t > 100 for t in total)}", "",
             "| etape | mediane | p90 | p99 | max |", "|---|---|---|---|---|",
             f"| **image entiere** | {pct(total, 50):.1f} | {pct(total, 90):.1f} | {pct(total, 99):.1f} | {max(total):.1f} |"]
    for k, v in phases.items():
        lines.append(f"| {k} | {pct(v, 50):.1f} | {pct(v, 90):.1f} | {pct(v, 99):.1f} | {max(v):.1f} |")
    worst = sorted(rows, key=lambda r: -ms(r["IntendedVsync"], r["FrameCompleted"]))[:6]
    lines += ["", "Les 6 pires images (ms) : entiere = entree+anim / page / dessin / rendu"]
    for r in worst:
        lines.append("- {:.0f} = {:.0f} / {:.0f} / {:.0f} / {:.0f}".format(
            ms(r["IntendedVsync"], r["FrameCompleted"]),
            ms(r["HandleInputStart"], r["PerformTraversalsStart"]),
            ms(r["PerformTraversalsStart"], r["DrawStart"]),
            ms(r["DrawStart"], r["SyncQueued"]),
            ms(r["SyncStart"], r["FrameCompleted"])))
    lines.append("")
    return lines


def main():
    out = ["## Cadence de l'accueil", ""]
    for arg in sys.argv[1:]:
        name, _, path = arg.partition(":")
        try:
            out += summary(name, frames(path))
        except FileNotFoundError:
            out += [f"### {name}", "fichier absent", ""]
    print("\n".join(out))


if __name__ == "__main__":
    main()
