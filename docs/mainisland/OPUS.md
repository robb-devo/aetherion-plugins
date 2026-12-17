# The new main island: what is built, and what Opus does next

Written 2026-12-16 at the end of the Fable build (thread "Rebuild the mmo-r main island"). Branch `claude/mainisland`.
**Done 2026-12-16 evening**: sections 3 to 5 are wired in and the round `mainisle` took it to the servers (state in
`docs/PROJECT_STATE.md`). What follows is the work order as it was written; section 9 is still open.

Read with it: `PROGRESS.md` (the build log and the rules a successor must know), `DESIGN.md` (the island as built),
`AetherionHub/tools/mainisle/README.md` (the generator), `AetherionHub/tools/mainisle/out/config/places.md`
(**every coordinate of the new island, one table per kind; the numbers in this file are only pointers into it**).

## 1. What exists

| What | Where | State |
|---|---|---|
| The island as a program | `AetherionHub/tools/mainisle/` (`isle.py`, about 6 minutes) | `check.py`: 42 checks, 42 green |
| The island as blocks, ready to graft | project files `mainisland/stage/mainisle-stage-3196b14a.tar.gz` (12 MB, sha256 `3196b14a65906b33cede8fd538840bc2678475efd0fe63dd9c6b551cf7b8e025`); beside it `manifest.json`, `rehearsal.txt`, `README.txt` | 4,144 chunks, 51.2 M blocks, 1,363 props, 6 ropes, 73 seats, 6 bells, 1 anvil. **Never into the repository** (it holds the licensed trees and ships) |
| The graft tool | `graft.py` (in the stage too, with `farmgraft.py` and `swap.py`; standard library only) | dry run by default, `--apply`, `--rollback` |
| The rehearsal | `rehearse.py` | made-up world: 18 proofs, 0 bad. Copy of the surveyed live world (2026-12-15 23:52 UTC): 19 proofs, 0 bad |
| Config for every plugin | `AetherionHub/tools/mainisle/out/config/` (22 drafts + `places.md` + `places.png`), written by `places.py` ("0 bad") | drafts; section 4 |
| A tool for the deep patches | `deep_patch.py` | tried on copies of the five live files it is for: each result equals the live file deep-merged with the patch, a second run changes nothing |
| 181 new props | `AetherionItems/tools/main_props.py`, cmd 8600..8780 on `turtle_scute`, models and textures in the pack tree | built by `gen_world_props.py`; `build_served_pack.py`'s COPY list covers the folders |
| The wall map | `textures/item/world/world_map.png` (prop cmd 8463), painted by `gen_world_map.py` from `worldtable.py`'s table of the grafted world | in the branch |
| The minimap | six sheets `main_*` in `font/map.json` + `minimaps.json` (`gen_minimap.py --main`) | in the branch; needs one Java change (section 3, MiniMap) |

What the rehearsal on the real copy proved (`rehearsal.txt`): 4,095 chunks replaced, 49 shared with an isle's box
(their 443 live blocks on kept columns untouched), 6 chunks of another isle left alone; **21,456 chunks that are not
ours are the same bytes as before** (Mining 400, Farming 552, Fishing 506, Forage 1,217, Veil Quay 26); the cut box
read back block for block, 51,194,139 blocks as they must be, 0 differ; `decor.json`: 719 props of other places
kept, 1 of the old island gone (the old wall map), 1,363 in; the causeway's last course set 30 blocks on the Veil
Quay's landing and left 2 cells to the islet; **all eight pad arcs clear at arc 30** (ways 203 to 383 blocks,
`IslandLaunchPads.measure` rebuilt in Python), every landing free with a floor; after `--rollback` every file has
its old hash. The tool refuses, and writes nothing, on a shared chunk that is half generated, a chunk of another
data version, or a stage with a chunk missing.

## 2. The live round, in order

