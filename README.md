# VoidReaper

Mod Minecraft Forge 1.20.1 (Forge 47.x), Java 17. Identifiant technique : `voidscythe`.

## Développement

- Lancer le client : `./gradlew runClient` (Windows : `gradlew.bat runClient`).
- Compiler et vérifier les ressources JSON : `./gradlew build`.
- Le JAR de production est généré dans `build/libs/`. Vérifier le JAR renommé sans le suffixe `-unobfuscated`.

## Structure

- `src/main/java/fr/voidscythe/` : logique Java du mod et registre des animations Epic Fight.
- `src/main/resources/META-INF/` : métadonnées Forge.
- `src/main/resources/assets/voidscythe/` : modèles, textures, langues et animations.
- `src/main/resources/data/voidscythe/` : données du mod, dont la capability Epic Fight.
- `tools/` : générateur reproductible des animations.
- `docs/` : documentation, sources de conception, archives et diagnostics.

## Epic Fight et animations

Epic Fight **20.15.5** est une dépendance obligatoire. Le JAR n'est pas embarqué dans VoidReaper : pour compiler localement, placer `epic-fight-20.15.5-mc1.20.1-forge.jar` dans `libs/`. Le workflow CI le récupère depuis la branche de stockage `shadowkiller291-patch-1`.

Le registre Java est dans `VoidAnimations.java`. Les ressources runtime sont dans `assets/voidscythe/animmodels/animations/` et la capability `data/voidscythe/capabilities/weapons/void_scythe.json` les relie au moveset.

Le générateur `tools/generate_void_animations.py` utilise uniquement la première pose d'attente Antitheus comme référence de prise. Il crée ensuite des courbes et des timings VoidReaper originaux : balayage horizontal, retour ascendant, rotation, frappe lourde, finisher, dash, idle, walk et run. Il ne copie ni le maillage, ni l'armature WOM, ni les courbes d'animation Antitheus.

Pour régénérer les ressources :
```bash
python tools/generate_void_animations.py --wom-jar work/mods/wom.jar
```

La CI télécharge les JAR de référence en lecture seule, génère les ressources, les commit sur `rebuild/organization-docs`, puis compile le mod. La branche de stockage n'est jamais modifiée. Les animations doivent encore être vérifiées visuellement en jeu, notamment la prise à deux mains et l'orientation de la lame vers le haut derrière le personnage.

## Progression et commandes

Voir [LISEZMOI-VOIDREAPER.txt](LISEZMOI-VOIDREAPER.txt) pour les commandes, compétences et paliers actuellement documentés.
