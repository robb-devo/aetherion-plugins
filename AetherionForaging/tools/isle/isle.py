"""Builds the Foraging Isle: ground, water, road, forests, sites, props. Writes a dump for the previews and checks.

  python isle.py <out dir> [--window x1 z1 x2 z2] [--only a,b] [--bare]

  --window   only this box (for a quick look; the plan still covers the whole isle)
  --only     only these sites (names of sites.SITES); default all
  --bare     ground, water and the built ways (no sites, trees, props)
  --ground   ground and water only

Writes <out>/dump (blocks.u16 + meta.json), <out>/isle.json (window, marks, falls, lamps, notes, trees),
<out>/fields.npz (the 2-D fields), <out>/decor.json and <out>/props.json (once props exist).
Needs the tree and rock packs (MAINISLE_TREES, MAINISLE_ROCKS; see the main island's BUILDS.md) for the forests.
"""
import json
import os
import sys
import time

import numpy as np

import land  # noqa: F401  (sets the import path)
import fill
import plan as P


def main(argv):
    args = [a for a in argv if not a.startswith("--")]
    out = os.path.abspath(args[0])
    window = None
    only = None
    if "--window" in argv:
        i = argv.index("--window")
        window = tuple(int(v) for v in argv[i + 1:i + 5])
        args = [a for a in args if a not in argv[i + 1:i + 5]]
    if "--only" in argv:
        only = argv[argv.index("--only") + 1].split(",")
    ground_only = "--ground" in argv
    bare = "--bare" in argv or ground_only
    os.makedirs(out, exist_ok=True)
    t0 = time.time()
    log = lambda s: print("[%6.1fs] %s" % (time.time() - t0, s), flush=True)

    g = land.shape()
    log("shape: %d land cells" % int(g.land.sum()))
    sites_mod = None
    if not bare:
        import sites as sites_mod
        sites_mod.plan(g, only, log)
    land.lay_roads(g)
    log("roads graded (%d cells settled)" % g.roads_settled)
    import ways
    if not ground_only:
        ways.level(g)
    if sites_mod:
        sites_mod.level(g, only, log)
    land.finish(g)
    if not ground_only:
        land.seal(g, log)
    w = fill.ground(g, window)
    log("ground: %d falls, %d path steps" % (len(g.falls), g.path_steps))
    if not ground_only:
        ways.build(w, g, log)
    if not bare:
        sites_mod.build(w, g, only, log)
        if "--sites" not in argv:
            try:
                import forests
            except ImportError:
                forests = None
                log("no forests yet (forests.py)")
            if forests:
                forests.grow(w, g, log)
                sites_mod.dress(w, g, only, log)
                forests.drifts(w, g, log)          # last: it keeps clear of every prop, note and lamp
    w.dump(os.path.join(out, "dump"))
    if hasattr(w, "prop_report"):
        import decor
        # decor.json is what the server reads (AetherionCore's WorldDecor); props.json says what each one is
        with open(os.path.join(out, "decor.json"), "w", encoding="utf-8") as fh:
            json.dump(decor.listing(w), fh, indent=0)
        with open(os.path.join(out, "props.json"), "w", encoding="utf-8") as fh:
            json.dump({"props": w.props, "report": w.prop_report}, fh)
    meta = dict(window=list(g.window), marks=w.marks, falls=g.falls,
                lamps=getattr(w, "lamps", []), notes=getattr(w, "notes", []),
                trees=getattr(g, "trees", []), rim_falls_open=getattr(g, "rim_falls_open", []),
                gorge_deck=getattr(g, "gorge_deck", None), gate_y=getattr(g, "gate_y", {}),
                ramps=getattr(g, "ramps", {}), ropes=getattr(w, "ropes", []))
    with open(os.path.join(out, "isle.json"), "w", encoding="utf-8") as fh:
        json.dump(meta, fh, default=lambda o: o.tolist() if hasattr(o, "tolist") else str(o))
    import flora
    np.savez_compressed(os.path.join(out, "fields.npz"), H=g.H, h2=g.h2, use=g.use, water=g.water, land=g.land,
                        part=g.part, forest=g.forest, R=g.R.astype(np.float32), PHI=g.PHI.astype(np.float32),
                        U=g.U, biome=w.biome, biome_names=np.array(w.biome_names), trees=flora.tree_wood(w))
    log("written to %s" % out)
    return w, g


if __name__ == "__main__":
    main(sys.argv[1:])
