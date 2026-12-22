# Brief Technique — Mod Minecraft Fabric privé : « MCU Chronological Mod »

## 1. Objectif du projet
Concevoir et développer un **mod Minecraft privé** sous **Fabric** reprenant l'univers du **MCU** (personnages, armures/mécas, pouvoirs, magie, artefacts, structures, dimensions et mécaniques).
- **Usage strictement privé** : possibilité d'utiliser des noms canoniques, références directes et visuels/modèles très proches des œuvres (à garder hors diffusion publique pour éviter tout problème de droits).
- **Versioning narratif** : chaque version majeure du mod correspond à une **Phase du MCU** (`v1.x` = Phase 1, `v2.x` = Phase 2, etc.).
- **Progression chronologique** : les pouvoirs, armures/mécas, sorts, PNJ/boss, blocs et éléments sont ajoutés et équilibrés dans l'ordre de sortie/chronologie du MCU, avec une architecture modulaire permettant d'empiler les phases sans casser les sauvegardes.

## 2. Stack, outils & contraintes techniques
- **Loader** : Fabric (Java récent requis par la cible).
- **Version cible** : Minecraft **26.3** *(vérification obligatoire en amont : confirmer la compatibilité Fabric Loader, Fabric API, Yarn/Mojang mappings, schémas de datapacks/registres et conventions de `gradle.properties` / `fabric.mod.json` avant d'écrire du code).*
- **Modélisation, animations & rendu** :
  - **Blockbench** pour modèles entités/armures/items (`geo`/`JSON`/animations selon pipeline retenu).
  - Outils complémentaires autorisés : éditeurs de textures pixel/HD, shaders/post-effets côté client (bloom/émissif), outils de génération de structures (NBT/Structure blocks), scripts d'automatisation de registries/langues.
  - **Portails non-euclidiens (style *Immersive Portals*)** : prévoir dès la conception de l'architecture un pont/compatibilité ou une couche de rendu dédiée (stencil/framebuffer/récursion limitée) pour afficher la destination en direct à travers l'ouverture — avec **fallback propre** (portail stylisé/distorsion + particule) si la 26.3, les shaders ou le GPU ne supportent pas la passe multi-rendu.
- **Séparation stricte Client / Serveur** : toute logique de gameplay, cooldowns, états de pouvoir, dégâts, inventaires d'armure et synchronisation réseau doit vivre côté serveur (ou commun), avec rendu/animations/particules/sons/éclairage côté client.

## 3. Architecture recommandée du mod
Organiser le dépôt en modules clairs pour supporter l'ajout incrémental des phases :

- `core/` : registries communes, moteur unifié d'abilities (`core/abilities/`), système **Mécas & Suites** (modularité, HUD, propulsion, verrouillage, cycle d'enfilage), utilitaires réseau (packets).
- `phases/phase1/` (puis `phase2/`, `phase3/`, etc.) : enregistrement isolé des items, blocs, entités, dimensions, recettes, loot tables, structures et advancements propres à la phase.
- `client/` : renderers, layers joueur (ex. **réacteur Arc visible sur la poitrine**), animations Blockbench (armures + **station d'enfilage**), textures émissives & éclairage dynamique, rendu de portails non-euclidiens, HUD, effets visuels/particules, raccourcis clavier.
- `datagen/` : génération automatique des `models`, `blockstates`, `tags`, `advancements`, `recipes` et fichiers `lang` (`fr_fr` / `en_us`).

## 4. Direction artistique, animations & éclairage (Exigence qualité)
Le rendu doit être **propre, lisible et professionnel** (pas de modèles statiques ou plats) :
- **Réacteur Arc persistant sur le torse (Iron Man)** : un joueur ayant choisi la voie Iron Man doit avoir **visuellement le Réacteur Arc incrusté/visible sur la poitrine** via un `FeatureRenderer` / layer joueur dédié (fonctionnel en vue 3e personne et visible par les autres joueurs, avec adaptation automatique lorsqu'il porte ou non une armure Mark).
- **Textures émissives & glow** : utiliser des calques émissifs (rendu fullbright sélectif) pour le réacteur Arc, les yeux des casques, les paumes/bottes des répulseurs, le Tesseract, les runes/mandalas magiques, les voyants de la station d'armure et les anneaux de portails.
- **Éclairage dynamique léger** : prévoir un système côté client (ou intégration compatible shaders/mods de dynamic lighting) pour que les répulseurs chargés, un sort actif, un portail ouvert ou le réacteur en surtension éclairent réellement l'environnement immédiat sans faire chuter les FPS.
- **Animations soignées** :
  - **Séquence d'enfilage/retrait animée** : sur la station d'armure (bras mécaniques / assemblage pièce par pièce : bottes → jambières → plastron → casque, sons hydrauliques, étincelles, verrouillage de la visière).
  - Transitions fluides (déploiement/retrait de casque et plaques d'armure, posture de vol/stabilisation, recul des répulseurs, lancer/rappel de projectile).
  - Boucles d'idle discrètes (pulsation lumineuse du réacteur Arc proportionnelle à `ARC_ENERGY`, rotation des anneaux de portail, scintillement des runes).
  - Synchronisation propre entre l'état serveur (charge, surchauffe, séquence d'enfilage, canalisation) et le rendu client.

## 5. Socle technique `core/` : unifier Mécas, Pouvoirs et Magie
Ne **pas** créer un moteur de sorts isolé en Phase 2 : implémenter dès la `v1.0` un **moteur d'abilities commun** dans `core/abilities/` où armures/mécas, pouvoirs organiques et magie sont des *sources* ou *profils* différents.

### 5.1 Modèle de données partagé (`core/abilities/`)
- **`AbilityId`** : identifiant unique (ex. `mcu:repulsor_shot`, `mcu:shield_throw_basic`, `mcu:p2_mandala_shield`, `mcu:p2_sling_portal`, `mcu:p2_mirror_dimension`).
- **`ResourcePool` (multi-réservoirs)** : plusieurs jauges indépendantes attachées au joueur / à l'entité :
  - `ARC_ENERGY` (armures / répulseurs, actif dès `v1.x`)
  - `MYSTIC_MANA` (magie / reliques, enregistré dès `v1.0` mais désactivé/masqué tant que la Phase 2 n'est pas active ou débloquée)
  - `STAMINA` / `OVERHEAT` (surchauffe, contrecoup, effort physique)
- **`AbilityContext`** : lanceur, cible, origine (armure, item, relique, état), niveau/tier, modificateurs actifs.
- **`CastPipeline` (étapes standardisées)** :
  1. Vérification des prérequis (équipement, condition de digne, état).
  2. Consommation / réservation de ressource + vérification du cooldown.
  3. Exécution côté serveur (effets, projectiles, zones, états).
  4. Émission d'un événement visuel/sonore synchronisé vers le client (particules, animations Blockbench, émissifs, HUD).

### 5.2 Hooks réutilisables posés dès la `v1.x`
- **`BarrierComponent`** : boucliers directionnels ou sphériques (bouclier/garde en `v1` → boucliers runiques/mandalas en `v2`).
- **`ProjectionZone`** : zones temporaires ou ancres (champs de confinement en `v1/v2` → zones de réalité et **Dimension Miroir** en `v2+`).
- **`TrajectorySolver`** : ricochets, rappels, rayons et **portails courts** (bouclier/Mjolnir en `v1` → portails/déviation mystique en `v2`).
- **`InputRouter`** : slots d'action génériques (`Primary`, `Secondary`, `Utility`, `Ultimate`) découplés de l'item tenu, pour garder un HUD et des raccourcis cohérents entre phases.

### 5.3 Extensions activées en `v2.x` (Magie, Portails & Dimension Miroir)
- **`MysticChannel` / incantation** : temps de canalisation, interruption sur dégâts, gestuelles ou combos de slots.
- **Combinaisons & synergies** : règles déclaratives (`AbilityCombo`) permettant de coupler un artefact/relais avec un sort ou d'amplifier une zone.
- **Système de Portails (`SlingPortal`) — rendu type *Immersive Portals*** :
  - Entité/lien de portail double-face **transparent sur la destination** (vue directe de l'autre côté, sans écran de chargement ni fondu), encadré par un anneau d'étincelles animé et émissif style films.
  - Découpler le **contrat logique de portail** (pairage A↔B, matrice de transformation, chargement de chunk cible, franchissement sans latence, conservation du momentum et des projectiles) du **backend de rendu** (intégration/inspiration *Immersive Portals* ou pipeline stencil/récursion maison, avec limite de profondeur pour éviter l'infini et fallback propre).
  - Nettoyage propre à l'expiration, à la fermeture manuelle ou au déchargement de chunk.
- **Dimension Miroir (`MirrorDimension`)** :
  - Dimension dédiée / miroir de la zone d'origine où les dégâts et destructions n'affectent pas le monde réel (ou restent isolés selon les règles du serveur).
  - Transition visuelle/audio marquée à l'entrée/sortie (distorsion, teinte froide/fractale, particules de verre/espace).
  - Gestion stricte de l'ancre de retour (coordonnées/dimension d'origine sauvegardées côté serveur) et sortie de secours sécurisée en cas de déconnexion ou d'expiration du sort.

### 5.4 Consigne d'implémentation impérative
> Implémenter `core/abilities/` et les hooks `BarrierComponent` / `ProjectionZone` / `TrajectorySolver` dès le squelette `v1.0` avec un `ResourcePool` extensible (`ARC_ENERGY` actif, `MYSTIC_MANA` enregistré mais désactivé/masqué par défaut). Interdire les effets codés en dur dans les classes d'items ou d'armures : tout doit passer par le pipeline commun afin que la `v2.0` ajoute la magie, les portails non-euclidiens et la Dimension Miroir par extension, sans migration destructrice de sauvegarde.

## 6. Roadmap par versions majeures (Phases MCU)
Chaque version majeure doit inclure : **1 socle gameplay**, **des items/armures signature**, **au moins 1 mécanique unique**, **des structures/ressources**, et **une boucle de progression**.

- **v1.x — Phase 1 (Fondations & Héros originels)**
  - Ressources/artefacts : Vibranium, Tesseract, Réacteur Arc (visuel sur la poitrine pour les joueurs Iron Man), **Station d'enfilage d'armure (Gantry)**, armures Mark (ex. Mark III / VII), Bouclier (physique de ricochet/absorption), Mjolnir (condition de digne / rappel / foudre), Gamma/Sérum.
  - Mécaniques clés : **enfilage/retrait animé sur station** (pas d'équipement direct en inventaire tant que l'armure n'est pas autonome), vol assisté + tir répulseur, garde/parade directionnelle, lancer/rappel de projectile avec trajectoire, animations & éclairage émissif sur les éléments clés.
- **v2.x — Phase 2 (Expansion, Magie, Portails & Menaces)**
  - Magie & arts mystiques : arrivée du système de **magie** (`MYSTIC_MANA`, incantations/gestuelles, sorts offensifs et défensifs, boucliers runiques/mandalas, reliques), **portails non-euclidiens (« see-through » type *Immersive Portals*)** et **Dimension Miroir**.
  - Suites/équipements : évolutions armures (transition vers des armures autonomes pouvant s'enfiler en entrant dedans ou se désassembler/réassembler), gadgets/armes spécialisées, Pierres d'Infinité (premières apparitions / confinement).
  - Mécaniques clés : furtivité/infiltration, gestion de surcharge énergétique, franchissement de portails en direct avec conservation du momentum, isolation en Dimension Miroir, **lancement et combinaison de sorts**.
- **v3.x — Phase 3 (Conflit cosmique & Civil War)**
  - Éléments : nanotech/armures modulaires, Wakanda tech, Stormbreaker, Gant de l'Infini (cadre de puissance/contrecoup), extension avancée de la magie.
  - Mécaniques clés : changement de mode à la volée, téléportation/portails longue distance, effets de zone à grande échelle.
- **v4.x+ — Phases suivantes (Multivers & Saga récente)**
  - Éléments : variantes, exo-armures, artefacts multiversels, magie chaotique / réalités altérées.
  - Mécaniques clés : états de réalité/zones d'effet, invocations, combat de boss multi-phases.

## 7. Spécification minimale de la v1.0 (Phase 1 MVP)
La `v1.0` valide **la boucle cœur** en solo et sur serveur privé 2 joueurs (les variantes Mark avancées, Mjolnir, le vol libre complexe et `MYSTIC_MANA` restent hors v1.0).

### 7.1 Items, blocs & composants
| Élément | ID | Rôle & placement | Rendu & palette |
| :--- | :--- | :--- | :--- |
| **Réacteur Arc** | `mcu:arc_reactor` | Item + état/profil joueur « voie Iron Man » ; rend visible le **réacteur pectoral** en 3e personne et sur les autres joueurs. | Cadre acier brossé, cœur **bleu cyan glacé** (`_emissive.png`, pulsation liée à `ARC_ENERGY`). |
| **Station d'enfilage (Gantry)** | `mcu:armor_gantry` | Bloc multi-blocs / entité de station permettant de stocker, afficher et **enfiler/retirer l'armure Mark** avec une séquence animée (bras mécaniques). | Châssis acier/gris titane industriel, voyants d'état **bleu cyan / ambre** émissifs. |
| **Armure Mark de base** | `mcu:mark3_helmet` / `chestplate` / `leggings` / `boots` | Set d'armure unique **équipable uniquement via la station d'enfilage** tant que les armures autonomes ne sont pas débloquées (phases suivantes). | **Rouge carmin métallique** désaturé + **or chaud/brossé** + articulations titane ; visière et paumes/bottes en **cyan émissif**. |
| **Bouclier simple** | `mcu:vibranium_shield` | Item main principale/secondaire : garde directionnelle + lancer basique avec rappel simple. | **Bleu cobalt/marine**, **rouge brique**, **argent/blanc cassé** (étoile/anneaux). |

### 7.2 Capacités branchées sur `core/abilities/`
- **`mcu:repulsor_shot`** (`Primary` avec armure Mark équipée) : consomme `ARC_ENERGY` + court cooldown + léger `OVERHEAT` ; projectile/rayon rapide côté serveur ; flash cyan émissif + animation de recul + particule/son sec côté client.
- **`mcu:hover_assist`** (`Utility` avec bottes Mark) : maintien en l'air / amorti de chute (sans vol supersonique) ; drain continu modéré de `ARC_ENERGY`, coupure automatique si vide/surchauffe ; lueurs émissives sous les bottes + particules descendantes.
- **`mcu:shield_guard`** (`Secondary` avec bouclier) : garde frontale consommant `STAMINA` sur impact bloqué, réduisant fortement dégâts et projectiles.
- **`mcu:shield_throw_basic`** (lancer simple avec bouclier) : cooldown court, sans ricochet multi-cibles complexe en v1.0 ; retour vers le lanceur après impact ou distance max.

### 7.3 Règle d'enfilage & séquence animée (v1.0)
- **Verrouillage logique** : les pièces Mark de la v1.0 ne s'équipent **pas** à la main depuis l'inventaire joueur (sauf override créatif/debug) ; elles passent par la **Station d'enfilage (`mcu:armor_gantry`)**.
- **Séquence serveur → client** :
  1. Le joueur interagit avec la station et se place sur le socle (position/orientation verrouillées brièvement pendant la séquence).
  2. La station joue l'animation d'assemblage **pièce par pièce** (bottes → jambières → plastron → bras/gantelets → casque/visière) avec mouvements des bras mécaniques, sons hydrauliques et étincelles.
  3. À la fin de la séquence, le serveur applique les pièces d'armure et active le profil/HUD `ARC_ENERGY` (et inversement pour le retrait : l'armure retourne sur le support de la station).
- **Évolutivité** : un flag/profil `SuitEquipMode` (`STATION_ONLY`, `WALK_IN`, `MODULAR_ASSEMBLY`) dans `core/` permet de passer naturellement aux armures autonomes dans les phases ultérieures sans réécrire le système.

### 7.4 États, synchronisation, HUD & critères « done »
- **Réservoirs actifs** : `ARC_ENERGY`, `STAMINA`, `OVERHEAT`. `MYSTIC_MANA` reste enregistré dans `ResourcePool` mais **masqué/inactif**.
- **`ArcReactorLayerRenderer`** : rendu si le joueur a le profil Iron Man actif (avec ou sans torse Mark, centré proprement pour éviter le Z-fighting), synchronisé serveur → client.
- **HUD minimal** : une jauge `ARC_ENERGY` discrète + indicateur cooldown/surchauffe.
- **Nommage Blockbench v1.0** : `p1_arc_reactor_layer`, `p1_armor_gantry`, `p1_mark3_armor`, `p1_vibranium_shield`, plus `*_emissive.png`.
- **Critères d'acceptation** :
  1. Solo + **serveur privé 2 joueurs** : le joueur B voit le réacteur pectoral du joueur A, sa pulsation, **la séquence d'enfilage sur la station** et ses tirs répulseurs sans désynchronisation.
  2. L'armure ne se duplique ni ne disparaît si la séquence d'enfilage est interrompue (dégâts, déconnexion, destruction du bloc).
  3. Le bouclier bloque un projectile/coup et revient proprement sans dupliquer l'item en cas de déconnexion.
  4. Les fichiers `models`, `recipes`, `tags` et `lang` (`fr_fr` / `en_us`) sont produits par `datagen`.

## 8. Conventions de conception (Pouvoirs, Mécas & Assets)
- **Identifiants (`ResourceLocation`)** : préfixer proprement (ex. `mcu:arc_reactor`, `mcu:armor_gantry`, `mcu:mark3_chestplate`, `mcu:sling_portal`) et garder la rétrocompatibilité entre phases.
- **Équilibrage par tiers** : éviter les « boutons kill-all » sans coût ; lier chaque pouvoir à une ressource (énergie, mana, stamina, chaleur, cooldown, prérequis d'équipement).
- **Pipeline Blockbench** :
  - Définir une convention de nommage (`<phase>_<sujet>_<type>`, ex. `p1_mark3_armor`, `p1_armor_gantry`, `p1_arc_reactor_layer`, `p2_sling_portal`).
  - Documenter les pivots d'animation et points d'attache (torse/réacteur, mains, dos, répulseurs, bras mécaniques de la station).
  - Prévoir les **textures émissives** dédiées (`_emissive.png` / `_glow.png`) et les variantes d'état (actif/éteint, endommagé, chargé).

## 9. Outils de design & pipeline d'assets (référence)
- **Modélisation / anims** : Blockbench (convention de nommage par phase, pivots documentés).
- **Textures / sprites** : Aseprite ou LibreSprite (16x/32x vanilla-like) ; Krita/GIMP pour masques d'émission si besoin.
- **Libs d'animation (optionnel, après audit 26.3)** : comparer GeckoLib et AzureLib uniquement si le rendu vanilla ne suffit plus pour les armures/entités animées et la station d'enfilage (garder le socle `v1.0` le plus simple possible).
- **Audio / retouche** : outils légers pour SFX (Audacity / SFXR / ChipTone) + Fabric Datagen pour éviter la saisie manuelle des JSON ; vérifier la compatibilité exacte des jars Fabric 26.3 (et Java requis par la cible) avant de verrouiller `build.gradle`.

## 10. Fidélité chromatique & charte couleurs (originaux MCU)
- **Couleurs canoniques en rendu vanilla-like** :
  - **Iron Man (Mark III / VII)** : rouge carmin profond/métallique, or chaud/brossé, gris titane/acier, **bleu cyan glacé** (réacteur Arc / paumes).
  - **Captain America** : bleu cobalt/marine désaturé, rouge brique/écarlate, argent/blanc cassé.
  - **Thor / Mjolnir** : gris fonte/fer foncé, cuir brun sombre, **bleu-blanc électrique** (foudre).
  - **Hulk / Gamma** : vert olive/émeraude sombre, violet/indigo profond, **vert radioactif** uniquement en accent/particules.
  - **Tesseract & Pierres d'Infinité** : bleu roi/cyan (Espace), or/ambre (Esprit), rubis (Réalité), violet (Pouvoir), émeraude (Temps), orange/corail (Âme).
  - **Magie / Arts Mystiques (Phase 2)** : **ambre/or incandescent** (mandalas et anneaux de portails), **vert émeraude/cyan** (Œil d'Agamotto), **bleu-gris froid et reflets fractals** (Dimension Miroir).
- **Équilibre de saturation** : désaturer légèrement les aplats de base (16x/32x) pour garder l'intégration Minecraft, et réserver les hautes valeurs/luminosités aux calques émissifs (`_emissive.png`) et particules.
- **Cohérence inter-phases** : centraliser les palettes de référence dans un document/JSON du dépôt pour que les textures Blockbench, le HUD et l'éclairage dynamique restent alignés.

## 11. Ce que j'attends de toi (Agent Claude)
1. **Audit initial de la cible 26.3** : lister les points de vigilance / inconnues de la version Fabric 26.3 (y compris faisabilité/compatibilité d'un rendu type *Immersive Portals* et shaders) et proposer un plan de vérification avant de figer le `build.gradle`.
2. **Blueprint de dépôt** : arborescence complète, classes clés (`AbilityId`, `ResourcePool`, `CastPipeline`, `SuitController`, `SuitEquipMode`, `ArmorGantryBlockEntity`, `ArcReactorLayerRenderer`, `PortalLink` / `SlingPortalRenderer`, `MirrorDimensionManager`, `ModPhases`), protocole réseau et stratégie de sauvegarde.
3. **Squelette de code initial** : classes d'exemple propres et commentées (enregistrement modulaire par phase + exemple d'ability avec cooldown passant par `CastPipeline` + squelette de layer joueur pour le réacteur Arc + machine à états de la station d'enfilage).
4. **Checklist de production Blockbench & Datagen** : règles d'export, textures émissives, organisation des dossiers `assets/` et `data/`, et méthode de test rapide en dev.

## 12. Décisions actées (Cadrage initial)
- **Style visuel** : **vanilla-like** (16x/32x, géométrie sobre, intégration naturelle avec Minecraft) avec **couleurs fidèles aux originaux MCU**.
- **Multijoueur** : **compatible serveur privé entre amis** (synchronisation stricte serveur/client, aucun état critique uniquement côté client).
- **Priorité v1.0** : **le plus simple d'abord** — démarrer par le MVP décrit en section 7 (réacteur pectoral + **station d'enfilage animée** + armure Mark/répulseur basique + bouclier simple) avant d'ajouter les mécas complexes, armes iconiques avancées et pouvoirs organiques.
