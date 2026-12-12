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
   where to ("Zurück zu Werkstatt"). No Close buttons inside the book: Esc closes it. Tabs switch between pages of
   the same level and never replace Back.
5. **No dead ends.** A page the Journal opens has Back. A line that leaves the book (a command, a written book, a
   teleport) says so in its tooltip.

## The book

| Chapter (DE) | Left page | Right page |
|---|---|---|
| Today (Heute) | now: the quest's step · what waits (a lesson's call, a new chapter, hand-ins, Codex rewards) · your road or what opens next | where you stand: Path n/9 · Level |
| Character (Charakter) | Stats (Werte) · Skills · Pets | Storage (Lager) · Loadouts |
| Journey (Reise) | your quests, up to four | Codex · Handbook (Handbuch) · Guide (Wegweiser) · Talk log (Gespräche) |
| Atlas | Teleports · Dungeons · Exile · Capital | the isles' books: Grove · Mine Isle · Origin · Lullveins |
| Workshop (Werkstatt) | making: Crafting (Werkbank) · Recipes (Rezepte) · Anvil (Amboss) | trading: Shop · Bazaar (Basar) · Auction House (Auktionshaus) |
| Company (Gemeinschaft) | Party · Friends (Freunde) | Island (Insel) · Isle menu (Insel-Menü) · Guild (Gilde) |
| Settings (Optionen) | Language (Sprache) · Talk mode (Gespräche) · Ground arrows (Bodenpfeile) | Report (Melden) · Checklist · staff: Dev menu, Raid ban |

Sub-pages and where their Back leads:

```
Character › Stats                                   -> Character
Character › Skills › <tree>                         (the skill pages: untouched)
Character › Pets › Aetherlex / <pet>                -> Pets -> Character
Character › Storage (› Page n)                      -> Character
Character › Loadouts                                -> Character
Journey › Codex                (the book's contents: four books, next up, claim all)   -> Journey
Journey › Codex › Collection | Bestiary | Bosses | Milestones   (tabs between the four) -> Codex
Journey › Codex › Collection › <entry>              -> Collection      (Bestiary the same)
Journey › Codex › Bosses › Chronicle                -> Bosses
Atlas › Teleports                                   -> Atlas
Workshop › Recipes › <category> › <recipe>          -> one up each
Workshop › Anvil                                    -> Workshop
Workshop › Shop › Boosts | Materials | Exclusive    -> Shop -> Workshop
Workshop › Bazaar, Workshop › Auction House (› List item, › Confirm)  -> one up each
```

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

Not part of the Journal (own books, unchanged): the isles' journals, island and guild menus, the beta checklist, the
DEV menu, traders.
