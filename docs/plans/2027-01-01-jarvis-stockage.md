# JARVIS et le stockage : voir, compter, fabriquer

Demandé par l'auteur le 1er janvier 2027 : que JARVIS voie ce qu'il y a dans le réseau de stockage, et fabrique ce qu'on lui demande, y compris les pièces intermédiaires.

## Ce qui est possible
- Le modpack de l'auteur a **Tom's Simple Storage** 2.12.2 et Storage Drawers. Tom's publie son réseau par l'interface commune de Fabric (`ItemStorage.SIDED`) sur le **connecteur d'inventaire**, l'**interface** et le **proxy** : lu dans son jar. Rien à inclure, aucune dépendance ; les coffres ordinaires et tout mod qui publie la même interface marchent pareil.
- La chaîne de production lit déjà des coffres ainsi (`LineStock`), reconnaît les recettes chargées (`LineRecipes`) et répartit les ingrédients (`LineMatch`). Elle est limitée aux armures.

## Ce que ferait JARVIS
- Un **capteur de JARVIS** posé contre un coffre ou un bloc du réseau, nommé comme les autres appareils, devient un « stock ». Les accès de la base s'appliquent.
- **Demander** : « combien de fer il me reste ? », « est-ce qu'on a des diamants ? », « qu'est-ce qu'il y a dans le stock ? » (le plus nombreux d'abord).
- **Fabriquer** : « fabrique seize pistons ». JARVIS cherche les recettes d'établi, et celles des pièces qui manquent, sur plusieurs niveaux. Il prend dans le stock, rend les seaux et les bouteilles, et range le résultat dans le stock ; plein, il le dit et ne prend rien.
- **Ce qui manque** : il le dit avec les quantités de base (« il manque 12 lingots de fer et 4 planches »), sans rien consommer.
- **Avant une grosse fabrication** (plus de 64 objets, ou plus de trois niveaux) il annonce ce qu'il va prendre et attend un « oui ».
- Le modèle de langage de la 1.11.5 peut s'en servir par les mêmes ordres.

## Règles
- Le calcul est à part et testé (`CraftPlan`) : pas de boucle (lingot, bloc, lingot), le moins de matière d'abord, une limite de profondeur et de durée ; tout est pris d'un coup ou rien ne l'est.
- Jamais un objet nommé, enchanté, usé ou rempli : comme la chaîne de production.
- Les recettes des plans (ailes du Faucon) et `limited_crafting` valent pour qui demande.
- Établi seulement au début ; cuisson et machines plus tard, s'il le faut.

## Essais
Test de `CraftPlan` ; scène `storage` avec des coffres ; `storage:toms` avec le jar de Tom's s'il est là, sans jamais l'inclure.
