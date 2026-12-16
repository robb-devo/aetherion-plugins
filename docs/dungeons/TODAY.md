# Dungeons today: what exists and what must keep working

State 2026-12-16 (cloud session, Opus, read-only scan of `main` 91a44ad, the live mmo-r survey of 2026-12-15 and the
Fable main-island branch `claude/mainisland` at fae441a). Widened the same day (scan of `main` e7adf7d) when Robb put
the whole dungeon experience into the Fable run: sections 7-12 describe monsters, bosses, gear, loot, the run's
screens and the links into the rest of the game. Nothing here is changed. Companion of `HANDOFF.md`.

Paths below are relative to `AetherionDungeons/src/main/java/de/aetherion/dungeons/` unless they start with a module.

## 1. Where dungeons live

| What | Where | Notes |
|---|---|---|
| Plugin | `AetherionDungeons` (~16k lines Java), loaded on **mmo-r** (`role: hub`, the gate) and **mmo-d** (`role: dungeon`, hub + instances) | `RemoteServerBridge` moves the party mmo-r -> mmo-d and back (Core's character transfer v6) |
| Gate on mmo-r | `hub-portal` in Dungeons `config.yml`: a radius trigger (live: on, `world` -1 67 -204, radius 12) at an old capital **nether portal**; `/dhub` from anywhere | Rook (Quests `IsleCast` `rook`, quest `lesson_bones`, not enforced) stands at the gate |
| **New gate (main island, branch `claude/mainisland`)** | the **Deepgate** in the Scholars' Hall's gate tower (`AetherionHub/tools/mainisle/civic.py` `library()`): a tall arch, a vestibule, five deepslate stairs going **down** behind a raised grille into black; marks `stage rook` (in front, facing south) and `deepgate` (the bottom of the stairs) | Fable's docstring: "the Deepgate, the way down to the dungeons, where Rook keeps watch". Opus rewires `hub-portal` onto it after the main-island run |
| Hub on mmo-d | mmo-d's `world`, arrival `dungeon-hub.arrival` (repo default -1 49 -15); a **return portal** (`return-portal`, radius 8, repo default -1 48 -27) that `hub/DungeonHubService` finds by searching for the **largest obsidian nether-portal frame** nearby and lighting it | Robb 2026-12-16: "nur so eine kleine fliegende Insel, die null passt". The world is **not** a copy of mmo-r's (survey 2026-12-15: different region hashes), it spans regions -2..2 x -5..2 and still carries old capital pieces (`DungeonHubService.cleanupClutter` removes AH / casino / Vince leftovers every two minutes) and a Borderlands zone (the mmo-r TODAY.md noted wrecks reporting 8/8 there) |
| Hub NPCs | **Dungeon Keeper** (`npc/DungeonKeeperService`, FancyNpcs `ae_dungeon_keeper`, painted skin `skins/cast/dungeon_keeper.png`, spot in `plugins/AetherionDungeons/npcs.yml` `keeper.*`, placed with an admin anchor item) opens `menu/DungeonMenu` (Floor 1/2/3). **Dungeon Scribe** (`npc/DungeonGuideService`, `ae_dungeon_guide`, skin `dungeon_scribe.png`, `guide-npc.yml`) gives a tip and `menu/DungeonGuideGUI` | both placed by hand with anchors; no fixed spots in code |
| Instances | worlds `aedun_*` on mmo-d: void, never saved, `FLOOR_Y` 64, midnight, no mob spawning, no fire tick, random tick 0, keep inventory, hard | `InstanceManager.createSlimVoidWorld` |
| Limits | `instances.max-runs` 3 parallel runs; party up to 4 (leader starts); scaling +40 % mob HP and +12 % mob damage per extra player (`PrototypeDungeonBuilder.applyPartyScale`) | |

## 2. Floor 1, the Warden's Prison (the room system)

The only floor built from rooms. `instance/FloorOnePool` plans, `instance/LerfingTestBuilder.pooledSteps` builds,
`instance/DungeonWarmPool` pre-builds two worlds ahead (`instances.prebuilt-floor1: 2`, **one room template per
tick**, so no build step holds the server long; the on-the-spot fallback freezes ~1.0-1.6 s, bench 2026-11-27).

### The pool format (`AetherionDungeons/src/main/resources/structures/floor1/pool.yml`, version 2)

```yaml
templates:
  f1_armory:
    file: f1_armory.nbt        # vanilla structure NBT, square, floor at local y = 0
    title: "Turnkey Armory"    # shown on the HUD and the map
    class: SMALL               # LOBBY | SMALL | MEDIUM | LARGE | HUGE | BOSS
    size: 25                   # square side (x = z)
    height: 13
    weight: 3                  # pick weight
    doors: [MINZ, MAXX, MAXZ, MINX]   # wired door mouths (centre of each side); N, E, S, W
    loot: [12, 12]             # where the room's cache appears (local x, z)
    pads: [[17, 7], [9, 3], [20, 3, 5]]   # mob spawn pads (x, z) or (x, z, dy above the floor)
```

A data-folder copy of `structures/floor1/pool.yml` or `<id>.nbt` extends or overrides the jar pool; `disabled: true`
drops a template. Local coordinates: x east, z south.

### The planner (`FloorOnePool.planWith`, deterministic per seed, the seed is logged)

- Lobby -> a spine of combat rooms (straight, or turning east/west for one chamber with `turn-chance` 0.28) -> boss
  -> exit alcove behind the boss; plus side branches off the spine (`branches` 2).
- `rooms-per-run` 7 (4..12), `min-large` 1, `max-huge` 1, no template twice in a run, rotated in quarter turns so its
  doors face the links. Gap between rooms 7..11 blocks (`GAP_MIN`, `GAP_MAX`).
- Needs at least 1 LOBBY, 1 BOSS and 4 combat templates, else it falls back to the old fixed layout.

### What the build does around the templates (`LerfingTestBuilder`)

- **Corridors are built at runtime**, not from templates: a plain box 5 wide inside (7 with walls), `HALL_H` 5 high,
  floor/wall/ceiling from the floor's `TemplateStyle` materials, a light block every 3 blocks.
- `sealGaps`: every air/barrier/jigsaw hole in a room's rim up to `WALL_H` 6 is filled with the style's wall (unused
  doors become wall), so a template's unused door mouths must read fine when closed.
- **Door mouths: 5 wide x 4 high at the centre of a side** (`DungeonGateFx.forEachCell`: x/z +-2, y 1..4 above the
  floor). Gates are barrier blocks plus **red stained glass block displays**, which turn lime and glow on release.
- Exit alcove behind the boss room (punched through its south wall), the exit portal, and the **Gate Warden** (ready
  NPC, FancyNpcs `ae_dgn_warden_*`, skin `dungeon_gate_warden.png`) 2 blocks east of the lobby centre; party spawn
  at the lobby centre.

### The run (`InstanceManager`)

Everyone clicks the Gate Warden (ready) -> the first chamber unlocks -> its mobs spawn on the pads -> when no mob of
the room is left it is cleared: the room's **Reliquary** cache appears at the loot anchor (`DungeonLootFx` +
`DungeonChestProps`: display-built chest around the vanilla CHEST claim block), neighbours unlock (gates open) ->
all chambers clear -> the boss is released at the **boss room's centre** (BossEngine) -> victory chest -> 60 s, close.
A map item (slot 9, `map/DungeonFloorMapRenderer`) draws the rooms; `DungeonProgressHud` shows progress.

