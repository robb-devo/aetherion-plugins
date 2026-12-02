# Aetherion Manager GUI chrome

One art language for the whole Manager family: dark stone panel, a thin accent ring with
tooltip-style corner brackets, a quiet rune divider above the player inventory, and a banner title
plate (sigil · NAME · sigil) that sits on the top edge. Each category changes only its accent hue and
sigil. The Boss Journal uses a parchment plate.

Every Manager page is a **book page**: the container area is inked parchment, and what sits on it
follows the menu's own slots (`PAGES` in `tools/gen_gui_chrome.py`, keep it in step with the Java):
round ink **seals** under a hub's tiles, small **button seals** under tabs and nav buttons, **ledger
pockets** for lists and anything you put items into, a **caption band** under captioned tiles and a
**bookmark ribbon** in the page's accent where the top row has a gap. Captions are vanilla-font text in
the title (`de.aetherion.core.api.BookPage`, fonts `aetherion:mgr_caption_1..3`), only under rows 0, 2
and 4; they run over the row below, so nothing sits under a captioned tile. Pages with captions: the
Manager, Stats, Spawns, the Aether Shop (prices), the Codex front page (levels, next tier, rewards
ready) and the Recipe Book index (known/total per category). Empty pockets and seals hold an invisible
pane (CMD 7700) so the page shows through; one that still needs a tooltip keeps it.

Both pack trees ship identical files:
`aetherion-texturepack/` and `AetherionItems/resourcepack/`.

## How it renders

A title is `` (space, advance −48) followed by one 256×256 bitmap glyph.
All glyphs use `"ascent": 23, "height": 256`, and the text colour must be **WHITE**.

| What                                          | Value                                    |
|-----------------------------------------------|------------------------------------------|
| Vanilla title position                        | (8, 6) from the container's top-left     |
| Glyph left = 8 − 48                           | −40 → GUI x 0 = bitmap x **40**          |
| Glyph top = 6 + 7 − ascent                    | −10 → GUI y 0 = bitmap y **10**          |
| Panel bleed                                   | 2 px past the vanilla background on every side |
| Plate                                         | GUI y −8 … 10 (sits above the panel)     |

One ascent works for every chest size because the title is always drawn at (8, 6) from the
container's top-left, whatever its height. The art follows vanilla `ChestMenu` geometry:
container slots `(8+18c, 18+18r)`, player inventory `103+18r+(rows−4)·18`, hotbar
`161+(rows−4)·18`. The faint vanilla "Inventory" label lands on the clear left half of the divider.

> The old `` art put the GUI origin at bitmap (46, 17), but `ascent 24` puts it at
> (40, 11), so the old wells were drawn 6 px right of and 6 px below the real slots.
> The new art and `ascent 23` are built from the same numbers, so the two agree.
> If something is off in game, change `ascent` on every glyph. Only change `` for a
> horizontal error (that also moves the hub).

## Glyph map

| Glyph    | File                                  | Rows | Used by |
|----------|---------------------------------------|------|---------|
| `` | gui_aetherion_manager.png             | 6 | `AetherionManagerGUI.TITLE` (unchanged Java) |
| `` | gui_aetherion_shop.png                | 5 | `ShardShopMenu` root |
| `` | gui_aetherion_shop_boosts.png         | 5 | `ShardShopMenu` BOOSTS |
| `` | gui_aetherion_shop_materials.png      | 5 | `ShardShopMenu` MATERIALS |
| `` | gui_aetherion_shop_exclusive.png      | 5 | `ShardShopMenu` EXCLUSIVE |
| `` | gui_aetherion_bazaar.png              | 6 | `MarketService` browse (Bazaar) |
| `` | gui_aetherion_auction.png             | 6 | `MarketService` browse (Auction) |
| `` | gui_aetherion_market_list.png         | 1 | `MarketService` price picker (9-slot) |
| `` | gui_aetherion_market_confirm.png      | 3 | `MarketService` confirm purchase |
| `` | gui_aetherion_skills.png              | 6 | `SkillMenu` |
| `` | gui_aetherion_skills_overview.png     | 6 | `SkillOverviewGUI.Holder` |
| `` | gui_aetherion_skills_presets.png      | 3 | `SkillPresetsGUI.Holder` |
| `` | gui_aetherion_recipes.png             | 6 | `RecipeBookGUI` lists (category, gear sets, ready) |
| `` | gui_aetherion_bestiary.png            | 6 | `CodexBrowser` (Bestiary) |
| `` | gui_aetherion_collection.png          | 6 | `CodexBrowser` (Collection) |
| `` | gui_aetherion_codex.png               | 6 | `CodexHubGUI.Holder` (captioned), detail fallback |
| `` | gui_aetherion_milestones.png          | 6 | `CodexMilestonesGUI.Holder` |
| `` | gui_aetherion_journal.png             | 6 | `DungeonJournalGUI.Holder` (Boss Journal) |
| `` | gui_aetherion_stats.png               | 6 | `StatsOverviewGUI` |
| `` | gui_aetherion_storage.png             | 6 | `StorageGUI` + `StorageHolder` (page in holder) |
| `` | gui_aetherion_loadouts.png            | 6 | `LoadoutGUI` + `LoadoutHolder` |
| `` | gui_aetherion_spawns.png              | 6 | `AetherionHub` `SpawnMenu` |
| `` | gui_aetherion_pets.png                | 6 | `Aethermobs` `PetMenu` collection (Holder) |
| `` | gui_aetherion_chronicle.png           | 6 | `ChronicleGUI` |
| `` | gui_aetherion_journal_hub.png         | 3 | unused (the Journal shelf moved into the Codex) |
| `` | gui_aetherion_recipes_index.png       | 6 | `RecipeBookGUI` categories (captioned) |
| `` | gui_aetherion_recipes_craft.png       | 6 | `RecipeBookGUI` one recipe (grid, inked arrow, result) |
| `` | gui_aetherion_collection_entry.png    | 6 | `CodexDetailGUI` (Collection cards) |
| `` | gui_aetherion_bestiary_entry.png      | 6 | `CodexDetailGUI` (Bestiary cards) |
| `` | gui_aetherion_anvil.png               | 6 | `BoosterSocketMenu` (Manager → Anvil) |
| `` | gui_aetherion_casino.png              | 3 | `CasinoService` floor (gen_casino_art.py: velvet, sockets, medallions) |
| `` | gui_aetherion_casino_slots.png        | 6 | `CasinoGames` Slots (reel window, payline rails, bulb sockets) |
| `` | gui_aetherion_casino_roulette.png     | 6 | `CasinoGames` Roulette (the wheel drawn into the page) |

