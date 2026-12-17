"""Who lives and works where on the main island (round islelife, 2026-12-17; PLAN.md sections 2 and 3).

Robb, 2026-12-17, after his walk: "VIEL zu random", "der Auktionator steht random in der Straße", "Temper mit einem
anderen NPC in einem Haus", "jedes Haus eine lebende Nutzung", "nicht mehrere NPCs in einem Haus", "Miss Ledger steht
vor ihrem großen eingerichteten Haus, warum nicht drinnen, evt nice an dem Tisch?".

So every building gets a use and, if it is private (a home, a shop, a workshop), exactly one owner who alone sleeps
there; public houses (hall, exchange, bank, casino, library, inn, tavern, fish hall, the lodging house) have their
staff and their guests. Every quest NPC and service desk works INSIDE its own building: behind its counter or desk
(interiors.POSTS; check.py desk_room: the counter one cell before it, the listener's room beyond) or, where nothing
stands before it, with the talk field's whole room (check.py stage_room): the casino's host, the smith with his real
anvil block at his elbow. Two passes:

  plan(w, g, log)     after dress, before interiors.furnish: the uses, the re-roled homes (bazaar, betting office,
                      pawnshop, the harbour's lodging house), the owners and staff, the residents of every home, and
                      each NPC's wish for its place (rec["want"]; interiors finds the place and keeps its talk room)
  finish(w, g, log)   after interiors.furnish, before props.dress: each stage note moved to the place found (with
                      "desk": true where a counter stands before it, "building": the record's id), the smith's anvil
                      block (mark forge_anvil) moved in beside him, the street furniture of the old stages gone

What it decided stays in the building records (isle.json "buildings": use, public, owner, staff, residents, spots)
for life.py, check.py's roster rules and the docs (docs/mainisland/life2/ROSTER.md). Where a building is not in the
build (a window) or has no place with the talk room, the NPC keeps the stage its district gave it (logged).
"""
import math

import interiors as IN
import people

# ------------------------------------------------------------------------------------------- inside, at work
# quest NPCs and service desks: (the building's role, a point near it), the post they work at (interiors.POSTS)
INSIDE = {
    # Lullvane
    "ledger": (("hall", (-3, -164)), "desk"),                  # the registrar at her desk in the hall
    "isle_clerk": (("office", (61, -195)), "desk"),            # the isle office
    "auction_house": (("exchange", (21, -179)), "counter"),    # the auctioneer in the exchange
    "liquidator": (("bank", (43, -179)), "counter"),           # the crystal liquidator in the bank
    "bazaar": (("bazaar", (62, -167)), "counter"),             # a home by the bank, now the bazaar
    "quartermaster": (("storehouse", (8, -129)), "counter"),   # the Stash
    "vince": (("casino", (37, -127)), "open"),                 # the host, nothing between him and his guests
    "bookie": (("betting", (60, -128)), "desk"),               # a home by the casino, now the betting office
    "fence": (("pawnshop", (-56, -128)), "counter"),           # a home in the back street by the west wall
    "larder": (("inn", (18, -231)), "bar"),                    # the innkeeper behind her bar
    "trader": (("shop:chandler", (-17, -222)), "counter"),     # the chandler's shop is the trader's
    "gear_trader": (("shop:armourer", (53, -93)), "counter"),  # the armourer's is the gear trader's
    "booster_tutor": (("forge", (36, -93)), "anvil"),          # Temper at his anvil, inside his forge
    # Anker Harbour
    "harbourmaster": (("office", (23, -286)), "desk"),
    "merchant": (("warehouse", (-8, -286)), "counter"),
    "fishmonger": (("fish_hall", (-36, -288)), "counter"),
    # the villages and the rest
    "timber_clerk": (("office", (209, -197)), "desk"),
    "foreman": (("office", (13, 88)), "desk"),                 # the shift house
    "ore_ledger": (("workshop:assay", (45, 89)), "counter"),   # the assay office
    "quarry_broker": (("office", (17, 105)), "counter"),       # the weigh house
    "lark": (("home", (-201, 82)), "open"),
    "pet_scout": (("cottage", (-178, 82)), "open"),
    "farmer": (("barn", (-187, 128)), "open"),
    "rivet": (("shipwright", (114, -287)), "open"),
    "surveyor": (("office", (28, 255)), "desk"),
    "lighthouse_keeper": (("cottage", (120, -481)), "open"),
}
# a quest NPC that sleeps where a player can wake it (PLAN.md rule 4: Temper sleeps in his forge)
BEDS = {"booster_tutor": ("forge", (36, -93))}
# the furniture of the old stages in the street (capital.CAST) that goes with its NPC
STREET_DESKS = {"writingdesk", "crystaldesk", "registrydesk", "tallydesk", "oddsboard", "fencecrates"}

