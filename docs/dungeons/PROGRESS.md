# Dungeon overhaul: progress log

Branch `claude/dungeons`. Nothing of this is live. Newest entry first. The plan: `DESIGN.md`.

## How to run the generator (cloud)

```
export MC_CLIENT_JAR=<a 1.21.1 client assets jar>        # blockstates, models, textures
export DUNGEON_CAST=<compiled AetherionTutorial/tools/isle/cast.c>   # gcc -O2 -o cast cast.c -lm
cd AetherionDungeons/tools/dungeon
python3 views.py nbt <file.nbt> <out.png>                # any template, old ones too
```

Props: `python3 AetherionItems/tools/gen_world_props.py` (family `dungeon_props.py`, codes from 9000). Each run
rewrites 23 older textures byte-different but pixel-same: `git checkout -- AetherionItems/resourcepack/assets/
aetherion/textures/item/world/` before a commit, then add only the `dgn_*` files.

## 2026-12-16, step 0 and 1: analysis, kit, masterplan

- `ANALYSIS.md`: the 23 old Floor 1 rooms drawn and judged; the run as it is today.
- `DESIGN.md`: the masterplan (fiction, ladder, callings, run, rooms, monsters, bosses, loot, hub, code, order).
- Generator `AetherionDungeons/tools/dungeon/`: `core.py` (Room: carve, line, props, lamps, pads, marks, structure
  NBT, pool row), `kit.py` (volumes, set pieces, the Floor 1 theme), `views.py` (door views, cut-aways, plans; bars
  drawn as bars, props lit by their cell), `floor1.py` (first room: Cell Block D).
- Props: `AetherionItems/tools/dungeon_props.py`, 28 models (cmd 9000-9027): cage lamps (hanging, bracket), brazier,
  candles, bunks, table, bench, stool, bucket, straw, shackles, chains, hanging cage, rack, key board, winch,
  stocks, skeleton, bones, crates, casks, sacks, barricade, desk, notice, door, portcullis.
- `AetherionTutorial/tools/isle/cast.c` and `blocktex.py` are the main island branch's versions (depth picture for
  props), taken over unchanged so both branches merge without a conflict.
- Only built, never seen in a client: everything.
