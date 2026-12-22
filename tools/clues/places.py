"""Fabrique clues/places.json : les lieux emblématiques et les Pokémon qu'on y rencontre, pour l'indice en musique.

Usage : télécharger pokemon.csv, pokemon_species.csv, location_areas.csv et encounters.csv
        (github.com/PokeAPI/pokeapi, data/v2/csv), puis python3 tools/clues/places.py <dossier des csv>

Le choix est fait à la main ci-dessous. Toute la famille d'évolution suit (Fantominus à Lavanville, donc Ectoplasma).
Le script signale les Pokémon qu'aucun jeu ne fait apparaître dans le lieu : cadeaux et scènes d'histoire, à vérifier.
"""
import csv, json, os, sys
from collections import defaultdict

OUT = "src/main/resources/data/cobblemonmysterydoors/clues/places.json"
# Nom du fichier de musique attendu : (numéros des lieux dans PokeAPI, Pokémon).
PLACES = {
    "Tour Lavanville": ([160], "gastly cubone"),
    "Forêt de Jade": ([155], "caterpie weedle pikachu"),
    "Mont Sélénite": ([80], "clefairy zubat geodude paras"),
    "Parc Safari": ([162], "chansey tauros kangaskhan exeggcute rhyhorn nidoran-m nidoran-f venonat dratini"),
    "Manoir Pokémon": ([161], "ditto koffing grimer growlithe magmar ponyta"),
    "Centrale": ([158], "zapdos voltorb magnemite electabuzz"),
    "Îles Écume": ([136], "articuno seel shellder slowpoke jynx"),
    "Caverne Azurée": ([147], "mewtwo"),
    "Bourg Palette": ([86], "bulbasaur charmander squirtle"),
    "Ruines d'Alpha": ([135], "unown natu smeargle"),
    "Parc Naturel": ([83], "scyther pinsir sunkern"),
    "Tour Chétiflor": ([138], "bellsprout"),
    "Tour Carillon": ([139], "ho-oh"),
    "Tour Cendrée": ([66], "raikou entei suicune"),
    "Tourb'Îles": ([156], "lugia"),
    "Bois aux Chênes": ([78], "celebi farfetchd hoothoot"),
    "Lac Colère": ([79], "magikarp"),
    "Grotte Argentée": ([239, 82], "larvitar misdreavus"),
    "Route de Glace": ([77], "swinub delibird"),
    "Bourg Geon": ([84], "chikorita cyndaquil totodile"),
    "Bourg-en-Vol": ([567], "treecko torchic mudkip"),
    "Bois Clémenti": ([438], "slakoth shroomish wurmple"),
    "Mont Mémoria": ([441], "shuppet duskull vulpix chimecho"),
    "Route 113": ([461], "spinda skarmory"),
    "Route 119": ([467], "tropius kecleon feebas"),
    "Fond marin": ([575], "clamperl relicanth chinchou"),
    "Pilier Céleste": ([448], "rayquaza"),
    "Grotte Origine": ([443], "groudon kyogre sableye mawile"),
    "Bonaugure": ([58], "turtwig chimchar piplup starly"),
    "Forêt Vestigion": ([8], "buneary murkrow budew"),
    "Vieux Château": ([25], "rotom"),
    "Route 209": ([39], "spiritomb"),
    "Route 216": ([47], "snover sneasel snorunt"),
    "Mont Couronné": ([10], "bronzor nosepass"),
    "Lac Vérité": ([26, 27, 28], "uxie mesprit azelf"),
    "Colonnes Lances": ([172], "dialga palkia"),
    "Monde Distorsion": ([219], "giratina"),
    "Paradis Fleuri": ([179], "shaymin"),
    "Désert Délassant": ([376], "sandile darumaka sigilyph maractus dwebble scraggy"),
    "Château Enfoui": ([377], "yamask larvesta"),
    "Grotte Électrolithe": ([379], "joltik ferroseed klink tynamo"),
    "Tour Dragospire": ([381], "reshiram zekrom golett druddigon mienfoo"),
    "Tour des Cieux": ([398], "litwick elgyem"),
    "Bois des Illusions": ([414], "zorua"),
    "Grotte Cyclopéenne": ([403], "kyurem"),
    "Caverne Gelée": ([640], "bergmite cubchoo cryogonal"),
    "Paradis Æther": ([796], "type-null"),
    "Autel du Soleil": ([790, 791], "cosmog"),
    "Forêt de Sleepwood": ([930], "zacian zamazenta"),
    "Zone Zéro": ([866], "koraidon miraidon glimmet"),
}

read = lambda f: list(csv.DictReader(open(os.path.join(sys.argv[1], f + ".csv"), encoding="utf-8")))
species = read("pokemon_species")
number = {r["identifier"]: r["id"] for r in species}
name = {r["id"]: r["identifier"] for r in species}
parent = {r["id"]: r["evolves_from_species_id"] for r in species}
of_pokemon = {r["id"]: r["species_id"] for r in read("pokemon")}
location = {r["id"]: int(r["location_id"]) for r in read("location_areas")}
seen = defaultdict(set)


def root(n):
    while parent[n]:
        n = parent[n]
    return n


for r in read("encounters"):
    seen[location[r["location_area_id"]]].add(root(of_pokemon[r["pokemon_id"]]))

out, taken = {}, {}
for place, (locations, chosen) in PLACES.items():
    roots = [root(number[p]) for p in chosen.split()]
    for r in roots:
        if r in taken:
            sys.exit(f"{name[r]} est à la fois dans « {taken[r]} » et « {place} »")
        taken[r] = place
        if not any(r in seen[l] for l in locations):
            print("Jamais rencontré à l'état sauvage :", place, name[r])
    out[place] = sorted((n for n in parent if root(n) in roots), key=int)

with open(OUT, "w", encoding="utf-8") as f:
    f.write("{\n" + ",\n".join(f"  {json.dumps(k, ensure_ascii=False)}: {json.dumps(v)}" for k, v in out.items()) + "\n}\n")
print(len(out), "lieux,", sum(map(len, out.values())), "Pokémon")
