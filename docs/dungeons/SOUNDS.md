# The Deep: sounds to record

Every sound of the dungeons plays through `Vfx.own` (a recorded sound of the pack, never a vanilla one). None of
the ids below exists yet: until they are recorded, each event plays the stand-in named in its row, an id that is
in `sounds_lullvane.json` today. Lengths are estimates. Prompts are written for the sound generator (mono, no
voice unless named, no music).

Where the stand-in is set:
- run and arena: `AetherionDungeons/src/main/resources/config.yml`, section `sounds` (one row per event; change the
  id there, no code);
- the Sentinel, the Frostbound and the Ashen Sovereign: the `S_*` constants at the top of
  `BossEngine/.../instance/deep/SentinelScript.java`, `FrostboundScript.java` and `SovereignScript.java`;
- callings and the Reliquary Bench: `AetherionItems/.../items/dungeon/` (`CallingAbilities`, `DeepStation`).

`SoundsTest` (AetherionDungeons) fails when a configured id is not in the pack's sound list.

## 1. The Sentinel (Floor 1 boss)

| Proposed id | Length | Played when | Stand-in now | Prompt |
|---|---|---|---|---|
| `boss.sentinel.step` | 0.7 s | each footfall of its arrival | `boss.troll.stomp` | One very heavy iron-shod footstep on stone in a huge vaulted hall, low thud with a short metallic rattle of chains |
| `boss.sentinel.roar` | 2.5 s | it stands in the hall; Roll Call's call; the turn at half health | `boss.troll.arrive` | A giant iron door groaning open as if it were a voice, deep metallic bellow, long hall reverb |
| `boss.sentinel.tell` | 0.6 s | the start of Key Slam and Lockdown | `boss.telegraph` | A big iron key scraped up off stone, rising metallic shimmer, warning cue |
| `boss.sentinel.slam` | 1.4 s | the key comes down | `boss.warden.smash` | A man-sized brass key slammed into a stone floor, huge low boom, stone cracking, grit falling |
| `boss.sentinel.ring` | 0.5 s | the ring running outward (repeats) | `boss.impact` | A shock travelling through flagstones, short dry rumble |
| `boss.sentinel.chain_out` | 0.8 s | the chain is drawn back for the sweep | `hook.shoot` | Heavy chain links dragged fast across stone and pulled taut |
| `boss.sentinel.chain` | 0.9 s | the chain sweeps | `boss.warden.cyclone` | A heavy chain whipped low through the air in a wide arc, deep whoosh with rattling links |
| `boss.sentinel.bars` | 1.2 s | Lockdown: the bars shoot up | `boss.warden.verdict` | Rows of iron bars shooting up out of a stone floor and locking, fast grinding rise and a hard clang |
| `boss.sentinel.read` | 1.5 s | Roll Call: it reads a name | `tut.bell_toll` | One cracked prison bell struck once, dull and close, short decay |
| `boss.sentinel.turn` | 2.0 s | half health: it reels | `boss.phase_turn` | Iron plates buckling, rivets popping, a low metallic groan rising |
| `boss.sentinel.tear` | 1.2 s | it tears cages down | `hook.pull` | Chains hauled hard overhead, links snapping one after another |
| `boss.sentinel.death` | 2.5 s | it is beaten and sags | `boss.warden.death` | A huge iron machine giving out: a long falling groan, plates settling, chains going slack |
| `boss.sentinel.hinge` | 2.0 s | the cell door in its chest swings open | `mine.shaft_gate` | An old cell door swinging slowly open on dry hinges, long thin shriek, a soft clank at the end |
| `boss.sentinel.empty` | 1.5 s | the light behind the bars goes out | `exile.shade_death` | A small flame guttering out in an empty iron room, one hollow breath of air, then silence |

The arena's own events (gate, lamps, cages, pillars, grates, bars) are in section 2.

## 1b. The Frostbound (Floor 2 boss)

