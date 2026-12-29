# Énergie Stark et armures autonomes

Plan écrit le 28 décembre 2026, d'après les choix de l'auteur. Branche `feat/energie-et-armures`, version 1.10.2. Les nombres sont à régler en jeu et regroupés dans une seule classe, `StarkPower`.

**Fait dans la 1.10.2**, tâches 1 à 10 ; restent le réacteur dans l'armure (1.10.3) et les plafonds. Le code est décrit dans le [blueprint](../02-blueprint.md) (§4, §7 et §8). Ce qui diffère du plan :
- Sous 5 % de charge, une armure seule se pose et ne redécolle plus, avant d'être à zéro ; sous 20 %, elle se bat à pied.
- Moins de dix blocs de plat se font à pied, sans décoller.
- En trajet autonome, les morceaux de la Mark 42 ne sont que dessinés : les vraies pièces restent dans l'armure, rien ne peut se perdre. Entre une station et un joueur, chacun est une vraie pièce.
- « Attaque » sans autre précision reste au pilotage à distance quand on pilote la Mark 42.
- La valise dure 62 tics, un peu plus de trois secondes.
- Un ordre donné sans station libre laisse l'armure en garde là où elle finit.
- Films : scènes `station:films`, `suitup:films`, `autonomous:films`, `guard:films`, `branches:iron` et `branches:legion_films`, avec `MCU_GIF=1`.

## Décidé avec l'auteur
- Le nouvel élément se fait dans un **accélérateur** alimenté en courant, plus sur un établi.
- Les armures **dès la Mark VII** se rangent en station de charge, s'appellent à distance et partent seules : VII, VIII, IX, X, 39, 42, 43, 45, 46, 47. La Hulkbuster (Veronica) et les nanites (50, 85) gardent leur fonctionnement.
- **Toutes les machines Stark** demandent du courant : portique, compresseur d'oxygène, station de charge, accélérateur.
- Une armure envoyée protéger quelqu'un **se referme sur lui sans demander**.
- **Le protégé a les armes et le vol** de l'armure. Batterie vide : elle l'éjecte, pour ne jamais le bloquer. S'il en sort et qu'il reste de la batterie, elle retourne seule à sa station.
- Les stations servent de **parking** aux armures que personne ne porte. **Seul le propriétaire** peut laisser une armure où elle est, et demander à JARVIS de la remettre à sa station.
- Les porte-armures ne répondent plus aux appels : la station les remplace.

## 1. Le courant
- FE au sens de Fabric : bibliothèque `teamreborn:energy:5.0.0`, incluse dans le `.jar`. Tout bloc passe par `EnergyStorage.SIDED`. Aucune énergie propre au mod.
- **Générateur Arc** (`arc_generator`) : reçoit un réacteur, comme le Moteur Arc (mêmes gestes, même palladium, même arrêt par redstone). Il pousse son courant dans les blocs voisins. Le palladium ne brûle que si quelqu'un prend le courant.

| Réacteur | Production | Un lingot de palladium |
|---|---|---|
| Palladium | 40 FE/tic | 10 min |
| Perfectionné | 120 FE/tic | 20 min |
| Nouvel élément | 480 FE/tic | aucun |
| Nanotechnologique | 1 920 FE/tic | aucun |

- **Câble** (`stark_cable`) : se relie de lui-même aux six côtés, à tout bloc qui a du courant. Il ne garde rien : ce qu'on y pousse est réparti aussitôt entre les receveurs du réseau, 2 000 FE/tic au plus par réseau. Le réseau est mis en cache et refait quand un câble ou un voisin change ; jamais de tronçon chargé pour lui. Deux réseaux reliés par une machine ne bouclent pas.

## 2. Moteur et générateur : voir le réacteur
Une seule famille de modèles, dans `tools/gen_arc_motor.py`.
- La face du réacteur devient un **logement** : large collerette d'acier en saillie, creux de trois pixels, quatre griffes de cuivre aux coins, anneau clair autour du trou. Vide, on voit le creux, les contacts et un liseré orange ; il ne ressemble à aucune autre face.
- Le réacteur occupe presque toute la face (échelle 1 au lieu de 0,74) et dépasse un peu. En marche, le liseré passe au bleu.
- Moteur : arbre d'un côté, logement de l'autre. Générateur : socle plus massif, logement devant, vers le joueur à la pose ; prises de cuivre sur les autres côtés.
- Viser le logement avec un réacteur en main affiche où il ira (contour en surbrillance de la face).

