#!/usr/bin/env python3
"""The Velocity forwarding secret of round codeclean (2026-12-13): a new one on the proxy and on every backend (the
old one is in the public git history). Never prints a secret, a part of one or its length.

  python3 secret.py gen <file>                                a new random secret into <file> (mode 0600)
  python3 secret.py proxy-look <proxy dir> [<pid>]            modern forwarding, the secret file, no env override
  python3 secret.py backend-look <server dir>                 config/paper-global.yml: velocity on, one secret line
  python3 secret.py same <proxy dir> <alias>=<dir>...         do all places hold the same secret today?
  python3 secret.py servers <proxy dir> <alias>=<dir>...      every running server the proxy forwards to is ours
  python3 secret.py proxy-patch <proxy dir> <file> <keep>     the proxy's secret file gets <file>'s secret
  python3 secret.py backend-patch <server dir> <file> <keep>  paper-global.yml's proxies.velocity.secret too
  python3 secret.py match <file> <proxy dir> <alias>=<dir>... every place holds <file>'s secret: "match N/N"

A patch copies the file it changes to <keep>/<its path under the server dir> first (the first copy wins), writes
through a temp file with the old owner and mode, and reads the result back. Every line it prints starts with
OK / TODO / ALREADY / DONE, or "!!" for a problem (then nothing is written).
"""
import os
import re
import secrets
import shutil
import sys

PAPER = os.path.join("config", "paper-global.yml")


def say(*parts):
    print(" ".join(str(p) for p in parts))
    sys.stdout.flush()


# ------------------------------------------------------------------ the backend: config/paper-global.yml
def split_keep(text):
    """lines without their ends, and the line end the file uses"""
    nl = "\r\n" if "\r\n" in text else "\n"
    return text.replace("\r\n", "\n").split("\n"), nl


def scalar(raw):
    """the value of a YAML scalar as Paper writes it ('x', "x" or x, maybe a comment after it)"""
    raw = raw.strip()
    if raw.startswith("'"):
        out, i = [], 1
        while i < len(raw):
            if raw[i] == "'":
                if i + 1 < len(raw) and raw[i + 1] == "'":
                    out.append("'")
                    i += 2
                    continue
                return "".join(out)
            out.append(raw[i])
            i += 1
        return None
    if raw.startswith('"'):
        m = re.match(r'"((?:[^"\\]|\\.)*)"', raw)
        if not m:
            return None
        try:
            import json
            return json.loads('"%s"' % m.group(1))
        except ValueError:
            return None
    return re.split(r"\s+#", raw, 1)[0].strip()


def velocity_block(lines):
    """-> (index of the secret line, its indent, enabled value, secret value) or raises ValueError"""
    top = [i for i, l in enumerate(lines) if re.match(r"^proxies:\s*(#.*)?$", l)]
    if len(top) != 1:
        raise ValueError("%d top-level 'proxies:' lines" % len(top))
    start = top[0]
    end = len(lines)
    for j in range(start + 1, len(lines)):
        l = lines[j]
        if l.strip() == "" or l.lstrip().startswith("#"):
            continue
        if not l.startswith((" ", "\t")):
            end = j
            break
    vel = None
    vind = None
    for j in range(start + 1, end):
        m = re.match(r"^( +)velocity:\s*(#.*)?$", lines[j])
        if m:
            if vel is not None:
                raise ValueError("two 'velocity:' blocks under proxies")
            vel, vind = j, len(m.group(1))
    if vel is None:
        raise ValueError("no proxies.velocity block")
    child = None
    secret_i = None
    enabled = None
    value = None
    for j in range(vel + 1, end):
        l = lines[j]
        if l.strip() == "" or l.lstrip().startswith("#"):
            continue
        ind = len(l) - len(l.lstrip(" "))
        if ind <= vind:
            break
        if child is None:
            child = ind
        if ind != child:
            continue
        m = re.match(r"^ +([A-Za-z0-9_-]+):(.*)$", l)
        if not m:
            continue
        key, rest = m.group(1), m.group(2)
        if key == "enabled":
            enabled = (scalar(rest) or "").lower()
        elif key == "secret":
            if secret_i is not None:
                raise ValueError("two secret lines under proxies.velocity")
            secret_i = j
            value = scalar(rest)
    if secret_i is None:
        raise ValueError("no secret line under proxies.velocity")
    if value is None:
        raise ValueError("the secret line is not a plain quoted value")
    return secret_i, child, enabled, value


