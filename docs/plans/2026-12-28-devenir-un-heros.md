# 1.10 : devenir un héros

Plan écrit le 28 décembre 2026, après un tour d'horizon de la 1.9.0. **Validé par l'auteur le jour même**, propositions de la fin comprises. Fait : l'expérience, le système de branches, Hulk, Captain America, l'agent, le plafond des boss. Les sons, écoutés par l'auteur, sont branchés : la 1.10.0 est complète.

## Pourquoi
- Le niveau 20 demande 7 600 points d'expérience. Les missions seules y mènent pendant l'acte 3, avant la Sokovie ; les actes 4 et 5 n'apportent plus rien.
- Un arbre complet coûte de 9 à 18 points, on en reçoit 20 : aucun choix, tout le monde finit pareil.
- Hulk, Captain America et l'agent ont 3 ou 4 capacités, Iron Man en a 8 et une vingtaine d'armures.
- Tous les sons viennent du jeu de base.

**But** : on progresse jusqu'à Thanos et après lui ; deux joueurs de la même voie ne jouent pas pareil ; aucune sauvegarde ne perd de niveau.

## 1. L'expérience

### Niveau maximum 30, même courbe
`xpForLevel` ne change pas (20 × n × (n − 1)) ; `MAX_LEVEL` passe de 20 à 30, soit 17 400 points. Une sauvegarde au niveau 20 y reste et recommence à gagner. Un point par niveau, comme avant.

**Piège** : `Mastery` divise par `MAX_LEVEL`. Lui donner sa propre borne, `FULL = 20`, sinon tous les héros de niveau 11 à 20 perdent de la vitesse à la mise à jour. La forme astrale gagne dix blocs par niveau : l'arrêter aussi à ce qu'elle vaut au niveau 20.

### Les missions
Nouvelles valeurs du champ `experience` dans `data/mcu/mcu/act/*.json` :

| Acte | Missions, dans l'ordre | Total | Niveau, missions seules |
|---|---|---|---|
| 1 HYDRA | 40, 120, 160, 220, 300 | 840 | 7 |
| 2 Loki | 240, 320, 400 | 960 | 10 |
| 3 Ultron | 320, 400, 600 | 1 320 | 13 |
| 4 Hela et Dormammu | 160, 400, 560, 360, 360, 480 | 2 320 | 17 |
| 5 Thanos | 200, 560, 280, 860, 260 | 2 160 | 20 |

Les combats s'y ajoutent : on finira l'histoire un peu au-dessus de 20.

**Une voie principale.** Aujourd'hui chaque voie possédée reçoit tout. Désormais : tout à la dernière voie utilisée, la moitié aux autres. `HeroExperience` retient déjà la dernière voie, mais dix secondes seulement et jamais d'une connexion à l'autre : garder ce délai pour les combats, l'ignorer pour les missions, et sans souvenir prendre la voie qui a le plus d'expérience.

Un joueur sans voie reçoit ces mêmes nombres en expérience du jeu : y appliquer un facteur 4 pour ne pas l'appauvrir.

### Du niveau 20 au niveau 30
Refaire un boss rapporte peu : chaque coup et chaque mort comptent au plus pour 60. Ajouter une prime à chaque participant, une fois par jour de jeu et par boss ou événement :
- boss vaincu de nouveau : 150 ;
- invasion, soulèvement, brèche ou assaut tenu : 250.

Les contrats de Fury (1.11) prendront le relais.

## 2. Les branches

### La règle
Chaque arbre garde son **tronc** : compétences, identifiants et coûts actuels. Au niveau 8, il s'ouvre sur **deux branches ; prendre la première compétence de l'une ferme l'autre**.

| Rang de la branche | Niveau | Coût | Ce que c'est |
|---|---|---|---|
| Voie choisie | 8 | 2 | change une règle du héros, avec une contrepartie |
| Capacité | 12 | 3 | une nouvelle touche |
| Entraînement | 14, 15, 16 | 3 × 1 | un bonus propre à la branche |
| Aboutissement | 20 | 4 | transforme une capacité que l'on a déjà |

Une branche coûte 12 points.

| Voie | Tronc actuel | Ajouts au tronc | Avec une branche |
|---|---|---|---|
| Iron Man | 18 | | 30 |
| Arts mystiques | 18 (Coordonnées cosmiques passe de 3 à 2 points) | | 30 |
| Captain America | 12 | 4 | 28 |
| Agent | 10 | 4 | 26 |
| Thor | 13 | | 25 |
| Hulk | 9 | 4 | 25 |
| Ant-Man | 13 | | 25 |
| Black Panther | 11 | | 23 |
| Spider-Man | 11 | | 23 |

