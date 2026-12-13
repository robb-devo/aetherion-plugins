# 3D tools: how to add the next families (note for Opus)

State 2026-12-13, branch `claude/tool3d`. Built: the pickaxe line (seven tiers) and the sword line (six tiers:
`simple_sword`, `combat_sword`..`combat_sword_5`; CMDs 1004, 1014, 2121, 2141, 2161, 2181 read from
`CustomItem.java`, model names from the October pack) in `BossEngine/tools/bossforge/tools3d.py`. Previews:
`docs/items/shots/tool3d_master_iron.png`, `tool3d_pickaxe_tiers.png`, `tool3d_sword_tiers.png`,
`tool3d_sword_iron.png`. **`sword()` is the worked example of a second family: read it first.** **Nothing was seen in a client**; the pictures are the tool's own renders.

## Run

    cd BossEngine/tools/bossforge
    python tools3d.py preview <dir>            # iron master sheet + the sheet of every id in TIERS
    python tools3d.py preview <dir> id,id      # one sheet per id (sides, slot at 32/48 px, first person)
    python tools3d.py write                    # models, atlases, redirects (output is deterministic)

## Add a family (axe, hoe; the sword is done this way)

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
- **Axe, hoe**: one-sided head; the cutting side looks to **-x** (as `bridged_axe()`), so it faces forward in
  the hand and up-left in the slot like the vanilla sprites.
- **Fishing rod, gaff**: vanilla rods use `handheld_rod`, not `handheld`. `weapons.display()` only knows
  `HANDHELD`; add the `handheld_rod` numbers next to it. A rod also has a **cast** state (predicate `cast` in
  the material file): it needs a second model without the bobber. Not checked how the live pack maps it.
- Size: `TEXEL_BLOCKS` (one texel in the third person) is shared, so longer tools are simply longer. Keep every
  atlas at 128 (`build()` raises above that) and all coordinates inside the exporter's limits.

## Not checked (do before going live)

- Any client. Look at one tier in the hand, in a slot, in an item frame and on the ground first.
- CIT Resewn / OptiFine: the live zip may hold a `.properties` rule naming a pickaxe under
  `assets/minecraft/{citresewn,optifine}/cit/aetherion_items/`; if so it goes into `DROP`.
- The live zip itself (model names were taken from the October snapshot in the handoff).
- The ids, materials and CMDs of handoff section 6.
- Left hand uses the game's mirror of the right-hand pose, like the boss weapons.

Stretch, not built: `compressed_stone_pickaxe`, `compacted_iron_pickaxe`, `compacted_diamond_pickaxe` (rows
only, they can reuse `pickaxe`), `compacted_cobble_hammer` (needs its own head).
