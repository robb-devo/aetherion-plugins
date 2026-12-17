# The Deep: masterplan of the dungeon overhaul

State 2026-12-16, branch `claude/dungeons`. This is the plan the whole run builds against. It takes Robb's answers
A1-A15 and the recommendations D1-D23 of `HANDOFF.md` as given; where it decides something new or deviates, the
line starts with **Decision**. Progress and what is really built: `PROGRESS.md`. Why the old rooms go: `ANALYSIS.md`.

## 1. The idea in one page

Under Lullvane's capital lies what the old crown buried. The Deepgate on the main island is its mouth. Behind it a
stair goes down to **the Undercroft** (the hub), and from there three sealed doors lead further down:

| Floor | Name | What it was | What it is now | Look |
|---|---|---|---|---|
| 1 | **The Warden's Prison** | the crown's prison. In the Year of Silence the council locked away everyone who still spoke the king's name and struck theirs from the rolls: the Nameless | nobody ever unlocked the doors. The turnkeys still make their rounds, the Warden still keeps the count | low and heavy: round barrel vaults of grey-green tuff brick on dark deepslate ribs, tiers of cells behind iron, pits and drains, warm light from iron cage lamps |
| 2 | **Frostbound** | the garrison's keep at the island's underside, where the anchor chains were made fast | when the chains were cut the cold of the open sky came in. The watch froze at its posts and never stood down | tall and narrow: pointed vaults, ice grown through masonry, drift snow, frozen men, cold blue light from ice lanterns |
| 3 | **The Throne of Ashes** | the court itself, sunk to the island's root | it burnt and went on burning. Under a void sky the court still holds session in ash and ember | wide and burnt: great piers, fallen roofs, slag and blackened gold, ember bowls, the void through every breach |

The story stays outside the main line (Story Bible); the Ashen Sovereign may be read as an echo of the king.

Robb's core stays (A15, D12): party runs, three floors, shuffled hand-made rooms, a Gate Warden, floor bosses,
Reliquaries with an own roll per player, Cores I-III, five callings, the Dungeon skill. Everything around it is new.

**Each floor is bigger, harder, and its boss stronger (A13):**

| | Floor 1 | Floor 2 | Floor 3 |
|---|---|---|---|
| Rooms in a run | 7, 2 of them branches | 8, 2 branches | 9, 3 branches |
| Room sizes | 25 / 31 / 41 | 25 / 31 / 41 / 51 | 31 / 41 / 51 |
| Corridor gap | 9 | 9 | 11 |
| Boss arena | 51 | 71 | 97 |
| Pool | 20 rooms | 18 rooms | 18 rooms |
| Built for | entry: Simple / Combat I gear | rung 1 dungeon gear | rung 2 dungeon gear, Cores |
| Run time (party of 3) | about 12 min | about 16 min | about 22 min |

## 2. The dungeon ladder (A12, A14, HANDOFF 0b)

The dungeons are their own progression. One table in code (`DungeonLadder`, AetherionItems) holds every number of
this section; `DungeonLadderTest` and a calculator report (like `CombatCurveReportTest`) guard it.

### 2.1 The rule, told the way the tooltip tells it

1. **Down here only the Deep's gear counts in full.** Gear from the surface is levelled inside a run to the *entry
   line* (a Combat I piece of the same slot with all boosters). Whatever is stronger counts as that; whatever is
   weaker counts as it is. So a fresh player in Simple or Combat I gear and a veteran in an Exile set stand on the
   same first rung, and both climb.
2. **Dungeon gear has three rungs**, one per floor, each about one curve step (toughness x1.7, damage x1.65) over the
   one before. Inside a run it counts in full.
3. **Outside, dungeon gear counts 60 %.** That puts rung 1 at about Combat I, rung 2 at Combat II, rung 3 at
   Combat III: a real reward on the surface for a mid-game player, never a skip of the Exile sets.
4. **Cores lift a piece: +8 % / +16 % / +25 %** on every stat (Core I / II / III, in order, inside and outside).
   A full Core III set is not quite half a rung: cores never replace the next floor.
