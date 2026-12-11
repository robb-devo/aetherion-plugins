#!/usr/bin/env python3
"""The UI probe's resource pack: the repo pack (AetherionItems/resourcepack) made loadable the way the served pack is.

    make_pack.py <vanilla 1.21.1 client jar> <out.zip>

The repo pack is only the source of the HUD and menu art (its item models are stale), so this is not the served
pack. It gets what the served pack builder adds for menus: minecraft:default referencing the kit and badge fonts
(add_font_references) and the menu icon overrides (merge_gui_overrides, the invisible spacer on the glass panes).
"""
import os
import shutil
import sys
import tempfile
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
TOOLS = os.path.normpath(os.path.join(HERE, '..', '..', 'AetherionItems', 'tools'))
PACK = os.path.normpath(os.path.join(HERE, '..', '..', 'AetherionItems', 'resourcepack'))
sys.path.insert(0, TOOLS)
import build_served_pack  # noqa: E402
import merge_gui_overrides  # noqa: E402


def main():
    vanilla, out = sys.argv[1], sys.argv[2]
    work = tempfile.mkdtemp(prefix='uiprobe-pack-')
    try:
        root = os.path.join(work, 'pack')
        shutil.copytree(PACK, root, ignore=shutil.ignore_patterns('tools', '*.md', '__pycache__'))
        build_served_pack.add_font_references(root)
        merge_gui_overrides.main(root, vanilla)
        with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
            for base, _dirs, names in os.walk(root):
                for name in names:
                    full = os.path.join(base, name)
                    z.write(full, os.path.relpath(full, root).replace(os.sep, '/'))
    finally:
        shutil.rmtree(work, ignore_errors=True)
    print('pack %s (%d bytes)' % (out, os.path.getsize(out)))


if __name__ == '__main__':
    main()
