"""Builds from schematic files: the professional builds on Morningbell (2026-11-30).

Robb's rule for the isle's look: its landmarks are builds by real build teams, used under the licence their authors
give (BUILDS.md lists each one with its source), not shapes generated here. The files are not in the repository (as
with the hub's builds); isle.py gets their folder with --builds and refuses to run without it.

  b = load(path)                     .schem (Sponge v1-v3), .litematic (all regions) or a vanilla structure .nbt
  b.size                             (sx, sy, sz) as drawn
  paste(w, b, x, y, z, rot=0, ...)   the build's min corner (after turning) at (x, y, z); returns the world box

States from other game versions are brought to 1.21.1 (RENAME, NEWER); block entities come along where 1.21.1 reads
them (signs, banners with their patterns, heads with their skin, pots, chests without contents). Entities (armor
stands, item frames, paintings) do not. Pasted blocks keep their states: World.finalize leaves them alone.
"""
import hashlib
import os

import numpy as np

import nbt
from build import turn_state
from world import base_name, props_of, canon

# renamed between versions -> the 1.21.1 name
RENAME = {
    "grass": "short_grass",                       # 1.20.3
    "iron_chain": "chain",                        # 1.21.9
    "cave_air": "air", "void_air": "air", "structure_void": "air", "jigsaw": "air", "structure_block": "air",
}
# blocks newer than 1.21.1 -> the nearest 1.21.1 block (by name prefix or exact name)
NEWER = [
    ("pale_oak_", "dark_oak_"), ("pale_moss_carpet", "moss_carpet"), ("pale_moss_block", "moss_block"),
    ("pale_hanging_moss", "air"), ("creaking_heart", "pale_oak_log"), ("resin_brick", "brick"),
    ("chiseled_resin_bricks", "chiseled_red_sandstone"), ("resin_block", "orange_terracotta"), ("resin_clump", "air"),
    ("open_eyeblossom", "orange_tulip"), ("closed_eyeblossom", "orange_tulip"), ("potted_open_eyeblossom",
                                                                               "potted_orange_tulip"),
    ("potted_closed_eyeblossom", "potted_orange_tulip"), ("leaf_litter", "air"), ("wildflowers", "pink_petals"),
    ("bush", "short_grass"), ("firefly_bush", "sweet_berry_bush"), ("short_dry_grass", "dead_bush"),
    ("tall_dry_grass", "dead_bush"), ("cactus_flower", "air"), ("test_block", "air"), ("test_instance_block", "air"),
    ("dried_ghast", "air"), ("copper_chain", "chain"), ("exposed_copper_chain", "chain"),
    ("weathered_copper_chain", "chain"), ("oxidized_copper_chain", "chain"), ("waxed_copper_chain", "chain"),
    ("copper_lantern", "lantern"), ("copper_torch", "torch"), ("copper_wall_torch", "wall_torch"),
    ("copper_bars", "iron_bars"), ("copper_golem_statue", "air"), ("shelf", "air"),
]
_NEWER_EXACT = dict(NEWER)
# block entities World.save does not create on its own (the rest it does, see world.BLOCK_ENTITY)
EXTRA_BE = {"dispenser": "dispenser", "dropper": "dropper", "daylight_detector": "daylight_detector",
            "comparator": "comparator", "beacon": "beacon", "conduit": "conduit", "crafter": "crafter"}


