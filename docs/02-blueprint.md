# 02 — Blueprint du dépôt

## 1. Principes

1. **Un seul projet Gradle**, deux *source sets* séparés par Loom (`splitEnvironmentSourceSets`) :
   - `src/main` : commun + serveur (gameplay, états, réseau). Ne référence **jamais** une classe client.
   - `src/client` : rendu, HUD, input, FX, datagen. Le compilateur garantit la séparation client/serveur.
2. **Tout pouvoir passe par `CastPipeline`.** Items/armures ne contiennent aucun effet : ils *donnent accès* à une ability via un `AbilityProvider`.
3. **États serveur → client uniquement par attachments synchronisés et block entities.** Les paquets S2C sont purement cosmétiques.
4. **Records immuables** pour tous les états : une modification = un `setAttached` = une synchro garantie.
5. **Ids figés** : un id enregistré n'est jamais renommé (sinon perte d'items dans les sauvegardes).

## 2. Arborescence

```
mcu-mod/
├── BRIEF.md
├── build.gradle · settings.gradle · gradle.properties · gradle/ (wrapper 9.9.4)
├── docs/
│   ├── 01-audit-26.3.md            audit cible + plan de vérification
│   ├── 02-blueprint.md             ce document
│   ├── 03-blockbench-datagen-checklist.md
│   ├── palette.json                charte couleurs MCU (source unique)
│   └── plans/…                     plan d'implémentation
├── tools/                          générateurs Python : textures, modèles 3D, icônes, worldgen, butins
└── src/
    ├── main/java/com/mcumod/
    │   ├── McuMod.java                         entrypoint commun
    │   ├── core/
    │   │   ├── McuCore.java                    ABILITIES / INPUT_ROUTER / PIPELINE
    │   │   ├── abilities/                      moteur unifié (Mécas, Pouvoirs, Magie)
    │   │   │   ├── AbilityId, Ability, AbilityCost, AbilityContext, AbilitySource
    │   │   │   ├── ResourceType, ResourcePool, CooldownTracker
    │   │   │   ├── ActionSlot, AbilityProvider, InputRouter
    │   │   │   ├── CastPipeline, CastResult, AbilityCaster, ServerPlayerCaster
    │   │   │   └── hooks/ BarrierComponent, ProjectionZone, TrajectorySolver
    │   │   ├── attachment/  McuAttachments, McuCodecs, HeroProfile, SuitLock
    │   │   ├── network/     McuNetworking, ActivateSlotPayload (C2S), CastEventPayload (S2C)
    │   │   ├── phase/       ModPhase, PhaseModule, ModPhases
    │   │   ├── suit/        SuitDefinition, SuitEquipMode, SuitPiece, PlatformSequence, PlatformRig, PlatformCells, LineSequence, LineRig, LineCells, LineMatch
    │   │   ├── progression/ HeroPath, SkillTree, SkillNode, HeroProgress, HeroPowers, HeroExperience
    │   │   ├── combat/ entity/   Combat, FallGuard, ReturningWeapon (bouclier, Mjolnir)
    │   │   ├── portal/      PortalFrame (géométrie pure), PortalMark, Destinations, PortalSight
    │   │   ├── dimension/   ReturnAnchor
    │   │   └── zone/        FrozenZones (temps arrêté)
    │   ├── core/alert/      Alert, Alerts (bandeau d'alerte), WorldEvent (ce qu'un événement devra dire)
    │   ├── phases/stark/    courant, machines, stations de charge (station/), ordres et armures prêtées (ward/) (§8, §8 bis)
    │   ├── phases/side/     les camps : S.H.I.E.L.D., HYDRA, trahisons (§8 ter)
    │   ├── phases/contract/ les contrats et leurs disputes (§8 ter)
    │   ├── phases/story/    l'histoire : actes, missions, HYDRA, S.H.I.E.L.D. (§8 ter)
    │   ├── phases/invasion/ l'invasion de New York : le trou dans le ciel, les vagues, les Chitauris (§8 quater)
    │   ├── phases/phase2/   Phase2Module + item/ entity/ ability/ world/
    │   └── phases/phase1/
    │       ├── Phase1Module.java, Phase1SuitRules.java
    │       ├── item/    Phase1Suits, Phase1Items, MarkSuitPieceItem, ArcReactorItem
    │       ├── block/   Phase1Blocks, ArmorGantryBlock, ArmorGantryBlockEntity
    │       └── ability/ Phase1Abilities, RepulsorShotAbility
    ├── main/resources/  fabric.mod.json, assets/mcu/{equipment,textures}
    ├── main/generated/  sortie datagen (versionnée, ne pas éditer à la main)
    ├── client/java/com/mcumod/client/
    │   ├── McuModClient.java
    │   ├── mixin/   AvatarRendererMixin (attachments → render state)
    │   ├── render/  ArcReactorLayer, ArmorGantryRenderer(+State), GeometryUtil, McuRenderData
    │   │   └── portal/ SlingPortalRenderer, LivePortals, WorldView (second rendu), PortalCrossing, PortalView (repli peint)
    │   ├── hud/ gui/ HeroHud (jauges + barre de capacités), SkillScreen (touche K), Sheet (l'habillage commun des écrans)
    │   ├── light/   DynamicLights
    │   ├── input/   McuKeyMappings
    │   ├── fx/      CastFxHandler
    │   └── datagen/ McuDataGenerator + providers (modèles, recettes, tags, loot, lang fr/en)
    └── test/java/…  tests unitaires du core (sans démarrer le jeu)
```

Le brief prévoyait des dossiers `core/`, `phases/`, `client/`, `datagen/` : ce sont des **packages**. `datagen/` vit dans le source set client parce que la génération des modèles Fabric exige l'environnement client.

## 3. Classes clés

| Classe | Rôle |
|---|---|
| `AbilityId` | Identifiant `namespace:path` sans dépendance Minecraft (testable). Convention : `mcu:<nom>`, sans préfixe de phase (les ids `p2_…` du brief n'ont pas été repris). |
| `ResourceType` | Jauge déclarée par **id texte** (`arc_energy`, `stamina`, `overheat`, `mystic_mana`). Extensible : une phase peut en enregistrer d'autres. `MYSTIC_MANA` est enregistré mais `activeByDefault = false`. |
| `ResourcePool` | Record immuable `values{id→float}` + `enabled{id}`. Les ids inconnus sont conservés (une sauvegarde v2 rouverte en v1 ne perd rien). `tick(n)` régénère par lots. |
| `CooldownTracker` | `id → gameTime de disponibilité`. Pas de décompte par tick → pas de synchro pendant le refroidissement. |
| `ChannelTracker` | Pouvoirs maintenus : actifs tant que la touche est enfoncée et que l'énergie suffit, sans durée maximale. La surchauffe ne les coupe pas, elle empêche de les relancer. Seules les incantations (portail, Miroir, Bifrost) finissent d'elles-mêmes ; leur touche doit alors être relâchée. |
| `CastPipeline` | 1) prérequis → 2) ressources/surchauffe/cooldown (sans rien consommer) → 3) `execute` serveur → 4) commit coûts + cooldown + `emitCastEvent`. Un échec d'exécution ne coûte rien. |
| `InputRouter` / `AbilityProvider` | Slot générique (`PRIMARY/SECONDARY/UTILITY/ULTIMATE`) → ability selon l'équipement. Priorité : une phase ultérieure peut surcharger une précédente. |
| `BarrierComponent` | Garde directionnelle (cône) ou sphérique ; réduction + coût par coup. Bouclier v1 → mandalas v2. |
| `ProjectionZone` | Zone/ancre temporaire (centre, rayon, expiration). Champs de confinement → Dimension Miroir. |
| `TrajectorySolver` | Réflexion (ricochet), *homing* (rappel), capture. Bouclier → Mjolnir → portails courts. |
| `SuitDefinition` | Description **déclarative** d'une armure : id, `SuitEquipMode`, pièces, abilities `primary` (gantelets) / `utility` (bottes). Ajouter une armure = ajouter une définition. |
| `SuitEquipMode` | `MANUAL` (prototype), `PLATE_BY_PLATE` (Mark I : à la main ou par la plateforme), `STATION_ONLY` (Mark II–IV et VI), `SUITCASE` (Mark V), `POD` (Mark VII), `ORBITAL` (Hulkbuster), `WALK_IN` (Mark VIII à X, 39, 43, 45, 46 et 47), `MODULAR_ASSEMBLY` (Mark 42), `NANOTECH` (Mark 50, Mark 85). `SuitDefinition.isAutonomous()` : `WALK_IN`, `POD` et `MODULAR_ASSEMBLY`, donc toutes à partir de la Mark VII sauf la Hulkbuster et les nanites. |
| `PlatformSequence` | Horloge pure de la plateforme d'enfilage (repos, pose, retrait, abandon), testée unitairement. `PlatformRig` en tire la pose de chaque bras, `PlatformCells` les 25 blocs. |
| `DresserBlockEntity` | Ce que la plateforme et l'anneau ont en commun, vu par JARVIS à travers `SuitDresser` : le sol remplacé (`FloorPlan`), les 4 pièces, le courant, le nom, qui l'a demandée, et le passage d'une pièce de la machine au porteur. |
| `SuitPlatformBlockEntity` | Au milieu des 25 blocs : l'horloge et le porteur. Serveur autoritaire, client interpolé. |
| `SuitRingBlockEntity` | Au milieu des 27 blocs de l'anneau. Son horloge est la marche elle-même (`RingWalk`, testée) : elle s'arrête avec le porteur et ne recule jamais. `RingRig` en tire la pose des bras et des plaques. |
| `LineSequence` | Horloge pure de la chaîne de production : 4 pièces de 400 tics, attente, abandon. `LineRig` en tire tout ce qui bouge, `LineCells` les 30 blocs, `LineMatch` quel objet va dans quelle case d'une recette. |
| `ProductionLineBlockEntity` | Au milieu de la rangée du fond : le support, ce qui a été pris pour la pièce en cours, l'horloge, le courant, le propriétaire. Une pièce remplace ses ingrédients en un seul tic, au moment où elle est posée ; avant, tout ce qui l'arrête les rend. |
| `LineRecipes`, `LineStock` | Les recettes d'établi chargées dont le résultat est une pièce des Mark II à 47 (un pack de données les change), et ce que contiennent les coffres qui touchent la chaîne. |
| `ArmorGantryBlockEntity` | Ancienne station d'enfilage : ne fait plus que rendre l'armure laissée dans un ancien monde. |
| `PodSortie` | Horloge pure du pod d'une station (`HOME`, `BRINGS`, `DIVES`, `SERVES`, `LEAVES`, `AFAR`, `DOWN`, `FETCHES`, `RETURNS`), testée unitairement. `PodFlight` en tire le chemin, `PodCells` les 12 blocs, `PodMark` l'armure que la rampe attend. |
| `SuitController` *(brief)* | Réparti entre `SuitPlatformBlockEntity.move` (pose/retrait atomique) et `Phase1SuitRules` (verrou `STATION_ONLY`). `WALK_IN` et `MODULAR_ASSEMBLY` : `SuitCall`, `SuitSentry`, `FlyingSuitPiece`. |
| `ArcReactorLayer` | `ArcReactorLayerRenderer` du brief : layer joueur émissive, ancrée au torse, décalée devant le plastron. |
| `SlingPortal` / `PortalFrame` | Paire d'entités : franchissement, élan et projectiles, chunks chargés aux deux bouts. `PortalFrame` est le calcul pur partagé avec le client. |
| `PortalView` | Vue à travers le portail, peinte par lancer de rayons dans une petite texture (voir §8). Tourbillon si la destination n'est pas visible. |
| `MirrorDimension` | Monde parallèle durable (`mcu:mirror_world`), aux mêmes coordonnées que la surface. On en sort là où on se tient ; `/mcu return` pour tous. |
| `MirrorGenerator` | Chaque chunk du miroir est la copie du chunk réel, faite une seule fois, à la première approche. Ensuite il est sauvegardé comme les autres. |
| `Reflections` | Un bloc encore reflété ne donne rien (ni lui, ni expérience, ni seau) et ne se pousse pas. Ses machines (émetteur, chaîne de drones, cœur, console du portail, berceau) répondent « ce n'est qu'un reflet ». Ce qu'on y apporte ou construit est réel. |
| `MirrorLife` | Qui peut vivre dans le miroir : personne n'y naît de soi-même, ni d'un reflet, et aucune base copiée n'y est gardée. Restent ceux qu'on amène, appelle, élève ou construit, et Kaecilius avec les siens. Écarte aussi, à la lecture du disque, les hostiles et gens d'une base des anciens mondes, sauf ceux de quelqu'un (nom, maître, laisse, véhicule, invité). Règles pures testées. |
| `MirrorSight` | Depuis le miroir on voit les joueurs du monde réel, pâles et intouchables ; eux ne voient rien. |
| `AbilityCombo` / `ComboTracker` | Suites de sorts reconnues par le serveur ; le résultat repasse par `CastPipeline`. |
| `core/combo` : `TeamComboTracker` | Combos à deux joueurs, reconnus sans aucune classe du jeu : `Deed` (qui, quoi, sur qui, où, quand), `Relay` (l'un prépare, l'autre déclenche), `Volley` (tant de coups à deux). Sans lien avec `ComboTracker`. |
| `HeroPath` / `SkillTree` | Voies, niveaux, points, nœuds (capacités et passifs) ; touches assignables dans `HeroProgress`. |
| `SkillMap` | Géométrie pure de la carte des compétences : cadre, limites, liens, flèches au bord. Un nœud se place à n'importe quelle colonne et ligne entière, négative comprise. |
| `SkillNode.taught(savoir)` | Compétence qui s'apprend autrement qu'avec des points : `HeroPowers.teach(joueur, savoir)` côté serveur, `knows` des deux côtés. Elle vient seule à son niveau, sans coût, et reste à la réinitialisation. `requires` ne sert alors qu'à la placer sur la carte. Texte à fournir : `knowledge.mcu.<savoir>` (où le trouver). |
| `ModPhases` / `PhaseModule` | Enregistrement par phase, dans l'ordre chronologique. |
| `McuTabs` | Les deux onglets créatifs et leur ordre. Un nouvel objet s'ajoute **ici seulement**, par son id, dans `HEROES` ou `WORLD`, à côté de ce qu'il accompagne, ou dans `LEFT_OUT` avec la raison ; `McuTabsTest` (après le datagen) et la scène `creativetabs` échouent tant qu'il n'est nulle part, ou s'il est à deux endroits. |

## 4. Armures de la Phase 1 (ordre des films, de *Iron Man* à *Avengers*)

| Suit | Id | Pièces | Enfilage | PRIMARY (gantelets) | UTILITY (bottes) |
|---|---|---|---|---|---|
| Prototype de vol (armature répulseurs) | `prototype_rig` | plastron (harnais + gantelets), bottes | `MANUAL` | `repulsor_shot` | aucune* |
| Mark I (grotte, ferraille) | `mark1` | 4 | `PLATE_BY_PLATE` | `flamethrower` | `rocket_jump` |
| Mark II (argent) | `mark2` | 4 | `STATION_ONLY` | `repulsor_shot` | aucune* |
| Mark III (rouge & or) | `mark3` | 4 | `STATION_ONLY` | `repulsor_shot` | aucune* |
| Mark IV (*Iron Man 2*) | `mark4` | 4 | `STATION_ONLY` | comme la Mark III | aucune* |
| Mark V (valise) | `mark5` | 4 | `SUITCASE` | `repulsor_shot` | aucun : elle ne vole pas |
| Mark VI (réacteur triangulaire) | `mark6` | 4 | `STATION_ONLY` | comme la Mark III | aucune* |
| Mark VII (*Avengers*) | `mark7` | 4 | `POD` | comme la Mark III | aucune* |
| Mark VIII, IX, X (*Iron Man 3*) | `mark8` à `mark10` | 4 | `WALK_IN` | comme la Mark III | aucune* |

\* elle vole, par double espace : aucune touche, aucune compétence (`SuitDefinition.flies`, `IronManAbilities.canHover`). `hover_assist` n'est plus que l'ordre donné à JARVIS.

**Équipement propre à chaque armure, d'après les films** (`SuitWeapons`, `Phase2SuitWeapons`, `SuitTraits`). Il vient avec l'armure : aucun point à dépenser. Toutes ont répulseur (R), unibeam (Z) et vol (double espace), sauf la Mark I (aucun des trois) et la Mark V (répulseur seulement). B sert à appeler ou retirer l'armure. V est libre, sauf sur la Mark I : la première capacité en réserve (§7) y va d'elle-même, les autres attendent dans l'écran K.

| Armure | G | Réserve 1 | Réserve 2 | Réserve 3 | Traits |
|---|---|---|---|---|---|
| Mark I | roquette, une à la fois | | | | coups dans le dos × 1,5 |
| Mark II | | | | | givre au-dessus de y 200, les propulseurs lâchent jusqu'à y 160 |
| Mark III | canons d'épaule (3 cibles) | leurres | missile de poignet | | |
| Mark IV | canons d'épaule | leurres | missile de poignet | casque | marche + 12 % |
| Mark V | | | | | la plus fragile ; ne vole pas |
| Mark VI | micro-missiles | grenades | lasers, une seule fois (rechargés par la plateforme d'enfilage) | | marche et mine sous l'eau comme sur terre |
| Mark VII | micro-missiles | | lasers rechargeables | | stable quand elle tire en vol, vol 40 % moins coûteux |
| Mark VIII | micro-missiles | leurres | lasers | canons d'épaule | VII + vol et marche plus rapides |
| Mark IX | micro-missiles | propulseurs latéraux | lasers | leurres | |
| Mark X | micro-missiles | répulseurs de flanc | lasers | leurres | la plus rapide en vol |
| Mark 42 | | | | pilotage à distance | |
| Mark 43 | munitions d'épaule (12 cibles) | scanner infrarouge | missile antibunker | | autonome |
| Mark 45 | fléchettes guidées (8, tout autour) | leurres | rayon convergent (maintenu) | | autonome, réacteur hexagonal |
| War Machine | mitrailleuse d’épaule (maintenue) | micro-missiles | l’Ex-Femme (antibunker) | | canons des avant-bras (R), la plus solide, la plus lente, autonome |
| Mark 46 | micro-missiles | analyse de combat | lasers de main | | autonome |
| Mark 47 | munitions d'épaule | scanner infrarouge | propulseurs de sauvetage | | autonome |
| Mark 50 | arme en nanites | changer d'arme | réparation | propulseurs dorsaux | boîtier (B) |
| Mark 85 | lame d'énergie | bouclier d'énergie | réparation | collecteur de foudre | boîtier (B) ; tirs d'énergie sur R |
| Hulkbuster | `jackhammer` | module de rechange ; accroupi, cage de Veronica | gaz soporifique | poigne de fer | |

- **Mjolnir au sol** (`RestingMjolnir`) : jeté, perdu ou refusé, le marteau n'est jamais un objet flottant. Il tombe, reste debout tête en bas, ne disparaît pas et ne craint rien. Clic droit : un joueur digne le prend, il tremble à peine pour les autres.
- **Mjolnir tourné** (`HammerSpin`) : clic droit maintenu, un emploi ordinaire de l'objet (`use_effects` : ni ralenti, ni privé de course). Ce que tous voient est l'attachement `mcu:hammer_spin`, posé par le serveur à chaque tick selon ce que la main fait vraiment ; il survit au bouton le temps que le marteau s'arrête. `SpinMotion` donne l'angle et la vitesse en fonction du seul temps : deux secondes pour atteindre 97° par tick, puis un arrêt qui finit toujours marteau pendant. Un lâcher, un changement de main ou d'emplacement, la mort, un autre monde, une toile, un étourdissement (lenteur VII ou plus), une monture ou l'indignité y mettent fin.
	- **Lancer** : clic gauche, debout ou accroupi (`ThrowableWeapon.isReady`), aussi pendant que le marteau ralentit, avec la force qui lui reste. `SpunThrow.after(ticks)`, compté par le serveur : jusqu'à ×1,6 de dégâts (×1,3 contre un joueur), ×1,5 de vitesse, ×2 de distance. Le marteau fait demi-tour avant un chunk qui ne vit pas. Le clic droit doit ensuite être relâché avant de resservir.
	- **Geste seul** : `HammerSpin.show(joueur, ticks)`, sans bouton ni force.
	- **Dessin** : `HammerSpinView` ; le bras ne bouge pas, le marteau tourne autour du bout de sa lanière, suivi d'un disque flou. Essai : `MCU_SHOWCASE=hammerspin` (`MCU_PART` : `rules`, `throws`, `look`, ou `films` avec `MCU_GIF=1`, `MCU_FILM` pour un seul), à deux : `tools/duo/run.sh 0.075 heroes`.
- **Appel du marteau** (`HammerCall`) : le propriétaire est le dernier joueur à qui il a obéi, le marteau le retient (`mcu:hammer_owner`). Sans le marteau sur lui, G l'appelle (`mjolnir_call`), sans coût ; marteau en main, cette touche ne fait rien : il revient d'un chunk endormi, d'une autre dimension ou du vide, et fait demi-tour en plein vol. Les marteaux posés sont notés dans l'attachement `mcu:hammers` de l'Overworld. Une armure garde sa propre touche G : assigner alors l'appel à une autre touche. Une ancienne sauvegarde où le lancer avait sa touche y trouve l'appel (`McuCodecs`). Un marteau rangé dans un coffre ou porté par un autre ne vient pas.
- **Équipement de héros** (touche I ou bouton au-dessus de l'inventaire ; `phases/phase2/gear`) : cou (Œil d'Agamotto), poitrine (réacteur), poignets (bracelets Mark VII), doigt (anneau), insigne (S.H.I.E.L.D.), mains (Morsure de la Veuve), ceinture ×2 (grappin, mallette Mark V, balise Veronica). Ce qui est porté marche comme dans l'inventaire. Le réacteur n'est pas rangé là : la case montre et change celui de la poitrine, verrouillée tant qu'une armure est portée. Tout le reste tombe à la mort, sauf `keep_inventory`. Nouvel objet : `GearSlot.items()`, puis `MysticAbilities.carries` ou `Gear.wears`. L'ordre de `GearSlot` est le format de sauvegarde.
- **Touches** : `InputRouter` donne à chaque touche le choix du joueur s'il est utilisable, sinon ce que propose l'équipement ; deux capacités s'échangent (`KeyAssignment`). Souris : gauche = 1, droite = 3, toujours passer par `InputConstants.MOUSE_BUTTON_*`.
- **Costumes** (`Costumes`) : Captain America, armure asgardienne (Thor), robes mystiques (Doctor Strange), combinaison du S.H.I.E.L.D. Dessinés comme les armures (`gen_suit_models.py`), mais sans pouvoir : `SuitDefinition.isPowered()` est faux, donc ni réacteur, ni étincelles à l'enfilage, ni vol. La cape de lévitation va aussi dans la case « Dos » de l'équipement (`CLOAKED`, dessinée par `CloakLayer`), pour se porter par-dessus la tunique.
- **Hulk** : muscles dans `suit_models/hulk.json`, dessinés par `HulkLayer` sur la peau verte. La transformation suit une seule courbe, `HulkAbilities.bulk` (trois poussées en 34 ticks, retour en 24) : le serveur en tire la taille, le client la peau, les muscles, le geste (`TRANSFORM`, `CALM`) et les effets (`HulkFx`). `BodyAnim` la déclenche en voyant `transformed` changer, quelle qu'en soit la cause.
- **Casque** : la touche U (`ToggleHelmetPayload`, `SuitTraits.toggleHelmet`) ouvre ou ferme celui de toute armure ou costume du mod, sans le retirer. Ouvert, il ne protège plus ; un autre casque arrive toujours fermé. La Hulkbuster s'ouvre d'un coup sur le visage, son casque et celui de la Mark 43 ensemble.
- **Par-dessus** (`UnderSuit`) : la Mark V, la Mark VII, la Hulkbuster, la Mark 50 et la Mark 85 se ferment sur ce qui est déjà porté. Rien ne passe par l'inventaire ; chaque pièce du dessous revient quand celle du dessus s'en va. Une seule couche à la fois.
- **Points de vie en plus** (`HeroHealth`), armure complète : prototype 4, Mark I 10, II 12, III et IV 14, V 8, VI 16, VII à IX 18, X 20, 42 16, 43 20, 45 22, 50 28, Hulkbuster 40. Chaque pièce en donne sa part : plastron 40 %, jambes 25 %, casque 20 %, bottes 15 %. Les pouvoirs de Thor donnent 20, marteau en main ou non ; avec une armure, le meilleur des deux compte. La barre garde sa proportion quand elle change, et survit à une déconnexion.
- Avant la Mark VII, tirer des paumes en vol fait reculer (`IronManAbilities.recoil`).
- Au décollage sur ordre de JARVIS, l'élan part toujours avant l'état « en vol ». Dans l'autre ordre, le jeu du joueur, encore les pieds au sol, y voit un atterrissage et coupe le vol.
- `HeavyMissile` : roquette, missile de poignet, grenade, antibunker. Aucun n'abîme les blocs.
- Entre joueurs, chaque arme a sa part de dégâts ; essai `tools/duo/run.sh 0 arsenal` (compétences au maximum, cible sans armure).
- Le scanner n'existe que sur l'écran de celui qui scanne ; un agent camouflé n'y apparaît pas.
- Le pilotage à distance se fait par ordres (aller là, tirer sur lui), pas par une caméra dans l'armure.
- Essai solo : `MCU_SHOWCASE=arsenal`, avec `MCU_PART=weapons|defences|flight|late` pour une seule partie.
- **À la première personne** : on voit ce qui tire. `OwnWeapons` a une ligne par arme (quels bras se lèvent, recul ou non) et dit d'où elle part ; `OwnSight` en a la géométrie (pure et testée) ; `OwnWeaponsView` dessine les bras que le jeu ne montre pas, par le rendu habituel des armures. Une arme nouvelle : sa ligne dans `OwnWeapons.ROWS`, puis `OwnWeapons.from` ou `hand` à la place de l'origine que voient les autres. Les épaules et les canons flottants sont avancés d'un bloc (`OwnSight.STAGE`), sinon on ne les verrait jamais. Rien ne change côté serveur, ni pour les autres. Essai : `MCU_SHOWCASE=firstperson` (`MCU_PART` : `hands`, `body`, `nano`, `others`, `settings`, `early`, `middle`, `late`, ou `films` avec `MCU_GIF=1`, `MCU_FILM` pour un seul).

**Animations et lumières** (client seulement)
- **Sons** : `McuSounds` les enregistre, `tools/gen_sounds.py install` écrit les `.ogg` et `sounds.json` (`SoundFilesTest` compare code, fichiers et sous-titres). Un son qui dure passe par `fx/HeldSound` : il suit le joueur, s'éteint quand on cesse de l'entretenir, et repart si le jeu l'a coupé. Le reste vient de `CastFxHandler` ou de `playSound`.
- `anim/Gesture` : un geste par capacité, choisi par son identifiant. `anim/BodyAnim` y amène le corps en douceur, penche le joueur en vol et repère les pièces d'armure qui viennent d'être mises. Une nouvelle capacité = une ligne dans `Gesture`.
- `HumanoidModelMixin` applique la pose au joueur et à ses pièces d'armure, qui recalculent chacune la leur.
- Appel à distance : bras écartés tant qu'une pièce arrive, pièce qui s'aligne sur le corps (`FlyingSuitPieceRenderer`), se referme chauffée à blanc (`SuitArmorRenderer`), puis allumage (`SuitUpFx`).
- **Valise de la Mark V** (`core/suit/CaseSequence`, `CaseRig`) : elle ne lâche aucune pièce, elle *devient* l'armure, comme à Monaco. Une seule horloge, en ticks : posée (6), le pied dedans (10), levée à deux mains (14,5), plaquée sur le torse où le réacteur s'allume (20), dépliée d'un coup depuis ce pied (jambe, bassin, autre jambe jusqu'à sa botte) et depuis le torse (épaules, dos, bras, gants) à partir de 21, casque depuis le col (42), visière (50 à 54), yeux (55), fin à 62. Ranger = la même horloge à rebours. `CaseRig` découpe le vrai modèle de l'armure et celui de la valise en plaques rigides, chacune pliée sur sa voisine par des charnières et des glissières : une plaque tourne et glisse, elle ne change jamais de taille. `CasePlates` prépare leurs images, `CaseLayer` les dessine sur le joueur, `OwnCase` dans ses propres yeux, `CasePose` tient le corps, `CaseStep` suit l'horloge entre deux ticks, joue les déclics et bloque les pas (`KeyboardInputMixin`), pas la vue.
- `FastFlight` : en sprint, on va où l'on regarde, montée et descente comprises. Le corps s'allonge dans l'axe du mouvement et s'incline dans les virages, les flammèches deviennent deux traînées de lumière. Saut et accroupi gardent la priorité.
- `SpaceFarer` : tout joueur qui vole passe de la Terre à l'espace à la hauteur d'`Orbit.EDGE`, par les mêmes calculs que le Benatar (`Space.bound`, `arrival`, `crossesNow`). `SpaceCrossingPayload` dit au client d'enchaîner (`SpaceCrossing`) : position, vitesse, regard et vol continuent, sans écran. L'endroit du départ est gardé (`LEFT_EARTH`). Un saut de plus de 40 blocs n'est pas un vol et ne fait rien passer.
- `SuitWheel` (client) et `SuitChoice` (serveur) : la touche de `SuitCall` ouvre la roue au bout de cinq ticks si aucune armure n'est portée ; plus tôt, c'est un appui bref, envoyé au relâchement. Ce n'est pas un écran : `MouseHandlerMixin` lui donne la souris. Le serveur dit ce qui viendrait (`SuitCall.answers`) et appelle par `SuitCall.ask`, comme l'assistant.
- `RingFold` : l'anneau en deux moitiés qui glissent dans les fentes du sol ; ce qui n'est pas sorti n'est pas dessiné. `MachineArms` dessine les bras d'Octopus (`ArmChain`, `ArmsMesh`) pour l'anneau et la plateforme, là où `RingRig` et `PlatformRig` mettent leurs mains ; ces bras ont au moins trois maillons au lieu de douze.
- `FlightLead` : le jeu charge le terrain en cercle autour de chacun ; à pleine vitesse (4,9 blocs par tick) on le rattrapait. Au-dessus de 1,5 bloc par tick, le serveur demande d'abord une bande de cinq chunks de large devant celui qui vole (`FlightLeadRules`, pur et testé), pour trente ticks. Mesuré par `flightboost:pace` : de 0 à 9 chunks d'avance sur 12 ; les images (4 ms) et les ticks (5 ms) n'étaient pas en cause.
- `FlightBoost` : touche de sprint maintenue en vol, une poussée de 0 à 1 (60 ticks pour monter, 15 pour retomber) multiplie `getFlyingSpeed` (`PlayerMixin`), jusqu'à ×2,5 en armure et dans un corps synthétique (`SynthPaths.flight` : ×1,6 au départ ; 4,3 blocs par tick), dans la limite de 3,2 + 0,4 × la vitesse de l'armure en blocs par tick, ×1,8 pour les autres vols. Elle est calculée pareil dans le jeu du joueur, qui le déplace, et sur le serveur, qui fait payer : facteur² pour une armure, 1 + (facteur² − 1) / 4 pour l'endurance et le mana. Seule la touche passe par le réseau (`FlightBoostPayload`). Les bits `SUIT` et `SPENT_BOOST` de `hero_flight` disent au joueur s'il vole en armure et s'il reste trop peu pour pousser. Essai : `flightboost`. Les armures de nanorobots (`NanoSuit.reshapes` : torse et bottes) montent à ×3 dans la limite de 4,1 + 0,4 × leur vitesse et brûlent jusqu'à 3,5 fois plus (`hunger`) ; en poussée, le réacteur nanotech ne rend plus que ce que rend le premier. `BodyAnim.jets` et `thrusters` font apparaître les modèles `nano_jets`, `mark85_jets` et `mark85_booster` (`nano_thrusters` dans `gen_suit_models.py`) ; le bit `PUSHED` de `HERO_FLIGHT` le dit aux autres joueurs.
- `ThrusterFx` : jets des bottes, et des paumes avant la Mark VII. L'attachement `hero_flight` dit aux autres joueurs qui vole, et comment (`HoverFlight`).
- Mouvements rapides (`FastMoves`) : quand le serveur a plus de cinq pas de retard, le jeu n'accorde que 10 blocs en tout à un invité et le ramène en arrière. Toile, vol, bonds et projections ont droit à leur vitesse maximale fois le nombre de pas reçus (20 au plus, 15 % de marge) ; les murs restent vérifiés. Un pouvoir qui passe par `syncVelocity` n'a rien à déclarer, un déplacement calculé par le jeu du joueur s'inscrit avec `FastMoves.register`.
- `DynamicLights.flash` éclaire le décor quelques ticks : tirs, impacts, explosions.
- Essais filmés à deux joueurs : `tools/duo/run.sh 0.075 motion` et `suitup`.

