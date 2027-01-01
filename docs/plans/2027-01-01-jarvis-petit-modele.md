# Fiabiliser les ordres de JARVIS avec un petit modèle local (1.13.3)

Demande de l'auteur, 1er janvier 2027. **Fait.** But : avec `llama3.2:3b` (Ollama), JARVIS agit quand le joueur le souhaite, sans qu'une erreur du modèle agisse sur la partie sans son accord.

## Ce qui est fait
- **Consignes** (`Persona`) : quand ne pas donner d'ordre, puis six exemples, en français et en anglais, avec les mots propres à chaque assistant. Un petit modèle copie une forme bien mieux qu'il ne suit une règle. `PersonaTest` vérifie que chaque exemple est un ordre que le jeu comprend.
- **Température 0,2** (`MindClient`), retirée si le service la refuse ; ce repli et celui de `max_completion_tokens` se cumulent.
- **Confirmation** (`AssistantClient`, `Pending`) : énergie, armure, oxygène, position, rapport, analyse et l'arrêt du pilote automatique sont immédiats. Tout autre ordre du modèle, trajets compris, est une question : « Dois-je décoller, monsieur ? ». Une seule à la fois ; quinze secondes une fois la question dite ; annulée par un autre ordre ou un changement de monde ; relue au moment du « oui ».
- **À la voix**, « oui » et « non » sont dans les mots écoutés dès que la conversation est allumée, et se disent sans le nom de l'assistant.
- **Inchangé** : les ordres du joueur restent immédiats, même pendant une réflexion ; le serveur ne reçoit rien de la conversation ; aucun appel réseau sur le fil du jeu.

## Mesuré hors jeu, `llama3.2:3b`, en français (12 phrases, deux fois)
9 ordres justes sur 14 demandés, 2 faux, 1 non demandé sur 10 : les deux derniers cas demandent maintenant un « oui ».

## Hors périmètre
Les faits que le modèle invente ; son premier chargement, qui peut dépasser 90 secondes.

Scènes : `mind` (serveur inventé), `mind:real` (le vrai modèle, sur cet ordinateur seulement).