class Build:
    def __init__(self, name, ids, palette, entities, data_version):
        self.name = name
        self.ids = ids                      # int array [x, y, z] of palette indices
        self.palette = palette              # 1.21.1 state strings ("minecraft:air" for nothing)
        self.entities = entities            # (x, y, z) -> (block entity id, data compound Tag)
        self.data_version = data_version
        self.size = tuple(int(v) for v in ids.shape)
        self.unknown = []
        self.offset = (0, 0, 0)             # cells trimmed off the low sides so far (see trim)

    def solid_mask(self):
        air = np.array([base_name(s) == "air" for s in self.palette])
        return ~air[self.ids]

    def trim(self):
        """Cut empty layers off every side (schematics often carry a margin of air)."""
        m = self.solid_mask()
        xs, ys, zs = np.nonzero(m)
        if not xs.size:
            return self
        x0, x1, y0, y1, z0, z1 = xs.min(), xs.max(), ys.min(), ys.max(), zs.min(), zs.max()
        ox, oy, oz = self.offset
        self.offset = (ox + int(x0), oy + int(y0), oz + int(z0))      # where the old cell (0, 0, 0) went: -offset
        self.ids = self.ids[x0:x1 + 1, y0:y1 + 1, z0:z1 + 1]
        self.entities = {(x - x0, y - y0, z - z0): e for (x, y, z), e in self.entities.items()
                         if x0 <= x <= x1 and y0 <= y <= y1 and z0 <= z <= z1}
        self.size = tuple(int(v) for v in self.ids.shape)
        return self

    def count(self, pred):
        names = np.array([pred(base_name(s)) for s in self.palette])
        return int(names[self.ids].sum())

    # ------------------------------------------------------------------ fitting a build to its spot
    def index(self, state):
        """Palette index of a state (added when new)."""
        if state not in self.palette:
            self.palette.append(state)
        return self.palette.index(state)

    def mask(self, pred):
        """Boolean array [x, y, z]: cells whose block name passes pred (a set of names or a function)."""
        test = pred if callable(pred) else (lambda n: n in pred)
        hits = np.array([test(base_name(s)) for s in self.palette])
        return hits[self.ids]

    def fill(self, mask, state):
        self.ids[mask] = self.index(state)
        if state.endswith(":air") or state == "air":
            for p in [p for p in self.entities if mask[p]]:
                del self.entities[p]
        return self

    def put(self, x, y, z, state):
        self.ids[x, y, z] = self.index(state)
        self.entities.pop((x, y, z), None)

    def crop(self, x1, y1, z1, x2, y2, z2):
        """Keep only the box (inclusive, in the build's own cells)."""
        ox, oy, oz = self.offset
        self.offset = (ox + x1, oy + y1, oz + z1)
        self.ids = self.ids[x1:x2 + 1, y1:y2 + 1, z1:z2 + 1]
        self.entities = {(x - x1, y - y1, z - z1): e for (x, y, z), e in self.entities.items()
                         if x1 <= x <= x2 and y1 <= y <= y2 and z1 <= z <= z2}
        self.size = tuple(int(v) for v in self.ids.shape)
        return self

    def drop_x(self, a, b):
        """Take the slices x = a..b out and close the gap (a nave a few bays shorter, a bridge a pier shorter)."""
        n = b - a + 1
        self.ids = np.concatenate([self.ids[:a], self.ids[b + 1:]], axis=0)
        ents = {}
        for (x, y, z), e in self.entities.items():
            if x < a:
                ents[(x, y, z)] = e
            elif x > b:
                ents[(x - n, y, z)] = e
        self.entities = ents
        self.size = tuple(int(v) for v in self.ids.shape)
        return self

    def layer_names(self, y):
        """What the layer y is made of (for finding a build's ground floor)."""
        vals, counts = np.unique(self.ids[:, y, :], return_counts=True)
        return sorted(((int(c), base_name(self.palette[v])) for v, c in zip(vals, counts)), reverse=True)


# ----------------------------------------------------------------------------------------------- reading
def _state_from_compound(d):
    name = d["Name"]
    props = d.get("Properties", {})
    return canon(name, {k: str(v) for k, v in props.items()})


