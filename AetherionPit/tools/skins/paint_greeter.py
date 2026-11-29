#!/usr/bin/env python3
"""
Wendell's face (2026-11-29): the hub's self-appointed greeter on the bench at the spawn.

An original skin painted from a spec with the repo's NPC skin painter (docs/npc/skins/paint_skins.py), plus two
things that painter has no layer for: the paper crown he made himself and the medal he gave himself. The PNG goes
into the plugin jar (src/main/resources/skins/greeter.png); the plugin has it signed once through FancyNpcs and
keeps the signature (HubGreeter).

    python paint_greeter.py [--preview out.png]
"""
import importlib.util
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
OUT = os.path.join(REPO, "AetherionPit", "src", "main", "resources", "skins", "greeter.png")

spec = importlib.util.spec_from_file_location("paint_skins", os.path.join(REPO, "docs", "npc", "skins", "paint_skins.py"))
ps = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ps)

# An old gentleman in a coat that was grand forty years ago, a sash of office nobody gave him, a monocle, a
# magnificent white moustache, and pink slippers (he is sitting, nobody sees his feet, he thinks).
WENDELL = dict(skin="warm", eyes="blue", hair="ecebe4", hair_style="short", beard="moustache", beard_color="f4f3ee",
               rosy=True, wrinkles=True, mouth="grin", face_acc="monocle", glasses_color="d8b040", lens="c8ecff",
               torso=dict(shirt="f2eee2", over="coat", over_color="6e2440", lapel=True, buttons="e8c040",
                          coat_cuff="e8c040", collar="ffffff", sash="5a8ac8"),
               legs=dict(pants="34343e", boots="e890b0", boot_h=2))

GOLD = "f2cc48"
GOLD_DARK = "c89a28"
PAPER = "f6e7a0"


def crown(p):
    """a paper crown: a gold-ish band round the head with five points on the front and sides"""
    band = ps.hexc(PAPER)
    edge = ps.hexc(GOLD_DARK)
    for face in ("front", "back", "left", "right"):
        for x in range(8):
            p.put("head", face, x, 1, band, overlay=True)
            p.put("head", face, x, 2, edge if x % 2 else band, overlay=True)
            if x % 3 == 1:
                p.put("head", face, x, 0, ps.hexc(GOLD), overlay=True)


def medal(p):
    """the medal he gave himself, on the sash over the heart"""
    p.put("body", "front", 2, 4, ps.hexc(GOLD), overlay=True)
    p.put("body", "front", 2, 5, ps.hexc(GOLD_DARK), overlay=True)
    p.put("body", "front", 1, 3, ps.hexc("c83a3a"), overlay=True)
    p.put("body", "front", 3, 3, ps.hexc("3a5ac8"), overlay=True)


def main():
    img = ps.paint_npc("greeter", WENDELL)
    p = ps.Painter("greeter", slim=False)
    p.im = img
    crown(p)
    medal(p)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    p.im.save(OUT)
    print("wrote", OUT)
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        p.im.resize((512, 512), 0).save(out)
        print("preview", out)


if __name__ == "__main__":
    main()