| Proposed id | Length | Played when | Stand-in now | Prompt |
|---|---|---|---|---|
| `boss.frostbound.step` | 0.8 s | each footfall out of the tomb | `boss.troll.stomp` | One colossal armoured footstep on thick lake ice, deep thud, the ice creaking under it |
| `boss.frostbound.roar` | 2.8 s | he stands on the lake; the thaw at 60 % | `boss.troll.arrive` | A giant's bellow through a steel helm, hollow and metallic, ending in a frosty hiss, long cavern reverb |
| `boss.frostbound.crack` | 0.7 s | the tomb cracks from inside (repeats) | `exile.saint.shatter` | Thick ice cracking from within, sharp splitting report with a low groan |
| `boss.frostbound.tomb` | 2.5 s | the tomb bursts | `helios.seismic_boom` | A wall of ice exploding outward, huge crack, shards raining onto ice |
| `boss.frostbound.tell` | 0.6 s | the start of Sweep, Icefall, Breath, Stomp and the Leap | `boss.telegraph` | Frost crystallising fast, rising glassy shimmer, warning cue |
| `boss.frostbound.sweep` | 1.0 s | the glaive sweeps | `boss.warden.cyclone` | A huge polearm swung low in a wide arc, deep whoosh with a ringing steel edge |
| `boss.frostbound.raise` | 1.2 s | he raises the glaive for Icefall | `helios.seismic_whine` | Ice singing in a cold vault, high rising whine, distant creaks above |
| `boss.frostbound.icicle` | 0.6 s | each icicle shatters on the ice | `exile.saint.shatter` | A long icicle falling and smashing on ice, bright glassy burst |
| `boss.frostbound.inhale` | 1.3 s | he draws breath | `exile.nihil.inhale` | A colossal breath drawn in through a helm, air rushing inward, frost crackling |
| `boss.frostbound.breath` | 1.6 s | the frost breath | `exile.nihil.breath` | A roaring gale of freezing wind, hiss of ice crystals, howling |
| `boss.frostbound.wall` | 1.2 s | a wall of ice rises; the breath freezes a channel into a bridge | `exile.unbroken.fault` | Ice blocks grinding up out of a frozen lake and locking, deep creak |
| `boss.frostbound.wall_hit` | 0.5 s | a player strikes a wall; a wall breaks | `exile.saint.shatter` | A sword striking thick packed ice, chips flying |
| `boss.frostbound.stomp` | 1.2 s | the stomp | `exile.sun.slam` | A giant armoured boot slamming down on ice, huge low boom, the lake cracking |
| `boss.frostbound.cracks` | 1.0 s | the cracks run out | `exile.unbroken.fault` | Cracks racing across thick lake ice, fast splitting zips |
| `boss.frostbound.leap` | 0.7 s | he leaps | `combat.dash` | A huge armoured body launching, rush of air, rattling plates |
| `boss.frostbound.land` | 1.4 s | he lands | `exile.unbroken.hammer` | A colossal weight crashing onto ice, booming impact, ice spraying |
| `boss.frostbound.turn` | 2.0 s | the thaw at 60 % (he reels) | `boss.phase_turn` | Frozen armour plates cracking free, ice sloughing off steel, a low groan |
| `boss.frostbound.burst` | 1.0 s | the rime bursts off him | `exile.saint.shatter` | A shell of ice bursting off a giant, shards scattering wide |
| `boss.frostbound.impale` | 2.5 s | at 30 % he drives the glaive into the lake | `helios.seismic_boom` | A great blade driven into thick ice, a deep boom, then the whole lake splitting |
| `boss.frostbound.splash` | 0.8 s | somebody falls into a channel | `exile.shade_hit` | A body plunging into freezing black water, a sharp gasp of cold, no voice |
| `boss.frostbound.freeze` | 2.0 s | he is down and the cold closes over the lake and him | `exile.vial_form` | A whole frozen lake sealing over at once, deep crystalline swell, then still air |
| `boss.frostbound.death` | 3.0 s | he kneels and is still | `exile.saint.death` | A frozen giant sinking to one knee, armour settling, ice creeping over steel, wind dying |

