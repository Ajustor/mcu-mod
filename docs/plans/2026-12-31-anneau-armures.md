# 1.11.2 : l'anneau de la tour Stark et les stations qui servent de supports

Demandé par l'auteur le 31 décembre 2026. À faire après la 1.11.1, avant la 1.12.

## Ce que l'auteur a décidé
- Un **anneau** qui enfile et retire l'armure pendant que l'on marche, comme sur la terrasse de la tour Stark dans le premier film Avengers.
- Il prend **les mêmes armures que la plateforme d'enfilage** : Mark I à VI.
- La plateforme **et** l'anneau rangent les armures dans des **supports**, au lieu de les garder. Ces supports sont les **stations de charge** d'aujourd'hui : pas de nouveau bloc.
- Pour en mettre une, on demande à **JARVIS** de la préparer à tel ou tel emplacement.
- Arriver dans une armure met tout seul l'anneau **en mode retrait**.

## 1. L'anneau
- Une passerelle au sol, 3 blocs sur 9, un anneau de métal sur deux rails, des bras à l'intérieur. Elle se pose et se rend comme la plateforme.
- On entre par un bout et l'on avance : l'anneau suit la marche, chaque pièce a sa place sur le trajet. On s'arrête, il s'arrête.
- **Avec une armure** : retrait, gratuit, sans clic. **Sans armure, une armure préparée** : pose, 2 000 FE par pièce. **Sinon** : rien, on passe.
- Accroupi : on traverse sans rien déclencher.
- Demi-tour, sortie de côté, blessure, déconnexion : chaque pièce est sur le joueur ou dans la machine, jamais perdue ni en double.
- Une personne à la fois ; les autres voient la même chose.

