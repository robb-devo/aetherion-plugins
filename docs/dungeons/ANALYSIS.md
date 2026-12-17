# What the dungeons are today, and why they are rebuilt

State 2026-12-16. Step 0 of the overhaul (`FABLE_PROMPT.md`): look before building. Facts about the code are in
`TODAY.md`; this file is the verdict.

## The 23 rooms of Floor 1

All 23 templates of `AetherionDungeons/src/main/resources/structures/floor1/` were drawn with the new pictures tool
(`python AetherionDungeons/tools/dungeon/views.py nbt <file.nbt> <out.png>`: two cut-away views and the view from the
north door, with the game's block light).

| What every one of them shares | Why it reads as "made by a script" |
|---|---|
| a box: four straight walls, a flat ceiling at one height | no room has a section: no vault, no gallery, no pit, no split level |
| a checker or stripe floor, mirrored on both axes | the eye sees the pattern, not the place |
| one object in the middle, four copies of something in the corners | symmetry instead of composition; no room tells what happened in it |
| furniture from blocks (stairs as benches, trapdoor tables, barrels, cauldrons, wool beds) | Robb's rule: furniture is props |
| light from vanilla lanterns, candles, sea lanterns | Robb's rule: lamps are props with a light block |
| from the door: a long floor, a far wall | nothing to read at the door: no cover, no height, no way |

What is worth keeping are the **ideas behind the titles**: the Panopticon, the Drowned Cistern, the Execution Yard,
the Collapsed Wing, the Chain Forge, the Mess Hall, the Ossuary, the Cell Block. They come back as rooms built for
their idea (`DESIGN.md` 5.3). Sculk rooms (the Listening Hall) go: sculk acts, and it is not this prison's story.

## The run as a player meets it today

| Moment | Today | Verdict |
|---|---|---|
| Hub | a small floating isle | does not belong to the new main island; goes |
| Floors 2 and 3 | downloaded maps, one arena each | not ours; replaced by room floors |
| Monsters | vanilla zombies, skeletons, husks, endermen with HP in the name tag | no identity; Floor 2's trash is stronger than Floor 3's |
| Bosses | a husk (Sentinel), a snow golem (Frostbound), Aetherion borrowed from the Exile | only Aetherion follows the gear damage rule |
| Gear | three stacked multipliers, 100 gear levels, a vestige to attune, relics to identify | nobody can say what a piece is worth; no calling has an ability to press |
| Loot | a chat line and vanilla particles | against the UI rules |
| Map | a vanilla map in slot 9 | replaced by the run map strip and the calling sigil |
| Code | `InstanceManager` with three generations of builders in one class | a clean run engine instead |

## References (`RESEARCH.md`)

What the good dungeon crawlers share and the Deep takes: rooms with one clear idea each and a readable fight;
a role per player that changes what they do, not only their numbers; a run that grades you and pays by the grade;
secrets that reward looking; a boss whose arena is part of the fight; gear that is a chase of its own and worth
something outside. What it leaves: puzzle rooms that stall a party, random stat ranges, loot explosions.
