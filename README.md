# MCU (Fabric 26.3) — usage privé

Mod Minecraft **privé** (ne pas redistribuer) reprenant l'univers MCU, une version majeure par Phase (`1.x` = Phase 1).
Spécification : [`BRIEF.md`](BRIEF.md).

## Docs
1. [`docs/01-audit-26.3.md`](docs/01-audit-26.3.md) — versions verrouillées, changements 26.x, portails/shaders, plan de vérification
2. [`docs/02-blueprint.md`](docs/02-blueprint.md) — arborescence, classes clés, armures Phase 1, réseau, sauvegarde, reste à faire
3. [`docs/03-blockbench-datagen-checklist.md`](docs/03-blockbench-datagen-checklist.md) — assets, émissifs, datagen, recette de test
4. [`docs/palette.json`](docs/palette.json) — charte couleurs

## Build
Prérequis : JDK **25+** (Minecraft 26.3 exige Java 25).

```bash
# si JAVA_HOME système < 25 :
JAVA_HOME="C:/Program Files/Java/jdk-26.0.2" ./gradlew build        # compile + tests unitaires
JAVA_HOME="C:/Program Files/Java/jdk-26.0.2" ./gradlew runDatagen    # régénère src/main/generated (démarre un env. client)
cd tools && python gen_suit_models.py && python gen_hero_assets.py && python gen_phase2_assets.py && python gen_carriers.py && python gen_worldgen.py && python gen_drawn_icons.py && python gen_hydra.py   # assets dessinés en code
```

Pousser un tag `v…` construit le `.jar` sur GitHub avec la version du tag ; il se récupère dans **Actions**, sur l'exécution, sous *Artifacts* (`.github/workflows/build.yml`). Les versions publiées sont dans **Releases**, avec leur `.jar` ; chacune est annoncée sur Discord :

```bash
git tag v1.0.1 && git push origin v1.0.1
```

