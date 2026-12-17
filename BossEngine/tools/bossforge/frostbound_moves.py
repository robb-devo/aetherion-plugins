"""The Frostbound's own clips, solved against his rig (2026-12-16; posekit.py does the solving).

He swings a glaive seven blocks long. Each key below says where his right fist goes, which way the haft runs and
where the edge faces; the kit finds the angles, puts his left fist on the haft where both hands hold it, and this
file prints the Java for BodyMoves.frostbound(). Change a key here, run it, paste the block over the old one.

    python frostbound_moves.py                 the Java block
    python frostbound_moves.py track           the blade through every blend
    python frostbound_moves.py sheet <png>     every key from three sides

The blows these keys carry (FrostboundScript): the Glaive Sweep is a forehand from his right to his left at chest
height (the blade a block above the ice); the Leap ends with the blade in the ice six blocks before him; the
impale drives it down beside him; at the end he kneels on it. BodyMovesTest.theFrostboundsGlaiveIsWhereHisBlowsAre
holds those in place.
"""
import sys


import dungeon_f2
from posekit import Kit, dir_from, java_key

KIT = Kit(dungeon_f2.frostbound(), hand_r=("fore_r", (-0.3, -22, 0)), hand_l=("fore_l", (0.3, -22, 0)),
          weapon="glaive", tip=(0, 96, 4), butt=(0, -30, 0))
ORDER = ["chest", "head", "arm_r", "fore_r", "glaive", "arm_l", "fore_l", "leg_l", "shin_l", "leg_r", "shin_r"]
k = KIT.key

LEGS_WIDE = {"leg_l": (16, 0, 10), "shin_l": (-28, 0, 0), "leg_r": (16, 0, -10), "shin_r": (-28, 0, 0)}
KNEEL = {"leg_l": (80, 0, 4), "shin_l": (-80, 0, 0), "leg_r": (4, 0, -4), "shin_r": (-86, 0, 0)}


