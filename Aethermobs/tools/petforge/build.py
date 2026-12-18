"""PetForge: build the pet bodies.

    python build.py preview <out dir> [id ...]     contact sheets only (nothing is written into the repo)
    python build.py write                          models + textures into the pack sources, codes, pet-bodies.json

Species live in species_*.py; each module has all_bodies().
"""
import os
import sys

import forge
import render


MODULES = ("species_isle", "species_quads", "species_ground", "species_air", "species_water", "species_dragons",
           "species_neko")


def bodies(only=None):
    import importlib
    out = []
    for name in MODULES:
        try:
            module = importlib.import_module(name)
        except ModuleNotFoundError:
            continue
        out.extend(module.all_bodies())
    if only:
        out = [b for b in out if b.id in only]
    return out


def main():
    mode = sys.argv[1] if len(sys.argv) > 1 else "preview"
    if mode == "preview":
        out = sys.argv[2]
        os.makedirs(out, exist_ok=True)
        todo = bodies(set(sys.argv[3:]) or None)
        for b in todo:
            forge.shade(b)
        per = 6
        for n in range(0, len(todo), per):
            img = render.sheet(todo[n:n + per], views=((-32, 16), (-90, 8), (148, 18), (0, 8)), px=8)
            path = os.path.join(out, "pets_%02d.png" % (n // per + 1))
            img.save(path)
            print(path, img.size)
        for b in todo:
            atlas, size = forge.pack(b)
            from PIL import Image
            Image.fromarray(atlas, "RGBA").resize((size * 4, size * 4), Image.NEAREST).save(
                os.path.join(out, "atlas_%s.png" % b.id))
            parts = [p for p in b.parts if not p.alt_of]
            print("%-16s %-8s %2d parts, %2d cuboids, atlas %d" % (
                b.id, b.skeleton, len(parts), sum(len(p.cuboids) for p in parts), size))
    elif mode == "write":
        import export
        todo = bodies()
        catalog = export.write(todo)
        print("wrote %d species" % len(catalog["species"]))
    else:
        raise SystemExit(__doc__)


if __name__ == "__main__":
    main()
