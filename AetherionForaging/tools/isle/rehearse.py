"""Rehearse the Foraging Isle's swap: graft the stage into a world that is not the live one, and prove what happened.

  python3 rehearse.py fake <out dir of isle.py> <work dir>
        a made-up world with every case graft.py knows (the main island's rehearsal, run on this stage)
  python3 rehearse.py real <out dir of isle.py> <survey world> <work dir> [<main island stage .tar.gz>]
        a copy of the surveyed main world (docs/mainisland/survey, 2026-12-15). With the main island's stage it
        first grafts the new main island in, as the live round did on 2026-12-16, so the copy is the world as it
        is live today; then this isle: dry run, graft, proof, the two forage pads' arcs, rollback, proof that the
        copy is the one before again. The grafted regions stay in <work>/grafted for pictures.
  python3 rehearse.py views <work dir> <picture dir>
        pictures of the grafted copy (<work>/grafted of a real rehearsal): the isle from Forager's Leap, the flight
        across, the landing looking back. The main island and the isle as the live world will hold them.

Both take the stage from <out dir>/stage (export.py) and run the stage's own graft.py, as the live round will. The
proofs are the main island's (AetherionHub/tools/mainisle/rehearse.py, they read everything from the manifest):
  * every chunk the stage does not hold is the same bytes as before (the main island, the other isles, the world)
  * every block of the cut box is what it must be: ours from the dump, air where we built nothing, and on the
    strips that are not ours the live block
  * entities, points of interest and props: ours replaced, all others kept
  * after --rollback every file has the hash it had before
  * the pads to and from the isle clear the terrain as the Hub flies them (IslandLaunchPads.measure)
Nothing this writes may be committed: the work dir holds the surveyed map and licensed builds.
"""
import importlib.util
import json
import os
import shutil
import subprocess
import sys
import tarfile

import land

_spec = importlib.util.spec_from_file_location("mainisle_rehearse", os.path.join(land.MAINISLE, "rehearse.py"))
mr = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(mr)
land.fix_path()

HERE = os.path.dirname(os.path.abspath(__file__))
CFG = os.path.join(HERE, "out", "config")
MAIN_PADS = os.path.join(land.MAINISLE, "out", "config", "hub-config.patch.yml")   # the main island's pads, live


def main_island_in(tar_path, src, work):
    """The new main island grafted into a copy of the survey, as the live round of 2026-12-16 did."""
    base = os.path.join(work, "base")
    mr.copy_world(src, base)
    stage_dir = os.path.join(work, "mainstage")
    if os.path.isdir(stage_dir):
        shutil.rmtree(stage_dir)
    os.makedirs(stage_dir)
    with tarfile.open(tar_path) as t:
        t.extractall(stage_dir, filter="data")
    stage = os.path.join(stage_dir, "stage")
    backup = os.path.join(work, "mainbackup")
    if os.path.isdir(backup):
        shutil.rmtree(backup)
    p = subprocess.run([sys.executable, os.path.join(stage, "graft.py"), "--world", base, "--stage", stage,
                        "--backup", backup, "--apply"], capture_output=True, text=True)
    out = p.stdout + p.stderr
    print("\n".join(line for line in out.splitlines() if line.startswith(("chunks:", "APPLIED"))))
    if p.returncode != 0 or "APPLIED" not in out:
        print(out)
        raise SystemExit("the main island's stage did not go in")
    shutil.rmtree(backup)
    return base


def real(out, survey_world, work, main_tar=None):
    stage = os.path.join(out, "stage")
    proof = mr.Proof()
    src = main_island_in(main_tar, survey_world, work) if main_tar else survey_world
    proof.add(True, "the world before: the survey of 2026-12-15%s" % (
        " with the new main island grafted in (its stage %s)" % os.path.basename(main_tar) if main_tar else ""))

    def with_world(world, manifest):
        B = mr.Blocks(world)
        mr.arcs(B, CFG, MAIN_PADS, proof)
        keepdir = os.path.join(work, "grafted")
        if os.path.isdir(keepdir):
            shutil.rmtree(keepdir)
        os.makedirs(os.path.join(keepdir, "world"))
        shutil.copytree(os.path.join(world, "region"), os.path.join(keepdir, "world", "region"))
        shutil.copy2(os.path.join(world, "decor.json"), os.path.join(keepdir, "world", "decor.json"))
    mr.graft_and_prove(out, stage, src, work, proof, after_apply=with_world)
    with open(os.path.join(work, "rehearsal.txt"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(proof.lines) + "\n")
    print("\nrehearsal on the surveyed copy: %d proofs, %d bad" % (len(proof.lines), proof.bad))
    return proof.bad == 0


VIEWS = {   # camera, target, field of view
    "leap_to_isle": ((354.5, 86.6, -210.5), (690.0, 125.0, -205.0), 72),
    "the_flight": ((452.0, 150.0, -262.0), (720.0, 118.0, -200.0), 70),
    "landing_back": ((566.5, 93.6, -203.5), (356.5, 84.0, -210.5), 70),
}


def views(work, shots):
    """A dump of the grafted copy round both rims (x 320..1071, z -560..63, y -64..319) and the pictures."""
    import surveyload
    import propview
    src = os.path.join(work, "grafted", "world", "region")
    sub = os.path.join(work, "viewsrc", "world", "region")
    if os.path.isdir(os.path.join(work, "viewsrc")):
        shutil.rmtree(os.path.join(work, "viewsrc"))
    os.makedirs(sub)
    for rx in range(0, 3):
        for rz in range(-2, 1):
            n = "r.%d.%d.mca" % (rx, rz)
            if os.path.isfile(os.path.join(src, n)):
                os.symlink(os.path.join(src, n), os.path.join(sub, n))
    out = os.path.join(work, "viewdump")
    surveyload.load(os.path.join(work, "viewsrc"), out, box=(320, -560, 752, 624, -64, 384))
    os.makedirs(shots, exist_ok=True)
    decor_path = os.path.join(work, "grafted", "world", "decor.json")
    for name, (cam, target, fov) in VIEWS.items():
        n = propview.look(os.path.join(out, "dump"), os.path.join(shots, name + ".png"), cam, target, fov,
                          1600, 1000, decor_path, reach=260.0)
        print("%s.png: %d props in sight" % (name, n))


if __name__ == "__main__":
    a = sys.argv[1:]
    if len(a) >= 3 and a[0] == "fake":
        sys.exit(0 if mr.fake(os.path.abspath(a[1]), os.path.abspath(a[2])) else 1)
    if len(a) >= 4 and a[0] == "real":
        sys.exit(0 if real(os.path.abspath(a[1]), os.path.abspath(a[2]), os.path.abspath(a[3]),
                           a[4] if len(a) > 4 else None) else 1)
    if len(a) >= 3 and a[0] == "views":
        sys.exit(views(os.path.abspath(a[1]), os.path.abspath(a[2])))
    raise SystemExit(__doc__)
