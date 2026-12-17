# Round islelife: the quest side and the people's engine

Branch `claude/islelife-quests` (from `claude/islelife`), four commits, one per item of the brief. Plan:
[PLAN.md](PLAN.md) (rules 4 to 6, section 6 "The links between the halves"). Everything here is **built and
unit-tested, never seen in a game** unless a line says otherwise.

## 1. Errands are real (`9862c797`)

Robb: Hettie Comb's honey errand "does nothing" once taken. An island errand (`isle/IsleErrands`, nine of them) now
behaves like a tracked quest:

- **A card top right** (Core HudTop, the PROGRESS lane) for every errand held: its title, `n/total`, the next hint
  and, when the goods are gathered, the way back. It stays until the errand is done or given up. The 10 s accept note
  is gone (the card says it).
- **The arrows lead to the errand taken up last** (ground arrows, compass target, the radar's quest target). A quest
  taken up after that errand leads instead and hands the lead back when it is done. Pure rule in
  `isle/ErrandTrack` (15 tests in `ErrandTrackTest`).
- **"About that errand…"** at the errand's giver takes the lead back, then "On my way." or "I'll leave it." (gives it
  up; a race cannot be given up). New German keys `talk.isle_onway`, `talk.isle_drop`, `talk.isle_after_dusk`.
- **Living NPCs are found where they stand now**: `QuestCompass` and `QuestHint` ask `NpcPresence.locate`, so the
  arrows follow an NPC on its day (FancyNpcs NPCs have no Bukkit entity; before, the arrows pointed at the npcs.yml
  spot). A sleeper is found at its bed.
- Storage stays the errands' own (`isle-errands.yml` per player, two new fields `lead` and `quest`); nothing migrates.

## 2. Nobody says their own name first (`90c176c9`)

"kein npc soll mehr ... als erstes wort einfach nur dumm seinen eigenen namen sagen". The name is on the badge.

- **129 lines rewritten: 65 English, 64 German.** Quests 51/50 (DialogManager 26, IsleLines 10, CastBook 9/6,
  StoryLines 5, ExileStory 1, `lang/de.yml`), Tutorial 9/9, Guilds 3/3, Pit 1/1 (Wendell), Mining 1/1 (Kalle).
  The information stays (what the NPC does, where to go); another NPC's name in a line is fine and stays.
- **Three "Name: line" fallbacks** moved off chat and the action bar onto Core's caption plate (`Spoken.line`, the name
  as its label): Guilds `IslandGuide.say`, Mining `SceneBody.bark`, Tutorial `QuarryWorks` (Dobb).
- **Live YAMLs:** no live config holds a self-naming line, so [selfname-live.patch.yml](selfname-live.patch.yml) is
  empty by result. Life plan cast lines (`quests-life.json`) are clean too.
