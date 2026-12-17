# Main island polish: the server side (2026-12-17)

Robb's walk of the new mmo-r main island (live since 2026-12-16 16:22 CET) raised seven points. This file has the
server-side half: Java and live config. The island generator (`AetherionHub/tools/mainisle/`) is not touched here.

Branch `claude/mainisle-polish-server`, based on `main` (= live). Every module builds
(`mvn -B -nsu -q -Dmaven.test.skip=true install`). The Quests, Items and AetherMobs tests are green (new ones listed
per point). **Nobody has seen any of this in game yet.** Each point below says what to look at after the deploy.

## What to deploy

| Jar | Points | Loads on (PROJECT_STATE.md) |
|---|---|---|
| AetherionQuests | 1, 7 | all six MMO backends: mmo-t, mmo-r, mmo-i, mmo-d, mmo-c, mmo-m |
| AetherionItems | 3, 5, 6, 7 | all six MMO backends |
| AetherMobs | 4 | all six MMO backends |
| AetherionCore | javadoc only (`TalkAccess.say`), no new behaviour | no deploy needed |

- Merge first, then build from the clean clone of `main`. Replace the three jars on each of the six backends. Keep one
  jar per plugin per server. Restart each of the six once.
- **No YAML has to change.** Every new key is read with its default in code. Patch the keys below only to change
  that behaviour, and only by **patching** the live file, never by overwriting it. mmo-m carries a copy of mmo-r's
  config. Where a point says "mmo-r", check mmo-m's copy too.
- The German lines added to `AetherionQuests/src/main/resources/lang/de.yml` are read from the jar, so nothing goes
  live by hand.

---

## 1. Jist: "who the hell is Jist, and why is his dialogue bottom-centre?"

**Cause.** Jist (`mod_jist`) is a studio NPC. A moderator made him in the NPC editor (`/aethernpc`,
`plugins/AetherionQuests/editor-npcs.yml`, linked quest `lost_and_found`) on the old island. The new island kept the
world name `world`, so he still spawns at his old coordinates. Studio NPCs never joined the talk field:

- `DialogueRuntime` told every line on the caption plate (Core `Spoken`, bottom-centre).
- It put replies in a chest page (`ChoiceScreen`).
- It sent quest status ("already working on…", "hand it in") to the chat.

**Fix (code).** Studio NPCs are guest speakers of the talk field now, like the story cast:

- Lines go into the field beside the NPC, as paged talk where that is on.
- Replies are reply chips. Up to five; more than five keep the chest page.
- A quest offer comes as chips plus the quest card.
- Start, turn-in and blocked feedback is said by the NPC. English by default, German only via
  `AetherServices.german`.
- Only a player out of reach still gets the caption plate.

Files:

- `AetherionQuests/.../editor/CustomNpcService.java`: registers and unregisters a `GuestSpeaker` per NPC.
- `editor/DialogueRuntime.java`: `playInField`, the replies as chips, the NPC's spoken feedback.
- `editor/NpcEditor.java`: a click advances paged talk and nudges the chips.
- `dialog/DialogManager.java`: `offerQuestById`.
- `talk/TalkUx.java`: `offerQuest` allows guest speakers.
- `npc/LivingNpcProfile.java`: lines for guest speakers go to the field.

**Live: remove Jist** (the code fix stands either way).

1. On mmo-r, in game, as someone with `aetherion.npc.editor`: `/aethernpc delete Jist` (or `mod_jist`). Confirm in the
   menu. He goes at once, and his entry leaves `editor-npcs.yml`. His quest stays.
   - **Not** `/npc …`: that is FancyNpcs' command. Studio NPCs are not saved in FancyNpcs' `npcs.yml`, and the studio
     would bring him back at the next boot.
2. If that isn't possible, do it offline with mmo-r stopped. **Patch** `plugins/AetherionQuests/editor-npcs.yml` by
   deleting only the block `npcs.mod_jist` (its own keys and its `pages`).
3. His quest `lost_and_found`:
   - The old island's `editor-quests.yml` had no such quest.
   - If the live `plugins/AetherionQuests/editor-quests.yml` has `quests.lost_and_found` and no other studio NPC names
     it (`quest: lost_and_found`), delete that block in the same patch. Otherwise leave it.
4. mmo-m: if its copy of `editor-npcs.yml` has `mod_jist`, patch it out there too, with mmo-m stopped.

