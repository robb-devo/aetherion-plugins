#!/usr/bin/env python3
"""Builds the Lullvane modpack as an .mrpack with the freshly built client mod inside, for testing in the Modrinth App
or Prism (File > Import). The pack is modpack/modrinth.index.json + modpack/overrides; the mod jar goes to
overrides/mods/. Nothing is uploaded anywhere.

    build_mrpack.py <modpack dir> <mod jar> <out.mrpack> [versionId]
"""
import json
import os
import sys
import zipfile


def main():
    pack, jar, out = sys.argv[1], sys.argv[2], sys.argv[3]
    index = json.load(open(os.path.join(pack, "modrinth.index.json"), encoding="utf-8"))
    if len(sys.argv) > 4:
        index["versionId"] = sys.argv[4]
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2, ensure_ascii=False) + "\n")
        overrides = os.path.join(pack, "overrides")
        for root, dirs, files in os.walk(overrides):
            dirs.sort()
            for name in sorted(files):
                path = os.path.join(root, name)
                z.write(path, os.path.relpath(path, pack).replace(os.sep, "/"))
        z.write(jar, "overrides/mods/" + os.path.basename(jar))
    print(f"{out}: {index['name']} {index['versionId']}, {len(index['files'])} downloads + {os.path.basename(jar)}")


if __name__ == "__main__":
    main()