`main` equals live (CLAUDE.md), and this branch changes things the running game reads (the minimap table, the wall
map, the pack). So code, pack, config and world go in **one round**; none of it can go ahead of the graft.

1. **Rewire on top of this branch** (section 3), tests green. Turn the drafts into the round's files (section 4).
2. **A fresh survey** with the kit in `docs/mainisland/survey/` (one read-only pull). Run
   `rehearse.py real <out> <surveyed world> <work> <live Hub config.yml>` on it again. It must end "0 bad", with the
   numbers above; a different number means the world or `decor.json` changed since the survey of 2026-12-15 and
   must be understood first (a prop someone placed on the old island is dropped on purpose; one on an isle is kept).
3. PR, Robb's merge, jars from the clean clone of `main`. The stage goes from the project files to the host by the
   device route (never through the repository). Check its sha256.
4. Robb's typed go. One short notice in the game's chat, then stop mmo-r (the only server that loads this `world`).
5. On the host, server stopped: backup folder, then
   `python3 graft.py --world <world folder> --stage <stage> --backup <backup>` (dry run; compare its counts with
   step 2), then the same with `--apply`. About a minute. `decor.json` in the world folder is rewritten by it.
6. Config (section 4) and the files that must be emptied (section 5). Patch, never overwrite.
7. The served pack with `AetherionItems/tools/build_served_pack.py` from the live zip, then swap the zip.
8. Jars, one per plugin, on **every** server that loads a changed plugin; restart those too.
9. Start mmo-r. In the boot log: `pad <id>: arc 30 blocks over the line` for each of the eight pads (30 in the
   rehearsal; a pad without a clear arc is a stop), `WorldDecor: 2082 props in 'world'` (719 + 1,363, if nothing
   else changed), `[Proof] Borderlands ground: 51099 columns inside the wall`, no warning from a class of section 3.
10. By hand, once: set the merchant's sample chest (section 3, chests), `/gnomon setarena` or clear it (section 5).
11. Robb walks it. Section 9 lists what nobody has seen in a client yet: all of it.

Rollback, on Robb's word only: stop, `python3 graft.py --world <world folder> --backup <backup> --rollback`, the
config backups, the previous jars and pack zip.

Chunks arrive without light (`isLightOn 0`, as in a fresh export; the server lights them on first load). Chunky is
on mmo-r: loading the cut box once before the doors open spares the first visitors that work. Not tried.

## 3. Code to change, file by file

Coordinates: `places.md` and the named draft. "Old" numbers are quoted so a search finds them.

**AetherionQuests**

