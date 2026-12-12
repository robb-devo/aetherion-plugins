# The Fishing Isle (Skywater), from code

A crater lake that hangs in the sky. You land in the harbour town on the south rim; the lake lies in the bowl in
front of you and falls through a hole in its middle (the Sky Eye) into a hanging pool under the isle. Design,
decisions and the waters table: `docs/fishing/DESIGN.md`. Pictures: `docs/fishing/shots/`.

Nothing here touches a server. The generator writes files; `export.py` stages the isle and `graft.py` puts it into
a world copy or, in a live round, the stopped server's world (deploy bundle `claude/fishisle-deploy`).

## Run

```
python isle.py   <out>          # the isle: <out>/dump (true blocks), <out>/view/dump (props as stand-in blocks),
                                # decor.json (WorldDecor props), isle.json (waters, gates, decks, shoals, marks)
python check.py  <out>          # the rules, on the true dump; exit code 1 when one fails
python views.py  <out>/view     # oben, anflug, iso, rundgang -> <out>/view/shots/*.png
python places.py <out>          # the plugin's config sections -> out/config/ (step 5)
```

`views.py` needs a 1.21.1 client jar (`MC_CLIENT_JAR`, or `client-1.21.1.jar` next to the repo) and the compiled ray
caster (`ISLE_CAST`, or `gcc -O2 -fopenmp -o cast cast.c -lm` in `AetherionTutorial/tools/isle`). Keep `<out>`
outside the repo; only `out/config/` is committed.

## Files

| File | What it is |
| --- | --- |
| `isle.py` | The generator. All numbers at its top: the frame, the lake, the waters table `WATERS` (id, level, temper, circles), islets, crag pads, building plots. |
| `fishkit.py` | The harbour's look: mixes (quay, whitewash, tarred boards, decks), roofs, our lamps, `prop()`, and the stand-in blocks the preview draws for props. |
| `check.py` | Paths (dry walk from the landing to every mark), waters, people (12 blocks apart, a lamp near), the landing's open sky, the lake's surface and the fall, no vanilla light or work block. |
| `views.py` | The four previews (camera and light are the Farming Isle's). |
| `places.py` | Writes the config sections from `isle.json` (step 5). |

It reuses the toolkits of the other isles and never copies them: `AetherionTutorial/tools/isle` (world, noise,
build, render, cast), `AetherionMining/tools/isle` (kit: halls, chimneys; decor: props, lamps, seats; light) and the
Farming Isle's `check.py` (walk) and `views.py` (shots).

## Rules the generator keeps (and `check.py` proves)

- Every place, person, gate, bell, islet and stage hangs on a way you can walk dry from the landing.
- Every light is one of our lamp props with a light block; a lantern a kit piece writes is converted, a chimney's
  campfire is removed. No vanilla work block stands as scenery. No minable rock, no crops.
- Talking people stand twelve blocks apart or more.
- The pad's corridor south of the landing stays empty; nothing rises over the landing.
- One still lake surface; flowing water only in the Sky Eye and the Skyfall. No rock below y 46.
- The landing did not move: -380 90 -816, looking north.

## Gates

A gate is a prop across a pier or a crag path plus a mark `gate_<water>` with the water's level. The lake is one
water body, so no wall closes a water: the reeds and the open lake lie within a cast of the open shore. The lock is
the plugin's rule (to be written, see DESIGN.md): **nothing bites in a water you have not opened**, and the gate
prop stands closed with a body until then.

## Into the world (round fishisle)

```
python export.py <out>                         # <out>/stage: chunk sections from y 32 up, decor.json, manifest
python graft_selftest.py <tmp>                 # the graft on a fake world: dry run, apply, rollback
python ../../../AetherionItems/tools/gen_minimap.py --fish <out>   # the compass sheet fish_top
```

The live round surveys the real box first (the Farming round's `survey.py`) and cuts where it says: the whole box
when no mainland lies in it. `places.py` writes the config sections; the round patches them into the live config.
Props without a model are listed when `isle.py` ends (`AetherionItems/tools/fish_props.py` draws them).