def fix_state(state, unknown=None):
    """A state from any version as a 1.21.1 state."""
    name = base_name(state)
    props = props_of(state)
    if name in RENAME:
        name = RENAME[name]
    if name in _NEWER_EXACT:
        if unknown is not None:
            unknown.append(name)
        name = _NEWER_EXACT[name]
        props = {k: v for k, v in props.items() if k in ("facing", "half", "type", "axis", "shape", "waterlogged",
                                                         "north", "south", "east", "west", "up", "open",
                                                         "hinge", "powered", "in_wall", "rotation")}
    else:
        for old, new in NEWER:
            if old.endswith("_") and name.startswith(old):
                if unknown is not None:
                    unknown.append(name)
                name = new + name[len(old):]
                break
    if name == "air":
        return "minecraft:air"
    if name == "chain":
        props.pop("copper", None)
    return canon(name, props)


def _load_schem(root):
    r = nbt.plain(root)
    if "Schematic" in r and isinstance(r["Schematic"], dict):
        r = r["Schematic"]
        root = root.v["Schematic"]
    W, H, L = r["Width"] & 0xFFFF, r["Height"] & 0xFFFF, r["Length"] & 0xFFFF
    dv = r.get("DataVersion", 0)
    if r.get("Version") == 3:
        blocks = r["Blocks"]
        pal, data = blocks["Palette"], blocks["Data"]
        raw_bes = root.v["Blocks"].v.get("BlockEntities")
    else:
        pal, data = r["Palette"], r["BlockData"]
        raw_bes = root.v.get("BlockEntities") or root.v.get("TileEntities")
    inv = ["minecraft:air"] * (max(pal.values()) + 1)
    for s, i in pal.items():
        inv[i] = s
    ids, val, shift = [], 0, 0
    for b in bytes(data):
        val |= (b & 0x7F) << shift
        if b & 0x80:
            shift += 7
        else:
            ids.append(val)
            val, shift = 0, 0
    arr = np.array(ids[:W * H * L], dtype=np.int32).reshape(H, L, W).transpose(2, 0, 1)   # x, y, z
    bes = {}
    for be in (raw_bes.v[1] if raw_bes else []):
        d = be.v
        pos = d["Pos"].v
        bid = (d.get("Id") or d.get("id")).v
        src = d["Data"].v if "Data" in d else d          # Sponge v3 keeps the game's own tag (with x/y/z) in Data
        data_tag = nbt.Compound({k: v for k, v in src.items() if k not in ("Pos", "Id", "id", "x", "y", "z")})
        bes[(pos[0], pos[1], pos[2])] = (bid, data_tag)
    return arr, inv, bes, dv


