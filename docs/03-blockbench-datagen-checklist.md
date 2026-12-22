# 03 — Checklist de production Blockbench & Datagen

## 1. Nommage

`<phase>_<sujet>_<type>` pour les **modèles/textures de rendu** ; les **ids d'items** restent courts et figés.

| Asset | Fichier Blockbench | Texture(s) |
|---|---|---|
| Réacteur pectoral | `p1_arc_reactor_layer.bbmodel` | `textures/entity/p1_arc_reactor_layer_emissive.png` |
| Station d'enfilage | `p1_armor_gantry.bbmodel` | `textures/block/armor_gantry.png`, `p1_armor_gantry_arm.png`, `p1_armor_gantry_emissive.png` |
| Armures | — (toutes faites en code : `tools/gen_suit_models.py`) | `textures/entity/suit/<suit>.png` + `<suit>_emissive.png` (3D), `textures/entity/equipment/humanoid/<suit>.png` (à plat) |
| Bouclier | — (fait en code : `tools/gen_shield_model.py`) | `textures/item/vibranium_shield_{front,back,strap}.png` |
| Phase 2 | — (fait en code : `tools/gen_phase2_assets.py`) | `textures/entity/{mandala,portal_ring,portal_swirl}.png` |

Variantes d'état : suffixes `_off`, `_charged`, `_damaged` (ex. `mark3_emissive_charged.png`).

## 2. Règles d'export Blockbench

- **Armures portées** : projet *Minecraft Skin / Armor* 64×32 (layout vanilla humanoid). Inflate : casque/plastron/bottes `1.0`, jambières `0.5`. Ne pas déplacer les pivots vanilla (tête `0,24,0`, torse `0,24,0`, bras `±5,22,0`, jambes `±1.9,12,0`).
- **Items 3D** : *Java Block/Item*, export JSON dans `assets/mcu/models/item/`. Puis remplacer `generateFlatItem` par une référence au modèle dans `McuModelProvider`.
- **Station** : *Java Block* pour le socle statique ; **bras animés** = géométrie rendue par le BER. Si l'animation Blockbench devient nécessaire → GeckoLib/AzureLib (audit §3), à décider avant d'animer.
- **Points d'attache à documenter dans le `.bbmodel`** (groupes nommés) : `chest_reactor` (centre torse, y = 3.5 px sous le cou, face avant z = −2 px), `palm_left/right`, `boot_left/right` (répulseurs), `back`, `gantry_arm_left/right`, `gantry_clamp`.
- Textures en **16×/32×**, aplats désaturés (`docs/palette.json`), **sans** pixel saturé hors calques émissifs.

## 3. Textures émissives

- Un calque émissif = **même UV** que la texture de base, fond transparent, uniquement les pixels lumineux (visière, paumes, bottes, réacteur, voyants, runes).
- Couleur maximale dans l'émissif ; la base garde une version sombre de la même zone (lisible si l'émissif est désactivé par un shader pack).
- Rendu côté code : `RenderTypes.entityTranslucentEmissive(...)` + `LightCoordsUtil.FULL_BRIGHT` (voir `ArcReactorLayer`). Les textures blanches (`p1_armor_gantry_emissive.png`) sont teintées par le code (cyan/ambre).
- Pulsation/variantes : pilotées par le render state (`ARC_RATIO`, `HEAT_RATIO`), **pas** par des textures animées `.mcmeta`, pour rester synchronisées avec le serveur.

## 4. Organisation `assets/` & `data/`

```
src/main/resources/assets/mcu/          ← écrit à la main (art)
    equipment/<suit>.json               layers humanoid + humanoid_leggings
    textures/{item,block,entity}/…
src/main/generated/                     ← datagen uniquement, versionné
    assets/mcu/{models,items,blockstates,lang/en_us.json,lang/fr_fr.json}
    data/mcu/{recipe,tags/item,loot_table/blocks}
    data/minecraft/tags/block/{mineable/pickaxe,needs_iron_tool}.json
```

Datagen couvre : **modèles** (items + bloc), **blockstates**, **recettes** (dont Mark II/III ← prototype), **tags** (réparation par suit, outil de minage), **loot** (station), **lang fr_fr + en_us**. Les fichiers `equipment/*.json` sont écrits à la main (format vérifié contre `minecraft:iron`).

Règle : toute nouvelle clé de traduction est ajoutée dans `McuTranslations` (anglais et français sur la même ligne).

## 5. Boucle de test rapide en dev

| Étape | Commande | Lance le jeu ? |
|---|---|---|
| Compiler + tests unitaires du core | `./gradlew build` | Non |
| Régénérer les assets | `./gradlew runDatagen` puis `git diff src/main/generated` | **Oui, environnement client** (`KnotClient`) |
| Placeholders | `python tools/gen_placeholder_textures.py` | Non |
| Solo | `./gradlew runClient` | Oui |
| Serveur 2 joueurs | `./gradlew runServer` (`eula=true` dans `run/`), + 2 clients (`runClient` ×2 avec `--username`) | Oui |

JDK : préfixer par `JAVA_HOME="C:/Program Files/Java/jdk-26.0.2"` tant que le `JAVA_HOME` système pointe sur Java 21.

**Scénario de recette manuelle (critères d'acceptation §7.4 du brief)**

1. A : craft/obtenir `arc_reactor`, clic droit → B voit le réacteur pulser sur la poitrine de A (3e personne).
2. A pose la station, y accroche les 4 pièces Mark III (clic droit avec la pièce), se place dessus, clic droit main vide → B voit les bras descendre pièce par pièce ; A est équipé à la fin.
3. Interrompre : frapper A pendant la séquence / A se déconnecte / casser la station → compter les pièces : **4 exactement**, ni plus ni moins.
4. Essayer de mettre une pièce Mark à la main (shift-clic inventaire) en survie → elle revient dans l'inventaire sous ½ s.
5. A appuie sur **R** avec la Mark II/III ou le harnais prototype → rayon + son chez A et B ; jauge ARC baisse, surchauffe monte, cooldown visible.
6. Mark I : **R** maintenu crache des flammes.
8. **Phase 2 à deux** : B voit le mandala, les étincelles et le portail de A ; B traverse le portail de A ; A furtif disparaît entièrement pour B ; A emmène B (accroupi) dans la Dimension Miroir, les deux reviennent ; A se déconnecte dedans puis revient ; une zone de temps arrêté fige les monstres chez les deux.
7. Vérifier `src/main/generated` : modèles, recettes, tags, lang fr/en présents.
