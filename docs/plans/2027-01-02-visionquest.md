# 1.17 : *VisionQuest*, les nanorobots et le corps qui en est fait

Demandé par l'auteur le 2 janvier 2027 : le contenu de la série, avec les nanorobots et le corps fait de nanorobots. **Validé par l'auteur le même jour, avec ses compléments ; rien n'est codé.**

## Dans la série (octobre-novembre 2026, huit épisodes)
D'après des récapitulatifs, pas la série elle-même. Aucun ne décrit l'aspect des nanorobots ni celui du corps d'Ultron : à regarder sur des images avant de dessiner.
- Les nanorobots de Jocasta, environ vingt milliards, devaient servir à Virgil Horton pour contrôler les humains. Ils ont aussi changé Lisa Molinari : des bras robotiques en plus.
- Ultron, jeté dans le nuage, s'y forme un corps et tue Horton. Il rappelle ensuite l'essaim, qui se détruit. Quelques nanorobots lui survivent.
- L'esprit de Vision est une maison : J.A.R.V.I.S., F.R.I.D.A.Y., E.D.I.T.H., DUM-E et U y ont forme humaine, Ultron est enfermé au grenier.
- Paladin, chasseur de primes, poursuit Vision. Jocasta est une synthézoïde faite de pièces de Vision.

## Ce que le mod a déjà
Les corps en attente et leur liste, les trois tenues de Vision dont celle de *VisionQuest*, l'esprit d'Ultron qui reste dans le corps de Vision (1.16.0), les nanorobots des Mark 50 et 85, les contrats et les chasseurs de primes.

## Décidé par l'auteur
1. **Un vrai gameplay de machine** : le joueur se stocke dans un **serveur**, et se sert des corps qu'il veut pour se déplacer dans le monde.
2. **Tout joueur synthézoïde peut devenir des nanorobots**, Vision comme Ultron.
3. **Changer de taille à volonté** : plus on est grand, plus cela prend de nanorobots.
4. **La maison** est une dimension propre à chaque joueur, sans monstre, aménageable. Il peut y inviter d'autres joueurs. Son corps reste inerte pendant qu'il y est.
5. **Un corps de Vision qu'on quitte garde l'apparence définie.**
6. **La maison est le cœur du serveur** : la dimension personnelle est l'intérieur de la machine, et on y commande tout ce qui y est branché.
7. **Des caméras** se posent dans le monde réel, et des **télévisions** dans la maison montrent en temps réel ce qu'elles voient.
8. **Depuis la maison** : lancer des fabrications, se servir des coffres branchés, et préparer un corps dans une **cuve** branchée.
9. **Une salle privée** où l'on peut choisir de mourir, pour se réincarner en humain.
10. **Le serveur en panne** : sans courant, les corps marchent toujours, mais on ne peut plus en changer. Serveur détruit et dernier corps perdu : la vraie mort, et l'on réapparaît humain.

11. **Un corps féminin au choix** : celui de Jocasta, fait à partir du corps d'Ultron du mod (`UltronBody`), affiné et allégé. Ce n'est pas qu'une alliée : tout joueur synthézoïde peut le fabriquer et l'habiter, avec les mêmes capacités que les autres corps.
12. **Les dessins suivent ses consignes** : couleurs et coupe reconnaissables, proches du personnage, détails propres au mod ; rendu montré avant de publier. Repère : la tenue cosmique de la 1.15.5.
13. **Sans fil** : capteurs, caméras, coffres, cuves et machines se relient aussi au serveur sans câble, pour ne pas multiplier les contraintes.

## Comment (proposé)
### 1.17.0 : le serveur, les corps, les nanorobots

**L'essaim, décidé par l'auteur (2 janvier 2027)** :
- il **vole librement**, et **plus vite qu'un corps** ;
- on passe **facilement** du mode essaim au mode corps, et retour : une seule commande ;
- on peut **laisser un morceau** de l'essaim quelque part ;
- il est **presque invisible**, sauf accroupi : il se regroupe alors en une masse, un nuage dense et bien visible ;
- le **morceau laissé** sert à **voir à travers lui** et à **s'y reformer** ;
- regroupé, l'essaim **blesse la cible qu'il entoure** : dégâts légers mais continus.