Mobs (`PrototypeDungeonBuilder`): vanilla bodies with labels: Walker (zombie), Archer (skeleton; stray on F2), Brute
(husk), Chamber Warden mini-boss (wither skeleton, glowing). Floor 3 walkers are endermen. No own monster bodies yet
(PROJECT_STATE, monsterforge: "dungeons later").

### The 23 rooms of today (made by an earlier Opus session with `gen2/build2.py`, which is in neither the repo nor the PC's `IdeaProjects`)

| class | rooms (title) |
|---|---|
| LOBBY 25 | f1_gatehouse (The Intake Gate) |
| SMALL 25 | armory (Turnkey Armory), infirmary (Plague Infirmary), interrogation (The Question Room), kitchen (Gruel Kitchen), ossuary (The Ossuary), sculk_breach (The Sculk Breach), shackle_hall (Shackle Gallery), solitary (Solitary Row), watch_post (The Watchtower) |
| MEDIUM 31 | cell_block (Cell Block D), forge (The Chain Forge), guard_hall (Guard Barracks), mess_hall (Mess Hall), ruined_chapel (Chapel of Silence), warden_archive (The Warden's Archive) |
| LARGE 41 | chain_vault (The Chain Vault), collapsed_wing (The Collapsed Wing), execution_yard (The Execution Yard), old_cistern (The Drowned Cistern) |
| HUGE 51 | listening_hall (The Listening Hall), panopticon (The Panopticon) |
| BOSS 45 | warden_throne (The Warden's Throne), doors north and south only |

Material: stone and deepslate bricks, tuff, blackstone, spruce/dark oak, iron bars, chains. **Against today's rules**
(block audit of the NBTs, 2026-12-16; Robb's rules in `HANDOFF.md` section 7):

| room | size | beds | vanilla light | fire/lava/magma | containers | work blocks | sculk | water | light blocks |
|---|---|---|---|---|---|---|---|---|---|
| f1_armory | 25x13x25 | 0 | 12 | 0 | 19 | 18 | 0 | 0 | 25 |
| f1_cell_block | 31x15x31 | 32 | 67 | 0 | 0 | 16 | 0 | 0 | 0 |
| f1_chain_vault | 41x18x41 | 0 | 21 | 30 | 0 | 8 | 0 | 0 | 73 |
| f1_collapsed_wing | 41x17x41 | 4 | 12 | 1 | 1 | 1 | 0 | 0 | 76 |
| f1_execution_yard | 41x20x41 | 0 | 65 | 8 | 0 | 0 | 0 | 0 | 106 |
| f1_forge | 31x15x31 | 0 | 4 | 50 | 6 | 12 | 0 | 0 | 0 |
| f1_gatehouse | 25x13x25 | 0 | 29 | 4 | 6 | 5 | 16 | 0 | 0 |
| f1_guard_hall | 31x15x31 | 37 | 20 | 1 | 12 | 1 | 0 | 0 | 49 |
| f1_infirmary | 25x12x25 | 48 | 34 | 0 | 0 | 7 | 0 | 0 | 25 |
| f1_interrogation | 25x13x25 | 0 | 25 | 1 | 6 | 5 | 3 | 0 | 25 |
| f1_kitchen | 25x13x25 | 0 | 13 | 5 | 30 | 14 | 0 | 0 | 0 |
| f1_listening_hall | 51x21x51 | 0 | 106 | 16 | 0 | 0 | 771 | 0 | 127 |
| f1_mess_hall | 31x14x31 | 0 | 108 | 0 | 15 | 2 | 0 | 0 | 49 |
| f1_old_cistern | 41x17x41 | 0 | 56 | 0 | 0 | 0 | 0 | 448 | 81 |
| f1_ossuary | 25x12x25 | 0 | 53 | 4 | 0 | 0 | 0 | 0 | 25 |
| f1_panopticon | 51x20x51 | 70 | 157 | 4 | 0 | 38 | 0 | 0 | 0 |
| f1_ruined_chapel | 31x17x31 | 0 | 150 | 0 | 0 | 0 | 0 | 0 | 49 |
| f1_sculk_breach | 25x13x25 | 0 | 23 | 0 | 0 | 0 | 153 | 0 | 25 |
| f1_shackle_hall | 25x14x25 | 0 | 14 | 0 | 0 | 2 | 0 | 0 | 25 |
| f1_solitary | 25x12x25 | 14 | 22 | 1 | 3 | 2 | 0 | 0 | 25 |
| f1_warden_archive | 31x16x31 | 0 | 49 | 0 | 0 | 5 | 0 | 0 | 45 |
| f1_warden_throne | 45x22x45 | 0 | 36 | 10 | 0 | 0 | 344 | 0 | 84 |
| f1_watch_post | 25x15x25 | 0 | 10 | 5 | 6 | 4 | 0 | 0 | 25 |
| **all 23** | | **205** | **1086** | **140** | **104** | **140** | **1287** | **448** | **939** |

Vanilla light = lanterns, torches, soul lanterns/torches, sea lanterns, shroomlight, froglights, glowstone, candles.
Sculk includes 23 shriekers, 19 catalysts and 18 sensors. Containers = barrels, furnaces, blast furnaces, a chest.
Work blocks = anvils, grindstones, cauldrons, lecterns. Furniture (tables, benches, bunks, shelves) is built from
blocks (slabs, stairs, fences, trapdoors). No room has a single prop. The script that made this table:
`python3 -I <script> *.nbt` with the Morningbell toolkit's `nbt.py` (`AetherionTutorial/tools/isle/nbt.py`,
`nbt.plain(nbt.read(path)[1])` gives `palette`, `blocks`, `size`).

## 3. Floor 2, Frostbound, and Floor 3, Throne of Ashes (not ours, not rooms)

| | Floor 2 · Frostbound | Floor 3 · Throne of Ashes |
|---|---|---|
| Map | `structures/endless/dungeon1-endlessxl.schem`, a **downloaded** WorldEdit schematic (226 x 118 x 218, made 2024-09 with FAWE; source and licence unknown), pasted once into the base world `aedun_xl_base` | a whole **downloaded** world `aedun_f3_ashes` that exists only on the server (not in the repo); "Multiverse mark on mmo-c" in the code |
| Code | `instance/EndlessSchemBuilder`, `instance/EndlessEncounter` | `instance/AshesEncounter` |
| Flow | spawn 0 64 0 -> kill 75 % of up to 72 trash (boss bar) -> a red glass gate at x 5..7, y 130..138, z -138 -> boss | spawn 0 100 0 -> kill 75 % of up to 64 trash -> a barrier wall at x 194, y 96..102, z -74..-68 drops -> boss in an open arena x 206..288, z -111..-31 |
| Boss | `dungeon_frostbound`: a **snow golem with a pumpkin**, scale 2.85, 90,000 HP, attack 200, **leash radius 38** (the menu calls him "snowman") | `dungeon_aetherion`: the 79-piece dragon from the boss overhaul (flies: WAKE, TAKEOFF, SWEEP, BREATH ...), 115,000 HP, attack 240, **leash radius 54**, at 266 96 -71; elites `ashen_chainwarden` (16,000 HP) and `cinder_herald` (12,000 HP) mid-clear. **The same template is the Exile finale's boss** (`ashen_void`, mmo-c) |
| Parallel runs | the base world is copied off-thread as a spare for the next party | same |

Floor 1's boss is `dungeon_sentinel` ("Prototype Sentinel"): a husk in iron armour, scale 1.85, 5,800 HP, **leash
radius 28**. Only Aetherion has its own model; Sentinel and Frostbound are vanilla bodies.

Also in the repo and retired when the new floors land: `structures/lerfing/` + `lerfing-template/` (Lerfing's
Patreon dungeon datapack, a third-party pack in a public repository), `instance/LerfingTestBuilder`'s legacy
non-pooled build and `DungeonLayout.generate`'s old procedural box rooms (`PrototypeDungeonBuilder.build`).

## 4. Loot, progress, items (in scope since Robb widened the run)

Short form; the details are in sections 7-12.

- Reliquary caches per cleared room, a victory chest after the boss, a Sovereign's Reliquary on Floor 3
  (`DungeonLootFx`, `DungeonChestProps`); rolls: schematics, vestige armour, boosters, Dungeon Cores I/II/III, relics,
  boss items (`bridge/ItemLootBridge`). Table in section 10.
- The Dungeon skill and its tree; the Codex's Boss Journal has a dungeon filter; dungeon gear keeps part of its stats
  outside (Items `dungeon/`). Section 9.

## 5. Systems a new hub or new floors touch

| System | Contract |
|---|---|
| Transfer | `bridge/RemoteServerBridge` + Core `CharacterHost`: the party leaves mmo-r through the gate, arrives at `dungeon-hub.arrival` on mmo-d; the return trigger sends it back to `return-portal.arrival` on mmo-r. Any new hub only needs an arrival spot and a return trigger box |
| Keeper menu | `menu/DungeonMenu` (Floor 1/2/3 buttons, recommendations in lore, the leader starts) -> `InstanceManager.enterPrototype(player, bossOnly, floor)`. The menu texts change when F2/F3 change (Opus) |
| Props | Core `world/WorldDecor` reads `decor.json` from a world's folder when the world loads: `{"props":[{"item":"minecraft:turtle_scute","cmd":9001,"x":..,"y":..,"z":..,"yaw":..,"scale":1.0,"lift":0.5}]}`; light and collision are real blocks the generator places (light block in a lamp, barriers under a counter). Turning props: `PropSpin`. **Instance worlds are made on the fly**, so room props need a small hook (a props list per template, rotated with the room and handed to WorldDecor, or `decor.json` written before the world loads): Opus |
| Prop codes | item displays on `turtle_scute`; main uses up to **8567**; the main island takes **8600+**, the Foraging handoff **9400-9599**; **dungeons: 9000-9399**. Check `AetherionItems/tools/gui_icons.json` on `main` and on open branches first |
| Prop pipeline | `AetherionItems/tools/gen_world_props.py` (families in their own modules, e.g. the farm's `farm_props.py`, the fish's `fish_props.py`), served through `AetherionItems/tools/build_served_pack.py` COPY |
| Talk UI | NPC stages as in `docs/mainisland/HANDOFF.md` section 2b (about 7 wide by 4 high of open air on the player's side, 3-5 blocks of free floor, ceiling at least 4 above the NPC's feet) |
| Boss arenas | BossEngine leash: Sentinel 28, Frostbound 38, Aetherion 54 (the boss is teleported back beyond it); Aetherion flies, its arena needs open height. `Core BossGrounds` keeps arenas free of wild animals and pets |
| Measuring | `DungeonRunMetrics` (`/dungeon metrics`, `run-metrics.csv`), `/dungeon bench <player> <1\|2\|3>` (console bench with a test player). Bench 2026-11-27: Floor 1 pre-built 0 ms, on-the-spot 969-1584 ms, ~300 entities and ~310 chunks at most |

## 6. Rules the current dungeon code still breaks (the overhaul removes them)

Chat lines for run status (~50 `sendMessage` in `InstanceManager` alone: "cleared", "a cache unseals", "a seal
turns green", "Another chamber is still open"), glowing outlines on the gate panes and the mini-boss (seen through
walls), a vanilla nether portal (purple swirl) as the mmo-d return gate and the mmo-r gate, red/lime stained glass as
the gate look, the menu's "snowman" and "Schematic dungeon" lines. (`Vfx.particle` and `HudStage.title` are already
our own effects and caption plate, not vanilla.) Since the run now covers the whole dungeon, Fable removes them as
it rebuilds each part; whatever is left goes into `OPUS.md`. More of them in sections 7-11 (vanilla particles at the
loot reveal, HP in name tags, the slot-9 vanilla map, the "Cache pays out" chat line).

## 7. Monsters today

Vanilla bodies with a name tag; the overworld's own monster bodies (Items `world/MonsterLooks`, 15 kinds, bossforge
`monsters.py`) do not reach mmo-d's dungeon mobs (PROJECT_STATE: "dungeons later"). Spawned on the room's pads when a
room unlocks (Floor 1) or in waves over the map (Floors 2 and 3), numbers per floor in
`instance/PrototypeDungeonBuilder` (`hp(f1, f2, f3)`, `dmg(f1, f2, f3)`), times the party scale (+40 % HP, +12 %
damage per extra player):

