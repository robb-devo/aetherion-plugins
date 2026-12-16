# Hub island design references (research notes)

IMPORTANT LIMITATION: the WebFetch budget (100/hour, shared) ran out after ~20 page reads. WebSearch returns only titles/URLs. Topics 1, 2, 4 are partly source-backed. Topics 3, 5, 6, 7 are mostly NOT source-backed.
Tags: [S] = read in a fetched page (URL given). [K] = my background knowledge, NOT verified in this session, treat as unchecked. [I] = my inference/design suggestion.

---------------------------------------------------------------
## 1. Hypixel SkyBlock Hub

Facts
- [S] Hub area list (wiki groups by parent area): Village (spawn and centre): Auction House, Bank, Bazaar Alley, Builder's House, Community Center, Museum, Fashion Shop, Flower House, Canvas Room, Hexatorum, Pet Care, Sewer, Taylor's Shop, Abiphones. Forest (Foraging Camp). Combat Settlement (Archery Range, Library, Thaumaturgist, Trade Center). Graveyard (Tavern, Crypts). Catacombs Entrance. Mining District (Blacksmith). Coal Mine (leads to Gold Mine). Farm (Farmhouse, travel to The Barn). Fishing Outpost. Carnival. Colosseum ("not much here anymore"). Mountain (Weather Station). Wizard Tower (Wizard Portal to Rift). Ruins (wolves). Rabbit House. Wilderness (Artist's Abode, Dark Auction). https://hypixelskyblock.minecraft.wiki/w/Locations/Hub_Island
- [S] The wiki gives no compass directions, distances or size. I found no source for hub size in blocks.
- [S] Skill-area exits to other islands are done by travel NPCs/entrances inside the skill area: Coal Mine -> Gold Mine, Farm -> The Barn, Foraging Camp -> The Park, Wizard Tower portal -> Rift. Same URL.
- [S] Hub moved to modern Minecraft with "an entirely new look" in the 30 Jan 2026 alpha; stated reason is a plan to move SkyBlock off 1.8.9 during 2026 (single min version). No layout details on that page. https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/January_30
- [S, secondary guide, alpha coverage, treat as soft] Old hub "functional but messy". New hub: five skill spokes (foraging, combat, mining, farming, fishing) around the Community Center in the middle; auction house, bazaar, banker and vault grouped deliberately; museum and Hex as neighbourhoods; aim is less friction in short repeated trips (bank, bazaar, AH, service NPCs, travel exits). https://notenoughcoins.pages.dev/guides/new-hub-guide-2026
- [K] Old hub: spawn at village, everything within roughly 150-250 blocks of the village; areas separated by open grass, no real roads. Unverified.

Lessons (for 750x750)
- [I] Your structure (town centre + 5 spokes) is exactly what Hypixel converged on in its rework; it validates the plan. The reason they gave: services used in short repeat loops (bank/AH/bazaar) must sit in one cluster.
- [I] Put banks/auction/market/crafting/travel board within a ~60-block-radius cluster around spawn; the wiki's Village list has ~15 services, so budget about 15 service buildings in the core.
- [I] Keep "travel exits" (launch pads) at the far end of each skill spoke, as Hypixel does (Coal Mine -> Gold Mine, Farm -> Barn, Foraging Camp -> Park): the skill area is the destination, the exit is a reward at its end.
- [I] Colosseum is listed as "not much here anymore": an event building with no daily use gets abandoned. Give yours a recurring function (arena queue, duel board) or place it cheaply on a spoke.

---------------------------------------------------------------
## 2. Wynncraft towns

Facts (all [S]; the wiki gives coordinates but NO sizes)
- Ragni (-820,-1580), level 1: castle at west end overlooking the city; castle square in front where main road and N-S road meet; main road east-west from castle to east bridge/gate with most shops; N-S road links north and south gates, farms on its north stretch between inner wall and moat; circular southern plaza with pavilion (Guild Master, banner); moat on N, E, S with a bridge to each gate; deep ravine around a small plain. Bank NE of castle entrance (3 Emerald Merchants); armour merchants SE of castle entrance; weapon/potion/scroll merchants east half of main road; Item Identifier at east end by the bridge; Party Finder next to the east bridge; crafting stations in plaza corners. Three gates: East (main, to Detlas, two Guard Golems), North (coast, Nemract), South (ravines). https://wynncraft.wiki.gg/wiki/Ragni
- Detlas (470,-1582), level 10: "Marketplace" large open central plaza holding most amenities; N-S road and E-W road linking four gates; Bank at SE corner of marketplace; Item Identifier at the centre; all eight crafting stations in the marketplace near the bank; merchants spread by direction (weapon N side, armour NW, potion NE of identifier, scroll/dungeon scroll near S gate, powder master near N gate, ticket merchant south of E gate); Party Finder outside Bank; Hourglass Tower NW; Airbase SW (airship to Cinfras); Barracks NE (combat dummies); four gates each guarded by level 20 golems, each gate leads to a different region (W Ragni/Nivla, N Nemract, E Almuj/Black Road, S Corruption). Fast-travel entrances (tunnel, wagon, airship) are just outside the gates or at the airbase. https://wynncraft.wiki.gg/wiki/Detlas
- Nemract: Wynn's only port; a main E-W road runs the whole town, docks lie between waterfront and city along the full length; Bank in middle of town with Party Finder at centre; ship (V.S.S. Seaskipper) docks and sells boat passes; same service set as Detlas; Library at west edge, mansion on edge, church outside east gate; entrances W, E, S. https://wynncraft.wiki.gg/wiki/Nemract
- Selchar, Almuj, Cinfras: not fetched (budget). No data.

Lessons
- [I] Detlas works because: (1) one open plaza holds every utility, so the "chore loop" is a single walk; (2) four gates map one-to-one to four regions, so direction = destination; (3) bank is in a corner of the plaza, not the middle, so the plaza stays open; (4) travel shortcuts sit outside the gates, not inside, so players cross the town once.
- [I] Port town model (Nemract): docks run the full town length, one E-W spine road parallel to the quay. For your harbour: one quay promenade + one parallel main street, services between them.
- [I] Ragni-style castle-at-one-end gives a landmark to orient by; Detlas-style plaza gives a hub. For a capital use both: keep/landmark on a rise at one edge of the plaza.
- [I] Same-service-set-per-town (bank, identifier, 8 crafts) is a Wynn convention; in your hub keep exactly one of each so players learn where things are.

---------------------------------------------------------------
## 3. What makes a good server spawn/hub

Facts
- [S] Planet Minecraft blog "Spawns can make all the difference": make spawn impressive in scale; varied blocks and walls with depth; avoid simple square structures; make the route obvious with signs/paths; do not use "a million signs"; common mistakes: no identifiable spawn, non-linear/unclear layout, too little or too much information, ambiguous spawn placement. No numbers. https://www.planetminecraft.com/blog/spawns-can-make-all-the-difference/
- [S] Commercial spawn "Skyland Skyblock Spawn" listed at 500x1015 (title says 501x1015), tagged Large, Hypixel-inspired medieval fantasy: contains spawn points, NPC spots, crate area, auction house, bazaar, mining caves, altars, a PvE arena, jump pads to other islands, market square, bank, farms, village houses, witch house; says every building furnished inside and out. Java 1.18-1.21.11, schematic paste needs FAWE if crashing, set randomTickSpeed 0 before paste. https://builtbybit.com/resources/skyland-skyblock-spawn-501x1015.106901/
- [K, unverified] Typical sold spawn sizes 200x200 to 500x500; build teams warn against 1:1 realistic scale (too much walking) and favour exaggerated chunky shapes readable from spawn. I could not source forum threads on entity/display counts; none read.

Lessons
- [I] A commercial "Large" Hypixel-style hub is ~500 wide and fits the same feature list you have (market, bank, farm, mine caves, arena, jump pads). 750x750 is ~2.25x that area: you have room for real distances between spokes, so spend it on travel-worthy space between districts (open terrain), not more buildings.
- [I] Spawn should have one unmistakable focal structure visible from spawn point (keep/tower), one main path, <10 signs.
- [I] Performance (unsourced): keep display entities/armor stands for decoration low, prefer block-built detail; set randomTickSpeed 0 in decorative-only zones; paste with FAWE in chunks.

---------------------------------------------------------------
## 4. MMO capital layouts

Facts
- [S] Divinity's Reach (GW2): circular, multi-tier. Upper city at centre (Royal Palace, Chamber of Ministers); lower city around it split into six ground districts by six high roads, each dedicated to one of six gods, each with matching low road and plaza; separate race districts (Ascalonian, Elonian, Krytan), two commons districts (Eastern/Western) for shops and festivals; crypts underneath. https://wiki.guildwars2.com/wiki/DR
- [S] Lion's Arch redesign (ArenaNet): old city scattered services "haphazardly" with few gathering spaces; new layout groups locations by how players use them; landmarks (giant octopus, jellyfish) act as guides to services; performance was a reason to rebuild (remove frame-rate-hurting elements); open areas for events/roleplay. https://guildwars2.com/en/news/hidden-arcana-designing-the-new-lions-arch
- [S] Stormwind: roughly rectangular districts separated by canals joined by bridges; Trade District at centre holds most banks, auction houses, inns; Old Town east, Mage Quarter west, Cathedral Square north, Dwarven District NE (tram), Keep rises highest, Harbor is the northernmost district beside Cathedral Square; Valley of Heroes beyond the gate. https://warcraft.wiki.gg/wiki/Stormwind_City
- [S] Limsa Lominsa: Upper Decks and Lower Decks are separate zones; Lower Decks has Aetheryte Plaza plus 3 mini-aetherytes (guilds, Hawkers' Alley, Fishermen's Guild); Fisherman's Bottom is the lowest point; Ferry Docks sail to Thanalan; Zephyr Gate to the countryside. https://ffxiv.consolegameswiki.com/wiki/Limsa_Lominsa_Lower_Decks
- [S] Player criticism: in Upper Decks there were only three aetherytes, players "hold W with auto-run" and must cut through the Aftcastle; compare Ul'dah's five aetherytes none far from another. https://forum.square-enix.com/ffxiv/threads/497102-Dear-god..-please...-more-aetheryte-in-Limsa-Lominsa
- Not fetched: Boralus, Novigrad.

Lessons
- [I] Vertical tiering (Limsa decks, DR upper/lower) is a navigation tax; players complained. For a Minecraft hub with 1-2 tiers max (harbour level vs. town on hill), give each tier two connectors: one stair/ramp road plus one fast option (lift, launch pad).
- [I] Radial six-spoke with a raised core (DR) maps well to your 5 spokes + harbour = 6 radial directions. Make the harbour the 6th spoke, not a side area.
- [I] Landmark-as-service-sign (Lion's Arch octopus): give each service group one distinctive roof/silhouette (bank = domed vault, market = banners/awnings, crafts = chimney smoke) readable from 100+ blocks.
- [I] Canal/water-separated districts (Stormwind) turn district edges into free wayfinding; your harbour inlet or a river can divide trade quarter from residential.

---------------------------------------------------------------
## 5. Real compact coastal/steep/insular towns

Facts
- NOT retrieved: all page fetches for Mont-Saint-Michel, Dubrovnik, Rothenburg, Visby, Kotor, Hallstatt hit the budget limit. The search result list confirms relevant pages exist (Wikipedia Walls of Dubrovnik, rothenburg.de town wall page, Visby City Wall) but I read none of them.
- [K, unverified, check before use]: Mont-Saint-Michel island ~900 m circumference, ~80 m rock, abbey at summit, one spiral main street (Grande Rue) from the gate up to the abbey, ramparts around the base. Dubrovnik: walls ~1,940 m, Stradun ~300 m long, ~10 m wide, old town about 700 x 300 m. Rothenburg: wall ~3.4 km, two market squares, church off the market. Visby: ring wall ~3.4 km with ~27 towers (K).

Lessons (all [I])
- Real old towns are about 300-700 m across, i.e. 300-700 blocks at 1:1; your 750-block island at 1:1 would hold one whole old town and nothing else. Compress: capital at ~1:2 (150-250 block walled area), leave the rest for spokes.
- Main street ~9-10 blocks wide (Stradun-like) plus 3-5 block side streets, 2-3 block alleys; this keeps sight lines short and feels dense.
- Steep island: one switchback main road plus stair shortcuts; terraces (Amalfi/Madeira, K) as stepped farm plots with a mule path / levada channel along the contour: farming spoke can use this.

---------------------------------------------------------------
## 6. Minecraft terrain and organic building technique

Facts: none fetched this session. Everything below is [K]/[I] general craft knowledge, not source-checked.

Rules of thumb ([K/I])
- Terrain: block out macro silhouette first (3-4 height levels), then erode: noise cliffs, 1-3 block steps, gravel/coarse dirt slopes. Layer palettes by height: sand/gravel at waterline, grass + coarse dirt + podzol midslope, stone/andesite/tuff at cliffs, snow/calcite at peaks. Cliff strata: horizontal bands of stone, andesite, tuff, deepslate, 2-6 blocks thick, broken irregularly.
- Rivers/beaches: bed gravel/clay/sand mix, depth 2-3 centre, widen on bends. Beach 3-8 blocks of sand with gravel patches.
- Trees: tapered trunk (2-3 wide base -> 1), 3-5 main branches, leaf clumps in lobes with holes, mix of 3+ sizes, never uniform spheres.
- Paths: mix dirt path, gravel, coarse dirt, cobble, ~60/20/10/10, irregular 3-5 block width, edges frayed with grass/ferns.
- Roofs: overhang 1-2 blocks, 45 degree or steeper, 2-3 block-deep rafters; gradient with stairs/slabs mix, darker underside.
- Walls: depth by recessing/protruding 1 block (timber frame proud, plaster recessed), mixed palette 60/30/10.
- Palettes 1.20/1.21: stone bricks + cobble + andesite + mossy variants; spruce/dark oak frames with calcite/diorite or white-concrete-powder-free plaster (calcite, diorite, smooth quartz); deepslate tile roofs; mud bricks; tuff bricks (1.21, cool grey stone); copper (waxed, oxidising gradient) for domes/roof accents.

Lessons: [I] set a 3-block-palette per district; limit to 5-6 materials per building.

---------------------------------------------------------------
## 7. Floating island design

Facts: none fetched. All [K/I].
- Silhouette: inverted cone / stalactite taper, underside roughly 1-1.5x island depth; jagged ridge lines not smooth cone; 3-6 hanging spires of varying length; roots/vines hanging from the rim; waterfalls falling off the edge that fade to mist (particles); satellite rocks 5-30 blocks wide at varied distances; chains/bridges to satellites; clouds below to hide the void.
- Underside needs strata like Hallelujah Mountains (vertical columns) or Laputa (roots wrapping rock).

Lessons [I]: 750-wide island needs about 150-250 block depth underside to read as floating; carve harbour bay as a notch in the rim with waterfall overflow.

---------------------------------------------------------------
## Sources (URLs actually read)
- https://hypixelskyblock.minecraft.wiki/w/Locations/Hub_Island
- https://notenoughcoins.pages.dev/guides/new-hub-guide-2026
- https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/January_30
- https://wynncraft.wiki.gg/wiki/Ragni
- https://wynncraft.wiki.gg/wiki/Detlas
- https://wynncraft.wiki.gg/wiki/Nemract
- https://www.planetminecraft.com/blog/spawns-can-make-all-the-difference/
- https://builtbybit.com/resources/skyland-skyblock-spawn-501x1015.106901/
- https://guildwars2.com/en/news/hidden-arcana-designing-the-new-lions-arch
- https://wiki.guildwars2.com/wiki/DR
- https://warcraft.wiki.gg/wiki/Stormwind_City
- https://ffxiv.consolegameswiki.com/wiki/Limsa_Lominsa_Lower_Decks
- https://forum.square-enix.com/ffxiv/threads/497102-Dear-god..-please...-more-aetheryte-in-Limsa-Lominsa
- https://www.engadget.com/2012/07/28/the-mog-log-the-zone-design-of-final-fantasy-xiv/ (generic, no Limsa content)
- https://wikiwand.com/EN/Rothenburg_ob_der_Tauber (no useful content)
