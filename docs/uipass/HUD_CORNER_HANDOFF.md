# HUD corner: the status tile grows into the top-left corner

Small Fable run (effort medium). Robb, 2026-12-13: the status HUD (HP, weapon cooldown, coins, EXP ...) is clean but
sits in the corner as a plain box. It should blend into the corner like Diablo / Path of Exile frame their HUD into
the screen corners (theirs is at the bottom, ours stays top left): an ornamental frame that fills the corner
smoothly, in the Lullvane fantasy look (the UI pass's ink + brass). Only the look changes.

## Order (strict)

1. **Design + preview.** Draw the corner frame and look at it with the offline preview (below). Fix the look first.
2. **Build it in.** Generator, Java geometry, pack copy list.
3. **Check at several GUI scales and aspect ratios.**

Branch `claude/hud-corner` from `origin/main`. Open a PR, CI green, merge. **No deploy, no live round** (the live
round is Robb's call later; say in the PR what the round needs: Items jar + pack). Never commit keys or hosts.

## Where the tile lives

| Piece | File |
|---|---|
| The art: plate, crest, bar frames, icons, fills, palette, the text shader (`aetherion_hud` block of `rendertype_text.vsh`) | `AetherionItems/tools/gen_carrier.py` (`plate()` ~l.209, `crest()` ~l.277, layout constants ~l.84-100, codepoints ~l.104-130) |
| Painter + geometry in art pixels (mirrors the generator) | `AetherionItems/src/main/java/de/aetherion/items/hud/StatusPanel.java` (`CREST_X`, `BAR_X`, `HP_Y`, `CD_Y` ...), `HudPen.java` (pen, `PLATE`, `PLATE_W`, `Frame`), `PanelPalette.java` (colour codes: y = 2 px steps, palette index) |
| The carrier (invisible BLUE boss bar whose title is the whole HUD) | `HudCarrier.java`, Core `HudTop` (only the one top bar under it; the tile is not drawn by `HudTop`) |
| Things that hang under the tile and use its height | `HudSlots.notes(... HudSlots.PLATE_H[cds] + 4 ...)`, `HudSlots.PLATE_H`, `docs/UI_SYSTEM.md` (zones are law: Status top left, Feed under it **the same width**) |

How it is drawn: every glyph of the carrier title has a colour code; the shader moves it. Status frame = code 0..39
at `(76, 4*code, palette)`, y = `2*code`, x from the pen. The shader draws the HUD at `eff` screen px per art px
(`eff = clamp(floor(min(screenH/320, screenW/520)), 1, guiScale)`), **independent of the GUI scale**, in whole screen
pixels, anchored with `MARGIN = 3` and `SCREEN_INSET = 5` art px from the edge. The tile is 124 px wide
(`FRAME_W`), 46..83 px tall (`PLATE_H` by 0..3 cooldown rows). Art is 1:1 (one texel = one HUD pixel), palette from
the UI pass: ink body `#241a13`, brass `#d9a441` / `#f4d27a` / `#c79a3a`, outline `#0b0806` (see `HANDOFF.md`, step
"HUD (1)", run `a99088c07cb8`).

The corner frame is most likely **new decor glyphs** next to the plate (a filigree arc hugging the screen corner,
studs along the top and left edge, the plate's top-left corner dissolving into it), drawn by the same generator as
more codepoints + `HudPen` calls, or a bigger/other plate piece. Keep the rows' x/y where they are unless you must
move them, and then change generator and Java together. If you need a new code range or a shader branch, the shader
text is in `gen_carrier.py` and `hud_preview.py`'s `place` mirrors it line by line: change both.

## Pack: new files must be listed

`AetherionItems/tools/build_served_pack.py` builds the served pack from the **live zip** and swaps in only the paths
in `COPY`. Everything the generator writes under `assets/aetherion/textures/font/carrier` and
`assets/aetherion/font/carrier.json` is already covered (as are `rendertype_text.vsh/.json`). A **new font file or a
texture outside those folders is silently not shipped**: add it to `COPY` (and check `pack_check` output). Run
`python AetherionItems/tools/gen_carrier.py [preview_dir]` to regenerate; commit the generated `resourcepack` files.

## Limits and rules

- **Custom UI must not scale with the GUI scale.** The shader already does this; keep every new piece inside that
  system (glyphs of the carrier, no vanilla GUI sprites, no display entities). Check GUI scales 1-4 (and `auto`) at
  1920x1080, 2560x1440, 1280x720 and a narrow/ultrawide ratio: the frame must not touch the compass (top right) or the
  place plate, and must not collide with the Feed (notes) under the tile.
- No vanilla particles. No vanilla title/subtitle text anywhere. No chat output.
- Palette: the Journal's ink + brass only; no new hues. No flashing, no new motion unless trivial.
- Shader limits: only vertices at GUI y -1.5..100 are looked at; the tallest frame must fit (tile + 3 cooldown rows
  is 83 px). Mind the 2 px y steps of the colour code and the glyph phase (0/1 px).
- Sound rule: nothing synthesized (not relevant here, only no sounds).

## What must not change

- **The values and rows**: level, HP, stamina, EXP, DEF, coins, shards, the cooldown rows (`StatusPanel`), their
  order, their numbers, their fill logic. Rows never move while you play.
- Other HUD elements: the mission top right (goal bar + side cards), compass + minimap, place plate and weather chip,
  the Feed under the tile, focus under the crosshair, place card, caption, banner, scroll, boss bars.
- The public APIs (`HudTop`, `HudStage`, `HudNotes`, ...). Pure look change.

## Preview and checks

- Offline, no client: `mvn -pl AetherionItems test -Dtest=HudSceneSamplesTest -Dhud.scenes=/tmp/scenes.txt`, then
  `python AetherionItems/tools/hud_preview.py /tmp/scenes.txt /tmp/out <1.21.1 client jar> --crop [--screen 1920x1080]
  [--gui 3]` (writes the whole screen and the two corners at full size; scenes `isle_town`, `isle_station2` (3
  cooldown rows), `scroll_*`, `fish_*`). Needs the vanilla 1.21.1 client jar (Robb's `.minecraft`/Modrinth, or
  Mojang's launcher metadata). Use `--screen` and `--gui` to do step 3 offline.
- Real client: ui-probe (`ci/ui-probe`, commit message tag `[probe]`, then `fetch-out.sh <sha12+>`). Pages named
  `hud_*` are HUD scenes on a boss bar, so the status tile is shot in the real 1.21.1 client with the HUD shown. Add
  scenes for 1/2/3 cooldown rows if useful. What neither shows: say "only built" in the PR, Robb looks at it live.
- Tests that must stay green: `mvn -pl AetherionItems test` (incl. `HudSceneSamplesTest`, `GunHudTest`), plus `gen_carrier.py` run without a diff you
  did not intend.

## Report

In the PR: before/after pictures (preview), the GUI scales checked, files changed, what a live round needs (Items jar
+ served pack, no YAML), and anything only built. Keep it short.
