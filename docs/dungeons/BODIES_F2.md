# Floor 2 bodies: the six monsters, the icicle and the Frostbound

State 2026-12-16, branch `claude/dungeons`. The Floor 1 sheet (`BODIES.md`) says how a body is worn (its section 2)
and which moves a body can play (section 3); both hold unchanged here. Every number in the tables is printed from
the forge's own bodies (`BossEngine/tools/bossforge/dungeon_f2.py`) and from `codes.json`, not typed.

**Nothing here was seen in a Minecraft client.** The pictures are the forge's own renderer (PetForge `render.py`),
which draws the same cuboids and textures the pack gets.

## 1. What exists

| body id | CMD (music_disc_relic) | parts | bones | cuboids | atlas | size | mob scale it is sized for | tall x wide x deep at that scale (blocks) |
|---|---|---|---|---|---|---|---|---|
| `mob_f2_watchman` | 12204-12215 | 12 | 8 | 76 | 256 | 1.10 | 1.00 | 2.12 x 0.79 x 1.29 |
| `mob_f2_hound` | 12216-12224 | 9 | 9 | 48 | 128 | 1.00 | 1.00 | 0.89 x 0.38 x 1.63 |
| `mob_f2_archer` | 12225-12233 | 9 | 7 | 53 | 256 | 1.08 | 1.00 | 2.11 x 0.75 x 0.61 |
| `mob_f2_brute` | 12234-12244 | 11 | 7 | 86 | 256 | 1.15 | 1.00 | 2.17 x 1.43 x 0.56 |
| `mob_f2_wisp` | 12245-12254 | 10 | 7 | 54 | 128 | 1.05 | 1.00 | 2.18 x 0.82 x 0.47 |
| `mob_f2_marshal` | 12255-12267 | 13 | 9 | 88 | 256 | 1.36 | 1.50 | 3.24 x 1.53 x 2.07 |
| `mob_f2_frostbound` | 12268-12297 | 30 | 14 | 210 | 512 | 1.75 | 2.60 | 7.18 x 3.68 x 2.65 |
| `mob_f2_icicle` | 12298-12298 | 1 | 1 | 5 | 32 | 1.00 | 1.00 | 0.46 x 0.46 x 0.10 |

- Size in the world = `size * (the mob's scale attribute) / (mob scale it is sized for)`. In `floors.yml` the Glacier
  Brute spawns at scale 1.25 (so 2.71 blocks tall, a brute over the others) and the Frost Marshal at 1.45 (3.13
  blocks); every other monster at 1.0. The Frostbound's template (`bosses/dungeon_frostbound.yml`) keeps scale 2.6
  in every phase: 6.1 blocks to the top of his crown, 7.2 with the glaive's point.
- Source: `dungeon_f2.py` (one function a body, `all_f2()`, preview `POSES`), registered in `bodies.py`
  (`all_bodies() + dungeon_f2.all_f2()`).
- Written by `python3 bossforge.py write`: 95 models under `models/item/boss/<id>/`, 8 atlases, the codes
  12204 to 12298 in `codes.json` (append-only), their rows on `music_disc_relic` in `gui_icons.json`, the catalog
  `boss-bodies.json` (8 new keys; the older bodies came out unchanged).
- Who wears them: the run engine dresses a kind with `"mob_" + its id` (`FloorTable`), so `f2_watchman` wears
  `mob_f2_watchman` and so on; the Frostbound's director (`instance/deep/FrostboundScript`) dresses
  `mob_f2_frostbound`; the icicle is what `Icicle` throws (Ice Archer, Frost Marshal) and what the Icefall drops.

## 2. Long things in parts a model can hold

A model's elements must lie in -16..32, so a part may span at most 47 pixels, turned boxes counted with their
unturned ones. Five things were longer and are now split, each join hidden under something that sits over it:

