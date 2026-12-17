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

## Next

1. Step 3: places and stages (`sites.py`): the landing scene, Sawyers' Clearing (Pell) and the log pond, Tamsin's
   yard, the Wayshrine with the rite table, the Frostpine Lodge (Hollis) and the Frost Horn look-out, the bamboo camp,
   the Resin Camp, the Sun Prow, the oasis, Juniper's Ledger House, the Root Door, the stilt house (the stilt path
   ends in the lake at 741, -286 until it stands), the Petal Shrine, the summit (Old Wren); NPC stages 7 x 4.
2. Then the forests in strand order (`forests.py`) with the Old Heart (`heart.py`), each pushed with pictures.
3. Props 9400.., detail pass; config; export + graft rehearsal; report, `OPUS.md`, `PROJECT_STATE.md`.

How to build and check (from `AetherionForaging/tools/isle/`, env as in README): `python3 isle.py <abs out> --bare`
(ground, water, ways), `python3 check.py <out>`, `python3 views.py <out> set <shot ...>`.
