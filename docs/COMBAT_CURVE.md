# The combat curve (2026-12-15)

Robb after the Dixtroy run (2026-12-15): the Hollow Sun's set without a single booster made the Hollow Sun easy for two
barely levelled players, yet its ~20 attack was quickly beaten by the cheapest armour with a few boosters. Endgame
gear must be good, never invincible; bosses must hit hard and stay beatable; stats must mean something; better gear
and higher rarities get more out of boosters. This page is the curve that answers it and the guideline for every other
system (the other strands, the dungeon rebuild, the final balance run).

## Where the numbers live

| what | where |
|---|---|
| booster shares, boss pressure, the item invariant | `AetherionItems/.../item/CombatCurve.java` |
| crafted ladders (Combat I..V and every strand's sets) | `BalanceTargets` via `StarterSetBalance.currentBase(id)` |
| every boss piece (drops, Fence uniques, Exile sets, Ironhide) | `AetherionItems/.../item/BossGearBalance.java` |
| boss tier, combat health, plain-blow strength | `BossEngine/.../combat/BossCurve.java` (config `curve.health.<id>` overrides, 0 = boss file) |
| boss blow size (reference health) | `BossEngine/.../combat/BossDamage.java` (config `damage.reference-health.<id>`) |
| the blow formula, phase fury | `BossHits.byGear`, `BossHits.fiercer`, `combat/Fury` |
| the calculator | `BossEngine/src/test/.../combat/CombatCurveReportTest.java` |
| the item-side checks | `AetherionItems/src/test/.../item/CombatCurveTest.java` |

Run the calculator: `mvn -pl BossEngine -am test -Dtest=CombatCurveReportTest -Dsurefire.failIfNoSpecifiedTests=false`.
It prints the tables below and writes them to `BossEngine/target/combat-curve-report.md`, then holds the rules.

## Tiers

One ladder, about x1.7 toughness and x1.65 damage a step (toughness = (20 + Health) x (100 + Defense) / 100, the
health a player has against a blow that defense divides).

| tier | gear | built for it (boss) | drops (one tier up) |
|---|---|---|---|
| T1 | Simple (Morningbell) | | |
| T2 | Combat I | the four rites (Borderlands) | T3 |
| T3 | Combat II | | |
| T4 | Combat III, Ironhide (crafted tank, x1.28) | Pathwarden | T5 |
| T5 | Combat IV | the Exile (Level 75 and the Pathwarden first) | T6 |
| T6 | Combat V, the four Exile sets | | |
| T7 | free for the dungeon rebuild (the Aetherion set sits here today, x1.46 Combat V) | dungeon bosses | |

Rule: a boss drops gear one tier above the tier it is built for. Rite drops are Combat II level (mean x1.21 the Combat II
sword), the Pathwarden's Combat IV (x1.16), the Exile's Combat V and a little over (weapons x1.22; sets: Hollow Sun
toughness x1.15, Helios x1.10, Worldhide x1.06, every number of theirs at least Combat V's; Seraphine is the light set,
x0.59, crit and speed). The two Fence uniques without a drop (Hollow Longbow, Staff of Technical Difficulties) hang on
rite bosses, so they are T3 too (they were 88 and 72 damage, Combat V level).

## Boosters

On combat stats (Damage, Defense, Health, Crit Chance, Crit Damage, Attack Spread) a booster adds a share of the
piece's OWN base, never a flat: Coal 1.25 %, Iron 1.9 %, Gold 2.75 %, Diamond 3.6 %, Lapis (Health), Oak (Crit
Damage), Birch (Crit Chance), Redstone (Attack Spread) 3.6 %. A full piece (14) is +50 %, with four Bonegrafts (18)
+65 %. The smallest step of the ladder is x1.55 (damage, Combat IV to V), so a fully boosted piece never passes the
next tier, a cheap piece can never be boosted far, and better gear (bigger base, higher rarity) gains more from the
same booster. Mining Power, Fortune and the gathering specials (Emerald, Glowstone, Wheat, Carrot) keep their flats
per rarity (`BoosterStats`); tools of the gathering strands are not shaped by the curve (`CombatCurve.shapes`).
A booster only fits where it raises something (`BoosterApplier.changesSomething`: Lapis on Simple armour, which has
no Health, is refused); the tooltip's "Fits" line and Ansel's shelf on Morningbell follow the same rule.