| body | was | now | the join is under |
|---|---|---|---|
| Rime Watchman | `spear` 60 px | `spear` (shaft, butt) + `spear_head` (upper shaft, socket, head, frost) | the leather wrap at 10.8..13.2 |
| Frost Marshal | `partisan` 80 px, `cape` 48 px | `partisan` + `partisan_head`; two cloak icicles shorter | the ring at 16.8..19.2 |
| Frostbound | `torso` 63 px (with the pauldrons) | `torso` + `pauldron_l` + `pauldron_r` | - (separate pieces) |
| Frostbound | `cape` 71 px | `cape` (fur, shoulder cape with three folds, rime hem, six icicles) + `cape_mantle` (the long cloth, five folds, hem, six icicles) | the shoulder cape: the mantle's top sits inside it |
| Frostbound | `rime_chest` 61 px | `rime_chest` (breast crust, plackart ice) + `rime_pauldron_l` + `rime_pauldron_r` | - (all still start with `rime`, so `hide("rime")` and `shed("rime")` take them all) |
| Frostbound | `glaive` 130 px | `glaive` (butt end through the fist) + `glaive_haft` + `glaive_blade`; `glaive_edge` as before | a binding at 14.9, the collar at the socket |

## 3. What a monster throws: `MoveKit.shot`

The Floor 1 hook was never shown: `MoveKit` asked the thrower's own body for a part `shot`, and the Chainlasher's
body has none (the hook is the body `mob_shot_hook`). Now `MoveKit.shot(self, shotBody, standIn)` asks the shot's
own body first (`mob_shot_hook`, `mob_f2_icicle`), then the thrower's, then falls back to the stand-in item.
`HookDrag` and `Icicle` use it; `FrostboundScript` takes `BossBodies.part("mob_f2_icicle", "shot")` for the Icefall.

## 4. Moves

The monsters are `clips: HUMANOID` like Floor 1's, and the Wardrobe plays their windup, strike, flinch and burst
by itself; the run engine calls no clip.

| body | standard bones it has | what that means |
|---|---|---|
| Rime Watchman, Ice Archer, Glacier Brute | hips, chest, head, arm_l/r, leg_l/r (+ `tabard` on the Watchman) | every HUMANOID clip with one-jointed limbs; the Watchman's tabard swings with the stride |
| Frost Hound | hips, chest, head, arm_l/r (fore legs), leg_l/r (hind legs), tail1, tail2 | walks as a trot like the Gaol Rat; `strike` is a bite, `windup` lifts head and paw |
| Chill Wisp | hips, chest, head, arm_l/r, tail1, tail2; **no legs** | hovers and bobs, the veil trails (like the Wailer) |
| Frost Marshal | hips, chest, head, arm_l/r, leg_l/r, `cape`, `tabard` | as the Watchman; cloak and skirt swing |
| Frostbound | two-jointed arms and legs, `cape`, `tabard`, own bone `glaive` | every boss clip, and his own eight (below) |

**The Frostbound's own clips** (`BodyMoves.frostbound()`). His glaive is seven blocks long, so the keys are not
guessed: `BossEngine/tools/bossforge/frostbound_moves.py` says where each fist goes, which way the haft runs and
where the edge faces, `posekit.py` solves the angles on his rig the way the plugin poses them, and the script
prints the Java. `BodyMovesTest.theFrostboundsGlaiveIsWhereHisBlowsAre` holds the blade where the blows land and
`theDeepBossesCallOnlyMovesThereAre` checks that every move the Sentinel's and the Frostbound's scripts call exists.

| clip | holds | what it shows | the script plays it for |
|---|---|---|---|
| `sweep` | yes | the glaive cocked far back on his right, the left fist on the haft; held; then a forehand round his front to his left, the blade level a block over the ice all the way | Glaive Sweep (the cut runs from his right to his left, as the blade) |
| `raise` | yes | the glaive straight up in his right fist, head back; then down before him | Icicle Rain |
| `breath` | no | the glaive upright like a standard, he draws in, then blows and turns his head across | Frost Breath |
| `stomp` | no | the right knee high, then the foot down hard | Stomp |
| `glaiveleap` | yes | a deep crouch with the glaive back over his shoulder, up and over in both hands, down through the landing with the blade in the ice six blocks before him | the Leap |
| `burst` | yes | the glaive flung up and out to his right, the left arm wide | the thaw at 60 % (with `shed("rime")`) |
| `impale` | yes | heaved overhead point down, then driven into the ice beside him as he drops to a knee | the floes at 30 % |
| `glaivekneel` | yes | on one knee, the glaive planted upright, head down | the end |