**Look at after deploy:** any other studio NPC you keep should talk in the field and offer chips, never the plate.

## 2. Temper: "why does Temper open such an old language menu when you click him?"

**Cause: not found in code.** Every path a click on Temper (`booster_tutor`, 24.5 78 -93.5, facing west) can take
was read:

- **Horse chain (`MountChain.temper`).** Lines only, in the field.
- **`lesson_boost` done.** His completed lines plus topic chips.
- **`lesson_boost` open.** The quest offer as chips. The quest-accept chest appears only when the field can't open
  (classic talk, or he is out of reach).
- **Accepting.** "Your first boosters: one of each" (`BoosterPick`, a chest page) opens on purpose.
- **Nothing in any plugin opens a language menu on an NPC click.** There are two such menus, both titled
  "Language / Sprache":
  - Quests' old `LangMenu` opens 1 s after joining a backend when the player has no language choice (neither the
    network's nor mmo-r's own). It comes back each time it is closed without a pick. It also opens with `/language`.
  - Core's `LanguagePicker` runs on the hub only.
- **The real anvil at 25 78 -93 stands behind his right shoulder.** A click that passes him lands on the anvil:
  - with the anvil unlocked, the Anvil page (`BoosterSocketMenu`, Items `ProgressUnlockListener`);
  - otherwise, a hint on the action bar.

**Needs one look in game.** Click Temper and read the title of what opens:

| Title | Means | Fix |
|---|---|---|
| "Language / Sprache" | Quests' picker: no language choice is stored for that player (network or mmo-r). It is tied to joining, not to Temper. | Pick a language in it, or `/language en` (or `de`), once. If it comes back after every join, the choice isn't kept on mmo-r: report that. |
| The Anvil page, or "Anvil" text over the hotbar | The anvil took the click | Move the anvil one block further back, or (code, not done) ignore anvil clicks right beside a talking NPC |
| A quest card in a chest | The field couldn't open (classic talk on, or reach) | `/npctalk world` switches classic talk off for that player |
| "Your first boosters…" | His lesson itself | Working as designed |

No code changed for this point. Also noted: Temper's persona in `LivingNpcLife` uses vanilla particles. That class was
left alone on purpose (another helper reworks it).

## 3. Land animals on mmo-r's `world`: only ours, only where we say

**Cause.** `world.natural-animals: false` only stops vanilla's natural spawning. Three other routes still filled the
island:

- Items `WildlifeLooks.populate` put a wild animal (`CUSTOM` spawn) near each player every 16 s, on every world.
  This was the main source.
- `AnimalZoneService` seeded animals around the staff's zone anchors.
- Chunk generation, breeding, eggs, hives and the wandering trader came in unchecked. Animals already standing there
  stayed.

**Fix (code).** New `AetherionItems/.../world/LandAnimals.java`.

On a locked world (default: `world` on the main backend only) a land animal (`Animals`, minus the water kinds) may
exist only when it is ours:

- the stock pens and Farming's event animals, by their keeper tags;
- pets and mounts (`PET_ENTITY`), anything system-owned (bosses, fishing encounters), lesson mobs;
- tamed animals, and ones a player rides or leads;
- staff spawns by command or spawn egg (marked so they stay);
- vanilla spawns of a kind that a configured zone allows (none by default).

Everything else:

- Natural, chunk-generation, breeding and other spawns are refused.
- An untagged `CUSTOM` spawn is removed the next tick.
- Every wild animal already there goes when its chunk loads, and in a sweep 5 s after boot. The log line starts with
  `[Proof] Land animals:`.

Also:

- Vanilla villagers and wandering traders from natural spawns, chunk generation or breeding are refused.
- `WildlifeLooks` skips locked worlds, and `AnimalZoneService` doesn't seed them (unless `anchor-zones: true`).
- Water creatures (fish, squid, dolphins, turtles, axolotls) are untouched.

Other files: `AetherionItems.java` (start), `WildlifeLooks.java`, `AnimalZoneService.java`. Test: `LandAnimalsTest`
(6).

**Live.** Jar only. The central config is optional. To change it, **patch** a block into
`plugins/AetherionItems/config.yml` on mmo-r (all keys optional, defaults shown):

