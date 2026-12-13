# 3D tools: how to add the next families (note for Opus)

State 2026-12-13, branch `claude/tool3d`, all in `BossEngine/tools/bossforge/tools3d.py`. Built: the pickaxe
line (seven tiers), the sword line (six: `simple_sword`, `combat_sword`..`_5`; CMDs 1004, 1014, 2121, 2141,
2161, 2181), the axe line (six: `simple_axe` wooden_axe 1003, `foraging_axe`..`_5` = wooden/iron/diamond/netherite/
netherite axe 3105, 3110, 3115, 3120, 3125), the hoe line **as scythes** (Robb 2026-12-13: the hoes must read as a
scythe; six: `simple_hoe` wooden_hoe 1005, `farming_hoe`..`_5` = wooden/iron/diamond/netherite/netherite hoe 2805,
2810, 2815, 2820, 2825) and the fishing rods (five, keyed by
the live model names `fishing_rod_t1`..`t5` = `fishing_rod`..`fishing_rod_5`, all fishing_rod 2905..2925). CMDs
read from `CustomItem.java`, `ForagingItems.java`, `FarmingItems.java`, `FishingItems.java`; model names from the
October pack. Previews in
`docs/items/shots/`: `tool3d_set.png` (every family under every tier, upright and in a 48 px slot), one
`tool3d_<family>_tiers.png` each, `tool3d_master_iron.png`, `tool3d_sword_iron.png`, `tool3d_axe_iron.png`,
`tool3d_scythe_iron.png`, `tool3d_rod_iron.png`. **`sword()`, `axe()` and `scythe()` are the worked examples: read
them first.** **Nothing was seen in a client**; the pictures are the tool's own renders.

## Run

    cd BossEngine/tools/bossforge
    python tools3d.py preview <dir>            # iron master, one tier sheet per family, the set sheet
    python tools3d.py preview <dir> id,id      # one sheet per id (sides, slot at 32/48 px, first person)
    python tools3d.py write                    # models, atlases, redirects (an atlas whose texels did not
                                               # change keeps its file, whatever Pillow packs it into)

## Add a family (gaff, hammer; sword, axe and scythe are done this way)

1. **Rows**: add the ids to `TIERS`. Take the colours of the matching pickaxe tier so a tier reads the same
   across families: `"combat_sword_2": dict(TIERS["mining_pickaxe_2"], material=..., cmd=...)`. Material and
   CMD come from `CustomItem.java`, the model name from the live pack's material file (handoff section 2 way).
   The tier marks stay: wood/stone are lashed with cord (`lash`), iron has brass and an aqua gem, diamond a
   crystal `tip`, netherite a gold `inlay` and `crest`, Mythic glows (runes, `shards`).
2. **Builder**: copy `pickaxe(tier)`. Keep its haft block (haft, grip, band, pommel, knob) and the eye; replace
   `_arms()` by the family's head. `_mirror()` makes two-sided parts, `weapons._both_z()` inlays on both
   cheeks. Tags decide the paint in `_paint()`: `head`, `spine` (raised bevel, lit, carries the inlay), `tip`,
   `bit` (glows), `trim`, `gem`, `cord`. Reuse the tags and `_paint()` works unchanged.
3. **Register**: like `SWORDS`: `TIERS.update(ROWS)`, `MAKERS.update(...)`, one entry in `FAMILIES` (its tier
   sheet). `build()`, `write()` and the previews then cover it.
4. **Pack**: add the new redirect files to the `COPY` block in `AetherionItems/tools/build_served_pack.py`
   (the two `tool` folders are already listed).

## Pose per family (upright, fist at the origin, up +y, thin along z)

- **Sword** (built): blade up; edge, flank and a raised ridge (tag `spine`, carries the inlay upright), a
  point turned by 45 degrees. `display()` works as is; the slot fit is automatic.
