"""The Ashen Sovereign's own clips, solved against his rig (2026-12-16; posekit.py does the solving).

He holds a greatsword of state five and a half blocks long in his right fist (its own bone, "sword"). Each key below
says where his fists go, which way the blade runs and where its edge faces; the kit finds the angles, puts his left
fist on the grip where both hands hold it, and this file prints the Java for BodyMoves.sovereign(). Change a key
here, run it, paste the block over the old one.

    python sovereign_moves.py                 the Java block
    python sovereign_moves.py track           the blade through every blend
    python sovereign_moves.py sheet <png>     every key from three sides

The throne (dgn3_throne at scale 1.9, f3_small.f3_throne): its cushion is 1.38 blocks over the dais, its arms 2.42
and their knobs 2.64; he sits 0.4 blocks ahead of the throne's middle (the mark boss_from), so in his own pixels
(0.06875 blocks each) the knobs are at x -20 / +20, y 38, z 12 and the cushion at y 20. Seated, his hips come down
by 0.26 of their height and his thighs lie on the cushion, his soles on the dais.

The blows these keys carry (SovereignScript): Greatsword Arcs are a forehand from his right to his left at a man's
chest and a backhand back (the blade a block above the floor at its point); the Decree is his left hand raised and
then pointing; Summon lifts the sword to the sky and brings it down at the floor before him (Cinder Rain, Ember
Lances); Plant drives the point into the floor (the Ash Ring, the rings breaking); Kindle flings both arms wide when
the ember core bursts out of the ash; Crownfall kneels him at the end, the head going down until the crown falls.
BodyMovesTest.theSovereignsSwordIsWhereHisBlowsAre holds those in place.
"""
import sys

import dungeon_f3
from posekit import Kit, dir_from, java_key

KIT = Kit(dungeon_f3.sovereign(), hand_r=("fore_r", (-0.3, -22, 0)), hand_l=("fore_l", (0.3, -22, 0)),
          weapon="sword", tip=(0, 68, 0), butt=(0, -11, 0))
ORDER = ["chest", "head", "arm_r", "fore_r", "sword", "arm_l", "fore_l", "leg_l", "shin_l", "leg_r", "shin_r"]
k = KIT.key

SIT = -0.26                                    # lift: the hips down onto the cushion
KNOB_R, KNOB_L = (-20.0, 40.5, 13.0), (20.0, 40.5, 12.0)
SEATED = {"leg_l": (68, 0, 4), "shin_l": (-60, 0, 0), "leg_r": (68, 0, -4), "shin_r": (-60, 0, 0)}
PUSHING = {"leg_l": (55, 0, 4), "shin_l": (-75, 0, 0), "leg_r": (55, 0, -4), "shin_r": (-75, 0, 0)}
WIDE = {"leg_l": (16, 0, 10), "shin_l": (-28, 0, 0), "leg_r": (16, 0, -10), "shin_r": (-28, 0, 0)}
KNEEL = {"leg_l": (80, 0, 4), "shin_l": (-80, 0, 0), "leg_r": (4, 0, -4), "shin_r": (-86, 0, 0)}
UPRIGHT = dir_from(0, 86)                       # the sword of state: upright, the point a little forward
FLAT_AHEAD = (1, 0, 0)                          # its edges to the sides, so the flat faces ahead


def lifted(lift):
    """A pose's targets are in his standing frame; a key lifted by `lift` lowers every point by lift x hip."""
    return lift * 40.0


