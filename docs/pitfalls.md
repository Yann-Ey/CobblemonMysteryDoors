# Pièges connus (à lire avant de coder)

## Hérités du One Block (même stack)
- **Cobblemon 1.8 en dev** : il faut GraalVM en `localRuntime` (sinon le jeu se fige au chargement, `NoClassDefFoundError: org/graalvm/polyglot/HostAccess`).
- **Serveur de dev** : icu4j (bibliothèque client de Minecraft) est retiré par Loom ; GraalVM en a besoin → `devServerExtra` dans build.gradle. Testé par `tools/ci/server-smoke.sh` en CI.
- **Fonctions Kotlin de Cobblemon depuis Java** : compagnon → `PokemonProperties.Companion.parse(...)` ; paramètres par défaut non générés → les passer tous ; observables → `subscribe(Priority.NORMAL, (Consumer<Event>) Classe::methode)` (le cast évite l'ambiguïté avec la surcharge Kotlin).
- **Ne jamais recompiler pendant qu'un jeu de test tourne** (jar verrouillé sous Windows, crash).
- Noms français des Pokémon : vérifier (ex. Lewsor = Elgyem, Neitram = Beheeyem).
- **Mixin client sans refmap = crash dans le vrai jeu** : les mixins client vont dans `src/client/resources/<modid>.client.mixins.json`. `tools/ci/check_jar.py` le vérifie.
- **GameTest** : deux tests qui touchent le même état global doivent avoir des `batch` différents.

## Propres aux Portes mystère
- **Partie du modèle seule** : les os Cobblemon sont des `ModelPart` ; `PartImages` masque les autres avec `skipDraw` et doit les remettre ensuite, car le modèle est partagé avec les Pokémon du monde.
- **Photo hors écran** : utiliser `entityCutout`. `entityCutoutNoCull` donnait un bruit de points.
- **Secrets** : tout ce qui est envoyé au client peut être lu. Le nom affiché ne part qu'à l'ouverture, mais les indices dessinés ou joués par le client (regard, queue, pieds, ombre, cri) contiennent l'espèce : un client modifié pourrait la lire. Accepté pour une partie entre amis.
- **Rappels de Cobblemon** (starter, sélection de l'équipe, CT) : ils restent en haut à droite, pile sur la porte 3. `Board` les retire tant que le plateau est affiché.
- **Affichage** : les écrans d'indices occupent le haut de l'image. L'enseigne descend devant les portes et les notifications restent en bas à droite, sinon elles cachent les indices.

## Français partout
`en_us.json` contient volontairement les textes français (choix de Yann) : modifier les deux fichiers à la fois.

## Joueurs
Un spectateur ou un joueur sans Pokémon ne doit jamais être mis dans un combat (`Parties.canFight`).
- **Combat figé dans les tests** : le serveur de test a une distance de simulation de 0. L'animation d'envoi d'un Pokémon ne finit jamais s'il est hors du tronçon du joueur. `join` la règle à 10.

## Stade
- **Chunks gardés chargés** : sans ticket (`ArenaStructure.HOLD`), chaque bloc posé loin des joueurs recharge son chunk et fige le serveur.
- **Pose chunk par chunk** (`ArenaFile.order`) : couche par couche, la première fait de l'ombre sur tout le terrain et l'image se fige chez les joueurs proches.
- **Toit** : le stade est au-dessus du point de départ du monde. `ArenaZone` redescend sur le terrain un joueur sans lit qui réapparaît.
- **Plateau** : il est à 1 000 blocs du départ. `Plateau.tickBuilding` attend que ses chunks soient chargés en arrière-plan avant de poser quoi que ce soit.
- **Joueurs prêts tout de suite** : le stade se pose dès la dernière manche, sinon le reste se colle d'un coup à l'entrée et le jeu se fige.
- Le stade est sombre par endroits : `ArenaZone.noSpawn` y bloque les apparitions de Minecraft (mixin) et de Cobblemon.

## Enregistrement toutes les 30 s (2026-12-25)
- Minecraft n'enregistre les joueurs que toutes les 5 min, mais les blocs et coffres en continu. `PlayerSaves` enregistre donc les joueurs toutes les 30 s, comme Cobblemon ses équipes.
- Les fichiers sont écrits hors du fil du jeu : sur le PC de Yann, `PlayerList.saveAll()` y prenait 41 ms en général, une fois 1,1 s. Attendre la fin de l'écriture (`writing.join()`) avant que Minecraft n'écrive les mêmes.
- Ne pas appeler `saveEverything` à la place : il réécrit aussi les entités et les chunks.
- En solo, l'inventaire de l'hôte est relu dans `level.dat`, pas dans `playerdata`.
- Restent à 5 min : succès, statistiques, objets posés au sol et autres entités. Mettre le jeu en pause en solo enregistre tout.