5. **The Dungeon skill is the second rail:** +0.2 Defense and +0.2 Health per level inside a run, and its tree
   (section 9).

**Decision (D18):** the three stacked rules of today (outside share per tier 0.38/0.60/0.70, core x1.08/1.22/1.40,
+1 % per gear level up to 100) become the five lines above. Gear levels are removed: they were a grind nobody saw.
Dungeon gear takes no boosters; Cores are its sockets.

### 2.2 The numbers (full set + weapon, inside a run)

| Step | Who wears it | Toughness | Damage | Same as on the surface |
|---|---|---|---|---|
| Entry line | everyone on day one (surface gear levelled) | ~90 | ~25 | Combat I, boosted |
| Rung 1 (Floor 1 drops) | the party that goes for Floor 2 | ~150 | ~41 | between Combat II and III |
| Rung 2 (Floor 2 drops) | the party that goes for Floor 3 | ~255 | ~68 | Combat III, boosted |
| Rung 3 (Floor 3 drops) | the top of the Deep | ~435 | ~112 | Combat IV+ |
| Rung 3, Core III | the finished set | ~630 | ~140 | about Combat V |

Callings move these numbers (a Bulwark has toughness x1.3 and damage x0.75, a Shade the other way round), the sum
stays. Floor bosses follow the curve's rule "a boss drops gear one step above the step it is built for":

| Boss | Built for | Blows to kill a player at its step | Health (solo) | Target time solo / party of 4 |
|---|---|---|---|---|
| The Sentinel (Floor 1) | entry line | 3-4 | 6,000 | 4:00 / 3:00 |
| The Frostbound (Floor 2) | rung 1 | 3 | 14,000 | 5:00 / 3:45 |
| The Ashen Sovereign (Floor 3) | rung 2 | 3 | 32,000 | 6:30 / 5:00 |

Party scale stays +35 % health per extra player. Monsters: one table per floor (section 6), every floor's monsters
x1.7 over the floor before. A player one rung over a floor needs 5-6 blows, one rung under 1-2: Floor 2 in entry gear
is a wall on purpose, Floor 1 in rung 2 gear is a walk for farming Cores.

### 2.3 Gates (D14)

Floor 2 opens for a player who has beaten the Sentinel once, Floor 3 after the Frostbound. No level gate. The door
in the hub, the Keeper and the Journal say what is open and what gear a floor wants ("Recommended: Warden's gear").

### 2.4 What a piece of dungeon gear is

`rung (1-3)` x `calling (5)` x `slot (4 armour + the calling's weapon)`, plus:

- **Core** 0-III (see above), shown as pips.
- **One trait**, rolled when the piece drops, from eight: Vigor (health), Guard (defense), Edge (damage), Keen (crit
  chance), Cruel (crit damage), Swift (speed), Echo (the calling ability recharges faster), Leech (a little
  lifesteal). The size is fixed per rung (no hidden ranges). At the gear station a trait can be rolled again for
  Tallies. Four pieces with the right trait are the chase.
- **Marked** (1 in 8): the floor's mark (Warden-Marked, Rime-Marked, Ash-Marked). A marked piece's trait counts
  double and it wears the mark's trim. The mark is the jackpot; today's cosmetic "Warden-Marked" gets a meaning.

**Decision (A14):** the three old steps to an item (vestige, attune, identify a relic, read a schematic) go. A
Reliquary gives a finished piece. Nothing a player finds is trash: at the gear station any piece can be **recast**
to another calling for Tallies (rung, core, mark stay; the trait rolls again).

### 2.5 The loop

Run Floor 1 until the set of your calling stands (about 6-8 runs: one sure piece per run at grade B, more at A and
S) -> beat Floor 2 -> the same on rung 2 -> Floor 3 -> rung 3 -> then refine: traits, marks, Cores. Every run pays
**Tallies** (the Warden's count marks; the Deep's own coin, by grade) and **Core shards** of the floor (10 shards =
one Core at the gear station; the boss drops a whole Core at 8 %). Core I stays the mid-game link: every T5
gathering tool needs one, which is 3-5 runs of Floor 1.

