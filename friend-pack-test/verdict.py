#!/usr/bin/env python3
"""Reads what run_game.sh left in <out dir> and says what happened. Exit code 1 on a failure.  verdict.py <mode> <out dir>"""
import glob, os, re, sys

mode, out = sys.argv[1], sys.argv[2]
rd = lambda n: open(os.path.join(out, n), encoding="utf-8", errors="replace").read() if os.path.exists(os.path.join(out, n)) else ""
log = rd("game.log")
latest = rd("latest.log")
both = log + "\n" + latest
fails = []

def show(title, pattern, limit=14, text=both):
    lines = [l.strip() for l in text.splitlines() if re.search(pattern, l)]
    seen = []
    for l in lines:
        if l not in seen:
            seen.append(l)
    for l in seen[:limit]:
        print(f"::notice title={title}::{l[:380]}")
    return seen

if glob.glob(os.path.join(out, "crash-reports", "*")):
    fails.append("the game wrote a crash report")
if re.search(r"Incompatible mod set|Mod resolution failed|Could not find required mod|requires .* of mod", both):
    fails.append("Fabric reports missing or incompatible mods")
    show("fabric", r"Incompatible|resolution|requires|Could not find")
if rd("result.txt").strip() == "exited early":
    fails.append("the game exited by itself before the test was done")

print("---- mods Fabric loaded")
mods = [l for l in both.splitlines() if "Loading " in l and "mods:" in l]
show("mods", r"Loading \d+ mods", 2)
show("lullvane", r"(?i)lullvane", 12)
show("iris", r"(?i)\[Iris\]|shader ?pack", 10)
print("---- errors")
errs = show("error", r"\[(Render thread|main|Worker-Main-\d+)/(ERROR|FATAL)\]|Exception in thread|OutOfMemory", 12)

if mode == "title":
    if not re.search(r"Created: .*atlas", both):
        fails.append("the game never finished loading its resources (no texture atlas)")
elif mode == "server":
    m = re.search(r"Connecting to play\.lullvane\.com, 25565", both)
    if not m:
        fails.append("the client never started connecting to play.lullvane.com (no click on Join Lullvane, or the button did nothing)")
    if re.search(r"Connection refused|timed out|Connection reset|UnknownHost|No route", both):
        fails.append("the connection to play.lullvane.com failed at network level")
    print("---- connection outcome")
    show("connection", r"Connecting to|Disconnected|disconnect|Failed to log in|Invalid session|Loaded \d+ (advancements|recipes)|Authentication|Unverified|logged in|Received|resource ?pack|Resource Pack", 14)
elif mode == "world":
    done = re.search(r"\[autoshots\] done (\d+) shots, (\d+) failed", both)
    if not done:
        fails.append("the mod's walk-through did not reach its end")
    else:
        want, failed = int(done.group(1)), int(done.group(2))
        shots = len(glob.glob(os.path.join(out, "screenshots", "*")))
        print(f"::notice title=walk-through::{want} shots planned, {shots} on disk, {failed} failed steps")
        if failed:
            fails.append(f"{failed} walk-through steps failed")
        if shots < want:
            fails.append(f"only {shots} of {want} screenshots saved")
    show("autoshots", r"\[autoshots\]", 14)
    ip = rd("iris.properties")
    print("iris.properties after the run:\n" + ip)
    if "shaderPack=ComplementaryReimagined_r5.9.3.zip" not in ip or "enableShaders=true" not in ip:
        fails.append("Complementary is not the active shader after the run")

if fails:
    for f in fails:
        print(f"::error title=verdict {mode}::{f}")
    sys.exit(1)
print(f"::notice title=verdict {mode}::no failure found")
