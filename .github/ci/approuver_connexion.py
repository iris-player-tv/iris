#!/usr/bin/env python3
"""Approuve le code de connexion affiche par l'emulateur, avec le compte de test.

L'ecran de connexion de Nuvio montre un code court. L'API a une fonction qui
l'approuve cote serveur : approve_device_login_session(p_user_code). On lit donc
le code dans l'arbre des vues d'uiautomator, on l'approuve, et l'application
finit de se connecter toute seule -- sans navigateur ni telephone.

Usage : python3 approuver_connexion.py <arbre des vues.xml>
Variables : NUVIO_TEST_EMAIL, NUVIO_TEST_PASSWORD, NUVIO_PUBLISHABLE_KEY
"""
import json, os, re, sys, urllib.error, urllib.request

API = "https://api.nuvio.tv"
# Cle « publishable » du serveur Nuvio (publique), fournie par la CI : aucune cle dans le depot.
KEY = os.environ.get("NUVIO_PUBLISHABLE_KEY", "")


def call(path, body, token=None):
    headers = {"apikey": KEY, "Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(API + path, data=json.dumps(body).encode(),
                                 headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            raw = r.read()
            return r.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")[:200]


def main():
    email = os.environ.get("NUVIO_TEST_EMAIL")
    password = os.environ.get("NUVIO_TEST_PASSWORD")
    if not email or not password:
        print("pas de compte de test fourni, connexion sautee")
        return 0

    chemin = sys.argv[1] if len(sys.argv) > 1 else "vues-connexion.xml"
    try:
        arbre = open(chemin, encoding="utf-8").read()
    except OSError as e:
        print("arbre des vues illisible :", e)
        return 1

    trouve = re.search(r'text="([A-Z0-9]{3}-[A-Z0-9]{3,4})"', arbre)
    if not trouve:
        print("aucun code court a l'ecran")
        return 1
    code = trouve.group(1)
    print("code lu a l'ecran :", code)

    st, d = call("/auth/v1/token?grant_type=password",
                 {"email": email, "password": password})
    if st != 200:
        print("connexion au compte de test refusee :", st, d)
        return 1

    st, d = call("/rest/v1/rpc/approve_device_login_session",
                 {"p_user_code": code}, d["access_token"])
    print("approbation :", st, d)
    return 0 if st < 300 else 1


if __name__ == "__main__":
    sys.exit(main())