def read_backend(d):
    path = os.path.join(d, PAPER)
    text = open(path, encoding="utf-8").read()
    lines, nl = split_keep(text)
    return path, text, lines, nl, velocity_block(lines)


def backend_secret(d):
    return read_backend(d)[4][3]


def backend_look(d):
    try:
        path, text, lines, nl, (si, ind, enabled, value) = read_backend(d)
    except FileNotFoundError:
        say("!! no", PAPER)
        return 1
    except (ValueError, UnicodeDecodeError) as e:
        say("!!", PAPER + ":", e)
        return 1
    if enabled != "true":
        say("!!", PAPER + ": proxies.velocity.enabled is '%s', not true" % enabled)
        return 1
    say("OK velocity forwarding on, one secret line%s" % ("" if value else " (empty today)"))
    return 0


def write_like(path, data, ref):
    """data -> path through a temp file, with ref's owner and mode"""
    st = os.stat(ref)
    tmp = path + ".codeclean-tmp"
    with open(tmp, "w", encoding="utf-8", newline="") as f:
        f.write(data)
    os.chmod(tmp, st.st_mode & 0o7777)
    try:
        os.chown(tmp, st.st_uid, st.st_gid)
    except (PermissionError, AttributeError):
        pass
    os.replace(tmp, path)


def keep(src, keep_dir, rel):
    to = os.path.join(keep_dir, rel)
    if os.path.exists(to):
        return True
    os.makedirs(os.path.dirname(to), exist_ok=True)
    shutil.copy2(src, to)
    return os.path.isfile(to)


def new_secret(path):
    s = "".join(open(path, encoding="ascii").read().split())
    if not re.match(r"^[A-Za-z0-9_-]{32,}$", s):
        raise ValueError("the new secret file does not hold a secret of this round")
    return s


def backend_patch(d, secret_file, keep_dir):
    try:
        new = new_secret(secret_file)
        path, text, lines, nl, (si, ind, enabled, value) = read_backend(d)
    except (OSError, ValueError, UnicodeDecodeError) as e:
        say("!!", e)
        return 1
    if enabled != "true":
        say("!! proxies.velocity.enabled is not true - not written")
        return 1
    if value == new:
        say("ALREADY the new secret")
        return 0
    lines[si] = " " * ind + "secret: '%s'" % new
    data = nl.join(lines)
    try:
        si2, _, en2, v2 = velocity_block(split_keep(data)[0])
    except ValueError as e:
        say("!! the patched file would not read back:", e)
        return 1
    if v2 != new or en2 != "true":
        say("!! the patched file would not hold the new secret - not written")
        return 1
    try:
        import yaml
        doc = yaml.safe_load(data)
        if doc["proxies"]["velocity"]["secret"] != new or doc["proxies"]["velocity"]["enabled"] is not True:
            say("!! YAML reads another value from the patched file - not written")
            return 1
    except ImportError:
        pass
    except Exception as e:  # the YAML parser's own errors
        say("!! the patched file would not parse as YAML:", str(e).splitlines()[0])
        return 1
    if not keep(path, keep_dir, PAPER):
        say("!! no copy of", PAPER, "could be made - not written")
        return 1
    write_like(path, data, path)
    if backend_secret(d) != new:
        say("!! read back: the file does not hold the new secret")
        return 1
    say("DONE new secret in", PAPER)
    return 0


