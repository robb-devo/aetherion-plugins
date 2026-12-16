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

## Next

1. Step 2: gates and bridges as builds (Ranger's Gate, Let-Down Bridge + winch house, Ember Lift, Root Arch; Crown,
   Petal and Shrine bridges with `bridges.py`), the landing stage and return pad, `check.py` (boxes, pad arc, landing
   free, every place on a path, strand order by a walk flood with the gates as the only ways up, rivers end in pools,
   held water, loose blocks).
2. Step 3: forests in strand order with their scenes, each pushed with pictures: Landing + Elderwood Vale ->
   Frostpine -> Crown -> Sunscar -> Gloamwood -> Brinefall -> Blossom -> the Old Heart.
3. Step 4/4b: props 9400.., detail pass. Step 5: places and config. Step 6: export + graft rehearsal. Step 7: report,
   `OPUS.md`, `PROJECT_STATE.md`.