**Crafts** : aucune armure ne demande la précédente, on fabrique directement celle qu'on veut. Mark I, II, III, V, 42 et Hulkbuster : plaques, répulseurs et mécanismes. Mark IV et VI : autour d'une pièce d'armure en fer ; Mark VII à X, 43, 46, 47 et 50 : en diamant.
Tout ce qui est électronique contient un circuit (`mcu:circuit`, `mcu:advanced_circuit`, `mcu:stark_circuit`), un par pièce d'armure, à la place d'un ingrédient et toujours sous le signe `#` dans `McuRecipeProvider`. Rien dans la Mark I, le premier réacteur, ni ce qui est magique, forgé ou simple. `RecipesTest` tient la liste et vérifie que tout se fabrique en partant de rien. Scène `circuits`.
Seuls les Réacteurs Arc se fabriquent l'un à partir de l'autre ; le premier débloque la voie Iron Man, nécessaire pour la station et les répulseurs.

**Station de pod** (`PodStationRenderer`, `PodSight`, `PodFlight`) : les pièces restent dans la rampe pendant toute la traversée, qui n'est qu'une image ; elles passent à `SuitCarrier` au moment où le pod se referme, et reviennent dans la rampe au moment où il les reprend. Rampe non chargée ou à plus de 72 blocs (`PodFlight.NEAR`) : `Trip`, comme pour une station de charge. La sortie n'est pas sauvegardée : un monde quitté en route rouvre avec le pod posé et l'armure là où elle était. Le pod ne saute jamais : `PodSight` sait où il a été vu, et tout écart avec l'endroit où il devrait être fond en une demi-seconde, un peu plus s'il est grand (`PodCatchUp`), quelle qu'en soit la cause. Porteur qui tombe pendant la traversée : le pod quitte sa trajectoire et plonge le rejoindre (`DIVES`) ; sans assez de hauteur pour cela, l'arrivée commence aussitôt et l'écart fond pendant qu'elle se joue. Porteur mort ou parti : le pod fait demi-tour où il est, et le serveur dit d'où à qui vient d'arriver, ainsi que l'endroit où se tient le porteur, dont l'image peut arriver après celle de la rampe. Encore tenu par sa rampe quand le porteur tombe, le pod attend d'être lâché puis part de là, s'il en a le temps ; sinon la rampe laisse partir le sien et un autre vient du ciel, comme pour un appel en pleine chute.

**Plateforme d'enfilage** (`SuitPlatformRenderer`, `PlatformParts`, `PlatformPlates`) : encastrée dans le sol, l'armure visible sous la vitre. Les trappes s'ouvrent, les râteliers montent, les bras (`WorkshopArm`) posent chaque plaque et les outils la vissent ; le casque descend en dernier. 160 tics pour les Mark II à VI, 240 pour la Mark I, à la manière rude ; le retrait est le même film à l'envers. L'image ne dépend que de l'horloge (`PlatformSequence`), que le serveur tient ; il ne change une pièce de place qu'une fois sa dernière plaque fermée. Interrompue, les bras se retirent et chaque pièce reste d'un côté ou de l'autre. Côté porteur, `PlatformStep` tient le corps et tourne le regard vers l'entrée.

**Anneau d'enfilage** (`SuitRingRenderer`, `RingParts`, `PlatformPlates`) : l'anneau glisse sur ses rails et reste autour du porteur ; six bras tiennent les plaques et les referment sur lui. L'image ne dépend que des blocs parcourus. Pendant que ses jambes sont prises, `RingStep` leur donne un pas calculé (`RingRig.stride`), que les plaques suivent aussi. `SuitFilm` décrit la façon dont les plaques arrivent, `MachineModels` dessine les modèles et l'armure pour les deux machines.

**Chaîne de production** (`ProductionLineRenderer`, `LineParts`, `LinePlates`) : la presse tire la pièce du métal rouge, le tapis l'emmène aux deux bras, qui en ferment les plaques, le portique la peint en passant, le palan la pose sur le support. Tout dépend du tic de l'horloge. L'acier nu et le métal chaud (`LineFinish`) sont tirés au chargement de la texture de l'armure ; pendant les 26 tics de la peinture, chaque face est coupée au plan du portique (`LineCut`).

**Valise et bracelets** (`SuitCarrierItem`, paquet `phase2` car ils partagent les pièces volantes) : ils contiennent les vraies pièces, avec leur usure et leurs enchantements.
- *Ranger* : utiliser l'objet vide, pièces portées ou dans l'inventaire. *Enfiler* : utiliser l'objet plein (réacteur Arc nécessaire). La touche `suit_call` (B) fait les deux.
- `SuitCarrier` est le pod de la Hulkbuster, qui descend du ciel et remet les pièces une à une (`FlyingSuitPiece`), puis s'en va ; celui de la Mark VII, plus bas ; ou la valise, qui reste sur son porteur le temps de la séquence et lui met chaque pièce quand sa dernière plaque est en place (`CaseSequence.inPlace`). Joueur mort en route : les pièces tombent au sol. Autre dimension : elles le suivent. Déconnecté ou serveur arrêté : le transport l'attend et reprend où il en était. Valise détruite : ce qui reste est mis tout de suite.
- En rangeant, les pièces sont dans la valise dès le premier tick : le transport ne fait que montrer le repli, il n'a rien à perdre et ne s'enregistre pas. Une seule séquence à la fois : ni la valise, ni B ne répondent pendant ce temps.
- Tout suit le corps, pas le sol : la valise s'ouvre donc aussi en l'air et dans l'eau. Vide, elle ne se voit plus dans la main de qui porte sa Mark V : elle est sur lui.
- Le pod traverse les blocs : il arrive aussi sous un toit. Modèles : `tools/gen_carriers.py`, et `tools/gen_pod.py` pour celui de la Mark VII.
- **Pod de la Mark VII** : il rattrape son propriétaire, ouvre ses portes et son couvercle, et quatre bras mécaniques en sortent l'armure entière, ouverte, qui se referme sur lui : torse, bras, jambes, casque, masque. Rien ne vole, chaque pièce est portée quand elle est fermée (`PodSequence.inPlace`). `PodSequence` est l'horloge (60 ticks jusqu'au bout, 80 pour que le pod disparaisse), `PodRig` place le pod, les bras et les pièces (pur et testé), `PodPlates` les dessine, `PodStep` et `PodPose` tiennent la pose côté client, `PodLayer` à la troisième personne, `OwnPod` à la première. `takeAway` est la même chose à l'envers, debout seulement.
- `PodFall` choisit la version : en chute, à plat, avec au moins 20 blocs d'air et le temps de finir en pressant le pas (jusqu'à 2,5 fois) ; sinon debout, même en tombant. Le sol d'abord : dégâts normaux, et la suite se fait debout. Finie en l'air, l'armure arrête la chute.
- `PodReach` dit s'il y a la place derrière. Dos au mur, plafond bas, assis, en nageant, en rampant ou en planant : l'armure est simplement mise. S'asseoir en route met le reste tout de suite.
- Un porte-armure ne se range pas tant que des pièces sont en route.
- Les pièces de la Hulkbuster ne s'enfilent pas à la main : seule la balise le fait, sur une Mark 43 complète. Celles de la Mark 50 et de la Mark 85 non plus : leur boîtier vide les prend dans l'inventaire (B ou clic droit), puis les pose.
- Entre joueurs, les micro-missiles font 25 % de leurs dégâts et `jackhammer` 15 % : ils visent ou répètent trop bien pour un seul adversaire.

**Réacteur Arc — pose / retrait**
- *Pose* : clic droit avec l'item « Réacteur Arc » en main → consommé, `HeroProfile.ironMan = true` (persiste à la mort, visible par tous).
- *Retrait* : **accroupi + clic droit main vide sur la station d'armure** → l'item est rendu, `ironMan = false`. Refusé pendant une séquence d'assemblage ou si une pièce de Mark / du prototype est portée (il faut d'abord se faire désassembler).
**Armures en 3D** : `tools/gen_suit_models.py` décrit chaque armure en boîtes et génère géométrie (`suit_models/<suit>.json`), texture et texture lumineuse. `SuitModelLoader` les charge, `SuitArmorRenderer` les dessine à la place de l'armure vanilla. `panel` dessine les joints et les motifs d'une plaque, `helmet` est le casque commun, `classic` le corps des Mark II et III. Aperçu hors du jeu : `tools/preview_suits.py`. Ajouter une armure = une fonction dans le script + `SuitArmorRenderer.register(...)`. Essai rapide : `MCU_SHOWCASE=mark3`. Un casque à plaques s'ouvre au masque : il glisse par-dessus le front (`SuitCut`, `OpenSuitModel`), sauf celui de la Mark I (`SuitDefinition.crude`), une seule plaque de fer sur une charnière au front, plus lente à lever (`PlateSequence.heavyVisor`).

**Bouclier en 3D** : `tools/gen_shield_model.py` génère les textures et les modèles (porté / en garde) ; en vol, `ThrownShieldRenderer` le fait tourner à plat. Essai rapide de cette seule scène : `MCU_SHOWCASE=shield ./gradlew runClientGameTest`.

**Capacités v1.0**

