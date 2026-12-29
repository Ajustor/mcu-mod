# JARVIS dans la base

Demandé par l'auteur le 29 décembre 2026 pour la 1.10.5. Plan validé par lui le même jour ; rien de codé.

Ses mots : un bloc pour parler à JARVIS dans la base sans lunettes ; il répond à son propriétaire et aux personnes autorisées ; déclencher des éléments de la base sans équipement ; avec Create, régler des relais de redstone, connaître l'état des réacteurs et les tr/min, par des capteurs à brancher ; demander l'état des armures ; si possible, un système de production et de réparation des armures ; avec le mod de chat vocal, moduler la voix, par exemple en armure.

## 1. Les blocs
- **Serveur JARVIS** : un par base. Il a un propriétaire, une liste d'autorisés, son assistant (JARVIS, FRIDAY, EDITH, KAREN) et un écran qui montre tout ce qui est branché. Il consomme du courant Stark.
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

## 5. Décidé avec l'auteur le 29 décembre 2026
- Ordre : la 1.10.4 (commandes et vol de Thor) d'abord, puis ce plan.
- **1.10.5** : sections 1 à 3, et la réparation. **1.10.6** : la chaîne de production, avec ses animations. Les branches de Black Panther, Spider-Man et Ant-Man viennent après.
- Les personnes autorisées commandent la base et demandent son état ; elles n'appellent ni n'envoient les armures du propriétaire.
