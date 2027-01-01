# 1.14 : les pouvoirs des Pierres, et Ultron Infini (*What If…?*, saison 1, épisodes 8 et 9)

Demandé par l'auteur le 1er janvier 2027 : pouvoir **devenir** cet Ultron-là. Rien n'est codé.

## Dans la série
Ultron entre dans le corps prévu pour Vision, la Pierre de l'Esprit au front. Il coupe Thanos en deux et prend ses cinq autres Pierres, qu'il porte dans le torse. Il vide l'univers, entend alors le Gardien, et le poursuit d'un univers à l'autre. Il est vaincu par un virus, l'esprit de Zola, porté par une flèche tirée dans son œil.

## Ce qui existe déjà
Le berceau et les corps de Vision et d'Ultron (`phase2/synth`), le lien neuronal qui y envoie l'esprit, les corps synthétiques qui ne craignent pas les Pierres, les six Pierres uniques et leurs pouvoirs, le plastron de la Mark 85 où on les sertit, le claquement de doigts, les drones d'Ultron, Titan, et l'arc de Hawkeye (1.13.1).

## 1. Le devenir
1. **Le corps** : on fabrique celui de Vision au berceau, comme aujourd'hui, puis on y envoie son esprit par le lien neuronal. La foudre n'est nécessaire que pour un Vision qui s'éveille seul (décidé par l'auteur, fait en 1.14.1). Le lien, une fois synchronisé, se porte comme équipement. Parti de son propre corps, on est Vision ; **parti du corps d'Ultron, on reste Ultron, dans le corps de Vision**, la Pierre de l'Esprit au front : c'est le début d'Ultron Infini.
2. **Les cinq autres Pierres** : on les sertit dans le torse, une par une, comme dans la Mark 85. Chacune ajoute son pouvoir et change l'allure : armure claire, cape, lance, six lumières dans la poitrine.
3. **Les six** : il s'éveille. Annonce à tout le monde, ciel qui vire au violet quelques secondes.

Les Pierres sont uniques : il n'y a donc qu'un Ultron Infini par monde, et il y a toujours moyen de les lui reprendre. Le vrai corps dort là où on l'a laissé et reste vulnérable, comme aujourd'hui.

## 2. Un panneau complet par Pierre, pour tous ceux qui s'en servent
Décidé par l'auteur : **la Pierre active se choisit comme une armure**, et chacune a son panneau complet.

- **V tenu** : la roue des Pierres, la même que celle des armures ; on continue de bouger, et relâcher sur une Pierre la rend active. **V bref** : revenir à la précédente.
- **R, G, B et Z** font ce que dit la Pierre active. La lumière du torse, du front et de la lance prend sa couleur, et l'affichage des touches change avec elle.
- **Z tenu** reste le retour dans son corps. **Le claquement de doigts** est au centre de la roue, avec les six, aux règles du Gant.
- Une Pierre pas encore sertie est grise sur la roue, et dit ce qui manque.

| Pierre | **R** | **G** | **B** | **Z** (bref) |
|---|---|---|---|---|
| **Esprit** (jaune) | Rayon du front, continu, qui traverse tout | Tous les monstres alentour obéissent | Légion : des sentinelles descendent | Onde qui étourdit : tous lâchent leur cible |
| **Puissance** (violet) | Poing de Puissance : rayon large | Lance chargée, explose et revient | Impact au sol, repousse en cercle | **Géant** vingt secondes, coups plus larges |
| **Espace** (bleu) | Saut là où l'on regarde | Deux portails | Attirer tout vers un point, puis relâcher | Exil : la cible est envoyée cent blocs plus loin |
| **Réalité** (rouge) | Éclats de matière qui suivent la cible | Monstres changés en créatures inoffensives | Mur de matière, qui s'efface seul | Doubles de soi qui trompent les ennemis |
| **Temps** (vert) | Ralentir une cible | Remonter dix secondes | Arrêter le temps autour de soi | Boucle : le dernier coup reçu n'a pas eu lieu |
| **Âme** (orange) | Arracher une âme : elle soigne et combat | Voir les vivants à travers les murs | Lien : les dégâts reçus passent à la cible | Moisson : soigne selon les vaincus récents |