## 3. Callings (D17)

Five callings, gear-borne: **the chestplate decides the calling**, every further piece of the same calling raises
its rank (1-4). Rank 1 gives the passive, each rank strengthens the ability, rank 4 its full form. Every calling
exists on every rung (today rung 2 and 3 have three each). In a run the ninth hotbar slot holds the calling's
**sigil** (it replaces the vanilla map): right-click casts the ability, the cooldown shows in the Status rows.

| Calling | Set | Job | Passive | Ability (cooldown) | Weapon |
|---|---|---|---|---|---|
| Tank | **Bulwark** | hold the line | blows from the front hurt 12 % less | **Stand Fast** (24 s): 4 s a wall of shields: you and everyone within 5 blocks behind you take 55 % less; monsters within 8 turn on you | Maul |
| Assassin | **Shade** | kill what matters | +30 % from behind | **Slip** (14 s): a dash of 7 blocks through anything, 2.5 s unseen; the next hit is a sure crit x1.5 | Bow |
| Soldier | **Vanguard** | carve the room | every third hit cleaves (60 % to all within 3) | **Warcry** (22 s): 6 s +20 % damage for the party within 10 blocks, your hits stagger | Sword |
| Healer | **Sanctuary** | keep them standing | 4 % of your damage heals the weakest ally near you | **Mend** (18 s): a ring of light 5 wide for 5 s, 6 % of max health a second for all in it; you raise a fallen ally in 3 s instead of 6 | Staff |
| Shaman | **Spiritbind** | bend the fight | a slain monster leaves a wisp: +5 % damage for 8 s, up to three | **Totem** (26 s): a totem for 8 s: enemies within 6 are slowed 30 % and take 15 % more from everyone | Wand |

All numbers in one table (`Callings`), tuned with the bench. Effects are display effects (own models), sounds
recorded stand-ins plus entries in `SOUNDS.md`. Set names per floor keep the fiction: Floor 1 Turnkey, Escapist,
Riot Warden, Chaplain, Whisperer (was "Sculkbound"; no sculk in the Deep); Floors 2 and 3 get their own.

## 4. A run, moment by moment (D21, D22)

| Moment | What happens | On screen (UI_SYSTEM zones) |
|---|---|---|
| Hub | the leader talks to the Keeper: floor, party, start. The floor's door opens (its gate prop lifts), the party walks through and is taken down. Keeper, Scribe and smith answer a newcomer's questions; the Keeper welcomes a newcomer once (2026-12-17) | talk bubble with reply chips; Keeper's ledger on the Journal leaf behind the gold chip |
| Arrival | the lobby of the floor. A caption plate names it. The Gate Warden's shade asks "Ready?" as talk | caption plate; talk bubble with reply chips |
| Rooms | a gate (the floor's gate prop) shuts behind the party, the room wakes. Cleared: the gates lift. Branch rooms pay with a room Reliquary | ONE mission card: "Cell Block D · 7 left", the arrow and metres to the next room, the clock against par under it; the party with their health under the status tile; the floor's rooms in the compass (2026-12-17) |
| Secret | 1-2 per run: a cracked wall, a loose grate, a dead end that is none. Behind it a small Reliquary | Feed note; counts for the grade |
| Shrine | one room per run can hold a shrine: each player takes one of three oaths for the rest of the run (a gift with a price) | three cards in the Card zone |
| Death | no item loss. The fallen is a **shade** at the place they fell. They rise with half health when the room is cleared, or at once when an ally kneels by them (6 s, Sanctuary 3 s). All shades at once: the run is lost, the party wakes in the hub with a few Tallies | Side card; a marker model over the fallen |
| Gate Warden | the mini boss in its own hall holds the floor's key; the boss door stays shut until it falls | Goal bar "The Head Turnkey has the key" |
| Boss | arrival, bar plate, phases, an arena that breaks (section 7), death | boss bar plate with its own glyph |
| End | the exit room: one Reliquary per player rises from the floor, its quality set by the grade. A card shows grade, time, deaths, secrets. The way out is a stair with a lit arch | Card zone; Feed for the finds |
| Back | the records wall in the hub shows the new time | |

**Grade** (S, A, B, C, D) from four things a party can see during the run: the clock against the floor's par, deaths,
secrets found, branch rooms cleared. Rolls in the floor-end Reliquary: D 1, C 1 (+Tallies), B 2, A 2 (+1 at 50 %),
S 3. Nothing appears in chat, nothing as vanilla title.

## 5. Rooms: how they are made

### 5.1 The contract (pool version 3)

Square templates, floor at local y 0, door mouths 5 wide x 4 high at a side's centre (kept). New in version 3 (the
reader is written new, one pool per floor): `base` (layers under the floor, for pits and sunken floors), `seal`,
`corridor`, `gate`, per room `props` (a list beside the NBT, turned with the room and spawned by the plugin as item
displays), `marks` (`spawn`, `warden`, `boss`, `exit`, `secret`, `shrine`, `shade`), `tiles` for templates over 51.