Before: a flat per rarity on Damage AND Defense of every piece. A Combat I helmet with 14 Diamond had 43 Defense and
40 Damage, the Hollow Sun's helmet 51 and 17. Now: 6 and 1.5 against 37 and 13. An upgrade carried the flats and
multiplied them each step (Combat I to V with 14 Diamond: 402 damage on a helmet); now it rebuilds from the new
piece's base (15).

Invariant on every item: combat stat = base x (1 + sum of its booster shares). `CombatCurve.restamp` puts every older
item on it once (PDC `combat_curve_rev`; exact base from the tables where there is one, else the old flats taken off),
socketing, removing and upgrading keep it. Raise `CombatCurve.REV` when the tables' combat numbers change; when a share
changes, items without a table base must be divided by the old shares (see the javadoc).

Boss pieces hold the share of the rarity they drop with (`BossGearBalance.bornRarity`), so the tooltip shows what they
give; an infusion adds only what it raises the rarity over that (`DungeonCore.statMultiplier`: a Legendary rite drop
infused to Mythic x1.16 / 1.10). Before, every infusable piece got x1.05 to x1.16 on top of what its tooltip said.

## Bosses

Blow = reference x (22 % + 0.42 % x strength, strength counted 5..320) x 100 / (100 + Defense), at least 2 % of the
player's health; later phases scale the share (Fury 1.0 / 1.2 / 1.4). Rule: in the gear of its tier without boosters
a boss kills in 3 plain blows (the rites 4), a tier under in 1-2, a tier over in 5-6; full boosters add a quarter to
three quarters more life (about two blows). Health: what a player of its tier (half the boosters, half the extras)
takes down in its target time.

| boss | tier | reference (was) | health (was) |
|---|---|---|---|
| Bridge Troll, Hollow Lurker, McNugget, Skuldugery | T2 | 60 | 3,000 |
| Pathwarden | T4 | 50 (40) | 24,000 (52,000) |
| Hollow Sun | T5 | 350 (260) | 70,000 (120,000) |
| Seraphine, the Hanging Saint | T5 | 260 (180) | 70,000 (120,000) |
| Helios: Herald / Requiem | T5 | 220 / 260 (150 / 180) | 15,000 / 30,000 (26,000 / 52,000) |
| World Eater: Unbroken / Nihil | T5 | 260 / 275 (180 / 190) | 7,000 / 26,000 (12,000 / 45,000) |
| Aetherion (dungeon) | T7 | 290 (200) | boss file |

Boss pressure: for 6 s after a boss blow, natural regeneration and lifesteal heal 35 %
(`CombatCurve.BOSS_PRESSURE_SUSTAIN`; BossEngine marks its blows as true damage, `HealthListener` notes them).

### The calculator's output (2026-12-15)

Plain blows that kill (no / half / full boosters: 0 / 7 / 14 a piece; armour all Lapis but one Diamond, sword
Diamond). Band build = tier gear, 7 boosters a piece, half the tier's usual extras.

| boss | tier | tier under | own tier | tier over | band build solo | duo | gear only | a tier further, solo |
|---|---|---|---|---|---|---|---|---|
| rites (each) | T2 | 1/1/1 | 4/4/4 | 6/7/8 | 1:57 | 1:19 | 2:39 | 1:04 |
| Pathwarden | T4 | 2/2/3 | 3/4/5 | 6/7/8 | 4:05 | 2:45 | 6:21 | 2:01 |
| Hollow Sun | T5 | 2/2/3 | 3/4/5 | 5/6/8 | 5:54 | 3:59 | 10:04 | 3:00 |
| Seraphine | T5 | 2/3/3 | 3/4/5 | 5/7/8 | 5:54 | 3:59 | 10:04 | 3:00 |
| Herald | T5 | 2/3/3 | 4/5/6 | 6/8/9 | 1:16 | 0:51 | 2:09 | 0:38 |
| Helios | T5 | 2/3/3 | 3/4/5 | 5/7/8 | 2:32 | 1:42 | 4:19 | 1:17 |
| Unbroken | T5 | 2/3/3 | 3/4/5 | 5/7/8 | 0:35 | 0:23 | 1:00 | 0:18 |
| Nihil | T5 | 2/2/3 | 3/4/5 | 5/6/7 | 2:11 | 1:28 | 3:44 | 1:07 |