# homes that become what the town lacked: (role, near, the new role, its sign)
REROLE = [
    ("home", (62, -167), "bazaar", "bazaar"),
    ("home", (60, -128), "betting", "betting"),
    ("home", (-56, -128), "pawnshop", "pawn"),
    ("inn", (69, -270), "lodging", None),
]

# ------------------------------------------------------------------------------------------- the uses
PRIVATE = {"home", "cottage", "shop", "workshop", "forge", "bazaar", "betting", "pawnshop", "mill", "barn", "lodge",
           "warehouse", "chandlery", "net_loft", "shipwright", "hut"}
USE_OF_MAKER = {"ramparts.tower": "tower", "ramparts.gatehouse": "gatehouse", "civic.tower": "bell tower",
                "harbour.crane": "crane", "waste.toll_house": "toll house", "wilds.glade": "hut",
                "farm.stable": "stable", "timber.store": "storehouse", "timber.sawmill": "sawpit",
                "mine.weigh_house": "office", "mine.sorting_shed": "workshop:sorting",
                "mine.cart_shed": "storehouse", "mine.winch_house": "workshop:winch", "wilds.toll": "toll hut",
                "wilds.mead": "cottage", "shore.lighthouse": "cottage"}

# fixed homes: who lives in the house its district built for it
HOMES_FIXED = {
    "farmer": ("home", (-186, 107)), "lark": ("home", (-201, 82)), "chicken_keeper": ("cottage", (-174, 70)),
    "pet_scout": ("cottage", (-178, 82)), "farmhand": ("cottage", (-209, 155)),
    "lumberjack": ("lodge", (230, -203)), "beekeeper": ("cottage", (253, -143)),
    "hermit": ("cottage", (-297, -311)), "lighthouse_keeper": ("cottage", (120, -481)),
    "tollkeeper": ("customs", (-204, -228)), "larder": ("inn", (18, -231)),
    "surveyor": ("office", (28, 255)), "timber_clerk": ("office", (209, -197)), "foreman": ("office", (13, 88)),
    "ore_ledger": ("workshop:assay", (45, 89)), "quarry_broker": ("office", (17, 105)),
    "harbourmaster": ("office", (23, -286)), "merchant": ("warehouse", (-8, -286)),
    "booster_tutor": ("forge", (36, -93)), "bookie": ("betting", (60, -128)), "fence": ("pawnshop", (-56, -128)),
    "bazaar": ("bazaar", (62, -167)), "trader": ("shop:chandler", (-17, -222)),
    "gear_trader": ("shop:armourer", (53, -93)),
}
# who looks for a home of its own, in this order (the nearest free one within reach of its post); whoever finds
# none lodges in the harbour's lodging house or the capital's inn
SEEKERS = [
    # Gullrest: Tackle and the fisherfolk, one cottage each
    "fisher", "gull_netmender", "gull_gutter", "gull_angler", "gull_caulker", "gull_rower_a", "gull_rower_b",
    # the harbour market's keepers in the north quarter
    "stall_crumb", "stall_brine",
    # Lullvane: the painter's studio, the philosopher, the road mender, the watch, the lamps, the journeyman, the
    # water carrier, the porter and the market's stall keepers
    "painter", "bench_cynic", "dust", "lamplighter_town", "journeyman",
    "court_water", "market_porter", "stall_cloth", "stall_honey", "stall_flowers", "stall_produce", "stall_gear",
    # quest NPCs who work in the harbour or the town and sleep at home (round islelife, the night audit): the
    # harbour steward, the fishmonger and the fry cook by the fish hall, Rook by the casino, the shipwright (his shed
    # has no room for a bed: the harbour's lodging house)
    "egon", "fishmonger", "fry_gossip", "rook", "rivet",
]
# the public houses whose staff sleep in a bed of their own in them (the taverns' and the inn's keep their bar at
# night; the lodging house, the guardhouses and the lodge have bunks)
OWN_BED = {"office", "customs", "library", "fish_hall", "toll house"}
# the watch sleeps in the guardhouse by its gate (the bunks along its wall), not in a home of the town
GUARDS = {"watch_north": (32, -246), "gate_guard": (32, -246), "watch_south": (20, -71)}
LEVEL = 6                                       # a home more than this above or below the post is up or down a wall
                                                # (the harbour under the town): not a neighbour's
