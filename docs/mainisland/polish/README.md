# Main island polish (2026-12-17): start here

Robb walked the new mmo-r main island the night it went live (2026-12-17 00:49 CET): the island as a whole "der
Hammer", the Borderlands, the Crypt, the harbour's ships, the lighthouse and Clucksworth loved; the spawn and the
capital far too full, houses without interiors, NPCs in a heap doing nothing real, stalls without traders, broken
paths, odd block boats at Tackle, foreign animals and pets everywhere, crawlers on high walls, a Shabby Mine that
underwhelms. This polish answers his list and what a search along it found. Branch `claude/mainisle-polish` (the
work branches capital, harbour, interiors, life, mine, server and paths merged; PR #471). **Live since 2026-12-17
10:46 CET** (round `islepolish`, below); nobody has seen it in a client yet.

| File | What changed |
|---|---|
| `CAPITAL.md` | the spawn (Ledger's Court) calm; Lullvane from 88 houses to 37, one shop a trade, street props cut to a third; Clucksworth two cottages fewer, the mill's path |
| `HARBOUR.md` | Anker Harbour from 28 buildings to 15, each for something; the market's stalls with keepers; Gullrest a working fishing hamlet; the block dinghies replaced by prop boats |
| `../PROGRESS.md`, "The interiors" | every building one can enter furnished by its role, props only (codes 8800..8851) |
| `LIFE.md` | the people's days: own posts, schedules, real work, small events (`quests-life.json`, `LifeDirector`) |
| `MINE.md` | the Shabby Mine two levels deeper with a crew of five (`MineCrew`), the summit of Mount Skyreach |
| `SERVER.md` | the Java half: editor NPCs talk in the talk field, land animals only ours, no pets in houses, cave pets only in rock, the Wall Crawler's grip, the Crypt's sign |
| `../PROGRESS.md`, "Things a successor must know" | paths graded twice (`land.grade_paths`), stairs across paths, `pathscan.py` |

## The merged island

1,661 props (454 interior pieces in 90 of the 112 buildings one can enter), 6 ropes, 223 seats. The stage (never in
this repository: bought trees and ships inside) is in the project files:
`mainisland/stage/polish/mainisle-polish-stage-18ab8781.tar.gz`, sha256
`18ab878196becf030466e62a0d07980d04e341aca89f7691bbe989bb14498ee7` (4,144 chunks, blocks sha256 `fa8ecde8...`).
Rehearsed on a stand-in of the live world (the survey of 2026-12-15 with round mainisle's graft): 19 proofs, 0 bad.
The minimap's six sheets and the wall map are painted from it.

## The live round `islepolish`

Branch `claude/islepolish-deploy`, folder `deploy/islepolish` (never merged): one call `prep.sh --go` after the
upload. Preflight first (jars against the recent rounds' and the surface check, the graft's own dry run on mmo-r's
live world, who would wake up in a new wall, the config values, the editor NPCs, the served pack). Then: the pack,
one chat line, each backend restarts at once (mmo-r first, the hub last). On mmo-r with the server down: players
standing where the new island has a block go to the spawn (`rescue.py`), the island goes in (`graft.py`), four
files get their values leaf by leaf (`cfg.py`: Quests `npcs.yml` five NPCs, Items `areas.yml` the Shabby Mine's
zone, Items `pet-habitats.yml` five heights, Mining `config.yml` the crew); after the start every chunk of the island
is loaded once for its light. On every server: every NPC made with the in-game editor (like "Jist") is deleted with
its file and no backup (Robb 2026-12-17 01:03 CET); the editor itself and the quests stay.

Rehearsed on a fake network: the dry run, the whole round, `rollback.sh --all` (jars, pack, world and the three
patched files back byte for byte; the Mining crew keys and moved players stay by design), a failing mmo-r start
(rolls itself back to exactly the state before, the other six untouched) and a second run (refused).
`rollback.sh --server <alias> | --pack | --all` only on Robb's word.

**Ran 2026-12-17 10:40 to 10:46 CET** (Robb's go 10:31 CET): main `a945e8ba`, all seven OK, no rollback, nobody
online. Served pack `858d78fe` (was `70f1dcb4`). mmo-r: 11 editor NPCs gone, 4,095 chunks replaced, 1,661 props and
223 seats in, 8 of 9 player files on the island and none in a new wall, `npcs.yml` 11 values, `areas.yml` 4,
`pet-habitats.yml` 5, the Mining crew 7 keys; WorldDecor 2,425 props in `world`, the people's day 60 NPCs. mmo-i and
mmo-m lost 12 editor NPCs each, the others had none. Errors: only Essentials' known "unsupported server version".
The light pass was **skipped**: `forceload query` found 4 force loaded chunks of the world's own, and the pass never
lets go of chunks it did not force. The server lights each chunk of the island when it is first loaded (graft.py
writes them with `isLightOn 0`). The Shabby Mine's crew logs nothing at start: it stands up when a player loads its
chunks and warns only if a spot is not free.