```yaml
land-animals:
  locked-worlds: [world]          # unset = 'world' on the main backend only
  keepers: [aetherionitems:pen, aetherionfarming:scarecrow_bird, aetherionfarming:scare_bird,
            aetherionfarming:farm_isle_bee, aetherionfarming:isle_bloom_bee, aetherionfarming:farm_island_ambient]
  anchor-zones: false             # true: the /animalzone anchors may keep their animals too
  water-kinds: [AXOLOTL]          # Animals that count as water creatures (stay vanilla)
  zones:                          # where vanilla may spawn the kinds listed; none by default
    meadow: {world: world, x: 0, z: 0, radius: 30, kinds: [RABBIT, SHEEP]}
```

**Decision for Robb:** Farming's event animals (crop pests, the bird scare, the Farm Isle's bees) count as "ours" by
default. To remove them as well, drop their tags from `keepers`.

**Look at after deploy:**

- The boot log on mmo-r shows the `[Proof] Land animals:` count.
- The pens still have their stock.
- A summoned mount and a caught pet still appear.
- Fishing still pulls up its encounters.

## 4. Wild pets: none that don't belong in town, cave pets only in rock

**Cause.** `PetSpawnManager` placed a pet by its spawn type and habitat but never asked what the spot was:

- Surface pets spawned on roofs, floors and paths.
- `CAVE` pets spawned in any dark hollow: cellars, houses, under eaves.
- The town circles (the painted `village` zones in `pet-habitats.yml`) took any kind.

**Fix (code).** New `Aethermobs/.../pet/PetGround.java`, checked on every spawn path (farm, anchored, loop). An early
town check runs before the location search.

- **In a town** (inside a painted `village` zone: Lullvane, Anker Harbour, Gullrest, Clucksworth, Southridge) only
  the town's own pets (habitat `VILLAGE`: cat, pigeon, iron golem) may appear. The Shabby Mine lies inside
  Southridge's circle.
- **Never under a roof:** nothing built overhead up to the top of the column.
- **Never on building blocks:** planks, bricks, stairs, slabs, glass, wool and the like are "built". The village pets
  in town are the one exception.
- **Never over a hollow:** a surface spot must not have a cellar under it within 3 blocks.
- **Cave pets only in real rock:**
  - a rock floor, a rock ceiling within 12 blocks;
  - at least 3 rock blocks overhead before the surface, with nothing built in that column;
  - nothing built in a ±3 box around the spot.
- Sky and water pets keep their own rules after the town and roof checks.
- Dungeons, the Eldervale zones (Mining Isle) and non-normal worlds are unchanged.

Other files: `PetHabitatZones.java` (`insideAny`), `PetSpawnManager.java`, `Aethermobs/pom.xml` (JUnit, test scope).
Test: `PetGroundTest` (3).

**Live.** Jar only. Wild pets already out are not persistent and go at the restart.

**Decision for Robb:** "keine pets, die nicht hier hin gehören" was read as: towns keep their own cats, pigeons and
iron golems. For towns with no pets at all, **patch** `plugins/AetherMobs/config.yml` on mmo-r:

```yaml
pet-spawns:
  town-pets: none   # default: village
```

**Look at after deploy:**

- No cave pet in a cellar or a house.
- No pet on a roof.
- In Lullvane, only cats, pigeons and the golem.

## 5. Borderlands crabs climb walls

**Cause.** The Wall Crawler (`mob_wall_crawler`, "a crab of wall stones") is a body worn by a vanilla spider. Vanilla
spiders climb every wall, so the crab walked straight up blocks.

**Fix (code).** New `AetherionItems/.../world/CrawlerGrip.java`. Every tick, each dressed spider or cave spider is
checked:

- On the ground, facing a wall at least 2 blocks high: its upward speed is held at 0, so it never starts the climb.
- Once off the ground and risen more than `crawler-rise` (1.2 blocks) above its last footing, or at a tall wall: it
  slides down (vertical speed at most -0.15) until it lands.

One-block steps still work. Pathing and attacks are vanilla, so the fight is unchanged. Bare spiders without one of
our bodies are left alone.

Other files: `MonsterLooks.java` (holds each dressed crawler, registers the task). Test: `CrawlerGripTest` (3).

**Live.** Jar only. Optional **patch** in `plugins/AetherionItems/config.yml`:

- `monsters.wall-climb: true` brings the climbing back.
- `monsters.crawler-rise: 1.2` sets how high a crawler may hop.

**Look at after deploy:**

- Crawlers at a wall stay at its foot.
- One knocked onto a ledge comes down again.
- They still hit you.