def solve():
    K = {}
    # enthroned: on the throne, the forearms along its arms, the right fist round the knob with the sword upright,
    # the left hand over the other knob, the head bowed
    drop = lifted(SIT)
    body = dict(SEATED, chest=(6, 0, 0), head=(-24, 0, 0))
    K["enthroned"] = k("enthroned", body, (KNOB_R[0], KNOB_R[1] - drop, KNOB_R[2]), (-25, 0, 0, 100),
                       UPRIGHT, FLAT_AHEAD, (0, 0, 0))
    K["enthroned"], e = KIT.solve_arm(K["enthroned"], "l", (KNOB_L[0], KNOB_L[1] - drop, KNOB_L[2]), (-25, 0, 0, 100))
    print("enthroned   left fist off by %4.1f px" % e, file=sys.stderr)
    # arise: the head comes up; he leans forward and pushes on the throne's arms, the feet drawn under him; stands
    lifted_head = dict(K["enthroned"], head=(8, 0, 0))
    K["looks"] = lifted_head
    drop = lifted(-0.2)
    body = dict(PUSHING, chest=(-20, 0, 0), head=(6, 0, 0))
    K["push"] = k("push", body, (KNOB_R[0], KNOB_R[1] - drop, KNOB_R[2]), (-25, 0, 0, 90), UPRIGHT, FLAT_AHEAD,
                  K["enthroned"]["sword"])
    K["push"], e = KIT.solve_arm(K["push"], "l", (KNOB_L[0], KNOB_L[1] - drop, KNOB_L[2]), (-25, 0, 0, 90))
    print("push        left fist off by %4.1f px" % e, file=sys.stderr)
    K["up"] = {"chest": (-6, 0, 0), "head": (4, 0, 0), "leg_l": (14, 0, 2), "shin_l": (-18, 0, 0),
               "leg_r": (14, 0, -2), "shin_r": (-18, 0, 0)}
    # decree: the left hand raised to the sky, then pointing at whoever is named; the sword stays upright
    K["raised"] = {"chest": (8, -10, 0), "head": (16, 4, 0), "arm_l": (166, 0, 18), "fore_l": (8, 0, 0)}
    K["pointing"] = {"chest": (-6, 10, 0), "head": (-2, -6, 0), "arm_l": (90, -12, 4), "fore_l": (2, 0, 0),
                     "leg_l": (12, 0, 6), "shin_l": (-14, 0, 0), "leg_r": (-6, 0, -4)}
    # greatsword arcs: cocked back over his right, the left fist on the grip below the right; a forehand round his
    # front to his left, the point a block over the floor; cocked again on his left; a backhand back to his right
    K["cock"] = k("cock", dict(WIDE, chest=(-4, -40, 4), head=(0, 32, 0)), (-30, 56, -6), (-10, 0, -30, 60),
                  dir_from(-135, 12), dir_from(-45, 0), (0, 0, 0), -8, (40, -40, -10, 50))
    K["front"] = k("front", dict(WIDE, chest=(-14, 6, 0), head=(6, -6, 0)), (-4, 42 - 4, 30), (50, 10, 0, 30),
                   dir_from(0, -19), dir_from(90, 0), K["cock"]["sword"], -8, (50, -20, -10, 40))
    K["through"] = k("through", dict(WIDE, chest=(-8, 52, -4), head=(0, -36, 0)), (26, 46 - 4, 14),
                     (60, 40, 10, 30), dir_from(125, -15), dir_from(-145, 0), K["front"]["sword"], -8,
                     (30, 20, 10, 40))
    K["recock"] = k("recock", dict(WIDE, chest=(-4, 46, -2), head=(0, -30, 0)), (24, 56, 4), (40, 50, 10, 60),
                    dir_from(145, 10), dir_from(-125, 0), K["through"]["sword"], -8, (20, 30, 10, 60))
    K["backfront"] = k("backfront", dict(WIDE, chest=(-14, -4, 0), head=(6, 6, 0)), (4, 42 - 4, 30),
                       (50, 0, 0, 30), dir_from(0, -19), dir_from(90, 0), K["recock"]["sword"], -8, (50, -10, -10, 40))
    K["backthrough"] = k("backthrough", dict(WIDE, chest=(-8, -50, 4), head=(0, 34, 0)), (-30, 46 - 4, 12),
                         (40, -30, -10, 30), dir_from(-125, -15), dir_from(-35, 0), K["backfront"]["sword"], -8,
                         (50, -30, -10, 40))
    # summon (Cinder Rain, Ember Lances): the sword lifted straight up, the left hand open beside it; then both
    # come down and the point is at the floor before him
    K["summoned"] = k("summoned", {"chest": (12, 0, 0), "head": (24, 0, 0), "arm_l": (150, -10, 26), "fore_l": (14, 0, 0),
                                   "leg_l": (4, 0, 6), "leg_r": (-4, 0, -6)},
                      (-20, 112, 10), (165, 0, -10, 10), dir_from(0, 86), FLAT_AHEAD, (0, 0, 0))
    K["loosed"] = k("loosed", {"chest": (-16, 0, 0), "head": (-8, 0, 0), "arm_l": (60, 0, 30), "fore_l": (20, 0, 0),
                               "leg_l": (12, 0, 6), "shin_l": (-14, 0, 0), "leg_r": (-8, 0, -6), "shin_r": (-6, 0, 0)},
                    (-16, 60, 30), (70, 0, -10, 20), dir_from(0, -40), FLAT_AHEAD, K["summoned"]["sword"])
    # plant (the Ash Ring; the rings break): heaved overhead point down in both hands, then driven into the floor
    K["heave"] = k("heave", {"chest": (10, 0, 0), "head": (12, 0, 0), "leg_l": (10, 0, 10), "leg_r": (-6, 0, -10)},
                   (-2, 106, 16), (150, 0, 0, 30), dir_from(0, -82), FLAT_AHEAD, (0, 0, 0), -8, (150, -20, -10, 30))
    lunge = {"leg_l": (30, 0, 8), "shin_l": (-50, 0, 0), "leg_r": (10, 0, -8), "shin_r": (-20, 0, 0)}
    K["driven"] = k("driven", dict(lunge, chest=(-20, 0, 0), head=(-10, 0, 0)), (-2, 62 - lifted(-0.12), 30),
                    (90, 0, 0, 20), dir_from(0, -86), FLAT_AHEAD, K["heave"]["sword"], -8, (80, -20, -10, 30))
    # kindle: the ember core bursts out of the ash; both arms flung wide, the head back (no sword any more)
    K["kindled"] = {"chest": (16, 0, 0), "head": (24, 0, 0), "arm_l": (62, 0, 80), "fore_l": (10, 0, 0),
                    "arm_r": (62, 0, -80), "fore_r": (10, 0, 0), "leg_l": (6, 0, 10), "leg_r": (-6, 0, -10)}
    # crownfall: down on one knee, the hands on the thigh and the floor, the head going down until the crown falls
    K["knelt"] = dict(KNEEL, chest=(-12, 0, 0), head=(-18, 0, 0), arm_l=(40, 0, 12), fore_l=(30, 0, 0),
                      arm_r=(20, 0, -16), fore_r=(16, 0, 0))
    K["bowed"] = dict(K["knelt"], chest=(-26, 0, 0), head=(-46, 0, 0))
    return K


