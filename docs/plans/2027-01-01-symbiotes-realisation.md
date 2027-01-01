# Symbiotes 1.13.5 : plan de réalisation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Donner aux symbiotes un vrai corps en volume et cinq pouvoirs, le temps d'une transformation qui prend les touches.

**Architecture:** `InputRouter` gagne une prise de contrôle qui ne touche pas aux réglages. Côté serveur, `Symbiote` tient l'état (`SymbioteForm`) et la souche (`Strain`), et les pouvoirs sont des `PlayerAbility` payés en faim. Côté client, un modèle `loadMoving` par souche, et des volumes (`Tendril`, lames, pointes, bouclier) dessinés d'après `SymbioteFx` et l'attachement `CHANNEL`.

**Tech Stack:** Java 25, Minecraft 26.3, Fabric, JUnit, Python (Pillow, numpy) pour modèles et textures.

**Spec:** [2027-01-01-symbiotes-corps-et-pouvoirs.md](2027-01-01-symbiotes-corps-et-pouvoirs.md)

## Global Constraints
- Branche `feat/1.13.5`. Commits au seul nom de l'auteur, **sans ligne d'attribution**, en anglais, dans le style du dépôt.
- Aucune nouvelle touche. Rien n'est écrit dans `HeroProgress` par la transformation.
- Dégâts ×0,5 entre joueurs, aucun bloc cassé, jamais un ami (`Combat.canHit`, `Combat.isFriend`).
- Textes anglais et français (vouvoiement pour le mod ; le symbiote tutoie) dans `SymbioteTexts`, puis `./gradlew runDatagen`.
- Modèles et textures écrits par `tools/`, jamais à la main. Nouvelle scène inscrite dans `list.txt` et `paths.txt`.
- Attendre un état (`soon`, `until`), pas un nombre de ticks.
- **Prérequis** : `JAVA_HOME` sur un JDK 25. Cet ordinateur n'a que Java 21 et n'a pas `pwsh` (gardien de fenêtre). Installer le JDK 25 avant la tâche 1, avec l'accord de l'auteur. Sans `pwsh`, jouer les scènes de règles par `tools/work/remote.sh`, et ici seulement celles à regarder.

## Review Focus
1. Mort, déconnexion ou changement de dimension bouclier levé : ni ralentissement ni touches prises au retour (tâche 3).
2. Cible morte, déchargée ou téléportée pendant que le tentacule la tire : il se rétracte, le joueur n'est pas projeté (tâche 4).
3. Être tiré vers un mur en hauteur : aucun dégât de chute sur ce trajet (tâche 4).
4. Dévorer un animal apprivoisé ou nommé, un villageois, un captif de contrat : refusé (tâche 4).
5. U pendant qu'un pouvoir de héros est maintenu, ou accroupi + U sans casque : message, rien ne change (tâche 2).

## Fichiers
| Fichier | Rôle |
|---|---|
| `core/abilities/InputRouter.java` | prise de contrôle |
| `phases/symbiote/SymbioteForm.java` | rentré, paraît seul, sorti |
| `phases/symbiote/Strain.java` | souche : id, couleurs, pouvoirs par touche |
| `phases/symbiote/SymbiotePowers.java` | les cinq capacités |
| `phases/symbiote/Lash.java` | tentacule en cours : qui tire qui |
| `phases/symbiote/SymbioteFx.java` | serveur → client : un geste à dessiner |
| `phases/symbiote/Tendril.java` | forme d'un tentacule, sans classe du jeu |
| `client/render/symbiote/SymbioteBody.java` | modèle d'une souche et son gonflement |
| `client/render/symbiote/SymbioteGestures.java` | tentacules, lames, pointes, bouclier |
| `tools/symbiote_bodies.py` | corps de Venom, de Carnage, et masse |

Racines : `src/main/java/com/mcumod/`, `src/client/java/com/mcumod/`, `src/test/java/com/mcumod/`, `src/gametest/java/com/mcumod/gametest/`.

---

