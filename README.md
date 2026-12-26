<p align="center">
  <img src="docs/logo.png" width="256" alt="Logo de Portes mystère">
</p>

# Portes mystère

Mod Fabric (Minecraft 1.21.1, Cobblemon 1.8.4) pour une partie à deux : à chaque manche, chaque joueur a trois portes et un seul indice par porte. Il en ouvre une, garde le Pokémon, et après six manches les deux équipes s'affrontent au stade.

## Installer
Chaque joueur met dans son dossier `mods` : Fabric API, Fabric Language Kotlin, Cobblemon 1.8.4 et le jar de ce mod. Mega Showdown est facultatif.

Le stade du combat final n'est pas fourni (licence). Le mod lit celui du mod gambling dans `config/cobblemongamble/arenas/`, ou le sien dans `config/cobblemonmysterydoors/`.

## Jouer
On joue chacun son tour : l'un choisit et ouvre sa porte, l'autre regarde à côté de lui, puis on inverse. Celui qui commence change à chaque manche.

1. `/portes menu` : joueurs, manches, indices, bonus et malus, combat final, puis « En route ! ». La touche H cache ou montre l'affichage de jeu.
2. Clic droit avec la clé sur une porte : l'indice s'affiche en grand, on peut écrire le nom du Pokémon, puis « Choisir ».
3. Nom deviné : le Pokémon est chromatique avec des IV parfaits. Une erreur ne coûte rien.
4. Chaque joueur reçoit au hasard un bonus pour soi et un malus contre l'autre, à jouer une fois dans la partie :
   - bonus : longue-vue (deuxième indice), os (flair : montre sa porte piège) ou totem (seconde chance) ;
   - malus : perle (en fin de manche, échange les deux Pokémon gagnés), barreaux (cadenas sur une porte adverse) ou montre (10 secondes pour choisir). Les deux derniers se jouent pendant le tour de l'autre.
5. Après les manches, préparation de l'équipe (`/pret` quand on a fini), puis combat au niveau 50.

| Commande | Effet |
|---|---|
| `/portes menu` | Ouvre le menu de départ |
| `/portes start [joueur1] [joueur2]` | Lance sans menu |
| `/portes passer` | Passe à l'étape suivante |
| `/portes stop` | Arrête la partie |
| `/portes musiques` | Relit les musiques de l'indice « La musique » et signale les fichiers refusés |
| `/portes debug indice <type>` | Retire la manche avec ce type d'indice |
| `/portes debug joker <type>` | Se donne un bonus ou un malus |
| `/portes debug seed <nombre>` | Rend les tirages rejouables |

## Développer
Règles : `AGENTS.md`. Conception : `docs/conception.md`. Images et licences : `CREDITS.md`.

## Indice en musique

La musique est celle d'un lieu emblématique où l'on trouve le Pokémon : la tour de Lavanville pour Ectoplasma. Le mod n'en contient aucune. Celui qui héberge la partie les dépose dans `config/cobblemonmysterydoors/musiques` : un fichier `.ogg` (Vorbis, 1 Mo au maximum) par lieu, comme `Tour Lavanville.ogg`. Le fichier `LISEZMOI.txt` du dossier donne la liste des lieux et de leurs Pokémon. Il en faut au moins 6, sinon cet indice n'est pas tiré. L'autre joueur n'a rien à installer.

## Logo

Psykokwak perdu devant trois portes, photographié dans le jeu avec le Studio photo de [BrollStudio](https://github.com/Yann-Ey/BrollStudio). Le modèle de Psykokwak vient de [Cobblemon](https://modrinth.com/mod/cobblemon), sous licence [CC BY-NC 3.0](https://creativecommons.org/licenses/by-nc/3.0/deed.fr) : pas d'usage commercial du logo.
