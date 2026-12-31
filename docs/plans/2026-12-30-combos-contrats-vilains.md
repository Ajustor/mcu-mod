# 1.11 : combos d'équipe, contrats et vilains

Plan écrit le 30 décembre 2026. **Validé par l'auteur le jour même**, avec ses réponses (voir « Décidé » à la fin). Il a voulu qu'on puisse jouer un vilain, sans être obligé de servir le S.H.I.E.L.D. Rien n'est codé.

## Pourquoi
- Après Thanos (niveau 20), il reste 9 800 points d'expérience jusqu'au niveau 30, et seules les primes quotidiennes de boss et d'événements les donnent.
- À plusieurs, chacun se bat à côté des autres, jamais avec eux.
- Tout le monde est un héros : HYDRA tire à vue sur tous les joueurs, et la seule voix qui donne du travail est celle de Fury.

**But** : toujours quelque chose à faire, seul ou à plusieurs, du côté que l'on veut ; aucune partie commencée ne change de camp toute seule.

## 1. Les camps

| Camp | Qui donne le travail | Qui tire à vue |
|---|---|---|
| **Indépendant** (tout le monde au départ) | Fury, comme aujourd'hui | HYDRA, comme aujourd'hui |
| **S.H.I.E.L.D.** | Fury | HYDRA |
| **HYDRA** | Strucker, Zemo et Crâne Rouge, chacun chez lui | le S.H.I.E.L.D. |

- **Aucun pouvoir ne dépend d'un camp, aucun camp ne donne de pouvoir** : un Iron Man peut servir HYDRA, un Loki ou un Docteur Octopus peut servir le S.H.I.E.L.D. ou personne. Aucune capacité, aucun arbre, aucune recette ne regarde le camp.
- **Une partie existante reste indépendante** : rien n'y change tant que l'on n'a pas choisi.
- **Entrer au S.H.I.E.L.D.** : accepter un premier contrat de Fury.
- **Entrer à HYDRA** : les officiers laissent parfois un **insigne**. Le porter en main fait baisser les armes dans la base de Strucker, et le journal y mène : il propose, on accepte ou non.
- **Trahir** : on peut changer de camp, une fois par jour de jeu. La confiance gagnée dans l'ancien est perdue, et il envoie une équipe une fois.
- **Frapper les siens** : un coup perdu est pardonné ; tuer un des siens retire de la confiance. À zéro, on est chassé.

### L'histoire pour un vilain
Les cinq actes restent ceux des héros. Passé à HYDRA, on ne perd aucune mission : celles de Fury sont en pause et reprennent si l'on revient. Fury ne tire pas, il refuse de parler.

À la place, une courte suite d'HYDRA, **quatre missions** dans les lieux qui existent :

| Mission | Ce que l'on fait |
|---|---|
| L'insigne | aller voir Strucker, lui rapporter des cellules de Tesseract |
| Coupez les têtes | faire tomber un avant-poste du S.H.I.E.L.D. |
| Ce que PEGASUS cachait | prendre le journal du projet, le porter à Zemo |
| Devant le Crâne | être reçu par Crâne Rouge, qui ne se bat pas contre les siens |

### Les trois d'HYDRA

| Qui | Où | Ses contrats |
|---|---|---|
| **Le baron Strucker** | la base d'HYDRA, celle du sceptre | récupération, sabotage |
| **Le baron Zemo** | le laboratoire d'HYDRA | cible, extraction |
| **Crâne Rouge** | la forteresse | défense, et les contrats prioritaires |

Ils restent dans leur lieu, on va les voir. Crâne Rouge est un boss pour les autres : pour ceux d'HYDRA il attend sur son trône sans se battre, et il ne se lève que si un ennemi entre ou si on le frappe. Vaincu par quelqu'un, il revient pour les siens au bout de trois jours de jeu, comme sa garnison.

Ultron, Hela, Dormammu et Thanos restent les ennemis de tout le monde. Un vilain peut les combattre et participer à leurs événements.

## 2. Les contrats