def _load_litematic(root):
    r = root.v
    dv = r["MinecraftDataVersion"].v if "MinecraftDataVersion" in r else 0
    regions = r["Regions"].v
    boxes = []
    for name, reg in regions.items():
        g = reg.v
        pos = nbt.plain(g["Position"])
        size = nbt.plain(g["Size"])
        x0 = pos["x"] + (size["x"] + 1 if size["x"] < 0 else 0)
        y0 = pos["y"] + (size["y"] + 1 if size["y"] < 0 else 0)
        z0 = pos["z"] + (size["z"] + 1 if size["z"] < 0 else 0)
        boxes.append((g, (x0, y0, z0), (abs(size["x"]), abs(size["y"]), abs(size["z"]))))
    mx = min(b[1][0] for b in boxes)
    my = min(b[1][1] for b in boxes)
    mz = min(b[1][2] for b in boxes)
    Mx = max(b[1][0] + b[2][0] for b in boxes)
    My = max(b[1][1] + b[2][1] for b in boxes)
    Mz = max(b[1][2] + b[2][2] for b in boxes)
    index = {"minecraft:air": 0}
    arr = np.zeros((Mx - mx, My - my, Mz - mz), dtype=np.int32)
    bes = {}
    for g, (x0, y0, z0), (sx, sy, sz) in boxes:
        pal = [_state_from_compound(nbt.plain(p)) for p in g["BlockStatePalette"].v[1]]
        bits = max(2, (len(pal) - 1).bit_length())
        longs = np.asarray(g["BlockStates"].v, dtype=np.int64).view(np.uint64)
        n = sx * sy * sz
        idx = np.arange(n, dtype=np.uint64) * np.uint64(bits)
        li = (idx >> np.uint64(6)).astype(np.int64)
        off = (idx & np.uint64(63))
        mask = np.uint64((1 << bits) - 1)
        lo = (longs[li] >> off)
        hi_li = np.minimum(li + 1, longs.size - 1)
        spill = (off + np.uint64(bits)) > np.uint64(64)
        hi = np.where(spill, longs[hi_li] << ((np.uint64(64) - off) % np.uint64(64)), np.uint64(0))
        vals = ((lo | hi) & mask).astype(np.int64)
        local = np.array([index.setdefault(s, len(index)) for s in pal], dtype=np.int32)
        part = local[vals].reshape(sy, sz, sx).transpose(2, 0, 1)      # index = (y * sz + z) * sx + x
        ox, oy, oz = x0 - mx, y0 - my, z0 - mz
        sub = arr[ox:ox + sx, oy:oy + sy, oz:oz + sz]
        keep = part != 0
        sub[keep] = part[keep]
        for te in (g["TileEntities"].v[1] if "TileEntities" in g else []):
            d = te.v
            p = (d["x"].v + ox, d["y"].v + oy, d["z"].v + oz)
            bid = d["id"].v if "id" in d else ""
            bes[p] = (bid, nbt.Compound({k: v for k, v in d.items() if k not in ("x", "y", "z", "id")}))
    palette = sorted(index, key=index.get)
    return arr, palette, bes, dv


def _load_structure(root):
    r = root.v
    size = [t for t in r["size"].v[1]]
    sx, sy, sz = (t.v for t in size)
    dv = r["DataVersion"].v if "DataVersion" in r else 0
    if "palette" in r:
        pal_tags = r["palette"].v[1]
    else:
        pal_tags = r["palettes"].v[1][0].v[1]
    pal = [_state_from_compound(nbt.plain(p)) for p in pal_tags]
    air = len(pal)
    pal.append("minecraft:air")
    arr = np.full((sx, sy, sz), air, dtype=np.int32)
    bes = {}
    for b in r["blocks"].v[1]:
        d = b.v
        x, y, z = (t.v for t in d["pos"].v[1])
        arr[x, y, z] = d["state"].v
        if "nbt" in d:
            n = d["nbt"].v
            bid = n["id"].v if "id" in n else ""
            bes[(x, y, z)] = (bid, nbt.Compound({k: v for k, v in n.items() if k not in ("x", "y", "z", "id")}))
    return arr, pal, bes, dv


def load(path, member=None):
    """A schematic (.schem, .litematic or structure .nbt); member: the file inside the zip at path, for packs that
    hold many builds."""
    if member is not None:
        import zipfile
        with zipfile.ZipFile(path) as z:
            _, root = nbt.read(z.read(member))
        path = member
    else:
        _, root = nbt.read(path)
    keys = set(root.v)
    if "Regions" in keys:
        arr, pal, bes, dv = _load_litematic(root)
    elif "blocks" in keys and "size" in keys:
        arr, pal, bes, dv = _load_structure(root)
    else:
        arr, pal, bes, dv = _load_schem(root)
    unknown = []
    fixed = [fix_state(s, unknown) for s in pal]
    b = Build(os.path.basename(path), arr, fixed, bes, dv)
    b.unknown = sorted(set(unknown))
    return b