**Decision:** the run engine is written new for all three floors (`de.aetherion.dungeons.run`). Today's
`InstanceManager` carries three generations of builders (Endless, Ashes, Lerfing); patching a fourth onto it would
keep every old bug. The planner's idea (lobby -> spine -> boss -> exit, branches, quarter turns) is kept and ported;
its tests come along.

### 5.2 How a room is built

`AetherionDungeons/tools/dungeon/`: rooms are **carved out of solid rock** (air volumes: halls with real vaults,
domes, arches, shafts), the shell is lined in the floor's masonry with patchy mixes, then set pieces (piers,
galleries, stairs, bars, heaps of fallen stone), then props. So no room is a box with a flat lid any more: every
room has a section (vault, gallery, pit, shaft, split level) and a story.

- `core.py` Room (carve, line, props, lamps with their light block, pads, marks, structure NBT, pool row)
- `kit.py` volumes and set pieces shared by the floors, one theme per floor
- `floor1.py`, `floor2.py`, `floor3.py`, `hub.py` the content
- `views.py` pictures without a client (door views as a player sees them, cut-away views, plans with pads)
- `check.py` the checks (doors free, pads reachable from every door, light, block audit, prop budget, rotations)
- `run.py` stitches whole runs with the planner's rules for pictures and checks

Unused door mouths are walled by the plugin with the floor's `seal` block and get a closed door prop, used ones
get the gate prop. Corridors are their own short templates (straight, with one variant per floor) at a fixed gap.

### 5.3 Floor 1 pool (20)

| Class | Rooms |
|---|---|
| Lobby (31) | **The Intake**: where the Nameless were brought in. A counting desk, the roll of struck names, the Gate Warden's stage |
| Small (25) | Guard Post · Solitary Row · The Oubliette (a pit with a grate) · Records Vault (the struck rolls) · The Sump (a drain shaft) · The Unstruck Name (shrine) |
| Medium (31) | **Cell Block D** (two tiers of cells, galleries; built, see pictures) · Chain Forge (cold hearths, shackles on the racks) · Mess Hall (the last meal still on the tables) · Drowned Cistern (walkways over black water) · Collapsed Wing (a fallen vault to climb) · The Question Room · Turnkeys' Chapel (an ossuary) |
| Large (41) | **Panopticon** (rings of cells round a watch tower) · Execution Yard (a shaft open to the dark, the gibbet) · The Great Stair (a stair hall on three levels) |
| Warden (41) | **The Turnkey's Hall**: the Head Turnkey's court of keys |
| Boss (51) | **The Counting Hall**: the Sentinel's hall under hanging cages |
| Exit (25) | The Strongroom: the Reliquaries' vault and the stair out |

Floors 2 and 3 get their lists when Floor 1 stands (section 11); their identities are in section 1 and their
first drafts in `PROGRESS.md`.

### 5.4 Props and budget (A5, A6)

Everything that is furniture, a lamp, a chain, a cage, a door or a gate is a prop of the new family `dgn_*`
(`AetherionItems/tools/dungeon_props.py`, codes 9000-9399; 28 models so far). Lamps are props with a light block in
the cell of their flame; no vanilla light source anywhere. Budget per room: small 60, medium 90, large 130, boss
180; a run about 900; the hub 300. Props are static item displays, small things are joined into one model.
`check.py` counts.