`stagger` and `roar` (the boss set) play with the glaive in hand and read right on him. Contact sheet of all ten:
`/mnt/project-files/dungeons/status/22_f2_frostbound_moves.jpg`.

## 5. The monsters

Space: +x is the body's left, +y up, +z forward. All lengths in blocks at the body's size. A point is read with
`BossBody.point(name)`; its rest pose position is given from the feet.

### 5.1 `mob_f2_watchman` the Rime Watchman (grunt)

The garrison's rank and file, still at his post: a kettle helm with icicles off its brim, mail over a gambeson, the
blue tabard with its anchor gone grey, the spear at the ready. `rime` is the frost settled on shoulders and cloak;
`glow` the cold under the brim.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.83, 0.00 | - | 0.00, 0.83, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.28, 0.00 | -6, 0, 0 | 0.00, 1.10, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.62, 0.03 | 4.2, 0, 0 | 0.00, 1.71, 0.09 |
| 4 | `arm_l` | `chest` | 0.29, 0.48, 0.00 | 14, 0, 4 | 0.29, 1.58, 0.05 |
| 5 | `arm_r` | `chest` | -0.29, 0.48, 0.00 | 14, 0, -4 | -0.29, 1.58, 0.05 |
| 6 | `leg_l` | `hips` | 0.11, -0.03, 0.00 | - | 0.11, 0.79, 0.00 |
| 7 | `leg_r` | `hips` | -0.11, -0.03, 0.00 | - | -0.11, 0.79, 0.00 |
| 8 | `tabard` | `hips` | 0.00, 0.10, 0.12 | - | 0.00, 0.93, 0.12 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12204 | 6 | 0.34, 0.46, 0.25 |
| `tabard` | `tabard` | 12205 | 6 | 0.23, 0.61, 0.03 |
| `torso` | `chest` | 12206 | 8 | 0.52, 0.67, 0.28 |
| `rime` | `chest` | 12207 | 7 | 0.54, 0.28, 0.29 |
| `head` | `head` | 12208 | 19 | 0.43, 0.42, 0.43 |
| `glow` | `head` | 12209 | 2 | 0.15, 0.03, 0.01 |
| `arm_l` | `arm_l` | 12210 | 5 | 0.13, 0.77, 0.13 |
| `leg_l` | `leg_l` | 12211 | 5 | 0.17, 0.82, 0.24 |
| `arm_r` | `arm_r` | 12212 | 5 | 0.13, 0.77, 0.13 |
| `leg_r` | `leg_r` | 12213 | 5 | 0.17, 0.82, 0.24 |
| `spear` | `arm_r` | 12214 | 2 | 0.06, 0.06, 1.01 |
| `spear_head` | `arm_r` | 12215 | 6 | 0.07, 0.10, 1.11 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.66, 0.00 | -0.34, 0.92, 0.14 |
| `hand_l` | `arm_l` | 0.00, -0.66, 0.00 | 0.34, 0.92, 0.14 |
| `weapon` | `arm_r` | 0.00, 0.31, 0.96 | -0.27, 2.02, 0.96 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.85, 0.10 |

### 5.2 `mob_f2_hound` the Frost Hound (pack)

