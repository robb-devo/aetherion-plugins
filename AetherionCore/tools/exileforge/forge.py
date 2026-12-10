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
import isles
import lamps
import terra

PASSES = ["terra", "isles", "lamps", "court", "greens"]


def _save(w, out, name, extra):
    ck = os.path.join(out, "ck")
    os.makedirs(ck, exist_ok=True)
    np.save(os.path.join(ck, name + ".npy"), w.blocks)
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
    return d["extra"]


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


RUN = {"terra": do_terra, "isles": do_isles, "lamps": do_lamps, "court": do_court, "greens": do_greens}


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
    if first > 0:
        extra = _load(w, out, PASSES[first - 1])
        log("picked up after %s" % PASSES[first - 1])
    for name in PASSES[first:last + 1]:
        RUN[name](w, extra, log)
        _save(w, out, name, extra)
        log("pass %s done" % name)
    w.thaw_changed()
    w.finalize()
    log("finalized; %d cells changed" % int(w.changed().sum()))
    w.dump(os.path.join(out, "dump"))
    preview(w, extra, os.path.join(out, "preview"))
    with open(os.path.join(out, "sites.json"), "w", encoding="utf-8") as fh:
        json.dump(extra, fh)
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
