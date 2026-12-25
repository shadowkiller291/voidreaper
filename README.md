# VoidReaper

Mod Minecraft Forge 1.20.1 : une faux unique qui évolue avec les âmes récoltées.

## Environnement
- Minecraft : 1.20.1
- Forge : 47.4.32
- Java : 17
- Epic Fight : intégration optionnelle, à installer dans une version compatible 1.20.1.

## Compiler
Depuis la racine du dépôt :

```bash
./gradlew clean build
```

Sous Windows :

```bat
gradlew.bat clean build
```

Le JAR est généré dans `build/libs/`. Utiliser l'artefact remappé sans le suffixe `-unobfuscated` lorsqu'il est produit par la tâche Forge Renamer.

## Sources
- Code Java : `src/main/java/fr/voidscythe/`
- Ressources Minecraft : `src/main/resources/`
- Configuration Epic Fight : `src/main/resources/data/voidscythe/capabilities/weapons/`
- Modèle OBJ : `src/main/resources/assets/voidscythe/models/item/obj/`
- Textures : `src/main/resources/assets/voidscythe/textures/`

## État de l'intégration Epic Fight
La configuration actuelle déclare la catégorie `greatsword` et utilise les combos standards `twohand_greatsword`. Les animations personnalisées ne sont pas encore présentes : le dossier `animmodels/animations` est réservé à leur intégration future.

La pose de tenue Epic Fight n'est pas définie par les transformations d'affichage du modèle Minecraft. Ces transformations concernent les vues vanilla de l'objet ; la pose en main dans Epic Fight devra être réalisée avec le système de pose/moveset compatible avec la version installée.

## Commandes de test
- `/voidscythe` : obtenir l'exemplaire unique (permission opérateur).
- `/voidlevel <1-200>` : régler le niveau pour les tests (permission opérateur).

## Documentation
Voir [LISEZMOI-VOIDREAPER.txt](LISEZMOI-VOIDREAPER.txt) pour les commandes, les compétences et les paliers.
