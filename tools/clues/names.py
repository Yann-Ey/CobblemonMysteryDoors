"""Fabrique clues/names.json et clues/categories.json depuis les tables publiques de PokeAPI.

Usage : télécharger pokemon_species_names.csv et pokemon_species.csv (github.com/PokeAPI/pokeapi, data/v2/csv), puis
        python3 tools/clues/names.py <dossier des csv>

names.json : numéro national -> noms allemand, japonais et coréen (["de", "Glumanda", "", "ja", "Hitokage", "ヒトカゲ", ...]).
Un nom trop proche du français ou de l'anglais est retiré : il donnerait la réponse.
"""
import csv, json, os, sys, unicodedata
from collections import defaultdict

OUT = "src/main/resources/data/cobblemonmysterydoors/clues"
KANA, ROMAJI, KOREAN, FRENCH, GERMAN, ENGLISH = "1", "2", "3", "5", "6", "9"
# Romanisation révisée du coréen, lettre par lettre.
INITIAL = "g kk n d tt r m b pp s ss  j jj ch k t p h".split(" ")
VOWEL = "a ae ya yae eo e yeo ye o wa wae oe yo u wo we wi yu eu ui i".split()
FINAL = " k k k n n n t l k m l l l p l m p p t t ng t t k t p t".split(" ")


def latin(hangul):
    out = ""
    for c in hangul:
        n = ord(c) - 0xAC00
        out += INITIAL[n // 588] + VOWEL[n % 588 // 28] + FINAL[n % 28] if 0 <= n < 11172 else c
    return out[:1].upper() + out[1:]


def simple(name):
    return "".join(c for c in unicodedata.normalize("NFD", name.lower()) if c.isascii() and c.isalnum())


def distance(a, b):
    row = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        last, row[0] = row[0], i
        for j, y in enumerate(b, 1):
            last, row[j] = row[j], min(row[j] + 1, row[j - 1] + 1, last + (x != y))
    return row[-1]


def telling(name, known):
    """Le nom ressemble trop à un nom que les joueurs connaissent."""
    a = simple(name)
    return not a or any(distance(a, simple(k)) <= max(2, len(a) // 3) or a[:5] == simple(k)[:5] for k in known)


names, genus = defaultdict(dict), {}
for r in csv.DictReader(open(os.path.join(sys.argv[1], "pokemon_species_names.csv"), encoding="utf-8")):
    names[int(r["pokemon_species_id"])][r["local_language_id"]] = r["name"]
    if r["local_language_id"] == FRENCH and r["genus"]:
        genus[int(r["pokemon_species_id"])] = r["genus"]

foreign = {}
for number, n in sorted(names.items()):
    known = [n[FRENCH], n[ENGLISH]]
    korean = n.get(KOREAN, "")
    choices = [("de", n.get(GERMAN, ""), ""), ("ja", n.get(ROMAJI, ""), n.get(KANA, "")), ("ko", latin(korean), korean)]
    kept = [x for c in choices if not telling(c[1], known) for x in c]
    if kept:
        foreign[number] = kept

for file, data in (("names.json", foreign), ("categories.json", {k: [v] for k, v in sorted(genus.items())})):
    with open(os.path.join(OUT, file), "w", encoding="utf-8") as f:
        f.write("{\n" + ",\n".join(f'  "{k}": {json.dumps(v, ensure_ascii=False)}' for k, v in data.items()) + "\n}\n")
    print(file, len(data))