| File | What |
|---|---|
| `isle/IsleCast.java` | `SEATS` from `quests-cast.json` (`npcs`, with facing and group). Five seats have no place on the new island and are not in the live roster: `stall_crumb`, `stall_tack`, `stall_brine`, `dock_whisper`, `bait_theory` (drop them, with whatever `IsleLines` holds for them). `FINGERPRINT` is three blocks of the old harbour (316/318/322, 62, -382): it must name three blocks of the new island or the cast is never seated (three blocks that will not change: the bell blocks at `bell_wharf`, `bell_tower`, `bell_high`). Live `island-cast.yml` lists the ids already seated: empty it (section 5) |
| `isle/IsleRounds.java` | `ROUTES` from `quests-rounds.json`: 18 short walks measured on the real floor (every leg standable, a body's width clear, 0.9 from props, 5 from other NPCs). A round is only walked when the NPC stands within 3 blocks of its first point, so the old routes are dead on the new island, not dangerous. `lamp_lighter` walks at night only (the class's own rule) |
| `isle/IsleErrands.java` | nine side quests on old coordinates: `quests-cast.json` `errands` gives every spot and what stands there now. Six spots changed their nature and **their texts must follow**: the gull's "rocks" is the windy end of the landing pier, the swarm's "flowers" a tree crown seen from the Old Mead House, the "lilies" the Veil's dell, the "golden willows" the cairn on the mountain's shoulder, the manifest's "forge" the shipwright's yard, the long shot's "Mountain Gate" Lullvane's west gate. The bells of `high_notes` are real bell blocks (the high one out of reach on purpose). The lantern round's four lamps are **props with a light block**, not lantern blocks: what "lit" means needs a new trigger (standing at the mark, or a click on the prop's barrier) |
| `ui/QuestHint.java` | `SPOT_DEFAULTS` = `quests-road-spots.yml` (as config section `road-spots`, or the same numbers in code) |
| `ui/LumberjackHintParticles.java` | `ANCHOR` 454.5 46 216.5, radius 30: an old spot. New anchor: the timber yard (camp `timber_yard`) or the Cut (mark `the_cut`) |
| `dialog/DialogManager.java` line 2136 | `new Location(world, -362.5, 66.0, -110.5)`: the old Colosseum pad, copied by hand ("same as ColosseumArena"). Read `ColosseumArena` instead |
| `chest/ExploreChestScatter.java` | 86 authored chest spots of the old map and the same harbour `FINGERPRINT`. On the new island the fingerprint fails, so nothing is scattered; the class is dead weight. **Decision for Robb** (section 8): the new island has no exploration chests |
| `chest/MerchantChestService.java` | no code change. The merchant's sample chest (quest `open_up`) is a tagged chest block set by hand: cell `quests-cast.json` `merchant_chest` (-6 65 -296, two blocks beside him) |
| `npc/NpcStalls.java`, `NpcProps.java` | no code change; config and state, section 5 |
| `listener/ForageHarbourHintListener.java`, `SurveyorMineHintListener.java` | read area zones. The live `areas.yml` has neither a `starter_port` nor a `shabby_mine` zone, so both are asleep today. The draft adds `shabby_mine` (the Surveyor's tip wakes); `starter_port` is left out on purpose (a tip toward another skill's pad, against Robb's rule of 2026-12-09) |
| Texts that name places | `isle/IsleLines.java`, `dialog/DialogManager.java`, `listener/MountChain.java`, `NpcListener.java`: "Southwood" is Southridge now, "Ore Ridge" is gone (the Assayer and the Slag Poet stand in Southridge), "The Capital" has a name (Lullvane), "The Meres" is Mirror Mere, "Seawatch Point" is Seawatch Head, "Glowcap Crags" is gone (the great caps stand in the Capwood, east) |

**AetherionItems**

| File | What |
|---|---|
| `world/ColosseumArena.java` | `PAD` 89.5 83 196.5, `RADIUS` 33 (an int; the wall stands 32.5 out, whoever is set back lands at 35.5 on level paving). `items-constants.json` |
| `world/BorderlandsRiteService.java` | `ALTAR` 228.5 67 98.5 (the powder block's own y; the Rite Ring's floor is level with it, radius 11.5) |
| `world/BorderlandsGround.java` + `borderlands-ground.bin` | the table is `items-borderlands-ground.bin` (251 x 295 from 115/-9; wall, yard and graveyard 1, land by distance from the wall). Constants: Vex 169.5 71 22.5, `YARD_RADIUS` 28, `CAMP` 141.5/66.5 r 16, `LAND_PROBE` 190/99. `BorderlandsGroundTest` names old coordinates: rewrite. `tools/gen_borderlands_ground.py` is replaced by `places.py` for this island |
| `world/MobZoneService.java` | `SURFACE_MAX_Y` 67 -> 75 (ground inside the wall lies at y 62..80), `CRYPT_CEILING_Y` 55 stays (the Crypt's rooms are all below it, floor 36). **Must-fix, the one disk:** the Borderlands are one disk (240.5/140.5, r 185) in `mob-zones.yml` and `areas.yml`. A circle cannot follow the wall: it reaches west to x 56 over the Colosseum and the east of Southridge. Monsters are safe (the ground table decides), but `BorderlandsLightPass` (LIGHT 12 into every dim roofed cell at boot), the ambience bed `amb.borderlands`, `NaturalSpawnGuard` and the name "Crypt" below y 55 ask only the disk. `containsBorderlands` and the BORDERLANDS area must also ask `BorderlandsGround`'s table (code not 0) |
| `world/WildlifeLooks.java` | `SERAPHINE_X/Z` 495.5/322.5, the far end of the line that splits first tier from the waste: an old spot (it lies on the King's Causeway now). New: the Last Gate 351.5/256.5. Measured either way: camp, Steel Field and altar fall first tier, toll house, far waste, Ribcage, Holdout, Sinkhole and the King's plinth do not. The fallback Vex centre (161.5 58 73.5) too |
| `world/PatrolWrecks.java` | `SITES`: the eight in `items-constants.json`, with the Java line for each |
| `story-sites.json` (`border`) | `items-story-sites.json`: the King's Road's memories on the new road |
| `world/WorldMapService.java` | the dev atlas (`MAP_CENTER` 497/256, radius 1024) is a tool of its own and still works; the wall map the players see is the static prop, already repainted |
| `hud/MiniMap` (`sheetAt`) | returns the first sheet that covers the player. The main island is six overlapping 512-block sheets; where two cover him it must take the one he stands **deepest inside** (largest distance to the sheet's edge), or the picture jumps at every seam. Sheets of the isles keep winning where they cover (they are listed first) |
| `world/ShabbyMineGuard.java`, `mining/OreTrollListener.java` | no code change: they wake with the `shabby_mine` zone of the areas draft (a ball, r 26, round adit, galleries and ore hall; all 1,100 ore blocks of the island inside, no Borderlands ground in it) |
| `menu/dev/DevWorldPages`, `DevBossPages` | their coordinates are Exile sites, not this world: nothing to do |
| Texts | `menu/HandbookBook.java`, `progress/PathLadder.java`, `ProgressionService.java`, `listener/JoinWelcomeListener.java`, `hud/StatusPanel.java`, `world/AreaType.java` (display names), the Journal Atlas's Origin book: place names as above. `ProgressionService.hint` describes spots: "Temper's forge, between the Capital and the Mines" (the forge stands inside Lullvane's wall now, 24 / -94, on the south side), "the Quartermaster behind the small market" (he stands at 18 / -133) |

**AetherionCore**

| File | What |
|---|---|
| `api/BossGrounds.java` | `FIXED`, first entry: the old altar 237.5 60 231.5 -> 228.5 67 98.5 (radius 30) |
| `world/WorldDecor` | nothing: it reads `props`, `ropes` (cmd 8461, six mooring lines) and `seats` from the grafted `decor.json`. `PropSpin`: both water wheels (8484) and the mill's sails (8485) turn one way each; look at the wheels against their streams once |

**AetherionHub**

| File | What |
|---|---|
| `place/MainlandNames.java` | `PLACES` = `hub-mainland-names.json` (the fallback circles) |
| `service/HubService.java` (`ensureDefaultSpawns`), `menu/SpawnMenu.java` | the camps of `hub-config.patch.yml`. `ore_ridge` lies 16 blocks from `mines` now: retire it (recommended). `timber_yard` is a new camp (slot 25 is free) |
| `pad/IslandLaunchPads` | no code change. A pad launches only from a **slime block** under the feet inside its box: the boxes of the patch are the slime rows of the four Leaps. The return pads land in the court behind each Leap's gate |
| `origin/*` (30 classes, about 12,900 lines) | the whole layer is bound to the old map (decision D4: Opus rebuilds it clean). `hub-origin.draft.yml` holds what the new island offers it: 14 districts, 51 landmarks, 6 vistas, 6 real bells, the Summit Glide, the Court Fountain. Gone with the map: glowcap waystones, updrafts, skyways, the Crag Glide, the edge rescue (against the vanilla-fall rule), tale chests, the living bay, the 20 curiosities of `origin-explore.yml`, the pasted signposts (`OriginSignposts`; the new signposts are props). Literal old spots outside the config: `OriginEvents` (horn 274.5 73 -473.5), `OriginBay` (wharf 293.5 65 -293.5), `OriginSignposts` (its `Place` table). Until the rebuild, switch the layer off on mmo-r rather than let it run on the new land |

**Others**

| File | What |
|---|---|
| AetherionTutorial `main/FerryArrival.java` | no code change needed: `tutorial-config.patch.yml` sets the lane, the quay line and the bell (section 7). `MainArrival`, `TutorialCommand` and `config.yml` texts name the harbour: Anker Harbour stays its name |
| AetherionDungeons config `hub-portal`, `return-portal.arrival` | `dungeons-config.patch.yml`: the portal is live today as a sphere of 12 at -1 67 -204, which is under Lullvane's north quarter now. New: the Deepgate, 56.5 74 -145.5 r 2.5, arrival 51.5 78 -145.5. Rook stands before it |
| Aethermobs `pet/PetSpawnZones.java` | pet-free 10 blocks round NPCs, taken from the live NPC first; its fallback table is ancient coordinates: delete the table |
| Aethermobs `mount/MountCommand.java`, Guilds `island/DockService.java` | texts only (place names) |
| AetherionGnomon (test boss) | live arena 495.5 51 322.5 = on the King's Causeway now: `/gnomon setarena` somewhere sane, or clear it. The black test platform (x 464..520, z 136..192) is inside the cut box and goes with the old island |

## 4. Live config, draft by draft

`*.patch.yml` = a deep patch: only the named leaves change. Apply with
`python3 AetherionHub/tools/mainisle/deep_patch.py <live file> <patch> [--dry]` (it proves its own result, and was
run on copies of exactly these five live files). Whole files and whole sections: as the table says.

| Draft | Goes to | How |
|---|---|---|
| `hub-config.patch.yml` | Hub `config.yml` | deep patch (121 leaves: camps, `start-spawn`, eight pads; adds `timber_yard`) |
| `hub-origin.draft.yml` | Hub `origin.yml` | material for the Origin rebuild, not a file to drop in |
| `hub-mainland-names.json` | `MainlandNames.PLACES` | code |
| `quests-npcs.patch.yml` | Quests `npcs.yml` | deep patch (55 NPCs: x, y, z, yaw; names, quests, dialogs stay). All 55 ids exist in the live file |
| `quests-cast.json` | `IsleCast.SEATS`, `IsleErrands`, the merchant's chest | code + one chest by hand |
| `quests-rounds.json` | `IsleRounds.ROUTES` | code |
| `quests-road-spots.yml` | Quests `config.yml`, new section `road-spots` | `AetherionMining/tools/isle/apply_config.py` (a whole section) |
| `items-places.yml` | Items `places.yml` | the whole file: every block of the island has a name on the plate (lands grown from the district circles, towns on top, Lullvane inside its wall, 24 blocks of sea). Places drawn with `/place` on the isles: carry them over |
| `items-pet-habitats.yml` | Items `pet-habitats.yml` | the whole file (the old island's zones go; keys are UUIDs, or `PetHabitatZoneService` drops them). Carry over a zone that lies on an isle |
| `items-areas.yml` | Items `areas.yml` | the whole file: Colosseum, Borderlands, Shabby Mine. No marker ids (the service sets its own) |
| `items-mob-zones.patch.yml` | Items `mob-zones.yml` | deep patch (the Borderlands disk keeps its key and profile; drop its old `marker` id by hand). The Mining Isle's zone is not touched |
| `items-animal-pens.yml` | Items `animal-pens.yml` | the whole file (Clucksworth's eight pens) |
| `items-crypt-holograms.yml` | Items `crypt-holograms.yml` | the whole file |
| `items-borderlands-ground.bin` (+ `.png` to look at) | Items jar resource | code |
| `items-story-sites.json` | Items jar resource, `border` | code |
| `items-constants.json` | Java constants | code (section 3) |
| `dungeons-config.patch.yml` | Dungeons `config.yml` on mmo-r; `return-portal.arrival` also where mmo-d reads it | deep patch |
| `tutorial-config.patch.yml` | Tutorial `config.yml` on mmo-r | deep patch (adds `main.ferry`, eight keys) |

`places.py` proves what it writes (every spot standable, every NPC on its stage, the ground table against the wall,
the film's lane and spiral, the Shabby Mine's ball) and ends "0 bad". Run it again if the island is rebuilt.

## 5. What is retired, and files to empty before the first start

Live state that points at old blocks. Found in the survey with `survey.py`'s `yaml_hits` and by reading the code.

| File (live, mmo-r) | Why | Do |
|---|---|---|
| Hub `origin.yml` (369 spots), `origin-explore.yml` (464), `origin-props.yml` (44) + `origin-props/*.yml` (22 files), `origin-cast.yml`, `origin-tales.yml` | the Origin layer's map-bound config and its paste records | the layer is **on** live (`origin.yml` `enabled: true`): set it off for the round and keep it off until the rebuild. `origin-props.yml` lists 44 schematic props pasted into the old map, each with a snapshot of the blocks it replaced in `origin-props/<spot>.yml`; its `undo` puts those snapshots back, which after the graft would write pieces of the **old island into the new one**. Move both away before the first start. The same for the softlight record in `origin.yml` (invisible light blocks "recorded for undo") |
| Quests `npc-props.yml` | `NpcStalls` and `NpcProps` remember the blocks they put (the Surveyor's barrier at -79 50 267, the gear trader's stall at -25..-23 58 9..11). Removal only clears BARRIER or LIGHT cells, so an old record cannot dig into the new island; it is still wrong | empty it |
| Quests `config.yml`, `npc-stalls` | `NpcStalls` builds a 3 x 3 stall behind a trader where nine cells are free. The new market has built stalls with props for `trader` and `gear_trader` | take those two out of `npc-stalls`. The Surveyor's table (`NpcProps`) is one item display and one barrier before him: look at it on his new stage, the barrier lands in the talk room's floor space |
| Quests `island-cast.yml` (`seeded`) | the ids `IsleCast` has seated once; a seated id is never seated again | empty it, with the new `FINGERPRINT` |
| Quests `explore-chests.yml` | 86 chests: 85 on the old island, 1 on the Forage Isle (833 172 -314, keep). On the new blocks 33 of the old cells are air (the service drops those itself), 47 are rock (the rows would stay as dead records), none is a barrier | remove the 85 rows and their `last-open` entries |
| Quests `merchant-chest.yml` (`chests`) | the old sample chest 248 64 -355 (rock now) | remove the row, set the new chest by hand (section 3) |
| Quests `editor-npcs.yml` | moderator NPCs; the two I saw stand on the Forage Isle (x 627, 644) | check for any inside the cut box (x -528..575, z -624..367) |
| Items `building-banners.yml` | the casino's banner at -4 67 69 | remove (the Lucky Anchor has a prop sign) |
| Items `crypt-discover.yml`, `world-maps.yml`, `animal-zones.yml` | discovery records and empties | `crypt-discover.yml`: players who found the old Crypt; wipe (no migrations before beta) |
| Items `worldgen-flags.yml`, `worldgen-once.yml` | one-shot ore passes of an older build ("a missing key runs once on next boot"). No class in today's source reads them (searched for both file names and every key) | leave them as they are; nothing re-runs. The new ore hall's ore is in the stage |
| Gnomon `config.yml` | section 3 | |
| WorldGuard regions, Essentials spawn/warps/homes, Multiverse spawn, ImageMaps, server_waypoint | not our plugins; their configs were not in the readable part of the survey | **check on the host**: any region, warp or image on the old island. World spawn should be the capital camp |

Stay as they are (spots inside the cut box that belong to something kept): Core `config.yml` `origin: 562 51 322`
and `veil_quay_anchors.yml` (the Veil Quay), Foraging `config.yml` and `forage-isle.yml` (the Forage Isle's own pad
and landing), FancyNpcs `npcs.yml` (one NPC on the Forage Isle).

Players standing on the old island when the server stops come back wherever they logged out, which may be inside
rock or over the void. Send everyone to the capital camp on their first join after the round (or wipe positions).

## 6. World facts worth knowing

- **Entities and POI on our columns are dropped** by the graft (old item displays, armour stands, frames, markers);
  those on kept columns stay. Everything the new island shows that is not a block is a prop in `decor.json`.
- **Lamps are props with a light block** (422 lamp marks). There is no lantern, torch or glowstone to click. Dead lamps
  in the Borderlands are on purpose (only the watch's, the Crypt's and the causeway's burn).
- **Barrier, chain and light blocks are part of the world**: barriers under props that must be solid, chains for
  hanging lamps, light blocks at lamps. A tool that "cleans" them breaks the island.
- **Six real bell blocks** (block entities in the stage): `bell_wharf`, `bell_tower`, `bell_high`, `bell_hall`,
  `bell_summit`, `bell_shrine`. Not seven.
- **One real anvil** at Temper's forge (25 78 -93, mark `forge_anvil`), at his elbow: one block back and one
  aside, on the apron before the porch, where the old forge had it. Quests `MountChain.findAnvil` searches 5
  blocks round `booster_tutor` for an anvil block and plays the shoeing (`ForgeScene`) at it, his arm coming down
  where he stands; without one the horse is handed over with no scene. Items
  `ProgressUnlockListener` opens the booster socket menu at a free-standing anvil, so this is also the one place
  on the island where a click opens it. Nothing to configure: keep Temper where the draft puts him. There is no
  crafting table anywhere (a click on one would open the workbench; the manager menu and `/ct` open it).
- **Slime blocks** are only under the four pads. Farmland with grown crops lies at Clucksworth (Farming protects and
  replants it). The Shabby Mine's ore hall is stone and ore on purpose (mined, grows back); everything else that
  looks like rock is andesite, tuff or cobblestone, because stone is minable on mmo-r.
- **Trees are fellable trees**: every log cluster touching leaves is one; building timber never touches leaves, and
  wooden fences, stairs, slabs, trapdoors and signs keep one block off any tree (the felling code clears those too).
- Biomes are set per column (only warm ones; `fields.npz` `biome`).
- The **King's Causeway** (deck y 48) meets the Veil Quay at x 557, z 317..325. The islet keeps two cells of that course,
  and its own landing has a one-block slot at x 562 (air in the live world): fill it by hand if it shows.
- **Stage notes** (`isle.json` `notes`, key `stage`) are the NPCs' feet. Each has the talk UI's room and stands 12
  blocks from the next NPC. A new NPC needs a new stage: `check.stage_room()` finds and tests one.
- A fall off the rim is a fall into the void. No rescue is built, by Robb's rule.

## 7. The arrival film

The live Tutorial config has **no** `main.ferry` keys, so today every value is the code's default, and every default
is a spot of the old bay. `tutorial-config.patch.yml` sets all that the new bay needs: the lane on the landing
pier's axis (x 40.5, sea 62), the start (z -419; she sails 30 and stops 86 short of the quay, as far as the old film
did; any start from z -475 to -380 is open water 13 wide), the quay line for the chunks sent before the mist lifts
(-302.5), and the wharf bell as the place the toll sounds from. The second shot spirals onto the capital spawn,
which the film takes from the Hub's `capital` camp (19.5 78 -163.5, facing Miss Ledger, west): `places.py` flies
`spiralFrame`'s path (radius 58, height 72, a quarter turn, coming in from the north) against the blocks: all 421
frames in open air with a block to spare. What no program can judge is the picture: the lens offsets were tuned on
the old bay. Look at it once (`/morningbell ferry <player>`) and move `from-z` inside the open range if the town
sits wrong in the frame. Robb asked for a harbour arrival film after the island; this is only the old film made to
run on the new bay.

## 8. Decisions taken without Robb's word (he can veto each)

- D1 to D4 and D6 of `HANDOFF.md` as recommended: the old place names kept where the place still exists, the
  Borderlands rebuilt whole, the Origin extras cut to what is placed on purpose.
- The capital is called **Lullvane**. New names: Southridge (was Southwood, with Ore Ridge merged in), Mirror Mere,
  Seawatch Head, Gullrest, King's Reach, the four Leaps (Miner's, Farmer's, Angler's, Forager's), the Long Watch,
  the King's Causeway, the Deepgate.
- `ore_ridge` camp: retire. New camp `timber_yard`.
- The dungeon gate is the **Deepgate** under Lullvane's library (the Dungeons prep, PR 466, builds on it).
- NPC homes decided here: the tollkeeper at the Tarn Bridge, Moss in a glade of the Whisperwood (not on an islet),
  the beekeeper at the Old Mead House, both proctors on the Colosseum's forecourt, the mushroom forager at the
  Forager's hollow.
- One Borderlands disk; yard and graveyard are code 1 in the ground table (nothing spawns there).
- The plate names every block of the island (47 percent had no name with circles alone).
- **No exploration chests** on the new island (the 85 old ones are not carried over), in the spirit of A9 (tale
  chests dropped; Robb wants his own idea). `DESIGN.md` lists nooks worth hiding something in. `/aquest chests`
  still places chests by hand if he wants them back.
- The merchant keeps his sample chest (a real chest block, because the quest is built on one). It is the only
  vanilla container on the island; a prop chest like the exploration chests' would be the cleaner end.
- Temper's anvil is a real block (section 6): rule 9 says no vanilla work block as scenery, and this one is not
  scenery, the game's own code looks for it. If Robb would rather have a prop there, `MountChain.findAnvil` and
  the socket menu's click need a prop to answer to first.
- The minimap is one top-down picture for all heights: in the Crypt and the mine it shows the surface above.
- Licences: exsilit's trees ("You may or may not give me credit") name no server use either way; taken as allowed
  and credited (`BUILDS.md`).

## 9. Only built, never seen in a client

Everything. The island exists as blocks in a dump, as pictures rendered from that dump by our own caster, and as a
graft into a copy of the world that no server has loaded. Never seen, each worth one look in the game:

- the props in the real pack (181 new models: scale, facing, textures at night), the lamps' light at night;
- the NPCs on their stages with the talk UI open (the room is measured, not seen); the 18 walking rounds;
- the eight pad rides (arcs measured clear by a rebuilt `measure`, never flown);
- the arrival film on the new bay;
- monsters inside the wall and none outside it; pets in the painted zones; the pens' animals;
- crops, the felling of a pack tree and its regrowth beside a building;
- Temper's shoeing scene at the new anvil, and the booster socket menu on a click at it;
- both water wheels and the windmill turning; mooring ropes;
- the minimap in the compass (six sheets, with the Java change), the wall map on its board in Lullvane;
- the chunks' light after the graft; server performance with 1,363 props and their light blocks in view distance.

## 10. Seen in the pictures and left

Small things I would touch next with more time, none of them a fault a check finds: the mine yard's edges are plain;
single bank blocks stand proud beside the water mill; the Borderlands' east rim runs straighter than the rest of the
coast; in two places the rim's boards cross red roofs in the long view. Houses were not furnished then; since
2026-12-17 every one that can be entered is (`interiors.py`, props 8800..8851, see `PROGRESS.md`). The places where
someone works or waits keep their own props: the NPCs' desks, boards, racks and benches, the market, the quay, the
yards, the camps and the Crypt.