A lean wolfhound in a coat of hoarfrost, a ridge of ice along its spine, pale eyes (`glow`), the breath frozen on
its muzzle. Its mob is a wolf.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.47, -0.22 | - | 0.00, 0.47, -0.22 |
| 2 | `chest` | `hips` | 0.00, 0.02, 0.44 | - | 0.00, 0.49, 0.22 |
| 3 | `head` | `chest` | 0.00, 0.14, 0.24 | -4, 0, 0 | 0.00, 0.63, 0.46 |
| 4 | `arm_l` | `chest` | 0.11, -0.09, 0.06 | - | 0.11, 0.39, 0.28 |
| 5 | `leg_l` | `hips` | 0.12, -0.04, -0.06 | - | 0.12, 0.42, -0.28 |
| 6 | `arm_r` | `chest` | -0.11, -0.09, 0.06 | - | -0.11, 0.39, 0.28 |
| 7 | `leg_r` | `hips` | -0.12, -0.04, -0.06 | - | -0.12, 0.42, -0.28 |
| 8 | `tail1` | `hips` | 0.00, 0.06, -0.21 | 40, 0, 0 | 0.00, 0.53, -0.43 |
| 9 | `tail2` | `tail1` | 0.00, 0.00, -0.20 | 8, 0, 0 | 0.00, 0.40, -0.58 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `body` | `hips` | 12216 | 13 | 0.29, 0.51, 0.86 |
| `head` | `head` | 12217 | 14 | 0.26, 0.38, 0.51 |
| `glow` | `head` | 12218 | 2 | 0.18, 0.03, 0.03 |
| `arm_l` | `arm_l` | 12219 | 4 | 0.09, 0.47, 0.12 |
| `leg_l` | `leg_l` | 12220 | 4 | 0.10, 0.51, 0.19 |
| `arm_r` | `arm_r` | 12221 | 4 | 0.09, 0.47, 0.12 |
| `leg_r` | `leg_r` | 12222 | 4 | 0.10, 0.51, 0.19 |
| `tail1` | `tail1` | 12223 | 1 | 0.11, 0.12, 0.24 |
| `tail2` | `tail2` | 12224 | 2 | 0.14, 0.14, 0.28 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `head` | `head` | 0.00, 0.00, 0.12 | 0.00, 0.62, 0.58 |
| `mouth` | `head` | 0.00, -0.05, 0.33 | 0.00, 0.56, 0.78 |

### 5.3 `mob_f2_archer` the Ice Archer (ranged)

Hooded and wrapped in white fur, the face under a scarf, a quiver of icicles on the back, a recurve of bone with
ice at its tips (`bow`, in the left hand). It shoots `mob_f2_icicle`.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.88, 0.00 | - | 0.00, 0.88, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.27, 0.00 | -9, 0, 0 | 0.00, 1.15, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.61, 0.03 | 5.4, 0, 0 | 0.00, 1.74, 0.13 |
| 4 | `arm_l` | `chest` | 0.26, 0.47, 0.00 | 16, 0, 4 | 0.26, 1.61, 0.07 |
| 5 | `arm_r` | `chest` | -0.26, 0.47, 0.00 | 16, 0, -4 | -0.26, 1.61, 0.07 |
| 6 | `leg_l` | `hips` | 0.11, -0.03, 0.00 | - | 0.11, 0.84, 0.00 |
| 7 | `leg_r` | `hips` | -0.11, -0.03, 0.00 | - | -0.11, 0.84, 0.00 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12225 | 8 | 0.32, 0.57, 0.26 |
| `torso` | `chest` | 12226 | 9 | 0.39, 0.73, 0.35 |
| `head` | `head` | 12227 | 10 | 0.26, 0.53, 0.31 |
| `glow` | `head` | 12228 | 2 | 0.13, 0.03, 0.01 |
| `arm_l` | `arm_l` | 12229 | 4 | 0.11, 0.74, 0.12 |
| `leg_l` | `leg_l` | 12230 | 4 | 0.16, 0.86, 0.23 |
| `arm_r` | `arm_r` | 12231 | 4 | 0.11, 0.74, 0.12 |
| `leg_r` | `leg_r` | 12232 | 4 | 0.16, 0.86, 0.23 |
| `bow` | `arm_l` | 12233 | 8 | 0.07, 1.22, 0.20 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.63, 0.00 | -0.31, 0.99, 0.15 |
| `hand_l` | `arm_l` | 0.00, -0.63, 0.00 | 0.31, 0.99, 0.15 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.88, 0.14 |

### 5.4 `mob_f2_brute` the Glacier Brute (brute)