## 6. The Crypt's sign and its discovery

**Cause.**

- The sign over the gate was one plain floating "Crypt / Danger" in a purple box. It was the same English text for
  everyone, and its placing tool threw vanilla soul particles.
- Finding the Crypt fired a vanilla title, an action-bar line and two chat lines.
- Inside, "Crypt · Danger" repeated on the action bar every 3 s.

**Fix (code).**

- **Sign** (`CryptHologramService`): two labels per spot, English and German. Each player sees the one in their
  language (`AetherServices.german`). Visibility updates on join, on world change and on a language switch.
  - Styled like our world labels: dark glass, full bright, short view range.
  - English: **The Crypt** / Danger · something stronger waits below.
  - German: **Die Krypta** / Gefahr · Stärkeres lauert in der Tiefe.
  - The placing tool no longer uses vanilla particles.
- **Discovery** (`CryptDiscoverListener`): one place burst under the top bar plus the sounds:
  - English: "The Crypt", "New area · something stronger waits in the dark".
  - German: "Die Krypta", "Neues Gebiet · Stärkeres lauert in der Tiefe".
  - The title, the chat lines and the repeating action-bar line are gone.

Test: `CryptSignTest` (1).

**Live.** Jar only. The labels are never saved with the chunk, so the old purple box goes at the restart.
`crypt-holograms.yml` keeps its format (the island's spot at the Sinkhole's rim stays as it is).

**Look at after deploy:**

- The sign at the Sinkhole's rim reads well by day and by night.
- Switch with `/language de` and the German label shows.

## 7. Standing rule: NPC talk, quest status and hints never in the chat, never a vanilla title, never bottom-centre

Already fine, left alone:

- Core `ChatGate` moves stray system chat lines into notes.
- `HudStage.title` turns titles into the place card.
- The story cast's lines go to the field. Only a far-away speaker falls back to the caption plate (`Spoken`).

Fixed, the clear cases a main-island player meets:

- **Isle errands** (`isle/IsleErrands.java`). Accept, progress, finds, time left, the night and listening meters,
  turn-in and fail were chat lines and the action bar. They are notes and running tallies under the compass now.
- **A quest whose level gate fails** (`DialogManager`, `QuestManager`, via `QuestSkillGate.tell`) says so in a
  warning note with the requirement (was the caption plate).
- **Lark** (`QuestObjectiveListener`, `QuestManager`). "Nice throw…" and the spheres line were always on the caption
  plate. They are now in her own voice: the field when you stand with her.
  - The "→ Lark · equip lesson" action bar is a note now.
  - German added.
- **Sergeant Vex after a death** (`VexDeathHintListener`). Four caption lines and two blank chat lines are now one
  hint note.
- **A story find** (`story/LoreFinds.java`) is a note (German added).
- **Colosseum.** The Proctor's three lines at the rite were always on the caption plate, though he stands right
  there. They go through `TalkAccess.say`, which now also speaks for Quests' story cast (`api/TalkAccessImpl.java`,
  Core `TalkAccess` javadoc).
  - The ring's status lines (vial seated, calling, rises, closed, already running, refund) were the caption plate and
    the action bar. They are a note now.
  - So is "new teleport" (was two chat lines).
  - German for all of them (`ColosseumEscortService`, `ColosseumGateService`).
- **New helper:** `ui/QuestNote.java`, a legacy-text front for the Core notes (show, tally, and `showOr` falling back
  to the caption plate only without the pack HUD). Test: `QuestNoteTest` (2).

Not done (open):

- **The caption plate itself.** `Spoken`, Robb 2026-12-05: "no bubble can carry it". It is still bottom-centre for
  far-away speakers. Moving it is a HUD layout decision.
- **Shop and menu receipts on the plate.** Silas Markup (`FenceService`) and the casino dealer (`CasinoGames`) speak
  there while their menu is open.
- **Vanilla particles in isle errands.** `IsleErrands` still uses vanilla particles for its finds.
- **Pack-off players.** Without the pack HUD, errand notes are not shown at all (never the chat). The errand-giver's
  lines still carry the errand.
- **Gate-fail text.** `QuestSkillGate`'s fail lines themselves are English only.

**Look at after deploy:**

- An isle errand shows its notes top right.
- Lark's line sits beside her.
- Dying during Vex's lesson gives one note.
- The Colosseum rite: the Proctor's lines in his field, the ring's in a note.
