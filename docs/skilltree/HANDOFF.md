# Skill trees: handoff for the visual pass

State 2026-12-11 (cloud session, Opus). Branch `claude/skilltree-ui`, draft PR (see docs/PROJECT_STATE.md, section
"Skill trees instead of talent slots"). It sits on top of `claude/devmenu-cleanup` (PR #398); both go live together in
one round after the visual pass. **Nothing is live.**

**The visual pass (2026-12-12, Robb's PC, branch `claude/skilltree-visual` = `claude/skilltree-ui` +
`claude/devmenu-cleanup`)**: what is done and what it looks like is in "The visual pass, state" at the end; the
sections before it describe the hand-over and still hold where that section does not say otherwise.

The **function is done**: six trees (Mining, Combat, Foraging, Farming, Fishing, Dungeon) of 17 nodes each replace the
talent slots, every node works in the game code, every place that talked about talents talks about trees now, the full
build and the unit tests are green. Robb on the content (2026-12-11): "nahezu perfekt". On the look he is not 100 %
happy, so the **visual layer** gets its own pass: make it "brutal clean".

## Robb's rules for the look

- "Extrem clean", "absurd clean und gründlich", nothing overloaded (his counter-example: the skill tree in AC Valhalla).
- Journal › Skills lists the six skills **top to bottom on the left**, each name beside its emblem, in a cool custom
  frame that does **not look like a chest**. A click opens that skill's tree with a **smooth transition from there**;
  the tree **starts far left and grows to the right**.
- One visual language with the Journal and its sub-menus (frames, borders, everything); transitions smooth, they may
  vary from page to page.
- The content stays: node names, values and texts, the emblem + 4 lanes x 4 tiers, every node on a slot.
- Standing rules: no vanilla particles, nothing in chat, real recorded sounds only (vanilla sounds are fine), English
  first with German as the player's choice (every text has both forms).

## How the pages draw

- **One full-window page**: the 6-row chest **plus the player's inventory area**. Everything you see is the inventory
  **title**: bitmap glyphs of font `aetherion:skilltree` placed with the pack's move spaces, and vanilla text moved to
  row heights by the fonts `aetherion:skt_<y>`. The slots hold blank items that only carry tooltips; the inventory
  rows (raw slots 54..89) get blank items too, sent by `de.aetherion.core.api.InventoryVeil` (ProtocolLib) while a
  skill page is open. The real inventory is never touched and is sent again on close.
- **The "Inventory" label**: vanilla draws it after the title. The text shader lifts every glyph whose colour is a
  **page colour** one unit towards the viewer (block `aetherion-pages` in
  `AetherionItems/resourcepack/assets/minecraft/shaders/core/rendertype_text.vsh`, written by `gen_carrier.py` from the
  art file), so the label stays hidden behind the page. A new colour goes into `TEXT_COLOURS` of the generator, then
  `gen_carrier.py` runs; `SkillArtTest` fails if one of the two is forgotten.
- **The look is data**: `gen_skill_tree_art.py` writes glyphs, advances, offsets against anchors, text rows, colours
  and the `layout` (list_rows, lane_rows, tier_cols, emblem_slot, back/reset slot, bar x ...) into
  `skilltree-art.json`. `SkillArt.java` only knows anchors (slot middles) and each thing's state. A new look is a run
  of the generator, normally not a Java change. A node must sit on a slot, or its tooltip will not answer the mouse.
- **No hover glow**: vanilla draws the slot highlight (render type gui_overlay, z 0) **before** the title, so the
  opaque art covers it. Hover = the tooltip only. Lifting the highlight with a shader may be possible; untested.
- The beta is 1.21.1 only. Newer clients (ViaVersion) get the HUD block of the text shader but not `aetherion-pages`
  (`newer_clients.py`), so the label would show there.

## The visual layer (yours to change)

| File | What |
|---|---|
| `AetherionItems/tools/gen_skill_tree_art.py` | The whole look: palette, sheets (frame + parchment), node frames (circle = value, diamond = ability, framed = lane end), links between nodes, haze (learnable), seals (back, reset), medallions, text rows, colours, layout |
| `AetherionItems/resourcepack/assets/aetherion/font/skilltree.json`, `skt_*.json`, `.../textures/font/skilltree/*.png` | Written by the generator (commit them) |
| `AetherionItems/src/main/resources/skilltree-art.json` | Written by the generator (commit it) |
| `AetherionItems/src/main/java/de/aetherion/items/skill/tree/SkillArt.java` | States to glyphs; change only when the generator gains a new kind of thing |
| `AetherionItems/src/main/java/de/aetherion/items/skill/tree/SkillPages.java` | Tooltips (`rowTip`, `nodeTip`, `ranksLine`, `whereLine`, `reason`, `resetTip`) and the click sounds (`clickList`, `clickTree`, `clickReset`, `deny`). The click logic is function |
| `AetherionItems/tools/gen_carrier.py` | Block `aetherion-pages` (the colour lift) and `WITH_ANIM` (transitions, True since the visual pass) |
| `AetherionItems/tools/tree_anim.py` | The transitions: roles (fade, glide, wipe, pop, ring, pulse) encoded in a glyph's colour + GameTime; the GLSL block and the same maths for previews; its numbers reach Java through `skilltree-art.json` (`anim`) |
| `AetherionItems/tools/gen_tooltip.py` | The tooltip in Journal ink + brass: block `aetherion-tooltip` in `rendertype_gui.vsh` (1.21.1 draws tooltips as plain fills) and the sprites `gui/sprites/tooltip/` (1.21.2+) |
| `AetherionItems/tools/render_title.py` | Preview renderer (no client needed); a fourth argument `0,0.1,0.2` draws a page at those seconds after it opened |
| `.../skill/tree/OreSight.java`, `AetherionDungeons/.../instance/ChestSight.java`, `AetherionCore/.../api/BlockGlow.java` | Glow colours of Ore Sight and Chest Sight |
| `SkillService.noteNode` / `noteBurst` | The feed note (HUD) when a node fires |
| Journal + sub-menus | `AetherionItems/src/main/java/de/aetherion/items/menu/` (JournalMenu, ...), the page builders `AetherionCore/.../api/JournalPage.java` and `ChromePage.java`, art in `AetherionItems/tools/gen_journal_art.py`, `gen_gui_chrome.py` (`draw_seal`: the one seal of every page) and `gen_gui_kit.py` |
| `AetherionCore/.../api/PageMotion.java` | What moves on the kit's pages (Journal, sub-menus, DEV menu): new lines fade in, the call ring breathes. It recolours the title on its way to the client (ProtocolLib) with the skill pages' roles (`SkillArt.pageMotion()`) |
| Dev menu | `AetherionItems/src/main/java/de/aetherion/items/menu/dev/DevLook.java` (what sits under a slot: `marks`; the title: `title`), themes per category in `DevTheme.java`; a page says what it is through `DevLook.Sheet` (`DevBoosterLab.look`) |

## Live bug fixed 2026-12-11 (keep it fixed)

The first live round kicked a player as soon as a skill page changed in place (list -> tree): "Failed to encode packet
'clientbound/minecraft:open_screen'", caused by "Can't find id for MenuType@... in map Registry[minecraft:menu]".
`InventoryVeil` (Core) re-sends the open packet with the new title through ProtocolLib, and `PacketContainer.deepClone()`
copied the packet's MenuType into a new object that is not the registry's entry. It now uses `shallowClone()` for
every packet it rewrites. Never `deepClone()` a packet that carries a registry object (menu type, item, sound), and
keep retitling through `InventoryVeil.retitle` instead of your own packet code. The GitHub ui-probe does NOT catch this:
its server has no ProtocolLib, so the veil is off there and every page opens as a fresh window. Check a page change
(list -> tree -> list, reset) on a live MMO backend before calling a pass done.
The visual pass's `PageMotion` (Core, 2026-12-12) had made the same mistake again (two `deepClone()` of OPEN_WINDOW,
which would have kicked on every Journal/DEV page); fixed to `shallowClone()` while merging, and
`PacketCloneGuardTest` (Core) now fails the build on any `.deepClone()` in Core's sources.

