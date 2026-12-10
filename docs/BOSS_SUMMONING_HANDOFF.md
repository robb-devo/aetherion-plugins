# Boss summoning: concept, rules, homes, and the hooks for the boss overhaul

Written 2026-12-10 (night) by the Opus groundwork thread "Design the boss summoning and vials", for the Fable thread
that overhauls the Exile bosses next (Robb: "die ganzen anderen Bosse, die jetzt schon im Exil quasi verlinkt sind,
angucken, die ebenfalls overhaulen, wie jetzt die T1-Bosse ... die Attacken der Bosse, die Modelle, die Sounds, oben
die Bossbar"). This file says **where every boss lives, how a player gets its key, how it is woken, which rules
hold, and where the overhaul plugs in**. The systems below are built; the bosses' looks are not touched.

Robb's standing rules for every boss (see also `docs/PROJECT_STATE.md`): no vanilla particles (only Core `Vfx`,
`LightPillar`, own displays), no chat and no vanilla title text (HUD notes, caption plate, `HudStage`), no villagers,
real recorded sounds only (vanilla sound events are fine, nothing synthesised), no migrations (old data is wiped),
no glow outline on any display of a fight. "Alles" for a boss means the rite, the entrance, EVERY attack with its
projectiles and tells, the turning point, its minions, its end, its bar and its sounds. The T1 bosses (round
`bosspolish`, PR #362) are the bar to reach.

## 1. The summoning concept in one picture

| Tier | Where the key comes from | Where it is handed in | What wakes |
| --- | --- | --- | --- |
| T1 (mmo-r, Borderlands) | Spirit catcher: every Borderlands kill leaves essence, 15 fill a **Borderlands Spirit** tuned to an unbeaten rite boss (Items `SpiritCatcher`, `RiteTuning` re-tunes) | The altar's grey powder (Items `BorderlandsRiteService`) | Bridge Troll, McNugget, Skuldugery, Hollow Lurker |
| T2 (mmo-r, Crypt/Colosseum) | Crypt essence, 10 fill a **Crypt Spirit** | The Proctor's Colosseum (Items `ColosseumEscortService`) | Pathwarden |
| Exile (mmo-c, `aetherion_exile`) | **Rifts** in the boss's own district fill its **resonance**; a full meter forms the vial. Alternative: the Keeper of The Last Bell brews it from 2 isle finds + 5000 coins. The story step that sends you there wakes it once for free. | The boss's site (below) | Hollow Sun, Seraphine, Helios, Unbroken + Nihil |
| Finale (mmo-c, `ashen_void`) | One **Echo** of each of the four (left with everyone who fought) -> the Keeper brews the Great Doors' vial; or an **Aetherion Summons** (crafted repeat key) | The Great Doors | Aetherion (`dungeon_aetherion`) |

The idea that ties it together: **you earn a boss where it fell**. T1 = the monsters of the waste feed the catcher;
Exile = the evening that froze the island still bleeds through rifts in each boss's district, and closing them is
how you collect that boss's resonance (and read what happened there, one line per closed rift).

## 2. The rules every summon follows (built, all bosses)

1. **Paid on wake, not before.** A key is taken only when its boss really wakes; a refused or failed wake hands it
   back. T1: `BorderlandsRiteService` (since 2026-12-09). Exile: `ExileDoors` takes the vial at the site and gives it
   back on any refusal; the **Last Seed now takes its vial on the plaza** (BossEngine `WorldEaterSite.payForWake`:
   hold the Maw's vial and step onto the plaza), the Maw itself is a free door.
2. **No double spawns.** One of a kind per server (`max-instances: 1`, `BossManager.enforceAllCaps`), the sites
   refuse while their boss is up (`bosses.alive`), the Colosseum never sets a second Pathwarden.
3. **Latecomers join for free.** Hollow Sun: walk into the crater. Seraphine: click the music box while she plays
   and the threads haul you onto her stage (`BossSpawnAccess.join`, BossEngine `BossSpawnAccessImpl.join`).
   Last Seed: the Maw lets you in, the running fight takes nothing. Aetherion: the Great Doors let you through
   while he is up and take nothing (before: the key was spent). Helios is instanced per party (`HeliosModule.enter`).
4. **Credit by damage.** Quest/story credit, Codex, Echoes and the finale's spoils go to the killer and everyone in
   the damage map (`Quests BossKillCredit`, `ExileBrewer.onBossDeath`, `FinaleSpoils`), never to bystanders.
5. **An abandoned boss leaves and gives the key back.** Nobody within reach and no damage for 3 minutes
   (`BossManager.sendAbandonedHome`, `abandon.seconds` / `abandon.radius` / `abandon.templates` in BossEngine's
   config): T1 + Pathwarden (Items gives the spirit back) and now **Hollow Sun, Seraphine and Aetherion** (reach 96
   blocks for these three, they fight in the sky / on a raised stage). The Exile key goes back through Core
   `exile/ExileSummons` (the site records the payer on wake, BossEngine calls `fell` on a death and `left` on any
   despawn of the last of its kind). The Last Seed's guardian leaves when the plaza is empty and its vial goes back
   the same way; Nihil's fight stays open until he falls (the site re-opens the island).

## 3. Where every boss lives

| Boss (template) | Server, world | Home / site (x y z) | Woken by | Director / code today | Max HP (YAML) |
| --- | --- | --- | --- | --- | --- |
| Bridge Troll `bridge_troll` | mmo-r `world` | Borderlands powder altar | Spirit at the altar | `instance/rite/TrollKit` (done) | rite |
| McNugget `mcnugget` | mmo-r `world` | same altar | Spirit | `NuggetKit` (done) | rite |
| Skuldugery `skuldugery` | mmo-r `world` | same altar | Spirit | `SkullKit` (done) | rite |
| Hollow Lurker `hollow_lurker` | mmo-r `world` | same altar | Spirit | `LurkerKit` (done) | rite |
| Pathwarden `pathwarden` | mmo-r `world` | Colosseum ring | Crypt Spirit via the Proctor | `PathwardenDirector`, `rite/WardenFx` (done) | 40 ref |
| **Hollow Sun** `hollow_sun` | mmo-c `aetherion_exile` | The Knight's Fall: Caedmon's sword in the crater, 96.5 99 -111.5 | Vial (hold, right-click the sword); the sword climbs and falls as the star (Core `exile/HollowSword`) | `instance/HollowSunDirector` (WITHER_SKELETON base) | 120 000 |
| **Seraphine** `hanging_saint` | mmo-c `aetherion_exile` | The Little Theatre: music box -35.5 146 69.5; her stage builds itself at -20.5 220 69.5 over the hall | Vial at the music box (80-tick wind-up, `ExileDoors.windMusicBox`) | `instance/saint/*` (`HangingSaintDirector`, `SaintBody`, `SaintStage`, `MusicBox`) | 120 000 |
| **Helios** `helios_herald` then `helios_requiem` | mmo-c, own instanced arenas (`helios/world`) | The Observatory: star ring -126.5 157 -165.5 | Vial at the star ring -> `enterArena("helios")` | `helios/*` (`HeraldScript`, `HeliosScript`, `Requiem`, 20+ attack classes) | 26 000 + 52 000 |
| **Unbroken** `world_eater_unbroken` then **Nihil** `world_eater` | mmo-c, the Last Seed world `world_eater` | The Root-Ground: the Maw -127.5 135 86.5 is the door; the statue kneels on the plaza of the Last Seed | Free door; vial held on the plaza wakes the statue; walking onto the island after it falls wakes Nihil | `instance/worldeater/*` (`WorldEaterSite`, `UnbrokenDirector`, `WorldEaterDirector`, `Serpent`, `SkyRift`) | 12 000 + 45 000 |
| **Aetherion** `dungeon_aetherion` | mmo-c `ashen_void` | Through the Great Doors (-1.5 143 0.5 on the island), arrival 0.5 68 0.5, boss at 0.5 63 73.5 | The finale vial (four Echoes) or an Aetherion Summons; five bell strokes | `instance/AshenSovereignDirector`, `SovereignBody` | 115 000 |
| The Hush `the_hush` | staff only, no place in any world | (none) | `/hush` | `hush/*` | 60 000 |

Story order on the island: Hollow Sun (`LullabyQuests.CAPTAIN`) -> Helios (`HEART`) -> Seraphine (`DOLL`) -> Last Seed
(`SEED`) -> Aetherion. The HP runs backwards against that order (plan doc: 70k/85k/100k/120k/150k rising, Robb has
not decided). The Exile bosses still use the old damage rule (`BossHits` share of the player's own bar): give each a
line in `combat/BossDamage`'s reference table when its fight is rebuilt (see `docs/PROJECT_STATE.md` "Boss hits by
gear"). The Hush has no home; placing it needs Robb's word.

## 4. The rifts (Items `world/ExileRifts`)

- Four districts on `aetherion_exile`, each tied to its boss's vial: CRATER (Hollow Sun, round 44 round 96/-112,
  y 95-132, not within 14 of the sword), THEATRE (Seraphine, box x -53..7 z 45..93, y 142-160, not within 6 of the
  box), OBSERVATORY (Helios, round 22 round -114/-166, y 150-178), GARDEN (Last Seed, round 34 round -124/44,
  y 128-150). A rift finds its own floor (first solid block from the bottom of the band with three free blocks
  over it), 12 to 26 blocks from a player in the district.
- One rift per district at a time, only while somebody is in the district and its boss is not awake (crater,
  theatre). Marked by a Core `LightPillar` (seen within 160 blocks) and a ring in the district's colour; a note
  under the compass for the players in the district.
- Walk within 9 blocks: wave one (3 shades, +2 per extra player up to 3 more), then the core with 2 more. Since
  the boss overhaul (2026-12-10) every shade wears a modelled body (`bossforge/shades.py`, twelve `shade_*` bodies,
  BossEngine `body/Wardrobe` through `BossSpawnAccess.dress`): crater sunguard / guardsman / core Caedmon's echo,
  theatre extra / prompter (floats) / core the lead, observatory watcher / novice / core the astronomer,
  Root-Ground gardener / brood / core the seedling. Base mobs are silent, invisible and unarmed (zombie, vex,
  spider, piglin brute, ravager; no skeleton), with a recorded voice per district. Names, health labels
  (WildlifeLooks), no drops, no burning, leashed to their rift, removed the tick after death, bursts in the
  district's colour.
- Resonance: +1 per shade kill, +3 for the core, +6 for every fighter when the rift closes; 24 makes the vial
  (it appears in the bag with a note naming its site). Count top right (`HudNotes.tally`, key
  `exile_resonance_<boss>`). Stored on the player (`aetherionitems:exile_resonance_<boss>`).
- Each closed rift tells the next of four lines of its district on the caption plate (`ExileRifts.LINES`): the
  storytelling pass can add lines there.
- Config `exile-rifts.*` in the Items config (all optional): `enabled`, `vial` 24, `close-gain` 6, `kill-gain` 1,
  `core-gain` 3, `shade-health` 480, `shade-attack` 46, `core-health` 2200, `core-attack` 72, `engage-radius` 9,
  `wait-seconds` 240, `abandon-seconds` 60, `leash` 26, `cooldown-min-seconds` 40, `cooldown-spread-seconds` 50.
  Start-up line `[Proof] Exile rifts: 4 districts on aetherion_exile ...` on the server that has the Exile.
- Not seen in a game client; the districts' floors come from the old district boxes in `ExileDoors`, not from a
  survey. If a rift never opens somewhere, the log says nothing for it (a found floor logs
  `Exile rift opened in <DISTRICT> at x y z`).

## 5. Hooks for the Exile boss overhaul

- **The rite before the boss stands:** `BossSpawnAccess.prelude(templateId, at, ticks)` (Core API, BossEngine
  `RitePrelude`) is what the Borderlands altar uses. Since the boss overhaul it serves the Exile sites too
  (`instance/rite/ExileRites`: `hollow_sun`, `hanging_saint`, `helios`, `world_eater`, `dungeon_aetherion`); Core
  `ExileDoors` calls it from `begin`, `windMusicBox`, `portal` and `open` and keeps its `Vfx` wind-up as the
  fallback when BossEngine has no rite.
- **Entrance / attacks / turning points / death:** the directors listed in the table. The T1 pattern to copy:
  `instance/rite/Stage`, `Shot` (modelled projectiles, no vanilla projectile under them), `Fx`, `RiteKit.raised` for
  minions, `body/BossBody` + `BodyMoves` + `bossforge` for modelled bodies, `body/BossProps` for props.
- **Bar:** `BarChrome.plate` + `BossBarHud` (one plate per boss, glyph art in `AetherionItems/tools/gen_boss_plates.py`,
  `build_served_pack.py` COPY list + `add_plate_glyphs`). Every Exile boss has its plate since 2026-12-10
  (`plates_exile.png`, SUN, SAINT, HERALD, HELIOS, UNBROKEN, NIHIL, AETHERION).
- **Sky:** `fx/FightSky` + Core `SkyClock` (the exile world's own time is fixed at 12400; HangingSaintDirector has
  its own sky dressing).
- **Damage:** a line per boss in `combat/BossDamage`; `BossHits.fixed` for the few set-share attacks.
- **Particles:** the Exile fights send no vanilla particle of their own since 2026-12-10 (`ShapeFx.puff` goes to
  Core `Vfx`). Core `VeilFog` (one DUST particle) and `AshenSheathDirector` still do, so `particles.none-servers`
  does not carry `mmo-c` yet.
- **Matter:** every display of an Exile boss is a modelled piece (`body/BossBlocks`, `boss-blocks.json`, tool
  `bossforge/exile.py`); `BossSpawnAccess.piece(key)` hands a piece to other plugins (Caedmon's sword in Core).
  State doc section "Every Exile boss in its own matter".
- **Keys and refunds:** `ExileSummons.paid/fell/left` (Core). A new site that takes a key must call `paid` once its
  boss is up; BossEngine already calls `fell`/`left`.
- **Text:** HUD notes (`HudNotes`), caption plate (`HudStage.caption`, `Spoken.line`), action bar lane
  (`ActionBarLane`). The Exile fights' banners and dialog lines are German for a German player (`BossTitlesDe`,
  `BossSay`); about a hundred tell strings on the action bar are still English.