# the harbour's hands sleep in the lodging house (bunks along its walls; the landlady keeps it)
LODGERS = ["crane_hand", "dockhand", "dock_scaler", "quay_porter", "street_sweeper", "shanty_busker", "apprentice",
           "stall_tack", "town_crier", "lamp_lighter"]
# where the ambient workers life.py derives (no stage note) work
DERIVED = {"court_water": (32, -153), "market_porter": (40, -228), "quay_porter": (96, -296),
           "gull_angler": (-98, -372)}
GUESTS = ["lost_tourist"]                       # the inn's guest
CITIZENS = [k for k in people.CAST if k.startswith("citizen_")]
SEEK_REACH = 95.0


def near(rec, pt):
    b = rec["box"]
    return math.hypot((b[0] + b[3]) / 2.0 - pt[0], (b[2] + b[5]) / 2.0 - pt[1])


def find(recs, role, pt, reach=14.0):
    """The record of the building with this role (its use) nearest the point, or None."""
    best = None
    for r in recs:
        if r.get("use") != role and IN.role_of(r) != role:
            continue
        d = near(r, pt)
        if d <= reach and (best is None or d < best[0]):
            best = (d, r)
    return best[1] if best else None


def use_of(rec):
    role = IN.role_of(rec)
    if role:
        return role
    for m in rec.get("made_by", ()):
        if m in USE_OF_MAKER:
            return USE_OF_MAKER[m]
    return None


def kind(use):
    return (use or "").partition(":")[0]


def door_of(rec):
    """The first door (cells, face) of a record, or None."""
    for d in rec.get("doors", []):
        if d.get("cells"):
            return d
    return None