| Kind (body) | Floor 1 HP / hit | Floor 2 | Floor 3 |
|---|---|---|---|
| Walker (zombie; endermen "Void Walker" on Floor 3) | 750 / 46 | 12,000 / 420 | 8,200 / 330 |
| Archer (skeleton; stray on Floor 2) | 480 / 40 | 9,000 / 340 | 5,800 / 265 |
| Brute (husk) | 1,200 / 64 | 24,000 / 580 | 13,500 / 400 |
| Room Warden, mini-boss (wither skeleton x 1.45) | 3,400 / 78 | 42,000 / 680 | 21,000 / 460 |
| Floor 3 extra: wither skeletons, piglin brutes (`AshesEncounter`) | | | |

- Names: `§8Dungeon Walker`, `§bPacked Archer`, `§6Chamber Warden` ... with the HP written into the name
  (`label §c<hp>§7/§c<max>`), shown above the head through walls' corners; no tier colour, no "what it does".
  The overworld's nameplate (a text display: tier colour, name, HP, ⚔ / ➶ / ✹ / ☠ / ✦ for what it does) is in Items
  `world/WildlifeLooks`.
- Floor 2 trash is stronger per mob than Floor 3 trash (table above): the numbers were never set against a curve.
- Damage goes into a PDC HP pool (`aetherion_boss_hit` metadata for the damage numbers), not vanilla health.
- Dungeon monsters drop nothing; the chests are the loot (`bridge/SkillTreeBridge` says so). Every kill gives XP to
  the dungeon gear a player wears (Items `dungeon/DungeonGearListener.onDungeonKill`; "boss" = 2,500 HP or more).

