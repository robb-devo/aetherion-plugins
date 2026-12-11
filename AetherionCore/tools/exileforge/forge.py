"""Rebuild what is seen of the Exile, from the surveyed world.

  python forge.py <survey world folder> <out dir> [--from <pass>] [--to <pass>] [--export]

Runs the passes in order (PASSES). After each pass the volume is kept in <out dir>/ck, so a later run can start
`--from` any pass without doing the ones before it again. Writes <out dir>/dump (for the preview renderer),
<out dir>/sites.json (what the plugins need to know about the new island) and, with --export, <out dir>/stage.
"""
import json
import os
import pickle
import sys
import time

import numpy as np

import check
import core
import court
import greens
import ironring
import kit
import isles
import lamps
import palace
import quay
import ringway
import terra

import dress  # noqa: E402
import decor  # noqa: E402  (the isle toolkit's, on the path since core was imported)

PASSES = ["terra", "isles", "lamps", "court", "greens", "palace", "ironring", "quay", "dress", "ringway"]
ROUND1 = "greens"           # the first round ended here and went live
LIVE = ["greens", "dress"]  # every round that went live ended at one of these: a patch holds what differs from the last


def _save(w, out, name, extra):
    ck = os.path.join(out, "ck")
    os.makedirs(ck, exist_ok=True)
    np.save(os.path.join(ck, name + ".npy"), w.blocks)
    extra["round2"] = dict(fix=getattr(w, "fix", []), fix_drop=getattr(w, "fix_drop", []), props=w.props,
                           ropes=getattr(w, "ropes", []), seats=getattr(w, "seats", []))
    with open(os.path.join(ck, name + ".pkl"), "wb") as fh:
        pickle.dump(dict(palette=w.palette, bents=w.bents, extra=extra), fh)


def _load(w, out, name):
    ck = os.path.join(out, "ck")
    w.blocks[:] = np.load(os.path.join(ck, name + ".npy"))
    with open(os.path.join(ck, name + ".pkl"), "rb") as fh:
        d = pickle.load(fh)
    for i, p in enumerate(d["palette"]):
        if i >= len(w.palette):
            w.palette.append(p)
        elif w.palette[i] != p:
            raise ValueError("the checkpoint was made from another survey")
        w.index[p] = i
        w.raw_index[p] = i
    w.bents = d["bents"]
    w._names = None
    r2 = d["extra"].get("round2", {})
    w.fix, w.fix_drop = list(r2.get("fix", [])), list(r2.get("fix_drop", []))
    w.props, w.ropes, w.seats = list(r2.get("props", [])), list(r2.get("ropes", [])), list(r2.get("seats", []))
    return d["extra"]


def _load_extra(out, name):
    with open(os.path.join(out, "ck", name + ".pkl"), "rb") as fh:
        return pickle.load(fh)["extra"]


def _live(w):
    """The volume is what the first round made: with its connections worked out it is the live world."""
    w.thaw_changed()
    w.finalize()
    w.base = w.blocks.copy()


def do_terra(w, extra, log):
    s = terra.survey(w)
    terra.root(w, s, log)
    terra.cliffs(w, s, log)


def do_greens(w, extra, log):
    feet = greens.fell(w, log)
    g = greens.Ground(w)
    greens.lawns(w, g, log)
    greens.plant_trees(w, g, feet, log)
    g = greens.Ground(w)
    greens.hedge_ring(w, g, -124, 44, 44, 8, log)
    greens.planting(w, g, log)
    greens.ivy(w, g, log)
    greens.rim(w, g, log)


def do_lamps(w, extra, log):
    extra["posts"] = lamps.posts(w, log)


def do_court(w, extra, log):
    extra["posts"] = [p for p in extra["posts"] if not p[-1] == "court"]
    extra["court_posts"] = court.build(w, log)


def do_isles(w, extra, log):
    isles.ship(w, log)
    isles.islets(w, log)
    isles.debris(w, log)
    isles.falls(w, log)
    terra.hangings(w, log)


def do_palace(w, extra, log):
    palace.build(w, log)


def do_ironring(w, extra, log):
    ironring.build(w, log)


def do_quay(w, extra, log):
    quay.build(w, log)


def do_dress(w, extra, log):
    dress.build(w, log)


def do_ringway(w, extra, log):
    ringway.build(w, log)


RUN = {"terra": do_terra, "isles": do_isles, "lamps": do_lamps, "court": do_court, "greens": do_greens,
       "palace": do_palace, "ironring": do_ironring, "quay": do_quay, "dress": do_dress,
       "ringway": do_ringway}