## 3. Machines
- **Portique** : réserve de 20 000 FE, 2 000 par pièce posée. Sans courant il ne monte rien et le dit. **Retirer une armure ou le réacteur reste toujours possible et gratuit.** Pour débuter, un premier réacteur au palladium, un générateur et un lingot suffisent.
- **Compresseur d'oxygène** : 20 FE/tic en marche, réserve de 4 000.
- **Accélérateur de particules** (`particle_accelerator`) : anneau posé sur un socle, un seul bloc. On y met un lingot de vibranium et quatre diamants ; il prend jusqu'à 200 FE/tic, 200 000 en tout, et le faisceau tourne de plus en plus vite. Il en sort le **nouvel élément** (`new_element`), triangle lumineux. Coupé de courant, il garde son avance.
- **Réacteur au nouvel élément** : réacteur perfectionné au centre, nouvel élément au-dessus, vibranium au-dessous, or-titane sur les côtés. L'ancienne recette disparaît ; les réacteurs déjà faits restent bons.
- Un conseil d'aide dit où trouver la suite, sur le réacteur perfectionné et l'accélérateur.

## 4. Station de charge et charge des armures
- La charge est un composant du **plastron** (`suit_charge`), 200 000 FE. Il suit l'objet partout. Absent, l'armure est pleine : les mondes existants ne perdent rien.
- **Station** (`suit_station`) : remplace le porte-armure. L'armure s'y tient debout et visible, un anneau et une jauge montrent sa charge. Réserve de 20 000 FE, jusqu'à 400 FE/tic vers l'armure. Clic droit avec une pièce : la poser ; main vide : entrer dedans si elle est complète ; accroupi, main vide : reprendre une pièce. Armure portée et station vide : on y recule et elle s'y range. Elle appartient à qui l'a posée.
- Portée par son propriétaire, l'armure marche comme avant sur son réacteur, et se recharge lentement (5 FE/tic).

| Seule, l'armure dépense | FE |
|---|---|
| garde immobile | 1/tic |
| vol | 20/tic |
| combat | 10/tic, plus 200 par tir |
| portée par un protégé | 10/tic, plus 50 par point d'énergie que coûtent ses armes et son vol |
| appel | 1 000, plus 10 par bloc |

- **À zéro**, elle se pose, s'éteint et attend ; son propriétaire peut toujours y entrer ou la ramasser. Un protégé en est **éjecté**, prévenu à 20 % et à 5 %, et sans dégâts de chute s'il volait ; l'armure vide reste là, et le rapport des lunettes dit où.
- Une armure sans assez de charge ne répond pas à l'appel ; JARVIS dit pourquoi. Le rapport des lunettes montre la charge.
- **À distance** : les stations d'un joueur sont retenues par monde (`SavedData`). L'armure appelée quitte sa station où qu'elle soit dans la même dimension, puis arrive du ciel. La station n'est chargée que le temps d'en sortir les pièces. Une armure n'existe jamais deux fois, même si le serveur s'arrête entre-temps.