- **Axe** (built), **scythe** (built, the hoe items): one-sided head; the cutting side looks to **-x**, so it
  faces forward in the hand and up-left in the slot like the vanilla sprites. `_haft()` is the pickaxe's haft
  block, `_eye()` the eye with strap, poll and the tier's fixing (cord or collar, langets, cheeks, gem),
  `_crest_shards()` the marks over it; both families share them. The axe's head is a neck, a bearded blade (a cut
  crystal on diamond and Mythic: the whole blade), an edge bowed out in three steps and a spine along the neck.
  The scythe sits on a longer snath (`SCYTHE_EYE`); out of the eye its blade rises, sweeps to -x and bends down
  to the point in pieces of 22.5 degrees (`SCYTHE_BLADE`, `SCYTHE_POINT`; `_strip()` lays a cuboid along any
  multiple of 22.5 degrees, turning it about its own middle). Each piece has a raised back (lit, carries the
  inlay), the blade under it and the lit edge on the inside of the bend; the outer half is the tier's second
  material, the point the bit colour. It reads as a scythe in a 32 px slot.
- **Fishing rod** (built): `rod_display()` holds it in the game's `handheld_rod` pose (turned the other way
  round than a sword) with the fist on the sprite's grip and the tip-top **where the game starts the fishing
  line** (`FishingHookRenderer`: a fixed spot of the screen in the first person, the sprite's tip in the third),
  so the line leaves from our tip; the first-person preview marks that spot. That pins the length (`ROD_TIP`,
  28 texels fist to tip at the shared texel size). No hook hangs from the tip and the line runs along the rod
  through the guides: one model serves while the line is out too, so the material file needs **no `cast`
  model** (the October pack's `fishing_rod` file has no cast row for any code). The reel hangs on +x (where the
  sprite's line hangs) and grows with the tier (row key `reel`); `line` is the row's line colour.
- **Gaff** (hoe material, 1022..1024): a hook on a pole, not built.
- Size: `TEXEL_BLOCKS` (one texel in the third person) is shared, so longer tools are simply longer. Keep every
  atlas at 128 (`build()` raises above that) and all coordinates inside the exporter's limits.
- **Flicker**: two pieces that overlap must not have a face in the same plane facing the same way, or the game
  flickers between them. Give overlapping pieces a hair of depth between them (0.05 to 0.1 texel, like
  `gun._prism`, the axe's blade pieces and each scythe piece), or let them only touch. The axe, scythe and rod
  have no such face left where it can be seen. Fable's files still have one: where the crossed lashing of the
  wood and stone pickaxe and sword crosses (1 to 1.4 texels); offset the second diagonal by 0.06 as `_eye()` does
  if it flickers in the client.

## Not checked (do before going live)

- Any client. Look at one tier in the hand, in a slot, in an item frame and on the ground first; for a rod also
  cast it once (first and third person) and see the line leave the tip.
- CIT Resewn / OptiFine: the October pack names none of these lines in `cit/aetherion_items/`, but it has
  `tool_tide_latch.properties` (fishing_rod named "*Tide Latch*") and `tool_bounty_hoe.properties` (iron_hoe
  "*Bounty Hoe*"); they only matter if those two get models, then they go into `DROP` (catch-sphere way). The
  live zip may differ: check its two `cit/aetherion_items/` folders for any rule naming a pickaxe, sword, axe,
  hoe (scythe) or rod before the first build.
- The live zip itself: model names and the material files were taken from the October snapshot (handoff section
  2 way). If the live `fishing_rod` file maps the codes to other names or has `cast` rows of its own, the
  redirects must follow it. A build of `build_served_pack.py` on the October zip (stand-in) resolves every code
  of the five lines to its model here, the hook (9007) to its own.
- Left hand uses the game's mirror of the right-hand pose, like the boss weapons.

Not built: `compressed_stone_pickaxe`, `compacted_iron_pickaxe`, `compacted_diamond_pickaxe` (rows only, they can
reuse `pickaxe`), `compacted_cobble_hammer` (needs its own head), the blueprint tools `canopy_cleaver` (iron_axe
3112), `tide_latch` (fishing_rod 3142), `bounty_hoe` (iron_hoe 3122), the other items on hoe materials (gaffs
1022..1024, `obsidian_maul` 2606, `compacted_emerald_scythe` 2714, `resonance_scythe` 3303), and the Wooden Rod
wand (2601), which the live pack shows as `fishing_rod_t1`, so it takes the Nibble Rod's model.