# ------------------------------------------------------------------ the proxy: velocity.toml and its secret file
def proxy_conf(px):
    """-> (forwarding mode, secret file path, error)"""
    toml = os.path.join(px, "velocity.toml")
    try:
        text = open(toml, encoding="utf-8").read()
    except OSError:
        return None, None, "no velocity.toml"
    mode = sfile = old = None
    try:
        import tomllib
        doc = tomllib.loads(text)
        mode = doc.get("player-info-forwarding-mode")
        sfile = doc.get("forwarding-secret-file")
        old = doc.get("forwarding-secret")
    except ImportError:
        for key in ("player-info-forwarding-mode", "forwarding-secret-file", "forwarding-secret"):
            m = re.search(r'^\s*%s\s*=\s*"((?:[^"\\]|\\.)*)"' % re.escape(key), text, re.M)
            val = m.group(1) if m else None
            if key == "player-info-forwarding-mode":
                mode = val
            elif key == "forwarding-secret-file":
                sfile = val
            else:
                old = val
    except Exception as e:
        return None, None, "velocity.toml does not parse: %s" % str(e).splitlines()[0]
    if sfile is None and old:
        return mode, None, "velocity.toml keeps the secret itself (forwarding-secret), not in a file"
    sfile = sfile or "forwarding.secret"
    return mode, os.path.join(px, sfile), None


def read_proxy_secret(path):
    # Velocity: String.join("", Files.readAllLines(path))
    return "".join(open(path, encoding="utf-8").read().splitlines())


def proxy_look(px, pid=None):
    mode, path, err = proxy_conf(px)
    if err:
        say("!!", err)
        return 1
    if (mode or "").lower() != "modern":
        say("!! player-info-forwarding-mode is '%s', not modern" % mode)
        return 1
    if not os.path.isfile(path):
        say("!! the secret file velocity.toml names is not there")
        return 1
    if pid:
        try:
            env = open("/proc/%s/environ" % pid, "rb").read().split(b"\0")
            if any(e.startswith(b"VELOCITY_FORWARDING_SECRET=") and len(e) > 27 for e in env):
                say("!! the running proxy takes its secret from VELOCITY_FORWARDING_SECRET, not from the file")
                return 1
        except OSError:
            say("!! the running proxy's environment could not be read")
            return 1
    say("OK modern forwarding, secret file %s%s" % (os.path.relpath(path, px),
                                                    "" if read_proxy_secret(path) else " (empty today)"))
    return 0


def proxy_patch(px, secret_file, keep_dir):
    try:
        new = new_secret(secret_file)
    except (OSError, ValueError) as e:
        say("!!", e)
        return 1
    mode, path, err = proxy_conf(px)
    if err or not os.path.isfile(path or ""):
        say("!!", err or "the secret file velocity.toml names is not there")
        return 1
    if read_proxy_secret(path) == new:
        say("ALREADY the new secret")
        return 0
    rel = os.path.relpath(path, px)
    if not keep(path, keep_dir, rel):
        say("!! no copy of the secret file could be made - not written")
        return 1
    write_like(path, new, path)
    if read_proxy_secret(path) != new:
        say("!! read back: the proxy's secret file does not hold the new secret")
        return 1
    say("DONE new secret in", rel)
    return 0


# ------------------------------------------------------------------ all places
def places(px, pairs):
    out = []
    mode, path, err = proxy_conf(px)
    if err or not path or not os.path.isfile(path):
        out.append(("proxy", None, err or "no secret file"))
    else:
        out.append(("proxy", read_proxy_secret(path), None))
    for pair in pairs:
        alias, d = pair.split("=", 1)
        try:
            out.append((alias, backend_secret(d), None))
        except (OSError, ValueError, UnicodeDecodeError) as e:
            out.append((alias, None, str(e)))
    return out


def same(px, pairs):
    got = places(px, pairs)
    bad = [(a, e) for a, v, e in got if e or not v]
    if bad:
        say("!! no secret readable at:", ", ".join("%s (%s)" % (a, e or "empty") for a, e in bad))
        return 1
    groups = {}
    for a, v, e in got:
        groups.setdefault(v, []).append(a)
    if len(groups) == 1:
        say("OK today the same secret in %d of %d places" % (len(got), len(got)))
        return 0
    say("!! today %d different secrets: %s" % (len(groups), " | ".join("+".join(g) for g in groups.values())))
    return 1