`tools/build_served_pack.py` copies every page in `gen_gui_chrome.THEMES` and appends any page glyph the
live `minecraft:default` fonts (base and overlays) do not have yet (`add_page_glyphs`).

Kept: `` (Wanderer badge), `` (−48 shift), `` (space_neg).
Java constants live in `de.aetherion.items.util.ManagerChrome`. The old `String TITLE`
constants are kept, so nothing that references them breaks.

## Accents

manager lilac · shop aether-cyan · bazaar/market amber · auction gold · skills periwinkle ·
recipes bronze · bestiary crimson · collection jade · codex/milestones violet ·
journal parchment · stats teal · storage copper · loadouts steel · spawns moss · pets rose.

## Wired / remaining

- **Storage / Loadouts / Pets / Recipes**: wired via `InventoryHolder` + `ManagerChrome.*`
  (page on `StorageHolder`). Pack glyphs already on Hetzner `:8088`.
- **Not chest UIs / out of scope**: Craft (vanilla workbench), Island and Guild (chat),
  DevMenu. Aetherlex / Pet Details still use legacy titles. Booster Sockets has its page (``).

## What overlay titles lose

Live title text that used to show extra info is gone: the Bazaar/Auction page counter (`· 1/5`),
the Codex category or entry name, and the Bazaar/Auction name on the price picker. The menus
already show that info in their header and nav items.

## Manager icons

The Manager hub draws its own wells only behind the button slots (`MANAGER_GROUPS` in
`gen_gui_chrome.py`), and its glass-pane fillers are invisible: CustomModelData **7700** on any grey,
black or light-grey pane maps to an empty model and the Java side hides their tooltip. Every button
keeps its vanilla material and gets a 32×32 icon via CMD **7701–7723** (`ManagerIcons` in Java,
`tools/gen_gui_icons.py` for the art, `tools/gui_icons.json` for the material → CMD table). Those values
sit above every item CMD in the pack (max 4206), so no real item on these materials changes look.
Shared menu icons (back, page arrows, section labels) use **7724–7731** (`GuiIcons`).

The icons are emblems built exactly like the pack's `charm_*` medallions: gold ring (pewter when
locked or disabled), a dark coloured disc, a 10×10 line pictogram. The same art rules hold for the HUD,
the status panel, the radar and the combat glyphs (`tools/px_art.py`): hard pixel edges, no
anti-aliasing, a few hand-picked tones per material, outlines tinted toward the material's hue, light
from the top left, and 2 texels per GUI pixel for every HUD glyph (the density of the pack's items).

The icon textures and models live under `assets/aetherion/`. The overrides have to go into the
**full** pack's `assets/minecraft/models/item/<material>.json`, so after copying `assets/` run
`python tools/merge_gui_overrides.py <full_pack_dir> <1.21.1 client jar>`. It keeps the existing
overrides, appends ours, and refuses if a material already uses a CMD at or above 7700.

## Regenerating

`tools/gen_gui_chrome.py` (in the Items repo) is parametric: the theme table, row counts,
accent hex values and sigils sit at the bottom. Run `python gen_gui_chrome.py <out_dir>` and
copy `assets/` into both packs. Icons: `python gen_gui_icons.py <out_dir>`, then the merge above.
