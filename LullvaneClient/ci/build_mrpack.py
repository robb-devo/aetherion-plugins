#!/usr/bin/env python3
"""Builds the Lullvane modpack as an .mrpack with the freshly built client mod inside, for testing in the Modrinth App
or Prism (File > Import). The pack is modpack/modrinth.index.json + modpack/overrides; the mod jar goes to
overrides/mods/, the freshly built Lullvane Shader (--shader) to overrides/shaderpacks/, and config/iris.properties is
pointed at it. Nothing is uploaded anywhere.

    build_mrpack.py <modpack dir> <mod jar> <out.mrpack> [versionId] [--shader LullvaneShader_vX.zip]
"""
import json
import os
import sys
import zipfile


def main():
    args = sys.argv[1:]
    shader = None
    if "--shader" in args:
        i = args.index("--shader")
        shader = args[i + 1]
        del args[i:i + 2]
    pack, jar, out = args[0], args[1], args[2]
    index = json.load(open(os.path.join(pack, "modrinth.index.json"), encoding="utf-8"))
    if len(args) > 3:
        index["versionId"] = args[3]
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2, ensure_ascii=False) + "\n")
        overrides = os.path.join(pack, "overrides")
        for root, dirs, files in os.walk(overrides):
            dirs.sort()
            for name in sorted(files):
                path = os.path.join(root, name)
                arc = os.path.relpath(path, pack).replace(os.sep, "/")
                if shader and arc == "overrides/config/iris.properties":
                    lines = open(path, encoding="utf-8").read().splitlines()
                    lines = ["shaderPack=" + os.path.basename(shader) if l.startswith("shaderPack=") else l for l in lines]
                    z.writestr(arc, "\n".join(lines) + "\n")
                    continue
                z.write(path, arc)
        z.write(jar, "overrides/mods/" + os.path.basename(jar))
        if shader:
            z.write(shader, "overrides/shaderpacks/" + os.path.basename(shader))
    print(f"{out}: {index['name']} {index['versionId']}, {len(index['files'])} downloads + {os.path.basename(jar)}")


if __name__ == "__main__":
    main()
