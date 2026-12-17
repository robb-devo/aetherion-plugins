# The island's scenes (round `islelife`, helper "scenes", 2026-12-17)

The moving half of the island's life (PLAN.md sections 4 and 6; event numbers below are PLAN.md's). Three parts,
one clock (the world's full time: its day number and the time of day):

- **AetherionCore `de.aetherion.core.world.scene`** plays a world's `scenes.json` (the world folder, next to
  `decor.json`): rigs of item displays that move by keyframes, street lamps by the hour, blocks and bells by the hour,
  smoke from our own sprites. It implements and registers `core.api.SceneAccess` (seats for riders, lamps for the
  lamplighters).
- **`AetherionHub/tools/mainisle/scenes.py`** writes `scenes.json` and `config/scenes-roles.json` from the built
  island (the places, the paths, the timetable; the people's posts for every scene role).
- **`AetherionItems/tools/scene_props.py`** holds the models (codes 9500..9599 on `minecraft:turtle_scute`, built by
  `gen_world_props.py` with the other world props).

PLAN.md 6 names an `items.scene` package in AetherionItems and a `LampAccess` API in its first two bullets; the brief
and the links below them put the engine in Core and the lamps into `SceneAccess`. That is what is built.

Times are ticks of the day: 0 = 06:00, 6000 noon, 12000 18:00, 18000 midnight. A scene of several days counts its own
cycle (days × 24000, tick 0 = 06:00 of its first day, days counted from the world's day 0).

## 0. After the lead's integration (build 7, 2026-12-17)

The table below is the helper's (numbers from the live island). On the integrated island (`build/life2-full7`):
7 scenes, 40 displays at most, 396 lamps by the hour (395 street lamps and the lighthouse's), 13 roles, 0 warnings.

- **Lamps (row 4):** 395 street lamps (106 new road lamps along the long roads). The lamplighters' rounds are timed:
  they start at 11800 (before dusk) and 22200 (before first light) and end at most 2300 ticks later (`ROUND_ON`,
  `ROUND_OFF`, `ROUND_SPAN` in scenes.py): rounds of the capital 7 lamps, of the harbour 10; a lamp a round cannot
  reach in time lights by itself like the town's others. 107 lamps under rock or a deep roof stay lit.
- **Gullrest (row 3):** one fisher a boat (Gullrest has a cottage for each of its folk and no more): he rows out and
  back and takes the catch to the smokehouse. The two rowers of the plan are not in.
- **Slip (row 2):** in. harbour.py leaves out the crane's old chain and the hull on the stocks (section 8 done).
- **Lighthouse:** the keeper climbs a ladder from its foot to the lantern (no more standing in the wall).
- **Section 7 step 1 and section 8 are done:** places.py calls `scenes.build`, export.py, delta.py and graft.py carry
  `scenes.json` into the island world's folder (graft keeps the old one for rollback), life.py reads the roles.

## 1. What is built

Numbers from `scenes.py` on `build/polish-int1` (the live island). The slip's row comes from a picture-only copy of
that build with the hull on the stocks and the crane's old chain taken out (see section 8).

| # | scene id | what happens | displays | roles (npc) |
|---|---|---|---|---|
| 4 | (lamps) | 290 street lamps are out by day (unlit model, no light block) and lit at night. Two lamplighters' rounds of 16 lamps each (capital from the market cross, harbour from the lamp square) start at 12100; a lamp no lamplighter came to lights itself 240 ticks after his turn. The town's other 54 lamps light between 12300 and 12800 and go out between 23000 and 23500. The 204 lamps of the roads and villages light in a wave from the town gates (12400 + 4 ticks a block, at most +1800) and go out from the far end inwards (23700 minus half that). 107 lamps under rock or a deep roof stay lit (the mine, the crypt, arcades: no open sky within 3 blocks). | 0 | lamplighter_capital (town_lamplighter, new), lamplighter_harbour (lamp_lighter): 32 posts each (`lamp`, `lamp_on`) |
| 1 | `cog` | The trade cog: in sight at the bay mouth 700, down the lane between the caravel and the carrack, a left turn onto the crane's berth, made fast 2576 (the harbour bell rings as she passes the pier heads, 1976, and when she is moored). Sail furled; the crane's hook hoists 7 crates out of her hold onto the quay, 2880..6240 (a pendulum: rope 17.6..22.9 blocks, swing 26.8°). The stack on the quay grows, then shrinks as the porter carries the crates into warehouse #63. Casts off 8000, warps round, sails out under her sail; out of sight 10425. Her lighter lies at the berth while she is away. | 17 | crane_hand (crane_hand), dock_hand (dockhand), quay_porter (quay_porter, new; 14 posts), harbourmaster (harbourmaster), lines (egon) |
| 3 | `gullrest_boats` | Two rowing boats leave their moorings at 200 and 320, row out (oars in strokes) to their grounds, lie at a buoy and rock while the crews haul, row back; both moored again by 10970. Smoke from the smokehouse (#81) chimney 11170..16500. | 8 | fisher_rower, fisher_net for each boat (gullrest_fisher_1..4, new): seats 0..3 (`ride`), then the catch to the smokehouse |
| 2 | `slip` | Six days: keel (day 1), frames (night 1, 18000), planked (42000), decked with her mast (66000), painted (90000); day 6 at 07:00 (121000) she slides sideways down the ways, heels, floats, warps off, turns and sails out under her lug sail; a new keel at 138000. Only where the slip is clear (section 8). A moored boat in her way is shown 14 blocks east while the scene runs. | 4 | shipwright (rivet), apprentice (shipwright_apprentice, new) |
| 11 | `seawatch_light` | The lantern is a lamp by the hour (12300..23300, its own unlit model); while it burns a see-through beam (drawn full bright, never a vanilla beacon) turns once in 200 ticks. | 1 | keeper (lighthouse_keeper): light_up, put_out (`lamp`, `lamp_on`) |
| 12 | `summit_bell` | The summit bell rings three strokes at noon (6000, 6060, 6120): the block bell swings, and a bell sound at volume 14 (heard about 224 blocks away). | 0 | none |
| 5 | `stall_covers` | A cloth cover over each of the 8 market stalls from 13000 to 23400. No shutters (section 9). | 8 | none (the stall keepers are the life plan's) |
| 15 | `glade_fire` | Moss's fire at a free spot of his glade: cold by day, lit at 12000 (a light block, level 13), embers from 17000 (level 7), cold at 23500; smoke 12000..17500. No campfire block. | 2 | fire (hermit): light_fire, play_tune |

At most 36 displays at once on the live island (40 with the slip), 291 lamp entries (290 street lamps and the
lighthouse's), 13 roles (15 with the slip). Not built: 8 (the Clucksworth field), 13 (the carter), 10 (the mine's
carts and cage); see section 9.

## 2. How the engine works

- **Pure function of the clock.** Every state (a rig's pose, a part's model, a lamp, a block, a bell's stroke) is
  computed from the world's full time, never accumulated or saved: a scene that becomes watched shows its right state
  at once, a restart changes nothing.
- **Watched rigs only.** A rig's displays exist while a player is within the scene's range of the rig (144 blocks by
  default, per scene in the json) and the rig's chunk is loaded. They are spawned not persistent, tagged `ae_scene`
  and swept when Core starts. Out of range, the displays are removed and the rig costs nothing.
- **Motion.** Every part of a rig stands at the rig's origin and turns with it; its model is placed by its own
  transformation (translation, left rotation, scale; the item display's half turn is undone by the engine). A pose is
  one teleport per part, all sent in the same tick, smoothed by the client over `period` ticks (3). Animated parts
  (oars, the hook's rope) step through frames by transformation interpolation. A part's `looks` swap its model by the
  hour (0 hides it): a sail furled and set, a crate that appears on the stack and goes, the fire and its embers. A rig
  that stands still sends nothing.
- **Lamps.** Every lamp entry has a light block cell and its decor prop. In loaded chunks the light block is set
  (night) or cleared (day: air, or water where the light was waterlogged) once per change, and a chunk that loads gets
  the clock's state. WorldDecor shows the lamp's unlit model by day through its new `Style` hook (same item, another
  code). `SceneAccess.lamp` (a lamplighter's work) holds until the lamp's own next hour. When the engine stops (or
  `scenes.enabled` is false) every loaded lamp burns again, as the generator left it.
- **Takes.** A scene lists decor props whose place it takes (the crane's sling load and the lighter at the berth, the
  two moored Gullrest boats, the boat by the slip): WorldDecor does not show them while the engine runs.
- **Blocks, bells, smoke.** Blocks by the hour (the fire's light) follow the lamps' rules. A bell is the block bell
  rung (it swings) plus a far sound when `far` > 2. Smoke is `Vfx` sprites, drawn only while the scene is watched.
- **Seats.** `SceneAccess.seat(world, scene, n)` counts seats across the scene's rigs in order and gives the rider's
  feet and yaw from the rig's pose, or null while the rig is not shown or the seat is not out (the post's `at` is then
  where the NPC stands).
- **Budgets.** At most 30 displays a scene (scenes.py warns) and `scenes.max-displays` (150) at once: a rig that would
  pass it is not shown and the log says so once. O(parts) work per watched rig per update; the players of a world are
  gathered once per update.

Files: `SceneClock` (cycle ticks, tracks of keys, windows that wrap, rocking, steps), `LampHours`, `SceneBook` (reads
scenes.json), `SceneEngine` (the listener and `SceneAccess`), `SceneCommand`; tests `SceneClockTest`,
`LampHoursTest`, `SceneBookTest`. Also touched: `WorldDecor` (`Style`, `setStyle`, `refresh`, `restyle`),
`AetherionCore` (wiring), `plugin.yml` (`/scene`), `config.yml` (`scenes:`).

## 3. scenes.json

`SceneBook`'s javadoc is the reference; in short:

```
{"version": 1, "item": "minecraft:turtle_scute",
 "lamps": [{"at": [x, y, z], "light": "minecraft:light[level=15]", "dark": "minecraft:air", "prop": [x, y, z],
            "lit": 8601, "unlit": 9501, "on": 12500, "off": 23600, "round": "capital"}],
 "scenes": [{"id": "cog", "name": "The trade cog", "at": [x, y, z], "range": 144, "days": 1, "shift": 0,
             "rigs": [{"id": "hull", "keys": [t, x, y, z, yaw, pitch, ...], "show": [from, to, ...], "every": 3,
                       "spin": 0, "rock": {"deg": 1, "period": 160, "hours": [from, to, ...]},
                       "parts": [{"cmd": 9530, "looks": [[t, cmd]], "t": [x, y, z], "q": [x, y, z, w],
                                  "s": [x, y, z], "view": 2, "bright": 15,
                                  "frames": [{"t": .., "q": .., "s": ..}], "every": 20, "hours": [from, to]}],
                       "seats": [{"t": [x, y, z], "yaw": 0, "out": [from, to]}]}],
             "blocks": [{"cells": [[x, y, z]], "states": [[t, "minecraft:light[level=13]"]], "rest": "minecraft:air"}],
             "bells": [{"at": [x, y, z], "times": [t], "far": 8}],
             "sounds": [{"at": [x, y, z], "key": "minecraft:block.bell.use", "times": [t], "volume": 2, "pitch": 1}],
             "effects": [{"sprite": "smoke", "at": [x, y, z], "hours": [from, to], "every": 30, "count": 2,
                          "spread": 0.3, "size": 0.7, "drift": [0, 2.4, 0], "ticks": 70, "color": "#7d7873"}],
             "takes": [[x, y, z]]}]}
```

- A lamp burns in `[on, off)` (wrapping midnight); `prop` is its decor prop (as decor.json gives it), `lit` and
  `unlit` its two models.
- A rig's `keys` are its origin's pose at ticks of the cycle (linear between keys; yaw 0 faces south, +z, a larger
  yaw turns right; a positive pitch puts the nose down). `show`, `rock.hours` and a part's `hours` may hold several
  spans and wrap round the cycle. `spin` turns the rig (degrees a tick), `rock` leans it to and fro. A part's frames
  run every `every` ticks within its `hours`. A seat's `t` is in the rig's frame.
- `shift` moves a scene's cycle against the world's (all 0 today).

## 4. config/scenes-roles.json (for life.py)

As PLAN.md 6 fixes it: `{"roles": [{"scene", "role", "npc", "posts": [{"key", "at", "yaw", "acts", "hours",
"pose", "ride"?, "lamp"?, "lamp_on"?}], "note"}]}`. `ride: {"scene", "seat"}` seats the NPC through
`SceneAccess.seat` (else it stands at `at`); `lamp: [x, y, z]` with `lamp_on` true or false is the light block the
work `light_lamp` lights or puts out (`SceneAccess.lamp`). Posts' hours come from the same timetable as the scene,
so the people and the things agree by the clock alone.

New NPC ids the life plan has to make: `town_lamplighter`, `quay_porter`, `gullrest_fisher_1` .. `_4`,
`shipwright_apprentice`. The others are there already (lamp_lighter, crane_hand, dockhand, harbourmaster, egon,
rivet, lighthouse_keeper, hermit).

## 5. Config and staff command

Core's `config.yml` (the defaults below also hold when the block is missing, so a live config needs no patch):

```
scenes:
  enabled: true        # false: every lamp burns, nothing moves, nothing shows (lamps and blocks kept at rest)
  range: 144           # blocks from a player to a rig before it shows (a scene's own "range" wins)
  period: 3            # ticks between two poses (2..5)
  max-displays: 150    # all scenes' displays at once
  off: []              # scene ids that stand still and show nothing, e.g. [cog]
```

`/scene list | show <id|lamps> <tick|day/tick|hh:mm|off> | budget | reload`, permission `aetherion.core.admin`
(the brief said `aetherion.admin`; no plugin defines that, Core's staff commands use `aetherion.core.admin`).
`show` lets one scene (or all lamps) run from that moment of its cycle for everybody, then on with the clock, until
`show <id> off`: `/scene show cog 3000`, `/scene show slip 6/1000`, `/scene show lamps 18:30`. `reload` reads the
scenes.json files again (config changes take a restart).

## 6. Generator, models, tests, pictures

- `python3 scenes.py <built out dir> [<write dir>]` writes `scenes.json` and `config/scenes-roles.json` (the write
  dir defaults to the out dir); it prints one line per scene and every warning, and exits 1 when it warned. With
  `--look [--dump <dir>] [--only shot,shot]` it also renders the scenes at a few moments into
  `<write dir>/scenes-look/` (the cameras are `SHOTS` in scenes.py: cog_lane, cog_crane, gullrest, slip_launch, ...).
  `build(out_dir, write_dir)` is the same for places.py; it returns the book (`book.isle.warnings`).
- It reads `isle.json` (marks, lamps, buildings), `props.json`, `decor.json` and the block dump (`check.Dump`), and
  checks what it places: ways clear of blocks (hulls against the quays and piles, boats against the jetty), floors
  to stand on, the budgets, that every take and lamp prop is in decor.json.
- Models: `AetherionItems/tools/scene_props.py` (45 codes, 9500..9576: 21 unlit lamps 9500..9520, the cog
  9530..9535, the crane rope 9536, the smack's stages, rig and ways 9540..9546, the Gullrest boat and oar 9550/9551,
  the beam 9555, the fire, embers and cold ring 9560..9562, the stall cover 9565; made but not used yet: the stook
  9570, the horse and its leg 9575/9576). `python3 gen_world_props.py` builds them with the rest (757 models, 742
  codes on turtle_scute today); then restore the older textures it rewrites:
  `git checkout -- AetherionItems/resourcepack/assets/aetherion/textures/item/world/`. A new street lamp kind
  needs its name in `scene_props.LAMPS` (codes up to 9529), or scenes.py leaves it lit and says so.
- Tests: Core `mvn -B -o test -pl AetherionCore` (120, among them SceneClockTest, LampHoursTest, SceneBookTest);
  `python3 -m unittest test_scenes` in `AetherionHub/tools/mainisle` (13: rotations, windows, paths, frames, rig
  poses like the engine's). Once by hand: SceneBook read the generated scenes.json and SceneEngine's pose code gave
  the same 11682 poses as scenes.py (worst difference 0.001 block).
- Pictures (our own renderer: propview's world with the scene's models splatted in, by daylight):
  `/mnt/project-files/mainisland/life2/scenes/` (21 JPGs: the cog's day, the crane, the stack, Gullrest, the slip's
  six days and launch, the beam, Moss's fire, the covers, the harbour lamps by day and night).

## 7. Live steps

1. Generator side (the lead): harbour.py leaves out the crane's old chain and the hull on the stocks (section 8);
   places.py calls `scenes.build(out, out)` after props and decor are written; export.py and graft.py carry
   `scenes.json` into the island world's folder like `decor.json`; life.py reads `config/scenes-roles.json`.
2. **Resource pack first.** Rebuild the served pack with `AetherionItems/tools/build_served_pack.py` from the live zip
   so it has the 45 new models. A Core with scenes but an old pack shows bare turtle scutes for the street lamps by
   day and for every moving thing.
3. Core jar from `main` after the merge; restart every server that loads Core. Worlds without scenes.json cost
   nothing.
4. `scenes.json` in the island world's folder, then `/scene reload` (or the restart).
5. Look in game: `/scene list` and `/scene budget`; at the harbour `/scene show cog 600` and watch her come in, then
   `show cog 2900` (the crane), `show cog 7900` (casting off); `/scene show lamps 18:00` in the market and on the
   King's Road; `/scene show gullrest_boats 100` on the Gullrest jetty; `/scene show seawatch_light 12300` from
   Seawatch Head; `/scene show glade_fire 12000`; `/scene show summit_bell 5980` on the summit; then each `off`.
6. To take it all off: patch `scenes.enabled: false` into the live Core config (never overwrite it) and restart.
   Do not just delete scenes.json from a world whose lamps went dark by day: lamps in chunks that were not loaded
   then would keep their missing light blocks until the island is grafted again.

## 8. Requests to the lead (the generator, the people)

- harbour.py: the crane's old chain (x 85, z -309, y 71..87) still hangs from the jib beside the scene's rope
  (scenes.py warns); the hull on the stocks (47 blocks on the slip, x 110..120, y 65..69, z -300..-297) keeps the slip
  scene out. With both gone the slip scene comes in by itself (checked on a copy of the build: 0 warnings).
- export.py, graft.py: carry `scenes.json`; places.py: call `build`; life.py: the new NPCs and the roles' posts.
- AetherionQuests' LifeDirector: `AetherServices.scenes()` is null while scenes are off or Core is older, and
  `seat(...)` is null whenever the boat is not out or not shown: then the NPC stands at the post's `at`.
- The served pack with the new models before the Core jar (step 2 above).

## 9. Decisions, limits, what is only built

- **Not seen in a game yet.** Everything here was built, unit tested and rendered by our own renderer, never run on a
  server or seen in a Minecraft client: displays spawning and going with range, the smoothness of the teleports and
  frames, the lamps' light blocks and models switching (and chunk loads), the decor takeover, the bells, the smoke
  sprites, the beam's see-through full-bright look (only seen in a daylit render), the seats with NPCs in them, the
  `/scene` command, the cost on a busy server.
- **Not built:** 8, the Clucksworth field: its fields are AetherionFarming's real farmland that players harvest; a
  scene setting crop ages would fight the farming plugin. Needs a decision (a fenced field that belongs to the scene
  alone?). 13, the carter (time; the horse model is weak), 10, the mine's carts and cage (time). The market's shop
  shutters (no shutter props on the shop fronts to take over); the stalls' wares do not change.
- Street lamps under rock or a deep roof stay lit day and night (107 on the live island).
- The beam can only be seen within the server's display tracking range (128 blocks): from Seawatch Head and the bay
  mouth, not from the harbour quay (about 185 blocks).
- The capital round is long: its last lamp is lit at about 16000 (22:00) and put out at about 1900 (07:55 the next
  morning). Fewer lamps to a round (`ROUND_MOST` in scenes.py) would shorten it.
