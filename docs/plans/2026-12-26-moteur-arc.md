# Moteur Arc, pour Create

Décidé avec l'auteur le 26 décembre 2026. À faire après la Mark 50 par parties, avant JARVIS.

- Bloc où l'on insère un réacteur Arc (clic droit) ; il fait tourner l'arbre en sortie, lueur bleue au cœur. Vitesse réglée sur le bloc, dans les deux sens. Accroupi + clic droit main vide : on reprend le réacteur. Un signal de redstone le coupe.
- Force et vitesse selon le réacteur (à ajuster en jeu) :

| Réacteur | Force | Vitesse max. | Combustible |
|---|---|---|---|
| Palladium (Mark I) | roue à eau améliorée | 64 tr/min | palladium |
| Amélioré | moulin à vent | 128 tr/min | palladium, plus lentement |
| Nouvel élément | moteur à vapeur | 256 tr/min | aucun |
| Nanotechnologique | plusieurs moteurs à vapeur | 256 tr/min | aucun |

- Create reste facultatif : sans lui, ni bloc ni recette. Portage visé : Create Fly 6.0.9 (`com.zurrtum.create`), `GeneratingKineticBlockEntity` et `BlockStressValues`, comme son `CreativeMotorBlockEntity`.
- Plus tard : JARVIS coupe ou lance le moteur ; un socle alimenté par Create recharge les armures.
