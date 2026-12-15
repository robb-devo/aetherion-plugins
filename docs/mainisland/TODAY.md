# The main island today (mmo-r `world`): what is there and what hangs on it

State 2026-12-15, read from `main` 328931d (cloud session, Opus; no server reached). Every coordinate below comes from
the repository or from earlier surveys written down in it. **The live configs can differ** (NPCs moved with anchors,
pads in live config only). The survey (`survey/README.md`) brings the live truth; where it disagrees with this file,
the survey wins and this file is corrected.

## 1. The map

- OriginBuilds "1000x1000 Skyblock RPG Spawn" (a bought map), pasted 1:1 into mmo-r's `world` (no offset). Box
  x -526..458, z -616..364 (Hub `origin.yml` works in x -540..470, z -630..380). Ground y 57-64, the peak y 236
  (Skyreach), the underside y 13-39 with rock roots to about y -50. The world's floor is y -256 since the deep-world
  data pack (for the Mining Isle). The void kills at the bottom; a fall off the island kills (Robb: vanilla falls).
- It has a sea bay with a real harbour (Anker Harbour, NE). Ships, a lighthouse, open water lane x 306, z -548..-452
  (the arrival film sails through it).
- **Robb's verdict:** much too big, "teilweise wirklich unnötig groß", many needlessly huge buildings; the bought
  maps lack proportion. The new core is about **750 x 750** (his range 750 to 1000, he leans to 750).

### Districts (Hub `origin.yml`, 14; circles in the file)

