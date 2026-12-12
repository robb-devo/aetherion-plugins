# 3D tools: one master pickaxe, one generator for all its tiers

State 2026-12-12 (cloud session, read-only scan of `main` 7d18b51). Nothing here is built. This file is the map for
**one small Fable session** in Robb's Bridge app on his PC: a hard budget of about **4.60 USD** (Fable 5.2: 8 USD
per million input tokens, 40 USD per million output tokens, cache reads 0.20; so roughly 25,000 output tokens per
dollar; a long tool loop spends most of its money on thinking and on pictures it looks at). Everything below was
checked in the repo so that **you do not search**. Do not read anything that is not named here unless a step is blocked.

Robb's words (2026-12-12): the base progression tools should be 3D like the newer items (boss weapons, the
Lullbreaker, the lure fish, the props), "richtig krass" and as perfect as the money allows. Spend the budget on the
**design** (the master pickaxe and how a tier reads). Opus rolls the same generator out to swords, axes, hoes and
rods afterwards at no extra API cost, so **leave a generator an Opus session can extend by reading one short file**.

## 0. What to do, in this order (each step complete before the next, commit and push after each)

1. **Master model**: one excellent 3D pickaxe, written as a function of its tier (`pickaxe(tier)`), built first for
   one tier (the Iron Mining Pickaxe is the middle of the line). Previews of it: side views, the slot (gui) view at the
   size a slot really shows it, and the hand view. Look at the pictures (the Read tool shows PNGs), improve twice,
   stop. This is the part Fable is for: **more detail and more depth** than the old sprites, not flatter.
2. **Generator for all tiers**: the same function for every pickaxe tier in section 2 with fitting colours, materials
   and a few marks that make the line readable at a glance (wood to stone to iron to diamond to netherite to a
   glowing Mythic one). Writes the models, textures and the two pack lists of section 4. Previews: one tier sheet
   (all tiers side by side, upright and in a slot).
3. **A short note for Opus** `docs/items/TOOL3D_EXTEND.md` (one screen): how to add the sword, axe, hoe and rod
   families with this generator (which function to copy, what each family's pose in the hand is, the ids in
   section 6). No generator code for them, only the note.

Branch **`claude/tool3d`** from `origin/main`, in a **separate `git worktree`** (not the deploy clone: CLAUDE.md says
`_deploy/aetherion-plugins` is for builds from main; use e.g. `..\_tmp_tool3d`). Commit and push after each step.
**Nothing live, no merge, no pack build, no deploy, no Java change.** If `git push` fails on the PC (gh is not logged in
there), do not debug it: keep committing in the worktree and say so in the report; do not spend money on it.
Leave out: boss weapons, catch spheres, the Lull Drill (a flat sprite on purpose), the GOD pickaxes, armour.

## 1. History: what Robb rejected (this decides the target)