def solve():
    K = {}
    # sweep: cocked back over his right, the blade low; through the front; swept out to his left
    K["cock"] = k("cock", dict(LEGS_WIDE, chest=(-4, -42, 4), head=(0, 34, 0)), (-36, 50, -12), (-15, 0, -30, 60),
                  dir_from(-125, -15), dir_from(-35, 0), (0, 0, 0), -16, (50, -40, -10, 40))
    K["front"] = k("front", dict(LEGS_WIDE, chest=(-12, 6, 0), head=(4, -6, 0)), (-6, 44, 30), (40, 10, 0, 30),
                   dir_from(0, -15), dir_from(90, 0), K["cock"]["glaive"], -16, (40, -20, -10, 40))
    K["through"] = k("through", dict(LEGS_WIDE, chest=(-6, 55, -4), head=(0, -38, 0)), (24, 48, 16), (60, 40, 10, 30),
                     dir_from(125, -15), dir_from(-145, 0), K["front"]["glaive"], -16, (20, 20, 10, 40))
    # raise (Icicle Rain): the glaive straight up in his right, then down before him
    K["up"] = k("up", {"chest": (12, 0, 0), "head": (24, 0, 0), "arm_l": (150, -10, 28), "fore_l": (14, 0, 0),
                       "leg_l": (4, 0, 6), "leg_r": (-4, 0, -6)},
                (-24, 110, 8), (165, 0, -10, 10), dir_from(0, 86), dir_from(90, 0), (0, 0, 0))
    K["down"] = k("down", {"chest": (-16, 0, 0), "head": (-10, 0, 0), "arm_l": (40, 0, 30), "fore_l": (30, 0, 0),
                           "leg_l": (10, 0, 6), "shin_l": (-14, 0, 0), "leg_r": (-8, 0, -6), "shin_r": (-6, 0, 0)},
                  (-18, 66, 30), (70, 0, -10, 20), dir_from(0, -38), dir_from(90, 0), K["up"]["glaive"])
    # breath: the glaive upright like a standard, he draws in and blows
    K["inhale"] = k("inhale", {"chest": (16, 0, 0), "head": (18, 0, 0), "arm_l": (14, 0, 50), "fore_l": (30, 0, 0),
                               "leg_l": (2, 0, 6), "leg_r": (-2, 0, -6)},
                    (-46, 46, 8), (10, 0, -34, 20), dir_from(0, 88), dir_from(0, -2), (0, 0, 0))
    K["blow"] = k("blow", {"chest": (-18, 0, 0), "head": (-4, 0, 0), "arm_l": (-26, 0, 30), "fore_l": (26, 0, 0),
                           "leg_l": (22, 0, 8), "shin_l": (-24, 0, 0), "leg_r": (-12, 0, -8), "shin_r": (-6, 0, 0)},
                  (-38, 31, 20), (10, 0, -20, 10), dir_from(0, 88), dir_from(0, -2), K["inhale"]["glaive"])
    # stomp: the right knee high, then the foot down
    K["lifted"] = k("lifted", {"chest": (10, 0, 6), "head": (-6, 0, 0), "arm_l": (24, 0, 48), "fore_l": (24, 0, 0),
                               "leg_r": (96, 0, -6), "shin_r": (-84, 0, 0), "leg_l": (-4, 0, 4), "shin_l": (-6, 0, 0)},
                    (-42, 44, 8), (10, 0, -26, 20), dir_from(0, 86), dir_from(0, -4), (0, 0, 0))
    K["stamped"] = k("stamped", {"chest": (-18, 0, 0), "head": (-14, 0, 0), "arm_l": (-6, 0, 36), "fore_l": (20, 0, 0),
                                 "leg_r": (-6, 0, -8), "shin_r": (-10, 0, 0), "leg_l": (30, 0, 8), "shin_l": (-44, 0, 0)},
                     (-40, 32, 18), (10, 0, -24, 20), dir_from(0, 82), dir_from(0, -8), K["lifted"]["glaive"])
    # leap: a deep crouch, the glaive cocked back over his right shoulder; up and over in both hands; down through
    # the landing with the blade into the ice before him
    K["crouch"] = k("crouch", {"chest": (-24, 0, 0), "head": (16, 0, 0), "arm_l": (-36, 0, 24), "fore_l": (20, 0, 0),
                               "leg_l": (44, 0, 8), "shin_l": (-80, 0, 0), "leg_r": (40, 0, -8), "shin_r": (-76, 0, 0)},
                    (-34, 52, 4), (-10, 0, -24, 50), dir_from(178, 52), (0, 1, 0), (0, 0, 0))
    K["rise"] = k("rise", {"chest": (14, 0, 0), "head": (-6, 0, 0), "leg_l": (34, 0, 6), "shin_l": (-60, 0, 0),
                           "leg_r": (10, 0, -6), "shin_r": (-34, 0, 0)},
                  (-10, 112, -2), (170, 0, -10, 20), dir_from(180, 36), (0, 1, 0), K["crouch"]["glaive"], -16,
                  (160, -20, -10, 30))
    K["chop"] = k("chop", {"chest": (-30, 0, 0), "head": (14, 0, 0), "leg_l": (46, 0, 8), "shin_l": (-84, 0, 0),
                           "leg_r": (30, 0, -8), "shin_r": (-70, 0, 0)},
                  (-6, 60, 34), (70, 0, 0, 30), dir_from(0, -36), (0, -1, 0), K["rise"]["glaive"], -16, (60, -20, -20, 30))
    # burst (the thaw): the glaive flung up and out to his right, the left arm wide
    K["burst"] = k("burst", {"chest": (18, 0, 0), "head": (26, 0, 0), "arm_l": (60, 0, 78), "fore_l": (12, 0, 0),
                             "leg_l": (6, 0, 10), "leg_r": (-6, 0, -10)},
                   (-56, 92, 16), (60, 0, -78, 12), dir_from(-55, 58), (0, 0, 1), (0, 0, 0))
    # impale: heaved overhead point down, then driven into the ice as he drops to a knee
    K["heave"] = k("heave", {"chest": (10, 0, 0), "head": (10, 0, 0), "leg_l": (10, 0, 10), "leg_r": (-6, 0, -10)},
                   (-8, 108, 26), (150, 0, 0, 30), dir_from(0, -72), (0, 0, 1), (0, 0, 0), 16, (150, -20, -10, 30))
    K["driven"] = k("driven", dict(KNEEL, chest=(-26, 0, 0), head=(-16, 0, 0)),
                    (-4, 64, 30), (90, 0, 0, 20), dir_from(0, -80), (0, 0, 1), K["heave"]["glaive"], 16, (80, -20, -10, 30))
    # the end: on one knee, the glaive planted upright, his head down
    K["knelt"] = k("knelt", dict(KNEEL, chest=(-10, 0, 0), head=(-34, 0, 0), arm_l=(34, 0, 14), fore_l=(34, 0, 0)),
                   (-26, 40, 22), (40, 0, -10, 20), dir_from(0, 88), dir_from(0, -2), (0, 0, 0))
    return K


CLIPS = [("sweep", ["cock", "front", "through"]), ("raise", ["up", "down"]), ("breath", ["inhale", "blow"]),
         ("stomp", ["lifted", "stamped"]), ("glaiveleap", ["crouch", "rise", "chop"]), ("burst", ["burst"]),
         ("impale", ["heave", "driven"]), ("glaivekneel", ["knelt"])]


