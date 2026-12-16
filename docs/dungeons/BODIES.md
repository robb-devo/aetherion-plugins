# Floor 1 bodies: the six monsters and the Sentinel

(Floor 2's bodies and the Frostbound: `BODIES_F2.md`.)

State 2026-12-16, branch `claude/dungeons`. This sheet is for whoever wears these bodies in Java (the run engine for
the monsters, the Sentinel's director for the boss) without having read the forge code. Every number in the tables
is printed from the forge's own bodies and from `boss-bodies.json`, not typed.

**Nothing here was seen in a Minecraft client.** The pictures are the forge's own renderer (PetForge
`render.py`), which draws the same cuboids and textures the pack gets, in rest pose and in the poses named below.

## 1. What exists

| body id | CMD (music_disc_relic) | parts | bones | cuboids | atlas | size | mob scale it is sized for | tall x wide x deep at that scale (blocks) |
|---|---|---|---|---|---|---|---|---|
| `mob_f1_shackled` | 12136-12142 | 7 | 7 | 64 | 256 | 1.08 | 1.00 | 1.80 x 1.03 x 0.67 |
| `mob_f1_rat` | 12143-12151 | 9 | 9 | 33 | 128 | 1.00 | 1.00 | 0.57 x 0.49 x 1.98 |
| `mob_f1_chainlasher` | 12152-12159 | 8 | 7 | 57 | 256 | 1.08 | 1.00 | 2.16 x 0.83 x 0.75 |
| `mob_f1_turnkey` | 12160-12167 | 8 | 8 | 58 | 256 | 1.10 | 1.00 | 2.03 x 1.03 x 1.03 |
| `mob_f1_wailer` | 12168-12175 | 8 | 7 | 50 | 128 | 1.05 | 1.00 | 2.15 x 0.89 x 0.43 |
| `mob_f1_head_turnkey` | 12176-12184 | 9 | 8 | 100 | 256 | 1.36 | 1.50 | 3.27 x 1.43 x 1.67 |
| `mob_f1_sentinel` | 12185-12201 | 17 | 15 | 125 | 512 | 1.22 | 1.85 | 4.17 x 2.74 x 1.94 |
| `mob_shot_hook` | 12202 | 1 | 1 | 8 | 64 | 1.00 | 1.00 | 0.15 x 0.65 x 0.07 |
| `mob_f1_chain` | 12203 | 1 | 1 | 8 | 64 | 1.00 | 1.00 | 0.05 x 0.10 x 1.00 |

- Size in the world = `size * (the mob's scale attribute) / (mob scale it is sized for)`. The last column is what
  you get when the mob has exactly that scale. A monster spawned larger grows with its body (an elite at 1.2 is a
  body 1.2 times as big).
- Source: `BossEngine/tools/bossforge/dungeon_f1.py` (one function a body, `all_f1()`, preview `POSES`); registered
  in `bodies.py` `all_bodies()`.
- Written by `python3 bossforge.py write` (run in `BossEngine/tools/bossforge/`):
  `AetherionItems/resourcepack/assets/aetherion/models/item/boss/<id>/<part>.json` (68 models),
  `.../textures/item/boss/<id>.png` (9 atlases), the codes in `BossEngine/tools/bossforge/codes.json`
  (12136 to 12203, append-only), their rows on `music_disc_relic` in `AetherionItems/tools/gui_icons.json`, and
  the catalog `BossEngine/src/main/resources/boss-bodies.json` (9 new keys; the 38 older bodies came out
  byte-identical).
- Pictures: `python3 bossforge.py preview <dir> <id ...>` (4 views and the `POSES` tiles) and
  `python3 bossforge.py poses <dir> <id ...>` (every move of `BodyMoves` on the body; needs
  `BossEngine/target/boss-poses.json`, which `BodyMovesTest` writes).

## 2. How a body is worn

Monsters (from AetherionDungeons, which only knows Core):

```java
BossSpawnAccess bosses = AetherServices.bosses();
// setInvisible(true) in the spawn consumer (nobody sees the plain mob for a tick), then in the same tick:
bosses.dress(mob, "mob_f1_shackled");      // false when BossEngine or the body is missing: show the plain mob
bosses.burst(mob);                         // on death: the parts fly apart
bosses.bodyPart("mob_shot_hook", "shot");  // the ItemStack of one part (thrown hook, chain)
```

That is the Wardrobe (`BE/body/Wardrobe.java`): view range 0.75, posed every 2 ticks near a player, every 4 further
out. By itself it plays `windup` when the target is within 3.2 blocks or the hand is raised, `strike` on a melee
hit or a launch, a flinch on damage and the burst on death. Walking, breathing, looking at the target and the sway
of hanging things come from `BodyMoves` without a call. The engine needs no move calls for a monster.

The boss (from its director in BossEngine):

```java
body = BossBody.dress(instance.getPlugin(), entity, "mob_f1_sentinel");   // at bind; it hides the mob itself
body.face(entity.getLocation().getYaw()); body.tick();                     // every tick, as PathwardenDirector does
body.play("slam", 14);  body.release();  body.hide("heart", true);  body.point("weapon");
```

Why the Sentinel is `mob_f1_sentinel` and not `dungeon_sentinel`: the boss bodies' code range (9101 to 9300) has
two codes left, and a catalog key equal to the template id makes `BossManager.spawnEntity` set the mob invisible at
spawn, which would hide today's Sentinel before a director exists that dresses it. With the `mob_` name nothing
changes until the director calls `dress`.

`hide(part, hidden)` and `shed(part, ticks)` match the name or the prefix `name_`: `hide("key", true)` takes `key`
and `key_bit`, `hide("arm", true)` both arms.

## 3. Which moves a body can play

`BodyMoves` turns bones by name; a bone a body does not have is skipped. All nine bodies are `clips: HUMANOID`.

| body | standard bones it has | what that means |
|---|---|---|
| Shackled, Chainlasher | hips, chest, head, arm_l/r, leg_l/r | every HUMANOID clip plays with one-jointed limbs (no elbow, no knee, no jaw): windup, strike, slam, roar, stagger, death, leap, reach, cast and their kin |
| Turnkey | the same + `sack` (the key ring) | as above; the ring swings by itself with the stride |
| Head Turnkey | the same + `tabard` (the coat's front skirt with its hem keys) | as above; the skirt swings with the stride |
| Gaol Rat | hips, chest, head, arm_l/r (fore legs), leg_l/r (hind legs), tail1, tail2 | walk = trot (legs in pairs), the tail lifts as it runs; `strike` dips the head (a bite), `windup` lifts head and a fore paw; the two-armed clips look odd on it and are not needed |
| Wailer | hips, chest, head, arm_l/r, tail1, tail2; **no legs** | it hovers and bobs by itself (no leg bones), the shroud trails; `roar`/`spread` fling the arms wide (good for its hush), `windup` throws one bent arm up |
| Sentinel | hips, chest, head, arm_l/r, fore_l/r, leg_l/r, shin_l/r, tabard + own bones `door`, `key`, `key_tip` | everything a two-jointed boss plays (the Pathwarden's set); `door` and `key` only move when a clip names them (section 5) |

Seen on the forge's pose sheets (`13_f1_body_sentinel_clips.jpg` for the Sentinel; rat, Wailer, Shackled and Head
Turnkey rendered and looked at): windup, strike, slam, roar, stagger, death, reach, cross, kneel, rise.

## 4. The monsters

Space: +x is the body's left, +y up, +z forward. All lengths in blocks at the body's size. A point is read with
`BossBody.point(name)`; its rest pose position is given from the feet (x to the body's left, y over the floor, z in
front).

### 4.1 `mob_f1_shackled` the Shackled (grunt)

A starved prisoner bent nearly double (chest leans 24 degrees), head hanging, arms too long and held a little
forward. Wrist irons with their chains: the right one snapped after three links, the left one six links long with
the wall stone it was torn out with at its end, just over the floor. Iron collar with four links down the chest,
a dark rag round the hips, one ankle iron. Reads as "chained man" from the chains at both hands.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.78, 0.00 | - | 0.00, 0.78, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.24, 0.00 | -24, 0, 0 | 0.00, 1.01, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.57, 0.07 | 7.2, 0, 0 | 0.00, 1.51, 0.30 |
| 4 | `arm_l` | `chest` | 0.28, 0.47, 0.00 | 36, 0, 3 | 0.28, 1.44, 0.19 |
| 5 | `arm_r` | `chest` | -0.28, 0.47, 0.00 | 36, 0, -3 | -0.28, 1.44, 0.19 |
| 6 | `leg_l` | `hips` | 0.11, -0.03, 0.00 | - | 0.11, 0.74, 0.00 |
| 7 | `leg_r` | `hips` | -0.11, -0.03, 0.00 | - | -0.11, 0.74, 0.00 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12136 | 6 | 0.33, 0.47, 0.24 |  |
| `torso` | `chest` | 12137 | 12 | 0.37, 0.66, 0.33 |  |
| `head` | `head` | 12138 | 8 | 0.27, 0.32, 0.28 |  |
| `arm_l` | `arm_l` | 12139 | 15 | 0.26, 1.44, 0.16 |  |
| `leg_l` | `leg_l` | 12140 | 5 | 0.15, 0.77, 0.20 |  |
| `arm_r` | `arm_r` | 12141 | 10 | 0.25, 0.96, 0.16 |  |
| `leg_r` | `leg_r` | 12142 | 8 | 0.22, 0.79, 0.21 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.74, 0.03 | -0.32, 0.73, 0.38 |
| `hand_l` | `arm_l` | 0.00, -0.74, 0.03 | 0.32, 0.73, 0.38 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.64, 0.33 |

### 4.2 `mob_f1_rat` the Gaol Rat (pack)

Two blocks from nose to tail tip, half a block high: high haunch, low head, bristle ridge, yellow incisors, torn
ears, a naked ringed tail in two segments. `glow` is the pair of eyes (tallow yellow, full light): the only thing
you see of it in a dark corridor. Carrier hint: something small and fast (the body does not care; its walk speed
comes from the mob, the stride from the low hip).

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.30, -0.19 | - | 0.00, 0.30, -0.19 |
| 2 | `chest` | `hips` | 0.00, -0.03, 0.41 | - | 0.00, 0.27, 0.22 |
| 3 | `head` | `chest` | 0.00, 0.00, 0.19 | -10, 0, 0 | 0.00, 0.27, 0.41 |
| 4 | `arm_l` | `chest` | 0.14, -0.06, 0.03 | - | 0.14, 0.20, 0.25 |
| 5 | `leg_l` | `hips` | 0.17, -0.05, -0.05 | - | 0.17, 0.25, -0.23 |
| 6 | `arm_r` | `chest` | -0.14, -0.06, 0.03 | - | -0.14, 0.20, 0.25 |
| 7 | `leg_r` | `hips` | -0.17, -0.05, -0.05 | - | -0.17, 0.25, -0.23 |
| 8 | `tail1` | `hips` | 0.00, 0.02, -0.25 | 16, 0, 0 | 0.00, 0.31, -0.44 |
| 9 | `tail2` | `tail1` | 0.00, 0.00, -0.34 | 12, 0, 0 | 0.00, 0.22, -0.77 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `body` | `hips` | 12143 | 9 | 0.40, 0.45, 0.82 |  |
| `head` | `head` | 12144 | 9 | 0.45, 0.38, 0.52 |  |
| `glow` | `head` | 12145 | 2 | 0.24, 0.05, 0.05 | bright (full light) |
| `arm_l` | `arm_l` | 12146 | 2 | 0.10, 0.24, 0.15 |  |
| `leg_l` | `leg_l` | 12147 | 3 | 0.11, 0.36, 0.26 |  |
| `arm_r` | `arm_r` | 12148 | 2 | 0.10, 0.24, 0.15 |  |
| `leg_r` | `leg_r` | 12149 | 3 | 0.11, 0.36, 0.26 |  |
| `tail1` | `tail1` | 12150 | 1 | 0.09, 0.09, 0.39 |  |
| `tail2` | `tail2` | 12151 | 2 | 0.06, 0.06, 0.55 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `head` | `head` | 0.00, 0.00, 0.12 | 0.00, 0.24, 0.53 |
| `mouth` | `head` | 0.00, -0.09, 0.28 | 0.00, 0.12, 0.67 |

### 4.3 `mob_f1_chainlasher` the Chainlasher (ranged)

Tall, lean, bent at the waist. Hood cropped to two dog ears, iron muzzle with bars, a chain slung across the
chest. Left arm: an iron shoulder plate, the forearm wound thick with chain, a loop of it hanging from the fist.
Right arm: the hook, a third of a block long, bright steel so it is seen before it is thrown.

- The hook is a part of its own (`hook`, on bone `arm_r`). What it throws: `mob_shot_hook`, part `shot` (4.7).
  Launch it from point `hook` and `hide("hook", true)` while it is out (through `BossBody.of(mob)`; Core's
  `BossSpawnAccess` has no hide call yet, so without one the fist simply keeps its hook). The line between
  thrower and hook: `mob_f1_chain` (4.8), from point `hand_r`.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.91, 0.00 | - | 0.00, 0.91, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.27, 0.00 | -15, 0, 0 | 0.00, 1.18, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.61, 0.05 | 8.25, 0, 0 | 0.00, 1.75, 0.21 |
| 4 | `arm_l` | `chest` | 0.28, 0.47, 0.00 | 18, 0, 3 | 0.28, 1.64, 0.12 |
| 5 | `arm_r` | `chest` | -0.28, 0.47, 0.00 | 18, 0, -3 | -0.28, 1.64, 0.12 |
| 6 | `leg_l` | `hips` | 0.11, -0.03, 0.00 | - | 0.11, 0.88, 0.00 |
| 7 | `leg_r` | `hips` | -0.11, -0.03, 0.00 | - | -0.11, 0.88, 0.00 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12152 | 6 | 0.33, 0.53, 0.25 |  |
| `torso` | `chest` | 12153 | 5 | 0.41, 0.65, 0.26 |  |
| `head` | `head` | 12154 | 12 | 0.28, 0.40, 0.47 |  |
| `arm_l` | `arm_l` | 12155 | 11 | 0.22, 1.26, 0.22 |  |
| `leg_l` | `leg_l` | 12156 | 4 | 0.17, 0.90, 0.24 |  |
| `arm_r` | `arm_r` | 12157 | 4 | 0.13, 0.82, 0.13 |  |
| `leg_r` | `leg_r` | 12158 | 4 | 0.17, 0.90, 0.24 |  |
| `hook` | `arm_r` | 12159 | 11 | 0.09, 0.45, 0.63 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.72, 0.00 | -0.32, 0.92, 0.16 |
| `hook` | `arm_r` | 0.00, -0.95, 0.22 | -0.33, 0.71, 0.39 |
| `hand_l` | `arm_l` | 0.00, -0.72, 0.00 | 0.32, 0.92, 0.16 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.89, 0.23 |

### 4.4 `mob_f1_turnkey` the Turnkey (brute)

A block wide. Linen shirt, belly, leather apron to the shins, a sack hood with two holes, an iron band and a
knot on top. Banded cudgel in the right fist, lying forward (point `weapon` is its cap: where the slam's ring
starts). Part `keys` on bone `sack`: an iron ring with three brass keys in front of the left hip, swinging.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 0.76, 0.00 | - | 0.00, 0.76, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.31, 0.00 | -7, 0, 0 | 0.00, 1.07, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.58, 0.05 | 5.6, 0, 0 | 0.00, 1.64, 0.12 |
| 4 | `arm_l` | `chest` | 0.40, 0.45, 0.00 | - | 0.40, 1.51, 0.05 |
| 5 | `arm_r` | `chest` | -0.40, 0.45, 0.00 | - | -0.40, 1.51, 0.05 |
| 6 | `leg_l` | `hips` | 0.16, -0.03, 0.00 | - | 0.16, 0.72, 0.00 |
| 7 | `leg_r` | `hips` | -0.16, -0.03, 0.00 | - | -0.16, 0.72, 0.00 |
| 8 | `sack` | `hips` | 0.19, 0.12, 0.32 | - | 0.19, 0.87, 0.32 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12160 | 5 | 0.55, 0.76, 0.46 |  |
| `torso` | `chest` | 12161 | 8 | 0.65, 0.69, 0.52 |  |
| `head` | `head` | 12162 | 7 | 0.33, 0.41, 0.32 |  |
| `arm_l` | `arm_l` | 12163 | 5 | 0.23, 0.86, 0.23 |  |
| `leg_l` | `leg_l` | 12164 | 4 | 0.27, 0.74, 0.35 |  |
| `arm_r` | `arm_r` | 12165 | 11 | 0.23, 0.87, 1.02 |  |
| `leg_r` | `leg_r` | 12166 | 4 | 0.27, 0.74, 0.35 |  |
| `keys` | `sack` | 12167 | 14 | 0.36, 0.79, 0.06 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.70, 0.00 | -0.40, 0.81, -0.03 |
| `weapon` | `arm_r` | 0.00, -0.70, 0.72 | -0.40, 0.72, 0.69 |
| `hand_l` | `arm_l` | 0.00, -0.70, 0.00 | 0.40, 0.81, -0.03 |
| `head` | `head` | 0.00, 0.14, 0.00 | 0.00, 1.78, 0.12 |

### 4.5 `mob_f1_wailer` the Wailer (caster)

A grey shroud that floats, tapering to tatters a hand's width over the floor. Elbows wide, hands clapped over the
ears, head thrown back; the shroud hangs from the arms like curtains. The mouth is bound with a linen band knotted
behind the head. Ribs show through a rent. `glow`: two points of pale light deep in the eye pits.

- The hush circle starts well from point `mouth` or under the body (the mob's feet).

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 1.12, 0.00 | - | 0.00, 1.12, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.23, 0.00 | -10, 0, 0 | 0.00, 1.35, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.53, 0.03 | 26, 0, 0 | 0.00, 1.86, 0.12 |
| 4 | `arm_l` | `chest` | 0.20, 0.43, 0.00 | - | 0.20, 1.77, 0.07 |
| 5 | `arm_r` | `chest` | -0.20, 0.43, 0.00 | - | -0.20, 1.77, 0.07 |
| 6 | `tail1` | `hips` | 0.00, -0.10, -0.03 | - | 0.00, 1.02, -0.03 |
| 7 | `tail2` | `tail1` | 0.00, -0.33, -0.07 | - | 0.00, 0.69, -0.10 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12168 | 3 | 0.31, 0.39, 0.22 |  |
| `torso` | `chest` | 12169 | 8 | 0.42, 0.56, 0.21 |  |
| `head` | `head` | 12170 | 12 | 0.28, 0.57, 0.29 |  |
| `glow` | `head` | 12171 | 4 | 0.14, 0.04, 0.01 | bright (full light) |
| `arm_l` | `arm_l` | 12172 | 7 | 0.35, 0.90, 0.12 |  |
| `arm_r` | `arm_r` | 12173 | 7 | 0.35, 0.90, 0.12 |  |
| `tail1` | `tail1` | 12174 | 1 | 0.31, 0.46, 0.21 |  |
| `tail2` | `tail2` | 12175 | 8 | 0.26, 0.72, 0.18 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | -0.03, 0.26, 0.00 | -0.24, 2.02, 0.12 |
| `hand_l` | `arm_l` | 0.03, 0.26, 0.00 | 0.24, 2.02, 0.12 |
| `head` | `head` | 0.00, 0.13, 0.00 | 0.00, 1.98, 0.09 |
| `mouth` | `head` | 0.00, 0.07, 0.13 | 0.00, 1.96, 0.23 |

### 4.6 `mob_f1_head_turnkey` the Head Turnkey (the room's Warden)

Half again a man. A black coat to the ankles painted with keys row over row (front and back), real keys hanging
from its hem; the front skirt is part `tabard` on bone `tabard` and swings. Wide hat, a key through its band, grey
beard, a padlock on a chain on the chest. Right fist: the great key held like a mace, lying forward (point `weapon`
is its bit). Left fist: a crook with a cage lantern at head height; its flame is part `glow` (full light), point
`lantern` is the flame.

- **Sized for a mob of scale 1.5** (a zombie at 1.5 is 2.9 blocks tall, like the body under its hat). At scale
  1.0 the body would be 2.2 blocks.
- Nine parts, the limit of a monster.

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 1.15, 0.00 | - | 0.00, 1.15, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.43, 0.00 | -5, 0, 0 | 0.00, 1.57, 0.00 |
| 3 | `head` | `chest` | 0.00, 0.85, 0.04 | 3.5, 0, 0 | 0.00, 2.42, 0.12 |
| 4 | `arm_l` | `chest` | 0.54, 0.68, 0.00 | - | 0.54, 2.25, 0.06 |
| 5 | `arm_r` | `chest` | -0.54, 0.68, 0.00 | - | -0.54, 2.25, 0.06 |
| 6 | `leg_l` | `hips` | 0.19, -0.04, 0.00 | - | 0.19, 1.10, 0.00 |
| 7 | `leg_r` | `hips` | -0.19, -0.04, 0.00 | - | -0.19, 1.10, 0.00 |
| 8 | `tabard` | `hips` | 0.00, 0.04, 0.26 | - | 0.00, 1.19, 0.26 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12176 | 18 | 0.72, 1.51, 0.56 |  |
| `tabard` | `tabard` | 12177 | 14 | 0.73, 1.32, 0.06 |  |
| `torso` | `chest` | 12178 | 13 | 1.17, 0.98, 0.57 |  |
| `head` | `head` | 12179 | 12 | 0.65, 1.17, 0.65 |  |
| `arm_l` | `arm_l` | 12180 | 16 | 0.34, 1.98, 0.71 |  |
| `leg_l` | `leg_l` | 12181 | 4 | 0.29, 1.13, 0.43 |  |
| `arm_r` | `arm_r` | 12182 | 15 | 0.34, 1.43, 1.65 |  |
| `leg_r` | `leg_r` | 12183 | 4 | 0.29, 1.13, 0.43 |  |
| `glow` | `arm_l` | 12184 | 4 | 0.14, 0.30, 0.14 | bright (full light) |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_r` | `arm_r` | 0.00, -0.96, 0.00 | -0.54, 1.30, -0.02 |
| `weapon` | `arm_r` | 0.00, -1.15, 0.89 | -0.54, 1.03, 0.85 |
| `hand_l` | `arm_l` | 0.00, -0.96, 0.00 | 0.54, 1.30, -0.02 |
| `lantern` | `arm_l` | 0.00, 0.30, 0.39 | 0.54, 2.51, 0.47 |
| `head` | `head` | 0.00, 0.17, 0.00 | 0.00, 2.59, 0.12 |

### 4.7 `mob_shot_hook` what the Chainlasher throws

One bone `hips`, one part `shot` (CMD 12202), the shape the other shots have: a hook with three links, drawn
turned 45 degrees so it lies across the picture when the item faces the viewer. 0.65 blocks across at display
scale 0.5. Use it as `MonsterLooks` uses its shots: a `Snowball` carrier with
`setItem(bosses.bodyPart("mob_shot_hook", "shot"))`, no vanilla arrow.

### 4.8 `mob_f1_chain` a length of chain

One bone, one part `chain` (CMD 12203): eight links along the model's z, middle at the origin, no offset. In an
`ItemDisplay` (transform FIXED) with scale `s` it is `2 * s` blocks long and about `0.2 * s` thick: scale
(0.5, 0.5, 0.5 * length) and a rotation onto the line draws a chain of any length between two points (the links
stretch with it; chain several displays of one block for a long line). Meant for the Chainlasher's drag line and
the Sentinel's sweep.

## 5. `mob_f1_sentinel` the Sentinel

The prison's last door, walking: riveted iron, 4.17 blocks to the top of the shackle (3.7 to the top of the lock)
and 2.7 wide over the shoulders. The chest is a cell door in its frame with strap hinges and a barred window, tallow
light behind the bars; the shoulders are hinge barrels lying front to back, three knuckles on a pin; the helm is a
padlock with its shackle and looks out of a lit keyhole; manacles with broken chains on both forearms (five links
left, three right), ankle irons, the cell's tally plate hanging from the belt on two chains, and in the right fist a
brass key 2.0 blocks long, held forward and down.

- **Sized for the template's scale 1.85** (`bosses/dungeon_sentinel.yml`, a husk: hit box 1.1 x 3.6). The phase 2
  scale 2.05 of today's file would make it 4.6 blocks; keep one scale or change `scale_ref` in `dungeon_f1.py`.
- `size` is 1.22, so the parts' view range is the bosses' normal 1.4 (the 2.4 of `BossBody` starts above size 2).

Bones (pivot relative to the parent's pivot, in blocks at the body's size; rest = pitch, yaw, roll):

| # | bone | parent | pivot x, y, z | rest | pivot over the floor (rest pose) |
|---|---|---|---|---|---|
| 1 | `hips` | root | 0.00, 1.52, 0.00 | - | 0.00, 1.52, 0.00 |
| 2 | `chest` | `hips` | 0.00, 0.34, 0.00 | -4, 0, 0 | 0.00, 1.87, 0.00 |
| 3 | `head` | `chest` | 0.00, 1.14, 0.04 | 4, 0, 0 | 0.00, 3.01, 0.12 |
| 4 | `door` | `chest` | 0.50, 0.04, 0.47 | - | 0.50, 1.87, 0.47 |
| 5 | `tabard` | `hips` | 0.00, -0.08, 0.37 | - | 0.00, 1.45, 0.37 |
| 6 | `arm_l` | `chest` | 0.92, 0.92, 0.00 | - | 0.92, 2.78, 0.06 |
| 7 | `fore_l` | `arm_l` | 0.04, -0.76, 0.00 | 12, 0, 0 | 0.95, 2.02, 0.01 |
| 8 | `leg_l` | `hips` | 0.34, -0.08, 0.00 | - | 0.34, 1.45, 0.00 |
| 9 | `shin_l` | `leg_l` | 0.00, -0.69, 0.00 | - | 0.34, 0.76, 0.00 |
| 10 | `arm_r` | `chest` | -0.92, 0.92, 0.00 | - | -0.92, 2.78, 0.06 |
| 11 | `fore_r` | `arm_r` | -0.04, -0.76, 0.00 | 12, 0, 0 | -0.95, 2.02, 0.01 |
| 12 | `leg_r` | `hips` | -0.34, -0.08, 0.00 | - | -0.34, 1.45, 0.00 |
| 13 | `shin_r` | `leg_r` | 0.00, -0.69, 0.00 | - | -0.34, 0.76, 0.00 |
| 14 | `key` | `fore_r` | -0.01, -0.80, 0.00 | -37, 0, 0 | -0.96, 1.23, 0.12 |
| 15 | `key_tip` | `key` | 0.00, 0.00, 0.72 | - | -0.96, 0.88, 0.76 |

Parts (one item display each; size of the part's box in blocks):

| part | bone | CMD | cuboids | box x, y, z | |
|---|---|---|---|---|---|
| `pelvis` | `hips` | 12185 | 7 | 1.14, 0.82, 0.81 |  |
| `torso` | `chest` | 12186 | 12 | 1.68, 1.52, 1.06 |  |
| `heart` | `chest` | 12187 | 3 | 0.69, 0.42, 0.03 | bright (full light) |
| `door` | `door` | 12188 | 16 | 1.11, 1.01, 0.20 |  |
| `head` | `head` | 12189 | 12 | 0.90, 1.22, 0.76 |  |
| `eye` | `head` | 12190 | 4 | 0.18, 0.37, 0.02 | bright (full light) |
| `tabard` | `tabard` | 12191 | 6 | 0.66, 0.92, 0.14 |  |
| `arm_l` | `arm_l` | 12192 | 9 | 0.63, 1.28, 1.18 |  |
| `fore_l` | `fore_l` | 12193 | 11 | 0.69, 1.36, 0.57 |  |
| `leg_l` | `leg_l` | 12194 | 2 | 0.50, 0.90, 0.60 |  |
| `shin_l` | `shin_l` | 12195 | 5 | 0.55, 0.80, 0.88 |  |
| `arm_r` | `arm_r` | 12196 | 9 | 0.63, 1.28, 1.18 |  |
| `fore_r` | `fore_r` | 12197 | 9 | 0.69, 1.07, 0.57 |  |
| `leg_r` | `leg_r` | 12198 | 2 | 0.50, 0.90, 0.60 |  |
| `shin_r` | `shin_r` | 12199 | 5 | 0.55, 0.80, 0.88 |  |
| `key` | `key` | 12200 | 7 | 0.20, 0.53, 1.32 |  |
| `key_bit` | `key_tip` | 12201 | 6 | 0.20, 0.69, 0.71 |  |

Points (offset in the bone's frame, and where that is in the rest pose):

| point | bone | offset x, y, z | rest pose x, y, z |
|---|---|---|---|
| `hand_l` | `fore_l` | 0.01, -0.80, 0.00 | 0.96, 1.23, 0.12 |
| `chain_l` | `fore_l` | 0.34, -1.25, 0.00 | 1.30, 0.78, 0.18 |
| `foot_l` | `shin_l` | 0.00, -0.76, 0.11 | 0.34, 0.00, 0.11 |
| `hand_r` | `fore_r` | -0.01, -0.80, 0.00 | -0.96, 1.23, 0.12 |
| `chain_r` | `fore_r` | -0.34, -0.92, 0.00 | -1.30, 1.11, 0.14 |
| `foot_r` | `shin_r` | 0.00, -0.76, 0.11 | -0.34, 0.00, 0.11 |
| `weapon` | `key_tip` | 0.00, -0.34, 0.40 | -0.96, 0.38, 0.94 |
| `key_tip` | `key_tip` | 0.00, 0.00, 0.71 | -0.96, 0.53, 1.38 |
| `head` | `head` | 0.00, 0.34, 0.00 | 0.00, 3.35, 0.12 |
| `mouth` | `head` | 0.00, 0.32, 0.42 | 0.00, 3.33, 0.54 |
| `heart` | `chest` | 0.00, 0.69, 0.46 | 0.00, 2.52, 0.50 |
| `door_hinge` | `chest` | 0.50, 0.53, 0.47 | 0.50, 2.37, 0.51 |
| `door` | `door` | -0.50, 0.50, 0.05 | 0.00, 2.36, 0.56 |
| `top` | `head` | 0.00, 1.16, 0.00 | 0.00, 4.17, 0.12 |

### 5.1 The parts a director switches

| call | effect |
|---|---|
| `hide("heart", true)` | the light behind the window goes out; with the door open the cell is black and empty (the death) |
| `hide("eye", true)` | the keyhole goes dark (arrival before it wakes, death) |
| `hide("key", true)` | the whole key (`key` and `key_bit`) is gone from the fist (thrown, dropped) |
| `shed("key", 12)` | the key falls out of the fist and lies beside the body |
| `shed("door", 12)` | the door comes off and lies on the floor (an alternative to swinging it open) |
| `hide("tabard", true)` | the tally plate is gone (torn off in phase 2, if wanted) |
| `flash(n)`, `glow(on)`, `presence(share)`, `sink(blocks)` | as for every boss body |

### 5.2 The door

Bone `door` (index 4) hangs on `chest`; its pivot is the hinge line at the body's left edge of the door, at the
door's lower end. In the bone's frame the door runs from x = 0 (hinge) to x = -0.99 (free edge), y = 0 to 0.99,
0.11 thick. **Yaw 0 is shut; yaw +110 is wide open** (the free edge swings forward and to the body's left; seen in
the tile "door" of `13_f1_body_sentinel_moves.jpg`). Behind it the torso carries a black face (`cell_dark`) and
part `heart`. Nothing in `BodyMoves` turns `door` today, so it stays shut until a clip names it.

Points: `door_hinge` (on `chest`, the middle of the hinge line: where a hinge shriek or sparks belong), `door` (on
bone `door`, the middle of the leaf: it moves with the door), `heart` (on `chest`, the middle of the window).

### 5.3 Anchors for effects

| what | point | note |
|---|---|---|
| key slam: where the blow lands | `weapon` | the middle of the key's bit; in the plugin's `slam` it comes down in front of the feet (the clip is not solved against this rig: read the point, do not assume the floor) |
| the far end of the key | `key_tip` | |
| chain sweep: where the chain starts | `chain_l` | the lower end of the left manacle's chain (five links); `chain_r` on the right (three links) |
| hands | `hand_l`, `hand_r` | fist centres |
| the keyhole (voice, Roll Call) | `mouth` | `head` is the middle of the lock |
| footfalls | `foot_l`, `foot_r` | under each foot |
| the top of the shackle | `top` | name plate, a lamp going out over it |

### 5.4 Moves

Plays today, without a change in Java (looked at on `13_f1_body_sentinel_clips.jpg`):

| the fight needs | play | how it looks on this body |
|---|---|---|
| walk | nothing (automatic) | two-jointed legs, arms swing, the tally plate swings (`tabard`) |
| Key Slam, the tell | `windup` (holds) | the key goes up over the right shoulder, body turned |
| Key Slam, the blow | `slam` | both fists up, then down hard, knees bent: the key's bit comes down in front of the feet |
| a one-handed blow | `strike` | the right arm comes down across the body |
| Roll Call, the call | `roar` | chest out, arms wide, head back (no jaw: the keyhole looks up) |
| phase change, stun | `stagger` (holds), `kneel` / `rise` | bent over, head hanging / down on a knee and up again |
| a two-armed sweep | `cross` | arms crossed before the chest, then torn apart to both sides |
| death | `death` (holds) | sinks to its knees and folds |

`poise`, `ram`, `whirl`, `cast`, `condemn`, `rebuke` are solved against the Pathwarden's rig and blades (points in
the floor); they play here but nothing lands where they aim.

Three poses the fight asks for have **no clip yet**. The angles below were posed on the body with the forge
renderer, which uses the plugin's euler order (tiles "sweep_back", "sweep_through", "rollcall", "door" of
`13_f1_body_sentinel_moves.jpg`); they are a start to tune in a client, written the way `BodyMoves` writes clips.
`BodyMovesTest.movesOnlyTurnBonesTheBodiesHave` accepts `door` and `key` because this body is in the catalog.

```java
// Chain Sweep, low: it crouches and turns to its left, the left arm out with the chain behind it, then the arm
// comes across its front to its right. Draw the chain with mob_f1_chain from point "chain_l".
Clip sweep = new Clip("chainsweep", false);
sweep.key(0f);
Key back = sweep.key(0.3f).lift(-0.08f).b("chest", -14, 48, 0).b("head", 0, -40, 0)
        .b("arm_l", -30, 0, 62).b("fore_l", 8, 0, 0).b("arm_r", -12, 0, -16).b("fore_r", 20, 0, 0)
        .b("leg_l", 24, 0, 6).b("shin_l", -44, 0, 0).b("leg_r", 24, 0, -6).b("shin_r", -44, 0, 0);
sweep.key(0.45f).like(back);
Key through = sweep.key(0.7f).lift(-0.08f).b("chest", -18, -52, 0).b("head", 0, 44, 0)
        .b("arm_l", 62, 0, 30).b("fore_l", 14, 0, 0).b("arm_r", -24, 0, -22).b("fore_r", 20, 0, 0)
        .b("leg_l", 24, 0, 6).b("shin_l", -44, 0, 0).b("leg_r", 24, 0, -6).b("shin_r", -44, 0, 0);
sweep.key(0.85f).like(through);
sweep.key(1f);

// Roll Call, reading: the left fist comes up before the keyhole like a list held to the light, the head bows to
// it, the key hangs. Hold it while the names are read, then play "roar".
Clip roll = new Clip("rollcall", true);
roll.key(0f);
roll.key(1f).b("chest", 6, 8, 0).b("head", -20, 16, 0).b("arm_l", 58, 0, -6).b("fore_l", 62, 0, 0)
        .b("arm_r", -8, 0, -14).b("fore_r", 4, 0, 0).b("key", 24, 0, 0);

// The door opens (the death: play it over "death", or alone while it still stands, then hide "heart").
Clip open = new Clip("dooropen", true);
open.key(0f);
open.key(1f).b("door", 0, 110, 0);
```

Bone `key` (index 14, on `fore_r` at the fist, rest pitch -37) lets a clip turn the key in the fist: pitch +37
lays it along the forearm, pitch -90 from there points it at the floor. `key_tip` only carries the second half
of the key (a model may be 47 px long) and should not be turned.

## 6. Pack and registries

- `build_served_pack.py` `COPY` already lists `assets/aetherion/models/item/boss` and
  `assets/aetherion/textures/item/boss`: all 77 new files are under them (checked with the rule 16 snippet against
  the untracked files; it printed nothing). **No new COPY row is needed.** The CMD rows reach the served pack
  through `gui_icons.json` (`merge_gui_overrides`), the catalog is a resource of the BossEngine jar.
- `gui_icons.json` is also written by the prop tools. `bossforge.py write` only replaces its own rows
  (`aetherion:item/boss/...` on `music_disc_relic`), so the order of the runs does not matter; run it again after a
  merge conflict in that file.
- The codes are append-only. **Never rename or drop a part once this is live** (the deploy check fails on a missing
  file); move its cuboids and keep the name.
- Mob range 12001 to 12600: 203 used, 397 free. Floors 2 and 3 fit the same way (`mob_f2_*`, `mob_f3_*`).

## 7. Checks run

- `BodyMovesTest` (7 tests) with the new catalog: all pass. The Maven surefire provider for JUnit is not in the
  offline repository (`mvn -o ... test` stops there after compiling), so the test methods were run directly on the
  compiled classes.
- A script check of the nine new bodies: 3 to 9 parts for the six monsters, every bone hangs on an earlier one,
  every part's code equals `codes.json` and its `gui_icons.json` row, codes unique, every model element inside
  -16..32 with turns of 22.5 or 45 degrees, atlases 64 to 512.
- `MonsterLooksTest` was not run (AetherionItems was not compiled here); the catalog entries it reads are
  unchanged.

## 8. Not done

- Not seen in a client: sizes against a real player, the brightness of the `bright` parts in a dark room, z-fight
  at a distance.
- No Java: no carrier types, no `MonsterLooks` entries (the dungeon dresses by id), no clips for the three poses in
  5.4, no sounds.
- The rest of the Sentinel's fight (cages, bars, grates, the portcullis) is props and arena, not this body.