The arena's events (the tomb, the floes) are in section 2 (`tomb-break`, `floe-break`, `floe-mend`).

## 1c. The Ashen Sovereign (Floor 3 boss)

| Proposed id | Length | Played when | Stand-in now | Prompt |
|---|---|---|---|---|
| `boss.sovereign.rise` | 2.0 s | the figure on the throne lifts its head | `exile.sun.rite` | Ash shifting and cracking as a seated giant stirs, embers waking with a low warm hum |
| `boss.sovereign.throne` | 2.5 s | the throne falls to cinders behind him | `helios.seismic_boom` | A great stone throne collapsing into ash and embers, deep crumbling boom, sparks |
| `boss.sovereign.step` | 0.8 s | each footfall down the dais | `boss.troll.stomp` | One colossal footstep of a giant in ash-caked plate on stone, a puff of ash, embers crackling |
| `boss.sovereign.roar` | 2.8 s | he stands before his court; after the outer ring; in the ember | `boss.troll.arrive` | A burnt king's bellow, deep and hoarse, a furnace roaring through a helm, long hall reverb |
| `boss.sovereign.tell` | 0.6 s | the start of the Arcs, the Claws and the Ash Ring | `boss.telegraph` | A huge blade drawn back with a rising ember hiss, warning cue |
| `boss.sovereign.arc` | 1.0 s | each greatsword arc | `boss.warden.swords` | A colossal greatsword swung in a wide arc, deep whoosh trailing embers, a ringing edge |
| `boss.sovereign.decree` | 1.5 s | Decree: he names them | `weapon.judgment_toll` | A deep royal bell struck once in a burnt hall, the air heating |
| `boss.sovereign.pillar` | 1.2 s | a pillar of embers comes down in a circle | `weapon.judgment_verdict` | A column of fire slamming down from above, roar and crackle |
| `boss.sovereign.lance_draw` | 1.4 s | the Ember Lances are drawn | `helios.lance_charge` | Lines of embers igniting across stone, a rising hiss |
| `boss.sovereign.lance` | 1.2 s | the lances burn | `weapon.judgment_beam` | Fire racing along straight lines across a floor, a roaring whoosh |
| `boss.sovereign.summon` | 1.5 s | the Cinder Rain is called | `boss.skull.inferno` | A greatsword raised to a dark sky, a deep ember rumble gathering overhead |
| `boss.sovereign.cinder` | 0.8 s | each cinder lands | `exile.sun.slam` | A burning chunk of coal smashing onto stone, sparks bursting |
| `boss.sovereign.plant` | 1.4 s | the sword is driven into the floor (Ash Ring; the rings break) | `exile.unbroken.hammer` | A huge blade driven into a stone floor, a booming crack, stone grinding |
| `boss.sovereign.ash_ring` | 1.5 s | a ring of fire closes on him | `exile.sun.nova` | A ring of fire racing inward over stone, a roaring hiss |
| `boss.sovereign.rumble` | 1.5 s | a ring is about to break (repeats) | `mine.cave_rumble` | Deep stone groaning under strain, grit trickling into a void |
| `boss.sovereign.ring` | 2.5 s | a ring breaks away | `helios.seismic_boom` | A vast stone floor breaking away into a void, a deep crack, rubble falling far |
| `boss.sovereign.turn` | 2.0 s | 66 % and 33 % (he reels) | `boss.phase_turn` | A giant of ash staggering, ash cascading off him, a low groan |
| `boss.sovereign.shed` | 1.0 s | the ash bursts off him | `exile.saint.shatter` | A crust of ash and armour bursting off a burning body |
| `boss.sovereign.kindle` | 2.5 s | he burns down to his ember core | `helios.supernova` | A furnace igniting with a great whoomph, roaring flame settling to an intense hum |
| `boss.sovereign.claw` | 0.8 s | Ember Claws strike | `combat.heavy` | Burning claws raking through air, a fiery whoosh with crackle |
| `boss.sovereign.fall` | 0.8 s | somebody falls into the void and is set back | `exile.shade_hit` | A body dropping into a void, a rush of hot air, a hollow thump |
| `boss.sovereign.death` | 3.0 s | he is beaten and goes down on one knee | `exile.sun.death` | A burnt king sinking to one knee, ash sliding, embers dimming, a long last breath |
| `boss.sovereign.crown` | 1.2 s | the crown falls, rolls and comes to rest | `exile.aetherion.bell` | A heavy gold crown striking stone, ringing, rolling to a stop |
| `boss.sovereign.ash` | 2.0 s | the ember goes out and the ash settles | `exile.vial_form` | Embers dying all at once, ash settling with a soft sigh, then silence |

