"""python3 -m unittest test_scenes  (from this folder): scenes.py's timetable and path maths, without a built island."""
import math
import unittest

import scenes as S


def close(a, b, eps=1e-6):
    return all(abs(x - y) <= eps for x, y in zip(a, b))


class Rotations(unittest.TestCase):
    def test_entity_yaw(self):
        # yaw 0 faces south (+z), 90 west (-x), -90 east (+x); positive pitch puts the nose down
        self.assertTrue(close(S.q_rot(S.q_entity(0.0), (0, 0, 1)), (0, 0, 1)))
        self.assertTrue(close(S.q_rot(S.q_entity(90.0), (0, 0, 1)), (-1, 0, 0)))
        self.assertTrue(close(S.q_rot(S.q_entity(-90.0), (0, 0, 1)), (1, 0, 0)))
        self.assertLess(S.q_rot(S.q_entity(0.0, 30.0), (0, 0, 1))[1], 0.0)

    def test_yaw_of_and_facing(self):
        for yaw in (-170.0, -90.0, -12.5, 0.0, 45.0, 135.0):
            dx, dz = S.facing(yaw)
            self.assertAlmostEqual(S.turn(S.yaw_of(dx, dz), yaw), 0.0, places=9)

    def test_between(self):
        for v in ((1, 0, 0), (0, -1, 0), (0.6, 0.0, 0.8), (0, 1, 0)):
            self.assertTrue(close(S.q_rot(S.q_between((0.0, 1.0, 0.0), v), (0, 1, 0)), v))

    def test_turn_short_way(self):
        self.assertAlmostEqual(S.turn(170.0, -170.0), 20.0)
        self.assertAlmostEqual(S.turn(-90.0, 150.0), -120.0)

    def test_oar_blades(self):
        # at the catch both blades reach toward the bow and dip; the drive sweeps them aft
        for side in (1, -1):
            catch = S.q_rot(S.oar_q(side, *S.STROKE[0]), (1, 0, 0))
            drive = S.q_rot(S.oar_q(side, *S.STROKE[1]), (1, 0, 0))
            self.assertGreater(catch[0] * side, 0.0)
            self.assertGreater(catch[2], 0.3)
            self.assertLess(catch[1], -0.3)
            self.assertLess(drive[2], -0.3)


class Clock(unittest.TestCase):
    def test_windows_wrap(self):
        self.assertTrue(S.within(23000, 22000, 2000))
        self.assertTrue(S.within(1000, 22000, 2000))
        self.assertFalse(S.within(5000, 22000, 2000))
        self.assertFalse(S.within(100, 100, 100))
        self.assertTrue(S.in_windows(5, [0, 10, 20, 30]))
        self.assertFalse(S.in_windows(15, [0, 10, 20, 30]))
        self.assertTrue(S.in_windows(140000, [138000, 4000], 144000))
        self.assertTrue(S.in_windows(1000, [138000, 4000], 144000))

    def test_road_lamps_wave(self):
        near, far = S.road_hours(10.0), S.road_hours(300.0)
        self.assertLess(near[0], far[0])            # dusk: outwards
        self.assertGreater(near[1], far[1])         # dawn: back in, the far ones first
        for on, off in (near, far, S.road_hours(5000.0)):
            self.assertTrue(12000 <= on < 14400 and 22000 < off <= 24000)

    def test_frames(self):
        p = {"frames": [1, 2, 3, 4], "every": 10, "hours": [100, 200]}
        self.assertEqual(S.frame_of(p, 50), -1)
        self.assertEqual(S.frame_of(p, 100), 2)     # floor(100 / 10) mod 4: the cycle counts from tick 0
        self.assertEqual(S.frame_of(p, 119), 3)
        self.assertEqual(S.frame_of(p, 200), -1)


