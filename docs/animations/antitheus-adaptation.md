# Plan d'adaptation Antitheus vers VoidReaper

## Référence

L'analyse antérieure de Weapons of Miracles a identifié :
- `WOMAnimations.class` comme conteneur de références/données d'animation ;
- un rig de 20 articulations ;
- des matrices de transformation par articulation ;
- des séquences de mouvement horodatées et des données d'influence.

Les noms de mouvements repérés comprenaient notamment `ANTITHEUS_AUTO_1` à `ANTITHEUS_AUTO_4`, `ANTITHEUS_AGRESSION` et `ANTITHEUS_GUILLOTINE`, ainsi que des variantes de déplacement et Ascended.

## Réinterprétation VoidReaper

| Source d'étude | Nouvelle intention VoidReaper |
|---|---|
| Antitheus Auto 1 | Balayage horizontal d'ouverture |
| Antitheus Auto 2 | Retour ascendant |
| Antitheus Auto 3 | Rotation complète et balayage circulaire |
| Antitheus Auto 4 | Frappe lourde descendante |
| Antitheus Agression / finisher | Cinquième coup final original, à définir dans la séquence VoidReaper |
| Mouvements de déplacement | Locomotion avec la faux maintenue derrière l'épaule |

Ce tableau est une correspondance de conception, pas une affirmation que les données source ont déjà été converties.

## Règles de transformation

1. Ne pas réutiliser les noms, identifiants ou ressources Antitheus dans le mod final.
2. Refaire les arcs de la lame, les orientations de prise et les durées pour le gabarit de la faux Void.
3. Réécrire les courbes articulaires : épaules, bras, avant-bras, mains, colonne, bassin et jambes.
4. Préserver une anticipation lisible, un impact net et une récupération contrôlée.
5. Empêcher les mains de glisser sur le manche et garder la faux solidaire de la prise.
6. Tester la transition entre chaque attaque et les animations idle/walk/run.
7. Associer les fenêtres de dégâts aux images de contact réelles, sans double traitement Java/Epic Fight.

## Source manquante

Le dépôt VoidReaper actuel ne contient pas le JAR WOM ni `WOMAnimations.class`. Les descriptions ci-dessus proviennent de l'inspection précédente, mais les courbes et valeurs numériques originales ne sont pas présentes dans le dépôt. L'extraction du JAR source est nécessaire avant une conversion fidèle et vérifiable.
