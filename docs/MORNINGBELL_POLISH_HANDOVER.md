# Morningbell polish: where it stands (handover, 2026-11-29)

Branch `claude/morningbell-polish` (base: main `e37ad31a`). Nothing of this is live. Robb moved the priority to
the pet bodies on 2026-11-29; the tutorial polish below is parked half-way and is meant to be finished later.

Sources of the task: project files `audit/NEXT_TUTORIAL_POLISH_ROBB_2026-11-28.md` and
`audit/NEXT_POLISH_ROBB_2026-11-28_EVENING.md` (Robb's two lists).

## Written and compiling, not yet tested on a server

Build: `mvn -o -q -DskipTests -pl AetherionTutorial -am package` (always with `-am`: the module needs the new Core).

| Robb's point | What was done | Where |
| --- | --- | --- |
| First flight stutters | Film waits inside the mist until the ground about its start is on the client, then flies one curve at an even, eased pace timed by the clock; cues by clock | `isle/Scenes.java` |
| Only custom effects, mmo-r ground arrows | `Vfx.only(player, …)` (effects for one viewer), `Vfx.mark` (a named ground warning that follows its owner), `GroundArrows` (the harbour chevrons as a Core class); Guide and Boss draw with them, vanilla particles are only the fallback without a renderer | Core `api/Vfx.java`, `api/GroundArrows.java`, Items `hud/DisplayVfx.java`, `isle/Guide.java`, `isle/Boss.java` |
| One booster of all | Page shows all twelve, says what each does and which carried gear takes it; one click, one booster. Kinds that fit nothing carried yet cannot be picked | `isle/BoosterGift.java`, `Director.boosterPicked` |
| Hoe without a harvest | New steps `TALK_HOB → HARVEST (10 ripe wheat) → TRADE_HOB` (Hob hands a Pet Treat) | `isle/Step.java`, `isle/Cast.java`, `Director.hob`, `Director.onHarvested` |
| Pets are not taught | New steps `TALK_WREN → CRAFT_SPHERE → CATCH_PET → EQUIP_PET → FEED_PET`; the lesson's rabbit is a scripted wild pet reserved for that player, guaranteed catch | `Director.wren`, `watchCatch`, `caught`, `petOut`, `fed`; AetherMobs `PetAccessImpl.spawnWild` |
| Boss more of a test | Three thirds: only jabs (way in = parry), only slams (way in = roll through), both. Health stops at the end of each third; misses give more time and, after four, an opening anyway | `isle/Boss.java` |
| Players run off at the start | A card with the one goal, Tolly calls from 13 blocks, arrows lead back, at 46 blocks the player is put back on the Landing | `Director.landed`, `strayedFromBell` |
| Island stays visitable | "Free visit": a session without a lesson for somebody with their own character (`Session.free`): people talk, Hilde offers the golem and Old Clanger again, Wim or `/tutorial leave` takes them back | `Director.visit`, `visitorTalk`, `leave` |

Lark's `pocket_zoo` on the mainland is deliberately not filed as done at graduation: it is off the spine once the
isle is finished and stays an optional first mainland catch with its reward.

## Still to write (the plugin compiles without these, but the features above need them)

1. `isle/IsleRules.java`
   - `admit`: lesson when the store says in progress or graduating; otherwise `isle.director().visit(player)` when
     `plugin.hasCharacter(id)` (config `isle.visits`, default true); otherwise as today.
   - `PlayerSpawnLocationEvent`: a fresh newcomer spawns at `isle.scenes().flightStart()`, a free visitor at the
     pier (`pier_head`). This also fixes "quit during the ferry film, next visit starts in the air".
   - Wheat: allow breaking ripe wheat near mark `wheat_field` with a hoe in hand when `director.mayHarvest`,
     call `director.onHarvested(player, 1)` per plant; next tick replant age 0, ripe again after about 15 s
     (mmo-t has no AetherionFarming; Items pays the drop).
   - Commands: free visitors may type anything; add `pets` to the newcomers' list. Drop message for visitors.
   - A line for staff who switch to creative on the isle: the combat kit is off there (Robb's "I cannot dodge").
2. `isle/Isle.java`: softdepend AetherMobs, `AetherServices.pets().quietWorld(world)`, a small tender that keeps a
   few scripted wild pets on marks (rabbits on the Downs, squirrels at Burr's, frogs at the stream, fox, owl), and
   an exemption in Items `world/WorldRulesListener` (it switches the daylight cycle back on every minute).
3. `TutorialCommand` / `main/MainArrival`: `/tutorial` on the mainland = free visit (`plugin.toIsle`),
   `/tutorial replay` = the old visit with empty pockets. `MainArrival` should count only failed hops before it
   gives up sending a newcomer back.
4. `resources/plugin.yml`, `config.yml`: new keys (`isle.visits`, `isle.flight-ticks`, `isle.flight-preload-chunks`,
   `isle.flight-preload-ticks`), softdepend.
5. World generator `AetherionTutorial/tools/isle` (run: `python isle.py <out> [--no-region]`):
   - Bell Steps end four blocks above the plateau at x -28/-27 (`site_bell.prepare` overwrites the path heights),
     and `bell_down` crosses the stream at x -19..-16, z -54/-55 without a bridge. Wanted: steps down to the
     plateau, a footbridge, and a check that no trail point drops more than one block or lies in water.
   - `check_cast.py` reports 19 bad cast spots (inside a stall, half a block up, no ground). Wire it into
     `isle.py` so a bad build is refused.
   - New marks: `wheat_field` (the wheat field at x -15..-3, z 50..60, gate at -11/-10, 50), `pet_bench`
     (a workbench by the fold), `pet_meadow` (open grass about eight blocks from Wren). Move `farmer` to that
     field's gate and `shepherd` to the fold gate (-17, 45). `layout.TRAIL` needs the detour village → west lane →
     field → fold and back before `to_yard`.
   - Building quality pass (Robb: some buildings look generic).
6. GUI scale: cards are world-space (they depend on field of view, not on GUI scale); titles do scale. Not yet
   reproduced in a client. Subtitles in this branch are kept short for that reason.
7. AetherMobs clean-up: sphere model in the hand, "/pets" hint to the Journal, vanilla particles in `PetEntity`,
   the dragon roll on player-placed blocks in the Foraging and Farming dragon listeners.
8. mmo-t needs the AetherMobs jar and a higher chunk send rate in `paper-global.yml`.
9. Play it through on the staging isle, then one network round (Core, Items, Quests, AetherMobs, Tutorial, pack,
   new world and isle.json), coordinated with whoever works on mmo-i and the hub.

## Found on the way

- Robb could not dodge on 2026-11-28 because he had typed `/gamemode creative`; the combat kit is off in creative
  by design.
- Drops carry a lore line with their value, so the old `count`/`take` in the Director (which skipped anything with
  item meta) never took Burr's logs. `Director.plain` now treats lore-only items as plain.

## Pet bodies (Robb's first priority since 2026-11-29): where they stand

Tool: `Aethermobs/tools/petforge` (`python build.py preview <dir> [ids]` for contact sheets, `python build.py write`
to export models, textures, codes and `pet-bodies.json`). Templates for every body plan are in `kit.py` and `kit2.py`.

- Live in the pack sources and the catalog (exported, seen in a client): the first 8 species (`species_isle.py`).
- Modelled and checked in the preview renderer, NOT yet exported: 17 four-legged (`species_quads.py`), 17 walkers,
  crawlers and mushroom folk (`species_ground.py`), 14 flyers, spirits and floaters (`species_air.py`).
- Written, preview not yet looked at: 9 swimmers (`species_water.py`).
- Not written: the 10 dragons (`species_dragons.py`; templates `drake` and `wyrm` exist in `kit2.py`, untested).
  Ids: ice, fire, nature, forest, mining, poison, dungeon dragon (DRAGON); lightning, water dragon, aetherion (WYRM).
- Then: `python build.py write`, build the pack and AetherMobs, look at every species in a client (walk, fly, swim,
  blink, shiny), fix what the gaits show, rarity extras.