## Not yours (function: keep the behaviour)

`TreeNode` (ids are stored in `skills.yml` and looked up by other plugins: never rename one; values and texts are
Robb's approved content), `SkillTrees` (points, tiers, path, reset), `SkillService`, `AirLane`, `TreeHooks`,
`TreeDevTools`, the node wiring in Mining, Foraging, Farming, Fishing, Dungeons and Core, quest and tutorial texts. If
the look needs a function change, keep it small and say so in the commit message.

## Open visual items, in this order

(As handed over. All six are done, see "The visual pass, state".)

1. **The skills page and the six trees, brutal clean.** The approved v3 layout as mocks: `mocks/v3/` (skills page,
   Mining tree, the open transition as GIF and frames; drawn by `mocks/v3.py`). What the code draws today:
   `client/` (the real 1.21.1 client, ui-probe run of commit 0de918c6, cropped) and `built/` (render_title.py). Seen
   there, for example: the emblem's item sticks out of its circle (Combat's sword), "Lv 100" runs into the corner mark.
2. **The open transition** list -> tree and back (mock `mocks/v3/open-transition.gif`): `tree_anim.py` geometry to v3
   (the emblem sits on slot (0, 5), middle GUI (16, 116)); a Java encoder in SkillArt that colours each glyph by role
   and the tick its page was sent; marked glyphs must still cover the label; `gen_carrier.WITH_ANIM = True`; check it
   in the real client (ui-probe with `anim`).