CLIPS = [("enthroned", ["enthroned"]), ("arise", ["looks", "push", "up"]), ("decree", ["raised", "pointing"]),
         ("arcs", ["cock", "front", "through", "recock", "backfront", "backthrough"]),
         ("summon", ["summoned", "loosed"]), ("plant", ["heave", "driven"]), ("kindle", ["kindled"]),
         ("crownfall", ["knelt", "bowed"])]

# where in "arcs" the windup ends and each swing runs (SovereignScript reads the same fractions)
ARC_WINDUP, ARC_ONE, ARC_RECOCK, ARC_TWO = 0.5, 0.62, 0.72, 0.84


def java(K):
    out = []
    w = out.append

    def key(clip, t, name, lift=None, lean=None, var=None):
        w(java_key(clip, t, K[name], ORDER, lift, lean, var))

    w('        Clip enthroned = new Clip("enthroned", true);')
    key("enthroned", 0, "enthroned", SIT, None, "seated")
    w("        enthroned.key(1f).like(seated);")
    w("        put(HUMANOID, enthroned);")
    w("")
    w('        Clip arise = new Clip("arise", false);')
    w("        arise.key(0f).like(seated);")
    key("arise", 0.3, "looks", SIT, None, "looking")
    w("        arise.key(0.4f).like(looking);")
    key("arise", 0.62, "push", -0.2, -6)
    key("arise", 0.84, "up", -0.05, -2)
    w("        arise.key(1f);")
    w("        put(HUMANOID, arise);")
    w("")
    w('        Clip decree = new Clip("decree", false);')
    w("        decree.key(0f);")
    key("decree", 0.25, "raised", 0.0, 2, "raised")
    w('        decree.key(0.6f).like(raised).b("head", 20, 4, 0);')
    key("decree", 0.72, "pointing", -0.03, -3, "pointed")
    w("        decree.key(0.9f).like(pointed);")
    w("        decree.key(1f);")
    w("        put(HUMANOID, decree);")
    w("")
    w('        Clip arcs = new Clip("arcs", false);')
    w("        arcs.key(0f);")
    key("arcs", 0.36, "cock", -0.1, None, "cocked")
    w("        arcs.key(%gf).like(cocked);" % ARC_WINDUP)
    key("arcs", (ARC_WINDUP + ARC_ONE) / 2, "front", -0.1, -3)
    key("arcs", ARC_ONE, "through", -0.1, None)
    key("arcs", ARC_RECOCK, "recock", -0.1, None, "recocked")
    key("arcs", (ARC_RECOCK + ARC_TWO) / 2, "backfront", -0.1, -3)
    key("arcs", ARC_TWO, "backthrough", -0.1, None, "backswept")
    w('        arcs.key(0.94f).like(backswept).b("head", 4, 28, 0);')
    w("        arcs.key(1f);")
    w("        put(HUMANOID, arcs);")
    w("")
    w('        Clip summon = new Clip("summon", true);')
    w("        summon.key(0f);")
    key("summon", 0.3, "summoned", 0.01, 2, "summoned")
    w('        summon.key(0.76f).like(summoned).b("chest", 14, 3, 0).b("head", 28, 6, 0);')
    key("summon", 0.9, "loosed", -0.04, -4, "loosed")
    w("        summon.key(1f).like(loosed);")
    w("        put(HUMANOID, summon);")
    w("")
    w('        Clip plant = new Clip("plant", true);')
    w("        plant.key(0f);")
    key("plant", 0.3, "heave", 0.0, 2, "heaved")
    w("        plant.key(0.42f).like(heaved);")
    key("plant", 0.5, "driven", -0.12, -4, "planted")
    w('        plant.key(1f).like(planted).b("head", -4, 0, 0);')
    w("        put(HUMANOID, plant);")
    w("")
    w('        Clip kindle = new Clip("kindle", true);')
    w("        kindle.key(0f);")
    key("kindle", 0.2, "kindled", 0.03, 4, "kindled")
    w('        kindle.key(0.7f).like(kindled).b("head", 30, 0, 0);')
    w("        kindle.key(1f).like(kindled);")
    w("        put(HUMANOID, kindle);")
    w("")
    w('        Clip crownfall = new Clip("crownfall", true);')
    w("        crownfall.key(0f);")
    key("crownfall", 0.25, "knelt", -0.37, -2, "knelt")
    w("        crownfall.key(0.45f).like(knelt);")
    key("crownfall", 0.7, "bowed", -0.37, -6, "bowed")
    w("        crownfall.key(1f).like(bowed);")
    w("        put(HUMANOID, crownfall);")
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