## 8. Bosses today

| Floor | Template (BossEngine `bosses/`) | Body | Numbers (repo) | Fight code |
|---|---|---|---|---|
| 1 | `dungeon_sentinel` "Prototype Sentinel" | vanilla husk in iron, scale 1.85 | 5,800 HP, attack 72, leash 28 | YAML skills (slam leap, minion husks, aura, dialog), `RiteDirector`/`SignatureDirector` entries, `CombatTheatrics` slam/ring/meteor |
| 2 | `dungeon_frostbound` "The Frostbound" | vanilla **snow golem with a pumpkin**, scale 2.85 | 90,000 HP, attack 200 (260 / 300 later), leash 38 | `FrostboundDirector`, YAML slam leaps |
| 3 | `dungeon_aetherion` "✦✦✦ Aetherion" | the modelled dragon of the Exile kit (`bossforge/exile_kits.py` `aetherion`) | 115,000 HP, attack 240, leash 54; combat curve reference 290 (T7) | `AshenSovereignDirector`; **the same template is the Exile finale** (`ashen_void`, Great Doors rite in `instance/rite/ExileRites`) |
| 3 elites | `ashen_chainwarden`, `cinder_herald` | vanilla wither skeleton, blaze | 16,000 / 12,000 HP ("placeholder numbers" in their headers) | `AshesEliteDirector` (shackle, lockdown, sweep; ember bolt, cinder rain, burned sky, ember lance) |

