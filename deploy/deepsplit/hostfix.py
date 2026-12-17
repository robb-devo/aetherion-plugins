"""Text edits of round deepsplit (no YAML or TOML library on the host; every file keeps its comments).
Each prints what it changed, one line each; exit 1 when it could not do what it was asked.

  hostfix.py props <server.properties> key=value...   drops broken lines (not a comment, not key=value, or longer
                                                      than 400 characters: mmo-d's has one of 21,000), sets the keys
  hostfix.py bukkit <bukkit.yml> <world>              settings.allow-end: false, worlds.<world>.generator: AetherionCore
  hostfix.py mvdrop <worlds.yml> <world>...           drops those worlds' entries from Multiverse's list (server down)
  hostfix.py mvfirst <Multiverse config.yml> <world>  first-spawn world <world>, first-spawn override off
  hostfix.py yset <file.yml> <key[.child]> <value>    sets a top-level key or one child of a top-level block
  hostfix.py ports <n> <velocity.toml> <server.properties>...
                                                      n free "<server-port> <rcon-port>" pairs above those in use
  hostfix.py velocity <velocity.toml> <after> <name>=<port>...
                                                      new [servers] entries right after <after>, on its address
  hostfix.py helm <helm.json> <floors.tsv> <xmx.tsv> <drop-id>...
                                                      floors.tsv "id name role port xmx dir", xmx.tsv "id xmx"
  hostfix.py lists <script> [--write]                 a line that lists mmor and mmod gets mmod1 mmod2 mmod3
"""
import json
import os
import re
import sys


def read(path):
    return open(path, encoding="utf-8", errors="surrogateescape").read()


def write(path, text):
    tmp = path + ".deepsplit-tmp"
    with open(tmp, "w", encoding="utf-8", errors="surrogateescape") as f:
        f.write(text)
    try:
        st = os.stat(path)
        os.chown(tmp, st.st_uid, st.st_gid)
        os.chmod(tmp, st.st_mode & 0o7777)
    except FileNotFoundError:
        pass
    os.replace(tmp, path)


def props(path, *pairs):
    lines = read(path).splitlines()
    keep, dropped = [], 0
    ok = re.compile(r"^(#.*|[A-Za-z0-9._-]+=.*|\s*)$")
    for ln in lines:
        if len(ln) > 400 or not ok.match(ln):
            dropped += 1
            continue
        keep.append(ln)
    if dropped:
        print("  server.properties: %d broken line(s) dropped" % dropped)
    text = "\n".join(keep) + "\n"
    for pair in pairs:
        key, val = pair.split("=", 1)
        if re.search(r"^%s=.*$" % re.escape(key), text, re.M):
            text = re.sub(r"^%s=.*$" % re.escape(key), lambda m: "%s=%s" % (key, val), text, flags=re.M)
        else:
            text += "%s=%s\n" % (key, val)
        print("  server.properties %s=%s" % (key, val))
    write(path, text)


def bukkit(path, world):
    t = read(path)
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
    write(path, t)


def mvdrop(path, *names):
    lines = read(path).splitlines(True)
    out, skip, ind = [], None, 0
    head = re.compile(r"^( *)['\"]?([^'\":]+)['\"]?:\s*$")
    for ln in lines:
        indent = len(ln) - len(ln.lstrip(" "))
        if skip is not None:
            if ln.strip() == "" or indent > ind:
                continue
            skip = None
        m = head.match(ln.rstrip("\r\n"))
        # only world entries: top level (Multiverse 5) or right under worlds: (Multiverse 4)
        if m and m.group(2) in names and len(m.group(1)) <= 2:
            skip, ind = m.group(2), len(m.group(1))
            print("  %s: %s dropped" % (path.rsplit("/", 1)[-1], skip))
            continue
        out.append(ln)
    text = "".join(out)
    # a worlds: block left without a world is an empty map, not a null
    text = re.sub(r"^worlds:[ \t]*\n(?=\S|\Z)", "worlds: {}\n", text, flags=re.M)
    write(path, text)


