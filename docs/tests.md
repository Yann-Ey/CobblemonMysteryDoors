# Cahier de tests : Portes mystère

Règle : un test est **OK** seulement avec une preuve (capture d'écran ou ligne de log). Sinon il est **KO** ou **NON TESTÉ**.

## Joués par la machine (`./gradlew test runGametest`, joueurs simulés)
- Partie complète à deux : manches, pari, jokers, préparation, combat final.
- Partie seul, et fabrication de tous les types d'indices.

## Vus dans un vrai jeu (2026-12-22, un joueur piloté par un script et un joueur simulé)
- **OK** : menu, écrans des 10 types d'indices, vue en grand, liste de noms, deuxième indice, ouverture, résultat, vue des deux couloirs.

## À voir en jeu (NON TESTÉ)
- P1. Clic droit avec la clé et les trois jokers.
- P2. Cri du Pokémon et autres sons (pas de son dans le cloud).
- P3. Stade réel et combat final entre deux vrais joueurs (fichier du stade absent du cloud).
- P4. Affichage avec un shader.
- P5. Difficulté des indices et rythme d'une vraie partie.
