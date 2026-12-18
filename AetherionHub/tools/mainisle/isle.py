"""The main island of mmo-r: builds the whole world box (or a window of it) and dumps it for the preview.

  python isle.py <out dir> [--window x1 z1 x2 z2] [--only a,b] [--ground] [--bare]

out/dump holds the raw blocks for views.py; --export (see export.py) writes region files instead.
"""
import json
import os
import sys
import time

import land  # noqa: F401  (sets the toolkit path)
import fill
import plan as P


def build(window=None, only=None, ground_only=False, bare=False, log=print):
    t = time.time()
    g = land.shape()
    land.lay_roads(g)
    if not ground_only:
        import districts
        districts.plan(g, only)
    land.grade_paths(g, log)                    # the foot paths on the ground the districts left
    land.finish(g)
    log("fields %.1fs" % (time.time() - t))
    w = fill.ground(g, window)
    log("ground %.1fs, palette %d, falls %d" % (time.time() - t, len(w.palette), len(g.falls)))
    if not ground_only:
        districts.build(w, g, only)
        import streetlife
        streetlife.villages(w, log)
        log("districts %.1fs" % (time.time() - t))
    if not bare:
        import flora
        lib = flora.Library()
        flora.prepare(w)
        flora.guard(w)
        flora.zones(g)
        flora.floor(w, g)
        flora.rocks(w, g, lib, log)
        flora.trees(w, g, lib, log)
        flora.browse(w, g, log)
        flora.shore(w, g, log)
        flora.cover(w, g, log)
        log("landscape %.1fs" % (time.time() - t))
    if not ground_only:
        import dress
        import ways
        ways.lamps(w, g, log)                       # a lamp post every 24 to 32 blocks along the long roads
        dress.hold_water(w, log)
        dress.settle_loose(w, log)
        dress.clear_shutters(w, g, log)
        dress.settle_lamps(w, log)
        dress.settle_marks(w)
        dress.sweep(w, log)
        import roster
        roster.plan(w, g, log)                      # every building a use, an owner; each NPC's own place inside
        import interiors
        interiors.furnish(w, g, log)                # every room a player walks into, by what the house is for
        roster.finish(w, g, log)                    # the stages moved to the places the rooms gave them
        ways.signposts(w, g, log)                   # Lullvane's lettered signposts to the skill areas
        import hidden
        hidden.place(w, g, log)                     # the hidden chests: their cells reserved (round islewalk)
        import props
        props.dress(w, g, log)
        log("props %.1fs" % (time.time() - t))
        import fauna
        fauna.place(w, g, log)                      # a few animals where they belong (round islewalk)
    return w, g


if __name__ == "__main__":
    args = sys.argv[1:]
    out = args[0] if args and not args[0].startswith("--") else os.path.join(os.path.dirname(os.path.abspath(__file__)), "out")
    window = None
    if "--window" in args:
        i = args.index("--window")
        window = tuple(int(v) for v in args[i + 1:i + 5])
    only = args[args.index("--only") + 1].split(",") if "--only" in args else None
    w, g = build(window, only, "--ground" in args, "--bare" in args)
    w.finalize()
    w.dump(os.path.join(out, "dump"))
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as fh:
        json.dump({"grid": [P.X0, P.Z0, P.SX, P.SZ, P.Y0, P.SY], "window": list(g.window), "marks": w.marks,
                   "falls": g.falls, "lamps": getattr(w, "lamps", []), "notes": getattr(w, "notes", []),
                   "buildings": [{k: v for k, v in b.items() if k != "building"} for b in getattr(w, "buildings", [])]},
                  fh, indent=1)
    if hasattr(w, "prop_report"):
        import decor
        # decor.json is what the server reads (AetherionCore's WorldDecor); props.json says what each one is
        with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as fh:
            json.dump(decor.listing(w), fh, indent=0)
        with open(os.path.join(out, "props.json"), "w", encoding="utf-8") as fh:
            json.dump({"props": w.props, "report": w.prop_report}, fh)
        import islandfile
        # island.json: the notice boards, the casino's machines, the herds and the hidden chests for the plugins
        islandfile.write(w, out)
    import numpy as np
    import flora
    # biome: one id for every four by four columns of the world box (export.py writes it into the sections)
    np.savez_compressed(os.path.join(out, "fields.npz"), H=g.H, h2=g.h2, use=g.use, water=g.water, land=g.land,
                        capital_sd=g.capital_sd, trees=flora.tree_wood(w), biome=w.biome,
                        biome_names=np.array(w.biome_names))
    print("dumped", w.blocks.shape, "palette", len(w.palette), "props", len(w.props))