def mvfirst(path, world):
    t = read(path)
    n = 0
    for key in ("firstspawnworld", "first-spawn-world", "first-spawn-location"):
        t, k = re.subn(r"^(\s*%s:).*$" % key, lambda m: m.group(1) + " " + world, t, flags=re.M)
        n += k
    for key in ("firstspawnoverride", "first-spawn-override", "enable-first-spawn-override"):
        t, k = re.subn(r"^(\s*%s:).*$" % key, lambda m: m.group(1) + " false", t, flags=re.M)
        n += k
    write(path, t)
    print("  Multiverse config.yml: first spawn -> %s, override off (%d line(s))" % (world, n))


def yset(path, dotted, value):
    t = read(path)
    parts = dotted.split(".")
    if len(parts) == 1:
        k = parts[0]
        if re.search(r"^%s:.*$" % re.escape(k), t, re.M):
            t = re.sub(r"^%s:.*$" % re.escape(k), lambda m: "%s: %s" % (k, value), t, count=1, flags=re.M)
        else:
            t = t.rstrip("\n") + "\n%s: %s\n" % (k, value)
    elif len(parts) == 2:
        top, child = parts
        lines = t.splitlines(True)
        head = None
        for i, ln in enumerate(lines):
            if re.match(r"^%s:" % re.escape(top), ln):
                head = i
                break
        if head is None:
            t = t.rstrip("\n") + "\n%s:\n  %s: %s\n" % (top, child, value)
        else:
            rest = lines[head].split(":", 1)[1].strip()
            if rest and not rest.startswith("#"):
                if rest == "{}":
                    lines[head] = "%s:\n" % top
                else:
                    print("!! %s: %s is not a block (%s) - left" % (path, top, rest[:40]))
                    sys.exit(1)
            done = False
            j = head + 1
            while j < len(lines):
                ln = lines[j]
                if ln.strip() and not ln.startswith(" ") and not ln.lstrip().startswith("#"):
                    break
                if re.match(r"^  %s:" % re.escape(child), ln):
                    lines[j] = "  %s: %s\n" % (child, value)
                    done = True
                    break
                j += 1
            if not done:
                lines.insert(head + 1, "  %s: %s\n" % (child, value))
            t = "".join(lines)
    else:
        print("!! yset: at most two levels")
        sys.exit(1)
    write(path, t)
    print("  %s %s: %s" % (path.rsplit("/", 2)[-2] + "/" + path.rsplit("/", 1)[-1], dotted, value))


def listening():
    used = set()
    for name in ("/proc/net/tcp", "/proc/net/tcp6", "/proc/net/udp", "/proc/net/udp6"):
        try:
            for ln in open(name).read().splitlines()[1:]:
                f = ln.split()
                if len(f) > 3:
                    used.add(int(f[1].rsplit(":", 1)[1], 16))
        except OSError:
            pass
    return used


def ports(n, velocity, *files):
    used = listening()
    game, rcon = [], []
    for p in files:
        try:
            t = read(p)
        except OSError:
            continue
        for key, val in re.findall(r"^(server-port|rcon\.port|query\.port)=(\d+)", t, re.M):
            used.add(int(val))
            (game if key == "server-port" else rcon if key == "rcon.port" else []).append(int(val))
    try:
        for val in re.findall(r":(\d{2,5})\"", read(velocity)):
            used.add(int(val))
    except OSError:
        pass
    if not game or not rcon:
        print("!! no server-port / rcon.port found")
        sys.exit(1)
    out = []
    g, r = max(game) + 1, max(rcon) + 1
    for _ in range(int(n)):
        while g in used or g > 65000:
            g += 1
        used.add(g)
        while r in used or r > 65000:
            r += 1
        used.add(r)
        out.append("%d %d" % (g, r))
    print("\n".join(out))


