# Morningbell polish and pet bodies: what was done, what is open (2026-11-29)

Branch `claude/morningbell-polish`, merged into `main`. The full description is in
[PROJECT_STATE.md](PROJECT_STATE.md): "Polish round: farm, pets, one booster, free visits" under the tutorial
section, and "Pet bodies 2.0". This note is the short list for whoever continues.

Sources of the task: project files `audit/NEXT_TUTORIAL_POLISH_ROBB_2026-11-28.md` and
`audit/NEXT_POLISH_ROBB_2026-11-28_EVENING.md` (Robb's two lists).

## Robb's points and where they went

| Robb's point | State | Where |
| --- | --- | --- |
| First camera flight stutters | Done: waits in the mist for the ground, one eased curve timed by the clock, faster chunk sending on mmo-t | `isle/Scenes.java` |
| NPC positions | Done: every person settled on solid, free ground by the generator, build refused on a bad spot | `tools/isle/check_cast.py` |
| Hoe without a harvest | Done: Hob's field, ten ripe wheat, grows back | `isle/IsleRules.java`, `Director.hob` |
| Pets were ignored | Done: Wren's lesson (sphere, catch, send out, feed), island wildlife, AetherMobs on mmo-t | `Director.wren`, `isle/Wildlife.java`, Core `PetAccess` |
| Boss more of a test | Done: three thirds (parry, roll, both), mercy for misses | `isle/Boss.java` |
| No vanilla particles, mmo-r ground arrows | Done on the isle and in the pet plugin | Core `Vfx`, `GroundArrows`, Items `DisplayVfx` |
| Only one booster | Done | `isle/BoosterGift.java` |
| Stairs that end nowhere, no bridge | Done: steps reach the trail, footbridges, ring no longer on a cliff | `tools/isle/site_bell.py`, `paths.py`, `site_yard.py` |
| Generic buildings | Done for the plain ones: the wreck on the Flat, the windmill, the keeper's cot | `tools/isle/site_flat.py`, `site_farm.py`, `site_light.py` |
| Players run off at the start | Done: goal card, Tolly calls, arrows back, put back at 46 blocks | `Director.landed`, `strayedFromBell` |
| Island stays visitable, dodge did not work | Done: free visit with the own character; the dodge was creative mode | `IsleRules.plan`, `Director.visit` |
| Pop-ups must not grow with the GUI scale | Cards never did (world space). Titles shortened, one tip. Menus cannot be helped from the server. **Open**: about forty too-wide titles in other plugins | see PROJECT_STATE |
| Pet bodies impressive, all of them | Done: 75 species | `Aethermobs/tools/petforge` |
| Dragon roll farmed on islands (island thread) | Done | `ForagingDragonListener`, `FarmingDragonListener` |

## Open, in the order I would take it

1. More places if Robb names them (world only: change `tools/isle`, build, swap the region files, data pack and
   `isle.json` on mmo-t while it is stopped; keep the world's `aetherion-armor` data pack).
2. Titles network-wide: `title_audit.py`-style scan (literal titles wider than 427 GUI px at four times the scale,
   subtitles at two times). About forty hits; shorten them or move the long half into the subtitle.
3. Lobby `/tutorial`: still the replay with empty pockets (Pit `TutorialGate`). A free visit from the lobby would
   need a hub change.
4. Pets: a rarity look per species (nothing is modelled per rarity; the shiny atlas and the effects carry it), menu
   icons from the bodies instead of heads, German texts.
5. Helm does not list mmo-t; fights on the isle are private (others see a fighter swing at air).

## How to work on it

- Build: `mvn -o -q -DskipTests -pl AetherionTutorial -am package` (always with `-am`: the module needs the
  current Core in the same build).
- World: `python AetherionTutorial/tools/isle/isle.py <out> [--no-region] [--force]`.
- Pets: `python build.py preview <dir> [ids]`, `python posecheck.py out.png`, `python build.py write` in
  `Aethermobs/tools/petforge`; then the pack with `AetherionItems/tools/build_served_pack.py`.
- Staging and test scripts are private (`aetherion-ops/tut-stage`): the chain lobby → isle → main world for bots,
  a real headless client for pictures.

## Found on the way

- Drops carry a lore line with their value, so code that treats "has item meta" as "special item" skips plain
  drops. `Director.plain` treats lore-only items as plain.
- A world-space card is drawn at a wrong place for a moment when its player is teleported.
- In a quiet world `/pet parade` and `/pet spawn` pets vanish at once (only scripted pets stay).
- A chest menu, a title and a tooltip are the client's GUI: design them for the 427 x 240 screen of "Auto".
