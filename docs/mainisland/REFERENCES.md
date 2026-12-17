# Main island: what was read before building, and what was taken from it

Step 0 of the rebuild (2026-12-16). The raw notes, page by page, are kept beside this file:

- `research/hub-design-notes.md`: hubs and capitals of other games, spawn design, real towns, technique
- `research/builds-town-harbour.md`: public builds for town and harbour, 14 slots, with each page's usage words
- `research/builds-country-wild.md`: public builds for country, wilds and the combat land, 12 slots

In those notes every line is tagged: **[S]** read on a page in that session (the URL is given), **[K]** background
knowledge that was *not* checked, **[I]** our own inference. The page-reading tool gave out after about twenty
pages an hour, so several topics (real towns, building technique, floating islands) have no checked source at all;
the notes say so. Nothing here should be quoted as fact beyond its tag.

## What shaped the plan

| Source (read) | What it shows | What the island does with it |
|---|---|---|
| Hypixel SkyBlock, Hub Island and its 2026 rework ([wiki](https://hypixelskyblock.minecraft.wiki/w/Locations/Hub_Island), [changelog](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/January_30), a secondary guide) | services used in short loops grouped in one village; five skill areas round it; each skill area ends in the exit to its island; an event building without daily use is abandoned | Lullvane holds every service round one court; four roads, four countries, four Leaps at their far ends; the Colosseum stands on the mine road, where people pass anyway |
| Wynncraft: [Detlas](https://wynncraft.wiki.gg/wiki/Detlas), [Ragni](https://wynncraft.wiki.gg/wiki/Ragni), [Nemract](https://wynncraft.wiki.gg/wiki/Nemract) | one plaza with all utilities; four gates that map to four regions; the bank in a corner so the plaza stays open; a port with the quay along the whole town and one street beside it | four gatehouses, one per road (north to the harbour, south to the mine, west to the farms, east to the forest); the court is open, the hall on its edge; Anker's quay runs the whole front of the harbour, its halls and warehouses along it |
| Planet Minecraft, ["Spawns can make all the difference"](https://www.planetminecraft.com/blog/spawns-can-make-all-the-difference/) | one focal building seen from the spawn point; the way out obvious without a wall of signs | the bell tower over the hall is the town's one tall thing, set where the bay and the court see it; signposts only at junctions |
| A sold hub map, "Skyland Skyblock Spawn" ([listing](https://builtbybit.com/resources/skyland-skyblock-spawn-501x1015.106901/)), about 500 x 1,015 | the same list of features as ours fits a map of that size | 750 leaves room between the districts: spent on land, not on more buildings |
| Guild Wars 2: [Lion's Arch redesign](https://guildwars2.com/en/news/hidden-arcana-designing-the-new-lions-arch), [Divinity's Reach](https://wiki.guildwars2.com/wiki/DR) | the old city scattered its services; the new one groups places by how they are used and makes landmarks the signs; a raised core with radial roads | landmarks name the services (the bell tower, the Great Crane, the headframe, the mill's sails, the Long Watch); the capital is the raised core |
| World of Warcraft, [Stormwind](https://warcraft.wiki.gg/wiki/Stormwind_City) | districts parted by water and joined by bridges: the edges do the wayfinding | the bay, the Bellwater, the Eastbrook and the Millrace part the countries; six named bridges |
| Final Fantasy XIV, Limsa Lominsa ([wiki](https://ffxiv.consolegameswiki.com/wiki/Limsa_Lominsa_Lower_Decks), a [player thread](https://forum.square-enix.com/ffxiv/threads/497102-Dear-god..-please...-more-aetheryte-in-Limsa-Lominsa)) | tiers are a tax on every errand; players complained | two levels only (quay and terrace), joined by the High Street's straight ramp on the gate's axis; camps for the long ways |

Not checked against a source and used only as craft sense: street widths of old walled towns, the reading of roofs
and wall depth at Minecraft's scale, how the underside of a floating island should taper.

## Public builds

The two build notes list what was found, with the usage sentence of every page that was read, and what was rejected
and why (non-commercial licences, empty terms, paywalls). Robb downloaded the shortlist by hand
(`BUILDS_TO_FETCH.md`). **Three packs are on the island**: exsilit's trees, Dannypan's boulders, thebigbaron's
ships; author, page, licence words and sha256 of each file are in `AetherionHub/tools/mainisle/BUILDS.md`. Everything
else that was downloaded was looked at and left out (the houses, the inn, the library, the forge, the windmill, the
airship): none of it met the standard Robb set, and all buildings are our own.

Our own precedents, read first: the Farming, Fishing and Mining isles' generators (`Aetherion*/tools/isle/README.md`:
an isle built by a program, grafted or swapped into a live world), `AetherionTutorial/tools/isle/` (Morningbell's
generator, its caster and its `BUILDS.md`), `docs/mainisland/RESEARCH.md` (the prep thread's research).
