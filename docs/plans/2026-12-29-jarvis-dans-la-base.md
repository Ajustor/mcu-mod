# Version 1.10.5 : JARVIS dans la base, circuits, nanites

Demandé par l'auteur le 29 décembre 2026 pour la 1.10.5. Plan validé par lui le même jour ; rien de codé. **Pour reprendre : lire la section 10, puis la section du chantier choisi.**

Ses mots : un bloc pour parler à JARVIS dans la base sans lunettes ; il répond à son propriétaire et aux personnes autorisées ; déclencher des éléments de la base sans équipement ; avec Create, régler des relais de redstone, connaître l'état des réacteurs et les tr/min, par des capteurs à brancher ; demander l'état des armures ; si possible, un système de production et de réparation des armures ; avec le mod de chat vocal, moduler la voix, par exemple en armure.

## 1. Les blocs
- **Serveur JARVIS** : un par base. Il a un propriétaire, une liste d'autorisés, son assistant (JARVIS, FRIDAY, EDITH, KAREN) et un écran qui montre tout ce qui est branché. Il lui faut du courant Stark : branché à un générateur par câble. Sans courant, il s'éteint, et avec lui les enceintes et les capteurs ; les relais gardent leur dernier état. Il a une petite réserve, et prévient avant de s'éteindre.
- **Enceinte murale** : son oreille et sa voix dans une pièce, 12 blocs autour. Le serveur en contient une.
- **Relais** : sort un signal de redstone, 0 à 15. Mode levier, impulsion ou niveau. Avec Create, il peut aussi émettre sur la fréquence d'un lien de redstone.
- **Capteur** : posé contre une machine, il dit ce qu'elle fait. Générateur Arc, moteur Arc, station, réserve de courant, coffre, comparateur ; avec Create, tr/min et charge d'un axe.
- Tout se branche avec les **câbles Stark** existants : ce qui est sur le réseau du serveur est connu de JARVIS. Chaque relais et chaque capteur porte un nom.

## 2. Parler
- Près d'une enceinte et autorisé, on parle comme avec les lunettes : à la voix, ou `/jarvis`. L'écoute reste sur l'ordinateur du joueur ; le serveur de jeu vérifie la distance, le droit et le courant.
- « Ouvre la porte du hangar », « éteins les lumières », « état de la base », « vitesse du moulin », « état des armures », « envoie la Mark 43 ».
- La reconnaissance ne connaît que les mots de son dictionnaire : à la saisie d'un nom, l'écran dit si JARVIS peut l'entendre, comme pour le nom de l'assistant.
- Routines : un nom, plusieurs actions (« mode nuit »).
- Il prévient ceux qui sont dans la base : réacteur à court de palladium, axe en surcharge, armure rentrée abîmée.

## 3. Chat vocal (Simple Voice Chat, facultatif, comme Create)
- Le mod existe pour Fabric 26.3 ; son interface donne à chaque joueur le son reçu avant de le jouer (`ClientReceiveSoundEvent`) et le son du micro avant l'envoi (`ClientSoundEvent`).
- Casque d'armure fermé : la voix sort filtrée et métallique. Appliqué chez celui qui écoute, qui peut le couper ; visière ouverte, voix normale.
- À essayer : les deux mods qui écoutent le même micro.

## 4. Atelier
- **Réparation** : une station de charge avec un coffre branché répare l'armure garée, avec des lingots et du courant ; « répare la Mark 43 ».
- **Production** : une chaîne d'assemblage fabrique une armure complète pièce par pièce à partir des coffres de la base, bras animés ; mêmes ingrédients que l'établi, plus du courant. JARVIS annonce ce qui manque et la fin.

## 5. Circuits électroniques (1.10.5)
Trois niveaux, chacun fabriqué à partir du précédent. Demandé par l'auteur : ils améliorent les recettes, et **les armures en ont besoin pour être assemblées**.

Règle de l'auteur : **tout ce qui doit logiquement avoir des circuits en a dans sa recette**, dans tout le mod.

