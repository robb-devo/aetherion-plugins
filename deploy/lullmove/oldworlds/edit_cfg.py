"""Text edits on mmo-m while it is down (no YAML library on the host; the files keep their comments).
  edit_cfg.py props <server.properties> <level-name>   level-name=<name>, allow-nether=false
  edit_cfg.py bukkit <bukkit.yml> <world>              settings.allow-end: false, worlds.<world>.generator: AetherionCore
  edit_cfg.py mvdrop <worlds.yml> <world>...           drop those worlds' entries from Multiverse's list (server down)
Prints what it changed, one line each."""
import re, sys

def props(path, name):
    t = open(path, encoding="utf-8").read()
    for key, val in (("level-name", name), ("allow-nether", "false")):
        if re.search(r"^%s=.*$" % key, t, re.M):
            t = re.sub(r"^%s=.*$" % key, "%s=%s" % (key, val), t, flags=re.M)
        else:
            t = t.rstrip("\n") + "\n%s=%s\n" % (key, val)
        print("  server.properties %s=%s" % (key, val))
    open(path, "w", encoding="utf-8").write(t)

def bukkit(path, world):
    t = open(path, encoding="utf-8").read()
    if re.search(r"^  allow-end:.*$", t, re.M):
        t = re.sub(r"^  allow-end:.*$", "  allow-end: false", t, flags=re.M)
        print("  bukkit.yml settings.allow-end: false")
    else:
        print("  bukkit.yml has no settings.allow-end line - left")
    block = "  %s:\n    generator: AetherionCore\n" % world
    m = re.search(r"^worlds:[ \t]*(\{\})?[ \t]*\r?\n?", t, re.M)
    if re.search(r"^  %s:[ \t]*$" % re.escape(world), t, re.M):
        print("  bukkit.yml already names %s - left" % world)
    elif m:
        t = t[:m.start()] + "worlds:\n" + block + t[m.end():]
        print("  bukkit.yml worlds.%s.generator: AetherionCore" % world)
    else:
        t = t.rstrip("\n") + "\nworlds:\n" + block
        print("  bukkit.yml worlds.%s.generator: AetherionCore (new worlds: block)" % world)
    open(path, "w", encoding="utf-8").write(t)

def mvdrop(path, *names):
    lines = open(path, encoding="utf-8").read().splitlines(True)
    out, skip, ind = [], None, 0
    head = re.compile(r"^( *)['\"]?([^'\":]+)['\"]?:\s*$")
    for ln in lines:
        indent = len(ln) - len(ln.lstrip(" "))
        if skip is not None:
            if ln.strip() == "" or indent > ind:
                continue
            skip = None
        m = head.match(ln.rstrip("\r\n"))
        if m and m.group(2) in names:
            skip, ind = m.group(2), len(m.group(1))
            print("  %s: %s dropped" % (path.rsplit("/", 1)[-1], skip))
            continue
        out.append(ln)
    open(path, "w", encoding="utf-8").write("".join(out))

if __name__ == "__main__":
    if sys.argv[1] == "mvdrop":
        mvdrop(sys.argv[2], *sys.argv[3:])
    else:
        {"props": props, "bukkit": bukkit}[sys.argv[1]](sys.argv[2], sys.argv[3])