### Task 1: La prise de contrôle des touches

**Files:** Modify `core/abilities/InputRouter.java`. Test: créer `core/abilities/InputRouterTest.java`.

**Interfaces — Produces:** `void InputRouter.takeOver(AbilityProvider provider)`. Si elle donne quelque chose pour une touche, `resolve` le renvoie avant tout, accroupi ou non. `standing`, `crouching`, `chosen`, `offers`, `withoutKey` l'ignorent : l'écran K garde les touches du héros.

- [ ] **Step 1: Test qui échoue.** Un `AbilityCaster` factice (accroupi et touches assignées réglables) :

```java
@Test void takingOverGoesBeforeWhatThePlayerChose()   // assigned R=hero ; resolve(R) == taken
@Test void crouchingDoesNotGetAroundIt()              // registerCrouched(R, second), crouching ; resolve(R) == taken
@Test void theKeysOfTheHeroAreStillThereUnderneath()  // standing(R) == hero, chosen(R) == hero, offers() sans taken
@Test void nothingIsLeftOfItAfterwards()              // provider vide : resolve égal à celui d'avant, pour les cinq touches
@Test void aPlaceInReserveIsNotAKey()                 // resolve(SLOT_6) vide même prise
```
- [ ] **Step 2:** `./gradlew test --tests '*InputRouterTest'` : échec, `takeOver` inconnu.
- [ ] **Step 3:** Implémenter `takeOver` (liste, premier qui répond), lu en tête de `resolve` après `isKey`.
- [ ] **Step 4:** Même commande : 5 tests verts. Puis `./gradlew test` : tout vert.
- [ ] **Step 5:** Commit `feat: something may take all the keys for a while, and give them back as they were`.

### Task 2: Souche, état, et U

