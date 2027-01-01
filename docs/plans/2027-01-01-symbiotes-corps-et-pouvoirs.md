# 1.13.5 : les symbiotes, un corps et des pouvoirs

Écrit le 1er janvier 2027. **Accepté par l’auteur le même jour.** [Plan de réalisation](2027-01-01-symbiotes-realisation.md). Suite de la [1.13.4](2027-01-01-wanda-hawkeye-symbiotes.md).

« Décidé » : choisi par l'auteur. « Proposé » : choix de conception, à corriger si besoin.

## Pourquoi
Le symbiote actuel est une texture sur le corps du joueur et quelques bonus passifs. L'auteur veut refaire son apparence et lui donner de vraies capacités, sur une base qui ouvrira la voie aux armures symbiotiques d'Iron Man.

## Buts
- On reconnaît Venom et Carnage à leur silhouette, pas seulement à leur couleur.
- Symbiote sorti, on joue autrement : cinq pouvoirs à lui.
- Ajouter une souche (une armure symbiotique, plus tard) ne demande pas de réécrire ce système.

## Hors de ce chantier
- Les armures symbiotiques elles-mêmes. Ce sera celle de Superior Iron Man (décision de l'auteur, 1er janvier 2027) : une armure à part, pas un symbiote par-dessus une Mark.
- Jouer Carnage : il reste un boss.
- Une voie, des niveaux ou un arbre de compétences pour le symbiote : il reste un compagnon.

## Ce qui en ferait un échec
- Perdre ou mélanger les touches choisies par le joueur.
- Un symbiote qui prend les touches sans qu'on l'ait demandé.
- Une armure qui dépasse à travers le corps.
- Des pointes ou des tentacules encore faits de particules.

## Approches
1. **Un corps symbiotique commun, avec des souches** (décidé). Modèle en volume, tentacules articulés, pouvoirs rattachés à la souche. Le plus long des choix réalistes.
2. Des volumes ajoutés à la peau actuelle. Plus rapide, mais garde la silhouette du joueur, et une partie serait à refaire pour les armures.
3. Une matière fluide calculée en direct. Lourde à afficher et loin du style de Minecraft.

## Entrer et sortir
- **Transformation** (décidé) : symbiote sorti, R G V Z B sont à lui ; rentré, le joueur retrouve ses réglages intacts.
- **U** le fait sortir et rentrer. Pour qui porte un symbiote, **accroupi + U** fait ce que U faisait : casque, masque de Crâne Rouge. Sans symbiote, U ne change pas.
- Il ne sort plus seul au combat. Attaqué sans l'avoir sorti, il le réclame dans le chat, de temps en temps.
- Affamé, il peut encore sortir seul pour chasser. Il paraît alors quelques secondes, **sans prendre les touches** (proposé).
- Il rentre seul quand sa faim tombe à zéro, à la mort, en spectateur ou en projection astrale.
- Impossible de le sortir dans une armure d'Iron Man, même incomplète (décision de l'auteur, 1er janvier 2027) ; en enfiler une le fait rentrer. U y ouvre le casque, sans s'accroupir. Les costumes ne gênent pas.
- Impossible de le sortir pendant une capacité maintenue, pendant l'enfilage d'une armure, ou tant que le feu ou le son l'étourdit. Un message dit pourquoi.
- En rejoignant un joueur, il sort une fois pour se montrer, sans prendre les touches, et un message indique U.

## Pouvoirs
Payés avec la faim (sur 100). Nombres proposés, à régler en jeu. Dégâts réduits de moitié entre joueurs, aucun bloc cassé, jamais un ami.

| Touche | Pouvoir | Effet | Faim | Recharge |
|---|---|---|---|---|
| R | Griffes | Deux coups de griffes (6), puis une lame (10, plus longue, en arc) si l'on enchaîne | 0 | 8 ticks |
| G | Tentacule | 16 blocs. Un ennemi : 4 de dégâts, ramené devant soi. Un bloc, un boss ou un ennemi massif : c'est le joueur qui est tiré vers lui | 3 | 30 ticks |
| V (tenu) | Bouclier | Un pan de matière devant soi : 70 % de dégâts en moins de face, tirs arrêtés, marche ralentie | 1,5 par seconde | 20 ticks |
| Z | Éruption | Des pointes sortent du corps : 10 de dégâts à 5 blocs, ennemis repoussés | 15 | 200 ticks |
| B | Dévorer | Un ennemi à 3 blocs et sous 30 % de sa vie : achevé, rend 6 de vie et nourrit comme une proie. Sur un boss ou un joueur : 6 de dégâts, sans achever ni nourrir | 0 | 100 ticks |

