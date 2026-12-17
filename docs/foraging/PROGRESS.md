# The Foraging Isle: progress log

How to resume: read `HANDOFF.md` (the brief), `DESIGN.md` (the masterplan), this file (what is done and next), then
`AetherionForaging/tools/isle/README.md` (how to build and look). Branch `claude/forage-isle`; push after every step.

## Done

- **2026-12-17 00:58 CET, step 0 + 1 + bare landform.** Studied Fable's main island generator and the dungeon kit;
  measured the old isle (`ANALYSIS.md`); masterplan with three layouts compared (`DESIGN.md`); generator files
  `plan.py` (every coordinate), `land.py` (terraces as profiles round the Heart, mountainsides kept clear of roads,
  pools and stages, wobbled borders, spine ridge, water), `fill.py` (rock per forest, cover, roads, falls, biomes),
  `isle.py` (driver), `views.py` (named shots), `planview.py` (2-D plan). Bare build: 96,400 columns, 24 falls,
  34 s. Status pictures `/mnt/project-files/foraging/status/00_*`, `01_*`.

- **2026-12-17 ~03:00 CET, step 2: the ways.** `ways.py` builds the landing stage and return pad, the four gates
  (Ranger's Gate, Let-Down Bridge, Ember Lift, Root Arch), five bridges, Brinefall's boardwalks and rails;
  `land.seal` makes the gates hold on foot; `check.py` (29 checks on the main island's `check.py`: boxes, blocks,
  pads, loose pieces, held water, rivers, roads, the walk per gate, trees, lamps, marks) all green. Bare build 30 s,
  check 15 s. Status pictures `/mnt/project-files/foraging/status/02_*`.

- **2026-12-17 ~02:40 CET, step 3: the places.** `sites.py` builds 17 places on levelled plots (table in
  `DESIGN.md` section 10) and the six NPC stages (all 12+ apart, 7 x 4 room); `isle.py --sites` = bare + places.
  New plan pieces: the horn path goes on round the crag to the headland's tip, the resin path on through the Sun
  Prow's arch, a short path to the Heart Draft (`draft2_path`), the Gloam Chimney's base on the cleft's floor,
  CAST and WAYSHRINE moved to the built stages. `check.py`: 33 checks (new `stages`), all green; rails on half steps
  are marked (`marks.rails`) so the road check knows them. Status pictures `/mnt/project-files/foraging/status/03_*`.

- **2026-12-17 ~05:00 CET, step 4: the forests and the Old Heart.** `gen.py` (own trees per wood, tested against
  the fell), `forests.py` (keep-out, floors, rocks, fallen trunks, great mushrooms, planting, head room, crowns
  settled and capped, gates held against crown climbing, bamboo, bushes, plants, fell lanes and counts), `heart.py`
  (the Old Heart, never fellable), `fell.py` (the plugin's fell, shared by generator and checks). 945 trees, every
  forest over 60 fellable trees near the road (table in `DESIGN.md` section 11). `check.py`: 48 checks (new `fell`;
  `ways` walks twice: on the ground and over the crowns), all green. Full build 75 s, check 40 s. Status pictures
  `/mnt/project-files/foraging/status/04_*`.

## Next

1. Props 9400.. (new keys from the sites: lumberboard, heartsapling, ritetable, stonebench, ventsign, logsledge,
   signalhorn, spyglass, dryingrack, firepit, bedroll, tappingbench, resinpots, rootseal, nets, shrinebell,
   offeringbowl, cot, staffstand), detail pass with the main island's `props.py`.
2. Config, export + graft rehearsal; polish; report, `OPUS.md`, `PROJECT_STATE.md`.

How to build and check (from `AetherionForaging/tools/isle/`, env as in README): `python3 isle.py <abs out>` (all),
`--bare` (ground, water, ways) or `--sites` (and the places), `python3 check.py <out>`,
`python3 views.py <out> set <shot ...>`.
