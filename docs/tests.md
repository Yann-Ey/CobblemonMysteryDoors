# Cahier de tests : Portes mystère

Règle : un test est **OK** seulement avec une preuve (capture d'écran ou ligne de log). Sinon il est **KO** ou **NON TESTÉ**.

## Joués par la machine (`./gradlew test runGametest`, joueurs simulés)
- Partie complète à deux : manches, pari, bonus et malus, préparation, combat final.
- Partie seul, et fabrication de tous les types d'indices.

## Vus dans un vrai jeu (2026-12-22, un joueur piloté par un script et un joueur simulé)
- **OK** : menu, écrans des 10 types d'indices, vue en grand, liste de noms, deuxième indice, ouverture, résultat, vue des deux couloirs.

## Joués avec deux vrais jeux connectés au même serveur (2026-12-22, joueurs pilotés par un script)
- **OK** : clic droit avec la clé (sur la porte et sur l'écran), les trois jokers, refus d'un joker au mauvais moment, pari juste, échange forcé, temps écoulé, déconnexion et retour en pleine manche.
- **OK** : porte dorée, préparation, `/pret` sans être opérateur, combat 6 contre 6 joué jusqu'au bout dans un stade d'essai, victoire, défaite et bilan.
- **OK** : les cris des Pokémon sont bien lancés par le jeu (dans le journal, pas à l'oreille).
- **OK** : le vrai jar avec Sodium, Iris et le shader Complementary Reimagined (écrans et indices lisibles).
- **OK** : menu en stand, enseignes, manches et chrono, jokers restants, notifications, touche H, sur une partie de 3 manches jouée jusqu'à la victoire (sans shader).

## Les 8 indices de la 0.3.0 (2026-12-22, un vrai jeu piloté par un script)
- **OK** : les huit types sur le mur et en grand, textes et images lisibles, menu à 18 cases.
- **OK** : musique avec des sons d'essai. Les fichiers ne sont que chez l'hôte ; l'enregistrement de la sortie audio du jeu contient bien les trois sons, 12 secondes chacun. Un fichier au nom d'un lieu donne bien des Pokémon de ce lieu (0.3.2). « Réécouter » et le deuxième indice marchent pendant la lecture.

## Bonus et malus de la 0.4.0 (2026-12-22, deux vrais jeux connectés, pilotés par un script)
- **OK** : tirage annoncé, menu, flair visible de son seul propriétaire, cadenas posé en visant une porte adverse, porte fermée refusée, chrono de 10 s puis porte au hasard.

- **OK** : nouveau décor vu de jour, de nuit, portes ouvertes et manche dorée (un vrai jeu). Le cadenas n'a pas été revu dans ce décor.
- **OK** : salles rondes vues dans un vrai jeu : portes fermées, écran de choix, portes ouvertes (sans shader). Cadenas et manche dorée vus aussi.
- **OK** : chacun son tour, avec un serveur et deux vrais jeux : portes du suivant cachées, cadenas et chrono pendant le tour de l'autre, échange en fin de manche, manche dorée.

## À voir en jeu (NON TESTÉ)
- P1. Stade réel (fichier absent du cloud).
- P2. Volume et rythme des sons à l'oreille.
- P3. Difficulté des indices et plaisir de jeu entre deux vraies personnes.
- P4. De vraies musiques, et leur envoi à un ami par Internet.
- P5. Donner un objet à tenir pendant la préparation.