- The damage rule of 2026-12-09 ("gear decides", Robb; `BossHits.byGear`, a reference health per boss in
  `combat/BossDamage`) covers only `dungeon_aetherion` among these; Sentinel, Frostbound and the elites still hit
  with the old rule (a share of the player's own health). `combat/BossCurve` (tier, health, strength per boss) has no
  dungeon entries.
- None of them has the full package the rite and Exile bosses got in the boss rounds (own body, rite or arrival,
  every attack with its tell in own models, turning point, end, own bar plate, `FightSky`, recorded sounds): the
  dungeon bosses were left out on purpose each time ("Exile/dungeon bosses untouched").
- The boss bar plates: `hud/BossBarHud` maps only `dungeon_aetherion` to a plate (`AETHERION`).

## 9. Gear, items and progression today

**Where dungeons sit.** No gate: anyone who walks through the gate (or types `/dhub`) and leads a party can start any
floor; the menu only recommends ("Floor 1 Early – Mid", "Floor 2 Late (Account 75+, T4 gear)", "Floor 3 End (T5 /
boss sets)"). `docs/COMBAT_CURVE.md` (2026-12-15, an Opus decision, not Robb's word) reserves **T7** for the dungeons
and sketches them at T6 entry; the Aetherion set sits on T7 today (x1.46 Combat V).
Robb answered on 2026-12-16 (15:45 CET): the dungeons are their own branch with **their own progression**, entered
with about T1-T2 gear (`HANDOFF.md` A12, section 0b), so that T6/T7 sketch is void and gets rewritten.

**The dungeon gear** (Items `dungeon/`, `item/DungeonCore*`):

| Piece of the loop | Today |
|---|---|
| Callings (party roles carried by armour) | Tank "Bulwark", Assassin "Shade", Soldier "Vanguard", Healer "Sanctuary", Shaman "Spiritbind" (`DungeonCalling`), each with a set bonus / ability in the tooltip |
| Tiers | T1 = Floor 1 native (rare), T2 (epic, x1.60), T3 (legendary, x2.25) (`DungeonGearTier`); T2 exists only for Tank, Soldier, Assassin, T3 only for Assassin, Healer, Shaman |
| Vestige armour | Floor 1 drops an unattuned piece; right-click opens `DungeonAttuneMenu` ("Who were you in here?") to bind it to a calling; a run never repeats a slot for one player |
| Relics | Floors 2 and 3 drop unidentified T2 / T3 relics; right-click -> `DungeonIdentifyMenu` (one in five is a weapon) |
| Weapon schematics | Floor 1 drops "Armory Requisition" schematics; right-click -> identify a dungeon weapon (`DungeonWeaponKind`: sword "Edge", bow "String", wand, mace "Maul", staff) |
| Prison look | Floor 1 gear has its own names, a line of story and prison armour trims; one drop in eight is "Warden-Marked" (`WardenPrisonLook`) |
| Power inside vs outside | full power inside a dungeon; outside, Floor 1 gear keeps 38 % of its stats, T2 60 %, T3 70 % (`DungeonArmor`, `DungeonGearTier`) |
| Gear level | kills level the worn dungeon pieces, +1 % per level inside; cap 25 per core grade, 100 at most (`DungeonGearProgress`) |
| Dungeon Cores | I / II / III (Floor 1 / 2 / 3); infused in order on the **vanilla anvil** (`listener/AnvilBoosterListener.tryDungeonCoreInfuse`, the recoloured vanilla screen); inside multipliers 1.08 / 1.22 / 1.40; also infusable: boss uniques, the Borderlands and Colosseum boss weapons and the four Exile sets; Robb is rethinking this anvil (UI pass 0d, "second anvil" parked) |
| Tooltip | the dungeon value is appended to each stat line, Hypixel style: `⚔ Damage: +10 §d(+32)` (`DungeonArmor`), within `docs/ITEM_TOOLTIP_SPEC.md`'s stat block |
| Boss items in the tables | `warped_blade`, `aetherblade`, `bridged_axe`; the Aetherion set (3 % on Floor 3's victory chest) |

**Item looks.** Dungeon armour is vanilla leather / netherite / ender-eye / nether-star materials with custom model
data and trims (icons redrawn 16 x 16 in round armourpixel, Robb liked it; the 16 x 16 tool and item redraw was
rejected and reverted). Weapons are flat item icons; the 3-D tool families (pickaxe, sword, axe, scythe, rod;
`BossEngine/tools/bossforge/tools3d.py`, live since 2026-12-13) do not include dungeon weapons.

**The Dungeon skill** (sixth levelled skill, `AetherSkill.Category.DUNGEON`) with its tree (branches Bosses, Survive,
Loot, Delve; chest nodes `dungeon_chest_sight`, `dungeon_extra_loot`, `dungeon_double_chest`, `dungeon_rare_finds`,
`dungeon_boss_loot` read by `bridge/SkillTreeBridge`; every Dungeon level adds +0.2 Defense inside a dungeon,
`SkillTrees.levelBonus`).

## 10. Loot today

- **Reliquary** = a chest prop (`DungeonChestProps`: Delver's for rooms, Warden's for the boss, Sovereign's on
  Floor 3) that lands, then a real **CHEST block** with PDC under it, a spinning item display above it cycling through
  the table's items, and a text label ("Delver's Reliquary / Right-click to loot · one item each").
- Opening: each party member rolls **one item of their own** (no stealing, no sharing); a 22-27 step spin with
  `UI_BUTTON_CLICK`, a burst of vanilla particles (totem, end rod, happy villager, crit, wax, cloud through
  `Vfx.particle`) and a vanilla sound by kind, then the item goes into the bag and a **chat line** "Cache pays out:
  ...". Tree extras (Double Chest, Extra Loot, Boss Loot) arrive as Feed notes.
- Tables (`DungeonLootFx.rollCombat`, `rollVictory`):

| Roll | Room cache, Floor 1 | Room cache, Floors 2 / 3 | Victory chest, Floor 1 | Victory chest, Floors 2 / 3 |
|---|---|---|---|---|
| Compacted / Compressed material | 2 % / 16 % | 2 % / 28 % | 2 % / 16 % | 2 % / 16 % |
| Booster | 26 % | 48 % | 16 % | 36 % |
| Dungeon weapon schematic | 22 % | | 18 % | |
| Vestige armour | 34 % | | 24 % | |
| Dungeon Core of the floor | | 18 % | 14 % (Core I) | 26 % |
| Unidentified relic | | 4 % | 2 % (a T2 preview) | 12 % |
| Boss item | | | 8 % | 8 % (5 % on Floor 3) |
| Aetherion armour piece | | | | 3 % (Floor 3 only) |

## 11. The run on screen today

| Moment | Today |
|---|---|
| Choosing a floor | Keeper's menu `menu/DungeonMenu` (on the menu kit since the UI pass, English only, `§` colour codes, lines like "Kill trash → red gate → snowman", "Schematic dungeon") |
| Briefing | the Scribe says one line through `Spoken.line`, then `menu/DungeonGuideGUI` (six topics) |
| Arrival in the run | a chat line "Floor 1 · Prison — talk to the Gate Warden to ready up"; a wall **sign** "Ready Check / Talk to the Gate Warden" |
| Ready check | the Gate Warden (FancyNpcs body) counts the party: "X is ready. 2/4" as a spoken line |
| Progress | a boss bar through Core `HudTop` (Goal zone): "Dungeon · 3/7 chambers", purple, segmented |
| Map | a **vanilla filled map in hotbar slot 9** (`map/DungeonFloorMapRenderer`: rooms coloured by state) and `menu/DungeonMapGUI` |
| Room states | chat lines ("cleared", "a cache unseals", "a seal turns green", "Another chamber is still open"), glass gates that turn lime |
| Death | keep inventory and level, respawn at the run's spawn (the lobby); no penalty, no count, no revive |
| Boss down | a caption plate (`HudStage.title`) "60s until the instance closes" plus the same in chat; an exit portal with a sign "Exit / Walk in to return home" |
| Afterwards | nothing is kept about the run (no time, no grade, no record); `DungeonRunMetrics` logs build and tick numbers for staff |
| Party | Core's `PartyAccess` (`/party`), read by `bridge/PartyBridge`; the leader starts, up to 4 |

## 12. Links into the rest of the game (keep working or re-point on purpose)

| Link | Where |
|---|---|
| Rook's lesson `lesson_bones` ("I need ten bones before I take anyone down there"; not enforced) and his place at the gate; on the new main island his stage is in front of the Deepgate | Quests `QuestRegistry`, `DialogManager`, `IsleCast`; main island `civic.py` |
| Every T5 gathering tool needs a **Dungeon Core I** | Items `recipe/RecipeRegistry` (T5 ladder) |
| The Aetherion Summons (Exile finale key) needs a **Dungeon Core III** | `RecipeRegistry` `aetherion_summons` |
| `combat_sword_5` needs a `warped_blade` (also a dungeon boss-item roll) | `RecipeRegistry` |
| `dungeon_aetherion` is also the Exile finale (Great Doors, `ashen_void` on mmo-c) | BossEngine, Core `exile/ExileDoors` |
| The Boss Journal (Codex) lists dungeon bosses with kills and loot preview (filter "dungeon") | Items `codex/DungeonJournalGUI` |
| The Path ladder counts the Dungeon skill among the six for "Master" | Items `progress/PathLadder` |
| The combat curve's T7 and its tests | `docs/COMBAT_CURVE.md`, Items `CombatCurveTest`, BossEngine `CombatCurveReportTest` |
| The sound list (ElevenLabs) | `/mnt/project-files/sounds/SOUND_LIST_2026-12-13.md`, `sounds_manifest.json`: four dungeon rows so far, all "nice to have" (`dungeon.vault_open`, `dungeon.gate`, `boss.frostbound`, `boss.sentinel`) |
