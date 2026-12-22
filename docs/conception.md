# Conception : Portes mystère

Doc complet : https://claude.ai/artifact/HvSW3CtsoeLFZRfpY7SZ4i. Décisions dans `docs/decisions.md`.

## En une phrase
Trois portes, un seul indice par porte : on compose son équipe à l'aveugle, puis on se bat avec.

## Déroulé
1. Le plateau se construit dans le ciel (1000, 120, 0), une salle ronde de trois portes par joueur.
2. Chacun son tour, devant ses propres portes ; l'autre est placé à côté et regarde. Le premier à jouer change à chaque manche, et les portes du suivant restent cachées.
   - Réflexion (60 s) : derrière les portes, toujours une pépite, un Pokémon correct et un piège. Celui qui joue a le deuxième indice et le flair, l'autre le cadenas et le chrono.
   - Ouverture : les portes refusées d'abord, celle choisie en dernier.
   - Résultat (12 s) : le totem permet de changer de porte.
3. Les deux tours finis, fenêtre d'échange (8 s) si un joueur a encore sa perle : elle échange les deux Pokémon gagnés.
4. Tous les indices d'une manche sont du même type.
5. Dernière manche : portes dorées, avec des légendaires.
6. Préparation (5 min), puis combat au niveau 50 au stade.

## Architecture (`src/main/java/io/github/yanney/cobblemonmysterydoors`)
- `config/DoorsConfig` : tout l'équilibrage (`config/cobblemonmysterydoors.json`).
- `clue/` : les 18 types d'indices. `ClueData` fabrique l'indice d'un Pokémon, `CobblemonFiles` lit les fichiers de Cobblemon, `FrenchNames` compare le nom écrit.
- `game/GameManager` : phases, chrono, choix, bonus et malus (`jokers` dans le code) et ce qui est envoyé à chacun.
- `game/SpeciesPool` : tirage pépite, correct, piège selon les stats de base. `game/Rewards` : le Pokémon donné.
- `game/Plateau` : portes, Pokémon exposés, places des joueurs. `game/Decor` : les deux salles rondes autour (murs courbes, coupoles rayées, cercles d'or, enseignes). `game/FinalBattle`, `game/ArenaStructure` : combat final.
- Client : `PartImages` photographie une partie du modèle hors écran, `ClueCanvas` dessine un indice, `PanelRenderer` les écrans au-dessus des portes, `DoorScreen` la vue en grand, `SetupScreen` le menu.

## Données (`data/cobblemonmysterydoors/clues`)
- `parts.json` : Pokémon dont le regard, la queue ou les pieds sont lisibles une fois isolés.
- `names.json`, `categories.json` : par numéro national, fabriqués par `tools/clues/names.py` depuis les tables de PokeAPI.
- Musiques : hors du mod, dans `config/cobblemonmysterydoors/musiques` chez l'hôte. `Musics` les reconnaît par le nom du lieu (`places.json`, fabriqué par `tools/clues/places.py`) ou du Pokémon, `MusicClip` les joue. Le code envoyé au joueur ne contient pas le nom.
- `emojis.json`, `trainers.json` : écrits à la main. Images d'emojis copiées par `tools/clues/copy_emojis.py`.

## Prochaines petites tâches (pour Gemini)
- Plus d'emojis et plus de dresseurs.
- Porte menteuse (Zoroark).
