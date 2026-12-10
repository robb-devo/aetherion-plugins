# StoryForge

What tells a story in the Exile and the Borderlands: the models and where they stand.

- `storyforge.py write` sculpts the props (sets `lamps`, `faded`, `court`, `keepsakes`, `patrol`, `road`) with the
  boss forge and writes models, atlases, `story_codes.json`, the catalog `story-props.json` and the
  `nautilus_shell` rows of `gui_icons.json`. `storyforge.py preview <dir>` renders a sheet per set.
- `place_exile.py`, `place_border.py`, `build_sites.py` are the scripts that placed everything from the survey of
  2026-12-10 and wrote `story-sites.json` and `exile-rift-ground.json`. They are kept as the record of how the
  spots were chosen; they read the surveyed worlds from a work folder (`/home/user/work/*.pkl`, made by `load.py`
  and `walk.py` from the region files of the never-merged branch `claude/exile-survey-data`), so to run them again
  point those paths at a fresh survey. `data/` holds their inputs: the scenes with their lines, the books as the map
  has them and their German, the lanterns and lights the survey found.