| Capacité | Déclenchement | Coût / règles |
|---|---|---|
| `repulsor_shot` | **R** (PRIMARY), gantelets à répulseurs (prototype, Mk II, Mk III) + réacteur | 60 ARC, +12 chaleur, cd 12 t |
| vol (`HoverFlight`) | **double espace** comme en créatif ; bottes à répulseurs + réacteur, survie/aventure | 1,5 ARC/t et +0,55 chaleur/t en vol ; plus d'énergie ou surchauffe ⇒ propulseurs coupés, et on tombe (plus de chute lente). Il faut 5 % pour décoller (`ARC_TO_START`), 25 % pour repartir pendant la chute (`ARC_TO_RESTART`) : le réacteur se remplit sans cesse et ne tombe jamais à zéro bien longtemps. Pas de dégâts de chute avec des bottes en état, même sans énergie ; givre et surchauffe font tomber pour de bon. |
| vol de Thor (`ThorFlight`, une `Source` de `HoverFlight`) | **double espace**, Mjolnir ou Stormbreaker dans une main, `hammer_flight` apprise ; une armure qui vole passe d'abord, Vision garde le sien | 0,7 endurance/t en vol (0,5 revient en même temps : 24 s) ; 10 pour décoller, puis jusqu'à la dernière goutte |
| `shield_guard` | clic droit maintenu avec le bouclier (blocage vanilla via `blocks_attacks`, arc 120°, non désactivable à la hache) | 1,2 endurance/t ; à 0 la garde casse (bouclier inutilisable 2 s) ; 10 d'endurance mini pour lever la garde |
| `shield_throw_basic` | **accroupi + clic gauche**, bouclier en main (ou dans l'autre main si la première est vide), n'importe quel joueur. Règle commune aux armes lancées (`ThrowableWeapon`, marteau et hache compris) : aucune touche, le clic ne frappe ni ne casse rien (`ThrowClick`), le serveur revérifie tout (`ThrowWeaponPayload`) | 25 endurance, cd 20 t ; 7 dégâts au premier impact (entité ou bloc), puis retour en tête chercheuse à la main du lanceur (lâché au sol s'il a disparu) |

- Textures portées : `tools/gen_suit_textures.py` (originales, 128×64, inspirées des films ; aperçus dans `build/previews/`).

## 5. Protocole réseau

| Canal | Sens | Contenu | Règle |
|---|---|---|---|
| `mcu:activate_slot` | C2S | `ActionSlot` (varint) | Intention seulement. Le serveur résout et valide tout ; une place de réserve n'est pas une touche, elle est refusée (assignation comprise). |
| `mcu:open_start_choices` | S2C | les voies qu'on peut choisir au départ | Le serveur décide, et vérifie la réponse (`choose_start`). |
| `mcu:cast_event` | S2C | `casterId`, `abilityId`, `slot` | Envoyé au lanceur + joueurs qui le *trackent*. Cosmétique (particules, son, recul). |
| Attachment `mcu:resources` | S2C auto | `ResourcePool` | Synchro **à tous** (les autres voient la pulsation du réacteur). Régénération groupée toutes les 10 ticks. |
| Attachment `mcu:cooldowns` | S2C auto | `CooldownTracker` | Synchro **au propriétaire** seulement (HUD). |
| Attachment `mcu:hero_profile` | S2C auto | `HeroProfile` | Synchro **à tous** (layer du réacteur). |
| Attachment `mcu:suit_lock` | — | masque de slots scellés | Serveur seulement. |
| BE `pod_station` | S2C | pièces + phase + tics + porteur + réservation | Paquet BE vanilla à chaque changement de phase ; le client fait tourner la même horloge entre les deux. |
| BE `suit_platform` | S2C | pièces + phase + tics + porteur | Paquet BE vanilla à chaque transfert et tous les 20 tics pendant une séquence ; le client fait tourner la même horloge entre les deux. |
| BE `suit_ring` | S2C | pièces + sens + blocs parcourus + porteur | Comme la plateforme ; entre deux paquets, le client mesure lui-même la marche du porteur. |
| BE `production_line` | S2C | support + phase + pièce + tics + attente | Comme la plateforme. |
| `mcu:production_line` / `mcu:production_line_wish` | S2C / C2S | ce qu'il faut et ce qu'il y a / regarder, fabriquer, arrêter | L'écran ne sait que ce que le serveur lui dit ; chaque demande est vérifiée de nouveau (distance, droits, recettes, coffres). |

Ajouter un paquet : un record `CustomPacketPayload` + `StreamCodec` dans `core/network`, enregistré dans `McuNetworking`. Ne jamais réutiliser un id de canal pour un autre format.

## 6. Stratégie de sauvegarde

- **Joueur** : Fabric Data Attachments (`persistent(codec)`) dans le NBT du joueur → aucun fichier maison. `RESOURCES`, `HERO_PROFILE` survivent à la mort (`copyOnDeath`).
- **Formats tolérants** : clés texte, champs `optionalFieldOf(..., défaut)` → ajouter un champ en Phase N ne casse pas les mondes existants ; les ids de jauges inconnus sont conservés.
- **Station** : `ValueOutput` (rack via `ContainerHelper`, phase, ticks, UUID opérateur). Une séquence restaurée sans opérateur connecté est **annulée** au premier tick.
- **Anti-duplication** (critère 2) : une pièce est **déplacée**, jamais copiée, une seule à la fois ; le slot est scellé *avant* de recevoir la pièce. Interruption (dégâts, déconnexion, distance) → annulation ; bloc détruit → contenu du rack lâché. Chaque pièce est toujours exactement à un endroit.
- **Verrou `STATION_ONLY`** : une pièce Mark trouvée dans un slot non scellé est remise dans l'inventaire (ou lâchée), **jamais détruite**. Créatif exempté (override debug).

## 7. Phase 1 : voies et compétences

Voies : `iron_man` (Réacteur Arc), `soldier` (sérum), `thor` (soulever Mjolnir), `hulk` (sérum gamma). Chaque capacité lancée ou monstre tué
donne de l'expérience ; un niveau = un point à dépenser dans l'écran **K**. Six touches : R G V Z B H (réassignables ; `ActionSlot.keys()`, les places 7 et 8 sont en réserve).

**Touches et réserve** (`ActionSlot`, `InputRouter`) : les places 6 à 8 de l'énumération restent (leurs ordinaux voyagent et sont dans les sauvegardes), mais comme **réserve** : on y offre, rien ne s'y presse (`ActionSlot.keys()`, `reserve()`, `isKey()`).
- *Remplissage* : une touche sans rien prend la première capacité en réserve qui n'est sur aucune autre, dans l'ordre B, V, Z, G, R (les moins disputées d'abord). Cela ne dépend que de ce qui est offert et assigné, jamais des recharges, de l'énergie, d'accroupi ni de ce qui peut servir à l'instant : même résultat chez le client et le serveur, sans clignoter. Deux capacités à la même place de réserve y sont toutes les deux.
- *Réclamées* (`claim`) : une touche que l'arme retrouve d'un instant à l'autre (marteau, bouclier, pistolet, outils d'agent) n'est jamais remplie entre-temps.
- *Accroupi* (`registerCrouched`) : la seconde capacité suit la première, quelle que soit sa touche.
- *À tour de rôle* (`takeTurns`) : gadgets et armes en nanites ; la touche donnée à l'une fait celle qui est choisie.
- *Choix du joueur* : il passe devant s'il peut servir ou si l'équipement l'offre ; dans une armure qui ne l'a pas, la touche retombe sur ce qu'elle offre. Ce qui reste (`withoutKey`) se prend dans l'arbre de l'écran K ; ce qu'aucun arbre ne contient attend à droite du panneau.
- *Anciennes parties* (`FiveKeys`, `KeyAssignment.moveFromReserve`) : ce qui était sur les places 6 à 8 va une fois sur une touche libre qui ne cache rien ; sinon il est retiré et le joueur en est prévenu à la connexion, une fois.

Emplacement vide = capacité de l'équipement porté. L'écran **K** ne montre que les voies possédées (aucune : « simple humain »), et les capacités d'une voie perdue ne répondent plus. Commandes d'opérateur : `/mcu path <voie>` (avec son équipement), `/mcu renounce <voie> [joueur]` (mêmes refus que l'écran), `/mcu xp <voie> <quantité>`, `/mcu config starting_power <valeur>`, `/mcu config all_starting_powers <true|false>`.

**Pouvoir de départ** (`StartingPower`, `McuConfig`, scène `start`) : ne concerne que les nouveaux joueurs (aucun temps de jeu, aucune voie). `config/mcu.json` dit comment (`choice`, `none`, `random` ou une voie), la règle de jeu `mcu:starting_power` si ce monde le fait. C'est la configuration du serveur qui compte. `StartScreen` se rouvre à la connexion suivante ou par `/mcu choose` tant que rien n'est choisi ; une seule réponse est acceptée. Choix ouverts (`StartChoices`) : Iron Man, super-soldat, Hulk, arts mystiques, Black Panther, et rester humain ; les six autres sont montrés en gris avec l'endroit où les trouver (`start.mcu.<voie>.where`). `choose` refuse une voie fermée, `random` tire parmi les ouvertes ; une voie nommée dans la configuration, `/mcu path` et `/mcu choose` par un opérateur (`CHOOSING_ANY`) passent ; un opérateur qui n'a pas encore fait son premier choix ne voit que les six, comme tout nouveau joueur. `all_starting_powers` rouvre tout. `StartingPower.kit` liste ce que chaque voie reçoit : une nouvelle voie doit y être ajoutée. Iron Man y trouve le réacteur et la Mark I, portée si les places sont libres ; `needs` est ce qui vient plus tard dans la partie (`/mcu path`) : le réacteur seul. L'armure n'est donnée qu'à qui commence et n'a jamais eu de réacteur (`StartChoices.withSuit`, `HAD_REACTOR`). Thor reçoit aussi la dignité nécessaire pour Mjolnir.

**Renoncer** (`Renunciation`, `RenounceRules`, scène `renounce`) : l'écran K demande (`SkillActionPayload.RENOUNCE`), le serveur décide et répond par `RenounceRefusedPayload` s'il refuse (`Obstacle`, un texte par raison). `forget` retire la voie et rien d'autre ; il sert aussi à `/mcu path`. `HeroProgress` n'est jamais touché : `HeroPowers.rank` rend 0 sans la voie, donc les rangs gardés dorment.
- *Ce qui est en cours* : chaque module dit ce qu'il arrête, `Renunciation.ends(voie, joueur -> …)`, à côté de ce qu'il a commencé. Une capacité qui laisse un état derrière elle doit s'y inscrire.
- *Pouvoirs tenus par un objet* : ce qui est porté (plastron de Pym, même sous une armure, bras, `PathItem` de l'équipement de héros) quitte le corps dans le même tick ; rien de porté ne peut donc rendre le pouvoir après une mort, une reconnexion ou un voyage. Le marteau n'est que transporté : `HAMMER_LAID_DOWN` (sauvegardé, copié à la mort) dit de ne plus le regarder jusqu'à un clic droit ou un marteau soulevé ; `grantPath` l'efface.
- *Une seule fois* : `StoryProgress.mayBeGiven` compare « given: » et « again: » ; renoncer ajoute un « again: » (`Stories.giveAgain`). Le sérum imparfait se regagne ainsi en rebattant Crâne Rouge ou de sa main quand HYDRA fait assez confiance, jamais par une simple connexion.

**Expérience** (`HeroExperience`) : le dernier niveau se dit voie par voie (`HeroPath.maxLevel`, lu par `HeroProgress.maxLevel`) : 30, et 35 pour Iron Man. La courbe est la même pour tous ; `Mastery` et la portée astrale restent bornées au niveau 20. `share` donne tout à la voie principale (dernier pouvoir utilisé, sinon la plus avancée) et la moitié aux autres : missions, puis `won` (boss rebattu 150, événement tenu 250, une fois par jour de jeu et par sorte, `McuAttachments.WINS`). `isFighting` : un coup donné ou reçu depuis moins de dix secondes, connu aussi du client (`FIGHTING`).

**Branches** : `SkillNode.in("ravager")`. `HeroProgress.branch` se déduit des compétences achetées, rien de plus n'est sauvegardé ; `canBuy` refuse l'autre branche. Une branche occupe une ligne de la carte (`SkillTree.branch`) et porte le nom de sa première compétence. Les effets d'une voie sont dans `ThorTactics`, `MysticTactics`, etc. : `HeroPowers.temper` change tous les dégâts d'un pouvoir, et `PlayerAbility` a trois réglages par joueur, `expense` (coût), `skips` (part de la préparation évitée) et `patience` (délai entre deux gestes d'un combo). `MirrorImage` est un `Mannequin` du jeu : ni type d'entité ni rendu à nous. Tronc et branche doivent tenir dans les points du dernier niveau (la scène `branches` le vérifie). `SkillTree.summit` ajoute une cinquième compétence au bout d'une branche (colonne 4, niveau 30, 5 points), pour les voies qui dépassent 30. `HeroPowers.temper` peut être appelé deux fois pour la même voie : les deux se multiplient. Phase 3 : `PantherTactics` (une seule proie, `PREY` envoyée au seul chasseur ; gardes = `Wakandan.called`, à un maître, jamais enregistrés), `SpiderTactics` (le Coup balancé est un geste sans touche, `SkillTree.gesture(…, null)`, lancé quand le canal du balancement s'arrête ; tirs ralentis tenus dans une table, rendus à leur vitesse), `AntTactics` ; entités `WebTrap` et `GrownPebble`, sans bloc touché ni sauvegarde. La vitesse du coup est donnée par le jeu du joueur (`SpiderMotion`), qui seul sait où il est ; le serveur juge le choc.

**Combos d'équipe** (`phases/combo`, scènes `combos` et `duo:combos`) : `TeamCombos` nourrit `TeamComboTracker` avec deux signaux. Le lancer : `AbilityCaster.perform` entoure tout ce qu'une capacité fait (une capacité maintenue compte au premier tick après sa charge). Le coup : tout dégât demandé pendant ce temps au nom du joueur (`ALLOW_DAMAGE`), ou plus tard par un projectile parti de là. Ce qui n'est ni l'un ni l'autre se signale sur place : la foudre (`ThorAbilities.bolt`), le bouclier levé (`ShieldGuard.isUp`, lu quand quelque chose le touche), le saut (`ServerPlayerMixin`), une toile qui tient quelqu'un (`SpiderAbilities.bind`, dite à la fin du tick, une fois toute la toile posée), un coup gardé par la combinaison de Black Panther, une épaule quittée en vol (`TeamCombos.tell`). Un coup qui part après la fin de sa capacité passe par `TeamCombos.later` (coup balancé, bond, passage, rocher, grenade de toile, ennemi lancé par une pince, cercles de Crâne Rouge) : c'est un nouveau geste. Ce que le même appui fait encore, coup après coup, passe par `still` et reste ce geste-là : la rangée de pinces, l'étreinte, la pluie de lames, la salve. Ce qui frappe de soi-même ne compte pour personne (fourmis, pinces libres de l'Ingénieur), ni ce qui arrive à un `WalkingDouble`. Un geste ne donne qu'un combo, le plus précis ; ce que fait un combo n'est pas rapporté (`quietly`), donc aucun n'en déclenche un autre. Partenaires : `Combat.isFriend`, jamais deux camps opposés. Repos : 400 ticks par combo et par paire. Dégâts et cibles passent par `Blows` (moitié sur les joueurs, ni étourdi ni repoussé si `isMassive` ou `StoryBoss`, personne de pacifique dans un effet de zone).

- Ajouter un combo : une classe `ComboEffect` (son `Relay` ou `Volley`, `offers` : quel allié peut le finir, `go` : ce qu'il fait), son nom dans la liste `ALL` de `TeamCombos`, son dessin dans `ComboFx.add`, ses deux textes dans `ComboTexts`.
- `ComboReady` (la lueur) n'est envoyé qu'à celui qui a préparé et à ses amis ; `ComboFired` à tous ceux qui les voient. L'unibeam qui traverse un bouclier est dans l'attachement `combo_fan`, lu par `Artillery.beamEnd` des deux côtés.
- **Énergie rendue** (`GivenBack`) : le coup est lu en tête de `ServerPlayer.hurtServer`, avant que le jeu ne demande si les joueurs peuvent se battre ; le répulseur, qui ne touche pas un ami, cherche la combinaison lui-même. `Feed` : un seul ami à la fois, 60 ticks, un tiers de la jauge, puis rien avant 400 ticks. Un coup refusé par cette règle blesse comme avant.
- **Passager** (`ShoulderRide`, `ShoulderMixin`) : la monture du jeu, qu'il refuse d'ordinaire pour un joueur. La place suit le corps tel qu'il est dessiné : le client la recalcule après `BodyAnim` (`ShoulderView`), le serveur ne connaît que le corps droit. Le jeu ne dit pas au porteur qui il porte : `ClientboundSetPassengersPacket` lui est envoyé à part. `ShoulderRide.over` réunit tout ce qui y met fin, dont les bras mécaniques de l'un ou de l'autre, qui prennent la place, et la pince qui tient l'un d'eux ; à la déconnexion, on descend avant que le jeu n'emporte les deux joueurs hors du monde.

**Iron Man, Artilleur** (`Artillery`, ligne 3, 17 points ; le tronc en prend 18) :

| Compétence | Niveau, points | Effet |
|---|---|---|
| `artillery` | 8, 2 | dégâts ×1,2 à partir de 60 de chaleur ; elle descend alors 35 % moins vite (`cooled`, compté tick par tick) |
| `barrage` | 12, 3 | maintenir jusqu'à 3 s : une cible de plus tous les 5 ticks, six au plus, à 40 blocs dans un cône de 30° ; relâcher : douze micro-missiles partagés. 200 d'énergie, 40 de chaleur, 300 ticks |
| `fast_cooling` | 14, 3 × 1 | refroidit 8 % plus vite par rang |
| `piercing_unibeam` | 20, 4 | traverse les murs sans rien casser ; un dôme d'énergie l'arrête (`Combat.lookThrough`) |
| `full_salvo` | 30, 5 | une seconde de montée, puis six secondes où répulseurs, micro-missiles et unibeam de l'armure tirent seuls sur ce qui est devant ; surchauffe à la fin. 300 d'énergie, 2 min |

- Touches : Barrage en réserve (place 8) quand l'armure n'y a rien, sinon accroupi avec la touche de ce qu'elle y a ; Feu à volonté sur accroupi + **Z**, libre sur toutes les armures.
- Les compétences ne sont envoyées qu'à leur propriétaire : ce que les autres doivent voir passe par `ChannelState.form` (`PlayerAbility.form`, lu une fois au début). Le serveur et chaque client lisent là si l'unibeam traverse (`Artillery.beamEnd`). Les cibles sont dans l'attachement `LOCKED_ON`, jamais sauvegardé, envoyé à tous ; `ArtilleryFx` ne dessine les repères que pour celui qui vise.
- `ChanneledAbility` a deux réglages de plus : `untilReleased` (faux : un appui suffit, le reste va tout seul) et `wasted` (n'a servi à rien : énergie, chaleur et recharge rendues).
- Contre un joueur, une seule réduction : 1/8 pour un missile du Barrage, 1/4 pour Feu à volonté, 1/2 pour l'unibeam perforant.
- Feu à volonté s'arrête à la mort, à la déconnexion, au changement de dimension ou sans armure ; la surchauffe et la recharge restent, même après la mort.

**Iron Man, Protocole Légion** (`phases/stark/ward/Legion`, ligne 4, 17 points) :

| Compétence | Niveau, points | Effet |
|---|---|---|
| `legion_protocol` | 8, 2 | deux ordres à la fois (`SuitOrders.limit`) ; les armures en garde non postées escortent ; leurs tirs font 7 au lieu de 5 ; dégâts du joueur ×0,9 |
| `suit_reinforcements` | 12, 3 | les deux armures les plus chargées sortent de leur station pour 30 s. 150 d'énergie, 45 s |
| `guard_plating` | 14, 3 × 1 | par rang : armures dehors, 15 % de dégâts et 10 % de batterie en moins (garde, vol, combat, tirs ; pas le trajet d'un appel) |
| `twin_suits` | 20, 4 | quatre au lieu de deux, pour les ordres et les Renforts |
| `iron_legion` | 30, 5 | toutes les armures chargées, huit dehors au plus avec celles des Renforts, pour 45 s. 300 d'énergie, 5 min, recharge gardée après la mort |

- Touches : Renforts en réserve (place 8) quand rien d'autre n'y est, sinon accroupi avec la touche de ce qui y est ; Iron Legion sur accroupi + **Z**. Pas besoin de porter une armure.
- **Appelée** : `SuitTask.called(until)`, une tâche « suivre » avec l'heure du retour. Elle ne compte pas dans la limite des ordres ; un ordre donné à l'une d'elles en fait une armure sous ordre. Ni la tâche ni le trajet ne survivent à une sauvegarde : relue, l'armure rentre.
- **Départ** : `Stations.sendOut(..., wait)`. Chacune attend son tour dans sa station (`TripSequence.after`), sept ticks après la précédente, et se pose dans son propre coin (`SuitSentry.roomAround`). Même règle de charge que pour un ordre. Jamais : Hulkbuster, armure portée, prêtée, déjà dehors ou sous ordre.
- **Cibles** (`SuitTargets`, pur et testé) : un seul regard autour du joueur toutes les dix ticks pour toutes les armures. Une chacune, d'abord ce qui menace le joueur ou un allié ; celles qui restent aident les autres. Un joueur n'est visé que s'il a frappé le propriétaire : par une armure à la fois, deux tirs pour toutes, à demi-dégâts.
- **Retour** : mort, départ ou changement de dimension (`dismiss`) : les trajets font demi-tour, les armures partent l'une après l'autre, sur un terrain gardé actif dix secondes (`Stations.hold`). À l'arrêt du serveur, toutes tout de suite. À plus de 64 blocs du joueur, elles le rattrapent par le ciel, ou rentrent si leur batterie ne suffit pas.
- **Escorte** : `SuitTask.loose` distingue une armure qui n'a rien de mieux à faire (elle est venue, ou son ordre est fini sans station libre) d'une armure postée (`guard`, `goTo`, sortie de l'armure). Seules les premières suivent, à partir de 40 blocs. Les anciennes sauvegardes n'ont pas ce champ : leurs armures restent où elles sont.
- À plusieurs, chacune garde son côté (`Legion.side`) et s'écarte de celles qui volent trop près (`Legion.apart`).
- Essai : `MCU_SHOWCASE=branches`, `MCU_PART` : `iron_legion` pour tout (`LIMIT=1500`), ou `legion_rules`, `legion_help`, `legion_eight`, `legion_mishaps`, `legion_left`, `legion_films` ; à deux : `tools/duo/run.sh 0.075 legion`.

**Captain America** (`SoldierTactics`) : parade parfaite dans `ALLOW_DAMAGE`, si la garde est levée depuis 8 ticks au plus et ne l'avait pas été dans les 15 précédents. Rempart : `LivingEntityMixin` → `shared`, la moitié du coup va à celui qui garde, contre son bouclier. `HoldTheLine` : entité jamais sauvegardée, arrête tirs ennemis et coups qui la traversent. Maître du bouclier : +15 % de force à chaque rebond (`ReturningWeapon.gainAtEachBounce`), rappel `cutBack`.

**Agent** (`AgentTactics`) : la marque du Tacticien suit la dernière cible touchée, une seule par joueur (`marked`, +10 %) ; la tourelle (`ShieldTurret`) vise la cible marquée d'abord et ne déplace pas la marque. Exécution : achève sous 30 % de vie, sauf ce qui a 150 PV ou plus (`Combat.isMassive`). Renfort : `ShieldAgent.called`, jamais sauvegardé, part avec son joueur.

## 8. Phase 2 (v2.0)

| Élément | Comment l'obtenir | Capacités |
|---|---|---|
| Arts mystiques (`mystic`) | utiliser l'anneau de lancement (sanctuaire en montagne, ou fabriqué) | trait R, mandala G, portail V, Dimension Miroir Z, fouet B ; en réserve, donc à placer : destinations, forme astrale (niveau 8) |
| Combinaisons (compétence *Tissage de sorts*) | rang 1 / rang 2 | mandala → trait = nova ; fouet, fouet, trait = Bandes cramoisies |
| Œil d'Agamotto | sanctuaire (une chance sur deux) | arrêt du temps (Z, œil en main) : rien ne bouge dans la zone, sauf les joueurs |
| Cape de lévitation | sanctuaire (une chance sur deux) | vol au mana (double espace) |
| Agent (`agent`) | insigne du S.H.I.E.L.D. (fabriqué) | morsure R, grappin V, furtivité en réserve (B si rien d'autre) |
| Orbe / Pierre du Pouvoir | dans le temple de Morag, sur son socle (`orb_stand`) | onde de pouvoir G |
| Éther / Pierre de Réalité | sous la pierre fendue de Svartalfheim (`Aether`), une fois par monde | distorsion G |
| Mark 42 | fabriquée | `suit_call` (B) : les pièces volent jusqu'au joueur depuis l'inventaire, une station de charge ou l'armure partie seule (pilotage en réserve, sur V) |
| Mark VII | fabriquée, avec ses bracelets | bracelets ou `suit_call` (B) : elle va dans son pod et en revient ; accroupi + B, ou sans bracelets, on en sort et elle reste là comme une autre. Les bracelets vides, à la main, la reprennent |
| Mark VIII, IX, X, 39, 43 | fabriquées | `suit_call` (B) : en sortir, elle monte la garde ; clic droit pour y entrer |
| Mark 45, 46, 47 | fabriquées | comme la Mark 43 |
| Mark 50 | fabriquée, avec son boîtier de nanites | boîtier ou `suit_call` (B), réacteur nanotechnologique obligatoire : elle coule du réacteur, par-dessus ce qui est porté, et y retourne |
| Mark 85 | chaque pièce de la Mark 50 sur une table de forgeron, avec un circuit Stark et un condensateur d'énergie ; son propre boîtier | comme la Mark 50 ; jamais l'une par-dessus l'autre |
| Hulkbuster (`mark44`) | fabriquée, avec sa balise Veronica | balise ou `suit_call` (B), Mark 43 complète sur soi : un module tombe du ciel et l'habille par-dessus. La Mark 43 reste dessous (`UnderSuit`, hors de l'inventaire) et se retrouve dès que la pièce du dessus s'en va. Taille ×1,65, 40 points de vie de plus, `jackhammer` (G) maintenu |

**Ouverture** (`WalkInSequence`, calcul pur testé ; `SuitSentry`) : le visage se lève, le plastron s'ouvre en deux battants, bras et jambes s'écartent, le joueur entre à reculons ou sort en marchant, puis tout se referme. La Hulkbuster ne se referme pas derrière son porteur (`EXIT`, `OPEN`, `BOARD`) : elle reste ouverte et inerte (200 points de vie, taille ×1,65), même après un rechargement du monde, jusqu'à ce qu'on remonte en Mark 43 complète ou que la balise vide la reprenne (`SuitSentry.takeApart`). Dedans, on est à hauteur de sa poitrine, les yeux au niveau des siens (`SuitStep`).
Les pièces changent de porteur en une fois : à la fin de l'entrée, au début de la sortie. Pendant ce temps l'armure ne bouge pas et ne répond qu'à son occupant ; s'il s'éloigne de plus de 5 blocs ou meurt, elle se referme vide. On n'en sort pas en l'air.
Dessin : `OpenSuitModel` coupe les boîtes du modèle en avant et arrière ; la doublure vient de `tools/gen_suit_lining.py`. Essai : `MCU_SHOWCASE=walkin` (images) et `marks` (interruptions).

**Armures autonomes** (à partir de la Mark VII). `SuitSentry` est l'armure dehors ; `SentryMind` décide pour elle. Une seule tâche à la fois (`SuitTask` : garder, suivre, venir, aller là, attaquer, rentrer), sauvegardée ; un ordre la remplace (`guard`, `follow`, `come`, `goTo`, `attack`, `goHome`). Son propriétaire ne change jamais et n'est jamais une cible ; un joueur ne l'est que selon `Combat.canHit`, deux tirs par ordre.
- **Chemin** (`SuitCourse`, pur et testé) : A* en l'air entre blocs déjà chargés, coins arrondis, ni eau ni lave. Moins de dix blocs de plat se font à pied. `SuitPilot` donne la vitesse (elle freine avant les virages et l'arrivée), `SuitStance` la pose : genoux, poussée, inclinaison, dérive en vol stationnaire, réception. Les deux côtés calculent la même chose ; rien ne saute entre deux ticks.
- **Combat** : au-dessus de 20 % de charge et avec du ciel, elle tourne autour de sa cible en l'air, sinon à pied. Un bras tendu, huit ticks pour viser, un tir de la paume avec son recul.
- **Batterie** : `StarkPower.SUIT_*`. Prévient à 20 % et 5 %. Sous 5 % elle se pose et ne redécolle plus. À zéro, ses lumières s'éteignent, elle s'affaisse et attend : on peut y entrer, ou la ramasser accroupi main vide. Avec un réacteur à elle, elle se rallume à 10 % et reprend la garde où elle est.
- **Mark 42** (`travelsInPieces`, `SuitSwarm`) : loin, pour un détour ou un trou d'un bloc, elle se sépare en huit parties qui suivent chacune leur courbe, puis se rassemble avant de se battre ou de monter la garde. Les vraies pièces restent dans l'équipement de l'entité pendant tout le trajet : les parties ne sont que dessinées, d'après un plan synchronisé et l'heure. Rien à perdre ni à doubler en cas d'arrêt, de mort ou de déchargement.
- **Lunettes** : le rapport dit ce que fait chaque armure et sa charge. Essai : `MCU_SHOWCASE=autonomous` (`MCU_PART` : `steps`, `guard`, `flight`, `narrow`, `fight`, `empty`, `save` ou `films`).

**Ordres et protégés** (`phases/stark/ward`). `SuitOrders.give` choisit l'armure (celle déjà sous ordre, sinon la plus chargée parmi les plus proches, `SuitChoice`), où qu'elle soit : dehors, en station, en chemin. `SuitOrders.limit` dit combien obéissent à la fois : une, ou deux puis quatre avec le Protocole Légion ; en trop, la plus ancienne rentre. La tâche garde l'heure de l'ordre (`SuitTask.order`) : c'est elle qui compte, pas l'armure. Un ordre fini ramène l'armure à sa station, ou la laisse en garde faute de station.
- **Qui** : `OrderPayload` porte l'ordre, l'armure, un nom et l'entité regardée. Le serveur revérifie tout (`Orders.whom` : distance, ligne de vue, invisibles) ; ses propres armures ne gênent pas le regard. « attaque » seul reste au pilotage à distance (`REMOTE`) ; une armure nommée autre que la Mark 42, ou un joueur nommé, en fait un ordre.
- **Offerte** (`Gifts`) : depuis la roue, clic gauche en regardant un joueur à moins de cinq blocs ; il répond dans le chat (`/mcu gift accept|refuse`, trente secondes). Chaque pièce porte le composant `mcu:suit_gift` (celui à qui elle est donnée) : portée par lui, `HeroPowers.isGiven` ouvre la voie d'Iron Man sans compétences ni expérience. Les Pierres d'une Mark 85 restent à celui qui offre.
- `StonePouch` (client : `StonePouchMouse`, `AbstractContainerScreenMixin`) : dans l'inventaire, le Gant, le plastron de la Mark 85 et son boîtier se manient comme une sacoche (molette, clic droit, clic avec une Pierre), sans voie ni armure portée ; jamais une armure prêtée.
- **Protégé** (`Ward`, attachement ; `Wards`) : l'armure est sur quelqu'un d'autre. Chaque pièce porte son propriétaire (composant `mcu:suit_lent`, `Lent`) et ne quitte ses emplacements que par `Wards.detach` : sortie, rappel, batterie vide, mort (`ServerPlayerMixin`, avant le butin), départ, autre dimension, arrêt du serveur. Une pièce jetée ou rangée malgré tout repart chez son propriétaire. Ses capacités se paient sur la batterie (`PlayerCaster.lent` : 10 FE par tick, 50 par point d'énergie) ; ni expérience, ni compétence, ni progrès (`InventoryChangeTriggerMixin`).
- Son armure à lui va dans l'inventaire, ou est gardée par l'attachement si celui-ci est plein, et revient sur lui à la sortie. Lâché en l'air, il tombe, et se fait mal si rien d'autre ne le protège.
- **Mark 42** : chaque partie part seule et se referme seule, le torse d'abord ; à la sortie, celles encore en l'air font demi-tour.
- Déjà en armure, Hulk ou géant : elle protège de l'extérieur. Les monstres ne se protègent pas.
- Essai : `MCU_SHOWCASE=guard` (`MCU_PART` : `attack`, `drone`, `wear`, `pieces`, `mishaps`, `locks`, `orders`, `save` ou `films`), à deux : `tools/duo/run.sh guard`. Les huit parties sont comptées à chaque tick.

**Mark 42 en parties** : casque, torse, bras droit et gauche, gants droit et gauche, jambes, bottes. Accroupi + B ouvre `SuitPartsScreen` : clic ou 1 à 8 pour appeler ou renvoyer une partie (8 d'énergie chacune, sans délai).
B seul appelle tout ce qui manque, ou renvoie tout si rien ne manque. Les parties répondent depuis l'inventaire, l'armure qui monte la garde ou une station de charge, où qu'elle soit dans la dimension ; plus depuis un porte-armure. Jamais par-dessus une autre armure (boulonnée, valise, pod ou Mark 43).
Le jeu n'a que quatre emplacements : torse, bras et gants sont des *parts* du même plastron (`SuitParts`, composant `mcu:suit_parts`), chacune avec son nom, son icône et sa part de protection. Réunies, elles redonnent le plastron d'origine, enchantements et usure compris.
Une part ne passe dans aucune recette, et deux parts ne fusionnent ni à l'établi, ni à l'enclume, ni à la meule (`IngredientMixin`, `RepairItemRecipeMixin`, `AnvilMenuMixin`, `GrindstoneMenuMixin`). Le répulseur demande un gant (le gauche seul tire de la main gauche), l'unibeam et les missiles le torse, le vol les bottes, le pilotage à distance l'armure entière. Essai : `MCU_SHOWCASE=parts`.

**Surcharge** : une pierre nue remplit la jauge en ~5 s puis explose sur son porteur ; une pierre confinée ne coûte qu'à l'usage, sans aucune recharge (seul le claquement a dix minutes de repos ; la Légion n'a que trois sentinelles à la fois), moitié moins à `hulk` et `thor`, rien aux corps synthétiques, que le claquement ne blesse pas non plus.

**Pierres de l'Infini** (`phases/phase2/stone`, scène `stones`)
- `InfinityStone` : les six, l'objet nu, ce qui la contient. `inHand` vaut aussi pour le Gant. `StoneVesselItem` : l'Œil et le sceptre, avec et sans pierre (deux objets, ceux des anciens mondes restent pleins).
- `MindControl` : attachement `SWAYED`, vérifié à chaque choix de cible (`LivingEntityMixin`), entretenu par `MobMixin`. Refusent : tag `mcu:strong_minds`.
- `SpacePortal` : les portails des sorciers, en fumée bleue, sans anneau ni mana.
- Base d'HYDRA (`HydraBaseFeature`, `HydraBasePlan`) : le sceptre dans le seul coffre, au fond du laboratoire ; ses cinq gardes sont posés avec elle, puis tenus par son émetteur (§8 ter).

**Gant de l'Infini** (`InfinityGauntletItem`, `GauntletAbilities`, scène `gauntlet`)
- Composant `mcu:gauntlet_stones` (pierres présentes, pierre en service). Le modèle lit les drapeaux de `custom_model_data`, écrits au même endroit ; textures et gemmes : `tools/gen_gauntlet.py`.

| Pierre | R | G | B | Z |
|---|---|---|---|---|
| Espace | saut | portail en fumée | attraction, 12 blocs | exil à cent blocs |
| Esprit | rayon continu, 5 s au plus | tous les monstres à 18 blocs, 30 s | trois sentinelles, 30 s | onde, 12 blocs, 3 s |
| Pouvoir | poing | lance qui éclate et revient | impact, 9 blocs | géant, trois fois plus grand, 20 s |
| Réalité | cinq éclats qui suivent la cible | monstres en animaux, projectiles en bulles (sauf marteau, bouclier et trident lancés) | mur de matière, 15 s | trois doubles, 15 s |
| Temps | ralentit une cible, 8 s | dix secondes en arrière (`TimeTrail`, seulement tant que le Gant est en main) | arrêt du temps | annule le dernier coup, s'il a moins de 5 s |
| Âme | l'âme arrachée soigne et combat 30 s | vue à travers les murs | lien : la moitié des dégâts passe à la cible, 10 s | soigne selon les vaincus de la dernière minute |

- `StonePanels` (règles pures et testées : `StoneRules` ; scène `gauntlet:panels`, à deux `duo:stones`) : les mêmes pouvoirs pour le Gant, la Mark 85 et Vision. `StoneBearer.bears` dit qui porte quelle Pierre. Aucun ne casse de bloc. Joueurs : PvP actif seulement, moitié des dégâts. Toute cible passe par `around`, qui écarte ceux qu'un dôme abrite (`EnergyDomes.shelters`). L'exil ne choisit qu'un sol sûr déjà chargé, sinon rien n'est payé.
- `LatterPanels` (scène `gauntlet:latter`) : la Réalité, le Temps et l'Âme. Le mur (`RealityWallBlock`) est fait de vrais blocs qui s'effacent par un tick programmé, gardé avec le chunk : rien ne reste si le monde est fermé entre-temps. Il ne prend que la place de l'air, hors terrain protégé. Les doubles sont ceux de Loki (`WalkingDouble.scatter`). Le lien retire la moitié du coup dans `hurtServer` (`SoulBondMixin`) ; un coup passé par un lien n'en suit pas un autre, et un esprit fort n'en meurt jamais. Tenues nues, ces Pierres gardent leur ancien pouvoir (`StoneAbilities`).
- V tenu : la roue (`client/hud/StoneWheel`, sur `Wheel`, comme `SuitWheel` et `VisionWheel`). Une Pierre de l'inventaire s'y sertit ; le claquement est un clic au centre.

- `Snap` : `Mob` et joueurs de tous les niveaux chargés, mélangés, exactement la moitié ; ils tombent en poussière en cinq secondes. Épargnés : tag `mcu:snap_proof` (boss, armures parties seules, corps synthétiques), gardiens des mondes, corps endormis, joueurs en créatif. Un animal apprivoisé laisse ce qu'il portait. Dégâts `mcu:snap`, qu'aucun totem n'arrête. Dix minutes de repos ensuite, seulement si le claquement a eu lieu : `CooldownTracker.start` ne raccourcit jamais un repos en cours, un canal peut donc en fixer un plus long que son coût.

**Pierres uniques** (`UniqueStones`, `StonesLedger` pur et testé, scène `unique`) : un registre sur l'Overworld. Le butin des coffres et des créatures passe par `LootTableEvents.MODIFY_DROPS` : une pierre déjà trouvée y est remplacée par son contenant vide. Une pierre vue dans un inventaire (coffre de l'Ender, équipement, boîtes) compte comme trouvée. Un Tesseract de sanctuaire n'est qu'un écho quand l'original est ailleurs ; posé par un joueur, il est reconnu à sa place exacte. Au sol, rien ne détruit une pierre sauf le vide, qui la remet en jeu. Toute nouvelle source doit être une table de butin, ou demander à `UniqueStones.isFound`.

**Vision, Ultron et l'esprit transféré** (`phases/phase2/synth`, scène `synth`)
- `CradleBlock` : deux blocs, `CONTENT` de 0 à 3. La foudre à moins de 6 blocs éveille Vision. Qui y entre lui-même n'en a pas besoin : lien neuronal sur le berceau (`inhabit`), avec ou sans Pierre ; un réacteur ARK y met debout un corps sans Pierre ; refusé, rien n'est perdu.
- `NeuralLink` (scène `synth:cradle`) : le premier transfert le lie à son joueur (composant `neural_link_owner`), il n'obéit plus à personne d'autre et se porte alors dans la case `TEMPLE`. Porté, accroupi et H (`mind_transfer`) : dans le corps regardé, à six blocs, ou le berceau prêt. `Combat.alongBeam` ne convient pas ici : il écarte ce qui appartient au joueur.
- `Synthezoid` : une seule entité, Vision, corps d'Ultron vide ou drone.
- `SynthMind` : le corps laissé est un `Mannequin` du jeu, endormi, avec l'armure portée ; `OwnBody` garde le profil et le lieu, dont les chunks sont rechargés au retour. Restent avec le corps les voies qui sont dans le sang ; suivent celles qui s'apprennent (`SyntheticBody.LEARNT`). D'une machine à l'autre (`move`), `OwnBody` ne change pas : le vrai corps dort toujours, ou reste perdu.
- `SynthAbilities` : Vision (rayon R, densité G, roue V, apparence B, passe-muraille H), Ultron (rayon R, magnétisme G, légion V), retour Z.
- `VisionStone` (scène `synth:stone`) : V tenu choisit entre son corps et ses Pierres, les six s'il les a (attachement `INFINITE_STONES`, scène `synth:gems`) ; ses touches sont alors celles du Gant (`Infinite.uses`). Accroupi, V prend celle qu'il tient, sinon retire celle en service, sinon prend la suivante du sac. U les masque (`STONES_HIDDEN`) ; `StonesLayer` les dessine sur son torse. Celle de l'Esprit est à part : Attachement `STONELESS`, gardé avec le corps (`Synthezoid.isStoneless`) : un corps détruit ne laisse la Pierre que s'il l'avait. Sans elle, `BROW_BEAM` : 7 dégâts, première cible seulement. Une priorité d'action accroupie doit être strictement plus haute que celle debout.
- `SynthLife` (règles pures dans `SynthRules`, scène `synth:life`) : ni faim ni air, une énergie (`ENERGY`) que paient les pouvoirs ; métal et redstone pour se réparer et se charger, surcharge par la foudre, jamais de sommeil (`SleepStatusMixin`, `SynthBedMixin`), golems et villageois (`SynthMobMixin`, `VillagerHostilesSensorMixin`).
- `SynthPaths` : les arbres `vision` et `ultron`, enregistrés par `HeroPath.registerBody` ; visibles dans ce seul corps, ni choisis ni abandonnés. Accroupi : B, G et R pour Vision.
- `SynthBodies` (scène `synth:bodies`) : registre sauvegardé des corps qui attendent, tenu par `Synthezoid` à chaque seconde et par `SynthMind.leave` aussitôt (le terrain peut s'endormir avant le premier tick). Accroupi et H sans corps en vue ouvre `BodiesScreen`. Aussi depuis son vrai corps, lien porté (`canGo`) : le voyage finit alors par `SynthMind.enter`. L'attachement `DISGUISE_NAMES` garde les quatre derniers pseudos pris. Le voyage charge le terrain par un ticket et attend dix secondes ; détruit sans vrai corps, l'esprit essaie les autres du plus proche au plus lointain. Un corps de Vision sans Pierre est éteint (`isEmpty`). Tenues : attachement `BODY_LOOK`, purement visuel.
- Serveur JARVIS : `Assistants.shows` est vrai dans ces corps, et `JarvisBases.plugged` donne leur propre serveur, dans tout monde chargé, quand aucune enceinte n'est à portée (scène `basevoice`).
- `MachineHud` cache les barres de faim et d'air. Ils volent sans rien dépenser (`HoverFlight.Source.free`). `MCU_PART=needs` ne joue que cela.
- `Disguise` : l'apparence d'un joueur, prise à son pseudo. Le serveur cherche le profil hors de son fil (joueur connecté d'abord, sinon Mojang ; une demande toutes les 1,5 s) et le pose dans l'attachement synchronisé `DISGUISE`, perdu avec le corps. `getSkin` et `getDisplayName` le lisent : skin, bras, cape, nom au-dessus de la tête, chat, messages du serveur, viseur des casques. La liste des joueurs passe par `getTabListDisplayName` et par `Faces`, envoyé à tous, car l'attachement n'arrive qu'à ceux qui sont proches. Les commandes prennent toujours le vrai pseudo ; le journal du serveur note chaque changement, car les lignes de chat n'y portent que le pseudo emprunté. Joué par `MCU_PART=needs` et par la scène à deux `snap` ; les deux demandent Internet.
- Textures et modèles : `tools/gen_synth.py`.

**Portails.** Maintenir V trace le cercle, l'autre bout s'ouvre au point visé (96 blocs) ou, accroupi, à la destination choisie (toute dimension).
Appuyer sur V à côté d'un de ses portails les ferme. Durée 30 s ; une seule paire par joueur ; jamais sauvegardés.

*À plat* (`Tilt`). En regardant à plus de 60° vers le bas, l'anneau s'ouvre sous les pieds : on tombe d'un anneau suspendu au plus à 3 blocs au-dessus de la destination, sans dégâts.
À plus de 60° vers le haut, il s'ouvre au-dessus de la tête (2,6 blocs, moins sous un plafond) : on y entre en sautant ou en volant, et on sort du sol de la destination.
Il mène toujours à la dernière destination choisie, sans s'accroupir ; s'il n'y en a pas, rien ne s'ouvre et rien n'est dépensé. Un anneau au sol va toujours avec un anneau suspendu : le bas reste le bas.
Le sol empêche les pieds de franchir l'anneau : c'est le contact qui fait passer (`PortalFrame.touches`), et l'œil y descend en 0,26 s. Qui sort du sol n'est repris qu'après avoir quitté l'anneau.

*Atteindre.* On mine et on utilise les blocs à travers un portail de la même dimension, à sa portée habituelle (`PortalReach`, revérifié par `SlingPortal.reaches`). Ni les créatures, ni les blocs d'une autre dimension.

*Vue.* `WorldView` rend le monde une seconde fois depuis l'autre bout (entités, particules, blocs qui changent) :
deux vues au plus, à moins de 48 blocs. Si ce rendu échoue : vue peinte (`PortalView`) ou tourbillon.

*Sodium.* Il remplace le terrain du jeu et ne prévoit qu'un rendu par monde. `SodiumBridge` prête la place du rendu principal à la vue du portail pendant qu'elle se dessine
(terrain, projection, brouillard) ; les mixins de `mixin/sodium` ne s'appliquent que s'il est installé. Vérifié avec 0.9.4. Shaders (Iris) jamais essayés.

**Ouverture** (`PortalOpening`, propre à chaque joueur) : l'anneau se trace au rythme du paysage déjà construit de l'autre côté (5 chunks autour de la sortie), l'intérieur reste vide. Quand tout est prêt, il s'ouvre depuis le centre. On ne traverse pas avant. Au bout de 5 à 6 s sans réponse, il s'ouvre quand même.
*Loin.* `PortalSight` fait envoyer au joueur 6 chunks autour de l'autre bout, avec leurs entités (`ChunkMapMixin`, `TrackedEntityMixin`) ;
le client les garde à part de son anneau de chunks (`ClientChunkCacheMixin`) et les échange en traversant, sans rechargement.
*Autres dimensions.* `PortalWorlds` (serveur) suit chunks et entités autour de l'autre bout et envoie les paquets du jeu, encodés et emballés avec
le nom de la dimension (`mcu:portal_world*`). `ForeignWorlds` (client) en fait un second `ClientLevel`, qui vit à côté du premier, sans sons ni particules.
En traversant, ce monde devient celui du joueur, sans écran de chargement, et l'ancien prend sa place derrière le portail.
*Traversée.* `PortalCrossing` déplace le joueur dans l'image même du passage, puis `SlingPortal.stepThrough` vérifie côté serveur.

*Destinations (en réserve).* Jusqu'à 24 lieux personnels, nommés (20 mana pour en mémoriser un). S'y ajoute « Dernier portail », gratuit et hors des 24 : l'endroit d'où l'on a ouvert son dernier portail, remplacé à chaque ouverture (sauf dans la dimension Miroir). La compétence *Coordonnées cosmiques* (niveau 6, 3 points)
permet n'importe quelles coordonnées. Surcoût en mana : 1 par 40 blocs (160 au plus), 100 pour une autre dimension, payé à l'ouverture.
L'autre bout se pose sur le meilleur sol libre alentour (48 blocs près en hauteur), sinon dans le creux le plus proche, à la surface de l'eau ou en l'air, sinon dans la roche même : un portail n'est jamais refusé faute de place. On en sort au premier endroit où l'on tient, à 5 blocs au plus ; si tout est muré, on reste de son côté (`portal_blocked`). Visée à moins de 4 blocs : il s'ouvre au-delà de l'obstacle (`beyond`, 24 blocs).

**Dimension Miroir.** Une copie de la Surface aux mêmes coordonnées (`MirrorGenerator`) : chaque chunk est recopié la première fois qu'on s'en approche, puis enregistré, et vit sa vie. Seuls les mystiques l'ouvrent ; ils emmènent les joueurs accroupis à moins de 4 blocs et, avec *Prison miroir*, les ennemis à moins de 16 blocs.
- Un bloc copié ne donne rien (`Reflections`) ; ce qu'on y apporte, pose ou fait pousser est réel. Personne n'y naît tout seul (`MirrorLife`).
- **Lit** : point de réapparition, sans dormir (le miroir n'a pas de nuit, et son horloge est celle de la Surface).
- **Mort** : une vraie mort, les joueurs peuvent s'y battre. Exceptions, où l'on est rejeté vivant dans le vrai monde : Kaecilius et les siens (on y vient par sa faille sans savoir y revenir), et la chute dans le vide. Les ennemis d'une prison rentrent quand plus personne de vivant n'est près d'eux.
- **Portails** : ses lieux mémorisés mènent à l'intérieur du miroir ; aucun portail ne relie les deux mondes (`MirrorDimension.joins`, revérifié à l'ouverture).
- Sortie : la touche (gratuit) ou `/mcu return` (tout le monde).

**Réseau** : `mcu:ghosts` (S2C) dit quels joueurs ne sont vus que depuis le miroir ; `mcu:zones` (S2C) envoie les zones de temps arrêté ; attachments `stealth` (synchro à tous), `mirror_guest` et `own_blocks` (serveur) et `destinations` (synchro au joueur seul). `mcu:portal_step` et `mcu:destination` (C2S, revérifiés par le serveur), `mcu:open_destinations` (S2C).

## 8 bis. Phase 3 (en cours)

Module `phases/phase3`, même découpage que la Phase 2. Scènes de test `panther`, `spider` (`MCU_PART=gadgets` ou `iron`), `ant` (`MCU_PART=wasp`), `mark45`, `ravine`, `marks`, `walkin`, `nano` (`MCU_PART=parts` : par parties), `nanites` (deux coups sur le réacteur, trous et partage ; `MCU_PART` : `rules`, `look`, `sheet` pour quelques images des trous, ou `films` avec `MCU_GIF=1`), `motor` (avec Create), `reactors`, `storm` (Stormbreaker), `bifrost`, `asgard` et `nidavellir`, `conflicts` (pouvoirs incompatibles) ; à deux joueurs, `phase3`, `nano`, `nanites`, `suits`, `bifrost` et `asgard`.

**Black Panther** (voie `panther`)
- **Herbe-cœur** : bloc planté autour des météorites de vibranium (`VibraniumMeteoriteFeature.around`, qui reçoit les meilleures places au pied du rocher, deux à quatre herbes). Avec une fiole et du vibranium brut, elle donne l'élixir qui ouvre la voie.
- **Corps** : plus rapide, plus fort, sauts plus hauts, discret accroupi. Ne s'ajoute pas à la force du super-soldat.
- **Combinaison** (costume `black_panther`, 12 points de vie) : le plastron garde l'énergie des coups reçus (jauge `kinetic_energy`, 3 par point de dégât), les bottes annulent les chutes et les gardent aussi. Ni le feu, ni la magie. `KINETIC_GLOW` dit à tous combien les veines brillent.
- **Touches** : griffes R, onde cinétique G (dès 20 d'énergie, vide la jauge), bond V (depuis le sol ou un mur), chasse nocturne Z.

**Spider-Man** (voie `spider`)
- **Morsure** : l'araignée dans son bocal (`spider_jar`) ouvre la voie. Corps plus fort et plus souple, sans s'ajouter à celui du super-soldat ou de la panthère.
- **Toiles** : demandent les lance-toiles (poignets, ou simplement portés) ou la combinaison (costume `spider_man`, 10 points de vie). Tir R (immobilise 3,5 s, `WEBBED`), traction G, balancement V maintenu, sens d'araignée Z.
- **Balancement** : le serveur choisit l'accroche (`WEB_LINE`, synchro à tous) et la revérifie ; le mouvement est calculé chez le joueur (`SpiderMotion`, `WebSwing`). Saut monte le long du fil, accroupi descend tête en bas. Relâcher projette en avant.
- **Murs et plafonds** (`WallCrawl`) : sauter contre un mur en avançant pour s'y tenir, avancer pour monter, regarder en bas ou s'accroupir pour descendre, sauter pour s'élancer. Au plafond on a la tête en bas, et les yeux aussi (`AvatarMixin`) ; V y laisse descendre au bout d'un fil. Le jeu du joueur annonce sa prise (`mcu:grip`, C2S), le serveur la vérifie et ne le prend pas pour un tricheur qui flotte.
- **Sens** : prévient de qui prend le joueur pour cible ; éveillé, il évite les coups directs contre 10 d'endurance chacun. Ni la magie, ni les explosions.
- **Gadgets** des deux combinaisons, pas des lance-toiles seuls (`SpiderGadgets`, attachement `SPIDER_GADGET`) , en réserve : la première place utilise (B si elle est libre), la seconde choisit (accroupi : le précédent). Toile électrique (saute sur trois voisins), grenade à toile (`WebGrenade`, 3,5 blocs), drone éclaireur (`ScoutDrone`, 35 s ; ce qu'il voit ne se montre qu'à son propriétaire, la même touche le rappelle). Entre joueurs : moitié des dégâts et du temps de toile.
- **Ailes de toile** (`WebWings`, combinaison `spider_man` seulement) : sauter en tombant les ouvre. C'est le vol plané du jeu (`EntityElytraEvents.CUSTOM`), freiné chez le joueur pour ne jamais remonter, sans fusées ; un mur sur le chemin se tient au lieu de blesser.

**Iron Spider** (`IronSpider`, costume `iron_spider`, 18 points de vie ; voie `spider`, pas de réacteur)
- Nanites : chaque pièce coule sur le corps (`BodyAnim.spreads`), s'use, et ne se répare pas seule. Étanche dans l'espace, casque fermé (`Vacuum`).
- **Pattes** (en réserve) : quatre coups devant (plus forts à plusieurs sur la même cible) ; maintenu, elles se croisent et arrêtent les coups de face, 2,5 d'endurance par point de dégât. Sur un mur elles tiennent d'un peu plus loin, et rien n'en décroche.
- Pattes, voiles et ailes sont hors du modèle humanoïde : `SuitLimbs` (poses côté client) et `SuitLimbsLayer`, modèles `iron_spider_legs`, `web_wings`, `wasp_wings`.

**Ant-Man et la Guêpe** (voie `ant_man`)
- **Combinaison** (costume `ant_man`) : elle ouvre la voie et demande des particules Pym pour sa fabrication.
- **Tailles** (`PymSize`, attachement `PYM_SIZE` sauvegardé et synchronisé) : petit (×0,125) R, géant (×5, temps limité puis épuisement) V. Rien ne grandit sans la place nécessaire. Ni toile, ni escalade hors de la taille normale.
- **Disques** G (`PymDisc`) : le bleu rétrécit la cible 10 s, le rouge (accroupi) agrandit un allié ou un animal.
- **Fourmis** Z (`PymAnt`) : escouade qui attaque la cible du joueur ; accroupi, elle repart.
- **La Guêpe** (`WaspAbilities`, costume `wasp`) : même voie, mêmes tailles et disques, ni géant ni fourmis. Dards V, piqué Z (rétrécit et traverse les ennemis), et vol au double espace une fois petite, sur l'endurance. Changer pour cette combinaison en étant géant ramène à la taille normale.

**Docteur Octopus** (voie `octopus`, `phases/octopus`, 24 points sur 30)
- **Bras** (`OctopusArms`, `OctopusCharge`) : ce qu'ils montrent et leur batterie. `OctopusPowers` tient un `Rig` par porteur (serveur) : porter les bras donne la voie, et tout finit au même endroit (`end`) : sans énergie, ôtés, mort, départ, autre monde, spectateur, poigne de la Hulkbuster.
- **Qui fait quoi** (`ArmTasks`, pur et testé) : une pince, un travail. Un ordre (frapper, saisir, garder) prend une pince à un réflexe (parer, creuser, se battre seule), un réflexe à une corvée (rapporter, réparer), jamais l'inverse. Portés, deux pinces au moins portent. Tout pouvoir demande là. Ce que coûte chaque chose est dans `ArmsCost` ; la jauge de l'affichage n'est que le reflet de la batterie, qui n'a pas de recharge propre.
- **Touches** : coups R, saisir et lancer G, ranger ou ressortir les bras V, garde maintenue en réserve (B si elle est libre), capacité de la branche Z. Une armure portée passe d'abord. Parer et creuser sont là dès le début.
- **Se soulever** : double saut, compté comme celui du jeu (`DoubleJump`, `ArmsLiftPayload`) et encore pour se reposer. Là-haut, il est toujours pour les bras ; au sol, qui peut voler (créatif, armure, marteau) vole. `arms_lift` reste une capacité, sur aucune touche ; une touche choisie avant la 1.11.2 passe à `arms_stow` à l'arrivée (`FiveKeys`).
- **Rangés** (`ArmsStow`, pur et testé) : dit par le harnais lui-même (composant `octopus_stowed`) et par `ArmsState`, chaque client joue le mouvement de son côté. Tant qu'une partie est dans le harnais, `ArmTasks` ne donne aucune pince : ni parer, ni creuser, ni dépense. Frapper, saisir, garder, bras libres et double saut les ressortent (`Rig.isOut`) puis se font. La chaîne rentre le long d'elle-même (`ArmChain.draw`) ; ce qui passe derrière la prise n'est pas dessiné.
- **Portés** : le jeu du joueur le déplace (`ArmsWalk`, `LiftMotion`), sans attendre le serveur ; celui-ci vérifie à chaque tick appui et allure (`LiftCheck`), et lâche. `LiftRules` dit ce que les pinces trouvent autour. Hauteurs 4, puis 8, 12 et 16 (`long_arms`).
- **Parer** (`ClawWard`) : tirs arrêtés (ceux d'un ami ou d'un camarade seulement s'ils touchent et blessent), coups à mains nues ôtés d'un tiers (pas les explosions), une seconde et demie de repos par pince ; ni ce que les boucliers n'arrêtent pas, ni les coups des boss. **Creuser** (`ClawDig`) : seules la vitesse et ce que valent des mains nues changent, le jeu casse le bloc ; le 3 × 3 passe par `ServerPlayerGameMode.destroyBlock` pour chacun.
- **Branches** : Ingénieur (`Engineer`), Poigne d'acier (`SteelGrip`). Ne va ni avec Hulk ni avec Spider-Man. Un joueur sans équipe ni camp opposé est un ami : jamais saisi.
- **Tenir un joueur** (`HeldLead`, pur et testé) : il se déplace lui-même et tout arrive en retard ; il est mené d'après ce qu'on lui a dit, et sa position reçue ne corrige que l'écart. Tiré d'après elle, il oscille à travers son porteur.
- Scènes `octopus` (`look`, `path`), `branches:octopus`, à deux `duo:octopus`.

**Loki** (voie `loki`, `phases/loki` ; mana des arts mystiques, exclut `hulk` seulement)
- **L'obtenir** : pouvoir de départ (casque et deux dagues), ou `loki_grimoire`, un par joueur à moins de 48 blocs quand Loki meurt ; qui l'avait battu avant la 1.11 le reçoit en revenant (`Stories.giveOnce`). Rien à voir avec le camp.
- **Touches** : `LokiPath.onKey`, priorité 210 une dague en main, 34 sinon : qui a d'autres pouvoirs garde les siens tant que la dague est rangée. Trait R (5,5, ×1,25 sur qui regarde un double ou le chasse), double G, disparition V, Z selon la branche. Nombres et règles dans `LokiPathRules`, sans classe du jeu.
- **Double** (`WalkingDouble`) : un mannequin du joueur (nom, visage, équipement, attachements visibles, bras mécaniques au repos) qui marche 16 blocs au plus et s'arrête aux murs et aux bords. Il attire qui chasse son maître ou ne chasse personne, à 20 blocs, sauf les esprits forts (`STRONG_MINDS`), les camarades de camp et qui vient d'être frappé par le vrai. Jamais sauvegardé. `RIPPLE` le fait onduler à l'arrivée et au départ (`DoubleView`).
- **Disparition** (`Vanish`, attachement `VANISHED`) : la même invisibilité que l'agent (`STEALTH`), sans l'endurance ; une attaque ou un coup donné y met fin.
- **Dagues** (`TwinDaggers`) : ni usure ni perte avec la voie, ×1,5 dans le dos (`LokiVeilMixin`), jamais pour ce qui passe par `Combat.burn` (pinces, rayons) dague en main. Sans la voie, rien ne change ; l'illusion du casque dure moitié plus longtemps avec elle, sans se cumuler avec la disparition, et le trait du sceptre compte ses compétences.
- **Fourbe** : lumière d'un double frappé (`Trickery`), échange (32 blocs, jamais dans un bloc, chute amortie), visage d'emprunt (`BorrowedFace`, attachement `FACE`) : accroupi, V vise un ennemi ; son espèce, ou son camp pour un soldat, ne vise plus le joueur jusqu'à son premier coup ou sa première prise par une pince, 45 s au plus. Chez les clients, `LokiFaceMixin` dessine la créature à sa place, `FaceView` la fait bouger.
- **Conquérant** : lames du trône (`ThroneBlades`, signe 1 s puis quatre salves), volonté brisée (`BentWill`) : trois coups de magie en 8 s, puis `MindControl.bend` 6 s, un seul à la fois, rien de sauvegardé.
- **Effets** : `LokiFx` (S2C, une seule charge pour tous) et `LokiLight`. Scènes `loki` (`MCU_PART=path`), `branches` (`MCU_PART=loki`), à deux `tools/duo/run.sh 0.075 lokipath`. Dessins : `tools/drawn_icons/heroes.py` (`green_magic`), `tools/gen_loki_path.py`. Textes : `LokiPathTexts`.

**Crâne Rouge** (variante de la voie `soldier`, `phases/skull` ; mêmes incompatibilités que le super-soldat)
- **Un sérum, pas une voie** : `HeroProgress.serum` (`Serum.ERSKINE` par défaut, donc toute sauvegarde d'avant, ou `FLAWED`), sauvegardé et envoyé avec le reste. Même niveau, même expérience. `SkillNode.of(serum)` réserve une compétence ; ce qui compte pour un joueur se lit par `HeroProgress.tree(path)`, jamais par `SkillTree.ofPath`. Ce qui est de l'autre sérum a le rang 0. Le corps est commun (`soldier_charge`, `soldier_endurance`, `soldier_strength`), le bouclier est à Captain America seul.
- **L'obtenir** : `flawed_serum`, un par joueur à moins de 48 blocs quand Crâne Rouge meurt, au retour pour qui l'avait battu avant, ou de ses mains dès 8 de confiance pour un membre d'HYDRA (`FlawedSerum.give`, une seule fois par joueur, d'où qu'il vienne). Jamais fabriqué. Boire l'autre sérum change de variante et rend les points (`HeroPowers.inject`) ; boire le sien ne fait rien et ne le consomme pas. Le premier donne `skull_pistol` à qui n'en a pas.
- **Touches** : `SkullPath.onKey`, priorité 205, le pistolet dans une main ou l'autre : salve R, marques G, rayon Z, ordre ou débordement en réserve (B). Sans lui, seule reste la charge, sur V. Nombres et règles dans `SkullPathRules`, sans classe du jeu.
- **Armes** (`TesseractArms`) : celles du boss, moitié moins fortes contre un joueur, sans dégâts aux blocs. Salve de trois traits (quatre au rang 3 de *Main sûre*) ; trois cercles qui éclatent après 1,2 s, une seule fois par cible ; rayon de 3 s au plus, qui tourne de 2,2° par tic et s'arrête au premier corps ; charge qui frappe d'énergie, sans égard pour l'armure.
- **Commandant** (`Commander`) : +10 % à qui se bat à 12 blocs de lui (amis, animaux, camarades de camp, créatures qui lui obéissent), +20 % pendant un ordre. Le meilleur commandant compte seul, et jamais pour lui-même.
- **Arme vivante** (`LivingWeapon`) : une charge par coup, cinq au plus, +4 % chacune, perdues avec le combat ; le débordement les libère ; à cinq, le rayon traverse et coûte moitié moins.
- **Visage** (`RedFace`, attachement `red_face` vu de tous ; `RedFaceLayer`) : la tête du boss par-dessus celle du joueur, sur ses doubles aussi. Cachée sous un casque d'armure fermé, un masque spatial, un déguisement, un corps de Hulk. La touche du casque (U), sans casque, met ou ôte le masque ; ce choix survit à la mort.
- **Effets** : `SkullFx` (S2C, une seule charge pour tous), `SkullLight`, `SkullClient`. Rien de statique côté serveur : tout est en attachements du joueur, défaits par `SkullModule.undo`. Scène `soldier` (`MCU_PART=skull`), à deux `duo:skull`. Dessins : `tools/gen_red_skull.py`, avec `skull_charge` que `HeroHud.icon` met à la place de `soldier_charge` pour ce sérum. Le défi `red_skull` se gagne en battant le boss (`Stories.honour`), pas avec le pistolet. Textes : `SkullPathTexts`.

**Soldat de l'hiver** (troisième sérum de la voie `soldier`, `phases/winter`)
- **Le sérum** : `Serum.WINTER`, mêmes règles que `FLAWED` ; `HeroPath.as(serum)` donne le nom et la couleur de la variante. `WinterSerum.give` : une fois par joueur, à la fin de l'une ou l'autre mission, et de nouveau après un renoncement (`owed`), de la main de `Barnes` ou de Zemo.
- **Compétences** (`WinterPath`, nombres purs et testés dans `WinterRules`) : poing R (`breakGuard` : bouclier inutilisable 5 s), interception G (18 tics, de face, renvoi ×1,2 et 20 au plus), projection Z, charge commune V, fumée ou coup au sol en réserve (B).
- **Rage** (`Rage`, ressource `winter_rage`) : +11 par coup donné, +8 par coup reçu, retombe après 4 s de calme. Tout passe par `WinterPath.blow`, appelé par `LivingEntityMixin`. Moitié moins entre joueurs.
- **Bras** (`MetalArm`, attachement synchronisé ; `MetalArmLayer`, à la première personne aussi) : caché sous le torse d'une armure ou un corps de Hulk.
- **Le personnage** (`WinterSoldier extends StoryBoss`, jamais sauvegardé) : `WinterNights` le fait venir, la nuit, à ciel ouvert, loin des maisons et du point de départ (`Sites.isClear`). Trois apparitions (`mcu:winter_soldier_seen`), puis le combat ; à mi-vie il ne se retient plus. Mourir le met à genoux (`Trooper.KNEEL`, 35 s) ; le clic droit décide (`_saved` ou `_kept` selon le camp).
- Scènes `winter`, `winter:powers`. Dessins : `tools/winter_soldier.py` (corps, Bucky, bras), `tools/gen_winter_soldier.py` (icônes, fiole, plans).

**Rivaux** (`phases/rival`)
- **Un seul socle** : `Rival extends StoryBoss` (jamais sauvegardé). Il fuit à 1/2 puis 1/4 de sa vie, puis vient le duel (à genoux, puis parti) ; ensuite, des revanches. Nombres purs et testés dans `RivalRules`. `RivalKind` : quel rival pour quelle voie, et le repaire du duel.
- **Ce qui est retenu** : `Rivalry` (pièce jointe `mcu:rivals`, gardée après la mort) : prochaine rencontre, revanches, date, accoutumance par sorte de dégâts (+12,5 % par rencontre, 25 % au plus). L'histoire du joueur décide de la rencontre ; un appel par commande ne la dérègle pas.
- **Quand il vient** (`Rivals`) : la mission en cours le demande, ou une revanche est due ; Surface, à ciel ouvert, `Sites.isClear`, personne d'autre à combattre à 96 blocs ; annoncé 5 s avant. Réglage `rivals` de `config/mcu.json`, `/mcu rivals on|off|call|forget`.
- **Épreuves** (`Trials`) : ennemis vaincus à la manière du héros, comptés par `Stories.used("mcu:<rival>_trial")`.
- **Missions d'un seul héros** : `hero` dans un acte (`data/mcu/mcu/act/rival_*.json`), visibles au niveau 5 de cette voie, une seule suite à la fois ; `points` dans une mission donne des points de compétence, une fois (`HeroProgress.won`).
- **Trophées** (`Trophies`) : armures d'une pièce `trophy_<rival>_helmet`, sur la tête ou à l'emplacement du visage, sans pouvoir.
- **Modèles** : `tools/rival_bodies.py`.

**Hawkeye** (voie `agent`, `phases/hawkeye`)
- **L'arc est un objet tenu** : `Hawkeye` donne ses touches par un fournisseur à 211, juste avant le pistolet ICER ; accroupi, V reste la furtivité. La flèche choisie (`hawkeye_arrow`, attachement) n'est jamais sauvegardée.
- **Toutes les flèches cherchent** (`HawkArrow`, `HomingRules` pur et testé) : la cible est prise au départ, dans un cône de 25° (40° pour les trois) et en vue, des deux côtés par la même méthode, ce qui permet au client de la montrer. 26° par tic, 9° contre un joueur, pour qu'il puisse esquiver. Seuls les ennemis et les joueurs attirent une flèche ; une bête, il faut la viser.
- **Clint Barton** (`Barton`, `Hosts.ARCHER`) : troisième hôte d'un avant-poste, sur son toit ; l'échelle est posée à son arrivée, là où il n'y a rien. Ses cibles (`Clay`) ne volent que pour qui a cette mission. Acte `aim`.

**Faucon** (voie `falcon`, `phases/falcon`)
- **Voie d'un équipement**, comme Octopus : portée au dos, elle s'ouvre. `FalconPlans.KNOWN` (attachement) garde l'atelier fermé sans les plans ; les plans sont ajoutés aux coffres des bases d'HYDRA, même déjà ouverts.
- **Vol** (`GlideRules`, pur et testé ; `FalconFlight`) : 2,1 blocs par tic au sprint, un demi de plus en piqué ; au-dessus du sprint de la Mark 85, sous sa poussée. Pas de vol stationnaire.
- **Redwing** (`Redwing`, `RedwingPowers`), ailes en bouclier (`WingShield`), piqué (`WingRam`), ami rattrapé (`WingCatch`). Flammes et traînées par `BeamRenderer.jet`, jamais devant la caméra. Scènes `falcon:flight`, `falcon:powers`, `falcon:film`.

**Wanda** (voie `chaos`, `phases/chaos`, scènes `chaos`, duo `chaos`)
- **Éveil** (`Awakening`) : le serveur cherche chaque seconde une radio `HYDRA_LABORATORY` à moins de 24 blocs de qui tient le sceptre plein, et le dit à son client (`ChaosAttachments.CALLED`). Le clic droit maintenu de `StoneVesselItem` n'existe que là. 120 tics, 15 points de dégâts en tout.
- **Chiffres** dans `ChaosRules`, pur et testé. `Grasp` tient et lance (un joueur : 30 tics) ; `Ward` arrête tout ce qui a un endroit d'où venir, contre du mana ; `Dread` fait fuir (`isAfraid`, lu par `LivingEntityMixin.canAttack`) ou retourne par `MindControl.bend`.
- **Planer** (`ChaosGlide`) : le client bouge le joueur, le serveur compte le mana et annule la chute. Jamais pour qui peut déjà voler.
- **Sorcière rouge** : jauge `chaos_rising`, qui monte à chaque sort (`ChaosPath.stir`) et éclate à 100. Elle ne tue jamais celle qui la porte.

**Captain Marvel** (voie `cosmic`, `phases/cosmic`, scènes `cosmic`, `cosmic:space`, duo `cosmic`)
- **Moteur** (`LightEngineBlock`) : l'état `heat` compte les secondes ; à la fin il disparaît et `burst` blesse sans casser de bloc. Seul un joueur à moins de `CosmicRules.CLOSE` encore en vie reçoit la voie.
- **Énergie** : jauge `cosmic_energy`, remplie chaque seconde par `CosmicPath.update` (trois fois plus vite dans l'espace). `CosmicPath.takes`, sur `ALLOW_DAMAGE`, change en énergie ce que `isEnergy` reconnaît, tant que la jauge n'est pas pleine.
- **Vol** : une `HoverFlight.Source` ; la poussée du sprint vaut celle d'une armure (`FlightBoost`). `Vacuum` ne demande pas d'air. `LightJump` mène à une planète comme le saut du Benatar (`Space.ahead`, `Space.comesOut`) ; `SpaceHud` montre laquelle.
- **Costume et icônes** : dessin original (`cosmic()` dans `gen_suit_models.py`, `drawn_icons/cosmic.py`, `gen_cosmic.py` pour le moteur). La lumière (`CosmicLight`) emprunte le `Pen` de `ChaosLight`.

**Symbiotes** (`phases/symbiote`, scènes `symbiote`, `symbiote:powers`, `symbiote:look`, `duo:symbiote`)
- Un compagnon, pas une voie : `SymbioteBond` (faim, repas de trop, souche) est gardé avec le joueur et survit à la mort. `SymbioteAttachments.FORM` (`SymbioteForm` : caché, se montre, sorti) et `STRAIN` sont connus de tous, `FOOD` de son hôte seul. Les nombres sont dans `SymbioteRules`.
- **Sorti**, il prend toutes les touches par `InputRouter.takeOver`, même celle dont il ne fait rien : ce que l'on a choisi dans le menu n'est pas touché et revient quand il rentre. `Strain` dit ce que fait chaque touche ; une souche de plus n'est qu'une ligne et un corps.
- Il ne sort pas dans une armure d'Iron Man (`Symbiote.isArmoured` : toute pièce qui ne se met pas à la main comme un costume), et rentre si l'on en enfile une. Accroupi, U reste la touche du casque ; dans une armure, toujours.
- `SymbiotePowers` paie avec la faim, sans voie ni jauge de héros. `Lash` tient les tentacules côté serveur. `SymbioteFx` dit à tous ce qu'il faut dessiner ; `Tendril` en donne la forme, la même sur chaque écran.
- `Symbiote.blow` passe par `LivingEntityMixin` pour les deux sens ; les cloches et les blocs musicaux par `LoudBlocksMixin`, les repas par `ConsumableMixin`.
- Les corps (Venom, Carnage, la masse), leurs peaux et l'ordre dans lequel la peau s'étale viennent de `tools/symbiote_bodies.py`. `SymbioteLayer` pose ce corps sur le joueur ; une fois entier, `hide` retire de l'image tout ce qui est porté, sauf ce qui pend du dos. `SymbioteGestures` dessine ce qui sort du corps et tient la pose.
- `SymbioteMass` attend dans `BlackMeteoriteFeature` ; `Carnage` est un `StoryBoss` jamais sauvegardé.

**Mark 45** (`Mark45Weapons`)
- *Fléchettes guidées* (G) : huit, partagées entre les ennemis jusqu'à 26 blocs tout autour, trois au plus pour chacun, sans explosion. Seuls comptent les monstres, les joueurs, et la cible visée.
- *Rayon convergent* (maintenu) : de plus en plus fort sur la même cible, triplé au bout de deux secondes.

**War Machine** (`phases/warmachine/WarMachine`, scène `warmachine`)
- *Canons des avant-bras* (R, maintenu) : un tir tous les trois tics, un bras après l'autre.
- *Mitrailleuse d'épaule* (G, maintenu) : 34 blocs ; un tir sur quatre tics, puis sur deux, puis à chaque tic au bout de 30. Après 120 tics, ou à pleine chauffe, elle s'arrête et l'armure est en surchauffe. Dessinée par `SuitLimbsLayer` (`war_machine_gun`), repliée dans le dos au repos.
- *L'Ex-Femme* (Z) : `HeavyMissile.Kind.EX_WIFE`, six blocs de mur au plus, le terrain reste entier ; un raté sur cinq (`DUD`).

**Mark 46 et 47** (`Phase3SuitWeapons`)
- *Analyse de combat* (Mark 46) : 10 s contre la cible visée, coups donnés ×1,35 et reçus ×0,65 (×1,15 et ×0,85 entre joueurs).
- *Propulseurs de sauvetage* (Mark 47, maintenu) : soulèvent un ennemi puis le projettent, ou freinent la chute d'un allié.

**Réacteurs Arc** en relief (`tools/gen_reactors.py`, `--preview image.png` pour les voir sans le jeu) : un seul dessin sert à l'objet, à la poitrine et au Moteur Arc. Sur la poitrine, `ArcReactorLayer` dessine le modèle éteint (`_off`) puis sa seule lumière, qui suit la charge. Les Mark gardent leur propre logement, sauf la Mark 50.

**Batterie du réacteur** (`core/progression/ReactorCells`, testée à part) : la jauge va toujours de 0 à 1000 ; tout ce qui consomme est divisé par `ArcReactor.worth(player)` = 2,5 × `output` × (1 + 0,25 par cellule). Recharge dans `Phase1SuitRules` : 1,5/t sans armure (+50 % par bobine), 0,1/t en armure (+0,1 par micro-générateur), rien en vol. Durée de vol : 83 s avec le premier réacteur.

**Affichage du casque** (`client/hud/HelmetHud`, scène `helmet`) : dans un casque fermé, `HelmetDisplay` dessine de la lumière sur la visière (textures de `tools/gen_helmet.py`) : anneau-boussole autour du viseur, réacteur et chaleur à gauche, armure à droite, menaces à leur direction, cible encadrée là où elle est, échelles et horizon en vol. Les lunettes gardent un petit panneau. `SuitDefinition.crude` (Mark I) : aucune électronique dans le casque, donc rien de tout cela ; `HeroHud` montre alors les barres simples d'énergie et de chaleur. `core/assist/Assistants` dit qui a un casque motorisé fermé ou les lunettes (étiquette `mcu:smart_glasses`) ; les jauges d'énergie et de chaleur en dépendent. Menaces, cible et autonomie sont calculées côté client une fois par tick ; les autres armures viennent du serveur (`SuitReport`, toutes les 2 s, 48 blocs, rien n'est chargé pour cela). Zones de l'écran : en haut à gauche l'affichage du casque, en haut au centre alertes et boss, à gauche au milieu les missions, en bas au centre les sous-titres de JARVIS, à droite les capacités.

**Assistants** (`assistant` des deux côtés, `client/assistant`, scène `jarvis`) : une phrase, tapée (`/jarvis`) ou entendue, devient un `Order` (`Understanding`, pur et testé) ; `OrderPayload` ne porte que ce souhait (et qui il vise), et `Orders` décide sur le serveur par le même pipeline que les touches. Réponses : `ReplyPayload`, des `Line` traduites pour chacun des quatre assistants.
- **Écoute** (`voice/Listener`) : Vosk, embarqué dans le jar, sur un fil à part ; micro coupé par défaut, ouvert seulement si l'assistant est là. Modèle téléchargé à la demande dans `mcu/voice`, empreinte SHA-256 fixée (`ListeningModel`). Conversation allumée, une seconde oreille sans liste de mots (`Ear.open(…, null)`) écrit la même phrase librement : c'est elle qui part au modèle, jamais elle qui décide d'un ordre. Rien d'autre ne passe par le réseau que le modèle de langage choisi par le joueur.
- **Voix** (`voice/Speaker`) : celles du système (PowerShell gardé ouvert sous Windows, `say`, `espeak-ng`), jouées par OpenAL. L'écoute s'arrête pendant qu'il parle.
- **Joueurs nommés** (`Someone`, `Understanding.read` avec la liste, purs et testés) : le client trouve de qui on parle et n'envoie que le vrai pseudo ; `Orders.whom` décide comme avant. Mots exacts d'abord, puis ce qui sonne pareil, seulement au micro. Pour attaquer ou enfermer, deux joueurs possibles suffisent pour demander lequel (`Line.WHO_WHICH`, `AssistantClient.doubt`). Un mot perdu (`[unk]`) à la place d'un nom, ou un autre dont l'ordre n'a que faire (le modèle écrit souvent un mot attendu qui y ressemble), donne `Understanding.SOMEBODY` : jamais celui que l'on regarde. `PlayerNames` : qui est là (jamais soi, 40 au plus à la voix). `voice/Expected` : l'oreille n'est refaite que si un mot manque et que plus personne n'arrive depuis deux secondes, entre deux phrases, micro toujours ouvert. Prêter : avec un nom, ou « à » suivi d'un mot perdu, un `CALL_SUIT` dit avec un verbe de `GIVING` ou `DRESSING` devient `WEAR` (`receiver`). Un mot de pseudo absent du dictionnaire est écouté par son plus proche voisin (`Dictionary.heardAs`), s'il est ensuite repris pour lui. Surnoms : `Nicknames`, dans `ClientSettings`, par UUID, 64 au plus. **Une personne déguisée** (`Disguise`) est celle dont elle a l'apparence, dans la liste, l'écran, les surnoms et `Orders.whom` (la plus proche si deux portent ce nom) ; sous son vrai nom, elle est introuvable, comme quelqu'un d'absent : ni la réponse ni l'armure qui part ne disent qui se cache. Écran : `PlayerNamesScreen` et `NameRows` (`client/gui/jarvis`). Essai : `MCU_SHOWCASE=playernames`, à deux dans `basevoice`.
- **Tests** : ni micro ni son dans un client de test. `MCU_VOICE_MODELS` désigne un dossier de modèles pour vérifier la bibliothèque.
- **Pilote** (`assistant/travel`, pur et testé ; `client/assistant/travel`, scène `autopilot`) : `Travel` lit la phrase avant les ordres, `Spots` réunit les lieux (`client/compat/map` pour Diorama, Xaero et JourneyMap, facultatifs ; scène `autopilot:maps`). `Autopilot` vole par le vol du joueur, côté client seulement : il pose la vitesse, tient « avancer » et « sprint » pour l'animation (`KeyboardInputMixin.takes`), et le serveur fait payer comme d'habitude. Étapes : sortir à l'air libre (`AirSearch`, A* sur les blocs chargés), survoler (`Cruise`, sur la carte des hauteurs, attend le terrain inconnu), entrer. Un lieu couvert se cherche **depuis lui-même** vers l'air libre, bien plus court que l'inverse. La recherche prend 2,5 ms par tic au plus.
- **Conversation** (`assistant/mind`, pur et testé contre un serveur local ; `client/assistant/mind`, scène `mind`) : `Mind` interroge le modèle sur un fil à lui, trois questions au plus à la suite ; une réponse qui arrive dans un autre monde est jetée. `Understanding.isTalk` : conversation allumée, une phrase dont deux mots au moins n'ont rien à voir avec l'ordre trouvé va au modèle. Il agit par `<do>phrase</do>`, relue comme celle d'un joueur et limitée par `Persona.may` (ni attaquer, ni enfermer, ni piloter à distance, ni quitter l'armure en vol). La clé est à part (`MindKey`), refusée en `http` hors du réseau local, jamais dans un journal.

**Courant Stark** (`phases/stark`) : l'énergie est celle de Fabric (FE, `teamreborn:energy`, incluse dans le `.jar`) ; tout passe par `EnergyStorage.SIDED`, donc par les câbles et machines des autres mods aussi. Tous les nombres sont dans `StarkPower`.
- **Générateur** (`ArcGeneratorBlock`) : réacteur et palladium par `ReactorBay`, partagé avec le Moteur Arc. 40, 120, 480 ou 1 920 FE par tic selon le réacteur ; il pousse son courant dans les cinq autres faces, et le palladium ne brûle que si on le prend.
- **Câbles** (`CableNetworks`, `CableGraph`, `PowerFlow`) : ils ne gardent rien. Ce qu'on pousse est réparti aussitôt entre les receveurs, 2 000 FE par tic au plus par réseau. Le réseau est mis en cache, refait quand un câble ou un voisin change, et ne charge jamais de terrain.
- **Machines** (`MachineBuffer`) : plateforme d'enfilage (réserve 20 000, 2 000 par pièce posée, retrait gratuit), chaîne de production (réserve 20 000, 50 par tic, soit 20 000 par pièce), compresseur d'oxygène (20 par tic), accélérateur (`Acceleration`, pur et testé : 200 par tic au plus, 200 000 en tout ; les ingrédients restent des objets jusqu'à la fin, l'avance est sauvegardée).
- `CrouchClick` : le jeu ignore un bloc quand on est accroupi avec un objet en main ; pas ces machines.
- **Station de charge** (`station/`) : `SuitStationBlockEntity` tient les pièces et sa réserve (20 000, 400 par tic vers l'armure, comparateur de 0 à 15). `Stations` (`SavedData` du niveau) connaît toutes les stations, terrain chargé ou non, et les `Trip` en cours : pendant un trajet, les pièces ne sont que là, et le monde n'en montre qu'une image (`SuitFlight`). Une armure n'est donc jamais ni perdue ni doublée. Appel : 1 000 FE et 10 par bloc.
- **Réparation dans la station** : `RepairRules` (pur et testé : tous les nombres, partage du courant avec la batterie), `RepairMetal` (ce que l'enclume accepte, sinon le lingot principal de la recette ; un tiers des lingots de la recette, jamais de circuit), `StationRepair` (dans le bloc : choix de la pièce, coffres, reste du lingot entamé, sauvegarde, ce qu'elle dit), `RepairLight` (lumière et étincelles). Un lingot n'est pris qu'au moment de servir ; le reste est gardé avec le bloc, et passe dans l'armure si on casse la station. Les entonnoirs sont ignorés, et rien n'est chargé pour regarder. Un plastron de Mark 42 dont une partie est ailleurs n'est pas réparé : chaque partie garde son usure. Les nanites ne tiennent pas dans une station : leur propre réserve les répare, sur leur porteur seulement. Ordre `REPAIR` : `assistant/Repairs`.
- **Charge** (`SuitCharge`) : composants `mcu:suit_charge` et `mcu:suit_home` du plastron, côté torse. Absent = pleine : les armures d'avant la 1.10.2 le sont.
- **Réacteur dans l'armure** (`SuitReactor`) : composant `mcu:suit_reactor` du plastron, côté torse. Absent = sans réacteur. Il est déplacé, jamais copié : clic droit dans l'inventaire (`click`, des deux côtés), objet en main sur une armure debout ou en station (`give`). Nanites et Hulkbuster n'en prennent pas (`fits`). Ce qui consomme un plastron (enclume, meule, recettes) refuse celui qui en a un ; un plastron usé le rend (`broken`).
	- *Deux questions à ne pas mélanger* : `ArcReactor.of` et `worth` disent ce qui alimente (le meilleur des deux, jamais la somme, les cellules avec le sien seulement) ; `ArcReactor.inChest` dit ce qui est dans la poitrine (nanites, Hulkbuster, pilotage à distance, retrait).
	- *Voie Iron Man* : le profil sauvegardé ne change pas. `HeroPowers.has` et `paths` disent ce qui est ouvert maintenant, `profile` ce qui est acquis ; `isReopened` est le seul endroit qui rouvre la voie, avec `HAD_REACTOR` (« l'a déjà suivie », synchronisé, gardé à la mort).
	- *Batterie* : `StarkPower.regain`, 2, 5, 12 ou 25 FE par tic, écrits toutes les `SuitCharge.PERIOD`. En entrant dans une armure, la jauge du porteur monte au niveau de la batterie, qui paie et garde 20 % (`SuitCharge.enter`). À plat, une armure qui a un réacteur attend 10 % (`relights`) ; posée à 5 %, elle attend 10 % aussi (`isLow`).
	- *Dessin* : `SuitArmorRenderer` dessine celui de l'armure, portée, debout, en vol ou accrochée ; `ArcReactorLayer` celui du joueur, seulement si l'armure n'en a pas.
	- Essai : `MCU_SHOWCASE=suitreactor` (`MCU_PART` : `bag`, `standing`, `moves`, `battery` avec `LIMIT=900`, `best`, `path`, `lent`, `save`, `look` ou `films`), à deux : `DUO_LIMIT=500 tools/duo/run.sh 0.075 reactor`. Tous les réacteurs du monde sont comptés à chaque tick, par sorte.
- **JARVIS dans la base** (`jarvis/`) : `JarvisServerBlockEntity` est la seule porte d'entrée ; droit, distance, courant et présence y sont revérifiés à chaque demande.
	- *Appartenance* : `Fixing` (pur, testé) dit par quoi un appareil rejoint un réseau, à travers son support ; `Wiring` le lit dans le monde. Rien n'est parcouru à chaque tic : `CableNetworks.changes` et `JarvisBases.changes` comptent ce qui bouge, et le serveur ne refait sa liste (`Roster`) que si l'un des deux a changé. Terrain non chargé : l'appareil reste dans la liste, « hors de vue », tant que le réseau peut encore y mener.
	- *Lecture* : `Probes.read` au moment où l'on demande, jamais une valeur gardée ; `UNKNOWN` si le terrain dort, ou pour un coffre au trésor jamais ouvert (le lire le créerait).
	- *Extensions* : `Probes.register` ajoute une machine lisible, `RelayOutputs` une sortie de relais ; `compat/create` ajoute ainsi le moteur Arc, sans que le cœur connaisse Create.
	- *Écoute* : `Assistants.available` demande aussi à `JarvisBases` ; `Assistants.shows` reste réservé au casque et aux lunettes. `JarvisBases.ALERT` annonce chaque panne une fois (`Troubles`).
	- *Écran* : `JarvisPayloads` (`Wish`, `View`), côté client `JarvisBase`.
	- *Paroles* (`jarvis/talk`, `assistant/BaseUnderstanding`) : la phrase est comprise chez le joueur et n'en sort pas ; `BaseOrderPayload` ne porte que la demande (`BaseRequest`), et même pas le nom d'une chose inconnue. `BaseUnderstanding` (pur, testé) passe avant `Understanding` et n'agit que si chaque mot a un sens : un nom à moitié entendu, une négation ou deux ordres à la fois ne font rien ; à égalité, les ordres qui existaient déjà gagnent. `BaseOrders` refait tout côté serveur : qui est entendu, droit, noms encore là, puis demande « lequel » ou « à combien » (`Ask`) au lieu de deviner. `BaseVoice` envoie `BaseReplyPayload` une fois à chacun de ceux qui sont à 12 blocs de l'enceinte. `Echoes` : la même phrase captée par deux joueurs voisins ne compte qu'une fois. Moins de 4 tics après une réponse, la dernière demande attend son tour.
	- *Casque et base à la fois* : une demande pour la base est répondue par l'enceinte, un ordre personnel par l'équipement. Sans équipement, ce que font les armures sort de l'enceinte (`BaseOrders.relays`) ; ce qui ne regarde que le joueur (santé, position) n'est envoyé qu'à lui, à son oreille (`Orders.handle`). Appeler l'assistant de la base par son nom s'adresse à elle.
	- *Routines* (`Routine`, `Routines`, `RoutinePayloads`, côté client `BaseRoutines`) : sauvegardées dans le serveur, un relais y est désigné par sa place et non par son nom. Une routine et un appareil n'ont jamais le même nom.
	- *Alertes parlées* (`BaseAlerts`, `AlertBook` pur et testé) : partent de `JarvisBases.ALERT`, dites une fois, gardées tant que personne n'est là, même quand le terrain se décharge (sauvegardées dans le serveur), oubliées si c'est réparé entre-temps ; palladium : pas de nouvelle alerte avant d'être remonté à 10 minutes.
	- *Micro* : près d'une base, `Listener` ajoute au vocabulaire les mots de `BaseUnderstanding.vocabulary` et ceux des noms ; `NameCheck.of` dit à l'écran si un nom peut être entendu. La voix est placée dans le monde (`voice/Place`), à pleine force jusqu'à 5 blocs, muette à 24.
	- Essai des paroles : `MCU_SHOWCASE=basevoice`, à deux : `tools/duo/run.sh 0.075 basevoice`.
	- *Atelier* (`stark/craft`, `talk/BaseCrafts`, `assistant/ThingUnderstanding`) : `CraftPlan` (pur, testé) calcule une chaîne sans connaître aucune recette : une façon de faire (`Way`) prend, rend, et se fait quelque part. Chaque sorte de fabrication est un `CraftMethod` du registre `CraftMethods` ; en ajouter une, c'est en enregistrer un, et `Machine` sert déjà toute recette qui dit son poste. `CraftStock` voit les coffres et réseaux qui touchent l'atelier par `ItemStorage.SIDED`, donc Tom's Simple Storage sans code pour lui. `WorkshopBlockEntity` tient une commande à la fois ; rien n'est jamais dans l'atelier, `MachineLoad` se souvient de ce qui est dans les machines, et la commande est recalculée au chargement. Les noms d'objets sont cherchés chez le joueur (`ThingNames`), dans sa langue et celle du mod ; le serveur ne reçoit que des identifiants et revérifie tout. Essais : `storage:orders`, `storage:trouble`, `storage:save`, et `storage:toms` avec le jar de Tom's (`MCU_EXTRA_MODS`).
	- *Écran du serveur* (`client/gui/jarvis`) : `JarvisServerScreen` et un `JarvisPage` par onglet. Il ne montre que ce que le serveur a dit et lui demande tout. Ses champs ne sont créés qu'une fois ; à chaque `View`, `arrange` remet les mêmes à l'écran, donc rien de ce qui est tapé n'est perdu. Purs et testés : `DeviceRows` (ordre, hauteurs), `Pane` (défilement), `Setting` (valeur qu'on fait glisser), `NameDraft`, `RoutineDraft`, `Told` (ce qu'une mesure dit dans une ligne). Textes : `JarvisScreenTexts`. Essai : `MCU_SHOWCASE=serverscreen`.
	- Essai : `MCU_SHOWCASE=jarvisbase`, à deux : `tools/duo/run.sh 0.075 jarvisbase`.
	- *Avec Create* (`compat/create`) : `ShaftProbe` lit tout bloc cinétique (`mcu:shaft`, mesures `mcu:speed` signée et `mcu:stress` sur la capacité, panne `mcu:overstressed`). Charge et capacité viennent de ce que le bloc sauvegarde : `KineticNetwork.calculateStress` réveillerait tout le terrain que l'arbre traverse. `RelayLink` (`mcu:redstone_link`) met un relais sur le réseau des liens ; `Transmitter` (pur, testé) garantit qu'il n'y est qu'une fois, et plus du tout une fois cassé ou endormi. Essai : `MCU_SHOWCASE=basecreate`, avec Create (`MODS=`) et sans.
- Modèles : `tools/gen_arc_motor.py`, `gen_accelerator.py`, `gen_station.py`. Scènes `energy`, `accelerator`, `station` (`MCU_PART` : `block`, `calls`, `trouble`, `apart`, `mishaps`, `save`, `look` ou `films` ; `LIMIT=900`), à deux : `tools/duo/run.sh station`. Scène `repair` (`MCU_PART` : `rules`, `look` ou `films`).

**Moteur Arc** (`compat/create`, seulement si Create est là) : `ArcMotorBlock` et son entité prolongent les classes cinétiques de Create ; `McuMod` et `McuModClient` ne les chargent qu'après `isModLoaded("create")`. Recette et butin ont une condition de chargement ; modèles et textures : `tools/gen_arc_motor.py`, qui y branche les réacteurs de `tools/gen_reactors.py`. État `reactor` (0 vide, puis l'ordre d'`ArcReactor`) et `lit` (il tourne).

**Voix en armure** (`compat/voicechat`, seulement si Simple Voice Chat est là ; scène `voices`, avec ou sans lui) : filtre posé chez celui qui écoute, rien n'est changé à ce qui est envoyé.
- **Licence** : le mod et son interface sont « All Rights Reserved », sans texte de licence pour l'interface ; sa documentation et sa FAQ invitent à l'intégrer dans un mod existant. On compile contre elle (`compileOnly`), elle n'est jamais dans notre `.jar`.
- **`HelmetVoicePlugin`** (point d'entrée `voicechat`) est la seule classe qui la mentionne. Simple Voice Chat la charge aussi sur un serveur : elle n'y fait rien. `EntitySound` dit quelle entité parle. Les membres d'un même groupe s'entendent par `StaticSound`, même côte à côte : son `getId()` est aujourd'hui l'identité du joueur, sans que l'interface le promette ; si ce n'est celle de personne de connu, ou si la personne est trop loin, la voix reste intacte.
- **`HelmetVoices`** : une fois par tic, `HelmetVoicesClient` lui donne la liste figée des casques fermés (armures à réacteur, Iron Spider ; ni masque de tissu, ni combinaison spatiale, ni Ant-Man). Les voix arrivent chacune sur son fil et ne lisent que cette liste, jamais le jeu. Oublié à la fin de la phrase, ou après une seconde de silence.
- **`HelmetFilter`** (pur, mesuré par `HelmetFilterTest`) : passe-bande 300 à 3 400 Hz (180 à 2 600 dans la Hulkbuster), saturation légère, écho de 2 ms (4 ms) entre les parois, niveau suivi sur un dixième de seconde. Passage d'un casque à l'autre en 960 échantillons. Une force plus faible élargit la bande au lieu de mélanger les deux voix, qui se creuseraient.
- **Ultron** (`Helmet.ULTRON`, pour qui est dans son corps, casque ou non) : la voix est en plus multipliée par un ronflement à 70 Hz, ce qui met deux notes à côté de chacune, et l'écho revient plus fort. À réutiliser pour Ultron Infini.
- Réglage `suitVoices` de `config/mcu-client.json`, de 0 (coupé) à 100 ; sa ligne n'apparaît dans l'écran que si le mod est là.
- **Essais** : aucun jeu de test n'ouvre le micro. Couper Simple Voice Chat (`muted`, `disabled`) ne suffit pas, il ouvre l'appareil quand même ; `QuietVoiceChat` écrit donc `run_local_server=false` dans la configuration du jeu de test avant tout démarrage : pas de serveur vocal en solo, donc ni connexion, ni micro, ni voix. Ne vaut pas pour un serveur dédié. Les événements eux-mêmes sont essayés par `HelmetVoicePluginTest`.
- **Même micro que l'assistant** : Simple Voice Chat l'ouvre par OpenAL (WASAPI partagé), l'assistant par Java (DirectSound). Windows permet les deux à la fois ; à essayer. Ce que l'on dit à JARVIS s'entend donc aussi dans le chat vocal si le micro y est ouvert.

**Mark 50** (`NanoSuit`)
- **Nanites** : une seule réserve (jauge `nanites`) pour les armes et les réparations. Portée, l'armure ne se répare pas seule ; dans son boîtier, sa pièce la plus usée regagne 20 points toutes les 5 s (`NanoSuit.mendHoused`), 60 avec le noyau d'Ultron, qui ne répare pas non plus une armure de nanites portée (`NanoSuit.isNanites`, Iron Spider comprise).
- **Armes** (G) : lame, bouclier (maintenu : arrête tout ce qui vient de face, 1,2 nanite par point de dégât ; un coup trop cher passe et le bouclier cède), canon, marteau, pinces, canons flottants. Les propulseurs dorsaux sortent aussi seuls en vol rapide. **`Restraint`** (`phase2/entity`) est ce qui retient quelqu'un : pinces de la Mark 50 et cage de Veronica ; jamais enregistré, plus court sur un boss ou un joueur, avec un répit avant de pouvoir être repris (`tools/gen_restraints.py`). La première place de réserve (V) change d'arme, accroupi revient en arrière. `NANO_WEAPON` dit à tous laquelle.
- **Réparation** : 45 nanites, 30 % de chaque pièce et 8 points de vie, toutes les 20 s.
- **Pose et retrait** : `NANO_FOLDING` (un bit par partie) prévient les clients ; les pièces ne rentrent dans le boîtier qu'à la fin. Boîtier perdu en route : l'armure reste sur le joueur.
- **Par parties** : accroupi + B ouvre le même panneau que la Mark 42 (Tab passe d'une armure à l'autre quand les deux sont là). `NanoSuit.toggle` sort une partie du boîtier ou l'y renvoie ; le plastron se partage avec `SuitParts`. Un gant tire, le bras droit et son gant ensemble font les armes, les bottes volent, le torse donne l'unirayon ; étanche seulement complète. Chaque partie déployée prend 4 nanites à la réserve, et ce qui reste dans le boîtier la recharge jusqu'à deux fois plus vite. Le composant `mcu:worn_over`, sur la pièce portée, dit ce qu'il y a dessous : on le voit et il protège encore là où l'armure n'est pas. B amène le reste, puis reprend tout.
- **Dessin** : `*_mask.png` (`gen_suit_models.py`) donne à chaque point l'instant où les nanites l'atteignent, `*_swarm.png` l'essaim qui précède le métal. L'opacité de la couleur fait avancer le tout (`entityCutoutDissolve`). Les armes sont des modèles du bras droit, sur le même principe.
- **Deux coups sur le réacteur** (`ReactorTaps`, purs et testés ; `ReactorTapView`) : le serveur met l'armure tout de suite, chaque client joue le geste et retient le départ des nanites de 9 ticks. Rien à annuler, donc : interrompu, elles sortent aussitôt. Sans réacteur nanotechnologique sur la poitrine, ou pour une seule partie, tout se passe comme avant. En première personne, `ReactorTapHandMixin`.
- **Nanites qui se déplacent** : `core/matter` partage une matière entre des parties sans savoir ce qu'elle est (`MovingMatter` : part voulue, minimum, écoulement en 8 ticks ; `Needs` : une situation qui va et vient ne bouge rien) et servira aux symbiotes. `NanoSharing` lui donne les nombres de l'armure (usure, réserve, priorités, 25 % au casque et au torse), `NanoMatter` dit à tous ce qui manque (sans aller et retour d'un cran quand l'armure se répare et que la réserve baisse) et ce que fait le porteur, `MatterView` en tire le même corps chez chacun. Seul effet réel : `NanoMatter.landing` prend jusqu'à 60 % d'une chute, 1,5 nanite par point. Une armure entière donne le droit de voler et le jeu ne compte aucune chute, comme avant. À court d'énergie en vol aussi : les nanites courent aux jambes, mais le réacteur redonne un peu d'énergie avant le sol, et avec elle ce droit. Seule une armure sans ses bottes prend donc des dégâts de chute, que les nanites adoucissent.
- **Trous** : quelques trous ronds par membre, toujours aux mêmes endroits, qui se referment comme ils se sont ouverts ; rien n'y bouge au repos. `*_holes.png` (`gen_suit_models.py`) donne à chaque point la part à partir de laquelle il est couvert, et l'opacité de la couleur choisit la part, sans shader à soi. Trois profondeurs sortent de ce seul masque (`MatterMask.under`) : le métal, puis les circuits (`*_circuits.png`, ce qui est allumé dans `*_circuits_lit.png`, à plat sur le membre), puis le corps au cœur des plus grands : jamais au-dessus de 60 % de couverture, un tiers des trous à 28 %. `*_rim.png` est le bord sombre. Une plaque part avec ce qui la porte. Ces images sont deux fois plus hautes que l'armure : la moitié du bas est pour les membres de gauche. Ce qui grouille (`*_swarm.png`) ne se voit au bord que pendant que des nanites arrivent ou partent (`MovingMatter.stirs`, exactement 0 au repos). Les deux masques, vague et trous, ne sont réunis, en 16 niveaux au chargement des ressources, que pour le temps où l'armure coule sur le corps. Une armure intacte garde le dessin d'avant. Un costume ou des plaques portés dessous, aussi épais que les nanites, en dépasseraient : ils restent cachés, comme la seconde couche de la peau.

**Mark 85** (`Mark85Weapons` ; pose, retrait, parties, réparation et vide : `NanoSuit`, commun avec la Mark 50)
- **`NanoSuit.suit`** dit laquelle des deux est portée, `called` celle dont parle le panneau, `madeOf` les parties dont une touche a besoin. Les outils et les propulseurs dorsaux restent à la Mark 50.
- **Armes**, toutes faites avec `core/energy` : tirs (`EnergyShot`, deux à la fois ; maintenu 24 ticks, un troisième bien plus fort), bouclier (`EnergyShields`, se recharge seul), lame (`through` : l'armure de la cible arrête 45 % de moins). Aucune ne sert sans énergie, `update` éteint ce qui reste.
- **Collecteur** : 32 ticks pour capter, 14 de rayon, quatre brûlures le long de la visée. Un dôme ou un mur l'arrête.
- **Foudre** : `absorbs` annule tout dégât `is_lightning` et la foudre de Thor (`ThorAbilities.shock`, `bolt`, `Strike` vise aussi un allié qui la porte), `OVERCHARGED` le dit à tous ; perdu si l'armure s'en va ou si le jeu est rouvert. Pendant 2 s, `quench` éteint le feu qu'elle allume contre son porteur.
- **Dessin** : `SuitLimbs` (segments, lame) et `SuitLimbsLayer`, modèles `mark85_fins` et `mark85_blade` de `gen_suit_models.py`.
- **Pierres** (`NanoGauntlet`, `SuitStonesScreen`, scène `mark85:stones`) : composant `mcu:gauntlet_stones` sur le plastron, du côté du torse quand il se sépare (`SuitParts.take`). `NANO_GAUNTLET` dit à tous que le gant est formé ; `InfinityGauntletItem.worn` rend alors le plastron, donc toutes les capacités du Gant servent telles quelles. Un vrai Gant en main passe avant. `StoneAbilities.strain` partage le coût d'un pouvoir avec l'armure (`absorb`), qui ne casse jamais ainsi. Brisée par des coups, elle rend ses pierres (`broken`) ; `UniqueStones` les compte où qu'elle soit. Le gant se forme et se défait accroupi : avec la touche du bouclier, puis avec celle qui change de pierre, la même par défaut (V).

**Stormbreaker** (`ThorWeaponItem`, commun avec Mjolnir)
- **Obtention** : forgée à Nidavellir, 5 lingots d'Uru et 2 rameaux de Groot. Uru : un filon de 3 au plus tous les trois chunks, entre y -64 et -36, au haut fourneau seulement. Rameaux : deux dans le second coffre de PEGASUS (`chests/pegasus_vault`), et dans ceux de Morag.
- **À qui elle obéit** : à la voie `thor`, digne ou non. Les autres la voient tomber à leurs pieds. `Might` dit ce que chaque arme vaut (dégâts, rebonds, portée des éclairs, part gardée contre les joueurs).
- **Mêmes gestes que Mjolnir**, sauf tourner, en plus fort : le lancer va d'un ennemi à l'autre (3 au plus) sans rebondir sur les murs, les éclairs sautent sur 2 cibles de plus. Entre joueurs, la moitié des dégâts.
- **Plongeon** (`ThunderDive`) : V en l'air en regardant le sol (35° au moins). L'impact frappe autour, jusqu'à 7,5 blocs et 18 dégâts selon la hauteur. Depuis un vol, il y met fin (`HoverFlight.stop`) : l'air freinerait qui vole encore.
- **Vol** (`ThorFlight`) : l'arme est relue à chaque tick, car une main se vide en un tick ; perdue en l'air, il tombe pour de bon (`FallGuard.falls`) ; à bout d'endurance, l'arme encore en main amortit la chute. À bout d'endurance, on ne redécolle pas avant d'avoir touché le sol (`SPENT`) ; l'arme revenue en main pendant la chute, si. `HERO_FLIGHT` dit aussi aux autres que c'est une arme qui tire (`isPulled`). `PulledFlight` tend le bras vers là où l'on va, quelle que soit l'inclinaison du corps, l'arme tourne dans le poing (`ItemInHandLayerMixin`), et tout s'inverse pour la main gauche. `ThorFlightFx` : le souffle du décollage.
- **Vol et marteau tourné** : le bras et l'arme suivent le tournoiement, le corps vole toujours couché ; la traction revient quand le marteau s'arrête (`HammerSpinView.pullLeft`). Au décollage (`ThorFlight.takeOff`), Mjolnir fait trois tours de lui-même (`HammerSpin.show`), sans rien charger ; il cède dès que l'on s'éloigne (`PulledFlight.goes`). Pas de nouvel élan moins de trois secondes après le dernier décollage. Essai : `thorflight`, `MCU_PART=both`.
- **Les deux à la fois** : accroupi + clic gauche lance l'arme en main ; sans arme de Thor en main, G rappelle celle qui manque, une à chaque appui. Les entités gardent leurs noms d'origine (`thrown_mjolnir`, `resting_mjolnir`), l'arme est dans l'objet qu'elles portent.

**Bifrost** (`phases/phase3/bifrost`, compétence `bifrost`, voie `thor` niveau 5)
- **Destinations** : les lieux de l'écran des destinations (ici sans mana ni magie), et les royaumes (`Realms`), que le Bifrost connaît sans y être allé. Midgard (le point de départ du monde) et Asgard. Une nouvelle planète s'ajoute avec `Realms.register`.
- **Voyage** : 2 s de charge, qu'un coup reçu interrompt, puis on attend que l'arrivée soit chargée (10 s au plus). La colonne frappe, soulève, et 16 ticks plus tard tout le monde est ailleurs (`BifrostSequence`). 60 d'endurance, rendus si le voyage n'a pas lieu.
- **Passagers** : le porteur, les joueurs accroupis et les animaux apprivoisés debout, à moins de 4,5 blocs. Un joueur debout n'est jamais emporté.
- **Arrivée** : les monstres et les joueurs adverses sont repoussés à 7 blocs à la ronde, une fois ; ni villageois, ni bétail. Le cercle de runes n'est que de la lumière (`BifrostColumn`, jamais sauvegardé) : aucun bloc ne change, il s'efface en 30 s.
- **Vue** : les couleurs cachent le changement de monde ; elles remplacent aussi l'écran de chargement (`LevelLoadingScreenMixin`).
- **Appel à Heimdall** (`heimdall_call`) : qui a la voie `thor` appelle Heimdall, sans arme ni compétence à débloquer. Il mène à Asgard et nulle part ailleurs, puis on lui parle. Mjolnir ne commande pas le Bifrost ; Stormbreaker en main, la même place est le vrai Bifrost.
- Ni depuis la dimension miroir, ni vers elle.

**Asgard** (`phases/phase3/asgard`, dimension `mcu:asgard`)
- **Plan** : `AsgardPlan` donne le matériau de chaque bloc à partir de ses seules coordonnées, sans classe du jeu ; `AsgardGenerator` le traduit en blocs, tronçon par tronçon. La cité est donc la même dans tous les mondes. Habitants et coffres sont posés à l'étape de décoration.
- **Arrivée** : l'observatoire, au bout du pont. **Départ** : par le Bifrost, un portail, ou en parlant à Heimdall (`Bifrost.ask`), qui envoie n'importe qui vers un royaume ou un lieu retenu ; le serveur vérifie qu'on est à moins de 8 blocs de lui.
- **Vide** : `RealmKeeper` (commun aux royaumes) ramène à l'observatoire. On peut y poser son lit pour y réapparaître, pas y dormir.
- **Habitants** : `Asgardian`, une seule entité à cinq rôles (citoyen, garde, Heimdall, forgeron, et Eitri à Nidavellir). Heimdall est invulnérable ; lui et le forgeron sont remis à leur poste s'ils manquent. Citoyens et gardes sont remplacés cinq minutes après leur mort, reconnus à l'adresse de leur maison.
- **Or d'Asgard** : blocs propres au mod, qui ne se fondent pas en lingots. La mer s'arrête sur un rebord de pierre ; ce qui tombe (`sea_fall`) n'est pas de l'eau et ne coule jamais.
- **Ciel** : `PlanetSky`, une image par monde dont le type a `"skybox": "end"` ; le bon ciel se voit aussi à travers un portail.
- Textures, ciel, échanges et butin : `tools/gen_asgard_world.py`.

**Nidavellir** (`phases/phase3/nidavellir`, dimension `mcu:nidavellir`)
- **Plan** : `NidavellirPlan` et `NidavellirGenerator`, sur le modèle d'Asgard. L'étoile au centre, le grand anneau autour, la forge au sud.
- **Forge** : `StarCrucibleBlockEntity`. Le creuset n'accepte que ce qui mène à une œuvre (`StarForge`, règles pures). La commande de l'iris est un clic maintenu ; dix secondes de lumière fondent le métal, qui refroidit deux fois plus vite si on lâche. 3 dégâts par seconde, 1,5 avec la voie `thor`. L'arme finie se tient debout devant le creuset. Une œuvre de plus : une ligne dans `FORGE`.
- **Étoile** : `StarRenderer`, une sphère dessinée sans brume autour des blocs, visible de tout l'anneau. Avec Living Horizons, `ExclusionsMixin` retire de nos mondes sa brume au sol, qui remplissait le vide.
- **Lumière** : `StarForgeFx`, tant que l'iris est ouvert. L'étoile, l'iris, la commande et le creuset sont incassables.
- **Eitri** : gardien comme Heimdall (`Role.gatekeeper`), géant, il ouvre le même choix de destinations.
- Textures, ciel, butin et données du monde : `tools/gen_nidavellir.py`.

**Vormir** (`phases/phase3/vormir`, dimension `mcu:vormir`, scène `vormir`)
- **Plan** : `VormirPlan`, une colonne à la fois (`Column`), testé. Un sentier de dalles monte sans un saut jusqu'aux deux tours ; derrière l'autel, le vide.
- **Sacrifice** (`SoulSacrifice`) : seulement un animal apprivoisé par le joueur, à 8 blocs de l'autel. Un premier clic dit le prix, le second, accroupi, l'accepte. Autant de fois qu'on veut. Si le joueur part entre-temps, la pierre l'attend sur l'autel.
- **Gardien** (`Role.KEEPER`) : au pied du sentier, il explique et ouvre le choix de destinations.
- Textures, ciel et données du monde : `tools/gen_vormir.py`.

**Svartalfheim** (`phases/phase3/svartalfheim`, dimension `mcu:svartalfheim`, scène `svartalf`, `MCU_PART=land|monolith|wreck`)
- **Plan** : `SvartalfPlan`, une colonne à la fois, testé, en blocs du jeu ; `DarkShip` (les longs vaisseaux, couchés ou debout) et `AetherMonolith` (la pierre fendue en (0, 0), l'escalier au nord, la salle dessous). On arrive en (0, 150), face à la pierre. Le voir sans le jeu : `SVARTALF_PREVIEW=<dossier>` et le test `SvartalfPlanTest`.
- **Place du combat** : `Svartalfheim.FIELD`, au sud de la pierre ; `SvartalfPlan.FIELD` blocs autour sont plats et vides, sur `FIELD_HIGH` de haut.
- **Éther** (`Aether`, réponses dans `AetherRules`) : l'autel ne donne que ce que `UniqueStones` dit libre, une orbe le reçoit. Perdu, il y revient, et la lumière de la salle avec lui, jamais sous les yeux de quelqu'un.
- **Pour son gardien** : `Aether.onApproach` appelle quand quelqu'un arrive près de la pierre (à nouveau s'il est parti, mort ou déconnecté ; rien n'est sauvegardé), `Aether.guard` refuse l'Éther tant qu'il est debout.
- **Combat de Malekith** (`AetherWatch`, sauvegardé avec ce monde ; scène `malekith`, `MCU_PART=arrival|phase1|phase2|defeat|leave`, à deux : `DUO_LIMIT=700 tools/duo/run.sh 0.075 malekith`) : quatre moments, `COMES`, `FIGHT`, `FALLEN`, `LEAVES`, dont `WatchRules` (pur, testé) décide. Seul `FIGHT` reprend après un redémarrage ; tout autre moment s'efface, ceux qui en étaient aussi.
  - **La pierre n'est jamais à lui** : `drawn` dit seulement qu'on la voit sur lui et plus sur l'autel (`Aether.shows`). `UniqueStones` continue de la dire à personne, il n'y a donc rien à perdre ni à doubler.
  - `Malekith` est un `StoryBoss` ; `MalekithRules` (pur, testé) a tous les nombres et le chemin du vaisseau, dont un test vérifie qu'il ne traverse rien. `DarkCruiser` est au-dessus du terrain dès le début, seule son image vient de loin ; `Lift` fait descendre et remonter ceux qui sont dans sa lumière.
  - `DarkSphere` attire : chaque jeu y attire son propre joueur, le serveur les autres ; ce que fait son cœur (`mcu:dark_matter`) ne repousse personne, sinon on y serait rejeté en sortant du côté de Malekith. `DarkLance` montre sa marque, puis sort. `RedWave` n'est que l'image d'une vague, à la hauteur qu'il faut sauter ; `Malekith` dit qui elle touche. Rien de tout cela n'est enregistré, le vaisseau non plus.
  - Pour essayer : `/mcu malekith start|stop`, sur place, même s'il a déjà été battu. Vaisseau, lance et marques : `tools/dark_matter.py`.
- **Sentinelle** (`Role.SENTINEL`, l'allure des gardes d'Asgard) : à l'arrivée, elle ouvre le choix de destinations.
- Ciel, autel, butin et données du monde : `tools/gen_svartalfheim.py` ; le vent dans `tools/gen_sounds.py`.

**Titan** (`phases/phase3/titan`, dimension `mcu:titan`, scène `titan`)
- **Plan** : `TitanPlan`, une colonne à la fois, testé, en blocs du jeu. Le cadran solaire (0, 0) et l'aire d'atterrissage (0, 64) sont dégagés jusqu'au ciel ; autour, la ville, l'aqueduc, les moulins (`Mill`) et l'épave (`Wreck`) à l'ouest. Plus loin, tout vient du hasard, le même dans chaque monde.
- **Pesanteur** : `Titan.WEIGHT`, 0,4. Trois modificateurs non sauvegardés (gravité, hauteur de chute sans dégât, dégâts de chute), posés ou retirés à l'entrée de tout être vivant dans un monde.
- **Voir le plan sans le jeu** : `TITAN_PREVIEW=<dossier>`, le test `TitanPlanTest` y dessine une carte et des vues.
- Ciel, butin et données du monde : `tools/gen_titan.py`.

**Morag** (`phases/phase3/morag`, dimension `mcu:morag`, scènes `morag:land`, `morag:temple`, `morag:tide`)
- **Plan** : `MoragLand` (la mer, les falaises, l'île d'atterrissage en (0, 96), les ruines) et `DrownedTemple` (le temple, dessiné une fois), purs et testés. `MoragGenerator` en fait des blocs, à marée haute. `Column.wet` dit où est la mer.
- **Marée** : `Tide` (pur, testé) déduit la hauteur de l'eau du seul temps de jeu : 10 min haute (y 64), 5 min basse (y 52), une couche toutes les 7 s entre les deux. Seul le bassin fermé devant et dans le temple bouge ; ses places viennent d'un remplissage du plan à partir de la chaussée, qui échoue s'il atteint la mer. `TideKeeper` les change quelques-unes par tick, sans mise à jour des voisins : rien ne coule. Un chunk chargé est remis d'un coup à la bonne hauteur ; rien n'est sauvegardé. Seule l'eau change, jamais ce qu'un joueur a posé.
- **Personne n'est piégé** : les tests marchent dans le plan. De chaque endroit du bassin on atteint le sec avant l'eau, et de la salle de l'Orbe on revient au vaisseau sans passer sous la mer haute.
- **L'Orbe** (`OrbStandBlock`) : prise à la main, elle passe par `UniqueStones` ; perdue pour de bon, elle revient sur le socle quand personne n'est à moins de 48 blocs, au plus tard quand quelqu'un se pose de nouveau là-bas. `OrbTaken.EVENT` est appelé côté serveur quand quelqu'un la prend : Korath s'y branche.
- **Korath** (scènes `korath:arrival`, `fight`, `half`, `defeat`, `leave`, `lost`, `ways`, `tide`)
  - `KorathRules` (pur, testé) : ses chiffres, ce qu'il fait ensuite, quand il vient, par où, et les étapes `AWAY`, `LANDS`, `COMES`, `FIGHT`, `LEAVES`.
  - `TempleWays` (pur, testé contre le plan) : des points de passage, du socle à l'île d'atterrissage. Lui et ses hommes vont de l'un au suivant ; un passage sous la mer coûte plus cher, donc à marée haute ils prennent le tunnel. Ils respirent sous l'eau et marchent au fond.
  - `KorathHunt` : tout ce qui se passe, une fois par tick sur Morag, enregistré dans `HuntState`. Un soldat ou lui qui n'est pas sur sa liste disparaît en se chargeant : pas de double. On ne les pose et on ne les retire que là où aucun joueur ne peut les voir, même en se retournant.
  - Ils viennent quand un joueur en survie prend l'Orbe, puis chaque fois que quelqu'un la rapporte sur Morag ou revient la chercher au temple, jusqu'à ce qu'il soit battu une fois dans ce monde. Personne là-bas pendant 10 s : ils s'en vont.
  - Il change d'arme par un seul geste (`KorathMoves.gesture`, testé) : la main porte le fusil au dos, puis tire les lames des cuisses. Le même chemin à l'envers.
  - Son bouclier est un `EnergyShield.Kind.back` : il couvre le dos au lieu de l'avant.
  - `/mcu korath start|stop|beaten`.
- **Pluie** : `RainMixin`, dans ce monde seulement ; la météo du jeu est commune à tous.
- **Voir le plan sans le jeu** : `MORAG_PREVIEW=<dossier>`, le test `MoragLandTest`.
- Ciel, butin, socle et données du monde : `tools/gen_morag_world.py` ; runes, champ de lumière et orlonis : `tools/gen_morag.py`.

**Benatar** (`phases/phase3/space`, scène `ship`)
- **Vol** : `ShipFlight` (règles pures, testées) ; c'est le jeu du pilote qui déplace le vaisseau, comme une barque. Sans pilote, le serveur le pose doucement.
- **Places** : le premier joueur pilote, puis trois passagers ; les animaux apprivoisés debout à 6 blocs montent avec leur maître et laissent leur place aux joueurs. Trop grand (Hulk, géant, Hulkbuster) : refusé. Assis, aucun pouvoir ne se déclenche.
- **Boîte** : celle de la cabine seulement (4 blocs) ; le jeu ne retrouve pas bien les entités plus larges. Ailes et nez traversent les murs.
- **Coque** : 300 points, 60 par lingot de titane. À zéro il redevient une épave, jamais perdue ; réparation : 16 titane, 4 palladium, 1 réacteur Arc. En créatif, accroupi + coup le retire.
- **Épave** : structure `benatar_wreck`. Modèle, textures et aperçu : `tools/gen_benatar.py` (`--preview`).

**Espace** (`phases/phase3/space`, scènes `space` et `voyage`)
- **Monde** : `mcu:space`, vide, écrit à la main dans `data/mcu` (dimension, type, biome). Le passage n'a ni écran ni coupure.
- **Une seule image** : `Orbit` (règles pures, testées) traduit l'altitude sur Terre en distance à la planète. Les deux mondes dessinent alors la même Terre, avec le même shader (`core/space`) : `SpaceView` en fait le ciel de l'espace, et sur Terre un voile posé sur le sol, de y 340 à 440. On change de monde à y 700.
- **Passage** : le monde d'arrivée est envoyé d'avance (`PortalWorlds.alsoShow`) ; le serveur attend que tous à bord l'aient reçu. Le vaisseau garde son numéro d'entité. Le client met un vaisseau provisoire (`ShipCrossing`) jusqu'à ce que le serveur dise qui est à bord.
- **Retour** : à l'endroit d'où l'on est parti. Le voile reste tant que le sol n'est pas prêt.
- **Serveur** : le jeu refuse un véhicule qui fait plus de 10 blocs entre deux pas du serveur ; `ShipSpeedMixin` en laisse 64 au Benatar.
- **Autres mods** : Voxy garde son moteur de côté pendant le séjour (`VoxyBridge.crossing`) et n'enregistre rien de l'espace ; Diorama écrit sa carte sans arrêter le jeu ; Living Horizons se tait sous le voile (`mixin/horizons`).

**Villageois** (`village/McuVillagers`, scène `villagers`)
- Trois métiers, chacun avec son bloc : `mystic_master` (pupitre de Kamar-Taj), `stark_engineer` (établi Stark), `wakandan_trader` (étal wakandais).
- Échanges en données (`villager_trade`, `trade_set`), écrits avec les textures et les blocs par `tools/gen_villagers.py`. Le livre des arts mystiques ouvre la voie `mystic` dès le premier niveau ; l'anneau s'achète au troisième.
- `SanctumFeature` y installe un maître et son pupitre.

**Planètes et saut** (scène `planets`, `MCU_PART=vormir|nidavellir|titan|morag`)
- **Plan** : `Planet` (pur) dit où est chacune. Même rayon pour toutes, donc mêmes règles d'`Orbit`. Vormir, Titan et Morag se rejoignent à travers l'air, comme la Terre ; Nidavellir et Knowhere n'ont pas d'air autour d'eux (`Planet.hasAir`), on passe de l'espace à son monde sans changer de place.
- **Arriver de n'importe quel côté** : le sol d'un monde est plat et son image dans l'espace est le sommet de la planète. On entre donc d'où l'on vient (`Orbit.enters`), la vitesse vers la planète devient une vitesse vers le bas (`Orbit.down`), et la planète tourne sous le vaisseau entre y 700 et 440, tant qu'elle cache le sol (`Orbit.over`, dessiné par `SpaceView`). Voler droit dans cette tranche fait descendre (`Orbit.sink`), sauf si l'on monte.
- **Saut** : pilote, touche de sprint maintenue vers une planète à plus de 1100 blocs ; on ressort à 560 blocs d'elle, dans le même monde.
- **Astéroïdes** : `AsteroidPlan` (pur, testé), un champ au milieu des quatre mondes ; `SpaceGenerator` en fait des blocs, `AsteroidSky` dessine dans le ciel ceux qui sont trop loin. Autour de Nidavellir, ce sont les rochers de son propre monde, aux mêmes places. Un sur six a un filon de vibranium. Le vaisseau freine seul devant un rocher.

**Knowhere** (`phases/phase3/knowhere`, scènes `knowhere:city`, `market`, `ship`, `bounty` et `planets:knowhere`)
- **Plan** : `KnowherePlan` (pur, testé), une colonne à la fois : le crâne, la rue, la place devant l'œil, la taverne. Le voir sans le jeu : `KNOWHERE_PREVIEW=<dossier>` et `KnowherePlanTest`. De loin, `AsteroidSky.head` le dessine dans le ciel de l'espace, qui n'en a aucun bloc : un monde commencé n'a rien à régénérer (vérifié sur un monde de serveur 1.15.1).
- **Habitants** : `KnowhereFolk`, un corps et des parties (`FolkLook`, `FolkRenderer`). Ceux qui vendent sont invulnérables et tenus à leur place par `RealmKeeper`, qui prend maintenant n'importe quel `Seat`.
- **Prix** : `tools/gen_knowhere.py` (`SELLS`, `BUYS`, `RARITIES`), 99 unités au plus. `KnowhereTradesTest` vérifie que rien ne s'achète plus cher qu'il ne se vend et qu'aucune Pierre n'est à vendre. Étal renouvelé chaque jour de jeu.
- **Vaisseau** : `Benatar.Part`, trois pièces en un seul entier synchronisé ; la soute tombe avec le vaisseau s'il est retiré.
- **Musique** : `Mixtape`, un air original de 28,8 s qui boucle (`gen_sounds.py`, `mixtape`). Rien n'en est enregistré. `DancingSaplingBlock` ne se réveille que s'il y a de la musique à moins de 9 blocs.
- **Primes** : `BountyRules` (pur, testé) tire les avis du jour de la graine du monde, les mêmes pour tous ; `Bounties` garde le carnet de chacun (attachement `mcu:bounties`) et fait apparaître le hors-la-loi à 28-50 blocs du chasseur. `Outlaw` ne vise que son chasseur et qui le frappe ; il n'est jamais enregistré et s'en va si le chasseur meurt, part ou s'éloigne de plus de 130 blocs.
- Habitants et hors-la-loi sont originaux ; les clins d'œil aux Gardiens sont dans les dialogues, la cassette et la pousse.

**L'équipage** (`phases/phase3/crew`, scènes `crew:tavern`, `land`, `ship` et `duo:crew`)
- **Carnet** : `CrewRules` (pur, testé) : qui a demandé, qui a rejoint, et l'ordre de chacun (`PORT`, `WITH`, `GUARD`). Un carnet par joueur, attaché et gardé à la mort, envoyé à lui seul : sa propre taverne montre une chaise vide quand l'équipier est avec lui (`KnowhereFolk.isGone`).
- **Présence** : `Crews` regarde deux fois par seconde où chacun devrait être et le fait apparaître ou partir. `CrewMate` n'est jamais enregistré sur le disque : rien ne se perd ni ne se double, le carnet suffit. Il passe d'un monde à l'autre comme passager du vaisseau.
- **À bord** : une cinquième place, pour l'équipage seulement (`Benatar.hasRoom`). Le cap choisi est une donnée du vaisseau (`COURSE`) ; `Course` (pur, testé entre tous les mondes) dit où regarder, et c'est le jeu du capitaine qui vole, avec les mêmes règles que lui. Le serveur rend les commandes au premier geste ou à l'arrivée.
- **À terre** : ils ne s'en prennent qu'à ce qui en veut au capitaine ou à l'un d'eux, et à ce que le capitaine frappe ; jamais à un joueur.
- `/mcu crew [pilot|mechanic|bruiser|healer]` pour un opérateur.

**Le vide** (`Vacuum`, `Oxygen`, scène `vacuum`)
- **Qui respire** : à bord ; Mark 50, Mark 85 et Mark 39 complètes, casque fermé ; corps synthétiques ; combinaison ou masque avec de l'oxygène. Sinon 8 s de souffle (1 min 30 s pour un Asgardien), puis des dégâts. On ne peut sortir du vaisseau que si l'on respire dehors.
- **Sous l'eau** (`SuitTraits.isWatertight`) : toutes les armures d'Iron Man à partir de la Mark VI, complètes et casque fermé ; les Mark I à V prennent l'eau. L'Iron Spider, étanche, aussi. La combinaison spatiale y vit sur ses bouteilles (`Vacuum.breathesBottled`, appelé seulement quand rien d'autre ne fait respirer) ; le masque des Gardiens, non.
- **Bouteilles** : la réserve de chaque bouteille est un composant (`mcu:oxygen`), celles d'une tenue un autre (`mcu:oxygen_tanks`). S'équipent en les utilisant, ou par clic droit sur la tenue dans l'inventaire.
- **Poids** : presque nul près d'un rocher, nul ailleurs ; saut et accroupi montent et descendent. Le contrôle du vol du serveur est levé là-bas (`ShipSpeedMixin`), et ce qu'on mine reste sur place.
- **Mark 39** : aucune photo de près ne permet de la copier ; coque blanche, joints noirs et argent attestés, le reste inventé.

**Structures** (`RuinStructure`, type `mcu:ruin`) : les ruines sont des structures du jeu, dessinées par leurs features. Biomes et espacement dans `tools/gen_worldgen.py`. Elles restent à six chunks des villages, qui se construiraient par-dessus. Le temple de Morag et le monolithe noir (`found=False`) ne sont dans aucun `structure_set` : ils sont d'autres mondes (le temple, plus grand, est sur Morag ; le monolithe est à Svartalfheim, plus grand, par son propre plan) ; leur code, leurs plans et leurs tables restent, pour les mondes qui en ont déjà et pour `/place`. La scène `ruins` en visite une dizaine de chaque. Une grotte peut s'ouvrir et se remplir d'eau après le choix de l'endroit : la ruine va alors sur le sol sec le plus proche (8 blocs au plus), sinon l'eau est comblée sous elle. Vérifier : scène `ruins`, et `wrecks` pour les épaves (à part : `ruins` laisse des centaines de fichiers de région à écrire, et sur un disque dur chaque nouvel endroit les attend ; la fermeture du monde peut y dépasser cinq minutes, sans que les vérifications soient en cause) ; `MCU_PART=<graine>` pour rejouer un monde.

**Météorite et monolithe** (`MeteoritePlan`, `MonolithPlan`, type `mcu:laid`) : trois variantes chacun, tirées de la graine de l'endroit. Le minerai de la météorite reste de 4 à 6 blocs (5,3 en moyenne avant), le coffre du monolithe garde sa table. La lumière des veines (`VeinBlock`) est une texture animée (`tools/gen_veins.py`) ; poussières et sons viennent de `animateTick`, donc rien ne se calcule quand personne n'est là. Les bêtes de la météorite (`MeteoriteLife`) naissent avec le terrain, une seule fois, et gardent leur coin (`setHomeTo`). Les pierres qui montent et descendent autour du monolithe ne sont pas des blocs : la lueur qui les tient (`AetherLightBlockEntity`) en garde la liste, le client les dessine selon l'heure du monde, et elles tombent si on éteint cette lueur. Vérifier : `MeteoritePlanTest`, `MonolithPlanTest`, scènes `rocks:rules` et `duo:rocks` ; images : `rocks`, films : `rocks:films`.

**Base d'HYDRA** (`HydraBasePlan`, type `mcu:laid`) : trois variantes (garnison, dépôt, oubliée), la façade tournée vers le bas de la pente (`Faced`). Deux entrées : la porte et le puits d'aération de la butte. L'émetteur garde le plan de l'endroit (`Layout`) ; une base d'un ancien monde n'en a pas et reste comme elle était, sans alarme. Un garde ne voit que devant lui (24 blocs, 12 dans le noir, moitié si l'on est accroupi) et met 1,7 s à donner l'alarme ; le frapper l'en empêche. Alarme (`BaseAlarm`) : une seule pour tous, 30 s après la dernière fois que quelqu'un est vu, ou coupée à un boîtier. Le projecteur (`SearchlightBlockEntity`) balaie la nuit selon l'heure du monde, sans message réseau. Le prisonnier (`Prisoner`) est libéré une fois : deux cellules de Tesseract et trois émeraudes. Rien ne tourne sans joueur à moins de 64 blocs. Camps : `TransmitterBlockEntity.hunts` dit seul de qui projecteur, gardes et alarme s'occupent ; un joueur d'HYDRA est chez lui, et le prisonnier refuse son aide. `HydraBaseRooms` retrouve les salles à partir du `Layout` (place de Strucker, cellules, salles d'où viennent les renforts), donc aussi dans une base déjà bâtie ; sans `Layout`, les anciennes coordonnées servent. Les contrats se jouent dans les deux.

**Forme astrale** (`phases/phase2/astral`) : l'esprit est un joueur en mode spectateur (`Astral`), ce qui donne sans rien écrire le passage des murs, Sodium compris, et l'absence de coups et d'objets. `SpiritMixin` ne l'envoie qu'à qui connaît les arts mystiques (`Astral.sees`), vivant ou non : les autres jeux ignorent jusqu'à sa présence (duo `astral`). L'attachement `mcu:astral` (enregistré) garde le corps, l'endroit et le mode de jeu à rendre ; qui revient en jeu hors de son corps y est ramené (`OUT` ne survit pas au serveur). Le corps est un `Mannequin` (`SynthMind.lay`) avec une copie de l'armure ; l'esprit garde tout sur lui. Les monstres ne visent que les joueurs : `lure` les envoie sur le corps. Les touches sont arrêtées dans `McuNetworking`, le menu des spectateurs par `SpectatorGuiMixin` et `SpectatorPacketMixin`. Séparé de `OWN_BODY` (Vision, Ultron) : l'un exclut l'autre.

**Maîtrise** (`Mastery`) : recharge dans `PlayerCaster.adjustCost`, préparation dans `ChannelTracker.begin`, qui commence une partie du chemin plus loin et recule d'autant le début envoyé au client : jauges, effets et durées suivent sans autre changement.

## 8 ter. L'histoire

Module `phases/story`, scènes `story` (une mission de bout en bout, puis relecture ; `MCU_PART=rest` : les missions 3 à 5 avec leurs comptes rendus ; `early` : le sceptre et Crâne Rouge avant qu'on les demande ; `walk` : chaque lieu parcouru à pied, dégâts de chute actifs ; `world` : lieux trouvés dans un vrai monde) et `hydra` (`MCU_PART=kinds|boss` ; `helmet` : le boss casque fermé, tout l'écran à la fois).

**Missions** (`Story`, `StoryProgress` : règles pures, testées)
- Un acte est un fichier `data/<ns>/mcu/act/<nom>.json` (registre synchronisé, extensible par data pack) : `order`, puis des missions (`needs`, `goals`, `rewards`, `experience`). Buts : `talk`, `reach`, `defeat`, `obtain`, `use`. Textes : `story.<ns>.<acte>.<mission>` et `.desc`, `.goal.N`, `.brief`, `.hint`, `.done` (`StoryTexts`).
- L'attachement `mcu:story` compte ce qui a été **fait** (`deeds`), demandé ou non : ce qui l'a été avant compte. Seul ce qu'un but nomme est retenu ; `proof` nomme un progrès qui prouve l'époque d'avant l'histoire. Parler ne compte qu'une fois le reste fini.
- `Stories` observe : structures à moins de 26 blocs, objets portés, morts (partagées par tous les joueurs à 48 blocs). Le prochain lieu est cherché une fois, dans 24 carrés, puis retenu. `/mcu story restart|skip [mission]` (opérateur).
- Un nouvel acte : un fichier, ses textes, et `Stories.used` ou `reached` pour ce que le jeu ne sait pas dire seul.

**Bases** (`Post`, `TransmitterBlock`, `Garrison`) : chaque base a un émetteur incassable, qui dit de quelle base il s'agit et qui la garde. La garnison naît quand un joueur **qui n'y est jamais venu** approche (et trois jours après, sauf émetteur coupé) : le second joueur d'un serveur ne trouve donc ni base ni coffre vides. Coupé, plus de renforts. Les positions de `Post` et les dessins des features vont ensemble.
- `hydra_bases` : avant-poste, laboratoire et forteresse partagent un seul ensemble de structures, donc jamais l'un sur l'autre. `apart_from` (`RuinStructure`) écarte aussi des autres ruines et structures du jeu. ±15 blocs au plus autour du milieu.

**Soldats** (`Trooper` → `HydraAgent`, `ShieldAgent`, `NickFury`, `RedSkull` ; `TrooperRenderer`, `tools/hydra_bodies.py` pour HYDRA et Crâne Rouge, `tools/shield_bodies.py` pour le S.H.I.E.L.D., `tools/gen_hydra.py` pour les armes) : l'action en cours est synchronisée, chaque coup s'annonce par une pose. Alliés entre eux (`considersEntityAsAlly`) sauf sous contrôle mental. `EnergyBolt` : se pare au bouclier, n'abîme aucun bloc.

**Armes en main** (`GunHold`, scène `guns`) : les transformations d'affichage (`tools/gen_hydra.py`, `tools/gen_invasion.py`, `McuModelProvider.flatGun` pour l'icer et le grappin) mettent la crosse dans le poing, ce qui est au-dessus posé dessus. Un pistolet suit le bras ; un fusil, un canon ou la lance, que le jeu ferait pointer vers le sol, tourne dans la main (`GunHold.turn`, depuis `ItemInHandLayerMixin`) et les bras suivent (`GunHold.apply`) : porté en travers du corps, puis épaulé, l'autre main sous le canon ; la lance, elle, se tient d'une main. Pour un joueur, `EnergyWeaponItem` annonce chaque tir par `CastEventPayload` avec le nom de l'arme : le bras qui la tient se lève. Tout passe de l'autre côté pour un gaucher, joueur ou soldat (`GunHold.arm`, `Trooper.muzzle`, `ChannelFx.weapon`).

**Crâne Rouge** (`SkullRules`, pur et testé) : 220 PV, +60 % par joueur de plus, au plus 26 PV perdus par seconde et par joueur ; au-delà, un tiers du coup compte, jusqu'à 36. Salve, charge, marques au sol ; à mi-vie, renforts et rayon. Sans adversaire dix secondes, il retourne à son trône. L'émetteur retient ses vainqueurs.

**Alertes** : `Alerts.send|around(…, Alert)` affiche un bandeau avec un son ; `AlertBanner.listen` prévient qui veut (une voix de casque). `WorldEvent` est l'interface des événements ; le premier est l'invasion (§8 quater).

**Ceux d'un avant-poste** (`OutpostHero`, scène `rogers`) : `CaptainRogers` et `Barnes` défendent l'endroit, ne prennent aucun dégât des leurs, se replient au lieu de mourir. `Hosts.visit` les fait arriver hors de vue et les ramène trois jours après. Actes `wings`, `ghost` et leurs versions `_orders` pour HYDRA.

### Les camps

Module `phases/side`, scènes `sides`, `sides:betrayal`, `hydra:givers`, `hydra:story`, duo `sides`.

- `Side` (FREE, SHIELD, HYDRA), `Allegiance` (camp, confiance, date du dernier changement ; attachement synchronisé à tous, gardé à la mort), `SideRules` (purs et testés). `Sides.join` : de son propre choix, une fois par jour ; `Sides.place` : un opérateur, sans suite.
- **Une seule question pour tout le mod** : `Sides.areComrades(soldat, joueur)` et `Sides.shoots(camp, joueur)`. Cibles, rayons, tourelles, armures de garde et animaux y passent par `Combat.canHit` et `isAlliedTo`. Un soldat sous contrôle mental n'est le camarade de personne. Entre joueurs, le camp n'autorise rien : c'est au serveur (`canHarmPlayer`) et aux équipes du jeu de le dire.
- `Reprisals` : trois coups en dix secondes, ou une mort, et les siens se retournent contre lui trois minutes. `Vows` : entrer et sortir se dit deux fois en dix secondes. `Duels` : 60 points et un de confiance, une fois par jour et par adversaire, jamais en créatif ; dit une fois, avec le nom du battu.
- `Squads` : quatre soldats de l'ancien camp, une à trois minutes après une trahison, à ciel ouvert, loin du point de départ, des lits et des événements. Ils n'arrivent ni en créatif, ni en spectateur, ni en Paisible : ils attendent.
- HYDRA reçoit par `InsigniaItem`, `Baron` (Strucker, Zemo) et Crâne Rouge sur son trône ; ses missions sont l'acte `hydra_orders.json` (`side`), en pause comme ceux de Fury dès que l'on n'est plus du bon camp.

### Les contrats

Module `phases/contract`, scènes `contracts:*` et `journal:contracts`, duos `contracts`, `rivals`, `restart`. `contracts:world` se joue dans un vrai monde, toujours le même.

- **Un fichier par contrat** : `data/<ns>/mcu/contract/<nom>.json` (registre synchronisé) : `side`, `giver`, `kind`, `rank`, `where` (`wild` ou une structure), `met` (qui, combien, `each` de plus par joueur, `wave`), `experience`, `rewards`. Textes : `ContractTexts`. Un contrat dont l'espèce ou le lieu n'existe pas n'est pas proposé.
- `Contracts` : offres du jour (les mêmes à chaque fois qu'on les demande), acceptation, invitations. `Job` : un contrat en cours, enregistré avec le monde (`JobState`). Ses gens sont sur une liste (`Roster`) ; qui n'y est plus s'en va de lui-même (`Crew`), même réveillé plus tard.
- `Errand` : ce qu'il y a à faire. `TargetErrand`, `RetrieveErrand`, `DefenceErrand` en pleine nature ; `SabotageErrand`, `ExtractionErrand` dans une base (`BaseErrand`). Règles pures et testées à part : `Haul`, `Hold`, `Waves`, `Captivity`, `ContractRules`, `SquadRules`.
- **Personne n'apparaît sous les yeux de quelqu'un** : `Sites.unseen` et `Sites.hidden`. `Sites.wild` demande au générateur ce que sera le terrain sans le créer ; `Sites.ground` choisit le vrai sol une fois sur place : sec, assez plat, à ciel ouvert si possible, ni sur l'eau ni dans un arbre.
- **La caisse** est la même entité du début à la fin. Si son porteur part très loin d'un coup, la terre où elle était peut disparaître avant qu'elle ait suivi : `RetrieveErrand.recall` la fait recharger. Sans cela, elle restait perdue tout en étant sur son dos, et ne pouvait plus être livrée. Si son porteur quitte le jeu, elle tombe là où il était : `Crate` ne disparaît avec quelqu'un que si on la lui a remise au rendez-vous.
- **Les bases** : `Bases.find` prend d'abord celles que l'on connaît, puis la plus proche dans 6 régions (1 300 blocs environ), avec la recherche du jeu, sur le fil du serveur. Mesuré par `contracts:world` en trois parties, 132 recherches depuis onze endroits : 7 ms le plus souvent, moins de 30 neuf fois sur dix, 10 à 39 quand il n'y en a pas. Cinq ont dépassé 50 ms, surtout au début d'une partie, le temps que Java compile ; la pire, la toute première, 198 ms. Rien n'est donc étalé sur plusieurs ticks.
- **Disputés** (`Job.dispute`) : dès qu'un rival est sur place, une seule fois ; les deux camps sont alors prévenus.

## 8 quater. L'invasion de New York

Module `phases/invasion`, scène `invasion` (`MCU_PART=waves` : du premier clic à la fermeture ; `save` : sauvegarde en pleine vague, départ de tous, invasion spontanée ; `views` : le trou sous tous les angles ; `cast` : portraits).

**Le trou** (`SkyHole`, pur et testé ; `SkyHoleView`, shader `sky_hole`)
- Un attachement du monde, synchronisé à tous : la machine, la hauteur, la phase et depuis quand. Client et serveur en déduisent la même taille. Ce n'est pas une entité : on le voit au-delà des chunks chargés.
- Trois dessins : l'ouverture (l'espace en vraie perspective derrière elle, vaisseaux compris ; dans la passe du terrain, avec sa profondeur, donc ce qui est derrière est caché), l'orage (volume parcouru par rayon) et le rayon, à la fin de l'image. La hauteur évite les nuages du jeu.

**Le déroulement** (`InvasionRules`, purs et testés ; `Invasion`, `InvasionState` enregistré avec le monde ; `Invasions` pour les autres modules)
- Alerte 8 s, rayon, ouverture, quatre vagues (la dernière avec un Léviathan), puis des renforts jusqu'à la fermeture. Au plus 14 envahisseurs, 6 de plus par joueur, 32 en tout ; moins si le serveur peine.
- `InvasionState.alive` est la liste de ceux qui en font partie. Un envahisseur qui n'y est plus disparaît de lui-même (`Invader.rollCall`), où qu'il se réveille : rien ne reste, même dans un chunk déchargé.
- Fin : le sceptre de Loki avec sa pierre, dès que la dernière vague est passée ; les autres s'effondrent au crédit de qui l'a fermé et `Stories.used("mcu:portal_device")` compte pour tous à 96 blocs. Sans gagnant : personne à 160 blocs pendant deux minutes de jeu, difficulté Paisible, machine disparue.
- Spontanées : seulement près de qui a fini l'acte `mcu:loki`, entre 104 et 128 blocs de ce joueur, loin des autres et du point d'apparition. Règles de jeu `mcu:spontaneous_invasions` (oui) et `mcu:event_damage` (non : aucun bloc cassé).

**La machine** (`PortalDeviceBlock`) : le Tesseract n'est que l'état du bloc, il ne peut ni se perdre ni se dédoubler. `lent` : celui de l'histoire, qui n'est à personne ; `fallen` : une machine tombée du ciel, qui repart avec le trou. En marche, elle ne se casse ni ne se pousse.

**Les Chitauris** (`Chitauri`, `Chariot`, `Leviathan` ; `tools/gen_invasion.py`) : `Flight` fait tourner ce qui vole sans jamais s'arrêter, au-dessus des toits. Le corps du Léviathan suit le chemin de sa tête (`Flight.Trail`, le même calcul des deux côtés) ; `LeviathanPart` permet de le frapper partout, un seul coup par tick.

### Acte 2 : Loki

Scène `loki` (les trois missions, puis relecture ; `MCU_PART=boss|walk|gear|world`), à deux : `tools/duo/run.sh loki`. Textes : `LokiTexts`. Dagues et butins : `tools/gen_loki.py` ; son corps : `tools/loki_body.py` (casque : `gen_suit_models.py`).

**Missions** (`act/loki.json`) : `pegasus`, `tower`, `invasion`. La première s'ouvre avec `mcu:hydra/fortress`, y compris pour une partie finie en 1.5. Buts propres : `use mcu:freed_agent` (un agent ramené à lui, partagé à 48 blocs), `use mcu:pegasus` (journal lu), `use mcu:portal_device` (portail fermé).
Personne ne reste coincé :
- les agents de Pegasus reviennent au bout d'une minute pour qui n'en a pas libéré assez (`Stories.needs`) ;
- Loki se présente à quiconque ne l'a pas vaincu, même si un ami l'a fait ; casque et dagues viennent de la mission, pas du cadavre ;
- la console de la terrasse relance l'invasion pour qui a vaincu Loki et n'en a pas fini, et repose la machine si elle manque. Une fois l'acte fini, si quelqu'un a emporté la machine, elle en repose une, une seule fois par joueur : la recette demande du métal chitauri, la première machine vient donc toujours d'ici ;
- `Stories.lend` : Fury rend un sceptre entier à qui doit fermer le portail et n'en a plus, une fois par jour de jeu.

**Lieux** : `Post.PEGASUS` et `Post.GLASS_TOWER`, même bloc émetteur que les bases ; il y sert de journal (`LogPayload`, `LogScreen`) et de console. `isHostile` : tenu par quelqu'un ; `isHydra` : sa machine est une radio. L'ensemble `loki_places` s'écarte de tous les autres, jamais l'inverse : déplacer les lieux de l'acte 1 fausserait les journaux existants. La tour fait 48 blocs jusqu'à la terrasse ; la dernière volée d'escalier fait partie du combat, car Loki peut y projeter quelqu'un. `headroom` (`RuinStructure`) demande 110 blocs libres sous la limite du monde. Rien au-dessus de la machine : le ciel doit rester ouvert.

**Agents envoûtés** (`Thrall`) : aucun coup ne les tue ; à terre, ils reprennent leurs esprits et deviennent des `ShieldAgent` qui s'en vont après une minute.

**Boss** : `StoryBoss` porte ce que Crâne Rouge et Loki ont en commun (barre, combattants, dégâts plafonnés, charge, deux phases, abandon). **Loki** (`LokiRules`, pur et testé) : 240 PV, +60 % par joueur de plus. Éventail de trois dagues, charge au sceptre, et la séparation : deux doubles, quatre après la mi-vie, un de plus par joueur, six au plus. Un double (`LokiDouble`, jamais enregistré, sans dégâts) imite chaque pose et part au premier coup ; le vrai répond alors par ses dagues, annoncées. Frapper le vrai dissipe tout et le laisse sans défense deux secondes. Indices : un double est un reflet, donc sceptre à gauche et pas d'ombre. L'ombre dépend d'une option graphique, pas la main. Après la mi-vie, il lève le sceptre (près de deux secondes et demie) : qui reste en vue est affaibli, ralenti et attiré ; un pilier suffit.

**Illusion** (`story/item/Illusion`) : un `Mannequin` marqué, copie sans valeur, retiré au premier coup, après neuf secondes, à l'arrêt du serveur ou au rechargement de son chunk.

### Acte 3 : Ultron

Corps : `tools/ultron_bodies.py`, mêmes boîtes et mêmes peintres que les armures, aperçu dans `build/ultron.png` ; `UltronBody` les met aussi sur le corps fabriqué et sur le joueur qui l'habite. Scène `ultron` (l'usine et la ville d'un bout à l'autre, puis relecture ; `MCU_PART=look|kinds|walk|event|boss|world`), à deux : `tools/duo/run.sh ultron`. Textes : `UltronTexts`. Dessins et butins : `tools/gen_ultron.py`. Code : `phases/ultron`.

**Missions** (`act/ultron.json`) : `wakanda`, `factory`, `sokovia`. La première ne connaît que la structure `mcu:wakanda` et l'acte `use mcu:tchalla` ; une structure absente n'arrête pas le journal (`Stories.seek`). Buts propres : `use mcu:drone_assembler` (chaîne arrêtée), `use mcu:sokovia_core` (dernière vague tenue).
Personne ne reste coincé :
- le noyau répond à quiconque n'a pas fini la mission `sokovia`, même si un ami a gagné ; ni lui ni l'assembleur ne se cassent ou ne se poussent (seule une commande peut les retirer, rien ne les repose alors) ;
- qui a déjà tenu la ville reprend à la dernière vague (`UprisingRules.first`) ;
- Ultron perdu en route (chunk déchargé, chute) redescend tant que l'événement dure ;
- le noyau d'Ultron vient de la mission, pas du cadavre.

**L'événement** (`UprisingRules`, purs et testés ; `Uprising`, `UprisingState` enregistré avec le monde ; `Rising`, ce que voient les clients) : alerte 9 s, secousse 6 s, trois vagues, Ultron, retour au calme. La ville ne s'élève que dans la vue : caméra (`RisingCameraMixin`), poussière, gravats et voile à l'horizon (`RisingView`). Aucun bloc ne change, sauf la lumière du noyau. Un drone absent de la liste de l'événement disparaît de lui-même. Un seul événement à la fois avec l'invasion chitaurie, vérifié du côté du soulèvement seulement. Version spontanée, sans Ultron et sans bloc posé, près de qui a fini l'acte ; règle `mcu:spontaneous_invasions`.

**Lieux** : `Post.DRONE_FACTORY` et `Post.SOKOVIA`, ensemble `ultron_places`, à l'écart de tous les précédents. `around` (`RuinStructure`) pose huit maisons à 26 blocs de l'église, chacune à sa hauteur.

**Drones** (`UltronDrone`, étiquette `#mcu:ultron_drones`) : rien à voir avec les corps amis de la Phase 2 (`phase2/synth`). **Ultron** (`UltronRules`, purs et testés) : 280 PV, +60 % par joueur de plus ; rayon balayé à sauter, gravats annoncés au sol, bond, appel. À la mi-vie son corps reste vide 17 s ; il revient avec 36 % de sa vie si le drone hôte est abattu, 60 % sinon.

### Acte 4 : la Dimension Noire

Paquet `phases/dormammu`, rendu `render/dormammu`, textes `DormammuTexts`, dessins `tools/gen_dormammu.py` et `tools/dormammu_bodies.py` (aperçus `build/dormammu_art.png` et `build/dormammu.png`). Scène `dormammu` (`MCU_PART=look|breach|kaecilius|story|loop|strays|bodies|spirit|reload|rewards` ; `bodies` joue dans un monde extrême), à deux : `tools/duo/run.sh dormammu`.

**Missions** (`act/darkness.json`) : `heimdall`, `bridge`, `hela` (moitié Asgard : étiquettes `#mcu:fenris` et `#mcu:hela`, actes `use mcu:heimdall` et `use mcu:ragnarok`), puis `sanctum`, `kaecilius`, `dormammu`. Toutes les 40 ticks, le Sanctum rouvre ce qui manque à la mission en cours (brèche, faille du miroir, faille noire) : une faille refermée ne bloque jamais l'histoire.

**La brèche** (`BreachRules`, purs et testés ; `Breach`, `BreachState` enregistré ; `BreachView`, ce que voient les clients) : alerte 10 s, trois ancres de 24 points gardées par des zélotes, fermeture. Refusée en paisible, hors de l'Overworld, ou pendant une invasion ou un soulèvement. Les veines (`BreachFx`) sont un arbre calculé par le client sur les faces exposées ; aucun bloc n'est posé, déplacé ni cassé.

**La boucle** (`LoopRules`, purs et testés ; `TimeLoop`) : tout découle d'une graine, les deux côtés calculent la même suite de coups.
- En faire partie, c'est être là : aucune liste enregistrée. Partir par n'importe quel moyen suffit à en sortir.
- `ALLOW_DEATH` est écouté dans une phase d'avant les autres (`mcu:before_all`) : ni totem, ni corps synthétique, ni sort n'est consommé. La chute compte dès `DarkPlan.LOST`.
- Rien n'est jamais restauré depuis une copie d'inventaire : position, santé et jauges seulement.
- `mcu:dark_power` ignore l'armure, donc n'use pas les pièces portées.
- La lassitude monte à chaque boucle : `LoopRules.most()` borne leur nombre, même pour qui ne fait que mourir.
- Tout ce qui tient au lieu (éclat, provenance, pesanteur) est retiré quand le joueur apparaît dans un autre monde : peu importe par où il est sorti.
- L'éclat de l'Œil est une pièce jointe non enregistrée, jamais un objet : la Pierre du Temps reste unique.

**Livre** (`BookItem`, `BookRules`, `BookPowers`) : lu jusqu'au bout, il est appris pour de bon (pièce jointe `mcu:cagliostro_learnt`, enregistrée, gardée après la mort, envoyée au joueur) et n'est pas consommé. `BookPowers.hasLearnt(player)` est le seul test, valable des deux côtés. Les deux pouvoirs sont des capacités ordinaires, ouvertes par ce test et par le niveau 10 ou 12 ; ils se posent sur une touche depuis l'écran des compétences.

**Corps manquants** : Kaecilius emprunte celui d'un zélote adepte (`DormammuView`) et Dormammu n'est pas dessiné. `LoopFx.presence` est l'endroit prévu : il reçoit la vue de la boucle, le coup en cours et le milieu où se tenir.

### Acte 5 : les Outriders

Paquet `phases/outriders`, rendu `render/outriders`, textes `OutriderTexts`, dessins `tools/gen_outriders.py` et `tools/outrider_bodies.py` (aperçu `build/outriders.png`). Scène `outriders` (`MCU_PART=look|event|lieutenants|rewards|amplifier|crowd`, ou rien : le monde fermé en plein assaut), à deux : `tools/duo/run.sh outriders`. Commande `/mcu outriders start [vague]|last|raid|stop`.

**L'assaut** (`OutriderRules`, purs et testés ; `Assault`, `AssaultState` enregistré ; `Dusk`, le ciel que voient les clients) : `TChallasCall` le lance. L'événement tient ses propres comptes du dôme et du générateur : le vrai dôme n'en montre que le reflet (`EnergyDomes.refill`) et ne tombe jamais. `Assault.restore` rend la réserve, les gardes et ferme la section, une seule fois, quelle que soit la fin. L'horloge attend quand personne ne participe (un spectateur ne compte pas) et tout s'arrête après deux minutes.
- `DomeGap` et `DomeGaps` : une section ouverte dans un dôme. Le shader la découpe, `EnergyDomes` y laisse passer, `DomeVeil` ne cache plus la cité tant qu'elle est ouverte.
- `Besieger` : une créature dont les coups sont comptés ailleurs ne vide pas la réserve en touchant le dôme.
- Les Outriders courent droit, sans recherche de chemin, hors du dôme. Celui qui n'avance plus saute de côté, puis meurt ; une vague ne dure jamais plus de deux minutes. Au plus 40, moins si le serveur peine.
- `RallyGoal` : les gardes se rassemblent derrière la porte, sortent se battre à découvert et reviennent. Le dôme ne les arrête pas, ni leurs tirs (`DomeGuard`) ; `Sortie` (pur et testé) les retient à 28 blocs du dôme, événement ou non. Sans personne à combattre, chacun marche droit vers son poste (`HomeGoal`) ; qui n'y est pas après 600 ticks y est ramené.

**Récompenses** : dues par `KeptWeapons`, une seule fois (`Stories.giveOnce`), à tous ceux qui ont tenu la cité, même morts au moment où elle est sauvée. L'amplificateur est gardé par `BaseDomeBlockEntity` et sort comme le réacteur.

### Acte 5 : Thanos

Paquet `phases/thanos`, rendu `render/thanos`, textes `ThanosTexts` (missions de tout l'acte comprises, `data/mcu/mcu/act/infinity.json`), dessins `tools/thanos_bodies.py` (lui et la lune, aperçu `build/thanos.png`) et `tools/gen_thanos.py` (armure à porter, lame, trou bleu, butin ; aperçu `build/thanos_items.png`). Scène `thanos` (`MCU_PART=look|poses|call|act|fight|snap|rewards`, ou rien : le monde fermé en plein combat), à deux : `tools/duo/run.sh 0.075 thanos`. Commande, sur Titan : `/mcu thanos start|stop`.

- `ThanosModule` : le sol de la place touché accroupi, en survie ; aucune pierre n'est demandée depuis la 1.16.0. Poser le pied sur Titan est noté pour l'histoire.
- `Thanos` est un `StoryBoss` à trois phases : `turns()`, `stage()` et `forgets()` y ont été ajoutés, les autres boss gardent leurs deux phases. `ThanosRules` (pur et testé) a tous les nombres, dont la couleur de la main avant chaque pouvoir. Hors de la place, il y est ramené.
- Ses pierres ne sont qu'un dessin : elles ne comptent pas dans `UniqueStones`, il n'en prend ni n'en laisse jamais.
- `HurledBlade`, `FallingMoon` et `SoulDouble` ne sont pas enregistrés ; `ThrownBlade` (la lame d'un joueur) l'est, comme toute `ReturningWeapon`.
- `ThanosRewards` : à tous ceux qui l'ont combattu et sont connectés, par `KeptWeapons`, seulement ce qui leur manque.

### Ceux de Morag et les Elfes noirs

Paquets `phases/phase3/morag` (`Korath`, `Sakaaran`, `MoragEntities`) et `phases/phase3/svartalfheim` (`Malekith`, `DarkElf`, `SvartalfEntities`), rendu `render/outworld`, textes `OutworldTexts`, dessins `tools/morag_bodies.py` et `tools/svartalf_bodies.py` (aperçus `build/morag.png`, `build/svartalf.png`). Scène `portraits:outworld` : des images à regarder.

- `Outworlder` : un `Trooper` qui n'est ni d'HYDRA ni du S.H.I.E.L.D. et ne connaît que les siens (`isKin`). Il marche, vise (`AIM`) et frappe (`STRIKE`, le coup porte à `STRIKE_SIGN`) quand on le lui dit ; il n'a ni cible ni butin, et n'apparaît nulle part de lui-même. Korath, lui, est un `StoryBoss`.
- `OutworldSoldier` : un soldat qui se bat, à la lame (`StrikeGoal`) ou au fusil (`rifle()` : bouche du canon, temps de visée, portée, dégâts). Le tir part de la bouche de l'arme dessinée : `Barrel` la donne, et `BarrelTest` la compare au modèle.
- Ce qui change à l'image est synchronisé : `Korath.draw` (lames en main, fusil dans le dos), `Malekith.setAether`, `DarkElf.arm` (fusil ou lame ; ces deux derniers sont enregistrés). Le casque d'un Sakaarien vient de son identifiant.
- **Pièces mobiles** : le fichier d'un corps a une liste `moving`, faite par `tools/moving_bodies.py` et lue par `SuitModelLoader.loadMoving` : un nom, la partie qui la porte, un point d'attache. Les armes en sont, il n'y a donc pas d'objet à donner. Un fusil pend de la racine : il tourne seul, et `Stance` (pur et testé) amène la main gauche sous le canon.

## 8 quinquies. L'énergie et le Wakanda

Scène `wakanda` (`MCU_PART=veil|threats|city|people|patience|ritual|world|far`), à deux : `tools/duo/run.sh wakanda`. Textes : `WakandaTexts`. Dessins et butins : `tools/gen_wakanda.py`.

**`core/energy`** ne sait pas qui s'en sert ; mode d'emploi dans son `package-info`. Règles pures et testées : `EnergyReserve` (réserve qui baisse, se vide, revient ; calculée depuis l'heure du jeu, rien à envoyer à chaque tick), `EnergySphere`, `EnergyFade`.
- `EnergyShields.raise(porteur, genre)` : bouclier devant soi ou bulle, synchronisé et dessiné sans une ligne côté client.
- `EnergyShot.fire` et `EnergyShotItem` : tirs. `story/EnergyBolt` en hérite et garde son identifiant.
- `EnergyDomes` : dômes d'un niveau, enregistrés et synchronisés. Projectiles et monstres venus du dehors sont arrêtés en début de tick, les rayons par `Combat.lookEnd`, les explosions par `ServerExplosionMixin`. Ce qui part du dedans sort. Une perle passe.

**Cacher la cité** : le client ne dessine pas ce qui est sous le dôme quand la caméra est dehors (`DomeVeil` : sections, entités, blocs-entités, particules ; `SodiumChunkRendererMixin` avec Sodium) et dessine une savane à la place (`DomeMirage`, maillage fait une fois, hors du fil principal). La surface est un shader (`energy_dome.fsh`). Du dehors elle ne montre que les ondes des contacts ; du dedans, tout le maillage.

**Et de loin, avec Voxy** : il dessine au-delà de la distance de vue ce qu'il a gardé du terrain sur le disque, cité comprise. Rien n'est changé dans ce qu'il garde, donc les mondes commencés sont corrigés d'eux-mêmes et l'on retrouve la cité dès que le dôme s'ouvre : seul ce qu'il **lit pour dessiner** est remplacé. `VoxyShapesMixin` et `VoxyModelsMixin` (dossier `mixin/horizons`) passent par `VoxyVeil.seen` chaque morceau lu ; il y pose `FarLand`, la savane de `Meadow` (la même que `DomeMirage`) ou, pour un dôme de base, la nappe de `DomeGround`, en cubes de 1 à 16 blocs comptés comme Voxy compte les siens (pur et testé). `FarVeil.follow` suit `DomeVeil` à chaque image : quand un dôme se met à cacher ou cesse, les morceaux qui le touchent sont redessinés, hors du fil principal, sans rien enregistrer. L'état vit dans le moteur de Voxy lui-même (`VoxyEngineMixin`), il part avec lui. À qui a Voxy, `DomeGrounds` envoie aussi, un par seconde et le plus proche d'abord, le sol des dômes lointains (`DomeGroundPayload.Far`). Une version de Voxy qui ne se reconnaît pas : une ligne dans le journal, et l'on voit de loin ce que Voxy sait, comme avant. Limite : au bord d'un dôme de base, de loin, un arbre à cheval est coupé.

**Cité** : `WakandaPlan` la décrit bloc par bloc, sans le jeu ; ses tests vérifient qu'on va partout à pied et qu'on revient de partout. `WakandaCity` la pose colonne par colonne, donc chaque chunk n'écrit que chez lui. `WakandaStructure` cherche un sol sec et régulier en savane et cède la place à toute structure de surface qui se trouve vraiment là, y compris celles d'autres mods : aucun lieu existant ne bouge. `WakandaCities` lève le dôme dès qu'un premier chunk de la cité se charge, et remplace les absents (cinq minutes ; les trois personnages nommés, aussitôt).

**Rancune** (`Grudges`) : frapper, couper le générateur, ou être vu en train de voler (herbe, minerai, coffres). Trois minutes, enregistrée, effacée par la mort. **Générateur** : accroupi pour le couper ; il repart seul en trois minutes. **Défi** (`Ritual`) : M'Baku, puis T'Challa après une victoire. Sans armure, coups des autres ignorés, coup fatal remplacé par l'abandon ; hors du cercle, déconnecté ou mort, on a perdu. Rien n'est enregistré, sauf les victoires et la date du prochain prix (`gameplay/wakanda_challenge`, trois jours de jeu). **Établi de Shuri** : composant `vibranium_weave`, trois fois par pièce, +8 % d'énergie cinétique gardée chaque fois.

**Dôme personnel** (`phases/wakanda/dome`, bloc `base_dome_generator`) : `BaseDomeRules` (purs et testés : rayon, écart entre dômes, droits, réserve par réacteur), `BaseDomeBlockEntity` (propriétaire, amis, rayon, réacteur), `BaseDomes` (position et propriétaire gardés avec le niveau, balayage chaque seconde : un dôme ne survit pas à son générateur), `BaseDomePayloads` (l'écran demande, le serveur revérifie tout), `BaseDomeScreen`. Dureté −1 comme celui de la cité ; `getDestroyProgress` et `PlayerBlockBreakEvents.BEFORE` ouvrent aux ayants droit. Le réacteur sort par `preRemoveSideEffects`, le bloc par sa table de butin : jamais les deux. Couper, rallumer ou changer de réacteur ne remplit rien. Redstone : seul un **changement** de signal allume ou éteint (`hear`, au plus une fois par seconde, car rallumer relève le terrain) ; entre deux, l'écran décide. À activer dans l'écran (`Act.REDSTONE`, non par défaut) : on traverse un dôme à pied, donc un inconnu pourrait sinon l'éteindre avec une torche. Le roi donne le premier (`Stories.giveOnce`, une victoire enregistrée suffit). Premier arrivé, premier servi : 30 blocs entre deux dômes ; une cité découverte trop près éteint le dôme de la base.

**Voir à travers** (`EnergyDome.whole()`) : rien n'est inventé, on ne dessine pas ce qui est dans la sphère, et seul le sol est ajouté. `GroundSurvey` regarde l'anneau juste dehors (blocs de l'étiquette `mcu:natural_ground`, eau, neige), `GroundSheet` tend une nappe entre ces bords (pur et testé), `DomeGround` la garde ; `DomeGrounds` l'enregistre avec le niveau et l'envoie à qui s'approche, donc tous voient la même. Elle n'est refaite que si on rallume le dôme ou change son rayon. Côté client, `ClearedLand` compose le vrai monde et la nappe, `DomeClearing` en refait les sections touchées hors du fil principal, avec la lumière du jeu et les pipelines du terrain ; un arbre du bord reste entier ou disparaît entier. `SectionOcclusionGraphMixin` et `SodiumOcclusionCullerMixin` laissent la vue traverser les sections pleines. Limites : une grotte ouverte sous la base, une lampe près du bord qui éclaire le sol dehors, un mod de lointain autre que Voxy. Scène `basedome` (`MCU_PART` : un ou plusieurs lieux parmi plains, forest, snow, desert, shore, slope, badlands, jungle, sea, nether, end ; ou `inside`, `many`, `use`), à deux : `tools/duo/run.sh basedome`.

## 9. Scènes de test en jeu

`MCU_SHOWCASE=<scène> ./gradlew runClientGameTest` joue les capacités par leurs touches et écrit `[check] ok/FAIL` dans le journal :
`heroes` (Phase 1), `controls` (voler et lancer par les vrais gestes, touches des anciennes sauvegardes ; `MCU_PART` : `flight`, `shield`, `hammer` ou `keys`), `hammerspin` (Mjolnir tourné, `MCU_PART`), `firstperson` (ses propres armes à la première personne, `MCU_PART`), `thorflight` (vol de Thor ; `MCU_PART` : `rules` ou un seul de ses morceaux, `endurance`, `endings`, `powers`, `thrown` ; `look`, avec une cape de skin et le costume d'Asgard ; `both`, marteau tourné en vol ; ou `films` avec `MCU_GIF=1`, `MCU_FILM` : `decollage`, `croisiere` ou `plongee`), `mystic`, `mirror` (personne ne vit dans la Dimension Miroir : tour copiée, nuit, œufs, Prison, anciens mondes), `spells`, `skills` (`MCU_PART=map` : la carte des compétences), `sounds` (avec `ALSOFT_DRIVERS=null`, une carte son muette ; `Silence` note dans toute scène les sons du mod qui auraient été joués), `branches` (expérience, choix d'une branche, puis `MCU_PART` : `hulk`, `soldier`, `agent`, `thor`, `mystic`, `panther_king`, `panther_hunter`, `spider_acrobat`, `spider_weaver`, `ant_colossus`, `ant_tiny`, `boss_attack` (ce que Crâne Rouge perd face au chasseur et à l'acrobate), `last_films` (films, `MCU_FILM` en choisit un, `voie` pour l'image d'une voie ; à deux : `tools/duo/run.sh 0.075 branches`), `iron` ou `iron_legion` (et ses parties, §7) ; avec `MCU_GIF=1`, `iron` et `legion_films` tournent leurs films, `MCU_FILM` en choisit un ; de même `station`, `suitup`, `autonomous` et `guard` avec `MCU_PART=films` (là, `MCU_FILM` vaut `whole`, `apart` ou `steps` pour `station`, et `vol`, `stationnaire`, `combat`, `vide` ou `mark42` pour `autonomous`), puis `tools/work/gifs.sh` en fait des GIF) et `gear2` (Phase 2), `carriers` et `stations` (Mark IV à X, valise, pod, station ; `carriers` avec `MCU_PART` : `case`, la valise de la Mark V quoi qu'il arrive en route, pièces comptées à chaque tick, ou `save`, le jeu quitté à mi-chemin), `mark7` (le pod de la Mark VII ; `MCU_PART` : `rules`, au sol, en chute et partout où l'on peut être, `mishaps`, tout ce qui peut arriver en route, `save`, ou `films` avec `MCU_GIF=1`, `MCU_FILM` : `chute`, `sol`, `depart`, `premiere` ou `premiere_sol` ; à deux : `tools/duo/run.sh 0.075 mark7`), `suitup` (armures qui s'ouvrent sur le corps, `MCU_PART` : `checks` ou `films`, `MCU_FILM` pour n'en tourner que certains), `parts` (Mark 42 en parties), `legion` (Mark VIII à X), `autonomous` (armures qui agissent seules, `MCU_PART`), `guard` (ordres et protégés, `MCU_PART`), `hulkbuster`, `portal`, `distant`, `places` et `nether` (portails), `worldgen`, `lineup`, `mark3`, `shield`, `stones`, `synth`, `astral`, `vormir`, `svartalf` (`MCU_PART`) et `gauntlet` (pierres, Vision, Vormir, Gant), `ship` (Benatar), `space` (passage Terre et espace, monde plat), `planets` (`MCU_PART`), `story` et `hydra` (histoire, soldats et Crâne Rouge, `MCU_PART`), `loki` (acte 2, `MCU_PART`), `invasion` (`MCU_PART`), `ultron` (acte 3, `MCU_PART`), `wakanda` (`MCU_PART`), `hela` et `dormammu` (acte 4, `MCU_PART`), `outriders` (acte 5, `MCU_PART`), `titan` (à pied, pesanteur, épave), `vacuum` (hors du vaisseau, astéroïdes, oxygène) et `voyage` (le même dans un vrai monde).
`MCU_GRAPHICS=vulkan` en plus joue la scène avec Vulkan au lieu du choix par défaut du jeu.
`MCU_EXTRA_MODS=<chemins de .jar séparés par ; sous Windows, par : ailleurs>` joue la scène avec d'autres mods. La scène `pack` vérifie alors l'essentiel : un portail vraiment dessiné, une plante qui pousse dans le miroir.

**Autres mods et portails** : `SodiumBridge` prête la place du rendu principal à la vue ; `VoxyBridge` met Voxy de côté pendant ce temps (sinon il lance un second moteur et le monde ne se ferme plus) ; `WorldView.tellOtherMods` prépare le contexte d'extraction de Fabric, que d'autres mods lisent. Une vue qui échoue est retentée quatre fois par monde avant l'image peinte. Les chunks copiés dans le miroir passent par `recalcBlockCounts` (compteurs de Lithium).
Les clients de test sont muets (`Silence`).
`tools/work/remote.sh <scènes ou groupe>` joue ces scènes sur GitHub (`.github/workflows/scenes.yml`, liste dans `tools/scenes/list.txt`, verdict dans `tools/scenes/scenes.py`). `changes.yml` joue à chaque poussée celles que concernent les fichiers changés (`tools/scenes/paths.txt`), `night.yml` les joue toutes la nuit et le dit dans un ticket.

`tools/duo/run.sh [délai en secondes] [portals|fight|heroes|snap|ship|space|void|story|invasion|loki|astral|ultron|wakanda|basedome|hela|dormammu|outriders|thanos|malekith|station|guard|legion|rivals|sides|contracts|restart]` joue `DuoScenes` (portails, ou pouvoirs de l'un contre l'autre) : un serveur dédié et deux clients dans trois processus, Steve passant par un relais
qui retarde sa connexion. Le serveur n'écoute que sur cette machine ; journaux et captures vont dans `build/run/duo`.
