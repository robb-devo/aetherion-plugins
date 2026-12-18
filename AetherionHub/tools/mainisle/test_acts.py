"""python3 -m unittest test_acts  (from this folder): acts.py's rule, without a built island (round islewalk, Robb
2026-12-18: "wenn sie schon ne handlung machen, dann soll auch dort die aktion, position und alles sinn machen").

A post whose work has nothing to act on fails misfits() (the check life_acts); a work turned to its thing beside the
post (work_yaw) or done a few steps off (work_way) passes there; a bare block top in the street is no table.
"""
import unittest

import acts as A


class Blocks:
    """A tiny island: a stone floor at y 64 (feet at 65), blocks set by hand, a roof where asked."""

    def __init__(self, blocks=(), roof=False):
        self.blocks = dict(blocks)
        self.roof = roof

    def name(self, x, y, z):
        if (x, y, z) in self.blocks:
            return self.blocks[(x, y, z)]
        if y <= 64:
            return "stone"
        if self.roof and y == 69:
            return "oak_planks"
        return "air"

    def free(self, x, y, z):
        return self.name(x, y, z) in ("air", "light")


def post(at, yaw, acts, **kw):
    return dict({"at": list(at), "yaw": yaw, "kind": "main", "acts": list(acts)}, **kw)


def plan(*posts):
    return {"npcs": {"smith%d" % i: {"posts": {"main": p}, "hours": [[0, 24000, ["main"]]]}
                     for i, p in enumerate(posts)}}


class Rule(unittest.TestCase):
    def test_a_work_needs_its_thing_in_front(self):
        things = A.Things(Blocks({(10, 65, 12): "anvil"}), [], [], {})
        facing = post((10.5, 65.0, 10.5), 0.0, ["hammer"])           # south, the anvil two blocks ahead
        away = post((10.5, 65.0, 10.5), 180.0, ["hammer"])           # north, nothing there
        self.assertEqual(A.misfits(plan(facing), things), [])
        bad = A.misfits(plan(away), things)
        self.assertEqual([(b[2], b[3]) for b in bad], [("hammer", "anvil/workbench/hull/table")])
        self.assertEqual(things.fit(away), ([], ["hammer"]))

    def test_looking_about_needs_nothing(self):
        things = A.Things(Blocks(), [], [], {})
        self.assertEqual(A.misfits(plan(post((0.5, 65.0, 0.5), 90.0, ["look"])), things), [])

    def test_a_chat_needs_somebody(self):
        things = A.Things(Blocks(), [], [], {})
        alone = plan(post((0.5, 65.0, 0.5), 0.0, ["chat"]))
        self.assertEqual(len(A.misfits(alone, things)), 1)
        two = plan(post((0.5, 65.0, 0.5), 0.0, ["chat"]), post((2.5, 65.0, 0.5), 90.0, ["look"]))
        self.assertEqual(A.misfits(two, things), [])

    def test_turned_to_the_thing_beside_it(self):
        things = A.Things(Blocks({(12, 65, 10): "anvil"}), [], [], {})   # at its left hand (east)
        p = post((10.5, 65.0, 10.5), 0.0, ["hammer"])
        got = things.turn_to(p, ["hammer"])
        self.assertIsNotNone(got)
        yaw, acts = got
        self.assertAlmostEqual(yaw, -90.0, delta=1.0)
        p.update(work_yaw=yaw, work_acts=acts)
        self.assertEqual(A.misfits(plan(p), things), [])

    def test_a_work_spot_a_few_steps_off(self):
        things = A.Things(Blocks({(15, 65, 10): "anvil"}), [], [], {})
        p = post((10.5, 65.0, 10.5), 0.0, ["hammer"])
        self.assertIsNone(things.turn_to(p, ["hammer"]))
        spots = things.spots(p, ["hammer"], lambda x, fy, z: (x, z) != (15, 10))
        self.assertTrue(spots)
        dist, spot, yaw, acts = spots[0]
        self.assertEqual(acts, ["hammer"])
        self.assertLessEqual(dist, 5.0)
        p.update(work_yaw=yaw, work_acts=acts, work_way=[p["at"], spot])
        self.assertEqual(A.misfits(plan(p), things), [])
        p.pop("work_way")                                             # facing it from the post: too far to reach
        self.assertEqual(len(A.misfits(plan(p), things)), 1)

    def test_a_bare_block_top_is_a_table_indoors_only(self):
        wall = {(10, 65, 11): "stone_bricks"}                         # waist high in front, free above
        street = A.Things(Blocks(wall), [], [], {})
        room = A.Things(Blocks(wall, roof=True), [], [], {})
        p = post((10.5, 65.0, 10.5), 0.0, ["ledger", "eat"])
        self.assertEqual(len(A.misfits(plan(p), street)), 2)
        self.assertEqual(A.misfits(plan(p), room), [])

    def test_a_stall_prop_is_a_counter_in_the_street(self):
        things = A.Things(Blocks(), [{"kind": "stall_produce", "x": 10.5, "y": 65, "z": 12.5}], [], {})
        p = post((10.5, 65.0, 10.5), 0.0, ["serve", "arrange"])
        self.assertEqual(A.misfits(plan(p), things), [])

    def test_every_work_names_its_thing(self):
        import life
        for act in life.ACTS:
            self.assertIn(act, A.NEEDS, "acts.NEEDS has no rule for %s" % act)


if __name__ == "__main__":
    unittest.main()