A man the glacier grew over: shoulders of ice (`glacier`), a bascinet in rime, a beard of icicles, a tower shield of
clear ice on the left arm (`shield`, point `shield` for the block flash) and the right fist in a block of ice
(`maul`).

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.86, 0.00 | - | 0.00, 0.86, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.36, 0.00 | -14, 0, 0 | 0.00, 1.22, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.57, 0.09 | 12.6, 0, 0 | 0.00, 1.76, 0.23 |
| 4 | `arm_l` | `chest` | 0.41, 0.50, 0.00 | 12, 0, 8 | 0.41, 1.71, 0.12 |
| 5 | `arm_r` | `chest` | -0.41, 0.50, 0.00 | 12, 0, -8 | -0.41, 1.71, 0.12 |
| 6 | `leg_l` | `hips` | 0.16, -0.04, 0.00 | - | 0.16, 0.83, 0.00 |
| 7 | `leg_r` | `hips` | -0.16, -0.04, 0.00 | - | -0.16, 0.83, 0.00 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12234 | 4 | 0.50, 0.43, 0.37 |
| `torso` | `chest` | 12235 | 5 | 0.56, 0.72, 0.48 |
| `glacier` | `chest` | 12236 | 28 | 1.02, 0.76, 0.42 |
| `head` | `head` | 12237 | 14 | 0.27, 0.58, 0.27 |
| `glow` | `head` | 12238 | 2 | 0.13, 0.03, 0.01 |
| `arm_l` | `arm_l` | 12239 | 4 | 0.19, 0.85, 0.19 |
| `leg_l` | `leg_l` | 12240 | 4 | 0.24, 0.86, 0.31 |
| `arm_r` | `arm_r` | 12241 | 3 | 0.19, 0.73, 0.19 |
| `leg_r` | `leg_r` | 12242 | 4 | 0.24, 0.86, 0.31 |
| `shield` | `arm_l` | 12243 | 13 | 0.60, 1.34, 0.18 |
| `maul` | `arm_r` | 12244 | 5 | 0.33, 0.44, 0.36 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.86, 0.00 | -0.53, 0.86, 0.09 |
| `hand_l` | `arm_l` | 0.00, -0.75, 0.00 | 0.51, 0.96, 0.10 |
| `shield` | `arm_l` | 0.04, -0.50, 0.22 | 0.52, 1.21, 0.32 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.90, 0.23 |

### 5.5 `mob_f2_wisp` the Chill Wisp (caster)

What the cold leaves of a man: a veil of frost that floats, ribs of ice round a cold light (`glow`, point `heart`
for the Frost Ring), a crown of shards (`crown`) over a face that is not there (`eyes`). No legs.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 1.08, 0.00 | - | 0.00, 1.08, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.23, 0.00 | -6, 0, 0 | 0.00, 1.31, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.49, 0.03 | 7.2, 0, 0 | 0.00, 1.80, 0.08 |
| 4 | `arm_l` | `chest` | 0.20, 0.39, 0.00 | 26, 0, 18 | 0.20, 1.70, 0.04 |
| 5 | `arm_r` | `chest` | -0.20, 0.39, 0.00 | 26, 0, -18 | -0.20, 1.70, 0.04 |
| 6 | `tail1` | `hips` | 0.00, -0.10, -0.03 | - | 0.00, 0.98, -0.03 |
| 7 | `tail2` | `tail1` | 0.00, -0.33, -0.07 | - | 0.00, 0.66, -0.10 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12245 | 1 | 0.25, 0.38, 0.16 |
| `torso` | `chest` | 12246 | 9 | 0.39, 0.45, 0.19 |
| `glow` | `chest` | 12247 | 2 | 0.12, 0.15, 0.10 |
| `head` | `head` | 12248 | 6 | 0.25, 0.31, 0.28 |
| `eyes` | `head` | 12249 | 2 | 0.12, 0.04, 0.01 |
| `crown` | `head` | 12250 | 6 | 0.31, 0.20, 0.13 |
| `arm_l` | `arm_l` | 12251 | 9 | 0.11, 0.67, 0.12 |
| `arm_r` | `arm_r` | 12252 | 9 | 0.11, 0.67, 0.12 |
| `tail1` | `tail1` | 12253 | 5 | 0.32, 0.62, 0.18 |
| `tail2` | `tail2` | 12254 | 5 | 0.26, 0.59, 0.18 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.53, 0.02 | -0.36, 1.24, 0.23 |
| `hand_l` | `arm_l` | 0.00, -0.53, 0.02 | 0.36, 1.24, 0.23 |
| `head` | `head` | 0.00, 0.13, 0.00 | 0.00, 1.93, 0.07 |
| `heart` | `chest` | 0.00, 0.22, 0.04 | 0.00, 1.53, 0.06 |