def proxy_servers(px):
    """{name: "host:port"} of velocity.toml's [servers] (without try)"""
    text = open(os.path.join(px, "velocity.toml"), encoding="utf-8").read()
    try:
        import tomllib
        table = tomllib.loads(text).get("servers", {})
        return {k: v for k, v in table.items() if k != "try" and isinstance(v, str)}
    except ImportError:
        out, inside = {}, False
        for line in text.splitlines():
            s = line.strip()
            if s.startswith("["):
                inside = s == "[servers]"
                continue
            m = re.match(r'^"?([A-Za-z0-9_.-]+)"?\s*=\s*"([^"]+)"', s)
            if inside and m and m.group(1) != "try":
                out[m.group(1)] = m.group(2)
        return out


def server_port(d):
    try:
        for line in open(os.path.join(d, "server.properties"), encoding="utf-8", errors="replace"):
            if line.startswith("server-port="):
                return line.split("=", 1)[1].strip()
    except OSError:
        pass
    return None


def servers(px, pairs):
    """every server the proxy forwards to must be one of the round's backends (else it would keep the old secret
    and the proxy could not reach it any more); a listed one that does not run is only noted. Prints names only."""
    import socket
    listed = proxy_servers(px)
    ports = {}
    for pair in pairs:
        alias, d = pair.split("=", 1)
        p = server_port(d)
        if p:
            ports[p] = alias
    ours, idle, foreign = [], [], []
    for name, addr in sorted(listed.items()):
        host, _, port = addr.rpartition(":")
        if port in ports:
            ours.append("%s=%s" % (name, ports[port]))
            continue
        try:
            with socket.create_connection((host.strip("[]") or "127.0.0.1", int(port)), timeout=2):
                foreign.append(name)
        except (OSError, ValueError):
            idle.append(name)
    unlisted = sorted(set(ports.values()) - {o.split("=", 1)[1] for o in ours})
    for name in idle:
        say("note: %s is listed in velocity.toml but does not run" % name)
    if unlisted:
        say("note: not in velocity.toml's servers: %s" % ", ".join(unlisted))
    if foreign:
        say("!! the proxy also forwards to %s, which runs and is not part of this round (it would keep the old "
            "secret and become unreachable)" % ", ".join(foreign))
        return 1
    say("OK every running server the proxy forwards to is one of this round's (%d: %s)" % (len(ours), ", ".join(ours)))
    return 0


def match(secret_file, px, pairs):
    try:
        new = new_secret(secret_file)
    except (OSError, ValueError) as e:
        say("!!", e)
        return 1
    got = places(px, pairs)
    off = [a for a, v, e in got if v != new]
    if off:
        say("!! match %d/%d (not the new secret: %s)" % (len(got) - len(off), len(got), ", ".join(off)))
        return 1
    say("match %d/%d" % (len(got), len(got)))
    return 0


def gen(path):
    if os.path.exists(path):
        try:
            new_secret(path)
            say("ALREADY a new secret was made before (kept)")
            return 0
        except (OSError, ValueError):
            say("!! a file is in the way of the new secret")
            return 1
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "w", encoding="ascii") as f:
        f.write(secrets.token_urlsafe(32))
    new_secret(path)
    say("DONE a new secret (kept beside the backups, never printed)")
    return 0


def main(argv):
    try:
        if len(argv) == 2 and argv[0] == "gen":
            return gen(argv[1])
        if len(argv) in (2, 3) and argv[0] == "proxy-look":
            return proxy_look(argv[1], argv[2] if len(argv) == 3 else None)
        if len(argv) == 2 and argv[0] == "backend-look":
            return backend_look(argv[1])
        if len(argv) >= 2 and argv[0] == "same":
            return same(argv[1], argv[2:])
        if len(argv) >= 2 and argv[0] == "servers":
            return servers(argv[1], argv[2:])
        if len(argv) == 4 and argv[0] == "proxy-patch":
            return proxy_patch(argv[1], argv[2], argv[3])
        if len(argv) == 4 and argv[0] == "backend-patch":
            return backend_patch(argv[1], argv[2], argv[3])
        if len(argv) >= 3 and argv[0] == "match":
            return match(argv[1], argv[2], argv[3:])
    except Exception as e:  # never a traceback that could quote a file
        say("!! %s: %s" % (type(e).__name__, str(e).splitlines()[0][:120] if str(e) else ""))
        return 1
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
