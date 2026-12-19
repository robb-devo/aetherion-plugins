#!/usr/bin/env python3
"""rcon_dir.py <server dir> <command>: one RCON command to the server in <server dir>, port and password read from its
server.properties (for servers the ops tool ae-rcon.py does not know by name: the Deep's floor servers).
Prints the answer's first line, or "rcon: <why not>". Standard library only; nothing secret is printed."""
import re
import socket
import struct
import sys


def props(path):
    out = {}
    for line in open(path, encoding="utf-8", errors="replace"):
        if "=" in line and not line.startswith("#"):
            k, v = line.rstrip("\r\n").split("=", 1)
            out[k.strip()] = v
    return out


def pkt(i, t, body):
    b = struct.pack("<ii", i, t) + body.encode("utf-8") + b"\x00\x00"
    return struct.pack("<i", len(b)) + b


def read(s):
    h = b""
    while len(h) < 4:
        d = s.recv(4 - len(h))
        if not d:
            raise OSError("closed")
        h += d
    n = struct.unpack("<i", h)[0]
    b = b""
    while len(b) < n:
        d = s.recv(n - len(b))
        if not d:
            raise OSError("closed")
        b += d
    return struct.unpack("<ii", b[:8]), b[8:-2].decode("utf-8", "replace")


def main():
    try:
        p = props(sys.argv[1].rstrip("/") + "/server.properties")
        if p.get("enable-rcon", "false") != "true" or not p.get("rcon.password"):
            print("rcon: not enabled here")
            return
        s = socket.create_connection(("127.0.0.1", int(p.get("rcon.port", "25575"))), timeout=8)
        s.sendall(pkt(1, 3, p["rcon.password"]))
        (rid, _), _ = read(s)
        if rid == -1:
            print("rcon: login refused")
            return
        s.sendall(pkt(2, 2, sys.argv[2]))
        _, body = read(s)
        print((re.sub(r"\u00a7.", "", body).splitlines() or ["ok"])[0][:80])
    except (OSError, ValueError, KeyError) as e:
        print("rcon: %s" % e.__class__.__name__)


main()