### 5.6 `mob_f2_marshal` the Frost Marshal (the room's Warden)

The garrison's officer, half again a man: plate with a sash, a frozen cloak (`cape`), a crested helm, the partisan
(`partisan` + `partisan_head`), and frost gathered in his open left hand (`frost`, point `hand_l`).

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 1.15, 0.00 | - | 0.00, 1.15, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.43, 0.00 | -3, 0, 0 | 0.00, 1.57, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.81, 0.04 | 2.1, 0, 0 | 0.00, 2.38, 0.08 |
| 4 | `arm_l` | `chest` | 0.53, 0.68, 0.00 | 12, 0, 6 | 0.53, 2.25, 0.04 |
| 5 | `arm_r` | `chest` | -0.53, 0.68, 0.00 | 12, 0, -6 | -0.53, 2.25, 0.04 |
| 6 | `leg_l` | `hips` | 0.19, -0.04, 0.00 | - | 0.19, 1.10, 0.00 |
| 7 | `leg_r` | `hips` | -0.19, -0.04, 0.00 | - | -0.19, 1.10, 0.00 |
| 8 | `cape` | `chest` | 0.00, 0.72, -0.24 | - | 0.00, 2.31, -0.20 |
| 9 | `tabard` | `hips` | 0.00, 0.09, 0.24 | - | 0.00, 1.23, 0.24 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12255 | 6 | 0.71, 0.68, 0.50 |
| `tabard` | `tabard` | 12256 | 2 | 0.37, 0.95, 0.04 |
| `torso` | `chest` | 12257 | 12 | 1.24, 0.98, 0.57 |
| `cape` | `cape` | 12258 | 18 | 0.83, 1.99, 0.12 |
| `head` | `head` | 12259 | 11 | 0.41, 0.85, 0.51 |
| `glow` | `head` | 12260 | 2 | 0.22, 0.03, 0.01 |
| `arm_l` | `arm_l` | 12261 | 6 | 0.31, 1.16, 0.31 |
| `leg_l` | `leg_l` | 12262 | 5 | 0.29, 1.14, 0.43 |
| `arm_r` | `arm_r` | 12263 | 6 | 0.31, 1.16, 0.31 |
| `leg_r` | `leg_r` | 12264 | 5 | 0.29, 1.14, 0.43 |
| `partisan` | `arm_r` | 12265 | 2 | 0.09, 0.09, 1.77 |
| `partisan_head` | `arm_r` | 12266 | 8 | 0.11, 0.46, 1.67 |
| `frost` | `arm_l` | 12267 | 5 | 0.16, 0.25, 0.15 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.99, 0.00 | -0.63, 1.28, 0.19 |
| `hand_l` | `arm_l` | 0.00, -1.14, 0.12 | 0.65, 1.15, 0.33 |
| `weapon` | `arm_r` | 0.00, 0.64, 1.57 | -0.46, 3.12, 1.49 |
| `head` | `head` | 0.00, 0.21, 0.00 | 0.00, 2.59, 0.09 |
| `mouth` | `head` | 0.00, 0.13, 0.26 | 0.00, 2.50, 0.34 |

### 5.7 `mob_f2_icicle` what is thrown

One bone, one part `shot` (CMD 12298): an icicle drawn turned 45 degrees, like the other shots. Use it as the
hook: a carrier with `setItem(bosses.bodyPart("mob_f2_icicle", "shot"))` (that is what `MoveKit.shot` does).

## 6. `mob_f2_frostbound` the Frostbound

The last of the watch. When the anchor chains were cut he stayed at his post on the lake, and the cold kept him
there: blue steel under a crust of rime, icicles off every lower edge, a great helm with a T for a visor and the
cold looking out of it (`eyes`), a crown of ice on its top, a mantle of white fur and navy frozen into stiff folds,
the garrison's anchor on the breastplate (`heart`, lit), a skirt of plates (`tabard`). In the right fist the
glaive on a bone of its own.

