# Moteur Arc, pour Create

Décidé avec l'auteur le 26 décembre 2026. **Fait** (`compat/create`, scène `motor` avec `MODS=` vers un dossier contenant Create Fly).

- Bloc où l'on insère un réacteur Arc (clic droit) ; il fait tourner l'arbre en sortie, lueur bleue au cœur. Vitesse réglée sur le bloc, dans les deux sens. Accroupi + clic droit main vide : on reprend le réacteur. Un signal de redstone le coupe.
- Force et vitesse selon le réacteur (à ajuster en jeu) :

| Réacteur | Force | Vitesse max. | Combustible |
|---|---|---|---|
| Palladium (Mark I) | roue à eau améliorée | 64 tr/min | palladium |
| Amélioré | moulin à vent | 128 tr/min | palladium, plus lentement |
| Nouvel élément | moteur à vapeur | 256 tr/min | aucun |
| Nanotechnologique | plusieurs moteurs à vapeur | 256 tr/min | aucun |

- Create reste facultatif : sans lui, ni bloc ni recette. Portage visé : Create Fly 6.0.9 (`com.zurrtum.create`), `GeneratingKineticBlockEntity` et `BlockStressValues`, comme son `CreativeMotorBlockEntity`.
- Réglé : force par tour/minute 128, 512, 1024 et 4096 ; un lingot dure 10 min dans le premier réacteur, 20 min dans le second ; 16 lingots en réserve, entonnoirs acceptés. Le réacteur branché se voit à l'arrière et se remplace sans démonter le moteur.
- Plus tard : JARVIS coupe ou lance le moteur ; un socle alimenté par Create recharge les armures.