### La règle
- Un onglet **Contrats** dans le journal (**Y**, aucune touche nouvelle), ouvert dès la première rencontre avec Fury ou l'un des trois d'HYDRA. On accepte dans le journal, sans refaire la route à chaque fois.
- **Trois offres**, renouvelées chaque jour de jeu. Un seul contrat à la fois ; on peut l'abandonner, sans rien gagner.
- **À plusieurs** : les joueurs du même camp à moins de 48 blocs quand on accepte sont invités, et chacun répond. Les ennemis sont plus nombreux, la récompense est la même pour chacun.
- Le lieu est indiqué comme celui d'une mission : flèche, distance, JARVIS.
- Un contrat dure au plus un jour de jeu après l'arrivée sur place. Terminé, raté ou quitté, il ne laisse ni ennemi, ni bloc, ni objet.

### Les types

| Contrat | S.H.I.E.L.D. | HYDRA | Où |
|---|---|---|---|
| **Cible** | arrêter un officier et son escorte | éliminer une équipe du S.H.I.E.L.D. | en pleine nature, à 200 à 500 blocs |
| **Récupération** | reprendre une caisse volée, la rapporter | voler une caisse, la rapporter | même chose, puis retour au point de rendez-vous |
| **Sabotage** | couper la radio d'un avant-poste | couper celle du S.H.I.E.L.D. | bases existantes, repeuplées pour l'occasion |
| **Extraction** | ramener un prisonnier vivant | faire évader un officier | bases existantes |
| **Défense** (deux joueurs conseillés) | tenir une position, trois vagues | la même, contre le S.H.I.E.L.D. | en pleine nature |

Jamais près du lit d'un joueur, du point de départ ni d'un dôme. Aucun bloc abîmé. Rien pendant une invasion ou un autre événement au même endroit.

### Ce que cela rapporte

| Rang | Confiance demandée | Expérience | Récompense |
|---|---|---|---|
| Simple | 0 | 120 | titane, or, cellules |
| Difficile | 3 contrats | 240 | circuits, vibranium brut |
| Prioritaire | 8 contrats | 400 | lingots de vibranium, pièce rare |

- Trois contrats par jour de jeu, un de chaque rang : 760 points. Du niveau 20 au niveau 30, une treizaine de jours de jeu, soit un peu plus de quatre heures, sans compter les combats.
- Comme pour une mission, tout va à la voie que l'on joue et la moitié aux autres (`HeroExperience.share`).
- Les primes de boss et d'événements restent, une fois par jour. Les contrats s'y ajoutent.
- **Aucune Pierre de l'Infini**, jamais.
- **Confiance au plus haut** : au S.H.I.E.L.D., un agent en renfort sur les contrats ; à HYDRA, deux soldats.

### Camp contre camp
- Deux joueurs de camps opposés peuvent se battre **si le serveur autorise déjà le combat entre joueurs** et s'ils ne sont pas de la même équipe du jeu. Les indépendants ne sont l'ennemi de personne.
- **Contrat disputé** : quand les deux camps ont quelqu'un non loin, une offre peut être la même des deux côtés (la même caisse, la même position). Un seul camp la remporte.
- **Le vainqueur gagne plus** : contrat disputé remporté, récompense une fois et demie et un point de confiance de plus. Le perdant garde un quart de l'expérience.
- **Battre un joueur de l'autre camp** : 60 points d'expérience et un peu de confiance, **une fois par jour de jeu et par adversaire**, pour que deux amis ne se tuent pas en boucle. Rien n'est pris au vaincu.

## 3. Les combos d'équipe

### La règle
- Un joueur **prépare**, un autre **déclenche** dans les trois secondes, sur la même cible ou à côté de l'autre. Aucune touche nouvelle : ce sont les capacités que l'on a déjà.
- Ce qui est prêt **se voit** : un éclat à la couleur du premier héros, visible des seuls alliés. Le nom du combo s'affiche chez les deux.
- Repos de vingt secondes par combo et par duo.
- Alliés : la règle du mod (`Combat.isFriend`). Deux joueurs de camps opposés n'en font pas ensemble ; un indépendant en fait avec tout le monde.
- Aucun bloc abîmé, moitié des dégâts contre un joueur, boss plafonnés comme aujourd'hui.
- **Seul, pas de combo** : ni armures autonomes, ni agents appelés.