Le **claquement de doigts garde ses dix minutes de repos**, seul de tous les pouvoirs des Pierres (confirmé par l'auteur).

Le **corps féminin** est un modèle original : son nom, sa silhouette et ses couleurs à lui. Rendus montrés à l'auteur avant de publier.
- **L'apparence** : le corps vide garde déjà sa tenue et son nom. Il doit garder aussi le visage humain emprunté (`Disguise`, abandonné aujourd'hui dans `SynthMind.possess` et `human`) et les Pierres cachées (`STONES_HIDDEN`), et les rendre à qui y revient.
- **Le serveur** : le serveur JARVIS de la base reçoit l'esprit. De là, on choisit un corps dans la liste (`SynthBodies`), on en change ou on y revient. Un corps détruit ramène au serveur au lieu de tuer. Le corps humain dort, comme aujourd'hui.
- **Le corps de Jocasta** : modèle à part, parti de celui d'Ultron (taille et épaules plus fines, plaques moins nombreuses, tête à elle), au choix quand on prépare un corps. Le choix ne change que l'apparence.
- **Les nanorobots** : une cuve en produit avec du vibranium et de l'énergie ; un corps en porte une réserve.
- **Le corps de nanorobots** : n'importe quel corps synthétique se défait en nuage (un trou d'un bloc, un coup évité) et se reforme. Il forme une lame, un bouclier, des bras en plus, se répare sur sa réserve et en reprend sur le métal. La foudre disperse le nuage. **Aucun effet sur la voix avec un corps de nanorobots** (demande de l'auteur, 2 janvier 2027) : dans le chat vocal, on entend la voix naturelle du joueur, en nuage **comme une fois le corps reconstitué**, même avec l'apparence d'Ultron (`Helmet.ULTRON`). À vérifier dans `HelmetScenes`.
- **La taille** : de tout petit à géant, au choix. Petit, on rend des nanorobots à la réserve ; grand, on en immobilise, et il en faut pour tenir. Pas assez de place : on ne grandit pas.
- **L'essaim** retourne un monstre contre les autres, jamais un joueur.

### 1.17.1 : la maison, cœur du serveur
- On y entre depuis un corps synthétique ou depuis le serveur ; stocké sans corps, c'est là qu'on est. Sa porte donne la liste des corps.
- Une dimension par joueur, créée à la première visite (le mod sait ouvrir des mondes en jeu depuis la 1.16.0). Une maison de départ, qu'on modifie librement ; aucun monstre.
- L'inventaire suit le joueur, comme quand on change de corps.
- L'invité accepte, et son propre corps reste inerte aussi. Il ne casse et ne pose que si l'hôte le permet ; il ne commande rien de la base sans être autorisé sur le serveur.
- Un corps inerte peut être attaqué : on est prévenu, et on peut en revenir aussitôt.
- **Le pupitre** : les coffres et les fabrications du réseau Stark, avec les règles du serveur JARVIS (`BaseCrafts`, coffres branchés) ; ce qui est débranché ou sans courant y est éteint.
- **La cuve** branchée : on y prépare un corps depuis le pupitre (modèle, apparence, nom), avec ce que contiennent les coffres. Prêt, il s'ajoute à la liste.
- **La salle privée** : on y choisit de mourir. Demande confirmée par un geste tenu. L'esprit quitte la machine et l'on réapparaît humain, avec ses voies ; les corps restent là où ils sont. Réservée à l'hôte, jamais à un invité.
- JARVIS, FRIDAY et EDITH y ont un visage ; le grenier d'Ultron s'y ouvre.

- **Le sans-fil** : chaque appareil se relie au serveur par câble, ou à distance avec un lien posé une fois (clic sur le serveur, puis sur l'appareil), dans la portée d'un émetteur alimenté. Le lien porte les ordres et les mesures, pas le courant : les machines gardent leur alimentation. L'écran du serveur liste les appareils des deux sortes ; les câbles déjà posés marchent comme avant. À prévoir dès la 1.17.0 pour la cuve.

### 1.17.2 : les caméras et les télévisions
- La caméra se pose, s'oriente, porte un nom et se branche au réseau. La télévision, d'un bloc ou en mur, choisit sa caméra.
- L'image est le vrai monde, rendu comme à travers un portail (le mod sait déjà montrer une autre dimension en direct). À mesurer d'abord : plusieurs écrans allumés coûtent cher, donc une image moins fréquente au loin et un nombre limité d'écrans vivants à la fois.
- Seuls ceux que l'hôte a laissés entrer voient ses écrans.

### 1.17.3 : Jocasta et Paladin
Jocasta, alliée qu'on réveille au berceau, qui répare les corps. Paladin, chasseur de primes, vient pour qui est synthézoïde ; son contrat.

### 1.17.4 : le nuage
Le manoir de Horton, le ciel couvert de nanorobots, et Ultron qui s'y forme un corps, en boss à plusieurs.
