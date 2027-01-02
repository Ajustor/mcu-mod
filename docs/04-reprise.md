# 04 — Reprise du projet

État au 31 décembre 2026, version **1.11.5** publiée (la 1.0.0, même contenu que l’alpha.20, est la première release publique ; le mod s’appelle désormais « MCU », fichier `mcu-<version>.jar`, identifiant `mcu` inchangé). À lire en premier pour reprendre ; à tenir à jour à chaque version.

- Ce que contient le mod : [`README.md`](../README.md)
- Comment il est fait : [`02-blueprint.md`](02-blueprint.md) (§8 bis : Phase 3, §9 : scènes de test)
- Demande d'origine : [`BRIEF.md`](../BRIEF.md)

## 1. Où on en est

| Étape | État |
|---|---|
| Phase 1 et Phase 2 | faites |
| Phase 3 : Black Panther, Spider-Man, Ant-Man, Mark 46/47/50, Stormbreaker, Bifrost | faits |
| Asgard | fait (alpha.13) |
| Portails à plat (sol, plafond), minage à travers, « Dernier portail » | fait (alpha.14) |
| Station d'enfilage : bras qui montent l'armure plaque par plaque | fait (alpha.15), remplacée par la plateforme d'enfilage (1.10.6, scènes `platform:*`, `duo:platform`) |
| Anneau de la tour Stark, stations comme supports, JARVIS qui prépare une armure ([plan](plans/2026-12-31-anneau-armures.md) ; scènes `ring:*`, `platform:stations`, `duo:ring`) | codé (1.11.2) |
| Réacteurs plus puissants, coups à main nue en armure (scènes `suitreactor:*`, `autonomous:*`) | codé (1.11.2) |
| Poussée en vol (scène `flightboost`), prêter une armure en nommant un joueur (`UnderstandingTest`) | codé (1.11.3) |
| L'espace sans vaisseau (`farer`, `farer:others`), la roue des armures (`suitwheel`), l'anneau qui sort du sol et les bras d'Octopus pour les machines (`ring:*`, `platform:*`) | codé (1.11.4) |
| Pilote automatique vers les lieux des cartes (`autopilot`, `autopilot:maps`), conversation avec un modèle de langage ([plan](plans/2026-12-31-jarvis-conversation-pilote.md), scène `mind`) | codé (1.11.5) |
| Chaîne de production : une armure entière, des coffres au support, à l'écran ou par JARVIS | fait (1.10.6, scènes `line:*`, `duo:line`) |
| Nidavellir, forge de Mjolnir et de Stormbreaker, appel à Heimdall | fait (alpha.16) |
| Pouvoirs incompatibles, écrans redessinés | fait (alpha.16) |
| Six pierres, base d'HYDRA, Vormir, Vision, Ultron, esprit transféré, Gant et claquement de doigts | fait (alpha.17) |
| **Séance de finitions** | à faire ensemble |
| Benatar, espace sans coupure, astéroïdes, oxygène, Mark 39 ; Titan (sans Thanos) | fait (alpha.20) |
| Mark 50 par parties, Moteur Arc pour Create, réacteurs Arc en relief | fait (alpha.20) |
| Forme astrale (scène `astral`), maîtrise à partir du niveau 10 | fait (1.1.0) ; duels d’esprits et esprit chassé d’un coup : proposés, pas faits |
| Costumes des autres héros refaits plaque par plaque (scène `portraits:costumes`, `python tools/preview_suits.py`) | fait (1.2.0) |
| Affichage du casque, lunettes connectées, batterie du réacteur et améliorations (scène `helmet`) | fait (1.3.0) |
| JARVIS : voix, ordres, quatre assistants, réglages, langue du mod (scènes `jarvis` et `jarvis:fetch`) ; **micro et voix à essayer par l’auteur**, les tests n’ouvrent ni micro ni son | fait (1.4.0) |
| Acte 1 de l’histoire : missions, journal (**Y**), Nick Fury, HYDRA, Crâne Rouge, alertes lues par l’assistant (scènes `story` et `hydra`, `tools/duo/run.sh 0.075 story`) | fait (1.5.0) |
| Acte 2 : Pegasus, la tour, Loki, l’invasion de New York et les Chitauris (scènes `loki` et `invasion`, `tools/duo/run.sh 0.075 loki` avec `DUO_LIMIT=500`, ou `invasion`) | fait (1.6.0) |
| Une seule Pierre de l’Infini de chaque par monde : `UniqueStones`, `/mcu stones` (scène `unique`) | fait (1.6.1) |
| Acte 3 : drones, Ultron et le soulèvement de la Sokovie (scène `ultron`, duo `ultron`) ; Wakanda sous son dôme et `core/energy` (scène `wakanda`, duo `wakanda`) ; affichage du casque sur la visière (scène `helmet`) ; esprits vus par les seuls mystiques (duo `astral`) ; corrections des armures (scènes `nano:more`, `hulkbuster`) | fait (1.7.0) |
| Mark 45, gadgets de Spider-Man, Iron Spider, la Guêpe, Mark 85 (scènes `mark45`, `spider`, `ant:wasp`, `mark85`, duo `suits`) | fait (1.7.1) |
| Générateur de dôme portable pour sa base ([plan](plans/2026-12-27-dome-de-base.md) ; scène `basedome`, duo `basedome`) | fait (1.7.2) |
| Arbre des compétences en carte à déplacer, savoirs appris dans le monde ([plan](plans/2026-12-27-carte-des-competences.md) ; `skills`, `skills:map`) | fait (1.7.2) |
| Acte 4, Hela et Dormammu ([plan](plans/2026-12-27-acte-4.md) ; scènes `hela`, `dormammu`, duos `hela`, `dormammu`) | fait (1.8) |
| Acte 5, les Outriders au Wakanda et Thanos sur Titan ([plan](plans/2026-12-27-acte-5.md) ; scènes `outriders`, `thanos`, duos `outriders`, `thanos`) | fait (1.9) |
| Devenir un héros : niveau 30, branches, sons ([plan](plans/2026-12-28-devenir-un-heros.md)) | 1.10.0 **faite** ; 1.10.1 : Thor et arts mystiques **faits** (`MCU_PART` : `thor`, `mystic`) ; 1.10.2 : Iron Man **fait** (voir plus bas) ; 1.10.7 : Black Panther, Spider-Man, Ant-Man et la Guêpe **faits** (`MCU_PART` : `panther_king`, `panther_hunter`, `spider_acrobat`, `spider_weaver`, `ant_colossus`, `ant_tiny` ; duo `branches`). Niveau 30, expérience, branches, Hulk, Captain America, l'agent et plafond des boss faits (scène `branches`, `MCU_PART` : `hulk`, `soldier`, `agent`). Sons écoutés par l'auteur et branchés (`McuSounds`, scène `sounds`) |
| Courant Stark ([plan](plans/2026-12-28-energie-et-armures-autonomes.md)) : générateur Arc, câbles, accélérateur et nouvel élément ; station d'enfilage et compresseur alimentés (scènes `energy`, `accelerator`, `reactors`, `motor` avec Create) | fait (1.10.2) |
| Station de pod de la Mark VII (scènes `podstation:*`, duo `podstation`) | fait (1.10.6) |
| Station de charge, appel de toute la dimension, armures autonomes à partir de la Mark VII sur leur batterie (scènes `station` avec `LIMIT=900`, `autonomous`, duo `station`) | fait (1.10.2) |
| Ordres à JARVIS : attaquer, protéger, se refermer sur quelqu'un, rentrer (scène `guard`, duo `guard`) | fait (1.10.2) |
| JARVIS dans la base : serveur, enceinte, relais, capteur, circuits, Create, ordres à la voix (scènes `jarvisbase`, `circuits`, `basecreate`, `basevoice` ; duos `jarvisbase`, `basevoice`) | fait (1.10.5) |
| Écran du serveur JARVIS : appareils, routines, accès (scène `serverscreen`) | fait (1.10.5) |
| Pièces qui s'ouvrent pour s'enfiler, valise de la Mark V (scènes `suitup`, `carriers:case`, duo `suitup`) | fait (1.10.2) |
| Iron Man jusqu'au niveau 35, Artilleur et Protocole Légion ([document](plans/2026-12-28-iron-man-branches.md) ; scène `branches`, `MCU_PART` : `iron`, `iron_left`, `iron_legion` avec `LIMIT=1500` ; duo `legion`) | fait (1.10.2) |
| Réacteur dans l'armure (« Un réacteur dans l’armure » du [plan](plans/2026-12-28-energie-et-armures-autonomes.md) ; scène `suitreactor`, duo `reactor`) | fait (1.10.3) |
| Vol et lancers sans touche : double espace pour voler, accroupi + clic gauche pour lancer, une touche seulement pour rappeler l'arme (scène `controls`, `MCU_PART` : `flight`, `shield`, `hammer`, `keys`) | fait (1.10.4) |
| Mjolnir tourné au clic droit, qui charge son lancer (scène `hammerspin`, `MCU_PART` : `rules`, `throws`, `look`, `films`) | fait (1.10.4) |
| Vol de Thor : double espace, le marteau ou la hache en main (scène `thorflight`, `MCU_PART` : `rules`, `look`, `both` (marteau tourné en vol), `films` ; duo `motion` et `heroes`) | fait (1.10.4) |
| À la première personne, on voit ce qui tire : les deux bras, les épaules, les canons flottants, les pattes d'Iron Spider (scène `firstperson`, `MCU_PART` : `hands`, `body`, `nano`, `others`, `settings`, `early`, `middle`, `late`, `films`) | codé, joué sauf `early`, `middle`, `late` et `films` (1.10.5) |
| Station qui répare l'armure rangée, avec des lingots et du courant ([plan](plans/2026-12-29-jarvis-dans-la-base.md) ; scène `repair`, `MCU_PART` : `rules`, `look`, `films`) | codé, **scène pas encore jouée** (1.10.5) |
| Nanites : deux coups sur le réacteur, trous d'une armure abîmée, partage selon ce que l'on fait (scène `nanites`, `MCU_PART` : `rules`, `look`, `films` ; duo `nanites`) | codé (1.10.5), scène jouée ; duo joué |
| Premières structures refaites ([plan](plans/2026-12-30-premieres-structures.md)) | 1.10.8, en chantier |
| Camps : S.H.I.E.L.D., HYDRA ou personne ; Strucker, Zemo et Crâne Rouge reçoivent les leurs, équipe envoyée après un traître ([plan](plans/2026-12-30-combos-contrats-vilains.md) ; scènes `sides`, `sides:betrayal`, `hydra:givers`, `hydra:story`, duo `sides`) | codé (1.11.0) |
| Contrats, cinq espèces, seul, à plusieurs ou disputés par l'autre camp, onglet du journal (scènes `contracts:*`, `journal:contracts`, duos `contracts`, `rivals`, `restart`) | codé (1.11.0) |
| Morag, sa marée, l'Orbe et Korath (scènes `planets:morag`, `morag:*`, `korath:*` ; pas de scène à deux pour Korath, accepté par l'auteur pour la 1.11.1) | codé (1.11.1) |
| Svartalfheim, l'Éther et Malekith ([plan](plans/2026-12-31-morag-elfes-noirs.md) ; scènes `svartalf:*`, `malekith:*`, duo `malekith`) | codé (1.11.1) |
| Captain America et Bucky aux avant-postes (`rogers`), le Faucon (`falcon:*`), le Soldat de l'hiver et son sérum (`winter`, `winter:powers`) ([plan](plans/2026-12-30-missions-rivaux-faucon.md)) | codé (1.12.0) |
| Cinq rivaux et les missions d'un seul héros (`rival`, `rival:fights`, `rival:look`) (même plan) | codé (1.12.1) |
| War Machine (`warmachine`) ([notes](plans/2026-12-28-war-machine-faucon.md)) | codé (1.13.0) |
| Hawkeye : arc à flèches chercheuses, carquois, Clint Barton sur le toit des avant-postes (scènes `hawkeye:powers`, `hawkeye:outpost`) ([plan](plans/2027-01-01-wanda-hawkeye-symbiotes.md)) | codé (1.13.1) |
| Atelier de JARVIS : stock des coffres et des réseaux, fabrication en chaîne ([plan](plans/2027-01-01-jarvis-stockage.md) ; scènes `storage:*`) | codé (1.13.2) |
| Wanda : voie `chaos`, éveil dans un laboratoire d'HYDRA, costume (scènes `chaos`, duo `chaos`) ([plan](plans/2027-01-01-wanda-hawkeye-symbiotes.md)) | codé (1.13.3) |
| Ordres de JARVIS avec un petit modèle local ([plan](plans/2027-01-01-jarvis-petit-modele.md) ; scènes `mind`, `mind:real`) | codé (1.13.3) |