### Les combos

| Combo | Prépare | Déclenche | Effet |
|---|---|---|---|
| **Surcharge** | Thor : la foudre tombe près d'Iron Man | Iron Man : unibeam ou répulseur | réacteur rechargé en partie, rayon plus large et plus fort |
| **Coup de gong** | Captain America : bouclier levé | Thor : marteau lancé dessus | onde de choc qui renverse tout autour |
| **Éventail** | Captain America : bouclier levé | Iron Man : tir dessus | le rayon repart en éventail vers les ennemis |
| **Tremplin** | Captain America : bouclier levé | un allié saute dessus | projeté très haut, sans dégât de chute |
| **Tonnerre** | Thor : foudre | Hulk : claquement de mains | l'onde porte la foudre d'un ennemi à l'autre |
| **Étau** | Arts mystiques : bandes ou fouet | Hulk : frappe au sol | la cible liée prend le coup en entier |
| **Coup double** | Agent : morsure de la Veuve | n'importe quelle arme lancée | l'ennemi paralysé est touché à coup sûr, plus fort |
| **Toile sous tension** | Spider-Man : deux ennemis ou plus dans ses toiles | Thor : la foudre, ou le marteau qu'il a fait tourner, sur l'un d'eux | la foudre court le long des fils jusqu'aux autres, à dix blocs, et les étourdit |
| **Énergie rendue** | un allié frappe Black Panther en combinaison | Black Panther : libère l'énergie | pas de blessure, un tiers de la jauge au plus, et une onde plus large et plus forte |
| **Passager** | Iron Man porte Ant-Man petit sur l'épaule, et celui-ci descend en vol | Ant-Man : retrouve sa taille avant le sol | son atterrissage frappe tout autour |
| **Assaut coordonné** | tout le monde | tout le monde | trois capacités de deux joueurs sur la même cible en deux secondes : le dernier coup fait 15 % de plus et fait chanceler |

Le dernier garantit que **toute paire de joueurs a quelque chose**, vilains compris.

Les trois avant le dernier attendaient la 1.10.7, qui a réécrit ces héros.

## 4. Trois pouvoirs de plus
Ils viennent de vilains, mais n'obligent à rien : on les reçoit, on les choisit au début et on les joue dans n'importe quel camp.

### Loki : la magie verte et l'illusion (voie nouvelle)
Reprend ce qui existe : cornes, dagues, déguisement, doubles. Énergie : `MYSTIC_MANA`.

| | Trompeur | Conquérant |
|---|---|---|
| Tronc | trait de magie verte ; double qui attire les ennemis ; disparition courte ; dagues jumelles | |
| Voie choisie | un double explose en lumière quand on le frappe ; dégâts directs −15 % | la magie verte frappe plus fort ; les doubles durent moitié moins |
| Capacité | **Échange** : prend la place d'un de ses doubles | **Lame du trône** : pluie de lames vertes devant soi |
| Aboutissement | se déguiser en un ennemi, les siens ne l'attaquent plus tant qu'il ne frappe pas | l'ennemi touché par la magie verte se bat quelques secondes pour lui, jamais un boss |

### Crâne Rouge : une variante du super-soldat (pas une voie)
La voie de Captain America reste la même pour le corps : force, vitesse, santé, endurance. **Un sérum imparfait**, celui d'Erskine volé par HYDRA, donne la variante.
- Même voie, même niveau, même tronc pour le corps ; le bouclier est remplacé par les **armes au Tesseract** (salve, ruée, rayon du boss, rendus au joueur).
- Deux branches à elle : **Commandant** (ses alliés frappent plus fort) et **Arme vivante** (le Tesseract coule en lui).
- Le visage rouge est un costume que l'on peut cacher sous un masque.
- On passe de l'une à l'autre en prenant l'autre sérum : l'expérience reste, les points sont rendus.