- **The rime** is in parts of its own: `rime_head`, `rime_chest`, `rime_pauldron_l/r`, `rime_arm_l/r`,
  `rime_leg_l/r`. `hide("rime", true)` takes them all at once, `shed("rime", ticks)` throws them off (the thaw at
  60 %); what is left is bare blue steel.
- **The glaive** rides on bone `glaive` (on `fore_r` at the fist, rest pitch -14): the haft along the bone's +y,
  blade up, edge forward (+z). Points `glaive_tip`, `glaive_butt` and `weapon` (the middle of the blade) are where
  the script and its tests read the blade.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 2.19, 0.00 | - | 0.00, 2.19, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.49, 0.00 | -4, 0, 0 | 0.00, 2.68, 0.00 |
| 3 | `head` | `chest` | 0.00, 1.59, 0.08 | 4, 0, 0 | 0.00, 4.26, 0.19 |
| 4 | `cape` | `chest` | 0.00, 1.48, -0.58 | - | 0.00, 4.19, -0.48 |
| 5 | `tabard` | `hips` | 0.00, -0.05, 0.57 | - | 0.00, 2.13, 0.57 |
| 6 | `arm_l` | `chest` | 1.31, 1.20, 0.00 | - | 1.31, 3.88, 0.08 |
| 7 | `fore_l` | `arm_l` | 0.05, -1.09, 0.00 | 12, 0, 0 | 1.37, 2.79, 0.01 |
| 8 | `leg_l` | `hips` | 0.47, -0.11, 0.00 | - | 0.47, 2.08, 0.00 |
| 9 | `shin_l` | `leg_l` | 0.00, -0.98, 0.00 | - | 0.47, 1.09, 0.00 |
| 10 | `arm_r` | `chest` | -1.31, 1.20, 0.00 | - | -1.31, 3.88, 0.08 |
| 11 | `fore_r` | `arm_r` | -0.05, -1.09, 0.00 | 12, 0, 0 | -1.37, 2.79, 0.01 |
| 12 | `leg_r` | `hips` | -0.47, -0.11, 0.00 | - | -0.47, 2.08, 0.00 |
| 13 | `shin_r` | `leg_r` | 0.00, -0.98, 0.00 | - | -0.47, 1.09, 0.00 |
| 14 | `glaive` | `fore_r` | -0.02, -1.20, 0.47 | -14, 0, 0 | -1.38, 1.66, 0.64 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z |
|---|---|---|---|---|
| `pelvis` | `hips` | 12268 | 8 | 1.68, 1.42, 1.16 |
| `tabard` | `tabard` | 12269 | 3 | 1.05, 1.15, 0.18 |
| `torso` | `chest` | 12270 | 8 | 1.64, 2.15, 1.29 |
| `pauldron_l` | `chest` | 12271 | 4 | 0.97, 1.08, 1.20 |
| `pauldron_r` | `chest` | 12272 | 4 | 0.97, 1.08, 1.20 |
| `heart` | `chest` | 12273 | 1 | 0.18, 0.16, 0.02 |
| `cape` | `cape` | 12274 | 18 | 2.03, 2.00, 0.39 |
| `cape_mantle` | `cape` | 12275 | 19 | 1.90, 2.48, 0.26 |
| `head` | `head` | 12276 | 11 | 1.07, 1.28, 1.18 |
| `eyes` | `head` | 12277 | 4 | 0.70, 0.45, 0.02 |
| `rime_head` | `head` | 12278 | 22 | 1.15, 1.26, 1.24 |
| `rime_chest` | `chest` | 12279 | 9 | 1.36, 2.14, 0.20 |
| `rime_pauldron_l` | `chest` | 12280 | 14 | 0.93, 1.97, 1.18 |
| `rime_pauldron_r` | `chest` | 12281 | 14 | 0.93, 1.97, 1.18 |
| `arm_l` | `arm_l` | 12282 | 2 | 0.66, 1.04, 0.66 |
| `fore_l` | `fore_l` | 12283 | 6 | 0.83, 1.61, 0.77 |
| `rime_arm_l` | `fore_l` | 12284 | 8 | 0.74, 0.91, 0.72 |
| `leg_l` | `leg_l` | 12285 | 3 | 0.78, 1.29, 0.89 |
| `shin_l` | `shin_l` | 12286 | 4 | 0.74, 1.26, 1.21 |
| `rime_leg_l` | `shin_l` | 12287 | 3 | 0.81, 0.87, 1.28 |
| `arm_r` | `arm_r` | 12288 | 2 | 0.66, 1.04, 0.66 |
| `fore_r` | `fore_r` | 12289 | 6 | 0.83, 1.61, 0.77 |
| `rime_arm_r` | `fore_r` | 12290 | 8 | 0.74, 0.91, 0.72 |
| `leg_r` | `leg_r` | 12291 | 3 | 0.78, 1.29, 0.89 |
| `shin_r` | `shin_r` | 12292 | 4 | 0.74, 1.26, 1.21 |
| `rime_leg_r` | `shin_r` | 12293 | 3 | 0.81, 0.87, 1.28 |
| `glaive` | `glaive` | 12294 | 3 | 0.24, 2.52, 0.24 |
| `glaive_haft` | `glaive` | 12295 | 6 | 0.31, 2.55, 0.33 |
| `glaive_blade` | `glaive` | 12296 | 7 | 0.13, 2.11, 1.04 |
| `glaive_edge` | `glaive` | 12297 | 3 | 0.11, 1.91, 0.07 |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_l` | `fore_l` | 0.02, -1.20, 0.00 | 1.38, 1.60, 0.18 |
| `foot_l` | `shin_l` | 0.00, -1.20, 0.16 | 0.47, -0.11, 0.16 |
| `hand_r` | `fore_r` | -0.02, -1.20, 0.00 | -1.38, 1.60, 0.18 |
| `foot_r` | `shin_r` | 0.00, -1.20, 0.16 | -0.47, -0.11, 0.16 |
| `weapon` | `glaive` | 0.00, 4.38, 0.27 | -1.38, 5.99, 1.37 |
| `glaive_tip` | `glaive` | 0.00, 5.25, 0.22 | -1.38, 6.86, 1.41 |
| `glaive_butt` | `glaive` | 0.00, -1.64, 0.00 | -1.38, 0.03, 0.47 |
| `head` | `head` | 0.00, 0.66, 0.00 | 0.00, 4.91, 0.19 |
| `mouth` | `head` | 0.00, 0.38, 0.66 | 0.00, 4.64, 0.85 |
| `heart` | `chest` | 0.00, 0.77, 0.69 | 0.00, 3.40, 0.74 |
| `top` | `head` | 0.00, 1.80, 0.00 | 0.00, 6.06, 0.19 |

## 7. Pack and registries

- `build_served_pack.py` `COPY` lists `assets/aetherion/models/item/boss` and `textures/item/boss`: every new file
  is under them, no new row. The CMD rows reach the served pack through `gui_icons.json`.
- The codes are append-only: never rename or drop a part once this is live; move its cuboids and keep the name.
- Mob range 12001 to 12600: 298 used, 302 free, enough for Floor 3 (`mob_f3_*`).

## 8. Checks run

- Every part of every Floor 2 body spans at most 47 px (script check over the models); codes 12204-12298 unique and
  equal to their `gui_icons.json` rows.
- `mvn -B -o -q -pl AetherionCore,AetherionDungeons,BossEngine -am test`: green (167 tests, `BodyMovesTest` 9).
- Previews (four views and the `POSES` tiles) of all eight bodies looked at; the Frostbound's ten moves on a contact
  sheet drawn from the Java tables (`bossforge.py poses`, `BOSSFORGE_MOVES` picks the moves).

## 9. Not done

- Not seen in a client: sizes against a real player, the brightness of the lit parts in a dark hall, how the
  thaw's shed rime looks in motion.
- The monsters' clips are the shared HUMANOID set (no own spear thrust, no own bow draw): enough to read, worth a
  pass after a first look in the game.
