# Le multivers

Demandé par l'auteur le 2 janvier 2027. **Plan à valider : rien n'est commencé.**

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
3. **1.16.2, des univers différents** : ce que chacun a vécu (les drones d'Ultron ont gagné, Thanos a gagné, Asgard en fête).
4. **1.16.3, le final** : l'Ultron Infini d'un autre univers, à plusieurs, à travers ces décors.

## À trancher par l'auteur
1. Trois univers en tout, le nôtre compris, ou le nôtre et trois autres ?
2. Une Pierre prise ailleurs marche-t-elle chez nous ? Proposé : elle est inerte hors de son univers, sinon on aurait trois Gants complets.
3. L'inventaire suit-il le joueur ? Proposé : oui, avec son niveau et ses pouvoirs.
4. Ce que la machine consomme. Proposé : beaucoup d'énergie à l'ouverture, puis peu pour rester ouverte ; sans énergie, le portail se ferme.

## Avant, à part
Ultron Infini (`tools/hexarch_body.py`) redessiné dans l'esprit de la tenue de Captain Marvel : des couleurs et une coupe proches, des détails à nous.
