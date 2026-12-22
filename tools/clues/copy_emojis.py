"""Copie les images des emojis utilisés dans clues/emojis.json depuis le paquet npm emoji-datasource-twitter.

Usage : npm pack emoji-datasource-twitter, l'extraire, puis
        python3 tools/clues/copy_emojis.py <dossier extrait>/package
"""
import json, os, shutil, sys

src = os.path.join(sys.argv[1], "img/twitter/64")
out = "src/main/resources/assets/cobblemonmysterydoors/textures/emoji"


def name(text):
    """Même règle que ClueImages.emoji : points de code en hexadécimal, sans le sélecteur FE0F."""
    return "-".join(f"{ord(c):x}" for c in text if ord(c) != 0xFE0F)


available = {f[:-4].replace("-fe0f", "").lstrip("0"): f for f in os.listdir(src)}
used = {e for l in json.load(open("src/main/resources/data/cobblemonmysterydoors/clues/emojis.json", encoding="utf-8")).values() for e in l}
missing = [e for e in used if name(e) not in available]
for e in used:
    if e not in missing:
        shutil.copyfile(os.path.join(src, available[name(e)]), os.path.join(out, name(e) + ".png"))
wanted = {name(e) + ".png" for e in used}
for f in os.listdir(out):
    if f not in wanted:
        os.remove(os.path.join(out, f))
print(len(wanted), "emojis,", "absents du paquet :", missing)
sys.exit(1 if missing else 0)
