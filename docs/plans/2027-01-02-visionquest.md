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

## Comment (proposé)
### 1.17.0 : le serveur, les corps, les nanorobots
- **L'apparence** : le corps vide garde déjà sa tenue et son nom. Il doit garder aussi le visage humain emprunté (`Disguise`, abandonné aujourd'hui dans `SynthMind.possess` et `human`) et les Pierres cachées (`STONES_HIDDEN`), et les rendre à qui y revient.
- **Le serveur** : le serveur JARVIS de la base reçoit l'esprit. De là, on choisit un corps dans la liste (`SynthBodies`), on en change ou on y revient. Un corps détruit ramène au serveur au lieu de tuer. Le corps humain dort, comme aujourd'hui.
- **Les nanorobots** : une cuve en produit avec du vibranium et de l'énergie ; un corps en porte une réserve.
- **Le corps de nanorobots** : n'importe quel corps synthétique se défait en nuage (un trou d'un bloc, un coup évité) et se reforme. Il forme une lame, un bouclier, des bras en plus, se répare sur sa réserve et en reprend sur le métal. La foudre disperse le nuage.
- **La taille** : de tout petit à géant, au choix. Petit, on rend des nanorobots à la réserve ; grand, on en immobilise, et il en faut pour tenir. Pas assez de place : on ne grandit pas.
- **L'essaim** retourne un monstre contre les autres, jamais un joueur.

### 1.17.1 : la maison
- On y entre depuis un corps synthétique ou depuis le serveur ; stocké sans corps, c'est là qu'on est. Sa porte donne la liste des corps.
- Une dimension par joueur, créée à la première visite (le mod sait ouvrir des mondes en jeu depuis la 1.16.0). Une maison de départ, qu'on modifie librement ; aucun monstre.
- L'inventaire suit le joueur, comme quand on change de corps.
- L'invité accepte, et son propre corps reste inerte aussi. Il ne casse et ne pose que si l'hôte le permet.
- Un corps inerte peut être attaqué : on est prévenu, et on peut en revenir aussitôt.
- JARVIS, FRIDAY et EDITH y ont un visage ; le grenier d'Ultron s'y ouvre.

### 1.17.2 : Jocasta et Paladin
Jocasta, alliée qu'on réveille au berceau, qui répare les corps. Paladin, chasseur de primes, vient pour qui est synthézoïde ; son contrat.

### 1.17.3 : le nuage
Le manoir de Horton, le ciel couvert de nanorobots, et Ultron qui s'y forme un corps, en boss à plusieurs.

## À décider par l'auteur
Le serveur détruit ou sans courant, alors qu'on n'a plus de corps humain. Proposé : sans courant, les corps marchent toujours mais on ne peut plus en changer ; serveur détruit et dernier corps perdu, c'est la vraie mort, et l'on réapparaît humain.