def from_world(path, box):
    """The blocks of a box (x1, y1, z1, x2, y2, z2, inclusive) out of a world save (.zip or folder), for builds whose
    authors only offer a world download (see worldcut.py)."""
    import worldcut
    chunks, pal, bents, dv = worldcut.read_world(path)
    x1, y1, z1, x2, y2, z2 = box
    a, pal = worldcut.cut(chunks, pal, x1, y1, z1, x2, y2, z2)
    used = sorted(set(np.unique(a).tolist()))
    remap = np.zeros(max(used) + 1, dtype=np.int32)
    for i, v in enumerate(used):
        remap[v] = i
    unknown = []
    palette = [fix_state(pal[v], unknown) for v in used]
    ents = {}
    for (bx, by, bz), tag in bents.items():
        if x1 <= bx <= x2 and y1 <= by <= y2 and z1 <= bz <= z2:
            d = tag.v
            bid = d["id"].v if "id" in d else ""
            ents[(bx - x1, by - y1, bz - z1)] = (bid, nbt.Compound(
                {k: v for k, v in d.items() if k not in ("x", "y", "z", "id", "keepPacked")}))
    b = Build(os.path.basename(path), remap[a], palette, ents, dv)
    b.unknown = sorted(set(unknown))
    return b


def sha256(path):
    return hashlib.sha256(open(path, "rb").read()).hexdigest()


# ------------------------------------------------------------------------------------------ the builds folder
FOLDER = None          # set by isle.py --builds: the folder holding the downloads that BUILDS.md lists


def file(rel, sha=None):
    """Full path of a download in the builds folder; stops the run with a clear message when it is missing (and
    warns when it is not the file BUILDS.md was written for)."""
    if not FOLDER:
        raise SystemExit("isle.py needs --builds <folder>: the downloaded builds (see tools/isle/BUILDS.md)")
    p = os.path.join(FOLDER, rel)
    if not os.path.isfile(p):
        raise SystemExit("build file missing: %s (see tools/isle/BUILDS.md for where it comes from)" % p)
    if sha and sha256(p) != sha:
        print("WARNING: %s is not the file BUILDS.md names (sha256 differs); the isle may look different" % rel)
    return p


# ----------------------------------------------------------------------------------------- block entities
def _profile_from_owner(owner):
    """A pre-1.20.5 SkullOwner compound as a 1.21.1 profile compound."""
    o = owner.v if isinstance(owner.v, dict) else {}
    d = {}
    if "Name" in o:
        d["name"] = nbt.String(o["Name"].v)
    if "Id" in o and o["Id"].t == 11:
        d["id"] = nbt.IntArray(o["Id"].v)
    props = []
    tex = o.get("Properties")
    if tex is not None:
        for t in tex.v.get("textures", nbt.List(10, [])).v[1]:
            p = {"name": nbt.String("textures"), "value": nbt.String(t.v["Value"].v)}
            if "Signature" in t.v:
                p["signature"] = nbt.String(t.v["Signature"].v)
            props.append(nbt.Compound(p))
    if props:
        d["properties"] = nbt.List(10, props)
    return nbt.Compound(d)


BANNER_COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
                 "purple", "blue", "brown", "green", "red", "black"]
BANNER_CODES = {"b": "base", "bl": "square_bottom_left", "br": "square_bottom_right", "tl": "square_top_left",
                "tr": "square_top_right", "bs": "stripe_bottom", "ts": "stripe_top", "ls": "stripe_left",
                "rs": "stripe_right", "cs": "stripe_center", "ms": "stripe_middle", "drs": "stripe_downright",
                "dls": "stripe_downleft", "ss": "small_stripes", "cr": "cross", "sc": "straight_cross",
                "bt": "triangle_bottom", "tt": "triangle_top", "bts": "triangles_bottom", "tts": "triangles_top",
                "ld": "diagonal_left", "rd": "diagonal_up_right", "lud": "diagonal_up_left", "rud": "diagonal_right",
                "mc": "circle", "mr": "rhombus", "vh": "half_vertical", "hh": "half_horizontal",
                "vhr": "half_vertical_right", "hhb": "half_horizontal_bottom", "bo": "border", "cbo": "curly_border",
                "gra": "gradient", "gru": "gradient_up", "bri": "bricks", "glb": "globe", "cre": "creeper",
                "sku": "skull", "flo": "flower", "moj": "mojang", "pig": "piglin", "flw": "flow", "gus": "guster"}