## 2. The run and the arena (`config.yml` `sounds`)

| Proposed id | Length | Played when | Stand-in now | Prompt |
|---|---|---|---|---|
| `dungeon.floor_arrive` | 2.5 s | entering a run's lobby | `ui.place_card` | Low stone hall ambience swell, distant drip, one soft deep chime |
| `dungeon.ready` | 0.5 s | a player confirms ready | `ui.confirm` | Short iron latch click with a small bright ring |
| `dungeon.run_start` | 2.5 s | the Gate Warden starts the run | `hub.horn` | Single deep prison horn in a stone corridor, long tail |
| `dungeon.gate_open` | 2.0 s | a room gate rises | `mine.shaft_gate` | Heavy iron portcullis grinding up, chain rattle, stop thud |
| `dungeon.gate_shut` | 1.5 s | a room gate drops | `mine.shaft_gate` | Heavy iron portcullis dropping, hard clang on stone |
| `dungeon.room_wake` | 1.5 s | a room wakes | `boss.telegraph` | Low ominous swell, chains stirring, cut short |
| `dungeon.room_clear` | 1.5 s | last wave of a room dies | `ui.quest_done` | Tension released: soft low bell and settling dust |
| `dungeon.mob_spawn` | 0.8 s | a monster appears | `exile.rift_open` | Dry ghostly whoosh rising from the floor |
| `dungeon.mob_death` | 1.0 s | a monster dies | `exile.shade_death` | Armoured body collapsing into dust, short exhale |
| `dungeon.tell` | 0.6 s | any monster move's warning | `boss.telegraph` | Sharp rising metallic shimmer, warning cue |
| `dungeon.lunge` | 0.5 s | Lunge | `combat.dash` | Fast cloth and armour rush forward |
| `dungeon.leap` | 0.6 s | Pack Leap | `combat.dash` | Light quick jump whoosh with claw scrape |
| `dungeon.hook_throw` | 0.7 s | Hook Drag, throw | `hook.shoot` | Chain hook thrown, links whipping out |
| `dungeon.hook_catch` | 0.4 s | Hook Drag, hit | `hook.grab` | Iron hook biting into armour |
| `dungeon.hook_pull` | 0.9 s | Hook Drag, pull | `hook.pull` | Chain hauled taut and dragged over stone |
| `dungeon.slam` | 1.0 s | Slam | `boss.troll.stomp` | Huge mace hitting a stone floor, low boom, grit |
| `dungeon.hush` | 1.5 s | Hush | `exile.saint.thread` | Air sucked away, muffled reversed whisper |
| `dungeon.thrust` | 0.5 s | Spear Thrust | `combat.slash` | Long spear stabbing through air, steel ring |
| `dungeon.icicle_throw` | 0.5 s | Icicle, throw | `weapon.bow_cinder` | Brittle ice shard flung, thin whistle |
| `dungeon.icicle_hit` | 0.5 s | Icicle, hit | `exile.saint.shatter` | Small ice shard shattering on armour |
| `dungeon.shield_break` | 0.9 s | Ice Shield breaks | `exile.saint.shatter` | Thick ice plate cracking and bursting |
| `dungeon.frost_ring` | 1.5 s | Frost Ring | `helios.seismic_whine` | Ring of frost racing outward, crystalline hiss |
| `dungeon.flurry` | 0.9 s | Flurry | `combat.slash` | Three fast blade cuts in a row |
| `dungeon.burst` | 0.7 s | Rush Burst | `boss.impact` | Short fiery pop with a pressure thump |
| `dungeon.lance` | 1.2 s | Ember Lance | `weapon.judgment_beam` | Line of embers igniting along the floor, roar then crackle |
| `dungeon.sweep` | 0.8 s | Halberd Sweep | `combat.heavy` | Wide heavy polearm swing, deep whoosh |
| `dungeon.banner_plant` | 1.2 s | Banner planted | `hub.horn` | War banner pole driven into stone, cloth snap, short rally horn |
| `dungeon.banner_fall` | 0.9 s | Banner destroyed | `weapon.axe_lodge` | Wooden pole cracking, cloth falling |
| `dungeon.player_hurt` | 0.4 s | a monster's blow lands | `combat.player_hurt` | Blunt hit on leather and mail, short thud, no voice |
| `dungeon.player_fall` | 1.5 s | a player becomes a shade | `exile.shade_hit` | Body dropping, breath leaving, cold hollow tone |
| `dungeon.shade_rise` | 1.5 s | a shade is raised | `exile.vial_form` | Warm breath returning, rising soft choir note |
| `dungeon.run_lost` | 3.0 s | whole party down | `tut.bell_toll` | One slow cracked prison bell, long decay |
| `dungeon.run_won` | 3.0 s | boss dead | `ui.level_up_big` | Triumphant low brass and bell in a stone hall |
| `dungeon.end_card` | 0.8 s | the end card opens | `ui.scroll_open` | Parchment unrolling with a wax-seal tap |
| `dungeon.secret_hit` | 0.4 s | hitting a secret wall | `mine.strike_good` | Hollow-sounding stone struck |
| `dungeon.secret_break` | 1.2 s | a secret wall breaks | `mine.ore_break` | Thin stone wall crumbling inward |
| `dungeon.shrine` | 2.0 s | a shrine is approached and opened | `exile.saint.rite` | Quiet sacred hum with a single struck bowl |
| `dungeon.oath` | 1.0 s | an oath is taken | `ui.skill_node` | Solemn seal pressed, low resonant note |
| `dungeon.casket_rise` | 1.2 s | a casket rises after a clear | `mine.lift_arrive` | Stone box grinding up out of the floor |
| `dungeon.casket_open` | 1.0 s | a casket or Reliquary lid opens | `boss.loot` | Heavy iron-bound lid creaking open, faint shimmer |
| `dungeon.find` | 0.6 s | each find shown | `ui.reward` | Small bright coin-and-gem chime |
| `dungeon.key` | 1.2 s | the Warden's key drops | `mine.forge_done` | Large iron key ringing on stone, settling |
| `dungeon.boss_wake` | 3.0 s | the boss is called | `boss.appear` | Massive presence waking, deep rumble into a roar-like swell |
| `dungeon.arena_gate` | 3.0 s | arena great gate | `mine.shaft_gate` | Enormous double gate slamming, hall echo |
| `dungeon.lamps_off` | 1.0 s | a lamp row goes dark | `ui.journal_close` | Row of flames snuffed one after another |
| `dungeon.lamps_on` | 1.0 s | a lamp row relights | `ui.journal_page` | Row of oil lamps catching fire in sequence |
| `dungeon.cage_fall` | 1.5 s | a hung cage drops | `exile.unbroken.hammer` | Chain snapping, iron cage crashing onto stone |
| `dungeon.pillar_break` | 2.5 s | a pillar breaks | `mine.cave_rumble` | Stone pillar cracking and collapsing, rubble |
| `dungeon.tomb_break` | 2.5 s | the Frostbound's tomb breaks (event `tomb-break`) | `exile.saint.shatter` | A tomb of ice shattering in a stone vault, a heavy burst and shards skittering over a frozen lake |
| `dungeon.floe_break` | 1.8 s | a seam of the lake breaks (event `floe-break`) | `helios.seismic_boom` | Thick lake ice splitting along a line, a deep crack, black water slopping up |
| `dungeon.floe_mend` | 1.6 s | a seam freezes over again (event `floe-mend`) | `exile.vial_form` | Water freezing over in a slow rush, crystals singing, the cold settling |
| `dungeon.throne_fall` | 2.0 s | the throne of the Floor 3 arena falls to ash (event `throne-fall`) | `exile.saint.shatter` | A stone throne crumbling into ash, a dry collapse and settling cinders |
| `dungeon.ring_break` | 3.0 s | a ring of the throne hall breaks away (event `ring-break`) | `mine.cave_rumble` | A great floor tearing away from its walls, a long rumble, rubble falling into the dark |
| `dungeon.grate` | 1.0 s | a floor grate opens or shuts | `mine.shaft_gate` | Iron floor grate sliding, sharp scrape |
| `dungeon.bars_up` | 1.0 s | Lockdown's bars stand (event `arena-bars`) | `mine.shaft_gate` | Iron bars locking upright in stone sockets, ringing clang |
| `dungeon.bars_down` | 1.0 s | Lockdown's bars sink (event `arena-bars-down`) | `mine.shaft_gate` | Iron bars sliding back down into the floor, grinding, soft thud |
| `dungeon.hub_door` | 2.0 s | a floor door in the Undercroft opens | `hub.moon_gate` | Great stone door unsealing, low airy rush |
| `dungeon.stair_out` | 1.5 s | leaving by the stair | `hub.pad_launch` | Footsteps up stone stairs fading into open air |
| `dungeon.deny` | 0.4 s | a refused action | `ui.deny` | Dull locked-door rattle |

