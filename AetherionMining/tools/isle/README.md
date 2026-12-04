# New Mining Isle: generator

The new Mining Isle is a rock pillar with one shaft, made from code like Morningbell. It replaces the purchased
Mining Eldervale schematic in place (main world of mmo-r, same footprint, same landing spot of the Origin pad).

State 2026-12-04: the isle is **built out in the generator** (town, stations, halls, floor). Nothing is on a
server; the plugin's places and the swap come next. Concept and decisions: the doc "Neue Mining-Insel: Konzept",
https://claude.ai/artifact/GVjuyhwXNawn1VspsFAqRs (not yet in `docs/PROJECT_STATE.md`; that entry comes with the
swap).

    python pillar.py <out>      # <out>/dump (blocks + palette + marks) and <out>/isle.json (named spots)
    python check.py <out>       # walks the dump: every place and person must hang on a path (exit 1 if not)
    python light.py <out>/dump  # sky and block light as the game computes them, for the pictures
    python views.py <out>       # <out>/shots: aussen, schnitt, oben, rundgang

| File | What it makes |
| --- | --- |
| `pillar.py` | the rock, the pit and the shaft, the halls, the Haul Road, the water, the floors |
| `kit.py` | the town's materials and pieces (masonry storey, timber storey, slate roof, lamps, cases, heaps) |
| `town.py` | the rim: landing and gate, winding house and Headframe, five houses on the ring street, cottages, yard, trees |
| `works.py` | below: lift stops with their bells, station huts, timber sets, Kip's ore line, the gantry on the floor |
| `check.py` | the path check |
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
| 300 | Floor: Last Lamp, Kalle's Chain Shaft (pit in the middle), pool of the waterfall |

Rules the shape follows:

- The outer wall is straight. Sky light only falls straight down in the game, so a pillar that tapers downwards
  is black from outside.
- The depth needs the main world's floor at y -256 (today -64): a datapack overriding the overworld dimension
  type, in the same round as the swap, with a backup.
- One way down on foot (Haul Road, half a block per block, level on every ring), one lift. Every hall hangs on a
  ring by a doorway.
- The houses are our own designs, drawn in code from one kit; nothing is pasted from a download.
- Lamps are the network's lamp props (`decor.py` of the Morningbell toolkit keeps the list and sets their light
  blocks). `light[level=..]` blocks also stand where a hall's pit lamps and the crystal veins give light.
- From Robb's test of 2026-12-04: no vanilla work blocks as scenery (no anvils, furnaces, barrels, chests), every
  talking person has a free stage and twelve blocks to the next, every place hangs on a path (`check.py`).
- People and scenes are marks in `isle.json` (otto, brann, pip, ilse, hanne, nan, old_wick, banksman, kip, bors,
  jory, edda, kalle, marta, the bells `s1_bell`..`s4_bell`, the lift stops, Kip's line): the plugin's places move
  to them in the systems round.
