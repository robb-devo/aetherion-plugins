# New Mining Isle: generator

The new Mining Isle is a rock pillar with one shaft, made from code like Morningbell. It replaces the purchased
Mining Eldervale schematic in place (main world of mmo-r, same footprint, same landing spot of the Origin pad).

State 2026-12-04: **raw shape only** (rock, paths, placeholders). Nothing is on a server. Concept and decisions:
the doc "Neue Mining-Insel: Konzept", https://claude.ai/artifact/GVjuyhwXNawn1VspsFAqRs (not yet in
`docs/PROJECT_STATE.md`; that entry comes with the swap).

    python pillar.py <out>      # <out>/dump (blocks + palette + marks) and <out>/isle.json (named spots)
    python light.py <out>/dump  # sky and block light as the game computes them, for the pictures
    python views.py <out>       # <out>/shots: aussen, schnitt, oben, rundgang

`views.py` needs `MC_CLIENT_JAR` (a 1.21.1 client jar, or a zip with `assets/minecraft`) and the compiled ray
caster of the Morningbell toolkit (`AetherionTutorial/tools/isle/cast.c`; `ISLE_CAST` points at the binary).

Shape, top to bottom (depth in blocks below the rim; the rim's ground block is y 89, players stand on y 90):

| Depth | What |
| --- | --- |
| 0 | Rim town: Landing, gate, headframe pier on the landing's axis, ring street around the pit, five plots |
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
- Houses are not generated. Plots mark where library builds go; lamps, rails, carts and crystals become our own
  prop models. `light[level=..]` blocks stand in for the light those props carry.
