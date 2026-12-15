# Main island: research for the design (2026-12-15)

Collected by the prep session (Opus) so the Fable run starts informed. It is a start, not the end: the Fable run's
step 0 goes deeper (section 6). Sources at the bottom.

## 1. Numbers that set the size

| Fact | Value | What it means for a ~750 x 750 island |
|---|---|---|
| Walking / sprinting | 4.317 / 5.612 blocks per second | centre to rim (375) = 87 s walking, 67 s sprinting; across = 2 min 15 s sprinting |
| The Steppe Horse (the first mount, attribute speed 0.30) | about 13 blocks per second (vanilla horse: speed attribute x ~43) | across the island in about a minute; the horse comes early (Temper), so the far districts are minutes, not a trek |
| Client render distance | vanilla default 12 chunks (192 blocks); the server's `view-distance` caps it (the survey reads it from `server.properties`) | from the ground you never see the whole island; a hero landmark must read from ~200 blocks, a district's own landmark from ~100 |
| A district's walk | 30 to 60 s across feels like "a place"; > 90 s feels like a trek | districts of ~120 to 220 blocks across; the capital the largest |
| Hypixel SkyBlock's hub (the genre's reference) | a village core with the services, then **five skill spokes** (foraging, combat, mining, farming, fishing) and a few side areas (wilderness, ruins, carnival, wizard tower); the 2026 rework made the spokes clearer and grouped the services | exactly our strands: Miss Ledger's capital as the core, one spoke per strand ending at its pad or gate |

Today's map is ~985 x 981 with 14 districts, most of them empty of use (TODAY.md section 1). 750 x 750 is 58 % of the
area: room for every function with real breathing space, if the filler districts go and nothing is oversized.

## 2. How a hub reads: wayfinding

Kevin Lynch's five elements, as game designers use them for open worlds (Breath of the Wild is the usual worked
example):

- **Paths** lead somewhere: every road begins or ends at a node; dead ends are rare; winding is fine. Players do not
  name roads, they describe routes by what they pass, so the order of landmarks along a road matters more than its
  name.
- **Edges** separate districts: a river, a ravine, a ridge, a wall. The Borderlands wall is our strongest edge and
  already a game rule (monsters only inside).
- **Districts** need one identity each (culture or ecology: material, roof colour, flora, sound, light at night).
- **Nodes** (squares, crossings, camps, pads) sit at intervals along the paths; small nodes (a well, a shrine, a
  bench) between big ones.
- **Landmarks** go near nodes (BotW: Death Mountain by Goron City, Hebra Peak by Rito Village). One landmark per
  district that can be seen from the capital or from the road into it.

Game-specific additions from the study of how players navigate open worlds: **NPCs are wayfinding marks** (put
people where players will say "go to where X stands"), **vantage points** near the centre to see the layout, visual
cues (signs, coloured roofs, banners), the in-game compass, and **invitations to explore** at district edges.

Disney's "weenie" (a big visual magnet at the end of a street that pulls people along: the castle at the end of Main
Street) is the same idea at the scale of one street: every spoke road should end on something you see from its
start.

What this gives the masterplan:
- A capital in the middle with the services grouped (Ledger, market, bank, casino, dungeon gate, forge) and **five
  spoke roads** leaving it, each with its own landmark at the end and the strand's start NPC where it leaves town.
- One vantage point the newcomer meets early (the arrival film already flies over the town: plan the film's shots
  as part of the masterplan).
- The Borderlands behind a real edge (wall + terrain), entered only through Vex's gate.
- Fewer, stronger districts. Every district must have a job (a strand, a service, a boss, a crossing) or it goes.

## 3. Logical topography (why things are where they are)

Real settlement logic, which players read without being told:
- Water decides first. A **natural harbour** (a sheltered bay) is where the first town grows; the capital sits on
  the harbour or on a terrace above it, where a river reaches the bay.
- **Rivers** run from the high ground to the sea and never uphill; they join, never split (except deltas at the
  mouth); valleys get wider downstream; lakes sit in hollows behind a rim, with one outflow.
- **Farms** take the fertile lowland near water, mills sit on streams, villages at fords and bridges.
- **Mines** go into hills and ridges, with spoil heaps, a road down to the smith; the forge sits between mine and
  town.
- **Forests** cover slopes and land too steep or poor to farm; timber yards sit at a river or road to haul logs.
- **Wastes** sit where something went wrong (the Borderlands' lost patrol, the King's Road): burnt, poisoned or
  wind-blasted land, separated from the farmland by an edge.
- A **mountain** gives the island its silhouette and the watershed; it should stand to one side so its rivers run
  through the districts to the bay.
- For a **sky island**: the underside is an inverted mountain (strata, hanging roots and rock fingers, the deepest
  point under the highest ground), rivers fall off the rim as waterfalls into mist, the rim has a lip of rock, and
  the land tilts toward the bay. Morningbell's escarpment, the Mining Isle's pillar and Brightwater's terraces are
  the house style for this.