## 2. Les supports : les stations de charge
- La station de charge accepte aussi les armures de la plateforme, en plus des armures autonomes. On y accroche et reprend les pièces comme aujourd'hui.
- Elle les **répare** comme les autres (coffre d'alliage à côté). Elles n'ont pas de batterie : rien à recharger.
- Ces armures-là ne volent pas seules : ni **B**, ni attaque, ni garde, ni Légion, ni sortie à pied. Tout ce qui demande une armure autonome (`isAutonomous`) les ignore ; à vérifier endroit par endroit, avec un test pour chacun.
- Une armure retirée descend dans le sol de la machine et remonte dans une station libre de la même base : la sienne d'abord, sinon la première. Rien ne traverse les murs sous les yeux de quelqu'un.
- Une station réservée à une armure sortie n'est pas libre.
- Aucune station libre ou reliée : la machine la garde, comme la plateforme aujourd'hui, et JARVIS le dit.
- Les stations et plateformes déjà posées continuent de marcher sans rien changer.

## 3. JARVIS
- « Prépare la Mark VI », « prépare la Mark III sur la terrasse » : l'armure quitte sa station et monte dans la machine nommée. La plateforme et l'anneau reçoivent un nom, comme les relais et les capteurs. Sans nom : la plus proche.
- Il répond si l'armure n'est dans aucune station, si elle est incomplète, si la machine est prise ou manque de courant, si le nom est inconnu.
- Préparer une autre armure renvoie d'abord la première à sa station.
- Mêmes droits qu'aujourd'hui : seulement ses propres armures.

## 4. Trois corrections demandées par l'auteur
Faites, et sorties dès la 1.11.1 : elles étaient petites.
- **Réacteur à 0** : on ne vole plus. En l'air, l'armure s'éteint et l'on tombe.
- **Mark I sans JARVIS** : ni voix, ni ordres, ni affichage sur la visière. Elle a été faite dans une grotte.
- **Casque de la Mark I** : il s'ouvre, comme ceux des premières armures ; il ne disparaît plus en entier.

## 5. Les bras du Docteur Octopus
- **Se soulever : double espace**, comme pour voler avec les autres héros ; encore double espace pour redescendre. Plus de touche pour cela.
- **V**, ainsi libérée, **range les bras** dans le harnais, ou les ressort, avec une vraie animation. Pas de nouvelle touche.
- Rangés, on ne les voit plus, seul reste le harnais sur le dos ; ils ne protègent ni ne creusent plus. Frapper, saisir ou se soulever les ressort.

## 6. Frapper à main nue dans une armure d'Iron Man
Validé par l'auteur. Aujourd'hui, seule la Hulkbuster frappe plus fort qu'une main nue.

| Armure | Dégâts en plus |
|---|---|
| Mark I à VI | +4 |
| Mark VII et suivantes | +6, avec un peu de recul |
| Hulkbuster | +9, comme aujourd'hui |

- À main nue seulement : ni épée, ni hache, ni autre arme.
- Réacteur à 0 : plus de bonus.
- Il faut le plastron et de quoi frapper avec : pour une armure par parties, le bras droit ou son gant.
- Avec un autre pouvoir qui frappe déjà plus fort, le plus grand des deux compte, ils ne s'ajoutent pas.

## 7. Les réacteurs : les armures se vident trop vite
Demandé par l'auteur le 31 décembre 2026 : « actuellement c'est inutilisable, les armures se vident trop vite ».

Les chiffres de la 1.11.1, sans cellules ni compétences, lus dans le code :

| Réacteur | Vol continu, Mark I à VI | Vol continu, Mark VII à X | Batterie d'une armure portée, de 0 à 100 % |
|---|---|---|---|
| Palladium | 1 min 23 | 2 min 19 | 33 min |
| Mark II | 1 min 52 | 3 min 08 | 33 min |
| Nouvel élément | 2 min 30 | 4 min 10 | 14 min |
| Nanotech | 3 min 28 | 5 min 47 | 7 min |

- **Armure portée** : la jauge met 8 min 20 à se remplir au sol, quel que soit le réacteur, et rien ne revient en vol. Sans armure : 33 secondes.
- **Armure qui agit seule** : 8 min 20 de vol, moins si elle tire (200 FE par tir). Une station la remplit en 25 secondes si le courant suit.
- Où cela se règle : `ReactorCells` (`RESERVE`, `WORN`, `refill`), `HoverFlight.ARC_PER_TICK`, `StarkPower` (`regain`, `SUIT_FLIGHT`, `SUIT_SHOT`).

**À atteindre.** L'auteur a jugé trop courtes les premières durées proposées (6, 10 et 20 min de vol) et a demandé de les augmenter encore :

| Réacteur | Vol continu, Mark VII à X | Vol continu, Mark I à VI | Jauge pleine au sol, armure portée |
|---|---|---|---|
| Palladium | 15 min | 8 min | 1 min |
| Mark II | 30 min | 15 min | 40 s |
| Nouvel élément | 1 h | 30 min | 25 s |
| Nanotech | sans limite | sans limite | 15 s |

- Ces durées comptent la recharge en vol, plus lente qu'au sol.
- Armures autonomes : 40 min de vol au lieu de 8 min 20, et un tir coûte cinq fois moins. Batterie d'une armure portée pleine en 10 min au palladium, 1 min au nanotech.
- **Le levier principal est la puissance des réacteurs**, demandé par l'auteur : plutôt que de baisser les coûts un par un, chaque réacteur donne plus (`ArcReactor.output`). Tout ce qu'il alimente en profite, le vol comme les armes. Points de départ, à régler en jeu :

| Réacteur | Puissance en 1.11.1 | En 1.11.2 |
|---|---|---|
| Palladium | 1 | 3 |
| Mark II | 1,35 | 5 |
| Nouvel élément | 1,8 | 10 |
| Nanotech | 2,5 | 20 |

- La recharge en vol complète, pour atteindre les durées du tableau du dessus.
- La chaleur des armes ne change pas : c'est elle qui limite un combat.
- Des tests fixent ces durées.

## 8. Immersive VFX : portails et armures
Demandé par l'auteur le 31 décembre 2026 : beaucoup de défauts d'affichage avec ce mod (2.4.0). À reproduire en jeu avec ses réglages, puis à corriger de notre côté, sans rien copier de ce mod (tous droits réservés).
- Piste : il garde une seule projection, une seule profondeur et une seule ombre pour toute l'image, alors qu'un portail dessine un second monde dans la même image.
- Fini quand les portails et les armures, ouvertes et fermées, sont bons avec et sans lui, sous Sodium.

## 9. Ordre
Les stations et JARVIS d'abord (la plateforme s'en sert aussitôt), puis l'anneau et son animation, puis scènes, captures et GIF.
