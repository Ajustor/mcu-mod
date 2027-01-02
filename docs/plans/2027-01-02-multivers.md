# Le multivers

Demandé par l'auteur le 2 janvier 2027. **Plan validé.**

## Ce que l'auteur a demandé
- Des failles s'ouvrent.
- Une machine ouvre un portail, grâce à de l'énergie.
- Jusqu'à trois versions du monde dans lequel on joue, chacune avec sa seed.
- Chacune a toutes les dimensions : son Nether, son espace, ses planètes, et surtout **ses propres Pierres d'Infinité**.

## Ce que le code en dit
- Treize dimensions par univers : Overworld, Nether, End, et les dix du mod (`data/mcu/dimension`).
- Minecraft donne la même seed à toutes les dimensions d'une sauvegarde : il faut la donner par dimension.
- Plusieurs endroits disent « l'Overworld » en dur (33 appels à `overworld()`, 13 fichiers) : voyages, planètes, événements. Chacun doit demander « celui de cet univers ».
- `UniqueStones` garde un seul registre des Pierres, sur l'Overworld : il en faut un par univers.

## Deux façons de faire
1. **Tout dans la même sauvegarde (proposé)** : chaque univers ajoute ses dimensions, créées à sa première ouverture. On passe d'un univers à l'autre sans se déconnecter, et le portail peut montrer l'autre côté.
2. **Une sauvegarde par univers** : plus simple pour les seeds, mais il faut changer de serveur à chaque passage, et rien ne se voit à travers le portail. Écarté.

Un univers jamais ouvert n'existe pas sur le disque, et ses dimensions vides ne calculent presque rien. À mesurer avant d'aller plus loin.

## Découpage proposé
1. **1.16.0, les univers** : les dimensions de chaque univers, leurs seeds, leurs Pierres ; la machine et son portail ; le retour.
2. **1.16.1, les failles** : elles s'ouvrent seules dans le ciel, pour un temps, et mènent à un univers sans la machine.
> **Reporté par l'auteur le 2 janvier 2027** : les deux étapes qui suivent (univers différents, final) ne sortent pas en 1.16.3 et 1.16.4. Elles iront dans une grosse version à part, la refonte des missions. Après la 1.16.2 vient la 1.17.

3. **1.16.3, des univers différents** : ce que chacun a vécu (les drones d'Ultron ont gagné, Thanos a gagné, Asgard en fête).
4. **1.16.4, le final** : l'Ultron Infini d'un autre univers, à plusieurs, à travers ces décors.

## Décidé par l'auteur (2 janvier 2027)
1. **Trois univers en tout**, le nôtre compris.
2. Les Pierres d'un autre univers **marchent aussi chez nous, mais pas pour le claquement de doigts** : il demande six Pierres du même univers, dans cet univers.
3. On garde son inventaire, son niveau et ses pouvoirs en passant.
4. La machine prend beaucoup d'énergie à l'ouverture, puis peu pour rester ouverte ; sans énergie, le portail se ferme.
5. Une faille ne peut s'ouvrir **que s'il y a déjà eu un claquement de doigts**.
6. Le Perceur d'univers a **un écran pour choisir où l'on va**.

## Avant, à part (1.15.6)
Ultron Infini (`tools/hexarch_body.py`) redessiné dans l'esprit de la tenue de Captain Marvel : des couleurs et une coupe proches, des détails à nous.