def java(K):
    out = []
    w = out.append

    def key(clip, t, name, lift=None, lean=None, var=None):
        w(java_key(clip, t, K[name], ORDER, lift, lean, var))

    w('        Clip sweep = new Clip("sweep", true);')
    w("        sweep.key(0f);")
    key("sweep", 0.42, "cock", -0.08, None, "cocked")
    w("        sweep.key(0.58f).like(cocked);")
    key("sweep", 0.7, "front", -0.08, -3)
    key("sweep", 0.82, "through", -0.08, None, "swept")
    w('        sweep.key(1f).like(swept).b("head", 4, -30, 0);')
    w("        put(HUMANOID, sweep);")
    w("")
    w('        Clip raise = new Clip("raise", true);')
    w("        raise.key(0f);")
    key("raise", 0.35, "up", 0.01, 2, "raised")
    w('        raise.key(0.74f).like(raised).b("chest", 14, 3, 0).b("head", 28, 6, 0);')
    key("raise", 1.0, "down", -0.03, -4)
    w("        put(HUMANOID, raise);")
    w("")
    w('        Clip breath = new Clip("breath", false);')
    w("        breath.key(0f);")
    key("breath", 0.36, "inhale", 0.03, 3, "drawn")
    w('        breath.key(0.44f).like(drawn).b("chest", 18, 0, 0);')
    key("breath", 0.52, "blow", -0.05, -4, "blowing")
    w('        breath.key(0.66f).like(blowing).b("chest", -18, 8, 0).b("head", -4, 10, 0);')
    w('        breath.key(0.8f).like(blowing).b("chest", -18, -8, 0).b("head", -4, -10, 0);')
    w("        breath.key(0.92f).like(blowing);")
    w("        breath.key(1f);")
    w("        put(HUMANOID, breath);")
    w("")
    w('        Clip stomp = new Clip("stomp", false);')
    w("        stomp.key(0f);")
    key("stomp", 0.42, "lifted", 0.03, 2, "lifted")
    w('        stomp.key(0.58f).like(lifted).b("leg_r", 100, 0, -6).b("chest", 12, 0, 6);')
    key("stomp", 0.65, "stamped", -0.08, -4, "stamped")
    w("        stomp.key(0.82f).like(stamped);")
    w("        stomp.key(1f);")
    w("        put(HUMANOID, stomp);")
    w("")
    w('        Clip glaiveleap = new Clip("glaiveleap", true);')
    w("        glaiveleap.key(0f);")
    key("glaiveleap", 0.3, "crouch", -0.32, -2, "crouched")
    w("        glaiveleap.key(0.38f).like(crouched);")
    key("glaiveleap", 0.5, "rise", 0.0, 4, "risen")
    w('        glaiveleap.key(0.72f).like(risen).b("chest", 18, 0, 0);')
    key("glaiveleap", 0.81, "chop", -0.31, -6, "landed")
    w("        glaiveleap.key(1f).like(landed);")
    w("        put(HUMANOID, glaiveleap);")
    w("")
    w('        Clip burst = new Clip("burst", true);')
    w("        burst.key(0f);")
    key("burst", 0.14, "burst", 0.03, 4, "thrown")
    w('        burst.key(0.6f).like(thrown).b("head", 30, 0, 0);')
    w("        burst.key(1f).like(thrown);")
    w("        put(HUMANOID, burst);")
    w("")
    w('        Clip impale = new Clip("impale", true);')
    w("        impale.key(0f);")
    key("impale", 0.28, "heave", 0.0, 2, "heaved")
    w("        impale.key(0.37f).like(heaved);")
    key("impale", 0.43, "driven", -0.37, -4, "driven")
    w('        impale.key(1f).like(driven).b("head", -4, 0, 0);')
    w("        put(HUMANOID, impale);")
    w("")
    w('        Clip glaivekneel = new Clip("glaivekneel", true);')
    w("        glaivekneel.key(0f);")
    key("glaivekneel", 0.12, "knelt", -0.37, -2, "planted")
    w("        glaivekneel.key(1f).like(planted);")
    w("        put(HUMANOID, glaivekneel);")
    return "\n".join(out)


if __name__ == "__main__":
    keys = solve()
    if "track" in sys.argv:
        for clip, names in CLIPS:
            seq = [("rest", {})] + [(n, keys[n]) for n in names]
            for (n1, a), (n2, z) in zip(seq, seq[1:]):
                print("%s: %s > %s" % (clip, n1, n2))
                KIT.track(a, z, steps=4)
    elif "sheet" in sys.argv:
        KIT.sheet([(c + ":" + n, keys[n]) for c, ns in CLIPS for n in ns], sys.argv[sys.argv.index("sheet") + 1])
    else:
        print(java(keys))
