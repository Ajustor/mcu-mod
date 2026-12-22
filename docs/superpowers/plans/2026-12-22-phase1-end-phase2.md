# Fin de la phase 1, puis phase 2

Accord de l'utilisateur (2026-12-22) : runDatagen + client de test hors écran autorisés pour les deux phases.

## Phase 1 — reste à faire
- [x] Canalisation (touche maintenue) dans `core/` : état, relâchement, interruption
- [x] Mark I : lance-flammes (R), saut-fusée (V)
- [x] Mark III : micro-missiles (G), unibeam (Z, canalisé) ; Mark II : unibeam faible non, répulseur seul
- [x] Bouclier : ricochet ; base commune des projectiles à rappel
- [x] Mjolnir : valeur/digne, lancer + rappel, foudre (R), orage (Z), envol (V)
- [x] Sérum du super-soldat ; Gamma → Hulk (Z transforme, R onde de choc, V bond)
- [x] Tesseract (bloc + téléportation courte + recharge)
- [x] Vibranium : minerai, lingot, recette du bouclier
- [x] Structures : cratère de Mjolnir, sanctuaire du Tesseract
- [x] Progrès (advancements), verrou de retrait manuel des Mark
- [x] Armures 3D prototype / Mark I / Mark II, gantelet 1re personne
- [x] Station : pièces visibles sur le support, étincelles ; lumière dynamique légère
- [x] Datagen, tests unitaires, scènes de démonstration, docs

## Phase 2 (v2.0)
- [x] Phase2Module, déblocage MYSTIC_MANA, anneau de passage (sling ring)
- [x] Sorts : projectile, mandala (BarrierComponent), portail, Dimension Miroir ; AbilityCombo
- [x] Portails : logique serveur (paire, élan, projectiles, chunk) + rendu de repli, vue de l'autre côté par lancer de rayons (pas de second rendu du monde)
- [x] Dimension Miroir : ancre persistée avant transfert, sortie de secours
- [x] Reliques : Œil d'Agamotto, Cape de lévitation
- [x] Pierres (Aether, Orbe) + confinement / surcharge
- [x] Mark 42 (MODULAR_ASSEMBLY), Mark 43 (WALK_IN) ; furtivité
- [x] Datagen, tests, scènes, docs

## Demandes ajoutées en cours de route (utilisateur, 2026-12-22)
- [x] **Minerais dans la génération du monde** (palladium, titane, vibranium) et **recettes fidèles à l'univers** (réacteur au palladium, Mark II titane, Mark III alliage or-titane, bouclier vibranium)
- [x] **Arbre de compétences** : montée de niveau par voie, points, nœuds (capacités + passifs), pouvoirs attachés au personnage
- [x] **Touches de compétences assignables** (8 emplacements) + écran (K) + barre HUD ; emplacement vide = capacité de l'équipement

## Reste à vérifier (pas couvert par les scènes automatiques)
- [ ] À deux joueurs et sur serveur dédié (`docs/03` §5)
- [ ] Portail vers une autre dimension ; structures rencontrées en explorant ; progression en survie avec les recettes
- [ ] Clics de souris dans l'écran des compétences
