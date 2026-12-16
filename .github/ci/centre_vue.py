#!/usr/bin/env python3
"""Ecrit « x y », le centre de la premiere vue qui correspond, pour `adb shell input tap`.

Sert quand la telecommande ne suffit pas a viser une vue a coup sur : le champ de
recherche (il faut qu'il ait le focus clavier avant `input text`), ou une tuile.

Usage :
  python3 centre_vue.py <arbre.xml> --classe EditText
  python3 centre_vue.py <arbre.xml> --texte "Soirée cinéma|Movie night"
N'ecrit rien (et sort en 1) si rien ne correspond : la commande qui suit echoue sans bruit.
"""
import re, sys
import xml.etree.ElementTree as ET


def main():
    if len(sys.argv) != 4 or sys.argv[2] not in ("--classe", "--texte"):
        sys.exit(__doc__)
    path, mode, motif = sys.argv[1], sys.argv[2], sys.argv[3]
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError):
        sys.exit(1)
    for node in root.iter("node"):
        if mode == "--classe":
            ok = node.get("class", "").endswith(motif)
        else:
            ok = re.fullmatch(motif, node.get("text", "") or "") is not None
        bounds = re.findall(r"\d+", node.get("bounds", ""))
        if ok and len(bounds) == 4:
            x1, y1, x2, y2 = map(int, bounds)
            print((x1 + x2) // 2, (y1 + y2) // 2)
            return
    sys.exit(1)


if __name__ == "__main__":
    main()
