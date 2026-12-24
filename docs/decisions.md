# Décisions de Yann (source de vérité)

- 2026-12-22 (carte) : **trois portes chacun, avec jokers**, dont l'échange forcé avec l'adversaire.
- 2026-12-22, idée de Yann : « un bonus pour nous et un malus pour l'autre » à la place des trois jokers. **À confirmer par Yann avant fusion.**
- 2026-12-22, Yann veut un décor « plus joli, avec plus de relief » que des portes sur un mur sombre : grand stand de fête foraine, dans le style du menu (choix de Claude, à valider).
- 2026-12-22 18:51, Yann : « fais un truc fermé ». Le stand est donc sous un chapiteau rayé, avec murs et toit : on ne voit jamais le ciel.
- 2026-12-22 19:32, Yann trouve ce chapiteau « très carré », il veut plus arrondi. Remplacé par deux salles rondes sous coupole, avec des portes Poké Ball rondes et bombées (à valider).
- 2026-12-22 20:17, Yann : les joueurs jouent chacun leur tour, pas en même temps. L'échange forcé passe donc en fin de manche (choix de Claude) : avant, il échangeait deux portes encore fermées.
- Hérité des autres mods : tout en français, stade du mod gambling, pas de filet de sécurité, pas d'AllTheMons, pas de sons personnalisés (sauf l'indice en musique, demandé le 2026-12-22).
- 2026-12-22 : style commun aux mods. Menu en stand de fête foraine, affichage de jeu sans cadre ni bois (sauf les enseignes d'annonce), notifications en une icône et deux ou trois mots, touche H pour tout cacher. `FairGui`, `FairButton`, `SetupScreen` et `tools/art/fairground.py` viennent de CobblemonShinyRace.
- 2026-12-22 : 8 indices de plus demandés par Yann : couleurs du shiny, couleurs inversées, attaques emblématiques, talent caché, musique jouée dans le jeu, nom dans une autre langue, catégorie d'espèce, numéro du Pokédex.

Choix par défaut de Claude (réversibles dans le menu ou la config, à valider en jeu) :
- 6 manches, 60 s de réflexion, 5 min de préparation, combat au niveau 50.
- 18 types d'indices, 6 tirés par partie.
- 2026-12-22, Yann : « couleurs inversées, on voit le Pokémon, c'est nul » : seulement un gros zoom, qui s'élargit un peu avec le temps. « L'ombre aussi on reconnaît » : elle reste en gros carrés jusqu'au bout.
- Couleurs du shiny : une palette, pas le Pokémon entier (trop facile à côté des autres).
- Nom étranger : allemand, japonais ou coréen. L'anglais est exclu car le pari l'accepte, comme les noms trop proches du français.
- Musique : le mod n'en contient aucune (droits d'auteur, dépôt public). L'hôte dépose ses .ogg, le serveur les envoie. Moins de 6 lieux : ce type n'est jamais tiré.
- 2026-12-22, Yann : la musique est celle d'un lieu emblématique où le Pokémon apparaît (Ectoplasma : tour de Lavanville). Liste des lieux : `tools/clues/places.py`. Deux portes d'une manche n'ont jamais la même musique.
- Le regard (deux yeux et un peu de tête) remplace l'œil seul, qui n'était qu'un carré de couleur.
- Nom deviné : chromatique et IV parfaits ; se tromper ne coûte rien.
- Un bonus et un malus par joueur et par partie, tirés au hasard. Bonus : deuxième indice, flair, seconde chance. Malus : échange forcé, cadenas, chrono (10 s). Le cadenas et le chrono ne visent qu'un adversaire qui n'a pas encore choisi ; la seconde chance peut prendre une porte qui était fermée à clé. Seul, on n'a qu'un bonus.
- Dernière manche : portes dorées, légendaires.
- Monaflèmit et Regigigas sont exclus du tirage.
- La touche de combat de Cobblemon (R) est libérée toute seule au lancement : les raccourcis d'autres mods (Iris, JEI…) restés par défaut dessus sont retirés.
- Partie gardée dans `<monde>/cobblemonmysterydoors/partie.json` (au début de chaque manche ; une manche coupée est rejouée avec d'autres portes et ses bonus et malus rendus). Au retour, elle attend en pause que tout le monde soit là ; `/portes resume` repart sans attendre. `/portes stop` l'efface.
- Le stade est lu en arrière-plan avec `ArenaFile`, sans tout garder en objets : `NbtIo.readCompressed` faisait planter le jeu à 2,5 Go de mémoire.
- Les grands moments de la partie sont annoncés au mod B-roll s'il est installé (`BrollMarks`, côté client), pour les repères et les plans extérieurs ; ni paquet réseau ni dépendance en plus.