### Docteur Octopus : les bras mécaniques (voie nouvelle)
**Les bras se fabriquent** : harnais de titane, circuits électroniques, quatre bras. Les porter (emplacement du dos) donne la voie ; sans eux, aucune capacité. Ils ont leur énergie et se rechargent sur le courant Stark.

| | Ingénieur | Poigne d'acier |
|---|---|---|
| Tronc | marcher sur les murs avec les bras ; saisir et lancer un ennemi ; coups de pinces ; parer de deux bras | |
| Voie choisie | chaque bras tient un outil ou une arme ; coups −15 % | quatre coups d'affilée ; énergie dépensée plus vite |
| Capacité | **Bras libres** : deux bras se battent seuls pendant qu'on fait autre chose | **Étreinte** : tient un ennemi en l'air, il ne peut plus agir ; jamais un boss |
| Aboutissement | les bras réparent leur porteur et ses alliés | l'ennemi tenu sert de masse |

Base : les quatre pattes d'Iron Spider (`IronSpider`, `SuitLimbsLayer`) et `WallCrawl`. Les bras cherchent vraiment le sol et les murs, on les voit se poser.

**Se soulever** (demandé par l'auteur le 30 décembre) : dans le tronc, donc pour les deux branches. Les bras portent leur porteur au-dessus du sol et marchent pour lui : il enjambe murets, trous et eau. Ce n'est pas voler : il faut un appui (sol, mur, plafond) à portée des pinces, sinon il redescend, sans dégât de chute s'il lui reste de l'énergie. Sauter pour monter, s'accroupir pour descendre. **Hauteur, décidée par l'auteur : 4 blocs, puis 8, 12 et 16** avec une amélioration passive en trois rangs. Les bras s'allongent en sortant du harnais. Proposé : plus on est haut, plus cela coûte d'énergie.
**Protéger** (demandé par l'auteur le 30 décembre) : dans le tronc. Les pinces libres s'interposent d'elles-mêmes. Proposé : elles arrêtent les projectiles et réduisent d'un tiers les coups, contre de l'énergie, avec un court repos par pince ; l'arme lourde d'un boss passe. Tenir la capacité de parade croise deux bras et bloque presque tout devant soi. Une pince occupée (mur, ennemi tenu, minage) ne protège pas.
**Miner** (demandé par l'auteur le 30 décembre) : dans le tronc. Proposé : les pinces libres creusent le bloc que l'on mine, on les voit frapper ; à mains nues elles valent une pioche en fer, avec un outil elles l'accélèrent et ses enchantements comptent. Un peu d'énergie par bloc. Seulement les blocs que le joueur mine et a le droit de casser (protections du serveur respectées). Pour l'Ingénieur : creuser 3 × 3, et rapporter les objets tombés à portée.

**Incompatibles** (`PathConflicts`), proposé : Loki va avec tout sauf Hulk ; Docteur Octopus va avec tout sauf Hulk et Spider-Man ; la variante de Crâne Rouge suit les règles du sérum.

Leurs combos, plus tard : **Mirage** (Loki trompe, un allié frappe dans le dos) et **Lancer d'acier** (Docteur Octopus lance un allié).

## 5. Dans le code
- **Paquets à part**, pour ne pas gêner l'autre ordinateur : `phases/side` (camps), `phases/contract`, `core/combo`, textes dans leurs propres classes. Dans les fichiers communs, une ligne d'enregistrement chacun.
- **Camps** : `Side` (`FREE`, `SHIELD`, `HYDRA`) dans un attachement synchronisé, avec la confiance. Une seule question partout, `Sides.areFoes(a, b)`.
  - `HydraAgent` et `Thrall` visent aujourd'hui tout `Player`, et `ShieldAgent` n'en vise aucun : leur donner un filtre, comme `Wakandan` avec `Grudges`.
  - `Trooper.considersEntityAsAlly` ne connaît que les `Trooper` : y ajouter les joueurs du même camp. `Combat.canHit` aussi, sinon les pouvoirs de zone blessent ses propres soldats.
  - Les bases (`TransmitterBlockEntity`) sont hostiles ou non d'après leur `Post` : cela devient une question par joueur. Deux joueurs de camps opposés dans la même base est le cas à éprouver.
- **Contrats** : `StoryProgress` ne convient pas, ses exploits ne font que monter et ses missions ne se finissent qu'une fois. Un attachement à part compte depuis l'acceptation, avec les mêmes `Goal.Kind` et nourri aux mêmes endroits que `Stories`. Les types sont des données, `data/mcu/mcu/contract/*.json`.
- **Suite d'HYDRA** : un acte de plus, avec un champ facultatif `side` dans `Act`. `Story.open` écarte ce qui n'est pas du bon camp.
- **Combos** : `ComboTracker` ne convient pas, son historique est par joueur, effacé à chaque réussite, et les sorts en dépendent. `TeamComboTracker`, à part et sans classe du jeu : qui, quoi, où, sur qui, quand.
  - Lancer passe par `ServerPlayerCaster.onCast`, mais les coups au but n'y passent pas : il faut un second signal, « ceci a touché cela ».
  - Le bouclier levé n'est pas une capacité lancée : lire `ShieldGuard.isUp`.
  - Une capacité maintenue ne compte qu'à son début : pour l'unibeam, attendre la fin de sa charge.
- **Lieux en pleine nature** : reprendre les règles de `Assaults.unbidden` et `Invasions.landing`.
- **Strucker et Zemo** : des corps modelés comme les autres d'HYDRA (`tools/hydra_bodies.py`), montrés avant d'être retenus. Crâne Rouge a déjà le sien ; lui ajouter un état assis, qui parle.
- **Camp contre camp** : `Player.canHarmPlayer` décide déjà ; le mod n'autorise jamais ce que le serveur refuse. Les victoires sur un joueur vont dans une table datée, comme `WINS`.

## 6. Étapes
Une seule version, la 1.11.0, en trois chantiers.

**Les camps et les contrats**
1. `Side`, qui vise qui, bases par joueur. Tests unitaires d'abord.
2. Contrats : données, offres, onglet du journal, les cinq types côté S.H.I.E.L.D., puis leurs miroirs.
3. L'insigne, Strucker, Zemo, Crâne Rouge sur son trône, la suite d'HYDRA. Captures et GIF à montrer.
4. Contrats disputés et primes de camp contre camp.

**Les combos d'équipe**
5. `TeamComboTracker`, les huit combos, leurs effets. Un GIF chacun.
6. Les trois combos des héros de la 1.10.7, une fois celle-ci publiée.

**Trois pouvoirs de plus**
7. Loki : tronc, branches, icônes, sons.
8. La variante de Crâne Rouge : le sérum, les armes, les branches, le visage.
9. Docteur Octopus : les bras (modèle, mouvement, recette) montrés d'abord, puis la voie.

## 7. Vérifier

**Tests unitaires**
- Camps : une ancienne sauvegarde est indépendante ; qui est l'ennemi de qui, dans les deux sens ; trahir et être chassé.
- Contrats : seul ce qui suit l'acceptation compte ; abandonner puis reprendre repart de zéro ; offres différentes chaque jour, les mêmes après une reconnexion.
- Combos : ordre, délai, repos, un seul joueur ne suffit pas, les combos mystiques sont inchangés.

**En jeu**
- Scènes à créer : `sides`, `contracts` (une partie par type), `hydra_story`, puis `loki_path`, `skull_path` et `octopus_path`.
- Duos à créer : `sides` (camps opposés dans la même base, combat permis puis interdit par le serveur), `rivals` (contrat disputé, prime une seule fois par jour), `contracts` (invitation, départ de l'un au milieu), `combos` (les huit).
- Quitter, mourir, changer de monde ou se déconnecter pendant un contrat : rien ne reste.
- À rejouer : `story`, `hydra`, `loki`, `wakanda`, `branches`.

**Par l'auteur** : Strucker, Zemo et les bras de Docteur Octopus, les GIF des combos, et si un vilain se sent vraiment vilain.

## Décidé par l'auteur, le 30 décembre 2026
1. Des camps seulement : **aucun pouvoir ne dépend d'un camp**.
2. Trois pouvoirs de plus : Loki (magie verte et illusion), Crâne Rouge en variante du super-soldat, Docteur Octopus et ses bras à fabriquer. Les avoir n'oblige pas à être un vilain.
3. Strucker, Zemo et Crâne Rouge donnent tous les trois du travail, chacun dans son lieu.
4. Les joueurs de camps opposés peuvent se battre, et gagner rapporte un bonus.
5. Pas de combo en solo.
6. Une seule version, décidée ensuite : tout sort en 1.11.0.

Reste une proposition à confirmer en jouant : les chiffres (récompenses, bonus du vainqueur) et les incompatibilités des nouveaux pouvoirs.

## Hors de la 1.11
Missions personnelles et rivaux (1.12), Faucon et Soldat de l'hiver (1.12), actes entiers racontés du côté des vilains.

## Décisions de l'auteur ajoutées ensuite
- **Une seule version** : camps, contrats, combos et les trois pouvoirs sortent ensemble en 1.11.0. La 1.11.1 qui suivra est autre chose : la planète Morag, et le monolithe dans le monde des Elfes noirs, avec leurs Pierres (Puissance et Réalité). Elle commence une fois la 1.11.0 publiée, par un plan à valider.
- **Onglets créatifs** : deux, « MCU : héros » (armures, armes et objets rangés par héros, Pierres et Gant) et « MCU : monde » (machines, blocs, matériaux, histoire, contrats). Les objets quittent les onglets du jeu ; un test vérifie qu'aucun n'est oublié.
- **Touches de capacités** : 5 emplacements au lieu de 8 (R G V Z B). Toutes les capacités restent plaçables, le joueur choisit. Les arbres de compétences ne changent pas. Une capacité qui était sur un emplacement supprimé passe sur un emplacement libre, sinon le joueur en est averti une fois.
- **Écran de départ** : humain ordinaire, Iron Man, super soldat, arts mystiques, Hulk, Black Panther. Les autres se gagnent ou se trouvent dans le monde : Thor, agent du S.H.I.E.L.D., Spider-Man, Ant-Man, Docteur Octopus, Loki. Vérifier que chacun s'obtient vraiment en survie. Personne ne perd ce qu'il a déjà.
- **Dimension Miroir vide** : rien n'y naît tout seul, ni créature, ni garde, ni boss d'une base recopiée. Kaecilius y reste. On n'y emmène des ennemis qu'avec la compétence *Prison miroir*.
- **Renoncer à un pouvoir** : un bouton dans l'écran des compétences (K), avec confirmation. Les niveaux et compétences achetées sont gardés, les objets aussi ; le réacteur d'Iron Man est rendu. Pour ravoir le pouvoir, il faut le regagner par son moyen normal, qui doit donc marcher une seconde fois pour chacun. Les arbres ne changent pas.
- **1.11.1, le dôme du Wakanda avec Voxy et des mods d'ambiance** : la cité se voit encore du dehors, il faut la bloquer. Limite déjà écrite dans le blueprint : `DomeVeil` ne cache que ce que le jeu et Sodium dessinent, pas l'image lointaine que Voxy garde sur le disque. Piste : `VoxelIngestMixin` écarte déjà l'espace de Voxy ; lui donner la savane de `DomeMirage` à la place de ce qui est sous le dôme, et remplacer aussi ce qu'il a déjà enregistré, sinon les mondes commencés montreront toujours la cité. Vérifier de près, de loin, de haut, dôme ouvert et fermé, avec et sans Voxy, puis avec les mods d'ambiance (brume, particules, lumières, sons), un par un, pour trouver lesquels trahissent la cité.
