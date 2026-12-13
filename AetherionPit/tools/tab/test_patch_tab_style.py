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
  empty-slot-ping-value: 1000
  layouts:
    default:
      fixed-slots:
      - 2|&6&lPROFILE
      - '22|&6&lPLAYERS &8%online%'
      - 40|&8&m--------------------
      - 80|&6✦ LULLVANE ✦
      - '63|&b⛏ Power: &f%aetherion_mining_power%'
      - '46|&e✧ Crit Chance: &f%aetherion_crit_chance%%'
      - '10|&7TPS: &f%tps%'
      - 3|%aetherion_level_title% &8· &7Lv %aetherion_level_colored%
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

    def test_round3_rows_take_the_warm_colours(self):
        old = ("<white><font:aetherion:tab_row>\ue027</font></white> <color:#CFC7E6>Mining Power</color> "
               "<color:#FFFFFF>%aetherion_mining_power%</color>")
        new = p.restyle_slot(old)
        self.assertIn("<color:#E9D8B4>Mining Power</color>", new)
        self.assertNotIn("CFC7E6", new)
        self.assertEqual(p.restyle_slot(new), new)

    def test_patch_and_idempotent(self):
        d = self.folder()
        self.assertEqual(p.run([("mmo-d", d)], "--apply", None), 0)
        cfg = open(os.path.join(d, "config.yml"), encoding="utf-8").read()
        self.assertIn("display-condition", cfg)
        self.assertIn("header-footer:\n  enabled: false", cfg)
        self.assertIn("'2|<white><font:aetherion:tab_row>\ue01f</font></white> <color:#F2C94C>"
                      "<font:aetherion:tab_row>PROFILE</font></color>'", cfg)
        self.assertIn("PLAYERS</font></color> <color:#9C8466>%online%</color>'", cfg)
        self.assertIn("\ue03f", cfg)                         # divider and LULLVANE: the ornament
        self.assertIn("<color:#E9D8B4>Mining Power</color> <color:#FFFFFF>%aetherion_mining_power%</color>", cfg)
        self.assertIn("<color:#FFFFFF>%aetherion_crit_chance%%</color>", cfg)
        self.assertNotIn("⛏", cfg)
        self.assertNotIn("%tps%", cfg)
        self.assertIn("3|%aetherion_level_title% &8· &7Lv %aetherion_level_colored%", cfg)  # unknown: as it was
        self.assertIn("empty-slot-ping-value: -1", cfg)
        import yaml
        slots = yaml.safe_load(cfg)["layout"]["layouts"]["default"]["fixed-slots"]
        self.assertEqual(len(slots), 6)                      # TPS and the LULLVANE row left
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

    def test_missing_header_footer_refuses(self):
        d = self.folder("tablist-name-formatting:\n  enabled: true\n")
        changes, notes = p.plan("hub", d)
        self.assertIsNone(changes)


if __name__ == "__main__":
    unittest.main()
