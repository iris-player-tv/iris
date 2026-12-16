#!/usr/bin/env python3
"""Identite d'IRIS par superposition.

Les traductions d'Arc (app/src/main/res/values*/) restent EXACTEMENT celles d'Arc. Le nom « Iris »
est pose par-dessus dans app/src/full/res/<qualificatif>/iris_identite.xml : les ressources de la
variante `full` passent avant celles de `main`. Une mise a jour d'Arc ne touche donc plus nos
fichiers, et ses traductions arrivent sans conflit.

Regle : dans chaque texte d'Arc qui contient le mot « Arc », « Arc » devient « Iris ».
Exceptions, dans iris-fork/identite/manuel.json :
  - "garder"  : textes ou « Arc » designe le projet d'origine (credits), jamais renommes ;
  - "textes"  : formulations reecrites a la main (ex. « de Nuvio Arc » -> « d'Iris »). Chacune
                garde l'empreinte du texte d'Arc d'ou elle part : si Arc change ce texte, on
                revient a la regle et le script le signale, pour relecture.

Usage :
  python3 iris-fork/identite/genere.py              regenere la superposition
  python3 iris-fork/identite/genere.py --verifie R  compare le rendu final a la revision git R
"""
import hashlib, json, os, re, subprocess, sys

RACINE = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MAIN = os.path.join(RACINE, "app/src/main/res")
SUR = os.path.join(RACINE, "app/src/full/res")
MANUEL = os.path.join(RACINE, "iris-fork/identite/manuel.json")
NOM_SUR = "iris_identite.xml"
ELEMENT = re.compile(r'<(string|plurals|string-array)\b[^>]*?\bname="([^"]+)"[^>]*?(?<!/)>.*?</\1>', re.S)
MOT = re.compile(r"\bArc\b")
# Francais : la regle automatique ne sait pas elider (« de Iris » au lieu de « d'Iris »).
BANCAL_FR = re.compile(r"\b(de|du|le|que|ce|je|ne|se) Iris\b", re.I)


def empreinte(texte):
    return hashlib.sha1(texte.encode()).hexdigest()[:12]


def elements(xml):
    return {m.group(2): m.group(0) for m in ELEMENT.finditer(xml)}


def fichiers_arc():
    for qual in sorted(os.listdir(MAIN)):
        if not qual.startswith("values"):
            continue
        for nom in sorted(os.listdir(os.path.join(MAIN, qual))):
            if nom.endswith(".xml") and not nom.startswith("iris"):
                yield qual, os.path.join(MAIN, qual, nom)


def superposition(arc_par_qual, manuel):
    """{qualificatif: {nom: element}} a poser par-dessus Arc, et la liste des textes a relire."""
    garder = set(manuel.get("garder", []))
    textes = manuel.get("textes", {})
    sortie, a_relire = {}, []
    for qual, elems in arc_par_qual.items():
        for nom, el in elems.items():
            fixe = textes.get(qual, {}).get(nom)
            if fixe and fixe["arc"] == empreinte(el):
                sortie.setdefault(qual, {})[nom] = fixe["iris"]
                continue
            if fixe:
                a_relire.append(f"{qual}/{nom}")
            if nom in garder or not MOT.search(el):
                continue
            nouveau = MOT.sub("Iris", el)
            if qual.startswith("values-fr") and BANCAL_FR.search(nouveau):
                a_relire.append(f"{qual}/{nom} (francais a retoucher : « {BANCAL_FR.search(nouveau).group(0)} »)")
            sortie.setdefault(qual, {})[nom] = nouveau
    for qual, noms in textes.items():
        for nom in noms:
            if nom not in arc_par_qual.get(qual, {}):
                a_relire.append(f"{qual}/{nom} (supprime par Arc : retirer de manuel.json)")
    return sortie, a_relire


def lire_arc():
    par_qual = {}
    for qual, chemin in fichiers_arc():
        par_qual.setdefault(qual, {}).update(elements(open(chemin, encoding="utf-8").read()))
    return par_qual


def ecrire(sortie):
    for qual in sorted(os.listdir(SUR)) if os.path.isdir(SUR) else []:
        vieux = os.path.join(SUR, qual, NOM_SUR)
        if os.path.exists(vieux):
            os.remove(vieux)
    for qual, elems in sorted(sortie.items()):
        os.makedirs(os.path.join(SUR, qual), exist_ok=True)
        corps = "\n".join("    " + elems[n] for n in sorted(elems))
        with open(os.path.join(SUR, qual, NOM_SUR), "w", encoding="utf-8") as f:
            f.write('<?xml version="1.0" encoding="utf-8"?>\n'
                    "<!-- GENERE par iris-fork/identite/genere.py : ne pas editer a la main. -->\n"
                    '<resources xmlns:tools="http://schemas.android.com/tools" tools:ignore="all">\n'
                    + corps + "\n</resources>\n")


def verifie(rev):
    """Le rendu final (Arc + superposition) doit etre identique a celui de la revision `rev`."""
    attendu = {}
    liste = subprocess.run(["git", "-C", RACINE, "ls-tree", "-r", "--name-only", rev, "app/src/main/res"],
                           capture_output=True, text=True).stdout.split()
    for chemin in liste:
        parts = chemin.split("/")
        if len(parts) != 6 or not parts[4].startswith("values") or not parts[5].endswith(".xml") \
                or parts[5].startswith("iris"):
            continue
        xml = subprocess.run(["git", "-C", RACINE, "show", f"{rev}:{chemin}"], capture_output=True).stdout.decode()
        attendu.setdefault(parts[4], {}).update(elements(xml))
    # La superposition de `rev`, si elle en avait une, fait partie de son rendu.
    for chemin in subprocess.run(["git", "-C", RACINE, "ls-tree", "-r", "--name-only", rev, "app/src/full/res"],
                                 capture_output=True, text=True).stdout.split():
        if chemin.endswith("/" + NOM_SUR):
            xml = subprocess.run(["git", "-C", RACINE, "show", f"{rev}:{chemin}"], capture_output=True).stdout.decode()
            attendu.setdefault(chemin.split("/")[4], {}).update(elements(xml))
    rendu = lire_arc()
    sur = {}
    for qual in os.listdir(SUR) if os.path.isdir(SUR) else []:
        p = os.path.join(SUR, qual, NOM_SUR)
        if os.path.exists(p):
            sur[qual] = elements(open(p, encoding="utf-8").read())
    for qual, elems in sur.items():
        rendu.setdefault(qual, {}).update(elems)
    ecarts = [(q, n) for q in sorted(set(attendu) | set(rendu))
              for n in sorted(set(attendu.get(q, {})) | set(rendu.get(q, {})))
              if attendu.get(q, {}).get(n) != rendu.get(q, {}).get(n)]
    total = sum(len(v) for v in attendu.values())
    print(f"{total} textes compares, {len(ecarts)} ecart(s)")
    for q, n in ecarts[:20]:
        print(f"  {q}/{n}")
    return not ecarts


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--verifie":
        sys.exit(0 if verifie(sys.argv[2]) else 1)
    manuel = json.load(open(MANUEL, encoding="utf-8"))
    sortie, a_relire = superposition(lire_arc(), manuel)
    ecrire(sortie)
    n = sum(len(v) for v in sortie.values())
    print(f"superposition : {n} textes dans {len(sortie)} langues")
    if a_relire:
        print(f"A RELIRE ({len(a_relire)}) : Arc a change ces textes, la regle automatique s'applique :")
        for x in a_relire:
            print("  " + x)