3. **Tooltips restyled globally** (Robb's decision: Journal ink + brass): the pack's tooltip sprites
   (`assets/minecraft/textures/gui/sprites/tooltip/background.png` and `frame.png` with their `.mcmeta`) plus the
   text colours the tooltips use.
4. **Lesson focus**: Hilde (Combat) and the Shaft Foreman (Mining) send new players to a tree;
   `QuestProgressAccess.journalCall(player)` carries tile `SKILLS` and the skill's key as `focus`. The pages do not
   mark that row or the first learnable node yet.
5. **Journal and all its sub-menus** in one visual language with the trees.
6. **Dev menu** look (`DevLook`).

## Checking your work

### Without a client (seconds), Git Bash on Robb's PC

```bash
mvn -B -q -DskipTests install                                          # once, and after Java changes
JAR="$APPDATA/ModrinthApp/meta/versions/1.21.1-0.19.5/1.21.1-0.19.5.jar"  # any 1.21.1 client jar
python AetherionItems/tools/gen_skill_tree_art.py "$JAR"               # the art
python AetherionItems/tools/gen_carrier.py                             # after a colour change
mkdir -p build/skt
mvn -B -q -pl AetherionItems test -Dtest=SkillArtTest,SkillTreesTest "-Dskilltree.samples=$(pwd -W)/build/skt/samples.txt"
python AetherionItems/tools/render_title.py build/skt/samples.txt build/skt/render "$JAR"
```

`build/skt/render/*.png`: every page SkillArtTest draws (skills list EN/DE, every tree EN, Mining DE) the way the
1.21.1 client lays out titles. `build/` is ignored by git. Python needs `pillow` and `numpy` (`pip install pillow numpy`).

### In the real client (GitHub Actions, about 10-15 minutes)

Workflow `.github/workflows/ui-probe.yml` (harness `ci/ui-probe/`): Paper 1.21.1 + the vanilla 1.21.1 client under a
virtual display, the repo's resource pack, every SkillArtTest page opened one after the other. Result: the client's
own screenshot of every page (`pages/<index>_<name>.png`, 1280 x 720 at GUI scale 3, HUD hidden), a video, the frames
where the screen changed, the logs. It runs on every push whose **commit message contains `[probe]`** (about 6-8
minutes). The output is encrypted for the public key in `ci/ui-probe/out-key.pub` and pushed to the hidden ref
`refs/ui-out/<first 12 of the sha>`.

```bash
bash ci/ui-probe/new-key.sh              # once: private key to ~/.uiprobe/key.pem (never commit it),
git add ci/ui-probe/out-key.pub          #       public key into the repo, then commit with [probe] and push
git ls-remote origin "refs/ui-out/*"     # which commits have output
bash ci/ui-probe/fetch-out.sh <sha>      # -> build/ui-probe-out/<sha12>/build/ui-probe/ (pages/, probe.mp4, logs)
```

The gallery is the skill pages (SkillArtTest), the Journal's seven spreads and its sub-pages in English and German
(ManagerChromeTest, JournalSpreadSamplesTest; Teleports, Aetherlex and a pet's page drawn as Hub and AetherMobs lay
them out), every kind of page change as a pair `pre_*` / `move_*`, and the DEV menu (DevLookTest: every hub with its
real lines, a page of each other kind), about 150 pages.

The last pages, `move_wire_*`, are the Journal's walk **on the real wire** (2026-12-12): the probe's server draws
each page itself, unmarked, as the menus do (a page's token, `PageMeta`, only means something in the JVM that drew
it), and Core's own `PageMotion` rewrites them through ProtocolLib exactly as live (`Wire.java`;
run.sh puts the classes of the built Core and Items jars into the probe's jar and ProtocolLib's release jar into
`plugins/`). A wrong packet would kick the client right there, so this is the client-side proof next to
`PacketCloneGuardTest`; `server.log` says `[probe] wire on`. If the frames of a `move_wire_*` page show no move and
vanilla's "Inventory" label, the wire did not rewrite the page.