## 5. Armures autonomes
- `SuitDefinition.isAutonomous()` dit lesquelles. Les Mark VIII, IX et X passent de `STATION_ONLY` à `WALK_IN` : elles s'ouvrent, sans sceau ni portique. Celles déjà accrochées à un portique se reprennent à la main. La VII garde son pod et ses bracelets, et sait aussi s'ouvrir.
- `SuitSentry` apprend à **voler** : elle décolle, contourne, se pose. Ses tirs partent des paumes.
- Chaque armure garde son propriétaire, même portée par un autre.
- **Armures en morceaux** (Mark 42 aujourd'hui, par une propriété de `SuitDefinition`) : chaque morceau se déplace seul, pour l'appel comme pour tout trajet (demandé par l'auteur). Elle quitte sa station et y revient morceau par morceau ; un casque ou un bras s'appelle seul, de n'importe où dans la dimension (tâche 4). En mode autonome, elle se sépare pour un long trajet, pour contourner un obstacle ou passer par une ouverture trop étroite pour elle entière, et se rassemble avant de se battre ou de monter la garde (tâche 5). Un morceau n'est jamais perdu ni en double.

### Animations (exigence de l'auteur : toute arrivée et tout vol est animé)
- **Armure entière** : genoux fléchis puis poussée au départ ; corps penché dans le sens du vol ; freinage buste en arrière, bras ouverts, flammes aux paumes et aux semelles ; réception genoux pliés, poussière, puis elle se redresse.
- **Morceaux** : départs décalés, trajectoire courbe, chacun s'oriente vers sa place, ralentit, puis s'enclenche avec un déclic et une étincelle, sur un joueur, une autre personne ou une station.
- **En mode autonome** : vol stationnaire vivant, virages inclinés, bras tendu vers la cible pour tirer, visée de la tête, ouverture et fermeture sur la personne protégée, éjection, retour. À batterie vide, elle descend et s'éteint, elle ne se fige pas.
- **Partout** : mouvements interpolés entre deux tics, départs et arrêts adoucis, aucun saut quand une entité en remplace une autre. Chaque mouvement est montré à l'auteur en GIF, à vitesse réelle, une image par tic (`MCU_GIF=1`).

### Enfiler une pièce (demandé par l'auteur le 28 décembre 2026)
Aujourd'hui une pièce arrive 55 % trop grande et rétrécit sur le corps (`SuitArmorRenderer.piece`, reprise par `StandingSuit.submitPart`), et un morceau en vol grandit au départ (`FlyingSuitPiece.size`). Les deux disparaissent : **une pièce garde toujours sa taille réelle**, elle **s'ouvre** pour laisser entrer le corps, puis se referme.
- **Casque** : la visière se lève et l'arrière s'écarte ; il descend sur la tête, l'arrière se referme, la visière tombe en dernier.
- **Torse** : il s'ouvre en deux battants, arrive du côté ouvert, se plaque, les battants se ferment ; le réacteur s'allume à la fin.
- **Bras, gants, jambes, bottes** : une coque s'ouvre sur sa charnière, le membre y entre, elle se referme ; les bottes par le dessous.
- **Déroulé** : freinage, ouverture en approche, mise en place, fermeture plaque par plaque, déclic et étincelle au contact, lampes qui clignotent puis restent allumées. Retirer une pièce rejoue l'inverse.
- **Où** : morceaux de la Mark 42 (joueur, personne protégée, station), pièces mises à la main ou par le pod, le portique (dont la coque, elle aussi, s'agrandit), et l'armure dans laquelle on entre. Les nanites gardent leur coulée. En première personne, le bras se ferme de la même façon.
- **Comment** : la découpe de `SuitModelLoader.loadOpen` et `OpenSuitModel` sert déjà aux armures où l'on entre ; elle s'étend à toutes les armures Stark à plaques et à chaque morceau seul (gant et bras séparés). Une seule suite de temps, sans type Minecraft et testée, pour le vol et pour le corps : aucun saut quand l'un remplace l'autre.
- **GIF des visières** (demandé par l'auteur) : gros plan de la visière qui se ferme et s'ouvre sur plusieurs armures aux casques différents, par exemple Mark III, V, VII, 42, 46 et Hulkbuster, avec les yeux qui s'allument.

### La valise de la Mark V, comme à Monaco (demandé par l'auteur le 28 décembre 2026)
Aujourd'hui `SuitCarrier` ouvre la valise au sol et quatre pièces en sautent (`FlyingSuitPiece`), comme pour le pod. La Mark V a désormais **sa propre animation** : aucune pièce ne vole, la valise **devient** l'armure. Environ trois secondes. Déroulé donné par l'auteur, d'après le film :
1. **Le pied** : la valise est au sol, il l'enclenche du pied ; une partie s'accroche à ce pied.
2. **Levée** : il soulève la valise et la **plaque sur son torse** ; elle devient le plastron, le réacteur s'allume.
3. **Bras écartés**, puis tout se déplie en même temps depuis **deux départs** :
   - **le pied** pour la partie basse : la botte, la jambe, puis le bassin et l'autre jambe jusqu'à sa botte (la façon de gagner l'autre jambe est notre choix) ;
   - **le torse** pour la partie haute : épaules et dos, bras, gants.
4. **Casque** en dernier : il se déplie depuis le col, la visière tombe, les yeux s'allument.
- **Plaques** : à leur taille réelle, elles glissent et basculent les unes après les autres, avec des cliquetis qui s'accélèrent. Rangement : l'inverse, jusqu'à la valise en main.
- **En jeu** : le joueur ne marche pas pendant la séquence, sa vue reste libre ; vue à la première personne (valise levée contre soi, plaques qui gagnent les bras, visière qui tombe) et vue par les autres joueurs. Les vraies pièces restent tenues par `SuitCarrier` jusqu'à leur mise en place : mort, déconnexion ou changement de dimension n'en perd ni n'en double aucune.
- Le pod de la Mark VII et du Hulkbuster gardent leur façon de faire.

## 6. Ordres
| Ordre | Exemple | Effet |
|---|---|---|
| Attaquer | « envoie la Mark 43 affronter ma cible » | l'armure va combattre qui l'on regarde, jusqu'à sa mort, un autre ordre ou la fin de sa charge, puis rentre |
| Protéger en drone | « protège-le », « envoie la Mark 7 protéger Steve » | elle suit la personne et tire sur ce qui l'attaque |
| Protéger en l'enfilant | « mets-le dans la Mark 46 », « enferme Steve dans la Mark 46 » | elle vole jusqu'au joueur et se referme sur lui |
| Ranger | « renvoie la Mark 43 à sa station » | elle rentre à sa station : ordre du propriétaire seul |

- La personne est celle que l'on nomme (à l'écrit) ou, sinon, celle que l'on **regarde** : le micro ne connaît pas les noms des joueurs. Sans armure nommée : la plus chargée parmi les plus proches.
- Contre un joueur : règles de `Combat.canHit`, et toujours deux tirs par ordre. Jamais contre son maître ni celui qu'elle protège.
- **Protéger en l'enfilant, avec une armure en morceaux** : elle ne se rassemble pas d'abord, chaque morceau vole jusqu'à la personne et se pose sur elle, un par un (demandé par l'auteur). Chacun protège dès qu'il est en place ; les armes et le vol viennent avec les morceaux qui les portent, comme pour le propriétaire. À la sortie, à zéro de batterie, si la personne meurt, se déconnecte ou change de dimension, tous repartent, ceux en vol compris, vers la station ou selon la règle de l'éjection. `FlyingSuitPiece` distingue alors le propriétaire de celui qui la reçoit.
- **Le protégé** n'a pas besoin de réacteur ni de la voie Iron Man : tant qu'il porte l'armure, il en a les armes et le vol, payés par la batterie de l'armure et non par la réserve d'un réacteur. Il n'y gagne ni compétence, ni expérience Iron Man, ni pouvoir gardé après. Il sort quand il veut avec **B**. Ses propres pièces d'armure vont dans son inventaire et lui sont remises à la sortie. Déjà dans une armure Stark, transformé en Hulk ou en géant : elle le protège en drone à la place, et on le dit.
- **Sa station** : la dernière où elle s'est rangée si elle est libre, sinon la station libre la plus proche de son propriétaire dans la dimension. Sans station libre, elle reste sur place, en garde, et le propriétaire est prévenu.
- **En sortant** : un protégé la renvoie toujours à sa station ; le propriétaire la laisse où elle est, en garde, jusqu'à ce qu'il demande de la ranger.
- Mort, déconnexion ou changement de dimension du protégé : l'armure se détache et rentre à sa station ; elle n'est ni perdue ni gardée par lui.

## Avec les autres versions
Ce travail est la **1.10.2**, posé sur la 1.10.0. La 1.10.1 (Thor, arts mystiques) avance à part : `src/main/generated` se régénère après la fusion au lieu de se corriger à la main.

Décidé avec l'auteur le 28 décembre 2026 : les **deux branches d'Iron Man** (Artilleur et Protocole Légion, [plan](2026-12-28-devenir-un-heros.md)) sortent de la 1.10.1 et se font **ici, une fois la 1.10.1 terminée**. Le Protocole Légion se pose sur `SuitSentry`, la batterie et les stations de ce plan : armures en garde qui suivent, renforts, deux armures à la fois. Le numéro de version des branches de Black Panther, Spider-Man et Ant-Man, prévues en 1.10.2, est à revoir : la 1.10.3 est prise par le réacteur dans l'armure et la 1.10.4 par les gestes de vol et de lancer, donc 1.10.5 au plus tôt.

## Tâches
1. Bibliothèque, `StarkPower`, câbles, générateur (modèle provisoire). Tests : réseau, boucle, limite.
2. Modèles du moteur, du générateur et du câble (après 1).
3. Portique et compresseur alimentés, accélérateur, nouvel élément (après 1).
4. Charge, station, stations retenues, appel à distance (après 1).
5. Mark VII à X autonomes, vol, dépense (après 9).
6. Ordres et protégés (après 5).
7. Scènes `energy`, `station`, `guard`, duo `guard`, scènes du portique rejouées avec du courant, README et documents (à la fin). À ce moment, **tous les GIF sont refaits sur la version finale fusionnée** et montrés ensemble à l'auteur, sur une seule page (demandé le 28 décembre 2026).
8. Arbre d'Iron Man, Artilleur et Protocole Légion (après 6 ; la 1.10.1 est fusionnée) : d'abord le point de conception ci-dessous, validé par l'auteur, puis le code.
9. Pièces qui s'ouvrent pour s'enfiler, sans grossissement (après 4, avant 5 et 6, qui s'en servent).
10. Valise de la Mark V : animation propre, comme dans le film (après 9). GIF en vue extérieure et à la première personne.

## Arbre d'Iron Man
Départ : [le document de la 1.10.1](2026-12-28-iron-man-branches.md) (règles, valeurs, pièges, textes, endroits du code). Il a été écrit sans les armures autonomes ; à trancher :
- **Renforts** : le document fait venir des copies sans butin, faute de mieux. Nos armures partent vraiment de leur station, avec leur batterie : envoyer la vraie, qui rentre ensuite se ranger. Les pièges 1 et 2 (copies) tombent alors ; les pièges 3 et 4 (Hulkbuster, armure postée) restent.
- **Ce que tout le monde a, ce que donne la Légion** : les ordres à JARVIS (attaquer, protéger, rentrer) valent pour une armure à la fois et ne demandent aucune branche. La Légion apporte le nombre, l'escorte et la solidité.
- **Combien d'armures** : le document s'arrête à deux. Voir si l'Iron Legion en mérite davantage, selon la batterie et le nombre de stations.
- **Batterie** : dire si une compétence la ménage (vol, combat, garde), et laquelle elle remplace.
- **Le tronc** : 18 points, plus 12 pour une branche, font 30. À revoir en entier : appel d'armure, marteau-piqueur, efficacité.
- **Des niveaux en plus si l'arbre le demande** (décidé par l'auteur le 28 décembre 2026) : le niveau maximal peut monter, voie par voie, seulement là où c'est nécessaire. Dans le code, `HeroProgress.MAX_LEVEL` devient un maximum par voie, 30 par défaut (cinq usages, tous dans `HeroProgress`). La courbe ne change pas, et ne s'adoucit pas : plus le niveau est haut, plus il est normal que ce soit long (auteur). 17 400 points d'expérience au niveau 30, 23 800 au 35, 31 200 au 40. `Mastery` et la forme astrale restent bornées au niveau 20. Règle gardée : au maximum, un tronc et une branche se finissent, jamais les deux branches ; le test et la scène `branches` vérifient alors le maximum de chaque voie.
- **Sauvegardes** : ne pas changer les identifiants des compétences déjà achetées ; rendre les points de celles qui disparaissent.

### Arbre validé par l'auteur le 28 décembre 2026
- **Le tronc ne change pas** : 18 points, mêmes identifiants, rien à rembourser. Les ordres à JARVIS y sont gratuits, pour **une armure à la fois**.
- **Maximum de la voie Iron Man : niveau 35** (23 800 points d'expérience), les autres voies restent à 30. Tronc 18 + branche 17 = 35.
- Chaque branche gagne une cinquième compétence, au niveau 30, pour 5 points.

| Niveau, coût | Artilleur | Protocole Légion |
|---|---|---|
| 8, 2 pts | **Artilleur** : +20 % de dégâts au-dessus de 60 % de chaleur ; elle redescend alors moins vite | **Protocole Légion** : deux armures sous vos ordres à la fois ; en garde, elles vous escortent et tirent plus fort (7 au lieu de 5) ; vos propres dégâts −10 % |
| 12, 3 pts | **Barrage** : maintenir verrouille jusqu'à six cibles, relâcher tire douze micro-missiles | **Renforts** : une touche, les deux armures les plus chargées quittent leur station, combattent 30 s, puis rentrent se ranger |
| 14 à 16, 3 × 1 pt | **Refroidissement rapide** : +8 % par rang | **Blindage de garde** : par rang, 15 % de dégâts en moins et 10 % de batterie économisée |
| 20, 4 pts | **Unibeam perforant** : traverse les murs sans les casser | **Escadrille** : quatre armures au lieu de deux, pour les ordres comme pour Renforts |
| 30, 5 pts | **Feu à volonté** : 6 s, toutes les armes tirent ensemble sans chauffer, puis surchauffe complète. Recharge 2 min | **Iron Legion** : toutes les armures chargées des stations arrivent, huit au plus, 45 s ; chacune prend une cible ou couvre un allié menacé. Recharge 5 min |

- Ce sont les **vraies** armures, avec leur batterie : une armure vide ne part pas, une armure détruite l'est vraiment. Aucune copie.
- Hulkbuster, armure portée et armure postée exprès ne sont jamais appelées.
- Règles du document de départ gardées : aucun bloc abîmé, alliés épargnés, moitié moins de dégâts contre un joueur.
- Valeurs à régler en jeu.

## Un réacteur dans l'armure (version 1.10.3)
Demandé par l'auteur le 28 décembre 2026.

### Quelles armures, quels gestes
- Tout **plastron** d'Iron Man (côté torse quand il se sépare), avec ou sans batterie. Pas les nanites (50, 85), qui dépendent du réacteur du joueur, ni la Hulkbuster.
- **Dans l'inventaire**, comme un sac : réacteur au curseur, clic droit sur le plastron, il s'y pose et rend celui qui y était ; curseur vide, clic droit, il ressort. **Sur une armure debout ou en station**, son propriétaire clique avec le réacteur en main. Une armure prêtée refuse.
- Le réacteur suit le plastron partout : porté, rangé, en vol, en station, en morceaux, dans la valise, à terre. Jamais perdu ni doublé.
- L'infobulle du plastron le nomme, avec ce qu'il rend. Sur la poitrine, on voit celui de l'armure ; sans lui, celui du joueur, comme avant.

### Le meilleur des deux
- Armure portée, le **meilleur** réacteur compte pour l'énergie, les armes, la chaleur et la batterie ; jamais la somme. Les cellules du joueur (`ReactorCells`) ne comptent qu'avec le sien.
- Les **nanites** demandent toujours le réacteur nanotechnologique dans la poitrine du joueur.
- Le réacteur change ce que tout coûte, pas la jauge : enfiler ou retirer l'armure ne donne pas d'énergie.

### La batterie
| Réacteur | Rendu à la batterie |
|---|---|
| Palladium | 2 FE/tic |
| Perfectionné | 5 FE/tic |
| Nouvel élément | 12 FE/tic |
| Nanotechnologique | 25 FE/tic |

- En permanence : en garde, en vol, au combat, en station, portée, prêtée. Garde 1, combat 10, vol 20 : le premier tient la garde, le troisième le combat, le dernier le vol. Dans un coffre ou l'inventaire, rien.
- Porté par son propriétaire, le meilleur des deux réacteurs donne son débit, jamais moins que les 5 FE/tic d'aujourd'hui avec le sien.
- **Pas de palladium à remettre** : celui de la poitrine n'en demande pas non plus.
- Éteinte, une armure qui a un réacteur se rallume seule à 10 % et reprend la garde là où elle est.

### La voie Iron Man
- Pour qui l'a **déjà suivie**, porter un plastron qui a son réacteur la rouvre tant qu'on le porte, et on peut alors retirer le sien ; comme Tony après Iron Man 3. Niveau, expérience et compétences reviennent avec elle. Qui ne l'a jamais suivie ne la gagne pas ainsi, et un pouvoir incompatible pris depuis la garde fermée.
- Son propre réacteur retiré, enlever le plastron la referme aussitôt, sans rien effacer.
- Un protégé tient plus longtemps, avec les armes à la force du réacteur de l'armure, toujours sans la voie.

## Plus tard : les plafonds
Les armures qui volent seules traversent les plafonds. Accepté par l'auteur le 28 décembre 2026 pour cette version ; les bloquer ou non sera décidé plus tard.

## Vérifier
- Aucune armure perdue ni doublée : appel puis arrêt, station cassée pendant l'appel, protégé qui meurt ou se déconnecte.
- Tests d'ordres : « attaque » du pilotage à distance (Mark 42) ne prend pas la place du nouvel ordre, et inversement.
- À deux : protégé qui sort, armure qui le suit, station vue par l'autre.
- Montrer les captures du moteur, du générateur, de la station et de l'accélérateur à l'auteur avant de publier.

## Publier (décidé par l'auteur le 28 décembre 2026)
- Tout s'enchaîne sans nouvelle validation : tâches, GIF refaits sur la version finale, fusion dans `master`, version 1.10.2.
- L'auteur regarde le résultat avec les images jointes à la version, annoncées sur Discord : y joindre les GIF des animations, pas seulement des captures. Ce qui est à reprendre le sera ensuite.
- La branche est poussée au fil des tâches acceptées.