# ------------------------------------------------------------------------------------------- the first pass
def plan(w, g, log=print):
    recs = list(getattr(w, "buildings", None) or [])
    for r in recs:
        r["use"] = use_of(r)
        r["public"] = kind(r["use"]) not in PRIVATE
        r["owner"], r["staff"], r["residents"], r["guests"] = None, [], [], []
        r.pop("want", None)
    notes = getattr(w, "notes", [])
    # the homes that become the bazaar, the betting office, the pawnshop; the harbour's inn a lodging house
    rerole = []
    for (role, pt, new, sign) in REROLE:
        r = find(recs, role, pt)
        if r is None:
            continue
        r["rerole"] = r["use"] = new
        r["role"] = new
        if r.get("building") is not None:
            r["building"].role = new
        r["public"] = kind(new) not in PRIVATE
        d = door_of(r)
        if sign and d is not None:                              # the trade's sign over its door (streetlife's way)
            x, y, z = d["cells"][0]
            notes.append(dict(key="sign", x=x, y=y + 3, z=z, face=d["face"], text=sign, optional=True))
        rerole.append("#%d %s" % (r["id"], new))
    # each NPC's own place at work, inside
    wants = 0
    for npc, ((role, pt), post) in INSIDE.items():
        r = find(recs, role, pt)
        if r is None:
            continue
        r.setdefault("want", []).append({"npc": npc, "post": post})
        (r["staff"] if r["public"] else r.setdefault("_work", [])).append(npc)
        wants += 1
    for npc, (role, pt) in BEDS.items():
        r = find(recs, role, pt)
        if r is not None:
            r.setdefault("want", []).append({"npc": npc, "post": "bed"})
    # the new people's work places
    for pid, c in people.CAST.items():
        (sel, piece) = c["work"]
        role, pt = sel
        if pt is None or role in ("gate", "square", "arena", "shore", "home"):
            continue
        r = find(recs, role, pt)
        if r is None:
            continue
        (r["staff"] if r["public"] else r.setdefault("_work", [])).append(pid)
    # owners: who lives where it works (a shop's keeper, a craftsman, the smith ...)
    lives = {}
    for npc, (role, pt) in HOMES_FIXED.items():
        r = find(recs, role, pt)
        if r is not None and not (r["owner"] and r["owner"] != npc):
            settle(r, npc, lives)
    for pid, c in people.CAST.items():
        if c["home"] == "work":
            role, pt = c["work"][0]
            r = find(recs, role, pt)
            if r is not None and not r["public"] and r["owner"] is None:
                settle(r, pid, lives)
            elif r is not None and r["public"]:
                lives[pid] = r["id"]                            # the staff of a public house sleep there
                r["residents"].append(pid)
    # the work places whose worker is not their owner yet (a workshop's craftsman who lives elsewhere: he owns it
    # and sleeps at home, so a home of his own is not taken from him by the place he works at)
    for r in recs:
        for npc in r.pop("_work", []):
            if r["owner"] is None:
                if npc in lives or npc in SEEKERS:
                    r["owner"] = npc
                else:
                    settle(r, npc, lives)
            elif r["owner"] != npc:
                r["staff"].append(npc)
    # the watch in its guardhouses
    for npc, pt in GUARDS.items():
        if npc in lives:
            continue
        best = None
        for r in recs:
            if kind(r["use"]) != "guardhouse":
                continue
            dd = near(r, pt)
            if dd <= 60 and (best is None or dd < best[0]):
                best = (dd, r)
        if best is not None:
            best[1]["staff"].append(npc)
            settle(best[1], npc, lives)
    # homes for the rest, one each
    posts = stage_points(notes)
    levels = {n["name"]: n["y"] for n in notes if n.get("key") == "stage" and n.get("name")}
    posts.update({k: v for k, v in DERIVED.items() if k not in posts})
    for pid, c in people.CAST.items():
        if pid not in posts and c["work"][0][1] is not None:
            posts[pid] = c["work"][0][1]
    for npc in SEEKERS:
        if npc in lives:
            continue
        pt = posts.get(npc) or stall_point(notes, npc)
        if pt is None:
            continue
        best = None
        for r in recs:
            if kind(r["use"]) not in ("home", "cottage") or r["owner"] is not None:
                continue
            lvl = levels.get(npc, stall_level(notes, npc))
            if lvl is not None and abs(r["box"][1] + 1 - lvl) > LEVEL:
                continue
            dd = near(r, pt)
            if dd <= SEEK_REACH and (best is None or dd < best[0]):
                best = (dd, r)
        if best is not None:
            settle(best[1], npc, lives)
    lodging = next((r for r in recs if r.get("use") == "lodging"), None)
    inn = find(recs, "inn", (18, -231), 30)
    for npc in LODGERS + [s for s in SEEKERS if s not in lives and (posts.get(s) or stall_point(notes, s))]:
        if npc in lives:
            continue
        pt = posts.get(npc) or stall_point(notes, npc)
        house = lodging if (pt and pt[1] < -255 and lodging is not None) else inn
        if house is None:
            continue
        house["guests"].append(npc)
        lives[npc] = house["id"]
    for npc in GUESTS:
        if inn is not None and npc not in lives:
            inn["guests"].append(npc)
            lives[npc] = inn["id"]
    # the homes nobody took: a citizen each (Robb: "normalos gern")
    free = [r for r in recs if kind(r["use"]) in ("home", "cottage") and r["owner"] is None
            and r.get("district") == "Lullvane"]
    free.sort(key=lambda r: (r["box"][2], r["box"][0]))
    citizens = list(CITIZENS)
    for r in free:
        if not citizens:
            break
        settle(r, citizens.pop(0), lives)
    # the Shabby Mine's crew in the miners' row, one house each (AetherionMining MineCrew walks them)
    crew = sorted(n.get("name") for n in notes if n.get("key") == "crew" and n.get("name"))
    row = sorted((r for r in recs if "mine.row" in r.get("made_by", ())), key=lambda r: (r["box"][2], r["box"][0]))
    for r, name in zip(row, crew):
        if r["owner"] is None:
            settle(r, "crew:" + name, lives)
    # everyone who sleeps in a private building has a bed of its own there, placed before the rest of its
    # furniture (round islelife, the night audit: the shops' and offices' keepers stood at their counters all night,
    # a small cottage's hearth left no room for its bed)
    beds = 0
    for r in recs:
        if r["public"]:                                         # an office's, a library's keeper sleeps in its back
            sleepers = list(r["residents"]) if kind(r["use"]) in OWN_BED else []
        else:
            sleepers = [r["owner"]] if r["owner"] and r["owner"] in r["residents"] else []
        for npc in sleepers:
            if any(wt["npc"] == npc and wt["post"] == "bed" for wt in r.get("want", [])):
                continue
            r.setdefault("want", []).append({"npc": npc, "post": "bed"})
            beds += 1
    w.roster = {"lives": lives, "citizens": [c for c in CITIZENS if c in lives]}
    empty = [r for r in recs if kind(r["use"]) in ("home", "cottage") and r["owner"] is None]
    log("roster: %d buildings with a use (%d without), %d owners, %d public with staff; re-roled %s; %d inside "
        "posts asked, %d beds; %d people housed (%d citizens); empty homes: %s" % (
            sum(1 for r in recs if r["use"]), sum(1 for r in recs if not r["use"]),
            sum(1 for r in recs if r["owner"]), sum(1 for r in recs if r["public"] and r["staff"]),
            ", ".join(rerole) or "none", wants, beds, len(lives), len(w.roster["citizens"]),
            ", ".join("#%d" % r["id"] for r in empty) or "none"))
    return recs