## Contenu
- **Histoire** : le journal (**Y**) dit quoi faire et dans quelle direction ; rien n'est obligatoire. Tout commence à un avant-poste du S.H.I.E.L.D., où attend **Nick Fury** ; son **bipeur** (fabricable aussi) le fait venir où que vous soyez. Acte 1 : HYDRA, ses avant-postes, ses laboratoires et sa forteresse, où attend **Crâne Rouge**. À plusieurs, un combat compte pour tous ceux qui sont là. Couper l'émetteur d'une base empêche les renforts. En mode Paisible, HYDRA n'existe pas.
- **Phase 1** : prototype de vol, Mark I à X (station d'enfilage, valise de la Mark V, bracelets et pod de la Mark VII), Réacteur Arc, bouclier en vibranium, Mjolnir, Hulk, Tesseract, minerais et structures.
- **Phase 2** : arts mystiques, portails, Dimension Miroir, Œil d'Agamotto, cape de lévitation, agent du S.H.I.E.L.D., Pierres de l'Infini, Vision et Ultron, Mark 42 et 43, Hulkbuster.
- **Phase 3** (en cours) : Black Panther (herbe-cœur près des météorites de vibranium, combinaison qui garde l'énergie des coups), Spider-Man (balancement au bout d'une toile, murs et plafonds, toiles qui immobilisent, sens d'araignée), Ant-Man (rétrécir, devenir géant, disques Pym, fourmis), Mark 46 et 47, Mark 50 (nanites : lame, bouclier, canon ou marteau), Stormbreaker, le Bifrost, Asgard, Nidavellir et Vormir, le Benatar (une épave à réparer, puis un vaisseau à quatre places), l'espace sans écran de chargement entre la Terre, Vormir, Titan et Nidavellir, ses astéroïdes de vibranium et de palladium, et de quoi y respirer : combinaison, masque et bouteilles d'oxygène, Mark 39.
- **Stormbreaker** : forgée à Nidavellir (cinq lingots d'Uru et deux rameaux de Groot), jamais à l'établi. L'Uru est un minerai rare du fond de l'Overworld (sous y -36, pioche en diamant, haut fourneau) ; les rameaux sont dans les coffres de Morag. La hache n'obéit qu'à qui a les pouvoirs de Thor.
- **Bifrost** (**N**, Stormbreaker en main) : accroupi, choisir la destination ; debout, maintenir la touche. Il emporte vos animaux et les joueurs accroupis près de vous, dans n'importe quelle dimension.
- **Asgard** : une dimension à part entière (cité d'or, pont arc-en-ciel, îles au-delà de la mer). On y va par le Bifrost ou par un portail, on en repart en parlant à **Heimdall**, à l'observatoire, même sans pouvoir. Un forgeron y vend de l'Uru. Tomber dans le vide ramène à l'observatoire.
- **Appel à Heimdall** (**N** maintenu, avec les pouvoirs de Thor, même les mains vides) : il vous amène à Asgard, d'où il vous envoie où vous voulez, Nidavellir compris. Seule Stormbreaker commande le Bifrost ; Mjolnir ne l'appelle pas. Si l'on pratique aussi les arts mystiques, **N** reste aux lieux des portails : l'appel attend à droite de l'écran **K**, à glisser sur une autre touche.
- **Nidavellir** : l'anneau des nains autour d'une étoile mourante. Mettre les matériaux dans le creuset (**Mjolnir** : cinq lingots d'Uru et deux cuirs ; **Stormbreaker** : cinq lingots d'Uru et deux rameaux de Groot), puis tenir dix secondes la commande de l'iris. L'étoile brûle, deux fois moins qui a les pouvoirs de Thor : sans eux, prévoir une armure ou des soins, ou se relayer. Accroupi, main vide, on reprend les matériaux. **Eitri** appelle Heimdall pour qui veut repartir.
- **Espace** : montez avec le **Benatar**, on quitte la Terre sans écran de chargement. Visez une planète pour voir sa distance ; **sprint** maintenu, on saute jusqu'à elle. Accroupi, on sort du vaisseau si l'on a de quoi respirer : **combinaison spatiale** complète (deux **bouteilles d'oxygène**) ou **masque des Gardiens** (une seule, emplacement Visage), ou la **Mark 39** ou la **Mark 50** au casque fermé, sans bouteille. Les bouteilles (cinq minutes) se remplissent au **compresseur d'oxygène**, avec de la glace s'il n'y a pas d'air, ou lentement à bord. Dehors, **saut** et **accroupi** pour monter et descendre.
- **Titan** : on s'y pose avec le Benatar. Tout y pèse moins lourd : on saute plus haut, on tombe en douceur, et l'on y respire. Une cité en ruine, des roues géantes brisées, des morceaux de lune en suspension et, à l'ouest de l'aire d'atterrissage, l'épave d'un vaisseau en anneau avec quatre coffres.
- **Pierres de l'Infini** : nue, une pierre brûle qui la porte (cinq secondes, puis elle explose) ; il faut un objet ou une orbe pour la contenir. En main, **G** libère son pouvoir.
  - **Espace** : poser le Tesseract et le casser accroupi, il se brise pour de bon. Saut (**V**), portails à la fumée bleue (**G**, destinations **N**), avec le Tesseract aussi.
  - **Temps** et **Esprit** : dans l'Œil d'Agamotto et dans le **sceptre de Loki**, gardé dans une base d'HYDRA. Accroupi, clic droit : retirer ou remettre la pierre. L'Esprit fait combattre un monstre pour vous.
  - **Puissance** : caveau de Morag. **Réalité** : monolithe noir.
  - **Âme** : sur **Vormir**, un monde où mène le Bifrost. Monter le sentier avec un animal apprivoisé ; l'autel annonce le prix, accroupi on accepte : l'animal meurt pour de bon. La pierre montre les êtres vivants à travers les murs. Le gardien, au pied du sentier, vous renvoie où vous voulez.
- **Vision** : coucher un corps de vibranium dans un **berceau de régénération**, y ajouter la pierre de l'Esprit, puis attirer la foudre tout près. Il vous suit ou garde un lieu (main vide), traverse les murs, tire du front et peut soulever Mjolnir. Accroupi, main vide : il s'éteint et rend sa pierre et son corps.
- **Ultron** : un corps d'Ultron et un réacteur ARK dans le berceau. Il reste vide tant que personne n'y entre.
- **Lien neuronal** : clic droit sur Vision ou sur le corps d'Ultron pour y envoyer votre esprit. Vos pouvoirs acquis par le corps restent dans le vôtre, qui dort là où vous l'avez laissé et peut être tué. **Z** maintenu pour y revenir. Machine détruite : vous vous réveillez chez vous. Vrai corps tué : vous continuez à vivre dans la machine. Le lien neuronal mène aussi d'une machine à l'autre : Ultron peut fabriquer Vision et s'y transférer.
- **Gant de l'Infini** : forgé à Nidavellir (cinq lingots d'Uru et deux blocs d'or). Accroupi, clic droit : y sertir une pierre portée ; clic droit sur le gant dans l'inventaire : retirer celle en service. **V** change de pierre, **R** et **G** sont ses deux pouvoirs. Chaque usage remplit la jauge de surcharge, deux fois moins vite pour Hulk, Thor, Vision et Ultron.
- **Claquement de doigts** (six pierres, **Z** maintenu trois secondes) : un être vivant sur deux disparaît, joueurs et animaux compris, dans toutes les zones chargées de tous les mondes. Les vôtres aussi. Le porteur y survit de justesse et doit attendre dix minutes avant de recommencer.
- **Armures qui s'ouvrent** : les Mark 43, 46 et 47 s'ouvrent pour laisser entrer et sortir leur porteur (**B** pour en sortir, clic droit pour y entrer), la Mark 42 aussi quand on la pilote à distance (**J**).
- **Mark 42 et Mark 50 par parties** : accroupi + **B** ouvre un panneau où l'on appelle ou renvoie chaque partie (casque, torse, bras, gants, jambes, bottes). Chacune apporte ce qu'elle sait faire : les bottes volent, un gant tire, le bras droit et le gant de la Mark 50 font ses armes. Moins la Mark 50 en déploie, plus il lui reste de nanites.
- **Forme astrale** (arts mystiques, niveau 8, **H**) : votre esprit quitte votre corps, vole et traverse les murs, invisible et hors d'atteinte, mais sans mains. Le corps reste endormi avec son armure : les monstres l'attaquent, et s'il meurt vous mourez avec lui. L'énergie mystique baisse peu à peu ; à zéro, ou avec la même touche, vous y revenez. Cent blocs au plus, dix de plus par niveau.
- **Maîtrise** : à partir du niveau 10, les pouvoirs appris ou dans le sang se rechargent et se préparent de plus en plus vite (au niveau 20 : recharge −40 %, préparation −50 %). Pas les armures d'Iron Man, les Pierres ni les disques d'Ant-Man.
- **Villageois** : maître des arts mystiques (un dans chaque Sanctum, il vend le livre qui apprend la magie), ingénieur Stark, marchand du Wakanda. Chacun a son bloc de métier à fabriquer.

**Réacteur Arc** : quatre versions, chacune fabriquée à partir de la précédente (palladium, perfectionné, nouvel élément, nanotechnologique). Plus d'énergie, plus de dégâts, moins de chaleur. Clic droit pour poser la nouvelle, l'ancienne est rendue.

**Batterie du réacteur** : elle se recharge en une demi-minute sans armure, très lentement avec, et pas du tout en vol. Trois améliorations se fabriquent et s'ajoutent d'un clic droit au réacteur que vous portez, trois fois chacune : cellule de réserve, bobine de recharge (sans armure), micro-générateur (en armure). Elles restent quand vous changez de réacteur.

**Affichage du casque** : dans une armure d'Iron Man, casque fermé, vous lisez cap, altitude, vitesse, heure, biome, météo, charge du réacteur et temps restant, état de chaque pièce d'armure, créatures hostiles autour de vous et vie de ce que vous visez. Les **lunettes connectées** (équipement de héros, emplacement Visage) en montrent une partie, et où sont vos autres armures. Sans casque ni lunettes, les jauges d'énergie et de chaleur ne s'affichent pas : regardez la lueur sur votre poitrine.

**Moteur Arc** (avec le mod Create) : un bloc qui fait tourner un arbre. Clic droit avec un réacteur Arc pour le brancher à l'arrière, ou pour remplacer celui qui y est ; accroupi, main vide, pour le reprendre. Les deux premiers réacteurs brûlent des lingots de palladium, que l'on ajoute à la main ou par un entonnoir. La vitesse se règle sur le bloc, comme sur les machines de Create ; un signal de redstone l'arrête.

Les structures se trouvent avec `/locate structure mcu:` suivi de `mjolnir_crater`, `tesseract_shrine`, `vibranium_meteorite`, `sanctum`, `morag_vault`, `dark_monolith`, `hydra_base`, `shield_outpost`, `hydra_outpost`, `hydra_laboratory` ou `hydra_fortress` (dans les zones pas encore explorées par une version plus ancienne).
- **Commun** : voies de héros, niveaux, arbre de compétences (**K**), huit touches assignables (R G V Z B N H J), équipement de héros (**I**), casque à ouvrir ou fermer (**U**), journal des missions (**Y**). On ne voit que les voies que l'on possède.
- **Assistant** (JARVIS, FRIDAY, EDITH ou KAREN), casque d'armure fermé ou lunettes connectées sur le nez : `/jarvis <phrase>` ou à la voix, en français ou en anglais. « Jarvis, appelle la Mark 7 », « renvoie mon armure », « rapport », « décolle », « analyse la cible », « pilotage à distance », « que peux-tu faire ? ». Il prévient aussi quand l'énergie, une pièce d'armure ou l'oxygène vient à manquer. Réglages (nom, voix, volume, micro, langue du mod) : bouton sous l'écran d'équipement (**I**), ou Mod Menu ; gardés dans `config/mcu-client.json`.
- **Micro** : coupé tant qu'on ne l'active pas, ouvert seulement quand l'assistant est là. Tout est reconnu sur l'ordinateur par [Vosk](https://alphacephei.com/vosk/) (licence Apache 2.0), dont le modèle (environ 42 Mo par langue) est téléchargé à la demande. Les voix sont celles du système ; sans voix, les réponses restent écrites.
- **Pouvoir de départ** : à la première connexion, chacun choisit une voie, livrée avec son équipement, ou reste un simple humain. `config/mcu.json`, `starting_power` : `choice` (choisir), `none` (humain), `random` (au hasard) ou une voie imposée à tous (`iron_man`, `soldier`, `thor`, `hulk`, `mystic`, `agent`, `panther`, `spider`, `ant_man`). En jeu : `/mcu config starting_power <valeur>` (opérateur). Pour un seul monde : règle de jeu « Pouvoir de départ ».
- **Pouvoirs incompatibles** : Hulk ne se cumule ni avec le réacteur, ni avec le sérum, Thor, Spider-Man ou Black Panther. Thor ne porte pas de réacteur : il faut le retirer avant de soulever Mjolnir. Spider-Man ou Black Panther, pas les deux.
- **Portails** : on voit et on traverse en direct, même à des milliers de blocs ou dans une autre dimension ; à plat sous ses pieds ou au-dessus de sa tête selon où l'on regarde ; on mine à travers ; destinations personnelles (**N**), puis coordonnées libres.

Suite du projet et façon de le reprendre : [`docs/04-reprise.md`](docs/04-reprise.md).

Détail des capacités : [`docs/02-blueprint.md`](docs/02-blueprint.md) §7 et §8.
