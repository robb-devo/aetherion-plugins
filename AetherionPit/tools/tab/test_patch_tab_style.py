#!/usr/bin/env python3
"""python3 -m unittest test_patch_tab_style  (from this folder)"""
import os
import tempfile
import unittest

import patch_tab_style as p

CFG = """header-footer:
  enabled: true
  designs:
    default:
      display-condition: '%world%!=disabledworld'
      header:
      - ''
      - <gradient:#F2C46B:#C99BFF:#F2C46B><b>✦ LULLVANE ✦</b></gradient>
      footer:
      - 'old'
tablist-name-formatting:
  enabled: true
layout:
  enabled: true
  layouts:
    default:
      fixed-slots:
      - 2|&6&lPROFILE
      - '22|&6&lPLAYERS &8%online%'
      - 40|&8&m--------------------
      - 80|&6✦ LULLVANE ✦
      - '63|&b⛏ Power: &f%aetherion_mining_power%'
ping-spoof:
  enabled: false
"""
ANI = "Aetherion:\n  change-interval: 200\n  texts:\n  - 'x'\n"


class Style(unittest.TestCase):
    def folder(self, cfg=CFG):
        d = tempfile.mkdtemp()
        open(os.path.join(d, "config.yml"), "w", encoding="utf-8").write(cfg)
        open(os.path.join(d, "animations.yml"), "w", encoding="utf-8").write(ANI)
        return d

    def test_patch_and_idempotent(self):
        d = self.folder()
        self.assertEqual(p.run([("mmo-d", d)], "--apply", None), 0)
        cfg = open(os.path.join(d, "config.yml"), encoding="utf-8").read()
        self.assertIn("display-condition", cfg)
        self.assertIn("%animation:LullvaneTab%", cfg)
        self.assertIn("Dungeon Hub", cfg)
        self.assertIn("2|&#F2C46B&lPROFILE", cfg)
        self.assertIn("&b⛏ Power", cfg)  # stat lines stay
        self.assertEqual(cfg.count("Your adventure begins now"), 1)
        ani = open(os.path.join(d, "animations.yml"), encoding="utf-8").read()
        self.assertIn("Aetherion:", ani)
        self.assertEqual(ani.count("LullvaneTab:"), 1)
        before = (cfg, ani)
        self.assertEqual(p.run([("mmo-d", d)], "--apply", None), 0)
        after = (open(os.path.join(d, "config.yml"), encoding="utf-8").read(),
                 open(os.path.join(d, "animations.yml"), encoding="utf-8").read())
        self.assertEqual(before, after)

    def test_hub_has_no_layout(self):
        d = self.folder(CFG.split("layout:")[0] + "ping-spoof:\n  enabled: false\n")
        changes, notes = p.plan("hub", d)
        self.assertIsNotNone(changes)
        self.assertIn("layout (skipped)", " ".join(notes))

    def test_missing_design_refuses(self):
        d = self.folder("header-footer:\n  enabled: false\n")
        changes, notes = p.plan("hub", d)
        self.assertIsNone(changes)


if __name__ == "__main__":
    unittest.main()
