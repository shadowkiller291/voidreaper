# Adaptation Antitheus vers VoidReaper

## Référence technique vérifiée

Le JAR `WeaponsOfMiracles-2.0.171-mc1.20.1-forge.jar` est conservé dans la branche de stockage `shadowkiller291-patch-1`. Il a été inspecté sans modifier cette branche.

Epic Fight 20.15.5 charge les clips depuis `assets/<namespace>/animmodels/animations/<chemin>.json`. Les clips standard utilisent une propriété `animation` contenant des pistes nommées par articulation, avec des temps et des matrices 4x4. WOM enregistre ses identifiants via `AnimationManager.AnimationRegistryEvent` et `AnimationBuilder.nextAccessor`. VoidReaper utilise la même API publique d'Epic Fight, sans appeler de classes internes WOM.

Le rig BIPED comporte les articulations utiles à la chaîne de mouvement : Root, bassin/jambes, Torso, Chest, Head, épaules, bras, mains, Tool_R et Tool_L. Les animations Antitheus fournissent une référence de posture et de coordination, pas un format JSON autonome à déposer tel quel.

## Réinterprétation VoidReaper

| Référence de conception | Animation VoidReaper |
|---|---|
| Antitheus Auto 1 | Balayage horizontal d'ouverture |
| Antitheus Auto 2 | Retour ascendant |
| Antitheus Auto 3 | Rotation complète et balayage circulaire |
| Antitheus Auto 4 | Frappe lourde descendante |
| Antitheus Guillotine / Agression | Finisher original du Néant |
| Posture Antitheus idle | Garde arrière adaptée à la faux Void |

Le générateur ne copie pas les courbes Antitheus, le maillage, les textures ou le fichier d'armature WOM. Il prélève uniquement la première pose d'attente comme point de départ, puis applique des trajectoires, timings, rotations et identifiants réécrits pour VoidReaper. Une correction de prise rapproche la main gauche du manche ; le joint Tool_R reçoit une rotation locale de 180° autour de Y, car l'extrémité de lame du modèle Void est sur l'axe Z négatif. Cela fait pointer la lame vers le haut tout en gardant l'arme derrière le personnage.

## Implémentation

- `VoidAnimations.java` enregistre cinq `BasicAttackAnimation`, un `DashAttackAnimation`, une `StaticAnimation` d'attente et deux `MovementAnimation`.
- Les ressources JSON sont dans `assets/voidscythe/animmodels/animations/biped/`.
- Les fenêtres de traînée sont dans `combat/data/` et utilisent `Tool_R`.
- La capability `void_scythe.json` référence les six attaques et les trois animations de vie.
- `epicfight` est une dépendance obligatoire dans `mods.toml`; le JAR reste compile-only et n'est jamais embarqué dans le mod.

## Contrôles encore nécessaires en jeu

La CI vérifie la compilation et la syntaxe JSON, mais elle ne lance pas un client Minecraft. Il faut donc vérifier :
1. la faux derrière le personnage et la lame vers le haut ;
2. la prise des deux mains sur le manche ;
3. l'absence de torsion ou de traversée du corps ;
4. le contact de la lame avec les fenêtres de dégâts ;
5. les transitions entre idle, marche, course, dash et les cinq attaques ;
6. la traînée de la lame et le retour à la garde après le finisher.

La branche de stockage des mods reste strictement en lecture seule.