Les six panneaux sont faits : Esprit, Puissance et Espace en 1.14.0, Réalité, Temps et Âme en 1.14.1 (durées acceptées par l'auteur).

**Pour tous** (décidé par l'auteur) : le Gant de l'Infini, la Mark 85, Vision (l'Esprit) et Ultron Infini ont la même roue et les mêmes panneaux, qui remplacent les deux pouvoirs d'aujourd'hui. Ce qui change d'un porteur à l'autre :
- **Le Gant** : chaque pouvoir remplit la jauge de surcharge, comme aujourd'hui ; les plus forts la remplissent plus.
- **La Mark 85** : pas de brûlure, mais de l'énergie de l'armure.
- **Vision et Ultron** : ni l'un ni l'autre. Ultron frappe plus fort, et ses effets portent plus loin.
- **Une Pierre tenue nue**, sans Gant : ses deux premiers pouvoirs seulement, et elle brûle. Chacun a sa recharge, et changer de Pierre ne la remet pas à zéro. Sur un boss : de gros dégâts, jamais la mort d'un coup, ni exil ni métamorphose.

Il vole, ne mange ni ne respire, et va dans l'espace sans vaisseau.

## Les arbres d'Ultron et de Vision
Décidé par l'auteur : **chacun a le sien, et il n'apparaît que dans le bon corps** ; de retour dans le sien, on ne voit plus ni l'arbre ni ses pouvoirs, mais rien n'est perdu.

Demandé par l'auteur le 1er janvier 2027. Aujourd'hui ni Ultron ni Vision n'ont d'arbre : trois pouvoirs fixes (`SynthAbilities` : rayon, magnétisme, légion) et le retour. Proposition, à montrer avant de coder :
- **Deux voies, `ultron` et `vision`**, chacune avec son niveau et son expérience, gagnés seulement dans ce corps.
- **Les trois pouvoirs d'aujourd'hui restent offerts d'entrée** : personne ne perd ce qu'il a déjà.
- **Ultron, trois branches** : *Arsenal* (rayon continu, double rayon, coups au corps à corps), *Essaim* (plus de sentinelles, ordres, explosion, passer d'un drone à l'autre à la mort du corps), *Métal* (attirer, jeter et broyer, bouclier de débris, réparation par le fer).
- **Aucune compétence ne mène d'un corps à l'autre** (décidé par l'auteur) : on ne devient pas Vision depuis l'arbre d'Ultron. Il faut fabriquer le corps de Vision, puis y envoyer son esprit.
- **Vision, trois branches** : *Pierre de l'Esprit* (rayon continu, apaiser, lire les intentions ; sans la Pierre au front, seul le rayon reste, affaibli), *Densité* (traverser plus loin, devenir très lourd pour frapper, passer la main à travers un ennemi), *Synthèse* (vol plus rapide, réparation, apparence humaine plus parfaite).

## Vivre en synthézoïde
Demandé par l'auteur le 1er janvier 2027 : **un vrai gameplay de synthézoïde** pour qui prend cette voie, pas un simple costume avec trois pouvoirs. Proposition :
- **Un corps de machine** : ni faim, ni air, ni poison, ni soins par la nourriture. À la place, une **énergie** qui baisse avec les pouvoirs et se recharge, pour Vision, au soleil **et par la Pierre de l'Esprit** (décidé par l'auteur : elle le nourrit sans cesse, de jour comme de nuit ; sans elle, il n'a que le soleil et sa réserve) ; pour Ultron, à un réacteur ou en buvant la redstone.
- **Il s'abîme et se répare** : sous la moitié de sa vie, plaques fendues et étincelles, pouvoirs plus lents. Il se répare avec du fer ou du vibranium, ou à son berceau. L'eau ne lui fait rien ; la foudre le surcharge, puis le sonne.
- **Il ne dort pas** (décidé par l'auteur) : il ne compte pas parmi les joueurs requis pour passer la nuit. Un lit lui sert encore de point de réapparition.
- **Branché à son serveur** (décidé par l'auteur) : ni casque ni lunettes pour parler à son assistant ; son propre serveur JARVIS l'entend où qu'il soit, tant que la base est chargée et alimentée.
- **Une vue à soi** : affichage propre à chaque corps (cibles, intégrité, énergie), vision de nuit, êtres vivants ou machines mis en évidence.
- **Se déplacer autrement** : vol sans élan, atterrissage en impact, traversée des murs pour Vision ; Ultron passe d'un corps à l'autre.
- **Le monde réagit** : les golems et les drones le prennent pour un des leurs, les villageois fuient Ultron et se méfient de Vision sans son apparence humaine.
- **Mourir** : Vision détruit, l'esprit rentre dans le vrai corps. Ultron, lui, **saute dans un autre de ses drones** s'il en reste un à portée.
- **Le vrai corps mort, on reste dans le corps synthétique** (décidé par l'auteur ; déjà le cas, `OwnBody.LOST` dans `SynthMind`). Le retour n'est plus possible, mais on peut toujours passer dans un autre corps fabriqué. Si le dernier corps est détruit, on meurt pour de bon et l'on réapparaît humain, avec ses voies.
- **Ce qu'on laisse** : pas d'armure, pas de Mjolnir pour Ultron, et le vrai corps reste à protéger.

## Des corps en attente, et les couleurs de *VisionQuest*
Demandé par l'auteur le 1er janvier 2027.
- **Des corps inactifs** : on en fabrique autant qu'on veut au berceau, **sans Pierre ni foudre**. Ils restent debout, éteints, là où on les pose, et gardent le nom qu'on leur donne.
- **S'y transporter** : par le lien neuronal devant le corps, ou, une fois synthézoïde, depuis une liste de ses corps (nom, lieu, intégrité). Celui qu'on quitte redevient inactif sur place, tel qu'on l'a laissé (`SynthMind.move` le fait déjà de près).
- **Sans Pierre, un corps sert quand même** : vol, force, densité et traversée des murs, avec l'énergie du soleil, **et le rayon du front** (décidé par l'auteur) : moins fort et plus coûteux, sans traverser ses cibles. Le panneau de l'Esprit demande la Pierre, qui est unique : on la porte d'un corps à l'autre.
- **Ils sont vulnérables** : un corps détruit est perdu. Détruit pendant qu'on est dedans, on rentre dans son vrai corps ; celui-ci mort, dans le corps inactif le plus proche.
- **Trois tenues pour Vision**, au choix dans son écran, sans effet sur les pouvoirs : **classique** ; **blanche** (tout blanc, plastron, ceinture, bottes et gantelets relevés d'or pâle) ; **finale de *VisionQuest*** (visage rouge, panneaux bleu-vert sombre, grand losange rouge sur la poitrine, cape dorée à motifs et col relevé). Un corps sans Pierre est blanc au départ. Dessins propres au mod ; les sources se contredisent sur la cape (jaune ou or) : à vérifier sur des images avant de dessiner.

## Vision sans sa Pierre
Décidé par l'auteur : dans le corps de Vision, **on peut retirer la Pierre de son front sans en mourir**. Le corps pâlit et reste debout, l'esprit dedans. Il garde le vol, la force et le passage à travers les murs ; il garde aussi **le rayon du front**, affaibli et tiré sur sa propre énergie ; il perd le panneau de l'Esprit, jusqu'à ce qu'on la lui rende. La Pierre va dans l'inventaire, et peut donc être donnée, sertie ou volée. Un Vision sans personne dedans s'éteint toujours quand on la lui prend.

## 3. Sa limite
- **Rien ne casse de bloc**, et entre joueurs ses dégâts sont réduits de moitié, comme pour tous.
- **La flèche de Zola** : une cinquième flèche de Hawkeye, faite avec un disque de Zola trouvé chez HYDRA. Dans l'œil, elle coupe ses Pierres une minute. N'importe qui peut donc l'arrêter avec un arc et un peu d'adresse.
- **Vaincu**, il laisse tomber les Pierres et le corps ; l'esprit retourne dans le vrai corps.

## Étapes
- **1.14.0** : la roue et les panneaux de l'Esprit, de la Puissance et de l'Espace, pour tous les porteurs ; Vision sans sa Pierre.
- **1.14.1** : les panneaux de la Réalité, du Temps et de l'Âme.
- **1.14.2** : vivre en synthézoïde, les corps en attente, les tenues de Vision, les arbres d'Ultron et de Vision.
- **1.14.3** : Ultron Infini, et la flèche de Zola.

Une Pierre dont le panneau n'est pas encore là garde en attendant ses deux pouvoirs d'aujourd'hui.

## Décidé par l'auteur
1. Un panneau complet de capacités pour chaque Pierre, **proposé à toute personne qui s'en sert**.
2. La Pierre active se choisit comme on choisit son armure.
3. Ultron Infini est **dans le corps de Vision**.
4. Le géant est **vraiment trois fois plus grand**.
5. Entre joueurs : **si le PvP du serveur est actif**, sinon aucun de ces pouvoirs ne touche un joueur.
6. Vision peut retirer sa Pierre sans en mourir.
7. **Le multivers vient après, dans une mise à jour à part, la plus grosse du mod.** Il n'est pas dans la 1.14.

## Gardé pour la mise à jour du multivers
Briser le ciel et passer d'un univers à l'autre ; des mondes d'une autre réalité (une planète vidée par les drones, une New York où Thanos a gagné, une Asgard en fête) ; le combat contre le Gardien à travers ces décors ; un Ultron Infini d'un autre univers comme boss à plusieurs.
