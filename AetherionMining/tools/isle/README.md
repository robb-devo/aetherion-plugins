# New Mining Isle: generator

The new Mining Isle is a rock pillar with one shaft, made from code like Morningbell. It replaces the purchased
Mining Eldervale schematic in place (main world of mmo-r, same footprint, same landing spot of the Origin pad).

State 2026-12-04: **live on mmo-r since 22:17 CET** (round `isleswap`, PR #304; `docs/PROJECT_STATE.md`, section
"The new Mining Isle"). The polish after Robb's first walk (2026-12-05: Headframe, rough pit walls, the Haul Road
built all the way down, every lantern a prop, Kalle's real shaft, Hale at the lift) is **live since 2026-12-05
01:59 CET** (round `islepolish`, PR #309). The plugin's places come from the isle's marks; the jar's default config describes this isle.
Concept and decisions: the doc "Neue Mining-Insel: Konzept", https://claude.ai/artifact/GVjuyhwXNawn1VspsFAqRs.

    python pillar.py <out>      # <out>/dump (blocks + palette + marks) and <out>/isle.json (named spots, ore, places)
    python check.py <out>       # walks the dump: every place and person must hang on a path (exit 1 if not)
    python places.py <out>      # <out>/config: the config sections of the Mining plugin, written from the isle
    python apply_config.py ...  # puts those sections into a config.yml / lullveins.yml (the jar's, later the live ones)
    python export.py <out>      # <out>/stage: the isle as chunks down to y -256, its props, a manifest
    python swap_selftest.py <out>   # rehearses swap.py on a made-up world: apply, read back, roll back
    python light.py <out>/dump  # sky and block light as the game computes them, for the pictures
    python views.py <out>       # <out>/shots: aussen, schnitt, oben, rundgang

| File | What it makes |
| --- | --- |
| `pillar.py` | the rock, the pit and the shaft, the halls, the Haul Road, the water, the floors |
| `kit.py` | the town's materials and pieces (masonry storey, timber storey, slate roof, lamps, cases, heaps) |
| `town.py` | the rim: landing and gate, winding house and Headframe, five houses on the ring street, three cottages (Miners' Row), five working yards (timber yard, two cribs, spoil tip, drill shed), Ilse's square, benches you can sit on, trees |
| `works.py` | below: lift stops with their bells, station huts, timber sets, the bench adits, Kip's Siding, the pad of Kalle's shaft on the floor, the tunnelling crew's heading at Station 1 with its closed pocket of ore (`crew_heading`) |
| `ores.py` | the ore: veins in the reachable rock faces, better the deeper (and the guard against scenery the plugin would pay for) |
| `check.py` | the path check |
| `places.py`, `apply_config.py` | the plugin's places: every spot of the config comes from a mark of the isle |
| `export.py` | the stage: region files with only the isle's chunks, `decor.json`, `manifest.json` |
| `swap.py`, `survey.py` | for the server host (standard library only): put the stage into the live world with a backup and a rollback; look at the server first without changing anything |
| `datapack/lullvane-deep-world` | the data pack that lowers the overworld's floor to y -256 |
| `light.py`, `views.py` | the preview pictures in the game's light |

`pillar.py` puts a post and a lantern into the dump wherever a lamp prop stands, because the preview cannot draw
item displays; `--export` leaves them out. `views.py` needs `MC_CLIENT_JAR` (a 1.21.1 client jar, or a zip with
`assets/minecraft`) and the compiled ray caster of the Morningbell toolkit (`AetherionTutorial/tools/isle/cast.c`;
`ISLE_CAST` points at the binary).

Shape, top to bottom (depth in blocks below the rim; the rim's ground block is y 89, players stand on y 90):

| Depth | What |
| --- | --- |
| 0 | Rim town: Landing, gate, winding house and Headframe on the landing's axis, the ring street round the pit with Otto, the Forge, the Assay Office, the Hearth and the ore yard, cottages between them |
| 0 to 35 | The Terraces: open pit in four steps, the Haul Road runs down its west side |
| 35, 80, 125 | Stations 1 to 3: a ring ledge each, a lift stage on the north side, the halls open off the ring |
| 170 | The Undercroft: a plaza across the whole shaft. The lift goes on through a hole in it |
| 170 to 300 | The Throat and the raw cavern: dark, only the lift and the waterfall pass through |
| 300 | Floor: Last Lamp, Kalle's Chain Shaft (a solid pad; the plugin draws the headframe and the cage), pool of the waterfall |

Rules the shape follows:

- The outer wall is straight. Sky light only falls straight down in the game, so a pillar that tapers downwards
  is black from outside.
- The depth needs the main world's floor at y -256 (today -64): a datapack overriding the overworld dimension
  type, in the same round as the swap, with a backup.
- One way down on foot (Haul Road, half a block per block, level on every ring), one lift. Every hall hangs on a
  ring by a doorway. The road winds round the shaft more than twice, so it runs under itself: `haul_road` builds
  every lap (until 2026-12-05 it built the first only and the road ended in the rock at depth 104), hangs a lamp
  under the gallery roof every ten blocks, and sets a mark `road_NNN` every five blocks of depth, which `check.py`
  walks to.
- The pit is not turned on a lathe: each step has its own outline, crest and toe, rockfall scars with rubble at
  their foot, a soil band under the rim, three old adits. The rib of the lift is raw rock in relief below a
  masonry head (`town.pier_head`); only the lane behind the cage is flat, for the buntons that hold the guides.
- The Headframe (`town.tower`): four legs square over the cage, three bays of girts and raking braces, two
  backstays towards the winding house, the sheave (prop `sheave_wheel`) under a copper hood, the hoist rope (prop
  `hoist_rope`) at 45 degrees into a dormer on the winding house's ridge.
- The houses are our own designs, drawn in code from one kit; nothing is pasted from a download.
- Lamps are model props (`decor.py` of the Morningbell toolkit keeps the list and sets their light blocks): the
  town has Morningbell's street lamps and house lanterns, the mine its own pit lamps (a miner's lamp on a raw
  timber prop or on a spike in the rock), and each lift station its bronze bell
  (`AetherionItems/tools/gen_world_props.py`). They stand on the same spots with the same light blocks, so a change
  of props is `decor.json` alone (`swap.py --decor-only`) plus the pack. `light[level=..]` blocks also stand where a hall's pit lamps and the crystal veins give light.
- No vanilla lantern anywhere (Robb 2026-12-05: "alles soll custom props haben"): the pieces write a lantern block
  where a lamp belongs, and `pillar.own_lamps` turns every one into a prop at the end (`pit_lamp_hang`,
  `pit_lamp_stand`, the blue `pit_lamp_stand_soul`) with a light block in its cell. The cages' lamps in the plugin
  are the same model.
- From Robb's test of 2026-12-04: no vanilla work blocks as scenery (no anvils, furnaces, barrels, chests), every
  talking person has a free stage and twelve blocks to the next, every place hangs on a path (`check.py`).
- People and scenes are marks in `isle.json` (otto, brann, pip, ilse, hanne, nan, old_wick, banksman, kip, bors,
  jory, edda, kalle, marta, the bells `s1_bell`..`s4_bell`, the lift stops, Kip's line): the plugin's places move
  to them in the systems round.

## The systems on the new isle

- **Ore.** Every ore, dense mineral block and plain stone / deepslate block in the main world is minable and grows
  back (`MiningBlocks.TYPES`), and a broken block never opens the rock behind it. So `ores.py` puts ore only into
  faces a player can reach from a path, and the scenery uses none of those blocks (`pillar.py` stops with
  "MINABLE DECORATION" if it does; only Old Wick's lesson face is exempt).
- **Places.** `places.py` writes `mine-isle`, the footprint, the districts, the cast, the props, Kip's line, the
  lost lamps, the ambience and `mine-lift` from the marks, and `shaft-isle` for Lullveins. The district ids the
  code names (`landing`, `great_works`, `rootdeep`, `emberseam`) are kept. No two people stand closer than twelve
  blocks. The purchased schematic's paste command is gone (it would paste the old isle into the new one).
- **Lift.** `MineLift` (plugin): step onto a stage, pick a stop, ride in a cage of display entities. A stop opens
  for a player once they rang that station's bell on foot; the floor opens with the Undercroft's bell. Falling on
  the isle never kills. Hale, the banksman (`MineCrew`, mark `hale` beside the gate at the top), says so.
- **Kalle's shaft.** `works.kalle_shaft` digs a real shaft under the pad on the floor (three by three, 38 blocks:
  lined, then rock, then a geode; lamps in niches). The pad stays whole. `LullShaft` probes for the shaft and, where
  it finds one, rides the player down it in a cage of their own before the dark takes them to the Lullveins.

## The swap round (done once, 2026-12-04; the same steps put a changed isle in again)

What cannot be seen from the repository and has to be read on the server first: `python3 survey.py --server
<server folder> --stage <stage>` lists the worlds, the isle's region files, the saved entities in the old isle's
chunks and every plugin file line that names a spot inside the isle's box (Quests `npcs.yml` and
`forge-site.yml`, placed cast roles in `mine-cast.yml`, the live `shaft:` of `lullveins.yml`, regions).

1. **Rehearse the deeper floor on a copy of mmo-r.** The data pack changes every normal overworld on the server
   (main world, Lullveins, Veins, islands), not only the isle. Start the copy with the pack and all plugins, walk
   the worlds, read the log. Then run `swap.py --apply` on the copy and walk the isle. Nothing below goes ahead
   before this was clean.
2. Merge the branch, build the Mining jar from the clean clone of `main`.
3. Stop mmo-r. `swap.py` dry run, then `--apply` with `--datapack` (it backs up every file it touches). Run it as
   the server's own user and compare owner and mode of the region files before and after: a root-owned file is one
   the server cannot save.
4. Patch the live YAMLs, never overwrite them: `apply_config.py` on the live `config.yml` (`--remove eldervale`)
   and `lullveins.yml`; move the spots the survey listed (the forge site goes to the mark `forge_hammer`).
5. One jar per plugin, start mmo-r, read the log, walk: pad from the Origin, Old Wick, lift and bells, Kip's
   Siding, each hall's ore, Kalle's shaft on the floor.
6. Back out: stop, `swap.py --rollback`, the old jar, the YAML copies.

A copy of a backend must have Core's `network.shared-dir` and Dungeons' `remote-transfer.shared-dir` set to its own
folder, or it writes into the live shared data. A re-swap of a changed isle replaces the same 400 chunks: whatever
players changed inside the box since is gone, and the regrow timers start anew.