class Paths(unittest.TestCase):
    def test_run_speed_and_heading(self):
        p = S.Path(100, 0.0, 63.0, 0.0, 0.0)
        p.run(0.0, 30.0, 0.1)
        self.assertEqual(p.keys[-1][0], 400)
        self.assertTrue(close(p.keys[-1][1:4], (0.0, 63.0, 30.0)))
        self.assertTrue(all(a[0] < b[0] for a, b in zip(p.keys, p.keys[1:])))
        self.assertAlmostEqual(p.keys[-1][4], 0.0)

    def test_run_turns_first(self):
        p = S.Path(0, 0.0, 0.0, 0.0, 0.0)
        p.run(10.0, 0.0, 0.1, rate=1.0)              # east is yaw -90: a quarter turn on the spot first
        turned = [k for k in p.keys if abs(k[1]) < 1e-9 and abs(k[3]) < 1e-9]
        self.assertAlmostEqual(turned[-1][4], -90.0)
        self.assertEqual(turned[-1][0], 90)

    def test_arc_left_quarter(self):
        # the cog's turn onto the berth: heading south, a quarter turn to the left about a centre ten blocks east
        p = S.Path(0, 72.0, 63.0, -318.5, 0.0)
        p.arc(-90.0, 10.0, 0.06)
        x, z, yaw = p.keys[-1][1], p.keys[-1][3], p.keys[-1][4]
        self.assertAlmostEqual(x, 82.0, places=6)
        self.assertAlmostEqual(z, -308.5, places=6)
        self.assertAlmostEqual(S.turn(yaw, -90.0), 0.0, places=6)
        for k in p.keys:
            self.assertAlmostEqual(math.hypot(k[1] - 82.0, k[3] + 318.5), 10.0, places=6)
        self.assertAlmostEqual(p.keys[-1][0], round(math.pi / 2 * 10 / 0.06), delta=1)

    def test_rig_pose_like_the_engine(self):
        r = S.Rig("r", spin=2.0, rock={"deg": 3.0, "period": 40, "hours": [0, 100]})
        r.key(0, 0, 0, 0, 170.0).key(100, 10, 0, 0, -170.0)
        x, y, z, yaw, pitch = r.pose(50)
        self.assertAlmostEqual(x, 5.0)
        self.assertAlmostEqual(S.turn(yaw, 180.0 + 100.0), 0.0, places=6)   # the short way through 180, plus spin
        self.assertAlmostEqual(pitch, 3.0 * math.sin(2 * math.pi * 10 / 40))
        self.assertAlmostEqual(r.pose(500)[0], 10.0)                         # holds its last key
        self.assertAlmostEqual(r.pose(500)[4], 0.0)                          # no rock outside its hours

    def test_rig_doc(self):
        r = S.Rig("hook", show=(10, 20))
        r.key(0, 1, 2, 3, 4, 5)
        r.parts.append({"cmd": 9536, "t": (0, -1, 0), "q": (0, 0, 0, 1), "s": (1.0, 2.0, 1.0), "every": 60,
                        "frames": [{"t": (0, 0, 0), "q": (0, 0, 0, 1), "s": 1.6}], "hours": [10, 20]})
        r.parts.append({"cmd": 0, "t": (0, 0, 0), "q": (0, 0, 0, 1), "s": 1.6, "looks": [(0, 8740), (15, 0)]})
        d = r.doc()
        self.assertEqual(d["keys"], [0, 1.0, 2.0, 3.0, 4.0, 5.0])
        self.assertEqual(d["show"], [10, 20])
        self.assertEqual(d["parts"][0]["s"], [1.0, 2.0, 1.0])
        self.assertNotIn("q", d["parts"][0])
        self.assertEqual(d["parts"][0]["frames"][0]["s"], 1.6)
        self.assertEqual(d["parts"][1]["looks"], [[0, 8740], [15, 0]])
        self.assertNotIn("cmd", d["parts"][1])
        self.assertEqual(r.looks_at(r.parts[1], 16), 0)
        self.assertEqual(r.looks_at(r.parts[1], 3), 8740)


if __name__ == "__main__":
    unittest.main()