def preview(w, extra, folder):
    """The volume for the preview renderer, with a stand-in where a prop will stand (the renderer draws blocks
    only): a slim post with a lantern for every lamp post."""
    keep = w.blocks.copy()
    for x, y, z, _key, _yaw, size in extra.get("posts", []) + extra.get("court_posts", []):
        tall = int(round(size * lamps.PROP_HEIGHT - 0.45))
        px, pz = int(np.floor(x)), int(np.floor(z))
        for k in range(tall - 1):
            w.set(px, int(y) + k, pz, "warped_fence")
        w.set(px, int(y) + tall - 1, pz, "lantern[hanging=false,waterlogged=false]")
    for f in getattr(w, "fix", []):
        x, y, z, key = f[0], f[1], f[2], f[3]
        if key.startswith("lamps/post"):
            tall = max(3, int(round(f[5] * lamps.PROP_HEIGHT - 0.45)))
            for k in range(tall - 1):
                w.set(int(np.floor(x)), int(y) + k, int(np.floor(z)), "warped_fence")
            w.set(int(np.floor(x)), int(y) + tall - 1, int(np.floor(z)), "lantern[hanging=false,waterlogged=false]")
        elif key.startswith("lamps/hang"):
            w.set(int(np.floor(x)), int(y) - 1, int(np.floor(z)), "lantern[hanging=true,waterlogged=false]")
        elif key.startswith("lamps/stand"):
            w.set(int(np.floor(x)), int(y), int(np.floor(z)), "lantern[hanging=false,waterlogged=false]")
        elif key.startswith("lamps/sconce"):
            a = np.radians(f[4])
            w.set(int(np.floor(x - np.sin(a) * 0.5)), int(np.floor(y)), int(np.floor(z + np.cos(a) * 0.5)),
                  "lantern[hanging=true,waterlogged=false]")
    stand_in = {8309: "barrel[facing=up,open=false]", 8310: "barrel[facing=up,open=false]", 8311: "cobblestone_wall",
                8460: "cobblestone_wall", 8312: "flowering_azalea", 8304: "spruce_slab[type=bottom,waterlogged=false]",
                8438: "brown_mushroom_block", 8308: "iron_bars", 8474: "stripped_spruce_log[axis=x]"}
    for p in w.props:
        s_in = stand_in.get(p["cmd"])
        if s_in and w.is_air(int(np.floor(p["x"])), int(p["y"]), int(np.floor(p["z"]))):
            w.set(int(np.floor(p["x"])), int(p["y"]), int(np.floor(p["z"])), s_in)
    w.dump(folder)
    w.blocks[:] = keep


def run(src, out, start=None, stop=None, export=False):
    t0 = time.time()

    def log(msg):
        print("[%5.1fs] %s" % (time.time() - t0, msg), flush=True)
    w = core.Exile.read(src)
    log("read: %d chunks, %d block entities" % (len(w.roots), len(w.old_bents)))
    first = PASSES.index(start) if start else 0
    last = PASSES.index(stop) if stop else len(PASSES) - 1
    extra = {}
    # the last round that went live before the first pass of this run: its state is the live world
    live = [n for n in LIVE if PASSES.index(n) < first]
    if live:
        base = live[-1]
        _load(w, out, base)
        _live(w)
        if first - 1 > PASSES.index(base):
            extra = _load(w, out, PASSES[first - 1])
        else:
            extra = _load_extra(out, base)
        log("picked up after %s (live: %s)" % (PASSES[first - 1], base))
    elif first > 0:
        extra = _load(w, out, PASSES[first - 1])
        log("picked up after %s" % PASSES[first - 1])
    for name in PASSES[first:last + 1]:
        RUN[name](w, extra, log)
        _save(w, out, name, extra)
        log("pass %s done" % name)
        if name in LIVE and name != PASSES[last]:
            _live(w)
    w.thaw_changed()
    w.finalize()
    log("finalized; %d cells changed since the survey%s" % (int(w.changed().sum()), "" if w.base is None else
        ", %d since the last round that went live" % int((w.blocks != w.base).sum())))
    # a lamp post of the first round that stood where the second round built is gone with what stood there
    for key in ("posts", "court_posts"):
        extra[key] = [p for p in extra.get(key, []) if not kit.dropped(w, p[0], p[1], p[2])]
    w.dump(os.path.join(out, "dump"))
    preview(w, extra, os.path.join(out, "preview"))
    extra["round2"] = dict(fix=getattr(w, "fix", []), fix_drop=getattr(w, "fix_drop", []))
    with open(os.path.join(out, "sites.json"), "w", encoding="utf-8") as fh:
        json.dump(extra, fh)
    with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as fh:
        json.dump(decor.listing(w), fh, separators=(",", ":"))
    faults = check.run(w, extra, log)
    if faults and export:
        raise SystemExit("the check found %d faults: nothing is exported" % faults)
    if export:
        m = w.export(os.path.join(out, "stage"))
        log("stage: %d cells in %d sections of %d chunks (%d of them new), %d block entities, regions %s" % (
            m["cells_changed"], m["sections"], m["chunks"], len(m["chunks_new"]), m["block_entities"], m["regions"]))
    return w


if __name__ == "__main__":
    args = sys.argv[1:]

    def opt(flag):
        if flag in args:
            i = args.index(flag)
            v = args[i + 1]
            del args[i:i + 2]
            return v
        return None
    start, stop = opt("--from"), opt("--to")
    export = "--export" in args
    if export:
        args.remove("--export")
    run(args[0], args[1], start, stop, export)
