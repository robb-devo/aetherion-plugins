# Main island: public builds to download (for a PC run)

The cloud session cannot download from Planet Minecraft (403 for scripts); the pages were read with the fetch tool.
This list is for **one short run on Robb's PC**: download every file below into one folder, then push the folder
encrypted (never into a branch of this public repository):

    bash docs/mainisland/builds/push.sh <folder>      # prints  pushed: refs/mainisland/builds-<UTC>

The cloud opens it with `bash docs/mainisland/builds/fetch.sh` into `/mnt/project-files/mainisland/builds/`.

Rules for the run: no visible windows, no game start; a file that needs a login, a paywall, an ad wall or a captcha is
skipped (write its name into `SKIPPED.txt` in the folder, with the reason). Keep the file names the site gives; put
each download into the sub folder named below. Do not unpack archives. A download that fails after two tries is
skipped too. Report only the last line of `push.sh` and the list of skipped files.

Every build below has a usage statement on its page that allows use on a server (quoted in
`docs/mainisland/REFERENCES.md`); builds without such a statement are not on this list.

## 0. Already on the PC (no download)

Copy the whole folder `Desktop\Aetherion-Handoff\morningbell-builds` (the six Morningbell library builds with their
`CREDITS.md`) into the folder as `morningbell/`.

## 1. Downloads

Planet Minecraft's own download buttons are `<page>download/schematic/` and `<page>download/worldmap/`; where a page
only links a mirror (MediaFire, Dropbox, the author's site), take the link from the page's download button.

| # | Sub folder | Page | Download |
|---|---|---|---|
| 1 | `houses/ethyria` | https://www.planetminecraft.com/project/medieval-house-pack-4288709/ | https://www.planetminecraft.com/project/medieval-house-pack-4288709/download/schematic/ |
| 2 | `houses/itsazza` | https://www.planetminecraft.com/project/medieval-schematic-pack/ | https://www.planetminecraft.com/project/medieval-schematic-pack/download/schematic/ (or the page's button) |
| 3 | `houses/viridion` | https://www.planetminecraft.com/project/viridions-medieval-building-pack/ | the page's schematic download |
| 4 | `houses/klotz` | https://www.planetminecraft.com/project/medieval-schematic-pack-1/ | https://www.planetminecraft.com/project/medieval-schematic-pack-1/download/schematic/ (also the map mirror if offered) |
| 5 | `houses/moin` | https://www.planetminecraft.com/project/free-medieval-house-axiom-schem-nbt-world/ | the `.schem` (or `.nbt`) download |
| 6 | `ships/bigbaron` | https://www.planetminecraft.com/project/small-caravel/ | https://www.planetminecraft.com/project/small-caravel/download/schematic/ |
| 7 | `ships/bigbaron` | https://www.planetminecraft.com/project/large-cog/ | https://www.planetminecraft.com/project/large-cog/download/schematic/ |
| 8 | `ships/bigbaron` | https://www.planetminecraft.com/project/large-carrack/ | https://www.planetminecraft.com/project/large-carrack/download/schematic/ |
| 9 | `ships/bigbaron` | https://www.planetminecraft.com/project/small-galley/ | https://www.planetminecraft.com/project/small-galley/download/schematic/ |
| 10 | `ships/bigbaron` | https://www.planetminecraft.com/project/longboat/ | https://www.planetminecraft.com/project/longboat/download/schematic/ |
| 11 | `ships/bigbaron` | https://www.planetminecraft.com/project/medieval-warship-collection/ | https://www.planetminecraft.com/project/medieval-warship-collection/download/worldmap/ (or its MediaFire zip) |
| 12 | `ships/benner` | https://www.planetminecraft.com/project/medieval-pack-transportcargo-ship/ | https://www.planetminecraft.com/project/medieval-pack-transportcargo-ship/download/schematic/ |
| 13 | `ships/darkelf` | https://www.planetminecraft.com/project/small-medieval-boat-4181431/ | https://www.planetminecraft.com/project/small-medieval-boat-4181431/download/schematic/ |
| 14 | `town/stalls-dusty` | https://www.planetminecraft.com/project/dustys-medieval-market-stall-bundle-contains-15-different-stalls/ | the page's download (a mirror) |
| 15 | `town/library-divinewolf` | https://www.planetminecraft.com/project/small-medieval-library/ | https://www.planetminecraft.com/project/small-medieval-library/download/schematic/ |
| 16 | `town/forge-aspect` | https://www.planetminecraft.com/project/medieval-blacksmith-s-forge-amp-house-free-schematic/ | https://www.planetminecraft.com/project/medieval-blacksmith-s-forge-amp-house-free-schematic/download/schematic/ |
| 17 | `town/inn-desumotoko` | https://www.planetminecraft.com/project/medieval-structure-stonemaiden-inn/ | https://www.planetminecraft.com/project/medieval-structure-stonemaiden-inn/download/schematic/ |
| 18 | `town/airship-pwncraft` | https://www.planetminecraft.com/project/fantasy-steampunk-airship/ | https://www.planetminecraft.com/project/fantasy-steampunk-airship/download/schematic/ |
| 19 | `farm/windmill-xerxes` | https://www.planetminecraft.com/project/small-medieval-windmill-with-schematics-download/ | https://www.planetminecraft.com/project/small-medieval-windmill-with-schematics-download/download/schematic/ |
| 20 | `arena/globovision` | https://www.planetminecraft.com/project/gladiator-arena-download/ | the page's map download (MediaFire) |
| 21 | `trees/exsilit` | https://www.planetminecraft.com/project/tree-bundle-370-custom-trees-download/ | https://www.planetminecraft.com/project/tree-bundle-370-custom-trees-download/download/schematic/ |
| 22 | `trees/threadbuild` | https://www.planetminecraft.com/project/free-custom-tree-amp-rock-pack-30-detailed-natural-trees-amp-boulders-schematic-amp-map/ | the page's schematic download |
| 23 | `trees/imperium` | https://www.planetminecraft.com/project/european-tree-pack/ | https://www.planetminecraft.com/project/european-tree-pack/download/schematic/ |
| 24 | `rocks/dannypan` | https://www.planetminecraft.com/project/yet-another-boulder-schematic-pack-in-4-styles/ | https://www.planetminecraft.com/project/yet-another-boulder-schematic-pack-in-4-styles/download/worldmap/ |

The island is designed so that it stands without any of these (every slot has an own design); each download that
arrives and fits its slot replaces or enriches that design. So a partial result is useful: push what worked.