## 6. Monsters (D15)

Own bodies (bossforge `monsters.py`, codes in the free `mob_*` range), own nameplates in the overworld style,
own thrown models, one move with a tell each. Per floor five kinds and the room Warden:

| Role | Floor 1: the Nameless and their keepers | Floor 2: the frozen watch | Floor 3: the burnt court |
|---|---|---|---|
| Grunt | **Shackled**: a prisoner in broken chains; a slow lunge | **Rime Watchman**: spear thrust | **Ash Courtier**: a quick rapier flurry |
| Pack | **Gaol Rat**: three at a time, fast, weak | **Frost Hound**: leaps | **Cinderling**: rushes and bursts |
| Ranged | **Chainlasher**: throws a hook and drags you to it | **Ice Archer**: an icicle that slows | **Ember Acolyte**: a lance of embers along a line |
| Brute | **Turnkey**: a cudgel slam with a ring on the floor | **Glacier Brute**: an ice shield you break from behind | **Cinder Guard**: halberd sweep in a half circle |
| Caster | **Wailer**: a hush circle: inside it no ability can be cast | **Chill Wisp**: a frost ring that grows | **Herald's Page**: a banner that hardens the others until it is cut down |
| Room Warden | **The Head Turnkey** | **The Frost Marshal** | **The Cinder Herald** |

Health in hits of the floor's built-for weapon: grunt 4, pack 1-2, ranged 3, brute 12, caster 5, Warden a fight of
about a minute. Blows to kill a player at the floor's step: grunt 9, ranged 8, brute 5, Warden 4.

## 7. Bosses (D16, A13)

Each with the whole package: body, arrival, attacks with tells, phases, death, sounds, bar plate, arena, numbers on
the ladder (damage by gear, `BossHits`), loot. Each arena breaks, and is pasted fresh per run so it is whole again.

**Floor 1: the Sentinel** (id `dungeon_sentinel` kept, everything else new). The prison's last door, walking: a
jailer of riveted iron twice a man's height, a cell door for a chest, a key as long as a man for a maul.
*Arrival:* the hall is empty; the far portcullis lifts, the lamps go out one row at a time, it steps out and the
row behind it lights again. *Attacks:* **Lockdown** (bars shoot up from the floor in lanes, the lanes are drawn
first), **Chain Sweep** (a low sweep to jump or back out of), **Key Slam** (the maul comes down, a ring runs
outward), **Roll Call** (it reads names: Shackled climb out of the floor grates). *Phase 2 at 50 %:* it tears the
hanging cages down: they crash where their shadows fall and stay as cover; pillars break under the Slam. *Death:*
the chest door falls open. It is empty.

**Floor 2: the Frostbound** (id kept, no snowman: D16). A colossus knight the cold entombed where he stood guard
over the anchor chain, half of him still in the ice. *Arrival:* the party crosses the frozen floor to the block of
ice at the hall's end; it cracks from inside. *Attacks:* **Glaive Sweep**, **Icicle Rain** (shadows first), **Rime
Breath** (a cone that leaves walls of ice which block and can be broken), **Stomp** (cracks run through the floor).
*Phase 2 at 60 %:* his armour of ice bursts: faster, the walls fall. *Phase 3 at 30 %:* the frozen floor breaks into
floes over black water; the fight goes on from floe to floe, the floes drift. *Death:* he kneels, and freezes for good.

**Floor 3: the Ashen Sovereign** (new, id `dungeon_sovereign`; Aetherion stays with the Exile, A13). A crowned
figure of ash and ember on the throne at the island's root. *Arrival:* the court of ash kneels along the hall; the
figure on the throne lifts its head, stands, and the throne falls to cinders behind it. *Attacks:* **Decree** (a
mark over each player; where it lands a pillar of embers), **Greatsword Arcs**, **Ember Lances** (lines across the
hall), **Cinder Rain**, **Ash Ring** (rings that close; stand in the gap). *Phases:* at 66 % and 33 % the floor's
outer ring breaks away into the void: the arena shrinks from 97 to 65 to 41 across. In the last phase the Sovereign
burns down to its ember core and fights without the sword. *Death:* the crown falls and rolls to the party's feet;
the ash settles into the shape of a man kneeling.

