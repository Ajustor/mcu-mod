# Wanda, Hawkeye, les symbiotes, puis la 1.14

Écrit le 1er janvier 2027. **Accepté par l'auteur le même jour**, avec une précision : les flèches de Hawkeye sont toutes à tête chercheuse. Chaque partie est une version à elle seule.

Règles déjà connues : cinq emplacements de capacités, aucune nouvelle touche, moitié moins de dégâts entre joueurs, aucun bloc cassé, aucune recette qui demande une armure précédente.

## 1.13.1 : Hawkeye
- **Un équipement, pas un pouvoir** : un arc à poulies et un carquois, dans la voie `agent`. Pas de nouvelle voie.
- **R** : tirer, avec la flèche choisie. **G** : changer de flèche (simple, explosive, électrique, filet, grappin). **V** : trois flèches d'un coup.
- **Toutes ses flèches cherchent leur cible** : elles suivent l'ennemi visé, jamais un ami, et ne traversent pas les murs.
- **Le carquois** se porte dans le dos (`GearSlot.BACK`) ; chaque flèche spéciale se fabrique et se compte.
- **On le rencontre** sur le toit d'un avant-poste, avec une mission de tir.
- Sert de base : `grapple_gun`, `SpiderGadgets` (changer de gadget), `SwarmDart` (flèche chercheuse).

## 1.13.3 : Wanda (fait)
- **Une nouvelle voie**, `chaos`, ouverte par la Pierre de l'Esprit : approcher le sceptre de Loki dans un laboratoire d'HYDRA, et y survivre.
- **R** : trait de chaos. **G** : soulever un ennemi ou un objet et le lancer. **V** : bouclier. **Z** : peur (un monstre fuit ou se retourne ; un joueur voit trouble, et garde la main). Double saut : planer.
- **Deux branches** : *Sorcière rouge* (plus fort, mais le chaos monte et finit par lui échapper) ou *Protectrice* (boucliers pour les amis, soins).
- Sert de base : `MysticAbilities`, `Hulkbuster.GRIP`, l'agent envoûté de PEGASUS.

## 1.13.4 : les symbiotes (fait)
- **Un œuf dans une météorite noire.** Il saute sur qui s'approche. On le garde, ou on s'en défait avec une cloche.
- **Un compagnon, pas une voie** : il recouvre le héros que l'on est déjà (`MovingMatter`, comme les nanites), donne force et griffes, et demande à manger.
- **Il parle**, dans le chat, avec son caractère. Affamé, il prend une décision à votre place de temps en temps, jamais contre un ami.
- **Faiblesses** : le feu et le son (cloches, blocs musicaux, Warden).
- **Un boss** : Carnage, né quand on le nourrit trop.

## 1.15 : quatre chantiers, dans l'ordre proposé
1. **La Dimension Miroir durable** : une base à soi derrière un miroir, que l'on ouvre de n'importe où ; on voit dehors sans être vu.
2. **Les Gardiens** : Star-Lord, Gamora, Drax, Rocket et Groot comme équipage du Benatar, chacun avec une mission. Knowhere comme nouvelle planète et marché.
3. **Captain Marvel** : une voie gagnée tard, avec un moteur à vitesse lumière ; voler dans l'espace sans vaisseau, absorber l'énergie des autres.
4. **Une planète de plus** par version, jamais deux.

**À examiner en 1.14** (demandé par l'auteur le 1er janvier 2027) : à pleine vitesse, l'affichage a du mal à suivre. On ne sait pas encore si c'est le client ou le serveur.
- Mesurer avant de corriger, au même endroit et à la même vitesse : images par seconde et durée d'une image côté client, durée d'un tick côté serveur, et retard des chunks (envoyés par le serveur, puis construits par le client).
- Comparer : vol normal et poussée maximale (`FlightBoost`), armure et Benatar, terrain déjà créé et terrain neuf, mod seul et modpack habituel (Sodium, Voxy, Lithium).
- Ensuite seulement, choisir le remède selon le coupable.

## Décidé par l'auteur
1. L'ordre : Hawkeye, Wanda, les symbiotes.
2. Hawkeye est un équipement de la voie `agent`.
3. Le symbiote est un compagnon, par-dessus le héros que l'on est.
4. La peur de Wanda ne fait que troubler la vue d'un joueur.
5. La 1.15 (d'abord prévue en 1.14, passée après Ultron Infini) : la Dimension Miroir durable, puis les Gardiens, puis Captain Marvel.
