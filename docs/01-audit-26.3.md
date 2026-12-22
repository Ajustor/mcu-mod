# 01 — Audit de la cible Minecraft 26.3 (Fabric)

> Vérifié le **2026-12-22** contre les sources officielles (meta.fabricmc.net, maven.fabricmc.net, manifeste Mojang, blog Fabric) et validé par un `./gradlew build` réel sur cette machine.

## 1. Versions verrouillées (`gradle.properties`)

| Élément | Valeur | Source / preuve |
|---|---|---|
| Minecraft | `26.3` (« Wilderness Bound », sortie 2026-09-15) | meta.fabricmc.net — seule 26.3 stable (pas de 26.3.x) |
| Java requis | **25** (`javaVersion.majorVersion = 25` dans le manifeste Mojang) | piston-meta `26.3.json` |
| Fabric Loader | `0.20.1` (dernier stable) | meta.fabricmc.net/v2/versions/loader |
| Fabric API | `0.170.0+26.3` (2026-12-18) | maven.fabricmc.net |
| Loom | `1.20.2` (release ; plugin id `net.fabricmc.fabric-loom`) | maven.fabricmc.net — l'example-mod utilise `1.20-SNAPSHOT`, **évité volontairement** |
| Gradle | `9.9.4` (wrapper de l'example-mod branche `26.3`) | build réussi |
| Mappings | **aucun** — jeu non obfusqué, noms Mojang officiels | pas de Yarn pour 26.x (`/v2/versions/yarn/26.3` → `[]`) |

**JDK local** : `JAVA_HOME` pointe sur un JDK 21 (insuffisant). Le build est lancé avec le **JDK 26.0.2** installé (`C:\Program Files\Java\jdk-26.0.2`) et `options.release = 25` → bytecode Java 25. Rien n'est codé en dur dans le dépôt : soit `JAVA_HOME` est réglé sur un JDK ≥ 25, soit on le préfixe à la commande (voir README).

## 2. Points de vigilance 26.x confirmés (impact sur le code)

| # | Changement | Conséquence pour le mod |
|---|---|---|
| 1 | **Jeu non obfusqué** depuis 26.1, Yarn abandonné | Toujours `implementation` (pas `modImplementation`), aucune ligne `mappings`. Les noms du brief issus de Yarn (`FeatureRenderer`, `ItemGroup`…) deviennent `RenderLayer`, `CreativeModeTab`… |
| 2 | **Rendu par render states + `SubmitNodeCollector`** | Les layers/BER ne voient jamais l'entité, seulement un *render state* extrait. Les données du mod (profil Iron Man, `ARC_ENERGY`) passent par `RenderStateDataKey` remplies par un mixin sur `AvatarRenderer.extractRenderState`. |
| 3 | Joueur = `Avatar` / `AvatarRenderer` / `AvatarRenderState` | Layer du réacteur enregistrée via `LivingEntityRenderLayerRegistrationCallback` sur `AvatarRenderer`. |
| 4 | **Nouveau backend graphique « RenderPearl »** (`com.mojang.renderpearl`, OpenGL **et Vulkan**) | Pas d'OpenGL brut. Tout passe par `RenderType`/`RenderPipeline`. Gros impact sur les portails « see-through » (§4). |
| 5 | HUD : `HudElement.extractRenderState(GuiGraphicsExtractor, DeltaTracker)` | Plus de `DrawContext`/`GuiGraphics.render` direct. `Options.hideGui` n'existe plus sous ce nom ; le masquage du HUD (F1) par le Gui vanilla est **supposé** et reste à vérifier en jeu. |
| 6 | **GLFW remplacé par SDL** | Ne jamais coder de constantes GLFW en dur : utiliser `InputConstants` (fait dans `McuKeyMappings`). |
| 7 | `Items`/`Blocks.register*` devenus privés | Enregistrement via `Registry.register` + `Properties.setId(ResourceKey)`. |
| 8 | Persistance BE : `ValueInput`/`ValueOutput` | `loadAdditional/saveAdditional` utilisent ces API (plus de `CompoundTag` direct). |
| 9 | **Recettes & advancements = registres rechargeables** (26.3) | `FabricRecipeProvider.createRecipeProvider(registries, BootstrapContext<Recipe>, BootstrapContext<Advancement>)`. |
| 10 | API Fabric supprimées en 26.3 : `FuelRegistry`, `CompostingChanceRegistry`, `FabricPotionBrewingBuilder`, `Strippable/Tillable/FlattenableBlockRegistry` | Utiliser les composants (`COOKING_FUEL`, `COMPOSTABLE`, `BLOCK_TRANSFORMER`) et des recettes de brassage data-driven. Non utilisé en v1.0. |
| 11 | `Block` n'a plus de `Codec` / registre `block_type` supprimé | `BaseEntityBlock` sans méthode `codec()`. |
| 12 | `AttachmentRegistry.builder()` **déprécié** | Utiliser `AttachmentRegistry.create(id, b -> …)` (fait). |
| 13 | Worldgen 26.3 : features fusionnées (`worldgen/feature`), *material rules*, *number providers* registrables | À prendre en compte pour les minerais de vibranium et les structures (v1.x). |
| 14 | `Player.drop(ItemStack, boolean)` retiré | `Inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)` (range ou lâche au sol). |

## 3. Dépendances optionnelles — état sur 26.3

| Lib | 26.3 Fabric ? | Décision v1.0 |
|---|---|---|
| GeckoLib | Oui — `5.5.7` (2026-09-22) | **Non utilisée**. Rendu vanilla (render states + géométrie custom) suffit pour le MVP. À réévaluer pour les animations Blockbench complexes de la station. |
| AzureLib | Oui — `4.1.16` (2026-12-21, très actif) | Idem, alternative si GeckoLib tarde sur 26.4. |
| Immersive Portals (iPortalTeam) | **Non** — dépôt archivé le 2026-04-21, dernier build 1.21.1 | Ne pas dépendre de l'original. |
| « Immersive Portals: Updated » (fork communautaire, Modrinth `immersive-portals-updated`) | Oui — `v6.4.1-mc26.3` (2026-12-14), Fabric | **Piste pour la v2**, à auditer (licence, stabilité, Vulkan). Un fork « Continued » est cité par une recherche web mais **non vérifié** sur Modrinth. |

## 4. Faisabilité des portails non-euclidiens & shaders (Phase 2)

- Le pipeline **RenderPearl** abstrait OpenGL/Vulkan : un rendu maison stencil + framebuffer secondaire doit passer par ses API (`RenderPipeline`, render targets), pas par des appels GL. **Risque élevé** : API récente, peu documentée, susceptible de bouger en 26.4.
- Les shader packs (Iris) remplacent une partie du pipeline : la passe multi-rendu peut être incompatible → **le fallback stylisé est obligatoire**, pas optionnel.
- Architecture retenue : logique dans `SlingPortal` + `PortalFrame`, vraie seconde passe du monde (`WorldView`) dans la même dimension, vue peinte ou tourbillon en repli. Testée sur OpenGL seulement, pas sur Vulkan ni avec Iris. Détail : `02-blueprint.md` §8.

## 5. Plan de vérification avant chaque montée de version (26.4.x…)

1. `curl meta.fabricmc.net/v2/versions/game|loader` + maven Fabric API/Loom → mettre à jour `gradle.properties` (jamais de SNAPSHOT).
2. Lire le billet « Fabric for Minecraft X » + le *porting primer* NeoForged (changements rendu/registres).
3. `./gradlew build` (compile main + client + tests unitaires du core).
4. Lancer `runDatagen` puis `git diff src/main/generated` : tout changement inattendu = régression de format.
5. Test manuel en jeu (`runClient` + `runServer` 2 joueurs) selon la check-list de `docs/03`.

> ⚠️ **26.4.1 est déjà la version courante** (Fabric API `0.170.0+26.4.1`). Conformément au brief, on reste sur **26.3** ; le portage 26.4.x devra suivre le plan ci-dessus.

## Sources
- [Fabric for Minecraft 26.3 (blog officiel)](https://fabricmc.net/2026/09/15/263.html)
- [Fabric example mod (branche 26.3)](https://github.com/FabricMC/fabric-example-mod/tree/26.3)
- [Fabric API 0.170.0+26.3 (Modrinth)](https://modrinth.com/mod/fabric-api/version/0.170.0+26.3)
- [ImmersivePortalsMod (archivé)](https://github.com/iPortalTeam/ImmersivePortalsMod)
- meta.fabricmc.net, maven.fabricmc.net, piston-meta.mojang.com, api.modrinth.com (requêtes directes)