Fall protection in every breaking arena: a player who falls is set back on the nearest whole floor with a blow of
`BossHits.fixed`, never out of the fight.

## 8. Loot and how items are shown (D20)

- **Reliquaries** are models: a room casket, the Warden's casket, the floor-end Reliquary (its look by grade). They
  open with a lid, a light inside, the find rising and turning; each player sees and takes their own. A Feed note
  names the find. No vanilla chest, no particles, no chat line.
- **Tables** per floor and chest kind in config (`loot.yml`): shares of armour by slot, weapon, Tallies, Core
  shards, the boss's signature piece (Floor 1 the Sentinel's Key, Floor 2 the Frostbound Glaive, Floor 3 the Ashen
  Katana, which stays).
- **Looks:** dungeon weapons as 3-D models (five kinds x three rungs + the signatures), armour icons and trims per
  calling and rung, Cores, shards, Tallies, sigils as own icons. Every new file reaches the served pack (rule 16).
- **Tooltip** by `ITEM_TOOLTIP_SPEC.md`: one stat block, then a small block "In the Deep" / "On the surface" with
  the two values, the calling with its rank, the trait, the core pips, the mark. Both languages.
- **Old items** (pre-beta, no migrations): vestiges, relics, schematics, gear levels are removed and wiped. The
  Aetherion set, the Aetherblade and the void stick leave the dungeon tables and stay with the Exile finale.
  Warped Blade and Bridged Axe leave the tables too (Opus decides their new home; `OPUS.md`).

## 9. The hub: the Undercroft (D1, D2, D19)

A small vault on mmo-d at the foot of the Deepgate's stair, about 64 x 64 inside, enclosed. The arrival stair comes
down into a round vestibule; ahead the hall with the **three floor doors** in a fan (prison iron, frost, ember),
each showing whether it is open for you. Left of the stair the **Keeper** at the map table; right, more than twelve
blocks off, the **Scribe** at the reading desk under the **records wall**; in a side bay the **gear station** (the
Reliquary Bench: infuse Cores, recast, roll traits, join shards; Robb's parked "second anvil"); benches for waiting
parties in the middle. Walking back up the stair is the way home. The old floating isle goes.

The Dungeon skill tree keeps its four lanes; nodes that read removed things are re-pointed: Gear XP -> Tallies
gained, Chest Sight -> shows the run's secrets on the compass map at rank 3, Recharge now also speeds the calling
ability.

## 10. Code

| Module | What |
|---|---|
| AetherionDungeons | new `run` package (pool v3, planner, run engine, gates, room props, objectives, shades, secrets, shrine, grade, HUD, records), `hub` (Keeper, Scribe, station, wall, doors), loot tables; the legacy builders, the old menus and `DungeonKeeperService` are removed |
| AetherionItems | `dungeon` package written new: `DungeonLadder`, `Callings` and their abilities, gear items, traits, marks, recast, Cores and shards, the station's menus, tooltips; anvil route and right-click menus removed; skill tree nodes re-pointed |
| BossEngine | three bosses (definitions, bodies, directors), the monsters' bodies and moves, curve entries, calculator report |
| Docs | `COMBAT_CURVE.md` section rewritten as "The ladder beside the curve", `PROJECT_STATE.md`, `SOUNDS.md`, `OPUS.md` |

Everything compiles and the tests run green in the cloud; nothing goes live from this branch.

## 11. Order of work

Vertical slice (D23): kit and checks -> hub -> **Floor 1 whole** (rooms, monsters, Sentinel, gear rung 1, run
systems, screens, Java) -> Floor 2 -> Floor 3 -> across floors (station, ladder tests, links) -> detail pass ->
config, sounds list, report. Pictures to Robb after the hub and after each floor.
