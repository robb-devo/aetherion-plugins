# Dungeons: references, scale and licences

State 2026-12-16 (Opus prep). A starting point for Fable's own research in step 0 of `HANDOFF.md`, not a substitute.
References are for understanding what works; we never copy another game's rooms, names or look (Lullvane builds
its own).

## 1. How the good room-based dungeons work

- **Handcrafted rooms, generated layout.** Spelunky, The Binding of Isaac, Enter the Gungeon, Hades and Hypixel's
  Catacombs all stitch hand-made rooms into a new layout per run. The rooms carry the quality; the layout carries the
  variety. That is exactly our Floor 1 system (`TODAY.md` section 2), so the work is in the rooms and in the joints
  between them (corridors, doors, gates), not in a new planner.
- **A room reads from its door.** The first look through the mouth shows the room's idea (a silhouette, a focal
  point, a light source, a drop or a rise) and where the fight will happen. Cover, height changes and one or two
  props big enough to fight around make a room play differently from the one before.
- **Rooms have roles**: entrance (safe), ordinary fights of three sizes, a mini-boss room, an optional side room
  that pays for the detour (our branches), and the boss arena. Hypixel adds puzzle, trap, healing ("fairy") and a
  "blood room" that releases the waves before the boss; Wynncraft gives every dungeon one theme and one gimmick and
  mixes combat with short parkour or mechanic stages.
- **Floors escalate in identity, not only in numbers.** Each floor has its own palette, light colour, sound and
  vertical language; the player knows which floor a screenshot shows. Floors also grow: Hypixel's maps go from 4 x 4
  units (Entrance) and 4 x 5 (F1) to 5 x 5 (F2, F3) and 6 x 6 (F6, F7) (Hypixel SkyBlock wiki, "Catacombs/Floors").
- **Pacing**: calm joint -> fight -> reward -> calm joint. Corridors are breathing space with a little story (a
  collapsed cell, a body under a sheet, frost creeping in), not empty tubes.
- **Rotation-proof rooms.** A room that is turned in four ways must read in all of them: no lighting that only works
  from one side, no orientation-bound details that look wrong turned.

