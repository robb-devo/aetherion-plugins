# Floor 3 bodies: the six monsters, the cinder and the Ashen Sovereign

State 2026-12-16, branch `claude/dungeons`. The Floor 1 sheet (`BODIES.md`) says how a body is worn (its section 2)
and which moves a body can play (section 3); both hold here. The numbers in the table are printed from the forge's
own bodies (`BossEngine/tools/bossforge/dungeon_f3.py`) and from `codes.json`.

**Nothing here was seen in a Minecraft client.** The pictures are the forge's own renderer (PetForge `render.py`).

## 1. What exists

| body id | CMD (music_disc_relic) | parts | bones | cuboids | atlas | size | mob scale it is sized for | tall x wide x deep at that scale (blocks) |
|---|---|---|---|---|---|---|---|---|
| `mob_f3_courtier` | 12299-12307 | 9 | 7 | 54 | 256 | 1.08 | 1.00 | 2.17 x 0.76 x 1.45 |
| `mob_f3_cinderling` | 12308-12316 | 9 | 8 | 43 | 128 | 1.00 | 1.00 | 0.60 x 0.25 x 0.91 |
| `mob_f3_acolyte` | 12317-12326 | 10 | 7 | 50 | 256 | 1.08 | 1.00 | 2.31 x 0.76 x 0.47 |
| `mob_f3_guard` | 12327-12337 | 11 | 8 | 59 | 256 | 1.15 | 1.25 | 3.11 x 1.13 x 0.56 |
| `mob_f3_page` | 12338-12347 | 10 | 7 | 54 | 256 | 0.95 | 1.00 | 1.65 x 0.60 x 1.11 |
| `mob_f3_herald` | 12348-12361 | 14 | 9 | 82 | 256 | 1.33 | 1.45 | 3.97 x 1.18 x 1.11 |
| `mob_f3_sovereign` | 12362-12395 | 34 | 14 | 187 | 512 | 2.20 | 3.60 | 7.78 x 4.83 x 2.44 |
| `mob_f3_cinder` | 12396 | 1 | 1 | 5 | 64 | 1.00 | 1.00 | 0.41 x 0.21 x 0.21 |

- Heights count what is held (the halberds, the greatsword's point) and the crown. The Cinder Guard spawns at
  scale 1.25 and the Herald at 1.45 (`floors.yml`), so both stand at the size in the table; the others at 1.0.
- The court's palette only: ash, charcoal, blackened gilt, burnt crimson, ermine gone grey, and ember for what still
  burns. Ember in cracks is painted (`cracks`, a jittered cell pattern opened by a coarser noise); only eyes, the
  Acolyte's brazier, the Herald's edge, the Cinderling's ribs, the Sovereign's fuller and his core are bright parts.
- Who wears them: the run engine dresses a kind as `"mob_" + its id` (`FloorTable`); the Sovereign's director
  (`instance/deep/SovereignScript`) dresses `mob_f3_sovereign`; `mob_f3_cinder` is what the Cinder Rain drops.
- Source `dungeon_f3.py` (`all_f3()`, preview `POSES`), registered in `bodies.py`; written by
  `python3 bossforge.py write` (codes appended to `codes.json`, rows on `music_disc_relic` in `gui_icons.json`,
  the catalog `boss-bodies.json`; the older bodies came out byte for byte the same).

## 2. The War Banner (Page and Herald)

Both carry a part `banner` that is never worn (`alt`): the court's war banner (black pole, gilt sun finial, crossbar,
crimson cloth with the sun, swallowtail, gilt fringe). `Banner` (the move) asks the planter's body for it with
`MoveKit.part` and shows it as an item display 1.4 blocks over the ground at **scale 1.0** (the model is drawn 16 px
to the block with its foot at y -22.4, so it stands 2.8 blocks); only the vanilla stand-in (a red banner) keeps 2.2.
The War Banner's own mob is a "thing" (invisible, AI off) and wears no body, so there is no `mob_banner`.

## 3. The Ashen Sovereign: what the director shows and hides

| group | parts | at the start | what happens |
|---|---|---|---|
| the ash king | `ash_*` (pelvis, tabard, torso, both pauldrons, cape, mantle, head, arms, forearms, legs, shins) | worn | the last phase: `shed("ash")`, then `hide("ash")` a few seconds later (it crumbles) |
| his glare | `glare` (eyes), `glare_chest` (the crack in the breastplate) | worn, bright | hidden with the shell: `hide("glare")` |
| the ember core | `core_*` (pelvis, torso with ribs and the white heart, head, arms, forearms with claws, legs, shins) | hidden (`alt`), bright | shown at the last phase: `hide("core", false)` |
| the crown | `crown` | worn | stays on the core; at his death the director hides it and drops an item of `BossBodies.part(BODY, "crown")` that rolls to the party's feet |
| the greatsword | `sword`, `sword_blade`, `sword_fire` (the fuller, bright) on the bone `sword` | worn | the last phase: `shed("sword")`, he fights without it |
| the remains | `remains` | never worn (`alt`) | at his death the director stands it where he knelt: an item display of `BossBodies.part(BODY, "remains")` at scale 1.9, its foot (model y -22) on the floor |

Rig: hips 40 px over the feet, the Frostbound's two-jointed limbs (arm > fore, leg > shin), cape and tabard bones,
the sword on its own bone in the right fist (grip along +y, blade up, edges fore and aft, rest turned 90 degrees so
the flat faces ahead at rest). Points: `hand_l/r`, `foot_l/r`, `weapon`, `sword_tip`, `sword_pommel`, `head`,
`mouth`, `heart`, `crown`, `top`.

Long things in parts a model can hold (47 px): the mantle in two (`ash_cape` holds the shoulder cape with the
ermine, `ash_mantle` the long cloth whose top sits inside it); the breastplate without its pauldrons (63 px with
them); the greatsword (80 px) as `sword` (pommel to the blade at 35) + `sword_blade` + `sword_fire`; the Herald's
bardiche as `halberd` + `halberd_head` + `halberd_edge`, the Guard's halberd as `halberd` + `halberd_head`.

## 4. Moves

The monsters are `clips: HUMANOID` like the floors before: the Wardrobe plays windup, strike, flinch and burst.
The Sovereign's own clips are solved against his rig with `posekit` (`sovereign_moves.py`) and live in
`BodyMoves.sovereign()`.