def convert_be(bid, data, data_version):
    """Block entity data from the schematic as 1.21.1 reads it (a dict of name -> Tag), or None to drop it."""
    bid = bid.replace("minecraft:", "") if bid else ""
    d = dict(data.v) if data is not None and data.t == 10 else {}
    for k in ("Items", "LootTable", "LootTableSeed", "Lock", "lock", "RecordItem", "Book", "item", "Bees",
              "SpawnData", "SpawnPotentials", "components"):
        d.pop(k, None)
    if bid == "skull":
        if "SkullOwner" in d:
            d["profile"] = _profile_from_owner(d.pop("SkullOwner"))
        elif "profile" in d and d["profile"].t == 8:
            d["profile"] = nbt.Compound({"name": d["profile"]})
        return d
    if bid == "banner":
        if "Patterns" in d:
            out = []
            for p in d.pop("Patterns").v[1]:
                pv = p.v
                code = pv.get("Pattern").v if "Pattern" in pv else "b"
                col = pv.get("Color").v if "Color" in pv else 0
                out.append(nbt.Compound({"pattern": nbt.String("minecraft:" + BANNER_CODES.get(code, "base")),
                                         "color": nbt.String(BANNER_COLORS[col % 16])}))
            d["patterns"] = nbt.List(10, out)
        return d
    if bid in ("sign", "hanging_sign"):
        if "Text1" in d:
            lines = [_sign_line(d.pop("Text%d" % i, nbt.String('""'))) for i in (1, 2, 3, 4)]
            color = d.pop("Color", nbt.String("black"))
            glow = d.pop("GlowingText", nbt.Byte(0))
            side = nbt.Compound({"messages": nbt.List(8, lines), "color": color, "has_glowing_text": glow})
            d["front_text"] = side
            d["back_text"] = nbt.Compound({"messages": nbt.List(8, [nbt.String('""')] * 4),
                                            "color": nbt.String("black"), "has_glowing_text": nbt.Byte(0)})
        # 2026-12-02: every line must be a text component the 1.21.1 server can read ("Failed to parse" in mmo-t's
        # log on every join since the library builds came in): old plain strings and empty lines are wrapped
        for side in ("front_text", "back_text"):
            if side in d and "messages" in d[side].v:
                msgs = d[side].v["messages"]
                d[side].v["messages"] = nbt.List(8, [_sign_line(m) for m in msgs.v[1]])
        return d
    if bid in ("decorated_pot", "bed", "bell", "campfire", "chest", "trapped_chest", "barrel", "lectern",
               "beehive", "chiseled_bookshelf", "dispenser", "dropper", "furnace", "smoker", "blast_furnace",
               "brewing_stand", "enchanting_table", "ender_chest", "hopper", "jukebox", "conduit", "beacon",
               "daylight_detector", "comparator", "crafter"):
        for k in ("Items", "item", "Bees"):
            d.pop(k, None)
        return d
    return None


# ----------------------------------------------------------------------------------------------- pasting
def turned_size(b, rot):
    sx, sy, sz = b.size
    return (sz, sy, sx) if rot % 2 else (sx, sy, sz)


def _local_to_world(b, rot, x, z):
    """Where the build's cell (x, z) lands, relative to the min corner after turning (rot clockwise from above)."""
    sx, _, sz = b.size
    r = rot % 4
    if r == 0:
        return x, z
    if r == 1:
        return sz - 1 - z, x
    if r == 2:
        return sx - 1 - x, sz - 1 - z
    return z, sx - 1 - x