def velocity(path, after, *pairs):
    lines = read(path).splitlines(True)
    sect, at, host = None, None, None
    for i, ln in enumerate(lines):
        s = ln.strip()
        if s.startswith("["):
            sect = s
            continue
        m = re.match(r'^\s*"?%s"?\s*=\s*"([^"]+):(\d+)"' % re.escape(after), ln)
        if sect == "[servers]" and m:
            at, host = i, m.group(1)
    if at is None:
        print("!! velocity.toml: no %s entry under [servers]" % after)
        sys.exit(1)
    new = []
    for pair in pairs:
        name, port = pair.split("=", 1)
        if any(re.match(r'^\s*"?%s"?\s*=' % re.escape(name), ln) for ln in lines):
            print("  velocity.toml already names %s - left" % name)
            continue
        new.append('%s = "%s:%s"\n' % (name, host, port))
        print("  velocity.toml [servers] %s = <address of %s>:%s" % (name, after, port))
    lines[at + 1:at + 1] = new
    write(path, "".join(lines))


def helm(path, floors_tsv, xmx_tsv, *drop):
    cfg = json.load(open(path))
    servers = [s for s in cfg.get("servers", []) if s.get("id") not in drop]
    for s in cfg.get("servers", []):
        if s.get("id") in drop:
            print("  helm.json: %s removed" % s.get("id"))
    xmx = dict(l.split()[:2] for l in open(xmx_tsv) if l.strip())
    for s in servers:
        if s.get("id") in xmx and s.get("xmx") != xmx[s["id"]]:
            print("  helm.json: %s xmx %s -> %s" % (s["id"], s.get("xmx"), xmx[s["id"]]))
            s["xmx"] = xmx[s["id"]]
    ids = [s.get("id") for s in servers]
    pos = ids.index("mmod") + 1 if "mmod" in ids else len(servers)
    for line in open(floors_tsv):
        if not line.strip():
            continue
        sid, name, role, port, x, d = line.rstrip("\n").split("\t")
        if sid in ids:
            print("  helm.json: %s already there - left" % sid)
            continue
        servers.insert(pos, {"id": sid, "name": name, "role": role, "kind": "paper", "port": int(port), "xmx": x,
                             "dir": d})
        pos += 1
        print("  helm.json: %s added (%s, %s)" % (sid, name, role))
    cfg["servers"] = servers
    tmp = path + ".deepsplit-tmp"
    with open(tmp, "w") as f:
        json.dump(cfg, f, indent=2, ensure_ascii=False)
    st = os.stat(path)
    os.chown(tmp, st.st_uid, st.st_gid)
    os.chmod(tmp, st.st_mode & 0o7777)
    os.replace(tmp, path)


def lists(path, mode=""):
    t = read(path)
    out, n = [], 0
    tok = re.compile(r"(?<![\w-])mmod(?![\w-])")
    for ln in t.splitlines(True):
        if (re.search(r"(?<![\w-])mmor(?![\w-])", ln) and tok.search(ln) and "mmod1" not in ln
                and not ln.lstrip().startswith("#")):
            new = tok.sub("mmod mmod1 mmod2 mmod3", ln, count=1)
            print("  %s: %s" % (path.rsplit("/", 1)[-1], new.strip()[:160]))
            out.append(new)
            n += 1
        else:
            out.append(ln)
    if n == 0:
        print("  %s: no line lists mmor and mmod together - left" % path.rsplit("/", 1)[-1])
    if mode == "--write" and n:
        write(path, "".join(out))


if __name__ == "__main__":
    cmd, args = sys.argv[1], sys.argv[2:]
    {"props": props, "bukkit": bukkit, "mvdrop": mvdrop, "mvfirst": mvfirst, "yset": yset, "ports": ports,
     "velocity": velocity, "helm": helm, "lists": lists}[cmd](*args)