- Affamé (moins de 12), seuls R et B répondent, et R perd sa lame : il reste toujours un moyen de se nourrir.
- Les bonus passifs actuels (coups à mains nues, 20 % de dégâts en moins) ne valent que symbiote sorti. Le bouclier les remplace, ils ne s'additionnent pas.
- Il a faim plus vite dehors, comme aujourd'hui.
- Dévorer alors qu'il est plein compte comme un repas de trop : Carnage naît toujours ainsi.
- Feu, cloches, blocs musicaux et Warden : inchangés. Ils le font rentrer et rendent les touches aussitôt ; un pouvoir en cours s'arrête.

## Apparence
**Venom** : épaules et dos massifs, cou court, avant-bras épais, mains à griffes, mâchoire ouverte avec crocs en volume et langue animée, grands yeux blancs, emblème blanc. Peau noire, humide, à reflets bleutés.

**Carnage** : plus mince et nerveux, rouge veiné de noir, contour irrégulier, lames aux bras, tentacules courts qui remuent dans le dos.

**La masse** de la météorite : une flaque bombée d'où sortent des filaments ; elle se tend vers qui s'approche, puis saute.

**Mouvement**
- Sortie : la peau court depuis la poitrine, puis les volumes gonflent, et la mâchoire se ferme sur le visage en dernier. Rentrée : l'inverse. Environ une seconde ; les touches changent dès l'appui.
- Au repos : respiration, petits filaments. La mâchoire s'ouvre en attaquant et en dévorant.
- Chaque pouvoir a son geste, vu par tous. Tentacules, lames, bouclier et pointes sont de vrais volumes. Les attaques de Carnage (pointes, bras qui attire) aussi.
- Première personne : avant-bras et griffes, et chaque pouvoir part de la main visible.

**Par-dessus le reste**
- Une fois le corps recouvert, le costume dessous n'est plus dessiné ; pendant l'étalement, la peau passe par-dessus.
- Hulk : le corps suit sa taille. Bras d'Octopus, ailes et cape : ils restent visibles.
- Le costume porté garde sa protection ; seules ses touches sont prises.

## Construction
- **Souche** (`Strain`) : identifiant, modèle, textures, couleurs, pouvoirs par touche. Venom et Carnage pour commencer. `SymbioteBond` retient la souche ; une ancienne partie sans ce champ donne Venom.
- **État** : l'attachement booléen `COVERS` devient un état à trois valeurs, envoyé à tous : rentré, paraît seul, sorti. Seul « sorti » prend les touches.
- **Touches** : `InputRouter` reçoit une prise de contrôle, consultée par `resolve` avant tout le reste, accroupi compris. Elle n'écrit rien dans `HeroProgress`. L'écran K montre et modifie toujours les touches du héros ; la barre en jeu montre celles du symbiote.
- **Pouvoirs** : des `PlayerAbility` sans voie ni ressource ; ils lisent la faim (déjà connue du client de l'hôte) et la dépensent sur le serveur. Les nombres sont dans `SymbioteRules`, testés sans le jeu.
- **Modèles** : écrits dans `tools/`, comme le Hulk et les armures (`suit_models/*.json`), avec une mâchoire et une langue mobiles. Textures par `symbiote_bodies.py`.
- **Tentacules** (`Tendril`) : une chaîne effilée entre deux points, calculée par chaque client à partir du geste et de sa cible. Sans classe du jeu, testée à part. Elle sert à Venom, à Carnage et à la masse.
- **Pour les armures, plus tard** : une souche ne suppose ni l'œuf ni la faim dans son apparence ; rien d'autre n'est préparé d'avance.
- Une décision ancienne prévoyait les symbiotes sur `MovingMatter` : elle sert à répartir des nanites entre les pièces d'une armure. Elle ne sert pas ici et redeviendra utile aux armures symbiotiques (proposé).

## Vérifier
- **Sans le jeu** : nombres et seuils de faim ; prise de contrôle des touches, réglages retrouvés à l'identique ; forme des tentacules ; lecture d'une ancienne partie.
- **Scènes** : `symbiote` mise à jour (il ne sort plus seul), `symbiote:powers` (chaque pouvoir, ses limites, les faiblesses en plein pouvoir), `symbiote:look` (sortie, pouvoirs, Carnage, masse ; nu, en costume, en Hulk ; refus dans une Mark ; première et troisième personne).
- **À deux** : `duo:symbiote`, ce que l'autre voit et les dégâts entre joueurs.
- Scènes de touches et de casque déjà existantes à rejouer.
- Captures et films montrés à l'auteur avant la publication.

## Laissé au constructeur
Proportions exactes, sons (ceux du jeu d'abord), icônes des cinq pouvoirs, textes français et anglais, réglage fin des nombres.