`pages/` is what to look at. `errors.txt` exists only when the run failed; `shader-lines.txt` holds shader complaints
of the client. Since the visual pass there is one mode: the gallery also opens the pages named `move_*`
(SkillArtTest `pagesMove`, JournalSpreadSamplesTest `motionSamples`, DevLookTest: a page with its transition,
started at the tick it opens), and `frames/<index>_<name>.png`
shows each of those transitions frame by frame (60 a second; all its frames in `frames/<index>_<name>/`, how much
each changed in `frames/index.txt`). `tip_*` pages are shot with the mouse on a node, so the tooltip is in the picture.

## Rules for this pass

- Work on your own branch from `claude/skilltree-ui` (e.g. `claude/skilltree-visual`), commit and push after every
  finished step. Never commit to `main`, never merge, never deploy: the live round runs from the cloud session.
- The clone in `C:\Users\Robbi\IdeaProjects\_deploy\aetherion-plugins` is the deploy clone and must stay on `main`:
  work in a git worktree inside it, `_tmp_skilltree` (ignored by `.gitignore`):
  `git fetch origin claude/skilltree-ui && git worktree add -b claude/skilltree-visual _tmp_skilltree FETCH_HEAD`.
- Never commit a private key, a host, a password or a port.
- Unit tests that must stay green: `mvn -pl AetherionItems test` (includes SkillArtTest, SkillTreesTest,
  DevMenuStructureTest).

## The visual pass, state (2026-12-12)

Done and seen in the real 1.21.1 client (ui-probe runs of 77879f66, c8c6ce92, efe116ba for the skill pages,
9a966d29 and a60d5f20 for the Journal, cb950d2c and a60d5f20 for the DEV menu; pictures in `client/`, previews in
`built/`):