## 3. Callings and the Reliquary Bench (AetherionItems)

| Proposed id | Length | Played when | Stand-in now | Prompt |
|---|---|---|---|---|
| `deep.calling.stand_fast` | 1.2 s | Bulwark casts Stand Fast | `combat.parry` | A heavy iron tower shield slammed onto stone, short metallic ring, low thud, dry vault reverb |
| `deep.calling.slip` | 0.6 s | Shade casts Slip | `combat.dash` | A quick cloth whoosh and a soft breath of air, a cloak vanishing past the ear |
| `deep.calling.warcry` | 1.5 s | Vanguard casts Warcry | `hub.horn` | A short rough war horn with one drum hit under it, rallying, stone hall reverb |
| `deep.calling.mend` | 1.8 s | Sanctuary casts Mend | `hub.chime` | A warm chord of soft glass bells swelling and settling over a gentle hum, no melody |
| `deep.calling.totem` | 1.4 s | Spiritbind plants the Totem | `mine.lull_resonate` | A wooden stake driven into stone, then a low hollow spirit hum rising, eerie but calm |
| `deep.calling.cleave` | 0.5 s | Vanguard's third hit | `combat.heavy` | A wide blade sweep through air with a brief metallic bite at the end |
| `deep.calling.wisp` | 0.4 s | Spiritbind gains a wisp on a kill | `pet.catch_success` | One tiny glassy ping with an airy tail, a small spirit lighting up |
| `deep.station.core_set` | 1.0 s | a Core is set into a piece | `mine.forge_done` | A gem pressed into a metal socket: a click and a short crystalline ring |
| `deep.station.join` | 1.2 s | ten shards joined into a Core | `mine.forge_done` | Stone shards grinding together and fusing, low hum ending in one clear ping |
| `deep.station.recast` | 1.5 s | a piece recast to another calling | `mine.forge_hammer` | Two hammer blows on hot metal and a hiss of quenching |
| `deep.station.reroll` | 0.8 s | a trait rolled again | `ui.skill_node` | A rune stone turned over on a stone bench with a faint shimmer |

A hushed or cooling sigil and a refused bench click play `ui.deny`, which can stay.

## 4. Still vanilla in the engine (not the dungeons' own)

`BossGuard.melee` plays a vanilla armour sound when a boss winds up its plain blow, for every boss of the engine.
That is the engine's and not changed here; it wants an own sound (`boss.windup`) for all bosses at once.