| Circuit | Fabriqué avec | Machines | Armures | Équipement |
|---|---|---|---|---|
| Simple | cuivre, redstone, quartz | générateur et moteur Arc, station d'enfilage, station de charge, compresseur, enceinte, relais, capteur, établi Stark | prototype, Mark II à V et valise, combinaison et masque spatiaux | émetteur de répulseur, lunettes connectées, bipeur de Fury, lance-toiles, dard de la Veuve, pistolet ICER, réacteur perfectionné |
| Avancé | deux simples, or, comparateur | accélérateur, serveur JARVIS, berceau de régénération, établi de Shuri | Mark VI à X, 39, 42, 43, Hulkbuster, Spider-Man, Ant-Man, la Guêpe, Black Panther | bracelets de la Mark VII, balise Veronica, améliorations du réacteur, réacteur au nouvel élément |
| Stark | deux avancés, diamant, vibranium | machine du portail, dôme personnel | Mark 45, 46, 47, 50 et 85, Iron Spider | boîtiers de nanites, lien neuronal, corps d'Ultron, réacteur nanotechnologique |

- Pas de circuit dans ce qui est magique, forgé ou simple : armes et tenue d'Asgard, arts mystiques, bouclier, sérums, costume de Captain America, câbles, bouteilles d'oxygène.
- Pas non plus dans la Mark I ni le premier réacteur, faits de ferraille dans une grotte.
- À relire recette par recette au moment de coder : aucune boucle, rien d'impossible à fabriquer, l'histoire toujours faisable.
- Un circuit par pièce d'armure. Il **remplace** un ingrédient (comparateur, quartz, diamant, redstone) plutôt que de s'ajouter, pour que les armures ne coûtent pas beaucoup plus.
- Rien ne change pour ce qui est déjà fabriqué. La chaîne de production (1.10.6) les prendra dans les coffres, et la réparation n'en demande pas.
- Les trois icônes se distinguent d'un coup d'œil ; à montrer à l'auteur avant de les garder.

## 6. Décidé avec l'auteur le 29 décembre 2026
- Ordre : la 1.10.4 (commandes et vol de Thor) d'abord, puis ce plan.
- **1.10.5** : sections 1 à 3, et la réparation. **1.10.6** : la chaîne de production, avec ses animations. Les branches de Black Panther, Spider-Man et Ant-Man viennent après.
- Les personnes autorisées commandent la base et demandent son état ; elles n'appellent ni n'envoient les armures du propriétaire.

## 7. Vu par ses propres yeux, et la Mark 50 (1.10.5)
Demandé par l'auteur le 29 décembre 2026.
- **Première personne** : quand on tire des deux bras, on voit les deux. Une arme sortie autour de soi (épaules, dos, nanites, lames, essaim) se voit aussi, si elle est devant les yeux ; ce qui est derrière ou caché par le casque ne se voit pas. Les tirs partent de l'arme que l'on voit. À passer en revue arme par arme, dans toutes les armures, avec le champ de vision et la main gauche en main principale.
- **Armures de nanites (50 et 85)** : pour s'équiper, la main principale tape deux fois sur le réacteur de la poitrine, comme dans Infinity War ; il s'éclaire à chaque coup, et au second les nanites partent de là. C'est l'animation de l'appel, avec la même touche qu'aujourd'hui. En première et en troisième personne, vue par les autres.
- GIFs des deux.

## 8. Des nanites qui se déplacent (1.10.5)
Demandé par l'auteur le 29 décembre 2026, pour la Mark 50 et la Mark 85. Les deux coups sur le réacteur (section 7) sont une animation, pas une touche à presser deux fois : confirmé.

- **Plus l'armure est abîmée, plus elle a de trous.** On voit dessous les circuits, puis le corps au cœur des plus grands. Au repos, ils ne bougent pas. Les trous se referment quand elle se répare.
- **Une quantité de matière à répartir** entre les huit parties : elle dépend de l'usure des pièces et de la réserve de nanites. Intacte, tout est couvert et rien ne change.
- **Répartition selon ce que l'on fait**, quand il n'y en a pas assez pour tout couvrir :

