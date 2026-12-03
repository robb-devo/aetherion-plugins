#!/usr/bin/env python3
"""Server list ping (no login, no account): is the server reachable from outside, and which version does it announce?"""
import json, socket, struct, sys

def varint(n):
    out = b""
    while True:
        b = n & 0x7F; n >>= 7
        out += bytes([b | (0x80 if n else 0)])
        if not n:
            return out

def read_varint(s):
    n = 0
    for i in range(5):
        b = s.recv(1)[0]
        n |= (b & 0x7F) << (7 * i)
        if not b & 0x80:
            return n
    raise IOError("bad varint")

host = sys.argv[1]; port = int(sys.argv[2]) if len(sys.argv) > 2 else 25565
s = socket.create_connection((host, port), timeout=15)
h = b"\x00" + varint(767) + varint(len(host)) + host.encode() + struct.pack(">H", port) + varint(1)
s.sendall(varint(len(h)) + h + b"\x01\x00")
read_varint(s); read_varint(s)
n = read_varint(s); data = b""
while len(data) < n:
    data += s.recv(n - len(data))
j = json.loads(data)
motd = j.get("description")
if isinstance(motd, dict):
    motd = motd.get("text") or json.dumps(motd)[:120]
print(f"server answers: version {j['version']['name']!r} protocol {j['version']['protocol']}, "
      f"players {j['players']['online']}/{j['players']['max']}, motd {str(motd)[:80]!r}")
print(f"::notice title=server ping::{host} answers, version {j['version']['name']}, protocol {j['version']['protocol']}")