À la fin de l'histoire (20 points), personne n'a tout ; au niveau 30, chacun peut finir son tronc et sa branche, jamais les deux branches.

**Changer d'avis** : « Réinitialiser » reste gratuit et rend tout, mais il est refusé dans les dix secondes qui suivent un coup donné ou reçu.

### Hulk
Ajouts au tronc : **Rocher** (niv. 5, 2 pts : arrache un bloc de roche, dessiné seulement, et le lance ; dégâts de zone) ; **Rugissement** (niv. 6, 2 pts : les ennemis proches reculent et frappent moins fort cinq secondes).

| | Ravageur | Professeur Hulk |
|---|---|---|
| Voie choisie | plus la rage est haute, plus il frappe fort (+30 % au plus), mais elle baisse deux fois plus vite sans combat | la rage ne baisse plus hors combat ; dégâts −20 % |
| Capacité | **Déchaînement** : cinq coups enchaînés en avançant | **Onde gamma** : soigne les alliés proches, brûle les ennemis |
| Entraînement | chaque ennemi vaincu rend 5 de rage par rang | recharges −8 % par rang |
| Aboutissement | la frappe au sol laisse une seconde onde, plus large | peut se transformer dès 20 de rage au lieu de 50 |

### Captain America
Ajouts : **Parade parfaite** (niv. 5, 2 pts : lever le bouclier juste avant le coup renvoie le tir ou étourdit l'attaquant) ; **Ralliement** (niv. 6, 2 pts : résistance et vitesse aux alliés proches, huit secondes).

| | Rempart | Ricochet |
|---|---|---|
| Voie choisie | en garde, prend la moitié des dégâts des alliés à moins de cinq blocs ; vitesse −10 % en garde | le bouclier lancé frappe 15 % plus fort après chaque rebond (il ne perdait déjà rien) ; la garde coûte 50 % d'endurance de plus |
| Capacité | **Tenez la ligne** : mur d'énergie de cinq blocs devant soi, six secondes | **Bouclier rappelé** : le rappelle en vol, il frappe sur le retour |
| Entraînement | un cœur de plus par rang | un rebond de plus par rang |
| Aboutissement | Ralliement efface aussi les effets néfastes | l'impact au sol relance le bouclier sur trois ennemis |

### Agent du S.H.I.E.L.D.
Ajouts : **Fumigène** (niv. 4, 2 pts : nuage de cinq secondes, les monstres perdent leur cible) ; **Icer** (niv. 5, 2 pts : pistolet qui ralentit, objet à fabriquer comme la morsure de la Veuve, à ajouter à `StartingPower.kit`).

| | Veuve noire | Tacticien |
|---|---|---|
| Voie choisie | furtivité deux fois moins coûteuse ; santé maximale −2 cœurs | marque la dernière cible touchée, six secondes, tous les alliés lui font +10 % ; l'embuscade ne donne plus de bonus |
| Capacité | **Exécution** : bond dans le dos d'une cible sous 30 % de vie ; sans effet immédiat sur un boss | **Tourelle** : une seule à la fois, vingt secondes |
| Entraînement | la morsure touche un ennemi de plus par rang | marque plus longue, 2 s par rang |
| Aboutissement | vaincre un ennemi rend de nouveau invisible (un coup mortel ne révélait déjà pas) | **Appui du S.H.I.E.L.D.** : la fumée appelle un agent pour trente secondes |

Le Faucon trouvera sa place dans cette voie, côté Tacticien ou à part.

### Iron Man
| | Artilleur | Protocole Légion |
|---|---|---|
| Voie choisie | au-dessus de 60 % de chaleur, +20 % de dégâts, mais la surchauffe dure plus longtemps | les armures qui montent la garde suivent et frappent plus fort ; dégâts du porteur −10 % |
| Capacité | **Barrage** : verrouille jusqu'à six cibles puis tire tout | **Renforts** : une armure rangée à moins de 48 blocs vient combattre vingt secondes |
| Entraînement | refroidissement 8 % plus rapide par rang | les armures gardes encaissent 15 % de plus par rang |
| Aboutissement | l'unibeam traverse tout ce qu'il touche | deux armures à la fois |

### Thor
| | Dieu du tonnerre | Guerrier d'Asgard |
|---|---|---|
| Voie choisie | la foudre saute deux fois plus loin ; coups du marteau −15 % | chaque coup du marteau charge le suivant ; portée de la foudre −30 % |
| Capacité | **Appel de l'orage** : le ciel frappe trois fois l'endroit visé | **Tourbillon** : le marteau tourne autour de soi, tenu |
| Entraînement | dégâts de foudre +6 % par rang | résistance au recul et un demi-cœur par rang |
| Aboutissement | le grand orage ne demande plus de préparation | le marteau revient en frappant tout sur son chemin |

### Arts mystiques
| | Maître de Kamar-Taj | Gardien du Sanctum |
|---|---|---|
| Voie choisie | un combo rend 15 d'énergie mystique ; le mandala coûte 30 % de plus | le mandala couvre aussi les alliés derrière soi ; dégâts des sorts −15 % |
| Capacité | **Images de soi** : trois doubles lancent le même trait | **Portail de renvoi** : un petit portail avale les tirs et les rend |
| Entraînement | délai entre deux gestes d'un combo plus long d'une seconde par rang | énergie du mandala −8 % par rang |
| Aboutissement | un troisième combo : portail, puis trait, frappe dans le dos | la Dimension Miroir peut emporter un boss mineur ou un lieutenant |

Le dernier point touche à des combats scénarisés : vérifier chaque lieutenant, et jamais pendant l'assaut du Wakanda.

### Black Panther
| | Roi protecteur | Chasseur |
|---|---|---|
| Voie choisie | la combinaison garde aussi l'énergie des coups reçus par les alliés proches ; vitesse −5 % | un bond qui tue se recharge aussitôt ; énergie gardée −30 % |
| Capacité | **Garde royale** : deux Dora Milaje pour vingt-cinq secondes | **Traque** : la proie visée reste visible partout, +15 % contre elle |
| Entraînement | énergie gardée +10 % par rang | griffes : saignement plus long par rang |
| Aboutissement | la décharge protège aussi les alliés touchés | le bond part aussi en l'air, une fois |

### Spider-Man
| | Acrobate | Tisseur |
|---|---|---|
| Voie choisie | plus il va vite, plus il frappe fort ; toiles qui tiennent moins longtemps | les ennemis pris dans une toile subissent +20 % ; esquive plus coûteuse |
| Capacité | **Coup balancé** : lâcher la toile en plein élan devient un coup de pied | **Piège** : une toile tendue entre deux murs arrête qui passe |
| Entraînement | esquives moins coûteuses, 10 % par rang | une cible de plus par rang |
| Aboutissement | le sens d'araignée ralentit les tirs qui arrivent | tirer un ennemi pris en entraîne ses voisins |

### Ant-Man et la Guêpe
Les deux branches servent avec les deux costumes, sauf ce qui dépend du géant ou des fourmis, réservé comme aujourd'hui à celui d'Ant-Man.

| | Colosse | Infime |
|---|---|---|
| Voie choisie | géant plus résistant, mais plus lent | petit, le premier coup porté compte double ; géant deux fois plus court, dards de la Guêpe 15 % moins forts |
| Capacité | **Projection** : un disque agrandit un objet qui retombe sur l'ennemi | **Passage** : traverse un ennemi et ressort derrière lui |
| Entraînement | recul des coups par rang | déplacement petit plus rapide par rang |
| Aboutissement | grandir projette tout autour | changer de taille en plein coup ne coûte plus rien |

## 3. Les boss et la force des héros
Un boss de l'histoire perd au plus 26 points de vie par seconde et par joueur (`SkullRules.absorb`) : une branche d'attaque n'y servirait à rien. Remplacer ce mur par une pente : au-delà de 26, un tiers des dégâts compte, jusqu'à 36 par seconde et par joueur. Thanos seul (420 PV) ne peut donc pas tomber en moins d'une douzaine de secondes, contre seize aujourd'hui. Les branches de défense gagnent, elles, du temps de survie.

## 4. Les sons
Quinze sons propres au mod, **fabriqués en code** (`tools/gen_sounds.py`, `numpy` puis `ffmpeg`, `.ogg` mono) comme les textures. Aucun extrait de film.

| Héros | Sons |
|---|---|
| Iron Man | répulseur ; unibeam ; casque qui se ferme ; propulseurs en boucle |
| Captain America | bouclier lancé ; bouclier qui rebondit ; parade parfaite |
| Thor | marteau lancé ; marteau rattrapé ; foudre proche |
| Arts mystiques | portail qui s'ouvre ; mandala |
| Spider-Man | jet de toile ; sens d'araignée |
| Hulk | rugissement |

Deux ou trois variantes pour les sons répétés, volume égalisé, sous-titres en français et en anglais. Les tests sont muets : l'auteur les écoute avant qu'ils soient branchés.

## 5. Dans le code
- `SkillNode` : un champ `branch` (null pour le tronc) et une méthode `in("ravager")`, sur le modèle de `taught`. Les constructeurs actuels restent.
- `HeroProgress.canBuy` : refuse si une compétence d'une autre branche de la même voie a un rang. `branch(path)` donne celle choisie, `null` sinon. **Aucun nouveau champ enregistré** : la branche se déduit des rangs, les sauvegardes et le format réseau ne changent pas.
- `McuNetworking.skillAction` : refuse la réinitialisation en combat, avec un message.
- `SkillScreen` : les deux branches côte à côte sous le tronc, leur nom en tête, la contrepartie écrite aussi clairement que le gain. Une branche fermée est pâle, et l'explication dit pourquoi et comment en changer.
- Effets des branches : `HeroPowers.rank(player, id)`, dans la classe de capacités de chaque voie. Pas de nouveau moteur.
- `McuSounds` pour l'enregistrement ; `CastFxHandler` et les classes de `client/fx` pour les jouer.
- Ce qui existe déjà et sert : `SuitSentry` (Légion), `BarrierComponent` (Tenez la ligne), `FallingMoon` et `Debris` (Rocher, Projection), `ScoutDrone` (Tourelle), `ShieldAgent` et `Wakandan` (alliés appelés), `LokiDouble` (Images de soi), `SwarmDart` (Barrage).
- Icônes : 24 nouvelles capacités et les compétences passives. Hulk, Spider-Man, le bouclier et Mjolnir sont à dessiner en code dans `heroes.py`.
- Textes en français (vouvoiement) et en anglais, puis `./gradlew runDatagen`.

**Règles pour toutes les nouvelles capacités** : aucun bloc abîmé ; les alliés, animaux et joueurs protégés sont épargnés (`Combat.canHit`) ; moitié des dégâts contre un joueur ; les alliés appelés disparaissent à la déconnexion et ne laissent aucun objet.

## 6. Étapes

Trois versions plutôt qu'une seule : chacune se joue et se publie seule.

**1.10.0, le socle et les trois héros minces**
1. Expérience : niveau 30, `Mastery`, missions, voie principale, primes. Tests unitaires d'abord.
2. Branches : `SkillNode`, `HeroProgress`, écran, réinitialisation. Captures à montrer.
3. Hulk, puis Captain America, puis l'agent : tronc et branches.
4. Pente des dégâts sur les boss.
5. Sons, écoutés par l'auteur, puis branchés.

**1.10.1** : branches d'Iron Man, de Thor et des arts mystiques.

**1.10.2**, faite en 1.10.7 : branches de Black Panther, de Spider-Man et d'Ant-Man.

En attendant leurs branches, les six autres voies montent jusqu'au niveau 30 et gardent leurs points.

## 7. Vérifier

**Tests unitaires**
- `HeroProgressTest` : une sauvegarde à 7 600 points est encore au niveau 20 ; une branche ferme l'autre ; réinitialiser rouvre les deux ; un ancien arbre complet reste valable.
- `Mastery` : mêmes valeurs qu'avant de 1 à 20, plus rien ensuite.
- Tous les arbres : tronc et branche tiennent dans 30 points ; tronc et branche dépassent 20 ; exactement deux branches par voie qui en a.
- Les actes : la somme des missions donne les niveaux 7, 10, 13, 17 et 20.
- `SkullRules.absorb` : sous 26 rien ne change, jamais plus de 36.

**En jeu**
- Scène à créer, `branches` : chaque capacité et chaque aboutissement ; mort, reconnexion et réinitialisation pendant une capacité tenue.
- À rejouer : `skills`, `skills:map`, `story` ; un boss, `hela` ou `thanos`, avec une branche d'attaque puis une de défense.
- Duo à créer, `branches` : Rempart, Ralliement, Onde gamma et marque du Tacticien sur l'autre joueur ; dégâts entre joueurs.

**Par l'auteur** : les sons, le plaisir des deux branches de Hulk, et la longueur de la montée de 20 à 30.

## À valider
1. **Réinitialisation** : gratuite hors combat (proposé), ou payante pour que le choix pèse davantage ?
2. **Voie principale** : la moitié aux autres voies (proposé), ou rien du tout ?
3. **Découpage** en 1.10.0, 1.10.1 et 1.10.2 (proposé), ou tout d'un coup ?
4. **Branches** : un nom ou une idée à changer avant de coder ? Commencer par Hulk, Captain America et l'agent.

## Hors de la 1.10
Combos d'équipe et contrats de Fury (1.11), missions personnelles et rivaux (1.12), War Machine et le Faucon ([notes](2026-12-28-war-machine-faucon.md), toujours valables).