| Situation | Les nanites vont surtout |
|---|---|
| Au repos | partout à parts égales, avec des trous |
| Vol | aux bottes et aux gants, là où sont les propulseurs |
| Chute | aux pieds et aux jambes, pour encaisser |
| Tir ou arme formée | au bras qui sert |
| Bouclier | au bras du bouclier et au torse |
| Sous l'eau ou dans l'espace, casque fermé | au casque d'abord |

- **De vrais effets** : une chute est mieux amortie si les nanites ont eu le temps d'arriver aux jambes, et elle en consomme. Ailleurs, l'armure protège comme aujourd'hui : un trou n'ajoute pas de dégâts. Le casque et le torse gardent toujours un minimum autour du réacteur ; l'étanchéité ne dépend pas des trous. À régler en jeu.
- **On les voit couler** d'une partie à l'autre, en un quart à une demi-seconde, sans clignoter quand la situation change vite. En première personne aussi, sur les bras.

Technique : le rendu sait déjà couvrir une partie à moitié (`SuitArmorRenderer.flow`, masque de dissolution, `BodyAnim.nano` par `SuitPart`). Il manque un second masque, fait de trous dispersés plutôt que d'une vague partant du réacteur, et le calcul de la répartition. Ce calcul est une fonction pure, testée seule ; le serveur décide de la matière et de l'amorti, les clients en tirent le dessin.

**Réutilisable pour les symbiotes**, prévus plus tard par l'auteur : la répartition (matière, parties, situation) et le dessin (deux masques, une texture qui grouille, une vitesse) ne connaissent pas les nanites. Un symbiote apportera sa texture, ses priorités et son mouvement. Rien de propre aux symbiotes n'est codé maintenant.

## 9. Chantiers en parallèle (1.10.5)
Chacun dans sa copie de travail, avec sa scène, pour avancer en même temps.

| Chantier | Dépend de |
|---|---|
| A. Circuits : objets, icônes, recettes | rien |
| B. Le cœur : serveur, réseau, courant, droits, relais, capteurs ; les règles, sans écran ni voix | rien |
| C. Voix filtrée en armure (Simple Voice Chat) | rien |
| D. Réparation en station | rien |
| E. Modèles et textures des quatre blocs, montrés à l'auteur | rien |
| F. Parler dans la base : ordres, noms, routines, alertes | B |
| G. Écran du serveur | B |
| H. Create : tr/min, charge, lien de redstone | B |
| I. Bras et armes en première personne | rien |
| J. Les deux coups sur le réacteur | rien |
| K. Nanites qui se déplacent, trous | rien ; mêmes fichiers que J, à fusionner après |

B fixe d'abord ses interfaces (ce qu'est un appareil, un nom, un ordre, un droit), pour que F, G et H partent sans attendre qu'il soit fini.

## 10. Reprendre ici
Tout ce qu'il faut pour commencer la 1.10.5 sans rien redemander.

### Avant de commencer
1. La 1.10.4 est publiée : `master` porte l'étiquette `v1.10.4`. Sinon, la finir d'abord ([`04-reprise.md`](../04-reprise.md)).
2. Partir de `master` : une branche `feat/jarvis-dans-la-base`, `version=1.10.5` dans `gradle.properties`, une copie de travail par chantier (`git worktree`).
3. Les scènes de règles se jouent sur GitHub (`.github/workflows/scenes.yml`, `tools/work/remote.sh`) si ce travail est dans `master` ; ce PC ne sert qu'aux films. Sinon `tools/work/series.sh` et `tools/duo/run.sh`, deux jeux à la fois au plus.

### Ordre conseillé
| Vague | Chantiers | On montre à l'auteur |
|---|---|---|
| 1 | A circuits, E modèles des quatre blocs, J coups sur le réacteur, I première personne, et les interfaces de B | les trois icônes, les quatre blocs, les GIFs de J et de I |
| 2 | B serveur, relais, capteurs ; C voix filtrée ; D réparation ; K nanites | GIFs des trous et des nanites qui se déplacent |
| 3 | F ordres et routines, G écran, H Create | l'écran, une base qui obéit |
| 4 | Série complète, notes, GIFs, publication | tout |

