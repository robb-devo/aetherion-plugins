# UI pass: everything else to the Journal's standard

State 2026-12-12 (cloud session, Opus, read-only scan of `main` 7587f991 = PR #407). Nothing here is built; this file
is the map for the next visual pass. Robb on the two passes before (skill pages + trees, then the whole Journal with
motion, seals, breadcrumb strip, ink + brass tooltips): he loves them. Now **everything else a player sees** gets the
same look and the same feel.

Read before you start, in this order: this file, `docs/journal/STRUCTURE.md`, `docs/skilltree/HANDOFF.md` (how the
pages draw, the ui-probe, the kick bug), `docs/UI_SYSTEM.md` (the screen's zones; they are law, a restyle never moves a
thing into another zone).

## What is already done (do not redo)

| Done | Where |
|---|---|
| Journal (live 2026-12-12, Robb tested it: the reference; his follow-ups are section 0): seven spreads, every sub-page (Stats, Skills, Pets, Aetherlex, a pet's page, Storage, Loadouts, Codex + its four books + entries, Chronicle page, Handbook line, Teleports, Recipes, Crafting, Anvil, Shop + shelves, Bazaar, Auction House, List item, Confirm) | `JournalMenu`, `JournalPage`, `ManagerChrome`, `PageMotion`, `docs/journal/STRUCTURE.md` |
| Skill list + six trees, transitions, lesson focus ring | `SkillPages`, `SkillArt`, `tree_anim.py` |
| Tooltips everywhere (ink box, brass line) | `gen_tooltip.py` (1.21.1: `rendertype_gui.vsh`; newer: tooltip sprites) |
| DEV menu | `DevLook`, `DevTheme` (staff only) |
| The seal on every kit page (`gen_gui_chrome.draw_seal`), new lines fading in on every kit page, vanilla's "Inventory" label hidden behind every kit page | `gen_gui_kit.py`, `PageMotion` (any title of the kit, even without a token) |

So every menu below that draws through `ChromePage` already has the new seals and the soft fade-in. What it does
**not** have: the Journal's leather + paper leaf, the plate in the reader's language, the breadcrumb strip, Back on
the folded corner, the token motion (unfold, fold, glide, page turn). The HUD, the talk UI, the screen cards and the
vanilla screens have none of the new look.

## The building blocks to reuse

| Block | What it gives you |
|---|---|
| `JournalPage.leaf(theme, rows, chapter, plate)` + `Leaf.layout("BBB.SSS. ...")`, `.mark`, `.call`, `.order`, `.legacy()` | A sub-page in the Journal's leaf: chapter frame, leather, two pages + spine, folded corner (Back, slot 45 / bottom left), ribbon tail, plate, captions, call ring; carries a `PageMeta` token so `PageMotion` moves it. **`chapter` may be `null`**: a book of its own in a theme's frame. `DevLook.show` does exactly that (`JournalPage.leaf(theme, ROWS, null, plate)`), copy its pattern for boards that are not in the Journal |
| `JournalPage.open(player, inv, fallbackTheme, chapter, label, order, marks)` | The one-call version for a menu the Journal leads to (reads marks off the inventory, hides fillers, dresses nav buttons) |
| `ChromePage.Mark` POCKET / SEAL / BUTTON, `ChromePage.call(item)`, `spacer()`, nav icons `BACK/PREV/NEXT/CLOSE` (CMD 7720..7728) | What sits under a slot; the call ring; invisible fillers |
| `ChromePage.Theme` (AETHER, PETS, CASINO, ROULETTE, GUILD, ISLAND, TRADE, DUNGEON, QUEST, FARM, FISH, FORAGE, MINE, FORGE, BETA, STORAGE) | Frame accents, order mirrored in `THEMES` of `gen_gui_kit.py` |
| `gen_journal_art.py` (spread, leaf 0xE451.., tails, crumbs, plate letters, call ring), `gen_gui_kit.py` (font `aetherion:kit`), `gen_gui_chrome.py` (`draw_seal`, palette INK `#3b2a1a`, GOLD `#f4d27a`, GOLD_DEEP `#c79a3a`) | The art. `gen_tooltip.py`: INK `#181310` (alpha F6) + brass `#D9AE52` -> `#8E692A`: the ink + brass for anything that floats (HUD plates, talk, cards) |
| `PageMotion` + `PageMeta` + `journal_anim.py`; `tree_anim.py` roles (fade, glide, wipe, pop, ring, pulse) | Motion by recolouring glyphs (text shader + game tick). Numbers in `journal-art.json` / `skilltree-art.json` |
| `InventoryVeil` (Core) | Hides the player's inventory rows while a read-only page is open (skill pages); `InventoryVeil.retitle` for in-place retitles. Never on a page where the player moves items in or out |
| `HudStage` (Core) + `ScreenArt` (Items) | The middle-of-screen card zone (place card, caption plate, film frame, place banner), drawn by the carrier, fixed size (no GUI scale) |
| `render_title.py` (inventory titles, no client), `hud_preview.py` + `HudSceneSamplesTest` (HUD screens, no client), ui-probe (real 1.21.1 client) | Checking (see the end) |

## Inventory of what is left

Priority = how often a player sees it: **A** every minute or every NPC, **B** every session on the main path, **C**
some sessions, **D** rare or late game. "EN only" = the file has no German today (the Journal's rule 3: plate and way
in the reader's language).

### 0. Journal follow-ups from Robb's live test - do these first

Robb tested the new Journal live on 2026-12-12 ("wirklich insane", "sehr schön aufgeräumt"). It stays the reference.
He found four things; the first three belong to this pass, before the HUD, because every later step copies the
Journal's look.

**0a. Stats page** (Character › Stats). Code: Items `menu/StatsOverviewGUI` (14 stats in `STATS`), title
`ManagerChrome.title(Page.STATS, captions)`, art `gen_gui_chrome.py` `PAGES['stats']` (`STATS_TILES`). Today: a
seal in every other column of rows 0, 2 and 4, the value as a caption under it. What is wrong (his screenshot): the
captions are wider than the 36 px between two seals and run into each other ("37.12%264.48%" = Crit Chance and Crit
Damage at slots 6 and 8), the spine runs through column 4 under a seal, and the vanilla icons (glistering melon,
shield, ghast tear, blaze powder, sugar, redstone, rabbit foot, emerald, golden hoe, lead, fishing rod, cod) do not
say which stat they are. Robb: cleaner, maybe a short label, own icons. Suggestion: write the stats as the spreads
write their lines (icon, name, value on one ruled line; body and combat on the left page, gathering, pets and fishing
on the right), own stat icons (`gen_gui_icons.py`), values short (whole numbers where the decimals say nothing) and a
test that no caption is wider than its room in both languages. The 14 capabilities, the values and the tooltip stay.

**0b. Atlas pages.** The Atlas spread's lines open Teleports (Hub `menu/SpawnMenu`, already a Journal sub-page),
Dungeons / Exile / Capital (commands) and the isles' books: Grove (Foraging `isle/ForageMenus`, `/grove`), Mine Isle
(Mining `isle/MineMenus`, `/mineisle`), Origin (Hub `origin/OriginMenus`, `/origin`), Lullveins (Mining
`lullveins/LullJournal`, `/lullveins journal`). Those four are kit pages of their own plugins with their own exits:
Origin's is an `OAK_DOOR` "Close" in slot 49 (the door at the bottom middle Robb saw), Grove has a `BARRIER` Close or
an `ARROW` Back in 49 (26, 44 on its smaller pages), the Lullveins page a `BARRIER` Close in 49. Robb: they look old,
feel random rather than helpful, and there is no common Back. Do:
- Open each as a Journal sub-page of ATLAS, the way `SpawnMenu` does Teleports (`JournalPage.open(player, inv,
  theme, Chapter.ATLAS, "Atlas · Origin", order, marks)`), also when opened by its command, so the strip reads
  "Atlas › Origin" and their own sub-pages one level deeper.
- Back on the folded corner (slot 45 on six rows), one level up; from a book's front page to the Atlas spread
  (Mining and Foraging depend on Items: `ManagerNav.openManager(player, Chapter.ATLAS)`; Hub has no Items
  dependency, copy `SpawnMenu.openManager`). Remove the door and every Close button: Esc closes (STRUCTURE rule 4).
- Make the content help: what this place is, where the player stands on it, what to do next there, how to get
  somewhere (the wayfinder lines). Fewer, clearer lines in the Journal's line style instead of a grid of seals.
  The functions behind the buttons (wayfinder targets, tours, claims, compass on/off) stay.
- Hub's and Mining's isle books are also reached in the world (NPCs, boards); those entries keep working and land on
  the same pages.

**0c. The Journal's home: one main page, bookmarks at the far left.** Robb: "minimal umbauen, dass es quasi 1
Hauptseite gibt; mittig bzw. links die Kategorien bzw. Seiten, ganz links die Bookmarks". Checked in the code: it
fits the blocks we have. How it is today: the seven ribbons are glyphs in **row 0**, one per column
(`JournalPage.column(chapter)`: Today 0 ... Company 5, Settings 8), their clicks in `JournalMenu.ribbons`, the art
`gen_journal_art.py` (`RIBBON` 0xE410, ribbons hanging down, 20 px wide), the chapter's lines on two pages in rows
1..4 (`JournalPage.slot(row, right)`), the page turn's direction from the ribbons' columns (`JournalMenu.stage`,
`journal_anim.py`). What the change needs:
- Seven bookmarks top to bottom in **column 0** need seven rows: open the chapter pages full-window like the skill
  pages (`InventoryVeil.open(player, inventory, lower)`, raw slots 54..89 hold blank tooltip items and answer clicks;
  see `SkillPages.put` and its click handler). New art: tabs that stick out of the book's left edge (a title may
  draw left of GUI x 8), in the four looks (open, current, new, next).
- `JournalPage.column(chapter)` becomes the bookmark's slot; the turn direction uses the chapters' order instead of
  a column.
- The page: the chapter's entries in the middle and left, one main page instead of today's two-page spread. My
  reading of "1 Hauptseite": the book opens on one page with the bookmarks at the left and the open chapter's
  pages listed beside them; Today stays the first bookmark. If you read it differently, build the reading you think
  he means and show it in the report with a probe picture.
- Keep the seven chapters and what lives where (STRUCTURE rules 1, 2, 4, 5 hold). Sub-pages where the player moves
  items (Anvil, Storage, Loadouts, Crafting, Bazaar listing) keep the inventory; only the chapter pages hide it.
  Retitle in place only through `InventoryVeil.retitle` / `PageMotion` (kick guard). Update
  `docs/journal/STRUCTURE.md`.

**0d. Not in this pass:** the second anvil, the vanilla anvil block used to infuse Dungeon Cores (Items
`listener/AnvilBoosterListener.tryDungeonCoreInfuse`, the vanilla anvil screen recoloured by `gen_vanilla_gui.py`).
Robb is thinking about a different solution; leave it and its screen as they are, list it under open points.

### 1. HUD (always on screen) - priority A

All of it is the title of one invisible BLUE boss bar per player (`HudCarrier`), glyphs of font `aetherion:carrier`
placed by the text shader by their colour code (`PanelPalette`, `HudPen`). Art and shader: `gen_carrier.py` (1559
lines; writes `carrier.json`, `textures/font/carrier/*`, the `aetherion-hud` block of `rendertype_text.vsh`). The
HUD never scales with the GUI scale (shader). Offline check: `HudSceneSamplesTest -Dhud.scenes=...` +
`hud_preview.py`.

| Surface | Where the player meets it | Code | Notes |
|---|---|---|---|
| Status tile top left (level crest, HP, stamina, XP, DEF, purse, cooldown rows) | always | Items `hud/StatusPanel`, `combat/StaminaHud` | cooldown rows = the "cooldown indicator" |
| Compass + minimap top right, quest/party/boss marks | always | Items `hud/RadarHud`, `hud/MiniMap` (`gen_minimap.py`, font `aetherion:map`, colours 80..82), Core `CompassGoal` | |
| Place plate + chip under the compass | always | `RadarHud` (place plate), `hud/PlaceChip` | |
| Goal bar (the one big plate right) | almost always | Core `HudTop` (claims, tiers) -> Items `HudSlots` | every plugin's bar goes through `HudTop` (BarChrome users: Quests `QuestHint`/`QuestProgressDisplay`, isles' events/lessons, `IslandBar`, `DungeonProgressHud`, mounts, pets ...) |
| Side cards under the goal (max three) | often | `HudSlots.cards` | Otto's contracts, isle state, boss phase |
| Feed notes left (loot, skill up, payments, "small info popups") | often | Core `HudNotes` -> `HudSlots.notes` | max 2 shown, 4 waiting |
| Lane over the hotbar | often | Core `ActionBarLane` | vanilla ActionBar text; restyle only through font/colours |
| Focus under the crosshair (strike rhythm, cast, catch, fell, rites) | every skill action | Core `HudFocus`, `foraging/ForagingHud`, Aethermobs `CatchTimingSession` | |
| Gun sights + ammo row | while holding the Lullbreaker | Items `hud/GunHud` (carrier `CP_GUN`) | |
| Swing ring / attack indicator | combat | carrier + `resourcepack/tools/gen_attack_indicator.py`, sprites `hud/crosshair_attack_indicator_*` | |
| Combat callout glyphs (parry, dodge, riposte, finisher ...) | combat | Items `combat/system/CombatGlyphs` -> `HudStage.title`; font `aetherion:combat` (`resourcepack/tools/gen_combat_glyphs.py`) | see the pack warning below: its textures are not in COPY |
| Boss top bar / boss plates | boss fights | BossEngine `hud/BossBarHud`, Core `BarChrome`, `gen_bars.py`, `gen_boss_plates.py` (plates.png, plates_exile.png) | bar frames/icons and the coloured `boss_bar/*` sprites are NOT in COPY (live zip's) |
| Hearts/food/armour sprites, XP bar | always (mostly hidden behind the HUD) | `gen_hud.py`, `gen_hud_art.py`, sprites `hud/heart/*`, `food_*`, `armor_*`, `experience_bar_*` | only the XP bar sprites are in COPY |
| Damage numbers | combat | Items `combat/DamageNumbers` (text displays) | world, not carrier |

Goal of the step: one palette with the Journal (ink plates, brass rims, the seal for round things, paper only where
something is read), the same motion language for things that arrive and leave. No zone moves, no plate grows past
its column's width (UI_SYSTEM rule 1).

### 2. NPC talk, quest moments and the screen cards - priority A

Display entities in the world, not pack art: shapes are text displays with a background colour, scaled and turned.
`TalkChrome` is the one style file (ink panels, the NPC's name colour as the thread).

| Surface | Where | Code | How it draws |
|---|---|---|---|
| NPC badge (name capsule, role emblem, quest coin) | over every NPC | Quests `talk/NpcBadge`, `ui/QuestMarkerManager`; hub copy Pit `hub/HubBadge` | pack font `aetherion:npc` (`gen_npc_badges.py`) on a text display |
| Talk field (types out, 3 rows a page) + reply chips | every NPC talk | `talk/TalkUx` (2470 lines), `TalkField`, `TalkText`, `GuestSpeakers` (NPCs of other plugins) | text-display rectangles (round corners stepped), voice blips |
| Quest card beside the NPC | quest offer / hand-in | `talk/RoundPanel` | same |
| Miss Ledger's desk (bubble + up to five chips) | after the tutorial, often | `talk/NpcDesk`; "More..." opens `ui/LedgerBriefingGUI` (kit page, QUEST, EN only) | |
| Accept / Decline page | after a quest talk where chips are off | `ui/QuestAcceptGUI` (kit, QUEST, 27) | |
| Hub floating panels | hub NPCs | Pit `hub/HubPanel` (copy of the talk look; the hub has no Quests) | |
| Talk pack glyphs (bubble tail, click icons, emotes) | off | `talk/TalkGlyphs`, `talk-ux.pack-glyphs: false`; font `aetherion:talk` does not exist in the repo pack yet | a natural home for pack-drawn talk chrome |
| Custom-NPC choice screen | NPC-studio NPCs with choices | Quests `editor/DialogueRuntime.ChoiceScreen` | **plain chest** with glass (27), still looks like a chest |
| **Big screen card** ("Quest complete", island milestones, Codex notices, skill moments) | every finished quest | Quests `talk/HudCards` (1803 lines) `Kind.BIG`; callers `feedback/QuestFeedback.playCompleteCard`, `api/Cards`, Items `util/CardsBridge` (`codex/CodexNotices`, `skill/SkillService`), Guilds `island/IslandUi`, Tutorial `isle/Director`/`Guide` | display entities seated on the player (`ScreenRide`), crest + item + rays + ribbon + plate + rewards counting up; stays until **sneak** (`big-stay-close: sneak`), self-closes after 3 min (`STAY_CAP`) |
| Toast at the top (step done, ready to hand in) | every objective | `HudCards` `Kind.TOAST` | same |

**Robb's wish for the big card** (2026-12-10, players: "cool but not quite"): a **pack-drawn scroll** with a **small
countdown**, instead of the floating display pieces. Suggested way (yours to judge): draw it in the carrier's middle
Card zone like the place card (`HudStage` keeps who sees what, Items `ScreenArt` draws, art in `gen_carrier.py`), so
it is fixed on screen, never scales with the GUI scale and cannot be covered by a wall. Add a Core call (e.g.
`HudStage.scroll(player, header, title, rows, seconds)`) and let `HudCards` use it while keeping its public API
(`HudCards.show/close/blocking/dismiss`, `Cards`, `CardsBridge`) so no caller changes. The countdown seconds go into
`config.yml` (`hud-cards.*`), sneak still closes early. The reward items: item icons cannot be drawn into a title;
either pack glyphs for the common rewards or keep one small item display for the crest. In the repo `hud-cards.enabled`
defaults to `false`; live it is on (Robb has seen and commented on the cards). Never overwrite the live YAML, add keys.

Also in this step (the Card zone, same art family): place card + caption plate (`HudStage.title/caption`,
`ScreenArt`), the film frame (`HudStage`, cutscenes: no text in films), the place banner, `Spoken` (lines when no
bubble can carry them).

### 3. The kit itself: every chest menu at once - priority B (does the most for the least)

About 60 menus in 12 plugins draw through `ChromePage.open` / `ChromePage.retitle` (Core). They read like one book
page in a theme frame. Changing that one path to the leaf look (`JournalPage.Leaf`, chapter `null`, the theme's
frame, the plate in the reader's language) lifts all of them at once and gives them the token motion. Then walk the
pages: a layout that fights the spine (GUI x 88, column 4) gets the one-page variant or its own layout picture.
Where a menu has its own Back button, it moves to the folded corner. Menus where the player moves items (storage,
trade, forge inputs, sacks) keep the inventory visible; no `InventoryVeil` there.

None of these pages has ever been in the ui-probe (it only knows the Journal, skill and DEV samples). The pages are
built from live data, so the cheapest gallery is a samples test that draws each menu's title from its layout
picture + label the way the menu does (`ChromePage.title(theme, rows, label, marks)` is a pure function; add the
file to the `ui-probe.yml` test list and the `cat` line). Real item icons only show live.

### 4. Menus on the main path, page by page - priority B

| Menu | Where the player meets it | Class (module) | Kit theme, rows | Lang |
|---|---|---|---|---|
| Ansel's booster shelf | Morningbell tutorial | `tutorial/isle/BoosterGift` (Tutorial) | FORGE, 45 | EN+DE |
| Temper's first boosters | lesson `lesson_boost` | `quests/tutorial/BoosterPick` | FORGE, 36 | EN+DE |
| Ledger briefing desk | Miss Ledger "More..." | `quests/ui/LedgerBriefingGUI` | QUEST | EN only |
| Language pickers (three!) | first join on the hub / `/language` / beta NPC | Core `network/LanguagePicker` (AETHER 27), Quests `lang/LangMenu` (AETHER 27), Beta `menu/LanguageMenu` (BETA 27) | | both by design |
| Mining Isle boards: Old Wick, Contract Office, Hearth, Assay Office, Deep Forge, Last Lamp, Mining Journal (`/mineisle`, Atlas › Mine Isle) | strand 1 | `mining/isle/MineMenus` (917 lines) | MINE | EN+DE |
| Mine lift stops | strand 1, every ride | `mining/isle/MineLift` | MINE | EN+DE |
| Specimen Satchel (`/satchel`) | strand 1 | `mining/isle/SpecimenSatchel` | MINE, 54 | EN+DE |
| Surveyor desk, blueprint forge | strand 1 (Surveyor table) | Items `blueprint/SurveyorGui` (FORGE 54), `blueprint/BlueprintForgeGUI` (FORGE) | | Surveyor EN+DE, forge EN only |
| Kernschmiede (Core Forge, Lull Drill) | Lullveins | `mining/lullveins/LullForge` | FORGE, 54 | EN+DE |
| Lullveins page (Atlas › Lullveins) | Lullveins | `mining/lullveins/LullJournal` | MINE, 54 | EN+DE |
| Friends (`/friend`, Company › Friends) | Journal | Core `social/FriendsPage` | AETHER | EN+DE |
| Player card (click a player), player trade (`/trade`) | social | Items `social/PlayerCardMenu` (AETHER 27), `social/TradeMenu` (TRADE 54) | | EN only |
| Overflow stash (`/stash`) | full bag | Items `stash/OverflowStash` | STORAGE, 54 | EN+DE |
| Booster sack, skill sacks | sack items | Items `storage/BoosterSackMenu`, `storage/SkillSackMenu` (STORAGE) | | EN only |
| **Other sacks** | sack items that are not booster sacks | Items `storage/SackInventory` | **plain chest**, `type.displayName()` | EN only |
| (Done in 0b as Atlas sub-pages; the boards behind them here) Origin Journal (`/origin`, Atlas › Origin): landmarks, glowcaps, bells, vistas, skyways, townsfolk, settings, glowcap travel, townsfolk boards | Origin (hub-side) | Hub `origin/OriginMenus` (994 lines) | QUEST | EN only |
| (Front page done in 0b) Grove Journal (`/grove`, Atlas › Grove) + boards | Foraging Isle | Foraging `isle/ForageMenus` | FORAGE | EN only |

### 5. The other isles, traders, dungeons, Titan - priority C

| Menu | Where | Class (module) | Theme, rows | Lang |
|---|---|---|---|---|
| Field Warden, Harvest Orders, Oven House, Crop Mastery, Beekeeper | Farming Isle | Farming `isle/IsleMenus` | FARM | EN only |
| Root Cellar hub + shelves, Millstone, seed stall | Farm Isle NPCs/blocks | Items `farm/RootCellarHubGUI`, `RootCellarCraftGUI`, `MillstoneGUI`, `MarketStallGUI` | FARM | EN only |
| Harbourmaster, Bait Shack, Trophy House, Lakewatcher | Fishing Isle | Fishing `isle/LakeMenus` | FISH | EN only |
| Dock stall (rod + armour) | dock NPC | Items `economy/FishShopService` | FISH, 27 | EN only |
| Grove rite (enchant-table style) | Foraging ritual | Foraging `ritual/GroveRiteGUI` | FORAGE | EN only |
| Traders: general, gear, fence, liquidator | service NPCs (`ServiceNpcs`) | Items `economy/TraderService`, `GearTraderService`, `FenceService`, `LiquidatorService` | TRADE, 54 | EN only |
| Dungeon hub menu, dungeon map, Dungeon Scribe's guide | dungeon hub | Dungeons `menu/DungeonMenu` (54), `DungeonMapGUI` (54), `DungeonGuideGUI` (27) | DUNGEON | EN only |
| Attune ("Who were you in here?"), identify, set-weapon identify | dungeon loot | Items `dungeon/DungeonAttuneMenu` (27), `DungeonIdentifyMenu` (27), `SetWeaponIdentifyMenu` (36) | DUNGEON | EN only |
| Heartforge (bonegrafts, titan runes) | Jawcamp | Mining `titan/Heartforge` | FORGE, 27 | EN only |
| **Relic chests** | Swallowed Isles | Mining `titan/TitanRelics` | **plain chest**, 27, "§6Relic Chest" | EN only |
| Storytelling chests (note + loot) | Origin, surveyed spots | Hub `origin/OriginTales` (QUEST 27; the note opens a **written book**) | | EN+DE |
| Casino lobby, slots, roulette | casino NPC, `/gamble` | Items `casino/CasinoService`, `CasinoGames` | own cabinet art (`gen_casino_art.py`, 2026-12-02), not the kit | EN only |
| Beta Journal (Settings › Checklist), rating | beta | Beta `menu/ChecklistMenu`, `RatingMenu` | BETA, 54 | own `Texts` |

### 6. Island and guild (Level 20 and later) - priority D

All in AetherionGuilds `guilds/menu/`, sharing `MenuKit` (one holder, one click route) and `ChromePage`:
`IslandMenu` (`/island`, Company › Island), `StarterSelectMenu` (the claim moment), `BuildMenu` (Build Tool picker),
`HubMenu` (the island hub lectern), `ProductionMenu`, `MachineMenu`, `PieceMenu`, `QuarryMenu` (MINE 27),
`StorageMenu` (STORAGE), `LandMenu` (parcel map), `DockMenu`, `MarketMenu` (coin shortcuts, TRADE), `BiomeSelectMenu`,
`GuildMenu` (GUILD 27), `GuildProjectMenu`, `BankMenu` (GUILD 54), `FriendMenu` (AETHER 54; a second friends page next
to Core's `FriendsPage`), `UpgradeTile`. All EN only except `LandMenu`/`HubMenu`/`StarterSelectMenu` (a few lines).
In the world: `structure/PartBoard` (Build Tool sign), `island/IslandBar` (goes through `HudTop`), island milestone
cards via `IslandUi` -> `HudCards`.

### 7. Vanilla screens, books, tab list, world signs - priority C/D

| Surface | Where | Art / code | State |
|---|---|---|---|
| Player inventory (E), crafting table | always | `gen_container_skins.py` (2026-12-02, "in the Journal's look", older palette); `textures/gui/container/inventory.png`, `crafting_table.png` | first Journal attempt, before seals and ink + brass |
| Every other block screen (furnace, smithing, enchanting, grindstone, stonecutter, loom, brewing, beacon, hopper, dispenser, shulker, horse, villager, chests `generic_54`) | world blocks, real chests | `gen_vanilla_gui.py` (greys -> lavender stone) | recolour only; leave the anvil screen as it is (0d) |
| Recipe book | inventory | `textures/gui/recipe_book.png`, `sprites/recipe_book` | |
| **Written books** (vanilla book screen): Handbook, Chronicle, Origin tale notes, hub guide, a talk's long text | Journal lines, Origin chests, hub | Items `menu/HandbookBook`, `codex/ChronicleGUI`, Hub `origin/OriginTales`, Pit `hub/HubGuide`, Quests `talk/TalkUx` (`openBook`) | the repo pack has no `textures/gui/book.png`; whether the live zip has one is not verified |
| Tab list header/footer | Tab key | Core `tab/TabFrame`, `gen_tab_art.py` (fonts `tab*`) | pack art since 2026-12-06 |
| Hub signs and scrolls | hub | Pit `hub/HubScrolls`, `HubHolograms`, `HubPanel` | |
| World labels | isles, Lullveins, crypt, mob zones | Mining `lullveins/LullLabels`, Items `world/CryptHologramService`, `world/MobZoneService`, `world/WorldMapService`, Quests `npc/NpcNametags`, pets' nametags (Aethermobs `pet/PetEntity`) | text displays |

### Staff only (skip unless there is time left)

Core `moderation/RaidMenu` (plain chest), Beta `menu/AdminBetaMenu` (plain chest), Pit `menu/HubDevMenu` (plain),
Hub `prop/PropWandListener`, Foraging `isle/ForageDev`, Quests `editor/gui/*` (quest editor), Quests
`ui/IdeaNpcMenu`, the old Nether Star manager `AetherionManagerGUI` (only with `journal.enabled: false`).

## Step order (push after every step)

0. **Journal follow-ups** (section 0): Stats page, the Atlas books as Atlas sub-pages, the home with the bookmarks
   at the far left. Not the Dungeon Core anvil.
1. **HUD** (section 1): one palette and motion language with the Journal, in place. Probe: see "Checking".
2. **Talk and screen cards** (section 2): badge, talk field, chips, quest card, desk, hub copies; the big card as the
   pack-drawn scroll with the countdown; the toast; place card, caption, film frame, place banner in the same family.
   Also the custom-NPC choice chest and the Accept / Ledger pages.
3. **The kit** (section 3): `ChromePage` to the leaf look for every menu at once, plus the kit gallery samples test.
4. **Main-path menus** (section 4), page by page; the two plain chests (`SackInventory`) onto the kit.
5. **Other isles, traders, dungeons, Titan** (section 5); `TitanRelics` onto the kit (it holds loot the player takes
   out: keep the inventory).
6. **Island and guild** (section 6).
7. **Vanilla screens, books, tab, world signs** (section 7).

Each step: build, unit tests, `[probe]` push where pages changed, look at the pictures, then the next step. A step
that needs a function change keeps it small and says so in the commit message.

## Hard rules

From Robb (standing, repeated, several of them said in anger) and from the repo:

1. **No vanilla title or subtitle text on screen, ever.** Everything on screen uses our displays (place card, caption
   plate, carrier). Route anything title-shaped through `HudStage.title` / `caption`.
2. **Chat is for players.** No NPC line, quest status, quest-done, craft result or system hint in chat. **No text
   during cutscenes** (`FilmQuiet` holds chat; films use the caption plate only).
3. **English by default, German only as the layer a player chose** (`AetherServices.german(player)`, `Say.t(player,
   en, de)`, `Txt`, `LangPack`). Never decide by the client's locale. Every new text has both forms; a display never
   mixes them.
4. **No vanilla particles.** Effects are display entities (`Vfx`, `DisplayVfx`, `WeaponVfx`).
5. **Custom UI never scales with the GUI scale** (the shader draws it at the art's scale).
6. **Real recorded sounds only, never synthesized.** UI sounds are events in `sounds_ui.json` that name the game's
   recorded sounds (see `build_served_pack.merge_sounds`); the old ffmpeg files in `assets/aetherion/sounds/ui/` and
   `gen_panel.py`'s synthesis are not to be used or extended.
7. **The open_screen kick guard.** Never `deepClone()` a packet; every OPEN_WINDOW rewrite uses `shallowClone()`;
   retitle through `InventoryVeil.retitle` / `PageMotion`, not your own packet code. `PacketCloneGuardTest` (Core)
   must stay green. Check a page change in place (page -> sub-page -> back) on the wire (`move_wire_*` probe pages).
8. **Every new or changed resource-pack file must reach the served pack** through `build_served_pack.py` COPY (or
   its merge steps). The last pass missed the `jrn_crumb_*` fonts because the probe builds its pack from the whole
   repo. Not in COPY today, so changes to them would NOT ship unless added (and checked against the live zip's
   version first): `textures/font/hud/*` + `font/hud.json`, `textures/font/bar/{frames,icons,icons_boss,icons_hint}.png`,
   `sprites/boss_bar/*` except `blue_background`, `sprites/hud/heart|food|armor`, `textures/font/combat/*` (its
   `combat.json` is in COPY, its textures are not), `badge_wanderer.png`, `minecraft/font/default.json` (merged by
   `add_font_references`/`add_page_glyphs`/`add_plate_glyphs`: a new font referenced from `minecraft:default` goes into
   `REFERENCES`). A font `aetherion:talk` would be new: add it. The full build needs the live zip, so before each push
   list what you changed under the repo pack and see that COPY covers it:

   ```bash
   git diff --name-only origin/main -- AetherionItems/resourcepack | sed 's#AetherionItems/resourcepack/##' > /tmp/changed.txt
   python - <<'EOF'
   import importlib.util, sys
   sys.path.insert(0, 'AetherionItems/tools')
   spec = importlib.util.spec_from_file_location('b', 'AetherionItems/tools/build_served_pack.py')
   b = importlib.util.module_from_spec(spec); spec.loader.exec_module(b)
   for rel in open('/tmp/changed.txt').read().split():
       if rel.startswith('assets/') and not any(rel == c or rel.startswith(c.rstrip('/') + '/') for c in b.COPY):
           print('NOT IN COPY:', rel)
   EOF
   ```
9. **Tunable numbers stay central**: art numbers in the generators and their JSON (`skilltree-art.json`,
   `journal-art.json`, the carrier constants mirrored in `HudPen`/`PanelPalette`), timings and switches in
   `config.yml` keys. No magic numbers in a menu.
10. **No migrations of old player data.** Pre-beta: if stored data changes shape, wipe it.
11. **Only 1.21.1 counts** for the look; newer clients (ViaVersion) must not break (`newer_clients.py` runs on the
    served pack; motion shows its last frame there).
12. **The zones of `docs/UI_SYSTEM.md` are fixed**: a restyle does not move or add zones; one goal on the right,
    what happened on the left, the middle empty outside Focus and a Card.
13. **Functions stay.** Click logic, holders, routing by `InventoryHolder` (never by title), quest/node ids, texts'
    content. The Journal and skill pages are done: touch them only where a shared block changes.
14. Work on your own branch, push after every step, never commit to `main`, never merge, never deploy. Never commit
    a key, host, password or port.

## Checking

- Inventory pages without a client: `render_title.py` (see `docs/skilltree/HANDOFF.md`, "Without a client").
- HUD without a client: `mvn -pl AetherionItems test -Dtest=HudSceneSamplesTest -Dhud.scenes=<file>` then
  `python AetherionItems/tools/hud_preview.py <file> <out> <client jar> --crop`. A change to `rendertype_text.vsh`
  must be mirrored in the tool's `place`.
- Real 1.21.1 client: the ui-probe (`[probe]` in the commit message, `fetch-out.sh <sha12+>`). Today it only opens
  **chests** with sample titles and shoots with the HUD hidden. For the HUD, extend it cheaply: sample lines of a
  `hud` kind that set a BLUE boss bar's title (progress 0) to a `HudSceneSamplesTest` scene and shoot with the HUD
  shown. Display-entity UI (talk, current cards) is not in the probe; the pack-drawn scroll would be (it is a
  carrier title). What the probe cannot show: say "only built" in the report, Robb checks it live.
- If `fetch-out.sh` cannot decrypt, the private key on this PC does not match `ci/ui-probe/out-key.pub`: run
  `bash ci/ui-probe/new-key.sh`, commit the new public key, push with `[probe]` again.
- Unit tests that must stay green: Core (incl. `PacketCloneGuardTest`, `ChromePageTest`, `PageMotionTest`,
  `JournalMotionTest`), `mvn -pl AetherionItems test` (incl. `SkillArtTest`, `ManagerChromeTest`,
  `JournalSpreadSamplesTest`, `DevLookTest`, `HudSceneSamplesTest`, `GunHudTest`), and every module you touch.

## Found on the way (not visual; listed for Robb, not part of this pass)

- Client locale still decides the language in three places: Pit `hub/HubHolograms.german` (fallback when no choice),
  Tutorial `isle/IsleRules.speak` (sets the player's language from the locale before they pick), Core
  `command/ReportCommand.german`.
- `quests/ui/LumberjackHintParticles` spawns vanilla particles (HAPPY_VILLAGER, COMPOSTER) at trees near the Forager.
- Two friends pages (Core `FriendsPage`, Guilds `FriendMenu`) and three language pickers.
- Talk mode "classic" (Settings › Talk mode) puts NPC talk into chat by the player's own choice.

## Not verified from the cloud

- Live config values (`hud-cards.*`, `talk-ux.*`): only the repo defaults were read.
- Whether the live served zip carries a written-book texture or newer copies of the files not in COPY.
- How the kit pages outside the Journal look in a real client today (never in the probe).
- Whether `ci/ui-probe/out-key.pub` matches the key on Robb's PC.


## The UI pass, state

State 2026-12-12, branch `claude/ui-pass` (not merged, nothing live, nothing deployed). Built on Robb's PC in the
worktree `_tmp_uipass`; every step is its own commit. Full reactor build with all unit tests green after each step
(`PacketCloneGuardTest` included; no `deepClone()`, no new packet rewrites).

### Report

"Seen" = the page in the real 1.21.1 client of the ui-probe (run, sha of the output ref). "Only built" = compiled,
unit-tested and drawn offline where a tool exists, but not seen in a client: Robb checks it live.

| Surface | What changed | Seen in the real 1.21.1 client (probe run, sha) | Only built |
|---|---|---|---|
| Journal home (0c) | One main page for all seven chapters, the silk bookmarks at the far left of the window, the open chapter's lines beside them | run 48977330394, `be7d54a57ed0`: `book_*_en/_de`, `move_wire_*` | lower slots without ProtocolLib |
| Stats (0a) | A clean ledger: two columns (Fighting, Gathering), pictogram, name and value per line, one footer line | run 48977330394, `be7d54a57ed0`: `stats_en`, `stats_de` | |
| Atlas books (0b): Grove, Mine Isle, Origin, Lullveins | Real Atlas sub-pages (`JournalBook`): lines that say where you stand and what is next (amber = do this now), the same Back on the folded corner; grids moved one level down (Grove › Forests, Origin › Districts) | run 48977330394, `be7d54a57ed0`: `atlas_*_en/_de` (titles; the seals are empty there, live they hold the icons) | clicks, item icons, tooltips |
| HUD (1) | One palette with the Journal: ink plates, brass rims, warm paper light for labels (status tile, compass, place plate, goal bar, side cards, notes, focus, place card, caption, banner) | run 48978279751, `a99088c07cb8`: `hud_isle_town`, `hud_isle_town_north`, `hud_isle_station2`, `hud_no_map` | motion as before (notes glide and dim already) |
| Big card / popup (2) | A pack-drawn scroll in the banner zone: unrolls, header in red ink, title, rewards, a small countdown top right and a time strip; `hud-cards.scroll`, `hud-cards.scroll-seconds` (8) | run 48978279751, `a99088c07cb8`: `hud_scroll_en`, `hud_scroll_de` | queueing, sneak to close, sounds |
| Toast (objective done) | Already a HUD note under the compass: takes the HUD's new palette | with the HUD scenes (notes) | |
| NPC talk (2): bubble, reply chips, quest card, Ledger's desk, hub panels, island labels | Warm ink panels and paper-white lettering instead of blue-black | | all of it (display entities) |
| Every kit menu (3): about 60 menus in 12 plugins | `ChromePage.open/retitle` draw the Journal's leaf in the menu's theme frame: leather, paper, folded corner, plate, the way on the strip, the book's page motion. Plain Close buttons are hidden (Esc closes) | run 48979588703, `b569aec0979a`: `kit_*` (21 menus as their layout pictures, EN + DE) | real items on them |
| Other sacks, Titan relic chests, custom-NPC choice screen (3) | Were plain chests, are book pages now (`ChromePage.openStore`: pockets, the player's things untouched) | | all three |
| Back in kit menus (4) | Moves to the folded corner bottom left (`ChromePage.backToCorner`); Core `ChromeBack` hands the click on to the menu's old slot | run 48982732580, `71407a0c0533`: `click_wire_kit_menu` (Back on the corner, Close gone), `click_wire_kit_back` (a real left click on the corner opened the menu's "Back worked" page; server log: click raw 45, handed on as raw 49) | each plugin's own menus: one probe menu was clicked, not theirs |
| Main-path menus (4): Ansel's shelf, first boosters, language pickers, Mining boards, lift, Satchel, Surveyor, Core Forge, friends, player card, trade, stash, sacks, Ledger briefing | Through the kit (leaf, corner, no Close); a title ending in a count keeps its name on the plate | run 48979588703, `b569aec0979a`: `kit_forge_booster_shelf`, `kit_forge_booster_pick`, `kit_aether_player_card`, `kit_mine_satchel`, `kit_forge_core_forge`, `kit_quest_briefing`, `kit_quest_briefing_topic`, `kit_aether_language`, `kit_mine_*`, `kit_storage_stash` | each menu with live data |
| Other isles, traders, dungeons, Titan (5) | Through the kit | run 48979588703, `b569aec0979a`: `kit_trade_trader`, `kit_forge_heartforge`, `kit_farm_orders`, `kit_fish_harbour`, `kit_forage_board`, `kit_dungeon_menu`, `kit_beta_checklist` | each menu with live data; the casino keeps its own cabinet art |
| Island and guild (6) | Through the kit | run 48979588703, `b569aec0979a`: `kit_island_menu`, `kit_guild_bank` | each menu with live data |
| Vanilla screens (7): inventory, crafting table, furnaces, chests, hopper, dispenser, enchanting, brewing, stonecutter, loom, grindstone, smithing, cartography, villager, beacon, horse, crafter, shulker | Redrawn from vanilla's own textures (`gen_book_screens.py`): leather frame with a brass rim, one sheet of parchment, the Journal's pockets, ink arrows, the player's rows as wells in the leather; 91 overlay sprites (brass progress fills) | run 48982732580, `71407a0c0533`: `screen_*` (17 screens); the warm list beds and the shulker box: run 48985983322, `f56195bb412e` | beacon, horse, crafter (not in the probe) |
| Recipe book | Panel and sprites in the same materials, leather recipe button with a brass rim | | yes |
| Written books | The book screen's page (`book.png`) as a parchment leaf in a leather cover | run 48982732580, `71407a0c0533`: `screen_book` | the books' text colours are as they were |
| Client buttons, sliders, text fields | Leather, a brass edge under the pointer (pause menu, a villager's trades) | run 48982732580, `71407a0c0533`: `screen_pause`, `screen_villager` | |
| Hotbar | Brass over leather, ink slots, bright brass round the held slot | run 48982732580, `71407a0c0533`: the `hud_*` scenes | |
| Client toasts | Leather (advancement, system) and parchment (recipe, tutorial) plates | | yes |
| Tab list | Header and footer plates in ink and brass, label colour warm paper | | yes (offline preview only) |
| World label plates | Warm ink behind island gates, tool rack, ghost view, Origin cast, world map, crystal finds, wildlife | | yes |
| Back, previous page, next page (icons) | Worn brass with an ink outline instead of lavender, on the Journal's pages too; arrows that lead nowhere are a faint print | run 48985983322, `f56195bb412e`: `click_wire_kit_menu` | previous / next (no probe page holds them) |
| Journal: show the way | Ground arrows on a walking route instead of vanilla particles; the "locked" hint is a HUD note, not a chat line; a double click on Back no longer turns the chapter | | yes |

### Function changes (all small, each named in its commit)

- Kit menus: plain Close buttons hidden; Back moved to the corner with the click handed on (`ChromeBack`, MONITOR).
  Only while `journal.enabled` is on; with it off every kit menu is the old kit page.
- `SackInventory`, `TitanRelics`, `DialogueRuntime.ChoiceScreen`: opened through the kit.
- Isle books: Grove, Mine Isle, Origin and Lullveins open as Atlas sub-pages; some grids are one click deeper.
- `HudCards`: a BIG card is the scroll where the HUD draws (`hud-cards.scroll: true` is the default even where the
  live YAML has no such key; set `false` there to get the floating card back). Public API unchanged.
- `JournalMenu.showWay`: arrows instead of the comet; no arrows when a quest trail already leads the player.

### For the deploy (when Robb says go)

- Jars: AetherionCore, AetherionItems, AetherionQuests, AetherionMining, AetherionForaging, AetherionHub,
  AetherionGuilds, AetherionPit (every server that loads them, one jar per plugin).
- Pack: `build_served_pack.py` from the live zip. New in COPY: `gui/sprites/container`, `gui/sprites/widget`,
  `gui/sprites/toast`, `gui/book.png`, four `gui/sprites/hud/hotbar*` files. If the live zip carries a hotbar or a
  written-book page of its own, these replace them (the repo had none).
- Live YAML: nothing must be added; optional keys `hud-cards.scroll`, `hud-cards.scroll-seconds` (Quests).

### Open points

- **Back on the corner**: the click works in the real client on the probe's own kit menu (ChromeBack hands it on
  to the menu's old slot). Still click through a few menus of each plugin before it goes out. Known edge
  cases: a menu with two Back arrows or something of its own on the bottom-left slot keeps its old Back (Core Forge:
  its help book sits on the corner); a menu that fills itself again in place without `ChromePage.retitle` shows Back
  at its old slot again until the next retitle.
- The anvil: the Dungeon Core anvil and the vanilla anvil screen are untouched as ordered. `anvil.png` and
  `sprites/container/anvil` are still the old lavender recolour; no generator writes them any more
  (`gen_container_skins.py` is gone, `gen_vanilla_gui.py` only builds the recipe button).
- No one-page variant of the leaf: a kit menu with slots in the middle column has them on the spine (seals and
  pockets cover it; not seen as a problem in the gallery).
- Hidden Close slots still close when clicked blindly.
- Isle book tooltips (Mine Isle, Grove, Origin) are English; only the line labels are bilingual. Many kit menus are
  English only, as before (no German was added to menus that had none).
- Chat: menus still call `sendMessage` in about 2000 places; Core's `ChatGate` turns those lines into quiet HUD
  notes. Not moved at their source in this pass.
- Not touched: boss bar frames and combat glyphs (their art is not in COPY), hearts / food / armour sprites, the
  lane over the hotbar, gun sights, swing ring, damage numbers, NPC badge art (grey, tinted by the NPC's accent by
  design), the casino's cabinets, staff menus (Raid, Beta admin, hub DEV, prop wand, quest editor), the creative
  inventory, bundle tooltips.
- HUD motion is as it was: notes already glide in and dim out; side cards and the goal bar got no new motion.
- Written books: only the page changed; their text colours (grey and gold legacy codes) were not reworked.
- `ManagerChromeTest`'s STATS sample still draws the old leaf Stats page (test only).
- Probe: the workflow keeps one pending run, so a newer `[probe]` push replaces an older pending one. Steps 1 and 3
  (a3398faf, a2f8dae2) never ran on their own; their pages are in the runs of a99088c0 and b569aec0. The run of
  b569aec0 shot 168 of 202 pages (the gallery timed out after 420 s; the `kit_*` pages were among the 168); the
  timeout is 1100 s now and the run of 71407a0c shot all 221. The pushes between them (1729b96c to 13256fdf) were
  replaced while pending or cut off the same way; their pages are in the run of 71407a0c. The probe now
  also knows `hud_*` (HUD scenes on a boss bar), `screen_*` (vanilla screens, the pause menu) and `click_wire_kit_*`
  (a kit menu of its own and a real mouse click on its folded corner) pages.
- Found on the way, not visual: `LumberjackHintParticles` (vanilla particles) and the other items of "Found on the
  way" above are unchanged.


## The scroll fits its words (2026-12-12, round scrollfit)

Robb: the new hint cards were cut off ("nicht an die neue Größe angepasst"). Cause: the scroll's paper held two rows of
164 px and cut everything else on "..". Now (`ScreenArt.scroll`, `HudCards.openScroll`, art in `gen_carrier.py`):

- Paper 256 px wide, text 220 px (`HudStage.SCROLL_TEXT_PX`, one number for Quests and Items). Every row wraps to it
  (`ScreenArt.wrapLines`); the paper grows with the lines, up to `HudStage.SCROLL_MAX_LINES` (5) under the rule. The
  hint ("Sneak to close") goes first when the words need the room; what still does not fit is cut once on a word's end.
- A title wider than the paper takes a second line (bold, else plain). Rewards pack into one line each, a sentence
  (ending on . ! ?) keeps a line of its own, the card's "Next: ..." footer is one row again (it was wrapped for the old card).
- More lines, more time: `hud-cards.scroll-extra-seconds` (2) per line over three; `scroll-seconds` (8) stays the base.
- The scroll is laid from pieces (top, slices of 12 px, foot, dotted rule, time bar of 1..128 px pieces), each drawn at
  its own y by a new shader code: `(83, y, 64 * fade + palette)`, centred, y px under `BANNER_TOP`. The old modes
  (4 px steps, p <= 15) could not reach a taller scroll. Shader and `hud_preview.py` mirror it; the minimap tiles stay 80..82.
  The old scroll_3 / scroll_strip textures are gone (deploy/scrollfit/gone.txt).
- Seen in the real 1.21.1 client (ui-probe runs 370ed8bd4d2a, 56afeddc9167): `hud_scroll_*` pages, EN + DE, incl. the
  grappling-hook card (three sentences + Next + hint) and a stress text (two-line title, five lines). A five-line scroll
  reaches over the crosshair for its eight seconds; that is rare.
