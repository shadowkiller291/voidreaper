# Animations VoidReaper

## Cible technique

- Minecraft 1.20.1 / Forge 47.x / Java 17.
- Epic Fight 20.15.5 obligatoire.
- EDP 2.5.6 reste une dépendance optionnelle.
- Namespace runtime : `voidscythe`.
- Registre : `src/main/java/fr/voidscythe/VoidAnimations.java`.

## Pose de maintien

La direction retenue est une faux portée derrière le personnage, lame vers le haut, avec une prise stable à deux mains. Le générateur utilise la pose d'attente Antitheus comme référence de posture, puis applique des corrections et des mouvements propres à VoidReaper. La validation définitive de la position de la lame et des deux mains doit se faire dans le client Minecraft : un JSON valide ne prouve pas à lui seul que le rendu en jeu est correct.

## Moveset runtime intégré

| Ressource | Mouvement |
|---|---|
| `void_scythe_auto_1` | Balayage horizontal |
| `void_scythe_auto_2` | Retour ascendant |
| `void_scythe_auto_3` | Rotation complète et balayage circulaire |
| `void_scythe_auto_4` | Frappe lourde descendante |
| `void_scythe_finisher` | Finisher original du Néant |
| `void_scythe_dash` | Fente rapide |
| `void_scythe_idle` | Attente et maintien |
| `void_scythe_walk` | Marche |
| `void_scythe_run` | Course |

Les six animations d'attaque possèdent des métadonnées de traînée dans le sous-dossier `combat/data/`. La capability relie les six attaques à la chaîne de combos et les trois mouvements de vie à `idle`, `walk` et `run`.

## Génération et validation

`tools/generate_void_animations.py` lit la première pose de `antitheus_idle.json` depuis le JAR WOM fourni en argument. Les neuf clips et leurs matrices sont ensuite reconstruits à partir de tableaux de poses originaux. Les courbes de mouvement Antitheus ne sont pas copiées. Aucun JAR tiers n'est placé dans le JAR final.

La CI :
1. récupère WOM et Epic Fight depuis la branche de stockage, sans l'écrire ;
2. génère les ressources Epic Fight VoidReaper ;
3. ajoute les JSON générés à la branche de travail ;
4. lance `gradlew build`, qui vérifie aussi la syntaxe JSON.

La compilation et la validation JSON ne remplacent pas le test en jeu. Vérifier les transitions entre les attaques, le contact de la lame, les traînées, le maintien à deux mains et la lame orientée vers le haut.