The Hollow Sun against his own set (with a Combat V sword): plain 6, in the Collapse 4; fully boosted 9 / 6
(was 16 / 12 without boosters).

| gear | max HP | defense | toughness | damage | DPS on a boss |
|---|---|---|---|---|---|
| Simple / +14 | 20 / 20 | 7 / 11 | 21 / 22 | 10 / 15 | 9 / 14 |
| Combat I / +14 | 58 / 76 | 22 / 23 | 71 / 93 | 19 / 26 | 19 / 26 |
| Combat II / +14 | 88 / 120 | 38 / 39 | 121 / 167 | 33 / 44 | 34 / 46 |
| Combat III / +14 | 136 / 190 | 66 / 68 | 226 / 320 | 57 / 76 | 63 / 84 |
| Combat IV / +14 | 190 / 270 | 108 / 112 | 395 / 571 | 93 / 123 | 116 / 153 |
| Combat V / +14 | 242 / 346 | 172 / 178 | 658 / 962 | 144 / 190 | 211 / 278 |
| Hollow Sun set / +14 | 265 / 380 | 186 / 193 | 758 / 1111 | 150 / 197 | 287 / 376 |

## The calculator's assumptions (set them from real fights)

Player side, in `CombatCurveReportTest`: 1.6 full sword swings a second, 55 % of a fight spent hitting, combo
finisher x1.06 on average, +35 % boss health per extra player. Extras a player of each tier usually has besides gear
(damage, health, defense, crit chance, crit damage, boss bonus): T2 6/8/0/0/0/0, T3 10/15/5/0/10/5 %, T4
35/30/10/2/22/5 % (Combat ~30, charm I, a pet), T5 61/75/10/8/42/10 % (Level 75, Combat ~45, charm II, pet L50), T6
90/109/15/13/66/15 % (charm III, pet L80, full tree). Pets, charms, the skill tree and levels are budget slices on top
of gear: if one of them grows, the curve's fight times shrink; the final balance run measures them with the fight log
(`plugins/BossEngine/fight-log.csv`, `docs/tools/fight_log_report.py`) and sets these numbers from it.

## Room for the dungeons

The dungeon rebuild plugs in at T6 (entry, Combat V) and T7 (its own top tier, the Aetherion set's place today):
dungeon gear one tier over the dungeon boss it drops from, dungeon bosses with a `BossCurve` entry (tier, health,
strength) and a reference in `BossDamage`, its numbers in a table like `BossGearBalance`. Untouched until then: the
dungeon pieces (Aetherion set, Aetherblade, Ashen Katana, void stick, dungeon weapons and callings), the dungeon level
and core multipliers, dungeon bosses' health.

## Not changed here

Mob numbers outside bosses, pets, charms, the skill tree, levels, the gathering boosters' flats, recipes (the curve
needed none), the Exile weapons' numbers (already T6), Ironhide's role.

## Rules the tests hold

- `CombatCurveTest` (Items): a full piece is +50.4 % (+64.8 % with Bonegrafts); boosters never pass the next tier;
  an upgrade carries the boosters, not their old growth; socketing and taking out are exact; old items lose their
  old flats; boss drops sit one tier above their boss; the Exile sets sit on Combat V and show at least its numbers;
  boss pieces show what they give; Ironhide is a T4 tank.
- `CombatCurveReportTest` (BossEngine): no armour = 1 blow; a tier under 1-2; own tier 3 (rites 4, Herald 3-4); a tier
  over at least 2 more; full boosters x1.25..x1.75 life; the Hollow Sun's set 5-7 plain blows, at most 10 fully
  boosted; band-build fight times within 30 % of their targets (rites 1:45, Pathwarden 3:45, Hollow Sun and Seraphine
  5:20).
- `BossHitsTest` (BossEngine): the blows per gear for the rites, the Pathwarden and the Exile.