### Où sont les choses
| Besoin | Dans le code |
|---|---|
| Qui peut parler à l'assistant | `core/assist/Assistants` (`available`) : casque fermé ou lunettes ; y ajouter « près d'une enceinte, autorisé, avec du courant » |
| Ordres | `assistant/Understanding` (phrase → demande, `vocabulary` : mots connus), `Order`, `Orders.handle` (serveur), `Suits`, `Line`, `ReplyPayload` |
| Écoute et voix | `client/assistant/AssistantClient`, `Conversation`, `voice/Ear`, `Listener`, `Dictionary` (mots que la reconnaissance sait entendre), `Speaker`, `Playback` |
| Courant | `phases/stark/power` : `CableNetworks`, `CableGraph`, `MachineBuffer` (réserve d'une machine, `use`), `PowerReceiver` |
| Machines à lire | `ArcGeneratorBlockEntity`, `compat/create/ArcMotorBlockEntity`, `SuitStationBlockEntity`, `ParticleAcceleratorBlockEntity` |
| Propriétaire et autorisés | à reprendre du dôme : `phases/wakanda/dome/BaseDomeBlockEntity`, `BaseDomeRules` (`mayUse`, `mayManage`, `with`), `BaseDomePayloads`, et son écran `BaseDomeScreen` |
| État et trajets des armures | `phases/stark/station/Stations` (`of(owner)`, `away`, `travelling`, `call`), `phases/stark/ward/SuitOrders` |
| Alertes de l'assistant | `assistant/Alarm` |
| Recettes, textes | `client/datagen/McuRecipeProvider`, `McuTranslations`, puis `runDatagen` |
| Nanites | `phases/phase3/ability/NanoSuit` (`NANITES`, `worn`, `spend`), `client/anim/BodyAnim.nano`, `client/render/SuitArmorRenderer` (`flow`, `flowHand`), `client/fx/NanoFx`, masques de `tools/gen_suit_models.py` |
| Chutes | `core/combat/FallGuard` |
| Bras en première personne | `client/mixin/FirstPersonHandsAndItemsRendererMixin`, `client/fx/ArtilleryFx`, `Mark85Fx`, `NewSuitsFx`, `client/anim/Gesture` ; exemple d'un second bras dessiné soi-même : `CasePose`, `client/render/OwnCase`, `HammerSpinView.turnOwn` |

### Mods facultatifs, déjà vérifiés
- **Simple Voice Chat** : `fabric-2.6.28+26.3` existe. API `de.maxhenkel.voicechat:voicechat-api:2.6.27`, dépôt Maven `maven.maxhenkel.de`. **Licence à lire avant de s'en servir.** En compilation seulement ; le greffon n'est chargé que si le mod est là.
  - `VoicechatPlugin` : `getPluginId`, `initialize`, `registerEvents`.
  - `ClientReceiveSoundEvent.EntitySound` : `getRawAudio` / `setRawAudio`, identité de l'entité qui parle, 960 échantillons de 16 bits par trame. C'est là que se met le filtre du casque, chez celui qui écoute ; l'état du casque des autres est déjà connu de tous. Garder l'état du filtre d'une trame à l'autre, par personne, sinon il claque.
  - `ClientSoundEvent` : le micro avant l'envoi. `MicrophonePacketEvent` : côté serveur.
  - À essayer en premier : Vosk et Simple Voice Chat sur le même micro, sous Windows.
- **Create** : pour 26.3 c'est **Create Fly**, `maven.modrinth:create-fly:26.3-6.0.9-3`, paquet `com.zurrtum.create`, déjà dans `build.gradle` ; tout reste dans `compat/create`. Vitesse et charge : `KineticBlockEntity`, `KineticNetwork`, comme le font `SpeedGaugeBlockEntity` et `StressGaugeBlockEntity`. Liens de redstone : `RedstoneLinkNetworkHandler`, `IRedstoneLinkable`.

### Fini quand
- **A** : chaque recette du tableau passe par un circuit, aucune boucle, un test parcourt toutes les recettes depuis les matières de base ; l'histoire se joue encore ; les armures déjà fabriquées ne changent pas.
- **B** : un relais obéit, un capteur dit vrai pour chaque machine, un câble coupé les fait disparaître, sans courant le serveur s'éteint et les relais ne bougent pas ; un inconnu n'obtient rien, un autorisé commande la base mais pas les armures ; tout revient après avoir quitté le monde, et dans un tronçon non chargé rien n'est inventé.
- **C** : filtre seulement casque fermé, coupé dans les réglages, aucun effet sans le mod ; mesuré sur un son connu, pas seulement à l'oreille.
- **D** : l'usure baisse, les lingots et le courant partent, elle s'arrête s'il en manque et le dit ; jamais pendant que l'armure est en route.
- **F** : phrases en français et en anglais, noms choisis par le joueur, routine, alertes sans répétition ; à deux joueurs, chacun ses droits.
- **G** : l'écran tient sur la plus petite fenêtre, liste longue comprise ; un nom que JARVIS ne peut pas entendre est signalé.
- **H** : vrai avec Create, absent sans lui, et le jeu démarre dans les deux cas.
- **I** : une image par arme et par armure, main droite et main gauche, champ de vision étroit et large ; rien ne cache la visée.
- **J, K** : GIFs vus par l'auteur ; intacte, l'armure est identique à aujourd'hui ; la répartition est testée seule ; à deux joueurs, l'autre voit la même chose.
- **Partout** : textes français (vouvoiement) et anglais, README, une scène par chantier qui attend un état et non une durée, et qui appuie sur une action et non sur une lettre : les joueurs changent leurs touches.

### L. Arrivée de la Mark VII (ajout du 29/12/2026)
D'après la chute de la tour dans *Avengers*. Modèles, textures et mouvements à nous. Le pod se déplie en armure ouverte et se referme sur son porteur, au lieu d'envoyer les pièces une à une. La Hulkbuster garde son arrivée.
- **En chute** (au moins 12 blocs de vide dessous, ni vol, ni élytres, ni eau) : le porteur bascule à plat ventre, bras écartés, les bracelets clignotent ; le pod le rattrape par le haut, se cale sur lui, s'ouvre (panneaux, bras mécaniques), se plaque sur son dos et se referme : torse, bras, jambes, masque en dernier. Les propulseurs s'allument et le redressent.
- **Au sol** : le même pod arrive debout derrière lui et se referme sur lui.
- **Première personne** : les bras mécaniques passent devant, les gants se ferment, le masque descend, l'affichage s'allume.
- **Durées** : environ 3 s ; en chute, accélérée selon le temps qui reste avant le sol, jusqu'à 2,5 fois. Sol touché avant la fin : dégâts normaux, et l'armure finit de se fermer.
- Une pièce n'est portée qu'une fois fermée. Mort, déconnexion, autre dimension, serveur arrêté : mêmes garanties qu'avant, rien ne se perd.
- **Fini quand** : images du pod déplié puis GIFs vus par l'auteur (chute, sol, première personne) ; à deux joueurs, l'autre voit la même chose.

### Réglages proposés, à ajuster en jeu
Enceinte : 12 blocs. Réserve du serveur : une minute sans courant. Noms : 32 caractères. Relais et capteurs : 64 par serveur. Nanites : passage d'une partie à l'autre en 5 à 10 ticks ; minimum de 25 % sur le casque et le torse.

### Questions encore ouvertes
Aucune ne bloque. En attendant une réponse, garder le comportement actuel.
- L'armure de Thanos doit-elle prêter de la vie comme les autres ? La lampe du réacteur doit-elle briller sur une personne protégée ? Une armure portée par quelqu'un doit-elle être rappelée en premier ?
- Mjolnir qui tourne doit-il aussi dévier les flèches et les tirs ? La Volée (`slam_volley`) doit-elle perdre sa touche ?
- Les armures seules traversent les plafonds : accepté pour l'instant.
- Sons : gardés tels quels, à revoir plus tard.

### Aussi à faire, hors de ce plan
- Si ce n'est pas dans `master` : les scènes sur GitHub (branche `ci/scenes`), les essais de la nuit, le choix des scènes selon les changements, plusieurs scènes par lancement, les scènes qui appuient sur des actions et la scène `rebound` avec toutes les touches changées.
- Ensuite : la chaîne de production des armures (1.10.6), puis les branches de Black Panther, Spider-Man et Ant-Man ; les symbiotes plus tard, sur le système des nanites.
