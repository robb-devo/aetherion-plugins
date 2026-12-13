# The Journal's structure: old -> new

Branch `claude/journal-motion` (2026-12-12, Robb: "aufräumen, wirklich perfekt aufbauen, dass man sich gar nicht nicht
zurechtfinden kann"). Functions stay; only where a thing lives and how a page is built change. The skill pages and
trees are not touched.

## The five rules

1. **One home.** Every thing is written on exactly one page. Today owns nothing: it only points (a pointer opens
   the thing and puts the bookmark on its home chapter, so Back walks up the real tree).
2. **Seven ribbons, as before** (Robb and three testers, 2026-12-09). The book still opens on Today.
3. **Where am I.** A chapter's spread: the lit ribbon and the plate ("JOURNAL · HEUTE"). A sub-page: the plate names
   the page ("BOOSTS"), the leather strip under the paper carries the whole way ("Werkstatt › Shop › Boosts", the
   last word lit), the ribbon's tail hangs out in the chapter's colour. All of it in the reader's language.
4. **Back is the folded corner, bottom left, on every page, and it always goes one level up.** Its tooltip names
   where to ("Back · To: Atlas"; the sub-menus' item texts are English, as before). No Close buttons inside the
   book: Esc closes it. Tabs switch between pages of the same level and never replace Back. The home (below) is
   the top level: it has no Back, Esc shuts the book, Today is the first bookmark.
5. **No dead ends.** A page the Journal opens has Back. A line that leaves the book (a command, a written book, a
   teleport) says so in its tooltip.

## The book

**The bookmarks' names stand on the left (2026-12-13, Robb: the category text belongs left, not over the page).** A
bookmark's tooltip is a vanilla item tooltip: the client puts it right of the cursor, over the open page, and the
server cannot move it (and gets no hover). So each bookmark's name is written in our own font left of its tail, outside
the sheet (`JournalPage.HOME_LABEL_*`, gold for the open chapter, cream, dim for the one not written yet), and the
bookmarks carry no tooltip at all (2026-12-13, Robb's follow-up: the names are on the left now). Works without any
client mod. Row 0 (Today) needed its own font `jrn_y22`. Limits of a server-only Journal: a click only reaches a real
slot (the bookmark's slot in column 0, GUI x 7..25); the tail and the name left of the window get no click (the
client sends an "outside" click without a position). No hover glow either: the server sees no hover, and vanilla's
slot highlight is drawn before the title, so the page art covers it (docs/skilltree/HANDOFF.md). **With the Lullvane
client (1.2.0+) both work** (2026-12-13): the home sends the bookmarks' hot spots on `lullvane:hotspots`
(`ClientHotspots`, `JournalPage.homeSpots`, only to clients listening on it); the mod sends a click anywhere on the
bookmark or its name as a click on the bookmark's slot and draws a soft glow over the silk under the mouse. Vanilla
clients get nothing and keep the behaviour above.

**The home is one main page (2026-12-12, Robb: "home as one main page with the bookmarks at the far left").** One
sheet over the whole window (the chest's six rows, the inventory's three and the hotbar; `InventoryVeil` hides the
player's items): the seven bookmarks hang down the far left edge, one per slot row (Settings alone at the foot), the
open chapter's bookmark is pulled out. The page lists the chapter's lines in two groups under small captions (the
table's left page is the upper group, its right page the lower one). Changing the chapter glides the page, the
bookmarks only fade. `JournalPage.home`, art `gen_journal_art.py` (`HOME_*`), menu `JournalMenu`.

| Chapter (DE) | Left page | Right page |
|---|---|---|
| Today (Heute) | now: the quest's step · what waits (a lesson's call, a new chapter, hand-ins, Codex rewards) · your road or what opens next | where you stand: Path n/9 · Level |
| Character (Charakter) | Stats (Werte) · Skills · Pets | Storage (Lager) · Loadouts |
| Journey (Reise) | your quests, up to four | Codex · Handbook (Handbuch) · Guide (Wegweiser) · Talk log (Dialoge) |
| Atlas | the isles' books: Grove · Mine Isle · Origin · Lullveins · Farming Isle (five lines, since 2026-12-12 on top) | Teleports · Dungeons · Exile · Capital |
| Workshop (Werkstatt) | making: Crafting (Werkbank) · Recipes (Rezepte) · Anvil (Amboss) | trading: Shop · Bazaar (Basar) · Auction House (Auktionshaus) |
| Company (Gemeinschaft) | Party · Friends (Freunde) | Island (Insel) · Isle menu (Insel-Menü) · Guild (Gilde) |
| Settings (Optionen) | Language (Sprache) · Talk mode (Gespräche) · Ground arrows (Bodenpfeile) | Report (Melden) · Checklist · staff: Dev menu, Raid ban |

Sub-pages and where their Back leads:

```
Character › Stats   (a ledger over the whole window: Fighting | Gathering, name and value written) -> Character
Character › Skills › <tree>                         (the skill pages: untouched)
Character › Pets › Aetherlex › <region> (tabs)      -> Pets -> Character
Character › Pets › <pet>                            -> Pets
Character › Storage (› Page n)                      -> Character
Character › Loadouts                                -> Character
Journey › Codex                (the book's contents: four books, next up, claim all)   -> Journey
Journey › Codex › Collection | Bestiary | Bosses | Milestones   (tabs between the four) -> Codex
Journey › Codex › Collection › <entry>              -> Collection      (Bestiary the same)
Journey › Codex › Bosses › Chronicle                -> Bosses
Atlas › Teleports                                   -> Atlas
Atlas › Grove | Mine Isle | Origin | Lullveins | Farming Isle   (the isles' books: line pages, `JournalBook`) -> Atlas
Atlas › Grove › Forests | Places | Mastery | Cabinet                 -> Grove
Atlas › Origin › Districts | Landmarks | Glowcaps | Tales | Townsfolk | Bells | Vistas | Skyways | Curiosities | Settings -> Origin
Atlas › Mine Isle › (Old Wick, the boards: NPC pages with their own way back)
Workshop › Recipes › <category> › <recipe>          -> one up each
Workshop › Anvil                                    -> Workshop
Workshop › Shop › Boosts | Materials | Exclusive    -> Shop -> Workshop
Workshop › Bazaar, Workshop › Auction House (› List item, › Confirm)  -> one up each
```

**The isles' books (2026-12-12).** Each book's front page is written like the journal's own pages
(`de.aetherion.core.api.JournalBook`): one thing per line with where the player stands ("Districts 9/14"), the next
thing to do in amber (the tour, the due step in the Lullveins), small notes and switches on the bottom row, Back on
the corner to the Atlas (also when the book was opened by its command or an NPC). The grids of things to find moved
one level down (Grove › Forests, Origin › Districts); a click there still points the wayfinder.

## Old -> new

| Thing | Old | New | Why |
|---|---|---|---|
| Today's right page: Teleports, Skills, Recipes, Storage, Loadouts, Shop | shortcuts beside their homes | gone from Today; each lives in its chapter only | nothing twice |
| Today › Level n | opened Stats, Back came back to Today | still on Today (it is "where you stand"), opens Stats with the bookmark on Character | Back walks the tree |
| Today › Path n/9 | opened the Handbook; the Handbook also stood under Settings | pointer on Today; the Handbook's home is Journey | one home |
| Today › Claim n | opened the Codex, Back came back to Today | same click, bookmark on Journey | Back walks the tree |
| Handbook | Settings | Journey (right page, with the Guide and the talk log: "how it works") | Settings holds settings only |
| Milestones | a line on Journey **and** a tab of the Codex | only inside the Codex | nothing twice |
| Aetherlex | a line on Character **and** a tab inside Pets | only inside Pets | nothing twice |
| Codex › Skills tab and tile | a second door to Character › Skills | gone; skill seals are still claimed under Codex › Milestones | one home |
| Codex front page | tab strip on top **and** the same five books as tiles | the contents page: the four books as tiles, no tab strip | nothing twice |
| Codex books (Collection, Bestiary, Bosses, Milestones) | Back went straight to the Journal; a tab led to the front page | tabs = the four books; Back = the Codex's contents page | Back is one level up |
| Close buttons (Codex pages, Chronicle, Anvil) | a barrier in the bottom row | gone; Esc closes | one way out per page: Back, bottom left |
| Anvil | Close in the bottom middle, no way back | Back bottom left -> Workshop | no dead end |
| Shop shelves | "Back" bottom middle (to the Shop) **and** "Back" bottom left (to the Journal) | one Back, bottom left -> Shop | Back in one place |
| Plates | "MARKET · SHOP", "JOURNAL · CODEX", "SHOP · BOOSTS", "RECIPES · RECIPE": two levels, some of a chapter that has no ribbon, English only | the page's name; the whole way on the strip under the paper, in the reader's language | always visible where you are |
| Settings | Language, Talk mode, Report, Checklist, Handbook / Ground arrows, Dev menu, Raid ban | what you set on the left, what you send and staff on the right | sorted by kind |
| `ManagerChrome.Page.SKILLS`, `SKILLS_OVERVIEW`, `SKILLS_PRESETS` | pages of menus that no longer exist | removed | dead code |

Texts that name a way (`JournalText.TILES`, `JournalDe`, the Handbook, Codex notices) follow the table above. Ways
that tutorial and quest texts already use (Character › Skills / Pets / Loadouts / Storage, Workshop › Recipes /
Crafting / Anvil, Atlas › Teleports, Company › Island) did not move.

## How the pages move

One picture language, the kind of move says where you went (`core/api/PageMotion`, `tools/journal_anim.py`):

| You do | The page |
|---|---|
| open the book | unfolds from the spine outwards |
| click another ribbon | a sheet turns over: forward (a ribbon further right) from the right page to the left, backward the other way; the words ride the sheet |
| open a sub-page (one level down) | unfolds from the spine |
| Back (one level up) | closes in from the outer edges |
| a tab, a shelf, the next storage page (same level) | glides in from the side it lies on |
| the same page again (a click that changes a line) | only what is new fades in |

What both pages share (pockets, seals, the strip) stands still. Newer clients without the core shader see the page
at once, complete.

## Checked in the client

Every page below was opened in the real 1.21.1 client by the ui-probe (branch `claude/journal-motion`, runs of
2026-12-12): the seven spreads EN/DE, Shop and its three shelves, Bazaar, Auction House, List item, Confirm, the four
kinds of Recipes pages, Anvil, Codex, Collection, Bestiary, an entry of each, Bosses, Chronicle, Milestones, Stats,
Storage, Loadouts, Pets, Aetherlex, a pet's page, Teleports; every kind of move, and the walk through the book on
the real wire (Core's `PageMotion` with ProtocolLib, run of `f95b1090`: no kick). Not in a client yet: the pages with their real item
icons and tooltips, and the icons' staging on a page turn (that needs a server with the plugins loaded).

With `journal.enabled: false` (the old Nether Star Manager) the Codex's new slots no longer match the old overlays;
the Journal has been on network-wide since 2026-11-24.

Not part of the Journal (own books, unchanged): the isles' journals, island and guild menus, the beta checklist, the
DEV menu, traders.