Minecraft terraforming rules from Mojang's own landscaping guide: no more than seven blocks in a straight line in
anything organic (hills, paths, gardens, trees; houses are exempt), wide paths that follow the terrain with walls to
accent them, eroded river banks (coarse dirt, path, foliage), and a second solid layer under every surface.

## 4. Scale: the reason the old map feels wrong

Robb's complaint is proportion: buildings "unnecessarily big", the map "unnecessarily large". What builders say:
- 1:1 (one block = one metre) reads cramped for detail but right for towns and cities; ~1.5:1 is the common
  compromise for player-scale buildings with detail. Streets of 3 to 5 blocks, main roads 5 to 7.
- In a hub, the player's body is the measure: doors 2 to 3 tall, storeys 4 to 5, a house 7 x 9 to 11 x 15, a civic
  building (hall, market, library, chapel) up to ~30, **one or two hero buildings** (the capital's hall or tower, the
  colosseum) may be bigger because they are the landmarks. Everything bigger needs a reason.
- The best of our own work sets the bar: the Mining Isle (~320 x 320, one strong vertical idea), Morningbell (library
  builds plus our own pieces in one material family), Brightwater Steps (terraces that read from far), the Exile
  rebuilt in place. Robb loved those; he called the bought maps too big and "nicht so professionell".

## 5. Public builds: where, and what the licence must allow

Robb (2026-12-15): Fable may look at and **use** public builds, not only generate. The Morningbell round is the
precedent (`AetherionTutorial/tools/isle/BUILDS.md`): professional builds from Planet Minecraft, each pasted from the
author's own download and fitted by one recipe in `library.py`; credits, the author's usage statement word for word
and a sha256 per file; the downloads live outside the repository; builds whose licence forbids commercial use were
refused (Daderius' and BlockClimb's bridges).

Rules for this run:
- Only builds whose page says they may be used on a server (public, ideally also commercial). No "personal use
  only", no NC licences, nothing that forbids modification when we need to fit it. Write the usage statement down.
- Credit every author in a `BUILDS.md` beside the generator (and later in-game, e.g. a credits plaque or the Atlas).
- **Never commit a downloaded build or the survey's region files** into this public repository: builds go to a
  private store (section 7 of HANDOFF.md), the generator reads them from a folder.
- Fit them to our proportion and palette: a build that is twice our scale is not used just because it is pretty.
- Sources: Planet Minecraft (per-project licences), BuiltByBit (paid, licence per resource; buying needs Robb),
  the bought map itself (see HANDOFF.md, decision D3).

## 6. What the Fable run researches itself (step 0)

The prep session could not open Planet Minecraft or play other servers. Fable's own first step, with no budget
limit, goes further:
1. **The current island, deeply**: from the survey (HANDOFF.md section 3): top-down and oblique renders of every
   district, a building list with footprints and heights, what is oversized, which buildings are good enough to keep
   (if D3 allows), where NPCs and systems actually stand, the real view distance, mmo-d's copy question.
2. **References**: Hypixel SkyBlock's hub (spokes, services, how the skill areas connect), Wynncraft's towns
   (Ragni, Detlas, Cinfras: themed towns on roads), the strongest server spawns and RPG hubs on Planet Minecraft and
   BuiltByBit (what makes the good ones good at our size), MMO capitals (Limsa Lominsa, Stormwind, Ul'dah: harbour
   cities, service grouping), Ghibli-like sky islands and real islands (Mont-Saint-Michel, Capri, Hallstatt, Amalfi
   coast: towns on steep coasts, harbours below, roads in switchbacks).
3. **Build shortlist**: per district, the public builds that fit (link, author, licence quote, size, why it fits),
   and what we build ourselves.
4. Write it all to `docs/mainisland/REFERENCES.md` with small pictures in `docs/mainisland/shots/` (own renders
   only, no copied screenshots of other people's work in the repository; links instead).

## Sources

- Hypixel SkyBlock hub areas: https://hypixelskyblock.minecraft.wiki/w/Locations/Hub_Island
- The 2026 hub rework (five skill spokes, grouped services): https://notenoughcoins.pages.dev/guides/new-hub-guide-2026
- Lynch's elements in open worlds (BotW): https://gamedeveloper.com/design/realism-and-legibility-in-open-world-level-design
- How players navigate open worlds (landmarks, edges, NPCs, vantage points): https://cs.wellesley.edu/~pmwh/mvmap/papers/open_world_elements/open_world_elements.html
- Movement speeds: https://minecraft.wiki/w/Person
- Mojang's landscaping tips: https://www.minecraft.net/de-de/article/tutorial--tips-for-landscaping-and-terraforming
- Scale in Minecraft builds (1:1 vs 1.5:1): https://www.planetminecraft.com/blog/lets-talk-about-11-scale-in-minecraft/
- What makes a server spawn work: https://www.planetminecraft.com/blog/spawns-can-make-all-the-difference/
- Morningbell's library builds and licences: `AetherionTutorial/tools/isle/BUILDS.md`
