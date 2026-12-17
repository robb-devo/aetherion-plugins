# Builds by other people on the main island

The island is our own design and our own generator. Three things on it are other people's work, taken because they
are better than what a program plants: the trees, the boulders, the ships. Their files are **not in this repository**
and never go there; neither does the stage, which holds their blocks. Robb downloaded every file by hand on
2026-12-16 (the site refuses scripts). The sha256 is of the file as downloaded.

| What | Author | Page | Licence, as the page says | File | sha256 |
|---|---|---|---|---|---|
| 370 trees (the island's woods, orchards, town trees) | exsilit | https://www.planetminecraft.com/project/tree-bundle-370-custom-trees-download/ | "You may or may not give me credit. Decide yourself and have fun!" | `exsilits-tree-repository.zip` | `c6e2eb17fcedc02ea658cac7f433a9b1736225de6fffd8a294ba8d3c8f95a592` |
| Boulders (outcrops, skerries, scree) | Dannypan | https://www.planetminecraft.com/project/yet-another-boulder-schematic-pack-in-4-styles/ | "You can use them in public, private or paid-for commission projects." "You may alter these schematics as much as you like." "Just give credit when due." | `huge-boulder-pack-26-2-no-bp-dannypan.zip` | `7eeb25687e56331ac022504019467e971862cd80ac9bcd5db74dea965c897737` |
| Carrack | thebigbaron | https://www.planetminecraft.com/project/large-carrack/ | "Do whatever you want with this. Leave credit if possible." | `largecarrack1.schematic` | `9de00a0bedfa6d007f1dd9e56638748a948b75f03eb94214f4d817222da4ebfa` |
| Cog | thebigbaron | https://www.planetminecraft.com/project/large-cog/ | the same | `largecog1.schematic` | `2b4627a3370469cebb4595e1e2d3cf89dfe7f1edc4bcffc08eef22cf770d253e` |
| Longboat | thebigbaron | https://www.planetminecraft.com/project/longboat/ | the same | `smalllongboat1.schematic` | `b11ec135919803c77dbb883447d0aef842e6af2af97aee590f889e89d9254865` |
| Two caravels | thebigbaron | https://www.planetminecraft.com/project/small-caravel/ | the same | `medievalcaravels.schem` | `acf807cc909716b4389ad77b856dc02ec1aae67563ec80568dba66989fb9f967` |

Two honest notes:

- exsilit's sentence allows use and leaves credit to us; it does not name servers either way. Taken as allowed, and
  credited here. If Robb wants it in writing, the author can be asked on the page.
- The boulder file is Dannypan's "Huge Boulder Pack 26.2 (No bp)". The licence quote is from his boulder pack's page
  above, read on 2026-12-15; that the huge pack is offered on that same page under the same words was not checked
  again against the file Robb downloaded. Same author, same kind of pack; check the page before a public credit.

What the generator does with them: trees are read one by one (`flora.py`), turned to 1.21.1 states, trees with blocks
that have no place here are left out, leaves are made persistent, each tree is planted whole with its wood recorded
so the felling rule holds. Boulders are re-clad in rock that is not minable on mmo-r (andesite, tuff, cobblestone
and their kin, in three families). Ships are cleaned (`ships.py`: torches, chests and cobwebs go because light and
cargo are props, coal becomes blackstone, the glass that stood for rigging iron bars) and set into the bay at their
own waterline, the sea outside the hull, the hold dry, with mooring lines to the quay.

Downloaded, looked at, **not used** (not good enough for this island, or no fitting place): the Ethyria houses, the
Stonemaiden Inn, the small library, the airship, the blacksmith, a windmill, a hobbit bundle, `T1`, a second boulder
file (`boulders-by-dannypan-fixed.zip`), the ship collection as a world (`medieval-ship-collection.zip`). Every
house, hall, mill, wall and bridge on the island is built by `kit.py` and the district modules.

Also read, for old `.schematic` block ids only: WorldEdit's `legacy.json` (fetched into the cache by `assets.py`, not
committed).

Credits for the game's credit page: trees by exsilit, boulders by Dannypan, ships by thebigbaron (Planet Minecraft).