def paste(w, b, x, y, z, rot=0, air=True, keep=None, frozen=True):
    """Put build b into the world with its min corner (after turning by rot quarter turns clockwise) at (x, y, z).
    air: the build's air clears what was there (inside its box); keep: names never overwritten (e.g. the lesson
    blocks of a site); frozen: World.finalize leaves the build's states as they are. Returns (x1, y1, z1, x2, y2, z2)."""
    import water
    r = rot % 4
    sx, sy, sz = b.size
    states = [turn_state(s, r) for s in b.palette]
    ids = np.array([w.id(s) for s in states], dtype=np.uint16)
    is_air = np.array([base_name(s) == "air" for s in states])
    # where the build reaches into still water (a rock in the sea): what holds water takes it, what water would wash
    # away stays water (otherwise the sea would start to run the day a block next to it changes)
    washed = np.array([base_name(s) in water.WASHED for s in states])
    wet_ids = np.array([w._logged(w.id(s.replace("waterlogged=false", "waterlogged=true") if "waterlogged=false" in s
                                         else s)) for s in states], dtype=np.uint16)
    keep_ids = set()
    if keep:
        keep_ids = {i for i, s in enumerate(w.palette) if base_name(s) in keep}
    # turn the array: rot 1 = clockwise from above (x -> -z ... as Canvas.at does)
    a = b.ids
    for _ in range(r):
        a = np.flip(np.transpose(a, (2, 1, 0)), axis=0)                  # (x, y, z) -> (sz-1-z, y, x)
    tx, ty, tz = a.shape
    for lx in range(tx):
        for lz in range(tz):
            col = a[lx, :, lz]
            wx, wz = x + lx, z + lz
            for ly in range(ty):
                v = col[ly]
                wy = y + ly
                if not w.inside(wx, wy, wz):
                    continue
                if is_air[v] and not air:
                    continue
                here = w.blocks[wy - w.y0, wz - w.z0, wx - w.x0]
                if keep_ids and here in keep_ids:
                    continue
                if here in w._wet_ids:
                    if is_air[v] or washed[v]:
                        continue
                    w.blocks[wy - w.y0, wz - w.z0, wx - w.x0] = wet_ids[v]
                else:
                    w.blocks[wy - w.y0, wz - w.z0, wx - w.x0] = ids[v]
                if frozen and not is_air[v]:
                    w.freeze(wx, wy, wz)
    for (bx, by, bz), (bid, data) in b.entities.items():
        ox, oz = _local_to_world(b, r, bx, bz)
        d = convert_be(bid, data, b.data_version)
        if d is not None:
            w.block_entity(x + ox, y + by, z + oz, d)
    return (x, y, z, x + tx - 1, y + ty - 1, z + tz - 1)


OPEN = ("air", "water", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "short_grass", "tall_grass", "fern")


def ground_under(w, box, fill="stone", top=None, skip=OPEN):
    """Close the gap under a pasted build: every column of its footprint whose lowest block floats gets `fill` (and
    `top` as its highest block) down to the ground. Columns where the build has nothing in its lowest layer (air,
    or the sea it stands in) are left alone."""
    x1, y1, z1, x2, y2, z2 = box
    n = 0
    for xx in range(x1, x2 + 1):
        for zz in range(z1, z2 + 1):
            if base_name(w.get(xx, y1, zz)) in skip:
                continue
            yy = y1 - 1
            while yy > w.y0 and w.name(xx, yy, zz) in OPEN:
                w.set(xx, yy, zz, fill)
                n += 1
                yy -= 1
    return n


def _sign_line(tag):
    """One sign line as a JSON text component: kept when it already parses as one, else wrapped as plain text."""
    import json
    raw = tag.v if hasattr(tag, "v") else str(tag)
    if not isinstance(raw, str):
        raw = str(raw)
    text = raw.strip()
    if text:
        try:
            json.loads(text)
            return nbt.String(text)
        except ValueError:
            pass
    return nbt.String(json.dumps({"text": raw}) if text else '""')
