# War Machine et le Faucon (1.10)

Notes pour commencer, écrites le 28 décembre 2026, juste après la 1.9.0. **Le Faucon est codé (1.12.0), War Machine aussi (1.13.0)**, dans son allure carrée d’*Iron Man 2*. L'auteur a décidé l'étape et son ordre ([feuille de route](2026-12-26-feuille-de-route.md)) ; tout le détail ci-dessous est une **proposition**, à lui montrer avant de coder.

## Proposition

### War Machine
- Une armure de la famille Stark, `war_machine` : grise et noire, massive, carrée, réacteur rond, dans l'allure de celle de Rhodes. Elle marche avec la voie `iron_man` et son réacteur, comme les Mark. Pas de nouvelle voie.
- `SuitEquipMode.WALK_IN` : elle s'ouvre et se referme sur son porteur, comme les Mark 43 et 45.
- Elle vole moins vite que les autres et encaisse mieux : tout est dans l'armement.

| Touche | Arme | Ce qui existe déjà |
|---|---|---|
| Principale | canons des avant-bras, tenus, tir balayé | `SuitWeapons.SHOULDER_GUNS` pour les tirs |
| Secondaire | mitrailleuse d'épaule, qui monte en régime puis chauffe | `ChanneledAbility`, ressource `OVERHEAT` |
| Emplacement 6 | boîte à missiles sur l'autre épaule | `IronManAbilities.MISSILES`, `MicroMissile` |
| Emplacement 7 | un seul gros missile anti-bunker, long à recharger (clin d'œil : il peut rater) | `Phase2SuitWeapons.BUNKER_BUSTER`, `HeavyMissile` |

La mitrailleuse est modelée, tourne vraiment et se replie dans le dos : c'est elle qu'on doit reconnaître.

### Le Faucon
- Aucun pouvoir : c'est un homme entraîné et un équipement. Il entre donc dans la voie `agent`, qui va avec toutes les autres.
- **Les ailes EXO-7** : portées dans le dos (`GearSlot.BACK`, à la place de la cape de lévitation). Elles se déploient d'un double espace, planent, et de petits réacteurs dorsaux poussent en vidant une réserve. Plus rapides qu'une armure en ligne droite, mais on ne reste pas sur place.
- **Ailes repliées devant soi** : un bouclier tant que la touche est tenue ; il arrête les tirs, pas les coups dans le dos.
- **Redwing**, le drone : part devant, marque les ennemis pour son maître, tire un peu, revient. Un seul à la fois.
- **Pistolets-mitrailleurs** jumeaux, courts, utilisables en vol.
- Costume (casque à lunettes, plastron) dessiné comme les autres, sans pouvoir propre.

Ce qui sert de base : `WebWings` (planer sans élytres, `EntityElytraEvents.CUSTOM`), `HoverFlight.addSource`, `WaspAbilities` (ailes et ressource), `SuitLimbsLayer` (ailes dessinées sur le corps), `ScoutDrone` (drone qui suit et montre ce qu'il voit), `ShieldGuard` (garde tenue).

### Comment on les obtient
- War Machine : à fabriquer au portique après la Mark II, avec les alliages existants. **Aucune recette ne demande une armure précédente.**
- Ailes : plans gardés dans un avant-poste du S.H.I.E.L.D., puis fabrication ; une petite mission de Nick Fury y mène, hors des cinq actes.

## À demander à l'auteur
1. Le Faucon dans la voie `agent`, ou sa propre voie avec son arbre de compétences ?
2. War Machine : l'armure de *Civil War* / *Infinity War* (plus ronde), ou celle d'*Iron Man 2* (plus carrée) ?
3. Une mission de Fury pour les ailes, ou une simple recette ?
4. Les deux ensemble en 1.10, ou War Machine d'abord ?

## Où déclarer une armure
Suivre `mark45` (réacteur) et `wasp` (ailes, sans réacteur), ajoutées en 1.7.1 : `git show dc0ca5b --stat`.

- Jeu : `Phase3Suits` (définition **et** `ALL`), `Phase3Items` (solidité, résistance), une classe d'armes à part comme `Mark45Weapons`, enregistrée dans `Phase3Abilities` ; vitesse et poids dans `SuitTraits` ; `HeroHealth.add` pour un costume sans réacteur ; `SuitCall` si on peut l'appeler ; `GearSlot` pour un objet d'équipement (l'ordre des emplacements est un format de sauvegarde : n'ajouter qu'à la fin).
- Dessin : `tools/gen_suit_models.py` (armure dans `SUITS`, ailes et armes articulées dans `LIMBS`), aperçu sans lancer le jeu : `python tools/preview_suits.py war_machine` puis `build/suits.png`. Icônes de capacités : `tools/drawn_icons/` et `tools/gen_drawn_icons.py`.
- Client : `SuitLimbsLayer`, `ArcReactorLayer` (forme du réacteur), `BodyAnim` (poses), `NewSuitsFx` (tirs).
- Données : `McuRecipeProvider`, `McuAdvancementProvider`, `McuItemTagProvider` (réparation), `McuTranslations`, puis `./gradlew runDatagen`.
- Textes en français (vouvoiement) et en anglais.

## Niveau attendu
Même niveau de détail que les autres armures : plaques modelées, jamais de grosses boîtes ni de peau plate. Montrer des captures à l'auteur avant de publier.

## Vérifier
- Scènes à ajouter dans `NewSuitScenes`, sur le modèle de `mark45` et `ant:wasp` : port, chaque arme, vol, mort et reconnexion en vol, manque d'énergie, ailes et cape de lévitation, ailes et Hulk.
- À deux joueurs (`duo suits`) : ailes, mitrailleuse et drone vus par l'autre.
- Rejouer seulement ce qui dépend du code touché : `mark45` si `SuitWeapons` change, `spider` si `WebWings` change, `ant:wasp` si `HoverFlight` ou `SuitLimbsLayer` change.

## Ensuite
Soldat de l'hiver et Hawkeye, Wanda, Captain Marvel, les Gardiens ; puis d'autres événements.