## 2. Prochaines étapes

L’ordre décidé et les règles de chaque étape : [`plans/2026-12-26-feuille-de-route.md`](plans/2026-12-26-feuille-de-route.md). Une version mineure est publiée à la fin de chacune.

### Tout de suite
État au 30 décembre 2026 au matin. Tout est sur GitHub, sauf ce que la dernière colonne signale.

| Version | Branche | Où elle en est |
|---|---|---|
| 1.10.6, 1.10.7 et 1.10.8 | `master` | Publiées |
| Essais instables, grande passe | `ci/suite` | Un mode « machine lente » qui provoque les retards, puis les corrections par famille |
| 1.11.0, une seule grosse version : camps et contrats, combos d'équipe, trois nouveaux pouvoirs ([plan](plans/2026-12-30-combos-contrats-vilains.md)) | `master` | Publiée. Notes : [`notes/1.11.0.md`](notes/1.11.0.md). Un échec en CI seulement ne bloque pas, si la scène passe en local (décision de l’auteur) |
| 1.11.1 : Morag, le monde des Elfes noirs, le dôme avec Voxy, la Mark I ([plan](plans/2026-12-31-morag-elfes-noirs.md)) | `feat/1.11.1` | Tous les essais sont verts, publiée le 31 décembre 2026. Notes : [`notes/1.11.1.md`](notes/1.11.1.md) |
| 1.11.2 : l'anneau d'enfilage, les stations, les réacteurs, les bras d'Octopus, Immersive VFX ([plan](plans/2026-12-31-anneau-armures.md)) | `feat/anneau` | Publiée le 31 décembre 2026. Notes : [`notes/1.11.2.md`](notes/1.11.2.md) |
| 1.11.3 : la poussée en vol, les propulseurs de la Mark 50 et de la Mark 85, les armures prêtées à la voix | `feat/1.11.3` | Publiée le 31 décembre 2026. Notes : [`notes/1.11.3.md`](notes/1.11.3.md) |
| 1.11.4 : l'espace en armure, la roue des armures, l'anneau rangé au repos | `feat/1.11.4` | Publiée le 31 décembre 2026. Notes : [`notes/1.11.4.md`](notes/1.11.4.md) |
| 1.11.5 : le pilote automatique et la conversation | `feat/1.11.5` | Publiée le 31 décembre 2026. Notes : [`notes/1.11.5.md`](notes/1.11.5.md) |
| 1.12.0 : Captain America, le Faucon, le Soldat de l'hiver ([plan](plans/2026-12-30-missions-rivaux-faucon.md)) | `feat/1.12.0` | Publiée le 1er janvier 2027. Notes : [`notes/1.12.0.md`](notes/1.12.0.md) |
| 1.12.1 : les rivaux et les missions d'un seul héros (même plan) | `feat/1.12.1` | Publiée le 1er janvier 2027. Notes : [`notes/1.12.1.md`](notes/1.12.1.md) |
| 1.13.0 : War Machine ([notes](plans/2026-12-28-war-machine-faucon.md)) | `feat/1.13.0` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.0.md`](notes/1.13.0.md) |
| 1.13.1 : Hawkeye ([plan](plans/2027-01-01-wanda-hawkeye-symbiotes.md)) | `feat/1.13.1` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.1.md`](notes/1.13.1.md) |
| 1.13.2 : l'atelier de JARVIS ([plan](plans/2027-01-01-jarvis-stockage.md)) | `feat/1.13.2` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.2.md`](notes/1.13.2.md) |
| 1.13.3 : Wanda ([plan](plans/2027-01-01-wanda-hawkeye-symbiotes.md)) et les ordres de JARVIS ([plan](plans/2027-01-01-jarvis-petit-modele.md)) | `feat/1.13.3` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.3.md`](notes/1.13.3.md) |
| 1.13.4 : les symbiotes ([plan](plans/2027-01-01-wanda-hawkeye-symbiotes.md)) | `feat/1.13.4` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.4.md`](notes/1.13.4.md) |
| 1.13.5 : le corps et les pouvoirs des symbiotes ([conception](plans/2027-01-01-symbiotes-corps-et-pouvoirs.md), [plan](plans/2027-01-01-symbiotes-realisation.md)) | `feat/1.13.5` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.5.md`](notes/1.13.5.md) |
| 1.13.6 : sixième touche, armures moins solides, pierres de la Mark 85 | `feat/1.13.6` | Publiée le 1er janvier 2027. Notes : [`notes/1.13.6.md`](notes/1.13.6.md) |
| 1.14.0 : la roue des Pierres, trois panneaux, Vision sans sa Pierre, armures offertes ([plan](plans/2027-01-01-pierres-1.14.0.md)) | `feat/1.14.0` | Publiée le 1er janvier 2027. Notes : [`notes/1.14.0.md`](notes/1.14.0.md) |
| 1.14.1 : la Réalité, le Temps et l'Âme ; l'esprit éveille Vision au berceau, le lien neuronal se porte | `feat/1.14.1` | Publiée |
| 1.14.2 : vivre en synthézoïde, arbres de Vision et d'Ultron, corps de rechange, tenues, serveur JARVIS en direct ([plan](plans/2027-01-01-ultron-infini.md)) | `feat/1.14.2` | Publiée |
| 1.14.3 : l'Hexarque (Ultron dans le corps de Vision, les six Pierres en lui) et la flèche parasite, dessins et noms propres au mod. Joué (`synth:infinite`). Son dessin d'alors ne plaisait pas à l'auteur : refait en 1.15.6. Tenues Ivoire et Crépuscule sculptées ; les synthézoïdes voient l'affichage des lunettes | `feat/1.14.3` | Publiée |
| 1.15.0 : vivre dans la Dimension Miroir (lit, vraie mort, portails à l'intérieur, combats entre joueurs) ; les synthézoïdes dans l'espace sont testés (`mirror:living`, `farer:synth`). Vision absorbe les six Pierres, affichées ou masquées (`synth:gems`) ; Vision et Ultron volent vite ; lien neuronal vers tout synthézoïde depuis son vrai corps (`synth:bodies`) ; pseudos retenus (`synth`) | `feat/1.15.0` | Publiée |
| 1.15.1 : Gant, Mark 85 et boîtier maniés comme une sacoche dans l'inventaire, même sans pouvoir porter l'armure (`mark85:stones`) | `feat/1.15.1` | Publiée |
| 1.15.2 : Knowhere (étals en unités, pièces du vaisseau, taverne, primes), et l'arrivée sur une planète de n'importe quel côté | `feat/1.15.2` | Publiée |
| 1.15.3 : l'équipage, quatre personnages originaux rencontrés à la taverne, chacun rejoint après sa mission ; ils cèdent leur place aux joueurs, suivent ou gardent à terre, et se retrouvent au port s'ils tombent | `feat/1.15.3` | Publiée |
| 1.15.4 : la voie de Captain Marvel, gagnée en survivant à un moteur à vitesse lumière ; voler dans l'espace sans vaisseau, absorber l'énergie | `feat/1.15.4` | Publiée |
| 1.15.5 : la tenue de Captain Marvel en bleu, rouge et or, sans diadème | `feat/1.15.5` | Publiée |
| 1.15.6 : l'Hexarque a son propre corps, argent et or, yeux rouges, Pierres sur le torse, masque qui se lève (U) | `feat/1.15.6` | Publiée |
| 1.16.0 : trois univers, chacun sa seed, ses dimensions et ses six Pierres (`phases/multiverse`, `StoneOrigin`) ; le Perceur d'univers. Joué (`multiverse`, `duo:universes`). L'Hexarque se choisit sur la roue de Vision ; Thanos vient sans Pierre | `feat/1.16.0` | Publiée |
| 1.16.1 : les failles (après un premier claquement de doigts), l'écran du Perceur d'univers | `feat/1.16.1` | Publiée |
| 1.16.2 : un écran pour chaque machine ([plan](plans/2027-01-02-ecrans-des-machines.md)) ; les nanites ne se réparent que rangés ; les pouvoirs des Pierres sans repos. Joué (`machines`, `machines:power`, `storage:screen`, `motor`, `duo:machines`) | `feat/1.16.2` | Publiée |
| 1.17.0 : le serveur, les corps, l'essaim ([plan](plans/2027-01-02-visionquest.md)). Fait : un corps quitté garde le visage emprunté et les Pierres cachées ; la voix ne commande plus l'atelier d'un autre | `feat/1.17.0` | En cours |
| Refonte des missions (grosse version, numéro à fixer) : avec elle, les univers différents et le final du multivers, prévus d'abord en 1.16.3 et 1.16.4 ([plan](plans/2027-01-02-multivers.md)) | | Reporté, à concevoir avec l'auteur |
| 1.17.x : *VisionQuest*, les nanorobots et le corps qui en est fait ([plan](plans/2027-01-02-visionquest.md)) | | Validé, après la 1.16 |
| Ensuite (demandé par l'auteur le 31 décembre 2026) : les briefs qui existent, jusqu'au bout | | |

`feat/combos` (combos d'équipe) puis `feat/pouvoirs` (Docteur Octopus, Loki, sérum de Crâne Rouge) sont réunies dans `feat/1.11.0` avant la publication : rien n'est publié séparément. Toutes touchent les textes, `list.txt`, `paths.txt` et `DuoScenes` : à chaque réunion, régénérer (`./gradlew runDatagen`) et rejouer `sides`, `contracts:rival` et `duo:rivals`.

### À deux ordinateurs
- **Un chantier, un ordinateur.** Celui qui a commencé la 1.10.6, la 1.10.7 et la 1.10.8 les termine et les publie. L'autre prend la suite, en commençant par la 1.11, dans une branche à lui : `feat/combos-et-contrats`, partie de `docs/reprise`, qui contient la 1.10.6 publiée.
- **Un seul publie à la fois** : `release.sh` refuse de partir si `master` a avancé ; fusionner alors `master`, rejouer, recommencer. La version de `gradle.properties` ne se change qu'au moment de réunir une version.
- Pousser chaque soir, et avant de changer de poste ; ne jamais réécrire une branche déjà poussée.
- Fichiers que tout le monde touche (textes, recettes, `StarkBlocks`, `list.txt`, `paths.txt`, README, ce fichier) : de petites lignes à soi. Fichiers générés en conflit : garder un côté, puis `./gradlew runDatagen`.
- Une poussée annule l'essai en cours sur la même branche, et vingt scènes au plus se jouent à la fois sur GitHub, pour les deux postes ensemble.
- Mods à réunir soi-même dans un dossier pour la scène `pack` (`MODS=`) : Sodium, Lithium, Voxy, Entity Model et Texture Features, Entity Culling, GeckoLib, Forge Config API Port, LambDynamicLights, Particle Rain, Physics, Spawn Animations, Streams Reflowing, Fancy Door Anim, Kaleidoscope Cookery, Diorama. Diorama prend la touche **B** : l'enlever, avec Diorama Maps, pour toute scène qui appuie dessus.

### Finitions
À voir ensemble. Points déjà relevés :
- Refaire les modèles 3D un par un d'après des photos, dans `references/` (dossier ignoré par Git). Les Mark (I à X, 42, 43, 46, 47, 50) et la Hulkbuster sont faites : I, III, V, VII, 42 et Hulkbuster d'après photos (Wikimedia Commons), les autres sans photo en pied. Les costumes des autres héros aussi (1.2.0). Aperçu sans lancer le jeu : `python tools/preview_suits.py mark3 mark7`.
- Hulkbuster qui s'ouvre : faite. B l'ouvre et on en descend en Mark 43 ; elle reste debout, ouverte. Clic droit pour remonter ; accroupi + B, ou la balise, la renvoie à Veronica.
- Disque de Pym : environ 2 lancers sur 100 traversent la cible sans la toucher, à presque toute distance. C'est la règle du jeu pour tout projectile (sa marge grandit pendant les premiers ticks, et un tick qui commence dans la cible ne compte pas). Le mod pourrait vérifier lui-même la trajectoire. La scène duo `phase3` lance d'assez près pour ne pas en dépendre.
- Réacteur d'une armure portée, en créatif avec du retard sur la ligne : si la batterie se remplit pendant que le clic est en route, le jeu renvoie au serveur l'ancien plastron ; le réacteur posé est perdu et l'ancien se retrouve en double. Créatif seulement, connu et laissé ainsi.
- Benatar vu par un passager : en montant vers l'espace, une fois sur trente, le vaisseau va jusqu'à 5 blocs par tick au lieu de 3 pendant quelques ticks, le temps de rattraper les positions du serveur. Ce n'est pas un saut ; la cause n'a pas été cherchée. De même à l'arrivée dans l'autre monde : 3 passages sur 60 rattrapent à plus de 4 blocs par tick pendant un à trois ticks (blocs par tick, avant | après l'arrivée). Connu et accepté, le pilote n'est pas concerné :
  - en descente : `2.4 2.5 3.5 3.5 | 1.8 1.8 4.7 4.7 4.7 1.6 1.9`
  - en descente : `1.7 2.0 2.3 2.4 | 1.3 1.3 4.2 3.6 3.3 3.3 1.9`
  - en montée : `2.3 1.5 1.8 1.9 | 1.1 2.7 2.7 2.7 4.6 4.1 4.1 2.4`

### Voyage spatial, Titan, Thanos
Plan décidé avec l'auteur : [`plans/2026-12-25-voyage-spatial.md`](plans/2026-12-25-voyage-spatial.md).
- Étape 1, le Benatar et son épave : faite. Scène `ship`, et `tools/duo/run.sh 0.075 ship`.
- Étape 2, l'espace : le passage sans coupure entre la Terre et l'espace est fait. Scènes `space` et `voyage`, et `tools/duo/run.sh 0.075 space`. Planètes, saut, astéroïdes, oxygène, combinaison, masque et Mark 39 : faits aussi. Scènes `planets` (`MCU_PART=vormir|nidavellir|titan|morag`) et `vacuum`, et `tools/duo/run.sh 0.075 void` (deux joueurs, dont un en combinaison, puis le saut ensemble : à rejouer dès qu’on touche au saut, il ne casse qu’à deux).
- Étape 3, Titan : faite. Scènes `titan` (`MCU_PART=views` : les vues à la place) et `planets` avec `MCU_PART=titan`. Aperçu sans lancer le jeu : `TITAN_PREVIEW=<dossier> ./gradlew test --tests '*TitanPlan*' --rerun`.
- Étape 4, Thanos : faite (1.9), sur la place ronde, autour de 0, 0.

## 3. Décisions à respecter

- **Commandes** : vol par double espace, jamais par une touche ; lancer du marteau, de la hache ou du bouclier avec accroupi + clic gauche, jamais par une touche ; G ne fait que rappeler l'arme de Thor ; **U** pour le casque ; **B** reste libre sur toutes les armures (accroupi + B : parties de la Mark 42 ou 50).
- **Solidité des armures** (1er janvier 2027) : on ne doit pas s'y sentir immortel. Aucune ne dépasse de beaucoup 20 points d'armure ni 3 de robustesse par pièce : au-delà, le jeu arrête 80 % de tout, même des plus gros coups. Repère, des coups de 12 : netherite 67, Mark III 72, Mark 50 et 85 environ 110, Hulkbuster 200.
- **Compétences** : l'écran ne montre que les voies que l'on possède. L'équipement d'une armure ne demande aucun point.
- **Pouvoir de départ** : Iron Man commence avec le réacteur et la Mark I complète, déjà portée ; à lui de construire la suite, Mark II d’abord. Une seule fois, et seulement au départ : qui devient Iron Man plus tard, ou renonce puis revient, n’a pas d’armure offerte. Les autres commencent avec pouvoirs et équipement.
- **Pouvoirs incompatibles** (`PathConflicts`) : Hulk exclut le réacteur, les deux sérums, Thor, Spider-Man, Black Panther, Loki et Docteur Octopus ; Thor exclut le réacteur ; Spider-Man exclut Black Panther et Docteur Octopus. Arts mystiques, S.H.I.E.L.D. et Ant-Man vont avec tout. Le nouveau pouvoir est refusé et l'objet n'est pas consommé ; `/mcu path` fait au contraire la place.
- **Heimdall et le Bifrost** : tout porteur des pouvoirs de Thor peut appeler Heimdall ; seule Stormbreaker commande le Bifrost, Mjolnir ne l'appelle pas.
- **Pierres** : le Tesseract ne se brise qu'accroupi ; l'Âme ne coûte qu'un animal apprivoisé ; le claquement de doigts touche aussi joueurs et animaux, dans toutes les zones chargées. Seuls Hulk et Thor encaissent deux fois mieux ; les corps synthétiques ne craignent pas les pierres. La Mark 85, elle seule, les porte.
- **Écrans** (`Sheet`) : une fiche d'atelier, unie, deux coins coupés, une seule couleur, celle du héros, pour ce que l'on possède ; ni lueur ni ornement. En filigrane, l'objet du héros en plan technique (`tools/gen_blueprints.py`). Cliquer une compétence l'explique, un bouton l'apprend.
- **Portails** : moteur maison ; ils ne s'ouvrent que quand l'autre côté est prêt, et **jamais de refus par manque de place**.
- **Dimension Miroir** : un monde parallèle durable, où l'on peut avoir une base et se cacher.
- **Capacités maintenues** : elles durent tant que la touche est tenue et que l'énergie suffit.
- **Recettes des armures** : aucune ne demande une armure précédente ; seuls les réacteurs s'enchaînent.
- **Armures** : celles qui s'ouvrent dans les films s'ouvrent vraiment pour laisser entrer et sortir.
- **Modèles** écrits dans le code, textures produites par `tools/gen_*.py`.
- **Armures** : `tools/gen_suit_models.py` peint à 2 pixels par unité, `tools/suit_finish.py` double la résolution et ajoute biseaux et reflets. Un peintre marqué `@fine` dessine directement à 4 pixels par unité (masques, toiles, étoile). Les icônes d'armures en découlent.
- **Icônes de capacités et objets** : planches dessinées dans `tools/drawn_icons/` (descriptions dans `sheets.py` et `items.py`), découpées par `tools/gen_drawn_icons.py`. Hulk, Spider-Man, le bouclier et Mjolnir sont refusés par le service d'images : `heroes.py` les dessine en code.
- **HYDRA** : fusilier, lourd, officier, Crâne Rouge, Strucker et Zemo ont un corps modelé comme les armures (`tools/hydra_bodies.py`, `suit_models/`, scène `portraits` avec `MCU_PART=hydra`).
- **S.H.I.E.L.D. et Loki** : même technique. `tools/shield_bodies.py` : l'agent, l'envoûté et le prisonnier (un corps, quatre visages sur une même texture ; lequel vient de l'UUID, `Trooper.face`, rien n'est enregistré ni envoyé, et l'agent libéré garde le sien), l'agent chevronné (`mcu:shield_senior_agent`, à la tête de la dernière vague des défenses d'HYDRA ; il compte comme un agent dans les missions) et Nick Fury. `tools/loki_body.py` : le Loki de l'acte 2 et ses doubles, la cape à part. Scènes `portraits` avec `MCU_PART=agents` ou `story`.
- **Textes** en français (vouvoiement) et en anglais, dans `McuTranslations`.
- **Dépôt** public, un seul auteur : Ajustor. Commits au seul nom de l'auteur, sans ligne d'attribution ; rien de personnel dans le dépôt.
- **Publier** : l'auteur autorise d'avance (29 décembre 2026) la publication de chaque version **jusqu'à la 1.14 comprise**, chacune une fois toutes ses scènes vertes ; un échec sans remède : ne pas publier, et l'expliquer. **Ses scènes passées sur cet ordinateur suffisent, sans attendre GitHub** (1er janvier 2027) : ce que GitHub trouve après se corrige dans la version suivante. Redemander ensuite. Toujours une vraie release (titre « 1.10.x : … », notes en français, `.jar`, captures et GIF), jamais une étiquette seule. Ne rien installer dans son modpack.
- **Montrer** : le plan de chaque version avant de la coder, sans attendre la réponse. Faire ensuite tout le code et toutes les images d'une traite ; une fois que tout est bon, montrer les captures ensemble (toute animation en GIF) et retoucher les images d'après elles si besoin.
- **Arrivées et vols toujours animés** : rien n'apparaît ni ne saute d'un endroit à l'autre sous les yeux de quelqu'un.
- **Lieux** : une silhouette, des abords qui épousent le terrain, un intérieur à explorer, des habitants, de la lumière et du mouvement.
- **Mark I** : elle s'enfile à la main, pièce par pièce, ou sur la plateforme. Mark II, III, IV et VI : la plateforme seulement.
- **Symbiotes** : le symbiote est un corps à lui, par-dessus un héros ou un costume, jamais dans une armure d'Iron Man. L'armure symbiotique viendra plus tard : ce sera celle de **Superior Iron Man**, à faire sur les nanites qui se déplacent (`core/matter/MovingMatter`).
- **Plafonds** : les armures seules les traversent, accepté pour l'instant. L'expérience demandée par niveau ne s'adoucit pas.
- **Tests** : ne lancer que les scènes liées à ce qui a changé, et dire ce qui n'a pas été rejoué.
- **Une seule** Pierre de l'Infini de chaque par monde.
- **Personnages et armures** : tous au même niveau de détail ; montrer des captures à l'auteur avant de publier.

## 4. Travailler sur le projet

### Sur un nouvel ordinateur
Tout ce qui est publié est dans `master`. À installer : Git, un JDK 25, PowerShell 7 (`pwsh`), Python avec `Pillow` et `numpy`, et GitHub CLI connecté (`gh auth login`) pour publier. Puis :

```bash
git clone https://github.com/Ajustor/mcu-mod.git && cd mcu-mod
git config user.name; git config user.email     # l'identité des commits doit être celle de l'auteur
export JAVA_HOME="<dossier du JDK 25>"
bash tools/work/prep.sh                          # n'affiche rien si tout va bien
```

Ne sont pas dans Git : `references/` (photos des films) et `build/captures` (images montrées à l'auteur). Les copier à la main si besoin ; rien n'en dépend pour compiler.

### Raccourcis (`tools/work`)
```bash
bash tools/work/lock.sh main bash tools/work/series.sh mark45 ant:wasp        # des scènes, « scène:partie »
DUO_LIMIT=500 LIMIT=700 bash tools/work/lock.sh main bash tools/work/duos.sh thanos   # à deux joueurs
bash tools/work/release.sh 1.10.0 notes.md "1.10 : …" image1.png image2.png   # construit, pousse, étiquette, publie
MCU_GIF=1 MCU_FILM=visiere_mark3 bash tools/work/lock.sh main bash tools/work/series.sh suitup:films   # des films, une image par tic
bash tools/work/gifs.sh build/scenes/suitup_films <dossier> visiere_mark3=visiere-mark3               # puis leurs GIF
```
`lock.sh` laisse tourner jusqu'à trois jeux, un seul par copie de travail (`main` est le nom de la copie). Ne pas modifier `src` pendant ce temps. `ALONE=1` devant : rien d'autre en même temps, utile si un test échoue par manque de vitesse. Les notes de version et les captures restent hors du dépôt, sinon `release.sh` refuse de partir.

Depuis Git Bash, à la racine, avec `JAVA_HOME` sur un Java 25 ou plus récent :

```bash
./gradlew gametestClasses        # compiler
./gradlew test build             # tests unitaires et .jar
./gradlew runDatagen             # après un changement de traduction, recette, modèle, butin ou tag
tools/api.sh -p net.minecraft.world.entity.LivingEntity   # signatures du jeu
```

### Tests en jeu
Le jeu de test est muet et ne doit **jamais passer au premier plan** : lancer d'abord le gardien de fenêtre, qui s'arrête seul.

```bash
pwsh -NoProfile -File tools/scenes/keep-in-background.ps1 -Seconds 3600 &
tools/scenes/run.sh asgard bifrost          # un joueur : journaux et images dans build/scenes
tools/duo/run.sh 0.075 asgard               # deux joueurs sur un vrai serveur : build/run/duo
MODS=<dossier de .jar> LIMIT=420 tools/scenes/run.sh pack     # avec d'autres mods (pour une autre scène que pack, retirer DreamsMenu : sa cinématique bloque les touches)
```

- Une seule série à la fois par copie de travail (dossier d'exécution partagé), et ne rien compiler pendant ce temps.
- `mystic`, `ravine`, `pack` et `voyage` avec d'autres mods demandent `LIMIT=420`.
- `ruins` cherche douze structures très éloignées : sur un disque dur, la sauvegarde du monde peut dépasser la limite de temps après la fin des vérifications. Juger sur les lignes `[check]`. L’épave du Benatar a sa propre scène, `wrecks`.
- **Longues** (dix minutes ou plus chacune) : `contracts:world` (vrai monde, toujours le même : temps de recherche d'une base, huit lieux, puis une caisse, un émetteur et une radio jusqu'au bout), `contracts:rival`, `contracts:target`, `contracts:defence`. À deux, avec `DUO_LIMIT=700 LIMIT=900` : `rivals` (contrat disputé, un joueur qui quitte le jeu avec la caisse), `sides` (une base de chaque camp, combat permis puis interdit, équipe du jeu, tirs à travers les camarades, trahison ; créatif, spectateur et Paisible), `contracts` (invitation, caisse, prisonnier, barre de l'émetteur, chacun payé une fois) et `restart` (le serveur s'arrête et repart en plein contrat : `tools/duo/run.sh` le relance quand la scène le demande).
- `MCU_PART=views` avec `asgard` : seulement les vues larges.
- Un test d'interface qui passe ne contredit pas un défaut signalé en jeu : vérifier que le test envoie les vrais numéros de touche et de bouton (gauche 1, droit 3).

### Tests en jeu sur GitHub
Les scènes qui vérifient des règles se jouent sur les machines de GitHub, jusqu'à vingt à la fois, sans rien ouvrir ici ; cet ordinateur ne garde que les films et les images à regarder. La branche doit être enregistrée et poussée.

```bash
bash tools/work/remote.sh suitreactor:best conflicts    # des scènes, « scène:partie »
bash tools/work/remote.sh iron                          # un groupe ; « all » : tout
bash tools/work/remote.sh changed                       # ce que concernent les changements de la branche
REPEAT=5 bash tools/work/remote.sh loki:boss            # cinq fois chacune : passe-t-elle toujours ?
ROUGH=any REPEAT=5 bash tools/work/remote.sh spider     # sur une ligne lente et une machine qui peine
bash tools/work/remote.sh ship+guard:wear+helmet        # dans un seul lancement du jeu, dans cet ordre
gh run download <numéro> -n scene-suitreactor_best      # tout le journal, et les images si elle a échoué (gardés 3 jours)
```
Jusqu'à vingt scènes, chacune a sa machine et son jeu. Au-delà, les machines se les partagent d'après leur durée (`tools/scenes/times.txt`, refait par `scenes.py times <verdicts.json>`), et celles qui le peuvent s'enchaînent dans un même lancement, chacune dans ses propres mondes ; le tableau dit alors où est le journal d'une scène ratée. Si une scène fait tomber le jeu, elle seule est en échec : les suivantes sont jouées dans un nouveau lancement. `series.sh` fait de même ici (`APART=1` : un lancement chacune).

`tools/scenes/list.txt` donne les groupes, le temps accordé à chaque scène, le nombre de vérifications attendu et, sous `local`, ce qui reste ici et pourquoi. **Une nouvelle scène s'y inscrit**, sinon elle est refusée. Le jeu y est dessiné par le processeur, avec Vulkan : une image fausse seulement avec OpenGL ou une vraie carte graphique ne s'y verra pas.

- **À chaque poussée** sur `feat/**`, `fix/**` ou `wip/**` (`changes.yml`) : compilation, tests unitaires, et seulement les scènes concernées par les fichiers changés depuis le dernier passage réussi de la branche ; une scène ratée est donc rejouée jusqu'à ce qu'elle passe. `tools/scenes/paths.txt` dit quel dossier mène à quelles scènes, et une scène est aussi jouée si sa classe nomme la classe changée. Le résumé du lancement dit pourquoi chacune est choisie et lesquelles sont laissées. Un nouveau dossier ou une nouvelle scène y reçoit sa ligne (`python tools/scenes/changed.py check`) ; un fichier inconnu fait tout jouer.
- **Chaque nuit** vers 3 h (`night.yml`) : tout, sur `master` puis sur la branche `feat/**` au dernier commit le plus récent si elle est en avance. Le résultat est un commentaire dans le ticket « Essais de la nuit ». Un matin sans commentaire : rien n'a tourné, ce n'est pas un succès. GitHub suspend ces lancements après 60 jours sans activité sur le dépôt.

**Écrire une scène stable** : elle passe à chaque fois ou elle signale un vrai défaut ; on ne relance pas pour obtenir du vert.
- Attendre l'état que l'on vérifie (`until`, avec une limite large en ticks), jamais un nombre de ticks supposé suffisant ; le temps réel ne décide de rien. `changed.py check` refuse une nouvelle ligne qui attend des ticks puis regarde une seule fois, sauf si elle dit pourquoi : `// on purpose: ...`
- La jouer aussi avec `ROUGH=any` (`Rough.java`) : les messages du serveur arrivent en retard et des images traînent, comme chez un joueur mal relié. Le tableau donne le numéro qui l'a fait échouer ; `ROUGH=<numéro>` refait les mêmes retards. Un échec y est un vrai défaut, du mod ou de la scène.
- Rien ne dépend de l'extérieur : les comptes de Mojang sont remplacés par `Strangers.java` (un seul inconnu, `jeb_`, et sa peau). La vraie recherche d'un pseudo est donc à essayer à la main avant une version.
- Ce que l'ennemi tire au sort n'arrive jamais à coup sûr : compter combien de tirages tiennent dans la limite avant de la fixer.
- Une armure qui s'ouvre, une arme qui recharge ou un joueur projeté n'entend pas la touche : attendre qu'il soit prêt et bien placé avant d'appuyer.
- Monde plat ou graine fixe (`McuShowcaseClientGameTest.seed`), météo, heure et apparitions fixées ; ce qui traîne d'une partie est enlevé avant la suivante.
- Une scène ne sait pas si elle est la première de son lancement : `Played` remet entre deux les options, les touches, la langue, la fenêtre et les réglages du mod. Elle remet elle-même le reste (compteurs, événements écoutés une seule fois). Si c'est impossible : `alone` dans `list.txt`, avec la raison.
- `tp` vers un nombre entier vise le milieu du bloc : donner les décimales.
- Ce qui se mesure par image se compte en ticks écoulés : ici une image peut en durer cinq.
- Les attaques envoient moins d'ennemis à un serveur lent : `SteadyServer` retire cette différence. À deux joueurs, `DuoPace` fait avancer le serveur et les deux jeux au même pas.
- Une scène appuie sur la touche d'une action (`key(ActionSlot.SLOT_5)`, `options.keyShift`), pas sur une lettre. Ce qui est en réserve (places 7 et 8) se met d'abord sur une touche : `Reserve.key(ctx, ActionSlot.SLOT_8)`.
- Avant de l'inscrire : `REPEAT=5`, cinq sur cinq.

### Avant une version
1. Les scènes touchées, en solo et à deux joueurs (`tools/work/remote.sh`).
2. `pack` avec le modpack utilisé en jeu (environ 150 mods, dont Sodium, Voxy et Lithium).
3. `./gradlew test build`, README, blueprint et ce fichier à jour.
4. Commit, poussée, puis **un seul tag à la fois** : `git tag vX.Y.Z && git push origin vX.Y.Z`. GitHub construit le `.jar` ; publier ensuite la release avec ce fichier et des captures (`gh release create`) : elle est annoncée sur Discord.

### Jamais essayé
Dormammu avec Iris, le Livre prêté entre joueurs, le micro et les voix, les voix en armure avec Simple Voice Chat (à deux, avec de vrais micros, et l'assistant qui écoute en même temps), un atterrissage sur Titan à deux dans le vaisseau, Voxy avec les dômes, l'usine de drones à deux, un contrat dans une base d'un vrai serveur dont le terrain n'est pas encore créé. La difficulté de Thanos est réglée au calcul.

Portails vers un autre monde, lu dans le code et jamais vu en jeu : avec un mur juste derrière l'anneau, on peut ressortir sans son élan (le jeu copie la vitesse d'après l'attente) ; et sur une monture, on peut se voir à pied le temps d'une image, comme autrefois dans le vaisseau (`ShipCrossing`).

### Pièges connus
- **À corriger : l'arrivée en vaisseau sur une planète** (`planets:titan`, `planets:morag`). Sur un ordinateur chargé (trois jeux à la fois), quand un tick tombe entre les deux mondes, la première image peut reculer d'un demi-bloc, ou le vaisseau ralentir avant d'entrer. Mesuré le 2 janvier 2027 : la 1.15.6 le fait aussi (1 atterrissage sur 6), la 1.16.0 1 sur 6 après la mise en mémoire des noms de monde (`Universes.home`). Piste : `ShipCrossing.beforeCamera` et `SpaceView.from`, l'ancre prise un tick trop tôt.
- Dans une scène à deux, espacer les commandes d'une seconde : le serveur renvoie sinon le joueur pour « spam ».
- Un monde rouvert avec une distance d'affichage de 7 ou plus : `waitForChunksRender` n'aboutit jamais, prendre 5.
- Aucun envoi de texture ou de tampon pendant une passe de rendu : le faire avant (`PlanetSky.prepare`).
- Blocs posés directement dans une section : appeler ensuite `recalcBlockCounts()`, sinon Lithium compte faux.
- Dans une scène, `view()` ramène dans l'Overworld ; dans une autre dimension, placer la caméra soi-même.
- `waitForChunksRender` échoue avec une grande distance d'affichage : attendre un temps fixe.
- Une touche encore tenue après la fin de sa capacité ne fait rien tant qu'elle n'est pas relâchée (`ChannelTracker.isSpent`).