| District | Anchor | What is really used there today |
|---|---|---|
| The Capital | 0.5 58 -61.5 (plaza), Ledger's Court 0.5 58 3.5 | **spawn and heart**: Miss Ledger (-1.5 58 -0.5), the market, Lucky Vince's casino (-5.5 60 74.5) with the wall map beside it (x 5..11, y 58..64, z 77), the Great Library, Fountain Square, Scholars' Hall with **Rook = the dungeon gate** (-151.5 58 27.5), Temper's forge (~52 60 113-116: the only smith, horseshoes and the first horse), Larder (15.5 58 108.5), Dust, Bench Cynic, Pim, Deed, Fenna, Odds Mulligan, Crystal Liquidator |
| Anker Harbour (NE) | 300.5 63 -380.5, harbour spawn 298.5 63 -400.5 | **arrival** of every Morningbell graduate (ship film, then the camera spirals to the capital), fishing NPCs (Tackle, Quill, Haul, Fishmonger, Dock Scaler ...), Egon (one line left), lumberjack line, the living bay (`OriginBay`: airship *Halcyon*, boats with rowers, buoys, crane) |
| Southwood (S) | 30.5 55 180.5 | **Mining strand M1**: the Shabby Mine (mouth 34.5 57 200.5, ore hall 46.5 54 226.5), Shaft Foreman (30 55 190), Quarry Broker (40.5 57 174.5), ore trolls in the mine, Surveyor (-78 50 266, the stamp), **mine pad** `origin_to_mining` (x 20..24, y 54, z 304..306) |
| Clucksworth Farmlands (SW) | -249.5 62 180.5 | **Farming strand FA1/FA2**: the Farmer (stable, first mount) and Harlow, Lark (pets, -225 58 149), Pet Scout, animal pens (no breeding), the bird-scare zone, **farm pad** `origin_to_farming` (x -296..-291, y 54, z 339..341, the map's old SW arch pad) |
| The Borderlands (E/SE) | 161.5 58 73.5 | **Combat strand K1-K7**, walled: Vex at the gate (161 58 73), Vex's yard (28 blocks, no monsters), Cinder's camp (141.5 62 118.5, the hook), the steel field (179.5 60 109.5), the rite altar + its arena (237.5 60 231.5, r 11.5 paved), the far waste (305.5 58 222.5, Sturdy and Brute), the **Sinkhole** (250.5 59 240.5) down into **the Crypt** (Crypt zone y <= 22, under the Borderlands), 8 patrol wrecks, 8 King's Road sites, Bonewatch glowcap. Monsters only on the ground table `borderlands-ground.bin` (inside the wall). Rite bosses: Hollow Lurker, McNugget, Bridge Troll, Skuldugery |
| The Colosseum (W) | -354.5 66 -124.5 | Proctor, Sphere Proctor, Tollkeeper, Moss; the boss pad (`ColosseumArena` -362.5 66 -110.5): T2 / Crypt vials and **the Pathwarden** (52,000 HP, gate to the Exile) |
| Exile crossing (SE, off the map's box) | Ferryman ~601 326, Veil Quay islet | `/exile` at Level 75 + Pathwarden (mmo-c) |
| Eastwood (E) | 349.5 66 -326.5 | the Timber Yard (Lumberjack, Timber Clerk), **forage pad** `origin_to_forage` (x 435..441, y 54..56, z -237..-231) |
| Ore Ridge (N, between harbour and mountain) | 139.5 110 -284.5 | Assayer (`ore_ledger`, 125.5 103 -295.5), Slag Poet; side jobs only since the mining road went straight down |
| Mount Skyreach (above the capital, y >= 92) | 4.5 165 -224.5, summit -5.5 200 -268.5 | updraft from the Mountain Gate (y 64 -> 158), Summit Glide back to the plaza, vista, camp `summit` |
| Whisperwood Wilds (NW) | -284.5 69 -499.5 | camp `whisperwood` (shrine), Tollkeeper/hermit seats, **fish pad** `origin_to_fishing` (~ -365.5 63 -488.5, live config only) |
| Bloomfield (N), Seawatch Point (NE), Glowcap Crags (W), The Meres (E) | | discovery only (landmarks, vistas, glowcaps, curiosities); no strand uses them |

### The Origin layer on top of the map (AetherionHub `origin/`, ~12,900 lines, all bound to this map)

Districts with cards and soundscapes, 39 to 54 landmarks, 10 vistas with floating labels, 8 glowcap waystones (fast
travel), the Seven Bells (real bell blocks), 2 updrafts, 4 scripted skyways and glides, 40 ambient emitters, 6
island moments (lantern festival, aurora, starfall, petal storm, harbour fog, rainbow), a wishing fountain, the living
bay, curiosities (`origin-explore.yml`, 20 of them) and tale chests (22; **dropped by Robb 2026-12-15**, not carried
over: he wants his own idea later, not a plain chest), signposts, 5 townsfolk (FancyNpcs, Hub
boards), softlight (invisible light blocks, recorded for undo), the edge rescue (fall below y -60 inside the
footprint within 30 s of standing on it puts you back; **this contradicts Robb's vanilla-fall rule** and must go or
be decided), the first-visit tour, `/origin` journal, `/summit` and `/whisperwood` camps, rewards per discovery.

Known debts of that layer against today's rules (for the Opus round, not for Fable): about 100 vanilla particle calls,
fireworks, a clickable chat line for the tour, chat lines in quiet mode, its own GUI journal next to the Journal's
Atlas. Every one of its coordinates points into the old map.

## 2. Everything that hangs on the main world

### Travel in and out

| What | Where it is set | Notes |
|---|---|---|
| Arrival film (Morningbell graduates) | Tutorial `main/FerryArrival` (`main.ferry.*` in config, defaults in code) | the cog sails in along x 306, z -548..-452, lands on the harbour quay (298.5 63 -400.5), then (Quests `FirstSteps`) the camera spirals down onto the capital spawn; last frame looks at Miss Ledger. Needs: open water lane, harbour, capital in view, Ledger at the spawn |
| Spawns / camps | Hub `config.yml` `spawns` (+ live `/hubadmin set`), `start-spawn: capital` on mmo-r | harbour (always open), capital, mines, ore_ridge, farm, forage_isle, borderlands, colosseum, eldervale, fishing_eldervale, summit, whisperwood. Walk-in unlocks by radius |
| Island pads (seated arc) | Hub `island-pads` (**live config is the truth**; the repo has mining + forage only) | arcs are searched against the terrain at start (boot log `pad <id>: arc N`); `MainlandNames` names each pad's spot ("Miner's Leap" ...). Quests `road-spots` / `QuestHint.SPOT_DEFAULTS` point the strand arrows at the pads |
| Exile | Ferryman, `/exile`, Core `ExileArrival` | the quay sits off the map's SE |
| Dungeons | Rook at the dungeon gate (`IsleCast` `rook` -> `dungeon_gate` -151.5 27.5); Dungeons `hub-portal` (disabled) | mmo-d. **mmo-d's `world` also has the Borderlands zone** (wrecks report 8/8 there): the survey checks whether mmo-d's world is a copy of mmo-r's |
| Private / guild islands | Guilds (mmo-i), by command | no place on the main island needed today |
| Lullveins | moved to mmo-m (2026-12-13) | nothing left in mmo-r's world |

### The skill isles around it (they stay where they are)

| Isle | Box in `world` | Landing / pads |
|---|---|---|
| Mining Isle (our pillar isle) | x -112..207, z 400..719, down to y -256 | landing slime 53 89 482; `mining_to_origin` 52..55, 89, 481..483 |
| Farming Isle "Brightwater Steps" | x -496..-113, z 416..783 | landing ~ -303.5 107 485.5 (pad from the north) |
| Fishing Isle "Skywater" | x -576..-209, z -1056..-705 | landing -380 90 -815.5 (pad slime -380 89 -804) |
| Forage Isle (Eldervale, still bought; Fable's next isle) | Foraging `config.yml` from x 500 (to 1070) | landing 479.5 74 -240.5; `forage_to_origin` 476..482, 71..74, -244..-238 |

The new main island must stay **outside every isle box** (with air between), keep the pads' arcs free, and put a pad
on its rim facing each isle. Today's pads lie 150 to 250 blocks from their isles; a smaller island makes some arcs
longer (the seated ride has no length limit in code, only the terrain search; check `IslandLaunchPads`).

### Quests (AetherionQuests)

- **NPCs**: about 60 quest and service NPCs in live `plugins/AetherionQuests/npcs.yml` + FancyNpcs bodies, ~35 more
  seated once by `isle/IsleCast` (40 seats with coordinates in code, grouped harbour / capital / southwood /
  clucksworth / colosseum / ridge / eastwood / borderlands / whisperwood). No vanilla villagers anywhere. Every NPC has
  a painted skin and talks in the bubble. Lists from the 2026-11-29 index (`MMO-R_INDEX_2026-11-29.md` in the project
  files) are older: the Craftsman and Orla Vane are gone, Egon's quest is gone.
- **Strands** (`listener/Strands.java`): Miss Ledger's desk picks a strand. Mining M1A..M1T run on the mainland
  (Foreman, mine, trolls, Surveyor, mine pad), M2+ on the Mining Isle. Farming FA1 (Farmer, Clucksworth) and FA2
  (Harlow, farm pad), then the isle. Foraging and Fishing: their NPC, then their pad. Combat (`FightRoad`): Ledger ->
  Vex at the gate -> K1..K7 inside the wall -> Crypt -> Proctor -> Colosseum -> Pathwarden. **Rule (Robb
  2026-12-09): a strand never points to another skill mid-way; a skill strand runs straight on its isle.**
- First steps (`FirstSteps`, `MountChain`, `HookChain`): Ledger welcomes after the film, Temper (iron, horseshoes,
  the Steppe Horse), Cinder (the hook from Borderlands silk and barbs).
- Waypoints: `QuestHint.SPOT_DEFAULTS` (farm_pad, fish_pad, forage_pad, mine_pad, mine_mouth, ore_hall,
  steel_field, waste_far, sinkhole, ...), overridable in config `road-spots`.
- Old quests on the mainland that still exist (side jobs): pantry_run (Larder), coal_audit (Assayer), stump_census
  (Timber Clerk), canopy_sample, scale_sample (Dock Scaler), bovine_brief (Sphere Proctor), guild_brick (Quarry
  Broker), pig_in_a_poke (Pet Scout), pocket_zoo (Lark), lesson_bones (Rook), signature quests.

### Items and Core

| System | Class | Bound to |
|---|---|---|
| Borderlands ground (monsters only inside the wall, 6 blocks off it, never in Vex's yard) | Items `world/BorderlandsGround` + `borderlands-ground.bin` (`tools/gen_borderlands_ground.py` floods from Cinder's camp over the top-down survey table) | the wall, Cinder's camp (141.5/118.5), probe 194/107 |
| Mob zones (Borderlands disk radii 40..150, Crypt y <= 22, surface max y 67) | `MobZoneService`, `NaturalSpawnGuard` (hostiles only in combat zones) | centre of the Borderlands |
| Rite altar, spirit catcher, rite tuning | `BorderlandsRiteService` (ALTAR 237.5 60 231.5), `SpiritCatcher`, Quests `RiteTuning` | the altar + the arena (`tools/borderforge/arena.py`, 1,245 cells laid into r.0.0) |
| Patrol wrecks (8) and King's Road (8 story sites) | `PatrolWrecks` (coords in code), `story-sites.json` `border` | inside the wall |
| Colosseum | `ColosseumArena` (pad -362.5 66 -110.5), `ColosseumGateService`, `ColosseumEscortService` | the ring |
| Crypt | `CryptDiscoverListener`, `CryptHologramService`, Crypt mobs | under the Sinkhole |
| Shabby Mine | `ShabbyMineGuard`, Quests `MineWay` (ore trolls) | the mine's zone |
| Animal pens, pet habitats (30 painted zones on the island), wildlife looks | `AnimalPens` (`animal-pens.yml`, Clucksworth Barn = 8 pens), `PetHabitatZoneService` (`pet-habitats.yml`: `strict-areas` + painted disks r 30/50/80/120), Aethermobs `PetHabitat` (block guessing outside strict areas), `PetBorderlands` (nether pets in `areas.yml` zones of type `borderlands`), `PetSpawnZones` (10 blocks pet-free around Ledger, Lark, Vex ...) | painted zones; `world.natural-animals: false` on mmo-r |
| Place plate (top right) | Items `AreaService`, `PlaceMap` (`places.yml` per server, `/place`), Hub `MainlandNames` (10 fixed circles + pad names) | names |
| Wall map by the casino | `WorldMapService`, `tools/gen_world_map.py` (from the top-down survey table) | the map picture is checked in; redraw after the swap |
| Building banners | `BuildingBanner*` | live placements |
| World props, seats, spin | Core `WorldDecor` (`world/decor.json`), `WorldSeats`, `PropSpin` | props are item displays on `turtle_scute` (codes used up to **8567**; new main-island props from **8600**, check `AetherionItems/tools/gui_icons.json` first) |
| Ambient birds, boss grounds (no animals in arenas), light pillars | Core `AmbientBirds`, `BossGrounds`, `LightPillar` | per place |
| Tree felling with notch | Foraging `ForagingListener` | the whole main world: a log with any leaves touching it is a tree (fellable once chopping is unlocked, regrows from a snapshot); logs without leaves are build logs and cannot be broken |
| Talk UI (dialog field, replies, quest card around the NPC) | Quests `talk/TalkUx`, `TalkChrome` | needs open air around every NPC (HANDOFF section 2b) |
| Test bosses (not part of the game) | AetherionGnomon (`/gnomon setarena`), SamuraiBoss | jars on mmo-r; an arena in the main world would be in their live config (the survey brings it) |
| Minimap sheets | `gen_minimap.py`, `minimaps.json` | only the isles have sheets; **the main island has none** |
| Journal Atlas | Origin book among the Atlas books | texts name the old places |

### Files that hold main-world coordinates in code (for the Opus rewiring)

Quests `isle/IsleCast.java` (40 seats), `isle/IsleRounds.java`, `isle/IsleErrands.java`, `ui/QuestHint.java`,
`ui/LumberjackHintParticles.java`; Items `world/ColosseumArena`, `BorderlandsGround`, `BorderlandsRiteService`,
`PatrolWrecks`, `menu/dev/DevWorldPages`, `DevBossPages`; Hub `origin/*` + `origin.yml` + `origin-explore.yml` +
`place/MainlandNames`; Aethermobs `pet/PetSpawnZones`; Tutorial `main/FerryArrival` (lane defaults); Dungeons config
`hub-portal`. Mining Isle's `tools/isle/survey.py` `yaml_hits` lists every live YAML line that names a spot in a box:
run it on the survey with the main box to get the live list.

## 3. What must keep working after the swap (the contract)

1. A graduate arrives by ship in a harbour with open water, sees the town, ends at the capital spawn facing Miss
   Ledger. Rejoin and respawn land in the capital.
2. Miss Ledger's desk sends to five strands; each start NPC stands where its strand begins, and each skill strand's
   first steps lead straight to its pad (Mining also needs a mine with ore trolls, the Foreman and the Surveyor).
3. Temper's forge (horseshoes, the first horse), Cinder (hook), the stable.
4. The Borderlands: a walled combat land with the gate (Vex), a safe yard, Cinder's camp, a field, the rite altar
   with its arena, a far waste, the Sinkhole into the Crypt, wrecks and story sites; monsters never outside the wall.
5. The Colosseum with the boss pad (T2, Crypt vials, the Pathwarden), then the crossing to the Exile.
6. The dungeon gate (Rook), the market and traders, the casino, the bank and economy NPCs, Larder, the wall map.
7. One pad per isle on the rim (Mining, Farming, Fishing, Forage), each arc clear, each pad named.
8. Camps (fast travel) for the places that matter, places named on the plate, a minimap sheet, an Atlas book.
   Wild pets in painted habitats across the island (the kinds the island offers today), animal pens in Clucksworth.
9. Fall damage vanilla; no fall rescue; no villagers; no vanilla particles; no chat or titles for game text.
10. Nothing of the old map left anywhere (Robb: no old trash; removed things go from code and server alike).