2026-12-10 a session redrew 139 item icons (these tools included) as **16x16 sprites** (`AetherionItems/tools/
gen_item_art.py`, PR #381, branch `claude/item-pixel-art`, reverted by PR #382). Robb: "Nah, das machen wir nicht
live. Damit bin ich nicht zufrieden." The icons were **chunkier and simpler** than the old 32/64 px ones. So the target
is **more** detail and depth: a real modelled tool (a head with a bevelled bit, a socket, a wrapped haft, a pommel,
gems or inlays by tier), textured with shaded ramps, not a flatter or smaller picture. Do not look at or reuse
`gen_item_art.py` for the look; its drawing helpers are for 16x16 and are the thing that failed. Robb saw the
newer 3D items (boss weapons, the revolver) and called them "übel geil": **those are the bar**.

## 2. The pickaxe tiers (what is shown today and what it must replace)

Checked in `AetherionItems/.../item/CustomItem.java` (`create*Pickaxe*`) and in the live-pack snapshot
`docs/prompts/texturepack_briefing/current_pack.zip` (October; the model names and overrides in it still match the
code). A custom item is a vanilla material plus a CustomModelData (CMD); the pack's model file of the material maps
the CMD to a model `minecraft:item/<id>`, and that model draws a sprite. **We replace that model, not the CMD.**

| tier (display name) | item id | material | CMD | model that shows it today |
|---|---|---|---|---|
| Beginner Pickaxe (tutorial) | `beginner_pickaxe` | `diamond_pickaxe` | 1001 | `minecraft:item/beginner_pickaxe` |
| Simple Pickaxe | `simple_pickaxe` | `wooden_pickaxe` | 1002 | `minecraft:item/simple_pickaxe` |
| Mining Pickaxe (green) | `mining_pickaxe` | `stone_pickaxe` | 1015 | `minecraft:item/mining_pickaxe` |
| Iron Mining Pickaxe (aqua), RARE; Temper's Pickaxe shares it | `mining_pickaxe_2` | `iron_pickaxe` | 2221 | `minecraft:item/mining_pickaxe_2` |
| Diamond Mining Pickaxe (purple), EPIC | `mining_pickaxe_3` | `diamond_pickaxe` | 2241 | `minecraft:item/mining_pickaxe_3` |
| Netherite Mining Pickaxe (gold), LEGENDARY | `mining_pickaxe_4` | `netherite_pickaxe` | 2261 | `minecraft:item/mining_pickaxe_4` |
| Mythic Mining Pickaxe (pink), MYTHIC | `mining_pickaxe_5` | `netherite_pickaxe` | 2281 | `minecraft:item/mining_pickaxe_5` |

These seven are the **base progression line** (the whole scope of step 2). Stretch only if money is left, in this
order: `compressed_stone_pickaxe` (stone, 2703), `compacted_iron_pickaxe` (iron, 2715), `compacted_diamond_pickaxe`
(diamond, 2716), `compacted_cobble_hammer` (iron, 2704; a hammer, needs its own head). Not in scope: `reinforced_
pickaxe` (iron, CMD 1008, no model of its own), the Lull Drill (netherite, 8601, `gen_lull_items.py`).

The textures of these models in the repo (`AetherionItems/resourcepack/assets/minecraft/textures/item/`) are
**stale** (the repo pack is never copied for item art, see section 4); the live sizes were 16 to 64 px sprites. Do
not read or build on them.

The tier names and rarities give you the story to tell with colour: wood, stone, iron, diamond-cyan, netherite
plus gold, then a Mythic one that glows (pink/violet). Mining is the first strand every player plays, so this line
is the first 3D item a player ever holds: it should feel like a tool, not a toy.

## 3. The existing 3D items to match, and the tooling (all of it is already there)

The look to match is **BossForge**: a body of cuboids (each face painted texel by texel from shaded colour ramps),
shaded and packed into ONE atlas, exported as a Java item model. It is built on **PetForge**. Python 3 with `numpy`
and `Pillow` only (no Java, no Maven, no Minecraft needed). Verified in the cloud: `python3 weapons.py preview` runs
in 0.3 s.

- **`BossEngine/tools/bossforge/weapons.py`** (371 lines): the template. Read `bridged_axe()` (lines 81 to 115) and
  `display()` + `write()` + `preview()` (lines 290 to 371). A weapon is built **upright, grip in the middle, running
  up +y, thin along z** with `ppb=16` (16 texels per block like vanilla); `ramps()` makes colour ramps, `speckle`,
  `edge`, `glow`, `_wrap` (a wound grip) are paint helpers from `bossforge.py` (lines 102 to 150).
  `display(length, grip, blocks)` builds the **game's own `handheld` pose** (the one every sword and axe sprite
  uses) for third and first person, plus gui, ground and fixed, so a modelled tool sits in the fist like a vanilla
  one. Re-use `display()`; a pickaxe is a handheld tool like a sword.
- **`BossEngine/tools/bossforge/exile_weapons.py`**: ten more of the same kind (maces, a bell, rods): how others
  made a head and a socket. Skim one function only.
- **`BossEngine/tools/bossforge/gun.py`** (512 lines): the newest and most careful. Its `first_person(...)` (line 443)
  and `preview(out)` (line 485) draw **what the player really sees** in the first person at the game's own hand
  position and 70 degree field of view. Copy that idea for the hand view of a pickaxe; do not read the gun itself.
- **`Aethermobs/tools/petforge/render.py`**: `render.render(body, yaw=-35, pitch=18, px=8, bg=(r,g,b,a))` returns a
  PIL image (z-buffer, orthographic, nearest texels). `forge.py` holds the data model (`Body`, `Part`, `Cuboid` with
  `rot=(axis, degrees, origin)`) and `shade()` / `pack()`; `export.py`'s `model_json()` writes the item model.
- **Props, for style only** (do not read unless needed): `AetherionItems/tools/fish_props.py` (the lure fish, Fable,
  2026-12-12), `gen_world_props.py`, `farm_props.py`, `gen_hub_props.py` (the helpers `box`, `face_box`, `tiled`).
- Sample the output of the weapons with `cd BossEngine/tools/bossforge && python3 weapons.py preview <dir>
  bridged_axe,gravwell_cleaver` and Read the PNG: that is the quality of the newer items (clean bevels, a worn
  wound grip, a lit edge, a glowing inlay).

