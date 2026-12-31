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

## 7. Ordre
Les stations et JARVIS d'abord (la plateforme s'en sert aussitôt), puis l'anneau et son animation, puis scènes, captures et GIF.
