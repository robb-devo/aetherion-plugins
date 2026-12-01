# Morningbell's library builds

The landmarks of the tutorial isle are builds by professional builders from Planet Minecraft. Each one is pasted
from the author's own download and fitted to its spot by `library.py` (the meadow it was saved on goes, a few bays
of length at most, a bell in a tower that had none, the red bell of the ferry on the cog's sail); what the authors
built stays as they built it.

The downloads are **not** in this repository. They live in the builds folder, on Robb's PC
`Desktop\Aetherion-Handoff\morningbell-builds`, whose `CREDITS.md` quotes every author's usage statement word for
word. The generator needs that folder:

    python isle.py <out dir> --builds <builds folder>

`builds.file()` stops the run when a file is missing and warns when its sha256 is not the one below.

| On the isle | Build | Author | Usage (in short, see CREDITS.md) | File in the builds folder |
|---|---|---|---|---|
| The church with the great bell on the summit | Small Medieval Church | TheHyperboloid | free to use on a server, credit optional | `belltower/hyperboloid-small-medieval-church-world.zip` |
| The lighthouse at the harbour mouth | Medieval Lighthouse | Meowbeard | free to use everywhere, credit appreciated, not to be claimed or redistributed | `lighthouse/meowbeard-medieval-lighthouse.schem` |
| The windmill across the lane from Hob's field | Windmill (Medieval) | MrBirdy | an empty shell, free to use | `windmill/mrbirdy-windmill-medieval.nbt` |
| The quarry crane | Mini Medieval Assets (the dockside crane) | Itzz_Aspect | use and modify on private or public servers, not to be re-uploaded or sold | `crane/itzz-aspect-mini-medieval-assets.schem` |
| Burr's camp: the tent and the log wagon | Traders & Travellers Schematic Pack | Dannypan | public, private and paid projects, with credit | `stall/dannypan-traders-and-travellers.zip` |
| The ferry at the pier (and in the arrival film on the mainland, `ferry_cog.json`) | Medieval Ship, Cog "Frieda" | DieKalteHand | free to use with credit | `ship/diekaltehand-cog-frieda.schem` |

Pages:

- Small Medieval Church: https://www.planetminecraft.com/project/small-medieval-church-5128506/
- Medieval Lighthouse: https://www.planetminecraft.com/project/medieval-lighthouse-4867205/
- Windmill (Medieval): https://www.planetminecraft.com/project/windmill-medieval/
- Mini Medieval Assets: https://www.planetminecraft.com/project/mini-medieval-assets/
- Traders & Travellers: https://www.planetminecraft.com/project/traders-amp-travellers-schematic-pack-1-21-5-axiom-blueprints-vanilla-friendly-free/
- Medieval Ship, Cog "Frieda": https://www.planetminecraft.com/project/medieval-ship-cog-frieda/

sha256 of the files the isle was built from (also in `library.py`):

| File | sha256 |
|---|---|
| `belltower/hyperboloid-small-medieval-church-world.zip` | `d5599ba77e1e7e93ad89c5346f00a6890e8e84aaf0d484871481106007732dc9` |
| `lighthouse/meowbeard-medieval-lighthouse.schem` | `2616cb771a7ecb8c11a1895fda894bf07d1ae1719aae8be51c39fb174785be27` |
| `windmill/mrbirdy-windmill-medieval.nbt` | `64b316a991f925e5ad5d55258b24697ee9fe7dd8cb2542ab4c9535f314cf6835` |
| `crane/itzz-aspect-mini-medieval-assets.schem` | `224e22c6cb13e22173ed9f3297d4c24e3d2fe5c06c219c410894786ad0995f95` |
| `stall/dannypan-traders-and-travellers.zip` | `882da5d332cae1d5530f9e8f8b2baa7e37e034b0c019e27681bfd4b21fce8451` |
| `ship/diekaltehand-cog-frieda.schem` | `dc5e9972df1eccbe9f0dad14fe70f235ee385e2174c82ad5eccd72ea8f8a223e` |

Not used, although downloaded: Daderius' Stone Bridge and Medieval Wooden Bridge and BlockClimb's Medieval bridge
(their licences rule out commercial use; they are also 35 to 56 blocks long for brooks three blocks wide).

## Own designs

Where no library build fits, the isle has its own pieces, drawn from the same few materials as the church so they
read as the work of the same masons and carpenters:

- the Bell Steps, three stone flights from the church down to the plateau (`site_bell.py`);
- the stone arches over the brook: the Spring Bridge at the foot of the steps and the forge bridge over the race
  (`bridges.Arch`);
- the timber bridges: the Fall Bridge right above the lip of the fall and the footbridge on the lane to the farms
  (`bridges.Timber`);
- the Overlook on its spur of rock beside the fall and the stone stair down to the quarry (`site_falls.py`).
- the lamps: the island's own lamp props since round 4 (2026-12-01: street lamp, twin lamp, wall lantern, low
  lantern, quay lamp, post-top lantern; `AetherionItems/tools/gen_world_props.py`, placed by `decor.lamp`), each
  with a real light block; the other world props (the quarry's track, cart and bunker, finger posts, boats, racks)
  are the same family;
- Wren's fold on the Tower Meadow with the shepherd's camp (`site_fold.py`), the quarry's adit, track and bunker
  (`site_quarry._adit`, `_track`, `_works`), the six hidden places of the island's chests (`site_secrets.py`) and the
  island's dressing of props (`site_props.py`).
