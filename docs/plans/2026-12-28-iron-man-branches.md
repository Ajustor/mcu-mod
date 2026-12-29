# Iron Man : les deux branches de l'arbre

**Fait dans la 1.10.2.** Ce document est le point de départ, écrit le 28 décembre 2026 avant les armures autonomes ; l'arbre retenu est dans le [plan de l'énergie](2026-12-28-energie-et-armures-autonomes.md) (« Arbre validé par l'auteur ») et le code est décrit dans le [blueprint](../02-blueprint.md) (§7).

Ce qui diffère de ce qui suit :
- Iron Man monte au **niveau 35** et chaque branche a une cinquième compétence, au niveau 30, pour 5 points : **Feu à volonté** (`full_salvo`) et **Iron Legion** (`iron_legion`), sur accroupi + **Z**. Tronc 18 + branche 17 = 35.
- **Renforts** envoie les vraies armures depuis leurs stations de charge, avec leur batterie, d'où qu'elles soient dans la dimension : ni copies, ni limite de 48 blocs, ni portique. Deux armures dès le début, pour 30 s au lieu de 20. Les pièges 1, 2 et 5 tombent.
- `twin_suits` devient **Escadrille** : quatre armures au lieu de deux, pour les ordres comme pour Renforts.
- **Protocole Légion** donne aussi deux armures aux ordres à la fois ; **Blindage de garde** économise en plus 10 % de batterie par rang.
- Une armure postée exprès reste où elle est ; les autres suivent dès 40 blocs.
- Contre un joueur : un huitième des dégâts pour un missile du Barrage, un quart pour Feu à volonté, la moitié pour l'unibeam perforant.

La première partie (les règles du jeu) ne dépend pas du code. La seconde décrit le code de la 1.10 : à adapter si la refonte change ces classes.

## 1. Ce que font les branches

Au niveau 8, on choisit une branche ; l'autre se ferme. « Réinitialiser » rend tous les points, sauf en plein combat.

| | Artilleur | Protocole Légion |
|---|---|---|
| **Voie choisie** (niv. 8, 2 pts) | au-dessus de 60 % de chaleur, +20 % de dégâts, mais la surchauffe dure plus longtemps | les armures qui montent la garde suivent et frappent plus fort ; dégâts du porteur −10 % |
| **Capacité** (niv. 12, 3 pts) | **Barrage** : verrouille jusqu'à six cibles puis tire tout | **Renforts** : une armure rangée à moins de 48 blocs vient combattre vingt secondes |
| **Entraînement** (niv. 14, 3 rangs de 1 pt) | refroidissement 8 % plus rapide par rang | les armures gardes encaissent 15 % de plus par rang |
| **Aboutissement** (niv. 20, 4 pts) | l'unibeam traverse tout ce qu'il touche | deux armures à la fois |

Une branche coûte 12 points. Le tronc actuel en coûte 18 : tronc et branche font 30, soit exactement le niveau maximal. **Tout point ajouté au tronc rendrait l'arbre impossible à finir** ; il faudrait alors en retirer ailleurs.

### Règles communes
- Aucun bloc abîmé.
- Alliés, animaux et joueurs protégés épargnés (`Combat.canHit`).
- Moitié moins de dégâts contre un joueur, au plus.
- Un allié appelé disparaît à la déconnexion et ne laisse aucun objet.
- Aucune nouvelle donnée sauvegardée : le rang se lit dans la progression.

## 2. Valeurs proposées

Points de départ, à régler en jeu : aucune n'a été essayée.

### Artilleur
| Compétence | Proposition |
|---|---|
| Artilleur | dégâts ×1,2 si la chaleur est à 60 sur 100 ou plus ; à partir de ce seuil, elle redescend 35 % moins vite (−0,26 par tick au lieu de −0,4) |
| Barrage | touche maintenue, trois secondes au plus ; une cible de plus toutes les 5 ticks, à 40 blocs, dans un cône de 30° ; au relâchement, douze micro-missiles répartis entre les cibles. Coût 200 d'énergie, 40 de chaleur, recharge 300 ticks |
| Refroidissement rapide | vitesse de refroidissement +8 % par rang |
| Unibeam perforant | le rayon ne s'arrête plus aux blocs, sans les abîmer. Il transperce **déjà** les ennemis aujourd'hui : c'est donc le passage à travers les murs qui est nouveau |

### Protocole Légion
| Compétence | Proposition |
|---|---|
| Protocole Légion | la garde suit son porteur jusqu'à 40 blocs quand elle n'a pas de cible ; 7 dégâts par tir au lieu de 5 ; dégâts du porteur ×0,9 |
| Renforts | 400 ticks de présence ; arrive du ciel, ou à côté du porteur sous un plafond. Coût 150 d'énergie, recharge 900 ticks |
| Blindage de garde | dégâts reçus par la garde ×(1 − 0,15 × rang) |
| Deux armures | deux armures **rangées et différentes** ; s'il n'y en a qu'une, une seule vient |

## 3. Pièges repérés en lisant le code

1. **Duplication d'armure.** Faire sortir les vraies pièces d'un portique, c'est risquer de les perdre à la déconnexion. Proposition : l'armure appelée porte des **copies**, avec une chance de butin nulle (`setDropChance(slot, 0)`, alors que `SuitSentry.stepOut` utilise `setGuaranteedDrop`), et n'est jamais sauvegardée (`shouldBeSaved` faux).
2. **On ne doit pas pouvoir enfiler ces copies.** `mobInteract` doit refuser. `belongsTo` doit répondre non aussi : `SuitCall` appelle la garde la plus proche qui « appartient » au joueur et l'habillerait avec.
3. **La Hulkbuster** est aussi une `SuitSentry` (`isHulkbuster`) : elle reste debout, ouverte. Elle ne doit ni suivre ni se battre.
4. **Une armure postée exprès** (ordre donné à la Mark 42 par `order`) ne doit pas se mettre à suivre. Et il faut un moyen de laisser une garde chez soi : ici, s'éloigner de plus de 40 blocs.
5. **Quelles armures sont « rangées »** : celles d'un portique (`ArmorGantryBlockEntity.rackPiece`) dans les chunks chargés, et celles d'un porteur chargé sur soi (`SuitCarrierItem.isLoaded`). Écarter Veronica, les nanites et la Mark I, qui n'a pas de répulseur.
6. **La touche.** B appelle les armures ; N, H et J sont prises sur plusieurs d'entre elles. Proposition : accroupi + J partout, et J seul quand l'armure n'en fait rien.
7. **Barrage et fin de touche** : `channelEnd` est aussi appelé à la mort du porteur ou quand l'énergie manque. Ne tirer que s'il est vivant, et oublier les cibles à la déconnexion.
8. **Dégâts des missiles** : `MicroMissile` ne garde déjà qu'un quart de ses dégâts contre un joueur. Ne pas réduire une seconde fois.
9. **Unibeam et dômes** : même perforant, il doit s'arrêter au dôme du Wakanda (`EnergyDomes.clip`). Le client dessine le rayon avec le même calcul ; mais la progression d'un joueur n'est envoyée qu'à lui, donc les autres verraient le rayon s'arrêter au mur.
10. **Chaleur** : `CastPipeline` refuse un tir à 100 % de chaleur, mais ne coupe pas un pouvoir déjà maintenu.

## 4. L'arbre dans le code

### Tronc actuel
Colonne et ligne de la carte, coût en points (par rang), niveau demandé.

| Compétence | Col., ligne | Coût | Niveau | Après |
|---|---|---|---|---|
| `repulsor_shot` | 0, 0 | 0 | 1 | |
| `hover_assist` | 0, 1 | 0 | 1 | |
| `flamethrower` | 0, 2 | 0 | 1 | |
| `repulsor_power` (dégâts +15 %) | 1, 0 | 3 × 1 | 2 | `repulsor_shot` |
| `suit_cooling` (chaleur −15 %) | 1, 1 | 3 × 1 | 2 | `hover_assist` |
| `rocket_jump` | 1, 2 | 1 | 2 | `flamethrower` |
| `micro_missiles` | 2, 0 | 1 | 3 | `repulsor_power` |
| `arc_efficiency` (coût −10 %) | 2, 1 | 3 × 1 | 4 | `suit_cooling` |
| `suit_call` | 2, 2 | 0 | 1 | |
| `unibeam` | 3, 0 | 2 | 5 | `micro_missiles` |
| `combat_systems` (recharge −10 %) | 3, 1 | 3 × 1 | 6 | `arc_efficiency` |
| `jackhammer` (voir `Hulkbuster.JACKHAMMER`) | 3, 2 | 2 | 5 | `suit_call` |

Le tronc est déclaré dans `Phase1Abilities.skillTrees`, sauf `suit_call` et le marteau-piqueur, dans `Phase2Abilities.skillTrees`.

### Branches à ajouter
Lignes 3 et 4, libres. `SkillTree.branch` pose les niveaux 8, 12 et 20 et leurs coûts ; seul l'entraînement s'écrit en entier. La branche porte le nom de sa première compétence.

```java
SkillTree.branch(iron, "artillery", 3, BARRAGE,
		SkillNode.passive("fast_cooling", iron, 2, 3, 14, 3, Passive.SPECIAL, 1f, "barrage"),
		"piercing_unibeam");
SkillTree.branch(iron, "legion_protocol", 4, REINFORCEMENTS,
		SkillNode.passive("guard_plating", iron, 2, 4, 14, 3, Passive.SPECIAL, 1f, "suit_reinforcements"),
		"twin_suits");
```

`BARRAGE` vaut `AbilityId.mcu("barrage")`, `REINFORCEMENTS` vaut `AbilityId.mcu("suit_reinforcements")`. Ces identifiants sont sauvegardés dès qu'un joueur les achète : ne plus les changer ensuite.

### Où brancher les effets
| Effet | Endroit |
|---|---|
| dégâts du porteur (×1,2 ou ×0,9) | `HeroPowers.damage`, par `HeroPowers.temper(voie, joueur -> part)`, qui arrive avec la 1.10.1 |
| vitesse de refroidissement | `Phase1SuitRules.tick`, juste après `pool.tick(PERIOD)` |
| Barrage | une `PlayerAbility.Channeled` ; les missiles sont ceux de `IronManAbilities.Missiles` |
| unibeam perforant | `IronManAbilities.Unibeam.sustain`, et `ChannelFx.unibeam` pour le dessin |
| garde qui suit, tir, blindage | `SuitSentry` : `customServerAiStep`, `performRangedAttack`, `hurtServer` |
| touches | `Phase1Abilities.provide`, avec `learnt(joueur, capacité)` |
| gestes et effets | `Gesture`, `CastFxHandler`, `ChannelFx` |

## 5. Textes

`McuTranslations`, avec `skill(id, nom anglais, nom français, description anglaise, description française)`.

| Identifiant | Français | Anglais |
|---|---|---|
| `artillery` | **Artilleur** : Au-dessus de 60 % de chaleur, +20 % de dégâts. Mais la chaleur redescend moins vite | **Artillery**: Above 60% heat, +20% damage. But heat falls more slowly |
| `barrage` | **Barrage** : Maintenir : verrouille jusqu'à six cibles. Relâcher : tire tout | **Barrage**: Hold: locks up to six targets. Release: fires everything |
| `fast_cooling` | **Refroidissement rapide** : Refroidit 8 % plus vite par rang | **Fast Cooling**: Cools 8% faster per rank |
| `piercing_unibeam` | **Unibeam perforant** : L'unibeam traverse tout, murs compris, sans rien casser | **Piercing Unibeam**: The unibeam goes through everything, walls too, breaking nothing |
| `legion_protocol` | **Protocole Légion** : Vos armures de garde vous suivent et frappent plus fort. Mais vos dégâts baissent de 10 % | **Legion Protocol**: Your guarding suits follow you and hit harder. But you deal 10% less damage |
| `suit_reinforcements` | **Renforts** : Une armure rangée à moins de 48 blocs vient combattre vingt secondes | **Reinforcements**: A suit stored within 48 blocks comes to fight for twenty seconds |
| `guard_plating` | **Blindage de garde** : Les armures de garde encaissent 15 % de plus par rang | **Guard Plating**: Guarding suits take 15% less damage per rank |
| `twin_suits` | **Deux armures** : Renforts appelle deux armures différentes | **Twin Suits**: Reinforcements calls two different suits |

Message à prévoir quand aucune armure n'est rangée à portée : « Aucune armure rangée à moins de 48 blocs ».

## 6. À vérifier

- Test unitaire : tronc et branche tiennent en 30 points et dépassent 20 ; acheter une branche ferme l'autre.
- Artilleur : dégâts mesurés à 50 puis 70 de chaleur ; temps de retour à zéro avec et sans l'entraînement.
- Barrage : une, puis six cibles ; relâché sans cible ; mort, puis déconnexion touche enfoncée.
- Unibeam perforant : touche un ennemi derrière un mur, le mur reste intact ; arrêté par le dôme.
- Légion : la garde suit, la Hulkbuster non ; une garde laissée loin y reste.
- Renforts : arrivée, tirs, départ au bout de vingt secondes, à la mort et à la déconnexion ; **aucun objet au sol, le portique toujours plein** ; clic droit et B sans effet sur la copie.
- Deux joueurs : dégâts réduits, gardes de l'un sans effet sur les armures de l'autre.