1. **Skills page and the six trees.** One page of Journal parchment in the Journal's frame, nothing boxed. The list:
   two groups (Gathering, Fighting), each skill's item in a tall rounded tablet at the left, name beside it, points
   in amber, level at the right, and the rule under the row is its XP bar. A tree: the emblem far left on slot
   (0, 5), a trunk, four lanes growing right. A node is an ink seal whose ring is cut in three; each rank turns a
   third gold, rank 3 the whole seal. Values are round, abilities six-sided. What can be learned breathes in amber;
   what is locked is pale. Back and reset are ink discs.
2. **Transitions** (`tree_anim.py`, `SkillArt.Motion`, `SkillPages.Move`): the list's lines come in top to bottom;
   list -> tree: the list fades, the skill's item flies from its row into the emblem, the trunk and the lanes grow
   left to right, the words settle last (about 0.6 s); tree -> list: the tree folds back to the left, then the
   list's lines come (0.4 s); learning a node: the seal pops and an amber ring flies off. A page that moved is drawn
   again still after 5 minutes (the tick in the colour wraps after 20). Newer clients (ViaVersion) see every page
   in its last frame at once.
3. **Tooltips** everywhere: ink box, brass line (`gen_tooltip.py`). Text colours of the skill tooltips unchanged.
4. **Lesson focus**: the row or node a lesson sends to wears the Journal's call ring (white-hot, violet glow,
   breathing): `SkillPages.called`.

5. **Journal and all its sub-menus** (seen in the client: runs of 9a966d29 and a60d5f20, `client/journal_pages.png`). Every round
   thing on a page of the kit is now the skill pages' seal (`gen_gui_chrome.draw_seal`: ink rim, a groove, a face
   that falls off to the edge; gold when picked), in two sizes (a slot's seal 18 px, a button's 16 px), in the kit
   font and in the 30 fallback sheets alike. `PageMotion` (Core) makes the pages move the way the skill pages do: a
   line or caption that is **new** on the page fades in (0.15 s), what was already there stays (a page that redraws
   or opens again after a click does not flicker; closing the book makes everything new again), and the call ring
   of a lesson breathes. Vanilla's "Inventory" label, which showed faintly in the dark lower half of every page of
   the kit, is gone: `PageMotion.lifted` puts a kit page's colours into their page colours (white -> #FFFFFE, each
   ink one bit off), so the text shader draws the page in front of the label as it does for the skill pages. A
   title with a colour that has no page colour is left as it is (what stayed behind would be covered). The
   Journal's layout itself did not change: it was already the reference for the trees.
6. **Dev menu** (seen in the client: runs of cb950d2c and a60d5f20, `client/dev_pages.png`). `DevLook.show` sends the title as a
   component (as a legacy string the written lines lost their fonts; the menu had never been seen in a client).
   Index pages are Journal lines, shelves are pocket blocks left and right of the spine, the isle pages
   (`Farm/Fish/MineIsleDevPages`) are **ledgers** like the Journal's Codex pages: the page's seal at the head of the
   book, its buttons in one block of pockets, whatever stands alone on a seal. The Booster Lab: the well on a seal
   under a small head, the boosters in two pocket blocks, no glass.

Open (not done in this pass, Robb decides):
- No hover glow on the skill pages (see "How the pages draw").
- DEV hubs: the longest names ("Prototypes", "NPC studio", "Content kit", "Test arena", "HUD samples",
  "Pet habitats", "Forage Isle") run up to the paper's edge or the spine; they fit their line (56 / 63 px,
  DevMenuStructureTest) but leave no margin. Shorter names would fix it; names are function, so not changed here.
- Newer clients (ViaVersion) see no motion: every page in its last frame at once.

What the client taught (keep in mind):
- A bitmap provider whose **ascent is larger than its height** makes the client refuse the **whole font** (every
  glyph a box). The generator and render_title.py now stop on it.
- `fetch-out.sh` wants at least 12 characters of the sha. A run needs 5 to 6 minutes after the push.
- The probe's log line reaches the driver 0.3 to 0.6 s after the page opened; the transition sheets allow for it.