**Files:** Create `SymbioteForm.java`, `Strain.java`. Modify `SymbioteBond`, `SymbioteAttachments`, `SymbioteRules`, `Symbiote`, `SymbioteModule`, `core/network/McuNetworking.java` (récepteur `ToggleHelmetPayload`), `SymbioteTexts`, `SymbioteLayer` (lecture de l'état), `SymbioteScenes`. Test: `SymbioteRulesTest`, créer `SymbioteBondTest`.

**Interfaces — Produces:**
```java
enum SymbioteForm { HIDDEN, SHOWING, OUT; boolean isSeen(); }   // SHOWING : paraît seul, ne prend pas les touches
record Strain(String id, int colour, int shine, Map<ActionSlot, AbilityId> powers) // VENOM, CARNAGE (sans pouvoirs) ; static Strain byId(String) : VENOM si inconnu
record SymbioteBond(float food, int greedy, String strain)      // codec : strain optionnel, "venom"
SymbioteAttachments.FORM : AttachmentType<SymbioteForm>         // remplace COVERS, tous
SymbioteAttachments.STRAIN : AttachmentType<String>             // tous, non sauvegardé, posé par show()
Symbiote.form(LivingEntity), Symbiote.isOut(Player), Symbiote.strain(Player), Symbiote.food(Player) // des deux côtés : food lit FOOD
Symbiote.toggle(ServerPlayer) ; Symbiote.spend(ServerPlayer, float)
SymbioteRules : SHOWS = 60 (ticks), static boolean mayComeOut(float food, long now, long stunnedUntil)
```
- [ ] **Step 1: Tests qui échouent.** `SymbioteRulesTest` : remplacer `itComesOutForAFightOnly` par `itComesOutUnlessStunnedOrEmpty` (`mayComeOut(50,100,0)` vrai ; `(0,100,0)` faux ; `(50,100,101)` faux ; `(50,101,101)` vrai). `SymbioteBondTest` : décoder `{food:40,greedy:2}` donne `strain` "venom" ; aller et retour identique ; `Strain.byId("?") == VENOM`.
- [ ] **Step 2:** `./gradlew test --tests '*Symbiote*'` : échec de compilation.
- [ ] **Step 3: État.** `OUT` ne change que par `toggle`, la faim à 0, l'étourdissement, la mort, spectateur ou projection astrale. `SHOWING` dure `SHOWS` après `join` et après `hunts`. Retirer la sortie automatique et `STAYS`. Attaqué sans être `OUT` : phrase `calls`, au plus toutes les `DECIDES` secondes. Bonus de griffes et réduction : seulement si `OUT`. Toute rentrée appelle `McuCore.PIPELINE.channels().end(...)` si le symbiote tenait un pouvoir.
- [ ] **Step 4: U.** Dans le récepteur : si `Symbiote.lives(player) && !player.isShiftKeyDown()`, `Symbiote.toggle(player)` ; sinon le chemin actuel. `toggle` refuse, avec un message au-dessus de la barre : `message.mcu.symbiote.stunned`, `.empty`, `.busy` (capacité maintenue, enfilage en cours : attachements de la plateforme, de la mallette et de la capsule). Il est refusé sans message en projection astrale.
- [ ] **Step 5: Touches.** `McuCore.INPUT_ROUTER.takeOver` : si `isOut`, le pouvoir de `strain(player).powers()` pour cette touche. Venom : PRIMARY `mcu:symbiote_claws`, SECONDARY `mcu:symbiote_lash`, UTILITY `mcu:symbiote_shield`, ULTIMATE `mcu:symbiote_spikes`, SLOT_5 `mcu:symbiote_devour`.
- [ ] **Step 6: Textes.** `calls` (3 variantes), les trois refus, et à l'arrivée `message.mcu.symbiote.key` : « %s : le faire sortir ou rentrer. Accroupi : votre casque. » avec `Component.keybind("key.mcu.helmet")`.
- [ ] **Step 7: Scène `symbiote`.** Mettre à jour : il se montre à l'arrivée sans prendre les touches ; un coup reçu ne le fait pas sortir ; U le sort et le rentre ; une touche assignée au héros est la même avant et après ; accroupi + U ouvre le casque d'une Mark et laisse le symbiote ; U pendant un pouvoir maintenu ne fait rien ; une cloche le rentre et rend les touches.
- [ ] **Step 8:** `./gradlew runDatagen test`, puis `symbiote` et `helmet` : tout vert.
- [ ] **Step 9:** Commit `feat: the symbiote comes out when it is asked to, and takes the keys meanwhile`.

### Task 3: Griffes, éruption, bouclier

**Files:** Create `SymbiotePowers.java`, `SymbioteFx.java`. Modify `SymbioteRules`, `Symbiote`, `SymbioteModule`, `SymbioteTexts`, `tools/scenes/list.txt`, `tools/scenes/paths.txt`, `SymbioteScenes` (partie `powers`). Test: `SymbioteRulesTest`.

**Interfaces**
- Consumes: `Symbiote.isOut`, `food`, `spend` (tâche 2).
- Produces:
```java
record SymbioteFx(Kind kind, int entity, int other, Vec3 from, Vec3 to, int ticks) implements CustomPacketPayload
enum Kind { CLAW, BLADE, LASH, LET_GO, SPIKES, DEVOUR }
static void SymbioteFx.show(ServerLevel, Kind, Entity by, Entity other, Vec3 from, Vec3 to, int ticks)   // modèle : ChaosFx, 72 blocs
SymbiotePowers.CLAWS, LASH, SHIELD, SPIKES, DEVOUR : AbilityId ; static boolean SymbiotePowers.shields(Player) // lit CHANNEL
SymbioteRules : CLAW = 6, BLADE = 10, CHAIN = 20, CLAWS_REST = 8, SPIKE = 10, SPIKES_REACH = 5, SPIKES_COST = 15, SPIKES_REST = 200,
  SHIELD_LEFT = 0.3f, SHIELD_COST = 1.5f (par seconde), SHIELD_REST = 20, SHIELD_SLOW = -0.4f
static boolean mayUse(float food, float cost, boolean feeds)   // sous STARVING : seulement ce qui nourrit ou ne coûte rien
static int strike(int before, int ticksSince, boolean starving) // 0, 1 griffes, 2 lame ; revient à 0 après CHAIN ; jamais 2 affamé
static boolean isInFront(double lookX, double lookZ, double toX, double toZ) // moins de 80° de part et d'autre
```
- [ ] **Step 1: Tests qui échouent.** `strike(0,5,false)==1`, `strike(1,5,false)==2`, `strike(2,5,false)==0`, `strike(1,21,false)==0`, `strike(1,5,true)==0` ; `mayUse(11,0,true)`, `!mayUse(11,3,false)`, `!mayUse(14,15,false)`, `mayUse(15,15,false)` ; `isInFront(0,1,0,1)`, `!isInFront(0,1,0,-1)`, `!isInFront(0,1,1,0)`.
- [ ] **Step 2:** `./gradlew test --tests '*SymbioteRulesTest'` : échec.
- [ ] **Step 3: Implémenter** les nombres et les trois capacités (`path` nul, `AbilityCost.free(recharge)`, faim dépensée par `spend` après réussite ; `canUse` = `isOut` et `mayUse`). Griffes : `Combat.inCone` 3,5 blocs et 50°, lame 5 blocs et 70°. Éruption : `Combat.inRadius`, recul 1. Le bonus passif à mains nues ne s'ajoute pas à ces coups.
- [ ] **Step 4: Bouclier** (`Channeled`, sans durée maximale) : ralentit par un modificateur `mcu:symbiote_shield` retiré dans `channelEnd`. Dans `Symbiote.blow`, de face, `SHIELD_LEFT` à la place de `left`. Un projectile de face est refusé par `ServerLivingEntityEvents.ALLOW_DAMAGE`. `tick` retire tout modificateur resté sans bouclier levé.
- [ ] **Step 5: Scène `symbiote:powers`.** R trois fois sur un husk : 6, 6, 10. Z blesse ceux à 4 blocs, pas à 7, ni un loup apprivoisé. V : coup de face ×0,3, de dos ×1, flèche de face arrêtée. Affamé, Z et V refusés, R marche. Cloche bouclier levé : il rentre, vitesse d'origine. Mort bouclier levé : vitesse d'origine et touches du héros à la réapparition.
- [ ] **Step 6:** Tests et scène verts. Commit `feat: claws, spikes and a shield for whoever a symbiote covers`.

### Task 4: Tentacule et dévorer

**Files:** Create `Lash.java`. Modify `SymbiotePowers`, `SymbioteRules`, `Symbiote`, `SymbioteModule`, `SymbioteTexts`, `SymbioteScenes`. Test: `SymbioteRulesTest`.

**Interfaces**
- Consumes: `SymbioteFx` (tâche 3) : `LASH` au départ, `ticks` = durée prévue, `LET_GO` à la fin.
- Produces: `Lash.start(ServerPlayer, ServerLevel): boolean`, `Lash.tick(MinecraftServer)`, `Lash.end(ServerPlayer)`.
```java
SymbioteRules : LASH_REACH = 16, LASH_DAMAGE = 4, LASH_COST = 3, LASH_REST = 30, LASH_LASTS = 30 (ticks), LASH_SPEED = 1.1,
  DEVOUR_REACH = 3, DEVOUR_UNDER = 0.3f, DEVOUR_HEALS = 6, DEVOUR_HURTS = 6, DEVOUR_REST = 100
static boolean devours(float health, float most, boolean spared)   // spared : boss ou joueur
```
- [ ] **Step 1: Tests qui échouent.** `devours(5,20,false)`, `!devours(6,20,false)`, `!devours(1,20,true)`.
- [ ] **Step 2:** `./gradlew test --tests '*SymbioteRulesTest'` : échec.
- [ ] **Step 3: `Lash`.** Vise un être, sinon un bloc. Cible ordinaire : 4 de dégâts, tirée jusqu'à 2 blocs devant. Bloc, `Combat.isMassive` ou `StoryBoss` : c'est le joueur qui est tiré ; sa distance de chute est remise à 0 à chaque tick et pendant 40 ticks après, ou jusqu'au sol. Finit à l'arrivée, après `LASH_LASTS`, si la cible meurt, disparaît, change de monde ou dépasse 24 blocs, ou si le symbiote rentre. Rien en vue : échec, rien n'est dépensé.
- [ ] **Step 4: Dévorer.** La cible la plus proche du regard à 3 blocs. Refusés : amis, animaux apprivoisés ou nommés, villageois, `Captive`. `devours` vrai : achevé par des dégâts au nom du joueur, `heal(6)` ; la nourriture vient de `Symbiote.killed`, déjà appelé, une seule fois. Sinon, boss ou joueur : 6 de dégâts ; autre cible trop en forme : échec avec `message.mcu.symbiote.strong`.
- [ ] **Step 5: Scène `symbiote:powers`.** G ramène un husk de 10 blocs à moins de 3. G sur un mur à 12 blocs de haut : arrivé près du mur, vie intacte une fois au sol. Husk supprimé pendant le trajet : tentacule fini, joueur immobile. G sur un golem de fer : le joueur s'approche. B sur un husk à 5 de vie : mort, +6 de vie, faim augmentée une fois. B sur un husk entier : rien. B sur un loup apprivoisé, un villageois, une vache nommée, à 1 de vie : vivants. Plein et `GREEDY - 1` repas de trop, B : Carnage naît.
- [ ] **Step 6:** Tests et scène verts. Commit `feat: a tendril that pulls, and a symbiote that devours`.

### Task 5: La forme d'un tentacule

**Files:** Create `phases/symbiote/Tendril.java`. Test: `TendrilTest.java`.

**Interfaces — Produces:** `void Tendril.shape(Vector3fc from, Vector3fc out, Vector3fc to, float reach, float time, int seed)` ; `float[] joints` (x, y, z, `LINKS + 1` points), `float[] thick`, `int LINKS = 14`. Courbe de Bézier cubique partant selon `out`, ondulation nulle aux deux bouts et qui s'aplatit quand `reach` approche 1 ; points pris à longueur d'arc égale ; épaisseur de 1 à 0,25.

- [ ] **Step 1: Tests qui échouent.** Premier point = `from` ; `reach` 1 : dernier = `to` à 1e-3 ; `reach` 0 : tout est en `from` ; longueurs de maillons égales à 5 % près ; `thick` décroît toujours ; mêmes entrées, mêmes points ; `from == to` ne donne aucun NaN.
- [ ] **Step 2:** `./gradlew test --tests '*TendrilTest'` : échec.
- [ ] **Step 3:** Implémenter, sans classe de Minecraft (joml seulement).
- [ ] **Step 4:** Vert. Commit `feat: the shape of a tendril`.

### Task 6: Les corps

**Files:** Create `tools/symbiote_bodies.py`. Modify `tools/gen_symbiote.py` (l'appelle ; garde l'étalement `wave`, redessiné pour la nouvelle disposition), `tools/preview_suits.py` si les corps n'y sont pas acceptés. Produit `assets/mcu/suit_models/symbiote_{venom,carnage,mass}.json`, `textures/entity/symbiote/{venom,carnage,mass}.png` et `wave_{venom,carnage}.png`.

**Interfaces — Produces:** format `SuitModelLoader.loadMoving` (voir `tools/moving_bodies.py`). Parties mobiles : `jaw` et `right_eye`, `left_eye` (sur `head`), `tongue_0..3` en chaîne (sur `jaw`), `right_claws`, `left_claws`, `right_blade`, `left_blade` (sur les bras), `bulk_body`, `bulk_right_arm`, `bulk_left_arm`, `bulk_right_leg`, `bulk_left_leg`. Carnage a en plus `back_0..3` (attaches de tentacules).

- [ ] **Step 1: Venom.** Le corps de base dépasse la peau de 1,1 pixel partout. Épaules 1,5 fois plus larges que celles du joueur, avant-bras plus épais que les bras, crocs en boîtes sur les deux mâchoires, yeux blancs, emblème blanc devant et derrière, peau `#0A0B10` à reflets `#4A5268`.
- [ ] **Step 2: Carnage.** Largeur du joueur, membres fins, crêtes irrégulières, rouge `#60080E` à `#D62C28` veiné de noir, aucun emblème.
- [ ] **Step 3: Masse.** Une flaque bombée de trois couches et quatre attaches de filaments `tendril_0..3`.
- [ ] **Step 4:** `cd tools && python3 gen_symbiote.py && python3 preview_suits.py symbiote_venom symbiote_carnage`. Regarder les aperçus : silhouettes distinctes de face et de profil, aucun trou, crocs et yeux lisibles de loin. Retoucher jusque-là.
- [ ] **Step 5:** Commit `feat: the bodies of Venom, of Carnage and of what waits in the rock`.

### Task 7: Le corps sur le joueur

**Files:** Create `client/render/symbiote/SymbioteBody.java`. Modify `SymbioteLayer.java`, `client/mixin/AvatarRendererMixin.java`, `SymbioteScenes` (partie `look`), `list.txt`, `paths.txt`.

**Interfaces**
- Consumes: modèles (tâche 6), `FORM`, `STRAIN` (tâche 2).
- Produces: `SymbioteBody.of(String strain)` avec `setup(state, float spread, float swell, float jaw, float tongue, float time)` ; `SymbioteLayer.spread(Player, float)` ; clés de rendu `SPREAD`, `STRAIN`, `JAW`.

- [ ] **Step 1: Étalement** 0 à 1 en 20 ticks. De 0 à 0,6 la peau court depuis la poitrine ; de 0,45 à 1 les parties `bulk_*` grandissent de 0,55 à 1 ; à partir de 0,8 la mâchoire se ferme sur le visage. L'inverse en rentrant.
- [ ] **Step 2: Dessous.** À 1, vider dans l'état les pièces d'équipement dessinées et masquer les couches d'armure, comme le fait déjà la projection astrale dans ce mixin, sauf cape, ailes et bras d'Octopus. Avant 1, `order(4)` et élargissement par-dessus les plaques, comme aujourd'hui. Hulk : l'échelle de l'état s'applique déjà ; ses muscles sont masqués à 1.
- [ ] **Step 3: Vie.** Respiration, langue qui ondule, mâchoire ouverte pendant les gestes, griffes au bout des mains.
- [ ] **Step 4: Première personne.** Avant-bras, griffes et lame autour du bras déjà posé (`renderHand`), visibles aussi sans objet en main.
- [ ] **Step 5: Scène `symbiote:look`.** Film de la sortie et de la rentrée ; captures de face, de dos et à la première personne ; nu, en costume de Spider-Man, en Mark 50, en Hulk, avec les bras d'Octopus. Vérifie que les pièces portées ne sont plus dessinées une fois recouvert, et le sont de nouveau après.
- [ ] **Step 6:** Jouer la scène, regarder chaque image, retoucher. Commit `feat: the symbiote has a body of its own`.

### Task 8: Les gestes en volume

**Files:** Create `client/render/symbiote/SymbioteGestures.java`. Modify `SymbioteLayer`, `SymbioteRenderers.register`, `SymbioteScenes` (`look`).

**Interfaces**
- Consumes: `SymbioteFx` (tâche 3), `Tendril` (tâche 5), `SymbiotePowers.shields`, `SymbioteBody`.
- Produces: `SymbioteGestures.tendril(PoseStack, SubmitNodeCollector, int light, Strain, Tendril)` et `SymbioteGestures.spikes(PoseStack, SubmitNodeCollector, int light, Strain, float out, float reach, int seed)`, réutilisés à la tâche 9.

- [ ] **Step 1:** Recevoir `SymbioteFx` et garder les gestes par entité ; oubliés à la fin de leurs ticks, au départ de l'entité et au changement de monde.
- [ ] **Step 2: Dessiner.** Tentacule : du poignet (main visible en première personne) à la cible suivie, sorti en 4 ticks, rétracté en 6 après `LET_GO`. Griffes et lame : geste du bras, `*_blade` qui sort. Éruption : 20 pointes en volume sorties en 3 ticks, rentrées en 8. Bouclier : un pan bombé devant les avant-bras tant que `shields` est vrai. Dévorer : tête en avant, mâchoire ouverte, langue.
- [ ] **Step 3:** Ajouter à `symbiote:look` un film par pouvoir, à la première et à la troisième personne. Regarder, retoucher.
- [ ] **Step 4:** Commit `feat: tendrils, blades, spikes and a shield one can see`.

### Task 9: Carnage et la masse

**Files:** Modify `Carnage.java`, `SymbioteMass.java`, `SymbioteRenderers.java`, `SymbioteScenes`.

**Interfaces — Consumes:** `SymbioteFx`, `SymbioteGestures`, `SymbioteBody.of("carnage")`, modèle `symbiote_mass`.

- [ ] **Step 1: Carnage.** Nouveau corps, mâchoire et lames animées selon `Trooper.action()`, quatre tentacules `Tendril` sur `back_*`. `spikes` et `lash` envoient `SPIKES` et `LASH` à la place des boucles de `DustParticleOptions`. Dégâts, portées et rythme du combat inchangés.
- [ ] **Step 2: Masse.** Nouveau modèle, filaments qui se tendent vers le joueur le plus proche à moins de 5 blocs, écrasement au sol et étirement en l'air.
- [ ] **Step 3:** Rejouer `symbiote` et ses vérifications du boss sans les assouplir ; ajouter à `symbiote:look` un film de chaque attaque et de la masse qui saute. Regarder, retoucher.
- [ ] **Step 4:** Commit `feat: Carnage and the thing in the rock have bodies to match`.

### Task 10: Barre, icônes, à deux, et version

**Files:** Create `tools/drawn_icons/symbiote.py`. Modify `tools/gen_drawn_icons.py`, `HeroHud.java`, `SymbioteTexts`, `DuoScenes`, `DuoServer`, `list.txt`, `paths.txt`, `README.md`, `docs/02-blueprint.md`, `docs/04-reprise.md`, `gradle.properties`. Create `docs/notes/1.13.5.md`.

- [ ] **Step 1: Icônes et noms** : Griffes / Claws, Tentacule / Tendril, Bouclier de matière / Living Shield, Éruption / Eruption, Dévorer / Devour. La barre les montre quand il est sorti, grisées si `canUse` refuse. Coût en faim dans la description.
- [ ] **Step 2: `duo:symbiote`.** L'autre joueur voit la sortie, le tentacule et le bouclier. Griffes sur un joueur : 3. Dévorer un joueur à 10 de vie : 3 de dégâts, ni soin ni nourriture. Un ami n'est ni tiré ni blessé. L'hôte se déconnecte sorti et revient : rentré, avec ses touches.
- [ ] **Step 3: Inscrire** `symbiote:powers`, `symbiote:look`, `duo:symbiote` dans `list.txt` et `paths.txt`, et y ajouter `InputRouter` s'il manque.
- [ ] **Step 4: Rejouer** `symbiote`, `symbiote:powers`, `keys`, `helmet`, `conflicts`, `chaos`, `octopus:*`, `duo:symbiote`, en `REPEAT=5` et `ROUGH=any` pour les nouvelles. `./gradlew test build` vert.
- [ ] **Step 5: Documents** : section Symbiotes du blueprint, README, reprise (la décision `MovingMatter` devient : pour les armures symbiotiques), notes de version, version 1.13.5.
- [ ] **Step 6:** Commit `docs: the symbiotes of 1.13.5`, pousser.
- [ ] **Step 7:** Montrer à l'auteur captures et films. **Publier seulement ensuite.**