**Limits the exporter enforces (it raises)**: every coordinate inside -16..32; an element may turn only by -45, -22.5,
0, 22.5 or 45 degrees about one axis; one atlas per model, a power of two up to 1024 (the weapons use 128; a pickaxe
should stay at 128 or below, seven of them are loaded per player); display translation within +-80, scale up to 4.
Make `gui_light` `"front"` like the weapons. Check the **slot view at the real slot size** (a slot is about 16 to
32 px on screen): a detail that is lost there is not worth its cuboids. Item models cannot be tinted at run time, so
every tier has its own atlas.

## 4. How the pack picks it up (so Opus can wire it without guessing)

`AetherionItems/resourcepack` holds only what the generators own. `AetherionItems/tools/build_served_pack.py` takes
the **live zip**, copies exactly the paths in its `COPY` tuple over it, drops the paths in `DROP`, merges
`gui_icons.json` overrides, makes the pack safe for newer clients and writes the served zip. The repo's own item
models and sprites are stale and are never copied except by an explicit `COPY` line (examples in the file: the
Canopy Cleaver blueprint, `charm_press`, `pet_biscuit`).

So the plan, **without a Java change and without a new CMD**:

1. Models and textures live in our namespace: `assets/aetherion/models/item/tool/<id>.json` and
   `assets/aetherion/textures/item/tool/<id>.png` (both folders are new; the weapons do the same in `.../weapon/`).
2. The seven existing model names stay and become redirects:
   `assets/minecraft/models/item/<id>.json` = `{"parent": "aetherion:item/tool/<id>"}` (the display block comes from
   the parent). The live material files already map CMD to those names (table in section 2), so nothing else moves.
3. `build_served_pack.py` gets three `COPY` lines (the two folders and the seven redirect files, listed one by one).
   **This is the only edit to that file and it belongs to step 2**; a comment next to it says what it is. The
   newer-client definitions (`newer_clients.py`) are built from the material overrides and need nothing.
4. **Pitfall for Opus (the catch-sphere lesson)**: clients with CIT Resewn / OptiFine (Robb's modpack) draw a sprite
   from `assets/minecraft/{citresewn,optifine}/cit/aetherion_items/` over a model. The October pack had no pickaxe
   `.properties` there (only `mining_pickaxe*.png` next to other rules), but the live pack must be checked for any rule
   that names a pickaxe; if one exists it goes into `DROP`. Say in the report that this was not checked (the live zip
   is not in the repo); Opus checks it when it builds the pack.

Do **not** edit `gui_icons.json` for this (its overrides are for materials with menu icons and `merge_gui_overrides.py`
refuses CMDs below ours). Do not touch `CustomItem.java`, `ItemProfile.java`, the economy or the recipes.

## 5. Files you will touch (and nothing else)

- new `BossEngine/tools/bossforge/tools3d.py` (or `AetherionItems/tools/gen_tool_models.py`, your choice; put it
  where the shared helpers import cleanly, `weapons.py` shows the `sys.path` way), modes `preview <dir>` and `write`
  exactly like `weapons.py`
- generated: `AetherionItems/resourcepack/assets/aetherion/{models,textures}/item/tool/*`,
  `AetherionItems/resourcepack/assets/minecraft/models/item/<seven ids>.json`
- `AetherionItems/tools/build_served_pack.py` (the COPY lines, step 2)
- `docs/items/TOOL3D_EXTEND.md` (step 3). **Do not edit `docs/PROJECT_STATE.md`** (about 7,000 lines; Opus updates it
  when the round goes live). Previews go to `docs/items/shots/` as small PNGs (a sheet of at most about 1,200 px wide).

Files **not to read** (they cost money and tell you nothing new): `docs/PROJECT_STATE.md`, `CustomItem.java`,
`gui_icons.json`, `ItemProfile.java`, any `*.json` model of the Lullbreaker (one 30 KB line).

## 6. For step 3: the other families (ids from the item list of the rejected redraw; materials and CMDs not checked)

Opus reads `CustomItem.java` for each family's material and CMD and the live pack's material files for the model
names (the same way as section 2). Families: swords `simple_sword`, `combat_sword`..`combat_sword_5`; axes `simple_axe`,
`foraging_axe`..`foraging_axe_5`, `canopy_cleaver`; hoes `simple_hoe`, `farming_hoe`..`farming_hoe_5`, `bounty_hoe`;
fishing `fishing_rod_t1`..`t5`, `catcher_gaff`, `_2`, `_3`; others (bows, crossbow with seven states, staffs, wands,
charms) are not tools and need their own thinking: leave them. Boss weapons and spheres stay as they are.

## 7. Report (German, short): what the master looks like, which tiers exist, what is not checked (CIT, the live
zip, any client), what is left over from the money, and the branch name. Say plainly that **nothing was seen in a
client**: the previews are this tool's own renders.