- Left for the lead (not this branch's files): Core `ExileQuay.endWalk` sends "Ferryman · I'll be at my post..." to
  the action bar with the name in front; BossEngine boss taunts are chat lines with a speaker tag.

## 3. The people's engine (`c59d4351`)

### a. Talk where they stand

A clicked NPC stops its work or walk, turns to the player and the talk opens **where it stands** when the talk field
has room there: `npc/StageRoom` is a Java port of `check.py` `stage_room` on blocks (7 wide and 4 high at its row,
3 deep and 3 wide in front, with floor; props are displays and do not count). A post with `talk: true` whose spot the
NPC stands on is taken as it is. Without room it walks (hurried) to the nearest standable cell within 4 blocks that has
room and a straight floor walk, and talks there. **It never walks back to its main post for a talk**; a post walk
that was cut off resumes after the talk (same doors). Re-clicks while it steps aside or while a talk is open are
ignored. The old "walk with me to my post" bubbles are gone.

### b. Sitting and sleeping (life plan version 2)

- `"pose": "sit"`, `"seat": [x, y, z, yaw]`: it sits there (FancyNpcs pose `sitting`, sunk 0.09 into the seat like
  Wendell in the Pit) and stands up to walk on.
- `"pose": "sleep"`, `"bed": [x, y, z, yaw]`: it lies on the bed (FancyNpcs pose `sleeping`: the client keeps a
  server pose; with no bed block the body's yaw lays it out, so the body yaw is set from the bed and the NPC is shown
  anew for an exact yaw). It does no work and does not turn to players. Two click boxes (Interaction entities) lie
  over the bed, because a sleeping player's hitbox is tiny. **A click wakes it**: it stands at the post's `at` (beside
  the bed), turns to the player and talks; with nobody within 6 blocks for 20 s it lies down again.
- The business rule never pulls a sleeping quest NPC out of bed; `NpcPresence.locate` gives the bed's middle, so the
  quest arrows and the hint lead to where it lies (Temper upstairs in his forge at night). Its badge sits 1.1 lower.
- Fallback: `npc-life.sleep-pose: sit` (sits on the bed's edge, head down) if lying looks wrong live.

### c. Ride posts

`"ride": {"scene": id, "seat": n}`: while the post's hours run and `SceneAccess.seat(...)` gives a place, the NPC sits
there and does not walk, moved every 2 ticks. With ProtocolLib it rides its own invisible item display (teleport
interpolation, mounted on each client through Core's `ClientSeat`): smooth. Without ProtocolLib it falls back to
FancyNpcs' own sitting, re-sent each step (it hops). When `seat` gives null (the boat is moored) it stands at `at`.

### d. Lamps

The work `light_lamp` at a post with `"lamp": [x, y, z]` lights or puts out that lamp through
`SceneAccess.lamp(world, x, y, z, lit)` (the cell of the point, then one below and one above). `"lamp_on"`: true
lights, false puts out; absent, as before by the hour (lit, but out on the dawn round 22000 to 2000). Nothing happens
when scenes are off (`AetherServices.scenes()` null).

### e. Defaults

`npc-life.routine-range` 96 (clamped 16..128), `npc-life.routine-walkers` 12 (1..32), new `npc-life.sleep-pose: lie`.
`LifePlan` reads version 2 and still reads version 1.

### The plan's numbers, exactly (life.py v2 and the roster must write them so)

| field | x, z | y | yaw |
|---|---|---|---|
| `seat` | middle of the seat | **top** of the seat surface | the way the sitter faces |
| `bed` | middle of the mattress | **top** of the mattress | from the **head** end to the **foot** end |
| `SceneAccess.seat` | the rider | the rider's **feet** | the rider's facing |

A sit or sleep post's `at` is where the NPC stands up and talks; a post with a bed or seat and no `at` stands up at a
free floor cell beside it. These match `interiors.spots_of` of the roster as of 2026-12-17.

## 4. The Shabby Mine's crew looks like miners (`b6afc49e`)

"die npc wirklich mining mäßig aussehen lassen":

- **Skins** (`docs/npc/skins/paint_skins.py --modules`): a new hat kind `miner` (a domed shell with a ridge, a lip all
  round and lower at the back, the lamp on the front: housing, lens, bracket), knocks on an old shell (`worn`), ear
  defenders (`ears`), the lamp's cable down the back to a battery on the belt (`lamp.cable`), and rock dust on the
  work clothes (`dust`, painted last, so every other skin comes out byte for byte as before). Treve: a battered brown
  helmet with an old brass lamp; Senara: mustard, a low ponytail, the battery on her belt; Kitto: a white helmet a size
  too big with a crooked lamp, dirty knees; Jago: orange with a bright lamp and red ear defenders, grey with drill
  dust; Bryn: yellow, a rust kerchief. Only their five PNGs change.
- **In hand** (`MineCrew.Member.hand`; the badge keeps its icon): Treve an iron pick, Kitto a stone pick, Bryn an iron
  shovel, Senara a stone shovel while she loads (her hands are on the cart while it rolls), Jago the rock drill (the
  Lull Drill's sprite, CustomModelData 8601 on a netherite pickaxe, live in the pack since 2026-12-04;
  `LullItems.drillLook` is public for it).
- `MineCrewTest`: each of the five holds a different pick or shovel; each skin's hat layer covers the head's top and
  has a lit lamp on the front.

## Tests

`mvn -B -o test -pl AetherionQuests,AetherionMining`: Quests 36 (ErrandTrackTest 15, LifePlanTest 7, StageRoomTest 5,
LifePosesTest 4, PlayerQuestStorageTest 3, QuestNoteTest 2), Mining 6 (MineCrewTest).

## Live steps

1. Jars from `main` after the merge: **AetherionQuests** (items 1 to 3), **AetherionMining** (items 2 and 4),
   **AetherionTutorial**, **AetherionGuilds**, **AetherionPit** (item 2). Restart every server that loads them.
2. Configs: none. The live Quests config has no `npc-life` section, so the new defaults (96, 12, `lie`) apply as they
   are. `selfname-live.patch.yml` is empty.
3. Skins: nothing by hand. Core's `CastSkins` keys the signed texture on the PNG's hash, so the five repainted skins
   are signed anew (MineSkin through FancyNpcs) the first time the crew is placed.
4. Pack: nothing (no new model; the drill's sprite is live).
5. Life plan v2: the engine reads it as soon as `quests-life.json` carries the new fields (the lead's `life.py`).

## Only built, never seen in a game

Everything above except the text changes of item 2. To watch first, in this order: the sleeping pose (direction and
height on the bed, the click boxes), a woken NPC lying down again, the ride's smoothness (ProtocolLib on the main
island server), talk-in-place next to walls and counters, the errand cards and arrows, the crew's skins and tools
(the drill in Jago's hand, Senara's shovel coming and going).

## Open decisions

- If Robb finds the Lull Drill's look wrong in a starter mine: Jago's `hand` to `IRON_PICKAXE` (one word in `MineCrew`).
- If lying looks wrong on 1.21.1: `npc-life.sleep-pose: sit` (a leaf patch of the live Quests config).
- Core `ExileQuay` action-bar line and the BossEngine taunts (item 2, not this branch's files).
