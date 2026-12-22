# Portes mystère

Mod Fabric (Minecraft 1.21.1, Cobblemon 1.8.4) pour une partie à deux : à chaque manche, chaque joueur a trois portes et un seul indice par porte. Il en ouvre une, garde le Pokémon, et après six manches les deux équipes s'affrontent au stade.

## Installer
Chaque joueur met dans son dossier `mods` : Fabric API, Fabric Language Kotlin, Cobblemon 1.8.4 et le jar de ce mod. Mega Showdown est facultatif.

Le stade du combat final n'est pas fourni (licence). Le mod lit celui du mod gambling dans `config/cobblemongamble/arenas/`, ou le sien dans `config/cobblemonmysterydoors/`.

## Jouer
1. `/portes menu` : joueurs, manches, indices, jokers, combat final, puis « En route ! ». La touche H cache ou montre l'affichage de jeu.
2. Clic droit avec la clé sur une porte : l'indice s'affiche en grand, on peut écrire le nom du Pokémon, puis « Choisir ».
3. Nom deviné : le Pokémon est chromatique avec des IV parfaits. Une erreur ne coûte rien.
4. Trois jokers par joueur : longue-vue (deuxième indice), perle (échange forcé), totem (seconde chance).
5. Après les manches, préparation de l'équipe (`/pret` quand on a fini), puis combat au niveau 50.

| Commande | Effet |
|---|---|
| `/portes menu` | Ouvre le menu de départ |
| `/portes start [joueur1] [joueur2]` | Lance sans menu |
| `/portes passer` | Passe à l'étape suivante |
| `/portes stop` | Arrête la partie |
| `/portes musiques` | Relit les musiques de l'indice « La musique » et signale les fichiers refusés |
| `/portes debug indice <type>` | Retire la manche avec ce type d'indice |
| `/portes debug seed <nombre>` | Rend les tirages rejouables |

## Développer
Règles : `AGENTS.md`. Conception : `docs/conception.md`. Images et licences : `CREDITS.md`.

## Indice en musique

Le mod ne contient aucune musique. Celui qui héberge la partie en dépose dans `config/cobblemonmysterydoors/musiques` : un fichier `.ogg` (Vorbis, 1 Mo au maximum) par Pokémon, avec son nom français ou anglais (`Ectoplasma.ogg`). Le jeu joue les 12 premières secondes. Il en faut au moins 6, sinon cet indice n'est pas tiré. L'autre joueur n'a rien à installer.