Sources: [Hypixel SkyBlock wiki, Catacombs/Floors](https://hypixelskyblock.minecraft.wiki/w/Catacombs/Floors),
[Dungeon Puzzle Rooms](https://hypixelskyblock.minecraft.wiki/w/Dungeon_Puzzle_Rooms),
[Wynncraft wiki, Dungeon](https://wynncraft.wiki.gg/wiki/Dungeon),
[Rooms and Mazes (Bob Nystrom)](https://journal.stuffwithstuff.com/2014/12/21/rooms-and-mazes),
[Handcrafted and procedural hybrids](https://saschb2b.github.io/game-mechanics/concepts/handcrafted-pcg-hybrid),
[Unexplored's cyclic generation](https://gamedeveloper.com/design/unexplored-s-secret-cyclic-dungeon-generation-).

## 2. Scale for our dungeons

| Thing | Number | Where from |
|---|---|---|
| Room classes | 25 / 31 / 41 / 51 square, boss 45 (Floor 1 today) | `structures/floor1/pool.yml` |
| Gap between rooms | 7 to 11 blocks today (corridor length) | `FloorOnePool.GAP_MIN/MAX` |
| Door mouth | 5 wide x 4 high at a side's centre; corridors 5 wide, 5 high inside | `DungeonGateFx`, `LerfingTestBuilder.HALL_H` |
| Mob heights | walker/archer ~2, brute ~2.5 (scale 1.25), Chamber Warden ~3.5 (wither skeleton x 1.45) | `PrototypeDungeonBuilder` |
| Bosses | Sentinel ~3.7 tall (husk x 1.85), leash 28; Frostbound ~5.4 tall (snow golem x 2.85), leash 38; Aetherion a 79-piece flying dragon, leash 54 | BossEngine `bosses/dungeon_*.yml` |
| Party | up to 4 players; a room must hold 4 players and up to ~15 mobs without crowding | `DungeonMenu`, pool pads |
| Run length | Floor 1 bench runs 90-170 s for a bot that kills on command; real parties several minutes | `run-metrics-bench-20261127.csv` (Robb's PC, aetherion-ops) |
| Hub | Robb: "klein" (a small floating isle, a small cellar or whatever) | Robb 2026-12-16 |

## 3. Look and continuity

- The quality bar is the new main island (branch `claude/mainisland`, `docs/mainisland/PROGRESS.md`; status pictures
  in the project files under `mainisland/status/`). Its building kit (`AetherionHub/tools/mainisle/kit.py`), rock
  work (`rockwork.py`) and the Deepgate (`civic.py` `library()`: polished tuff, deepslate bricks, chiseled tuff, an
  iron grille, stairs down into black) are where the way to the dungeons begins; the hub should feel like the bottom
  of those stairs.
- Earlier own pipelines that reach the same standard: the Mining Isle (`AetherionMining/tools/isle/`), Brightwater
  Steps (`AetherionFarming/tools/isle/`), Skywater (`AetherionFishing/tools/isle/`), the Exile rebuild
  (`AetherionCore/tools/exileforge/`), Morningbell (`AetherionTutorial/tools/isle/`), the boss and monster models
  (`BossEngine/tools/bossforge/`), the world props (`AetherionItems/tools/gen_world_props.py`).
- The shader is Complementary Reimagined with default settings: dark rooms look moody, but a fight must stay
  readable. Our own light props with light blocks; no vanilla lanterns, torches or glowing blocks as light.

## 4. Public builds and downloads

- Allowed where the licence allows use on a server (credited in a `BUILDS.md` beside the generator, author, page,
  licence quote, sha256), but our own designs drawn in code come first, as on every isle since Mining.
- **Planet Minecraft blocks every automated download** (the cloud gets 403; the PC download runs of 2026-12-16 failed
  too). For the main island Robb downloaded the chosen builds by hand (2026-12-16 03:37 CET) and they were copied to
  the project files. So: pick builds from search pages, post Robb one short list with links, carry on with our own
  designs while he decides. Never download through a browser on Robb's PC yourself (it opens windows and save
  dialogs).
- Downloads and anything from a bought map never go into this public repository: they stay in
  `/mnt/project-files/dungeons/builds/` (private) and the generator reads them from there.

## 5. Licences of what we use today (all retired by this work)

| Piece | Source | Status |
|---|---|---|
| `structures/endless/dungeon1-endlessxl.schem` (Floor 2) | unknown download (WorldEdit/FAWE, 2024-09) | licence unknown, in a public repo; goes |
| `structures/lerfing/` + `lerfing-template/` | Lerfing's dungeon datapack (Patreon template) | third party, in a public repo; goes |
| `aedun_f3_ashes` (Floor 3) | a downloaded world on the server only | goes with the new Floor 3 |
| `structures/floor1/*.nbt` (Floor 1) | our own (an earlier Opus generator, lost) | replaced by Fable's rooms |

## 6. The run around the fight (added when Robb widened the run, 2026-12-16)

What the strong dungeon games do besides rooms, and what it suggests for us. Fable's own research comes first; these
are the starting facts behind decisions D12-D23 in `HANDOFF.md`.

| System | How others do it | What it suggests for Lullvane |
|---|---|---|
| **Party roles** | Hypixel's Catacombs: five classes (Tank, Berserk, Mage, Healer, Archer), each with passives, an ability and an ultimate on the Dungeon Orb, and a "ghost" ability after death; a class taken by only one player is twice as strong ([Classes](https://hypixelskyblock.minecraft.wiki/w/Classes)) | our five callings already are this idea; what is missing is one clear job per calling in a fight and an ability a player sees and uses (D17) |
| **End-of-run reward** | Hypixel: after the boss, three chests always (wood, gold, diamond), up to three more for an A / S / S+ score; one chest per run, the better ones cost coins, a Kismet Feather rerolls one, unclaimed chests wait 72 hours at Croesus in the Dungeon Hub ([Dungeon Reward Chest](https://hypixelskyblock.minecraft.wiki/w/Dungeon_Loot_Chest)) | a grade that sets the quality of the floor-end chest is a strong pull to play well; paying coins for chests would be a new sink Robb never asked for (D19, D21) |
| **Run buffs** | Hypixel's Blessings: found during the run (a room's last starred mob, a secret, a puzzle), they raise the whole team's stats for the rest of the run and stack ([Dungeon Blessing](https://hypixelskyblock.minecraft.wiki/w/Dungeon_Blessing)); Hades' boons do the same per room | one shrine or blessing per run gives a run a small story of its own (D21) |
| **Secrets and score** | Hypixel counts secrets found, rooms cleared, deaths and time into a score (S+ at the top) and lists it after the boss | secrets that are never required, a grade from time, rooms, secrets and deaths, a records wall in the hub (D21, D2) |
| **Keys and doors** | RuneScape's Dungeoneering: a grid of rooms with guardian doors (open when the room's monsters are dead), key doors (a key found elsewhere on the floor), skill doors, gatestones to jump back; deaths keep items but cut floor XP; floors unlock by level and by clearing the one before; bigger and more complex floors pay more ([Dungeoneering](https://runescape.wiki/w/Dungeoneering)) | our gates are guardian doors already; "clear the floor below once to open the next" is the cleanest gate (D14); a key door per run is a cheap way to make a branch matter |
| **Entry and tokens** | Wynncraft: a dungeon key per party of four given to a Key Collector; the boss pays a token traded at a Dungeon Merchant for the dungeon's main rewards; corrupted versions without quests, higher level, no second chances ([Dungeon](https://wynncraft.wiki.gg/wiki/Dungeon)) | tokens and keys are another currency to keep track of; our Reliquaries (everyone their own roll) are simpler and fairer. A "hard" version of a floor is a later idea (mark only) |
| **The hub** | Hypixel's Dungeon Hub: a party finder NPC, the reward collector, an upgrade smith (upgrades, dungeonizing, salvage, essence shops), a gear seller, races; reached by a portal from the main hub ([Dungeon Hub](https://hypixelskyblock.minecraft.wiki/w/Dungeon_Hub)) | Robb wants ours small: Keeper (floors, party), Scribe (briefing), one gear station for cores, identify and attune (Robb's parked "second anvil"), a records wall (D2, D19) |

Lessons that hold across all of them: the party always sees what to do next and how far it is; each role feels
different within the first minute; the reward moment is a small show of its own; a run leaves something behind (a
record, a grade, a piece toward a set) even when the loot was poor.
