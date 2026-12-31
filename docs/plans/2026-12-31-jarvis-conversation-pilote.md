# JARVIS : conversation par LLM et pilote automatique (1.11.5)

Accord de l'auteur, 31 décembre 2026 : chaque joueur branche son propre serveur LLM ; pendant une réflexion, les ordres ordinaires ne sont **jamais** bloqués ; un pilote automatique mène aux points d'intérêt des mods de carte ou à des coordonnées, avec une vraie recherche de chemin. D'abord le texte, puis la voix.

## Conversation
- **Chez le joueur seulement.** Le jeu du joueur parle à son LLM ; le serveur Minecraft n'en sait rien. Éteint par défaut.
- **Format d'API d'OpenAI** (`/chat/completions`, `/models`) : Ollama, LM Studio, llama.cpp et la plupart des services en ligne. Aucune redirection n'est suivie ; la clé n'est jamais écrite dans un journal, elle vit dans `mcu/assistant/key.txt` et non dans `config`, que l'on partage avec son modpack, et ne part pas en clair (`http`) hors du réseau de la maison.
- **Les ordres d'abord.** Une phrase comprise par `Understanding`, `Travel` ou `BaseUnderstanding` part tout de suite, même pendant qu'il réfléchit. Seul le reste va au LLM. Une question posée pendant une réflexion attend son tour.
- **Il agit par des phrases** : sa réponse peut contenir `<do>décolle</do>`, relu par le même `Understanding` qu'une phrase du joueur, et vérifié par le serveur comme elle. Il ne peut ni attaquer, ni enfermer quelqu'un dans une armure, ni retirer l'armure en vol.
- **Il connaît** : armure, énergie, vie, air, lieu, heure, objectif de l'histoire, base à portée, points d'intérêt. Rien des autres joueurs.
- **Voix** : le même modèle Vosk écoute une seconde fois sans liste de mots, seulement si la conversation est allumée.

## Pilote automatique
- **Demande** : « emmène-moi à la maison », « cap sur 1200 -300 », « pilote automatique vers le village », `/jarvis …`, ou le LLM.
- **Lieux** : Diorama, Xaero, JourneyMap (interfaces publiques, facultatifs), et l'objectif de l'histoire. Le joueur garde le dernier mot si deux lieux se ressemblent.
- **Trois temps** : sortir à l'air libre (A* en 3D), croisière au-dessus du relief chargé (on monte avant la montagne), approche (A* en 3D) puis pose. Dans le Nether ou sous terre : A* de proche en proche, sur ce qui est chargé.
- **Jamais de gel** : la recherche avance de quelques centaines de cases par tick.
- **Le joueur reprend la main** dès qu'il touche une touche de déplacement. Sprint maintenu : poussée. Énergie trop basse : JARVIS prévient, puis pose.
- Rien de neuf côté serveur : le vol est celui du joueur, avec son coût et ses contrôles.
