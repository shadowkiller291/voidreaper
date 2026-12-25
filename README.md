# VoidReaper

Mod Minecraft Forge 1.20.1 (Forge 47.x), Java 17. Identifiant technique : `voidscythe`.

## Développement

- Lancer le client : `./gradlew runClient` (Windows : `gradlew.bat runClient`).
- Compiler et vérifier les ressources JSON : `./gradlew build`.
- Le JAR de production est généré dans `build/libs/`. Utiliser l'artefact renommé sans le suffixe `-unobfuscated`, après vérification du résultat de compilation.

## Structure

- `src/main/java/fr/voidscythe/` : logique Java du mod.
- `src/main/resources/META-INF/` : métadonnées Forge.
- `src/main/resources/assets/voidscythe/` : modèles, textures, langues et ressources client.
- `src/main/resources/data/voidscythe/` : données du mod, dont la capability Epic Fight.
- `docs/` : documentation, sources de conception, archives et diagnostics.

## Epic Fight

Epic Fight est déclaré comme dépendance optionnelle dans `mods.toml`. La capability actuelle de l'arme est dans `src/main/resources/data/voidscythe/capabilities/weapons/void_scythe.json`.

Les animations personnalisées doivent être vérifiées contre la version réellement ciblée d'Epic Fight (20.15.5) et EDP (2.5.6). La documentation d'adaptation Antitheus se trouve dans `docs/animations/`. Les ressources de conception ne sont pas automatiquement des animations chargées en jeu.

## Progression et commandes

Voir [LISEZMOI-VOIDREAPER.txt](LISEZMOI-VOIDREAPER.txt) pour les commandes, compétences et paliers actuellement documentés.

## Dépendances

Ne pas ajouter les JAR d'Epic Fight ou de Weapons of Miracles au dépôt. Epic Fight est fourni séparément par l'utilisateur. Weapons of Miracles est une référence d'étude, pas une dépendance runtime de VoidReaper.