def settle(r, npc, lives):
    """npc owns and lives in r (a private building has one owner, nobody else sleeps there)."""
    if r["public"]:
        r["residents"].append(npc)
    else:
        r["owner"] = npc
        r["residents"] = [npc]
    lives[npc] = r["id"]


def stage_points(notes):
    return {n["name"]: (n["x"], n["z"]) for n in notes if n.get("key") == "stage" and n.get("name")}


def stall_level(notes, npc):
    """The feet's height at an ambient stall keeper's stall, or None."""
    if not npc.startswith("stall_"):
        return None
    for n in notes:
        if n.get("key") == "stall" and npc[6:] in str(n.get("kind") or ""):
            return n["y"]
    return None


def stall_point(notes, npc):
    """Where an ambient stall keeper works (life.py makes them from the stalls: stall_<trade>)."""
    if not npc.startswith("stall_"):
        return None
    trade = npc[6:]
    for n in notes:
        if n.get("key") == "stall" and trade in str(n.get("kind") or ""):
            return (n["x"], n["z"])
    return None


# ------------------------------------------------------------------------------------------- the second pass
def finish(w, g, log=print):
    """After interiors: each stage note to the place its building found (see the module's doc)."""
    recs = list(getattr(w, "buildings", None) or [])
    notes = getattr(w, "notes", [])
    stages = {n["name"]: n for n in notes if n.get("key") == "stage" and n.get("name")}
    moved, kept, drop = [], [], []
    for r in recs:
        for npc, spot in (r.get("spots") or {}).items():
            if spot is None:
                why = next((x[2:] for x in (r.get("interior") or {}).get("no_post", []) if x[0] == npc), [])
                kept.append("%s (#%d: no place with the talk room: %s)" % (
                    npc, r["id"], ", ".join("%s %d" % tuple(t) for t in why) or "no room"))
                continue
            if spot.get("front") == "bed":
                continue
            st = stages.get(npc)
            if st is None:
                kept.append("%s (no stage in this build)" % npc)
                continue
            old = (st["x"], st["y"], st["z"])
            x, y, z = spot["at"]
            st["x"], st["y"], st["z"], st["facing"] = x, y, z, spot["facing"]
            st["building"] = r["id"]
            st["inside"] = True
            st["desk"] = spot["front"] == "desk"
            if spot.get("seat"):
                st["seat"] = spot["seat"]
            moved.append("%s #%d" % (npc, r["id"]))
            for n in notes:                                     # its desk in the street goes with it
                if n.get("key") in STREET_DESKS and abs(n["x"] - old[0]) <= 6 and abs(n["z"] - old[2]) <= 6 \
                        and abs(n["y"] - old[1]) <= 2:
                    drop.append(n)
            if npc in ("trader", "gear_trader"):                # its market stall gets a keeper of its own
                for n in notes:
                    if n.get("key") == "stall" and n.get("npc") == npc:
                        n["npc"] = None
            if spot.get("anvil"):
                anvil(w, spot["anvil"], log)
    for n in drop:
        if n in notes:
            notes.remove(n)
    w.roster_moves = {"moved": moved, "kept": kept}
    log("roster: %d stages moved inside (%s); kept where they were: %s; %d street desks gone" % (
        len(moved), ", ".join(moved), "; ".join(kept) or "none", len(drop)))


def anvil(w, at, log):
    """The smith's anvil: the block the old forge had on its apron goes, the mark follows the one inside."""
    old = w.marks.get("forge_anvil")
    if old is not None:
        ox, oy, oz = (int(v) for v in old[:3])
        if w.inside(ox, oy, oz) and w.name(ox, oy, oz).endswith("anvil") and [ox, oy, oz] != list(at):
            w.set(ox, oy, oz, "air")
    w.marks["forge_anvil"] = list(at)
