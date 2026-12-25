# Animations VoidReaper

## Cible technique

- Minecraft 1.20.1 / Forge 47.x.
- Epic Fight 20.15.5.
- EDP 2.5.6 si nécessaire au format de chargement retenu.
- Moveset original VoidReaper ; Weapons of Miracles sert uniquement de référence d'étude.

## Direction artistique et pose de maintien

- La faux est tenue derrière le personnage.
- La lame pointe vers le haut.
- Le manche remonte derrière l'épaule et le corps.
- Les deux mains participent à une prise stable si le style d'arme final est à deux mains.
- La pose doit être une vraie pose de combat/locomotion Epic Fight, pas seulement une transformation du modèle d'inventaire.

## Mouvements prévus

1. Idle : attente avec respiration légère, micro-ajustements du poids et faux maintenue derrière l'épaule.
2. Walk et run : la faux reste attachée aux mains, sans traverser le corps ni changer brutalement d'orientation.
3. Attaque 1 : balayage horizontal ample.
4. Attaque 2 : retour ascendant.
5. Attaque 3 : balayage rotatif avec rotation du bassin et du torse.
6. Attaque 4 : frappe lourde descendante.
7. Attaque 5 : balayage final large.
8. Dash et attaque aérienne.
9. Compétences, garde et rupture de garde.

## Adaptation Antitheus

Antitheus (Weapons of Miracles) a été étudié précédemment : squelette de 20 articulations, transformations articulaires et séquences de mouvement horodatées, avec les animations référencées dans `WOMAnimations.class`. Les données ne sont pas des fichiers JSON d'animation autonomes.

L'adaptation doit être une reconstruction, pas une copie brute :
- conserver seulement les principes biomécaniques utiles (anticipation, transfert du poids, rotation coordonnée, trajectoire de l'arme et récupération) ;
- réécrire les trajectoires et le timing pour une faux et le style VoidReaper ;
- renommer tous les identifiants et retirer toute référence WOM/Antitheus du runtime ;
- créer une pose de maintien spécifique, lame vers le haut et arme derrière le personnage ;
- synchroniser les fenêtres d'impact avec la trajectoire réelle de la lame ;
- vérifier le format exact d'animation et l'API sur Epic Fight 20.15.5 avant d'ajouter les ressources runtime.

## État de l'intégration

Le dépôt ne contient actuellement pas le JAR de Weapons of Miracles ni les données brutes de `WOMAnimations.class`. Les animations personnalisées runtime ne sont donc pas encore intégrées. Ne pas ajouter de faux JSON ou de pseudo-animations qui seraient ignorés ou feraient échouer le chargement. Il faut récupérer le JAR de référence pour extraire les séquences nécessaires, puis les réécrire et les valider pour VoidReaper.

Le dossier `cascadeur/` est réservé aux fichiers d'animation source exportés depuis Cascadeur ; les exports ne deviennent pas automatiquement des animations Epic Fight.
