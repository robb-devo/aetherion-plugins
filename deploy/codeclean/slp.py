#!/usr/bin/env python3
"""What the server list shows: one status ping to the proxy on this host (the port from velocity.toml's bind).

  python3 slp.py <proxy dir> <new server-icon.png> [<old server-icon.png>]

Prints one line: "server list: answers, icon new|old|other|none, MOTD first line brass|lavender|other", or "!! ...".
Velocity reads server-icon.png at its start and sends it again as a PNG of its own (ImageIO), so the icon is held
against the new and the old file by its pixels, not by its bytes. Never prints the address, the port or the text of
the MOTD.
"""
import base64
import json
import os
import re
import socket
import struct
import sys
import time
import zlib


def varint(n):
    out = b""
    while True:
        b = n & 0x7F
        n >>= 7
        out += bytes([b | (0x80 if n else 0)])
        if not n:
            return out


def read_varint(sock):
    n = shift = 0
    while True:
        b = sock.recv(1)
        if not b:
            raise OSError("closed")
        n |= (b[0] & 0x7F) << shift
        if not b[0] & 0x80:
            return n
        shift += 7
        if shift > 35:
            raise OSError("bad varint")


def recv_exact(sock, n):
    data = b""
    while len(data) < n:
        chunk = sock.recv(n - len(data))
        if not chunk:
            raise OSError("closed")
        data += chunk
    return data


def ping(host, port):
    with socket.create_connection((host, port), timeout=5) as s:
        addr = host.encode()
        hs = varint(0) + varint(767) + varint(len(addr)) + addr + struct.pack(">H", port) + varint(1)
        s.sendall(varint(len(hs)) + hs)
        s.sendall(varint(1) + varint(0))
        read_varint(s)
        if read_varint(s) != 0:
            raise OSError("not a status answer")
        size = read_varint(s)
        return json.loads(recv_exact(s, size).decode("utf-8"))


def png_rgba(data):
    """(width, height, [(r, g, b, a), ...]) of a non-interlaced PNG, or None"""
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    pos, ihdr, plte, trns, idat = 8, None, b"", None, []
    while pos + 8 <= len(data):
        n, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + n]
        pos += 12 + n
        if kind == b"IHDR":
            ihdr = struct.unpack(">IIBBBBB", body)
        elif kind == b"PLTE":
            plte = body
        elif kind == b"tRNS":
            trns = body
        elif kind == b"IDAT":
            idat.append(body)
        elif kind == b"IEND":
            break
    if not ihdr:
        return None
    w, h, depth, ctype, _, _, interlace = ihdr
    chans = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}.get(ctype)
    if chans is None or interlace or depth not in (1, 2, 4, 8, 16):
        return None
    bits = chans * depth
    stride = (w * bits + 7) // 8
    bpp = max(1, bits // 8)
    raw = zlib.decompress(b"".join(idat))
    prev = bytearray(stride)
    top = (1 << depth) - 1
    out = []
    i = 0
    for _ in range(h):
        f = raw[i]
        line = bytearray(raw[i + 1:i + 1 + stride])
        i += 1 + stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1:
                line[x] = (line[x] + a) & 255
            elif f == 2:
                line[x] = (line[x] + b) & 255
            elif f == 3:
                line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        prev = line
        if depth == 8:
            s = list(line)
        elif depth == 16:
            s = [line[k] for k in range(0, len(line), 2)]
        else:
            s = [(byte >> sh) & top for byte in line for sh in range(8 - depth, -1, -depth)][:w * chans]
        for x in range(w):
            v = s[x * chans:(x + 1) * chans]
            if ctype == 3:
                k = v[0]
                rgb = tuple(plte[3 * k:3 * k + 3]) if 3 * k + 3 <= len(plte) else (0, 0, 0)
                alpha = trns[k] if trns and k < len(trns) else 255
                out.append(rgb + (alpha,))
                continue
            if depth < 8:
                v = [x2 * 255 // top for x2 in v]
            if ctype == 0:
                g = v[0]
                out.append((g, g, g, 0 if trns and len(trns) >= 2 and g == trns[1] else 255))
            elif ctype == 4:
                out.append((v[0], v[0], v[0], v[1]))
            elif ctype == 2:
                hit = trns and len(trns) >= 6 and tuple(v) == (trns[1], trns[3], trns[5])
                out.append((v[0], v[1], v[2], 0 if hit else 255))
            else:
                out.append(tuple(v))
    return w, h, out


def same_picture(a, b):
    if not a or not b or a[:2] != b[:2]:
        return False
    for p, q in zip(a[2], b[2]):
        if p[3] == 0 and q[3] == 0:
            continue
        if max(abs(x - y) for x, y in zip(p, q)) > 3:
            return False
    return True


def main(px, icon_path, old_path=None):
    toml = open(os.path.join(px, "velocity.toml"), encoding="utf-8").read()
    m = re.search(r'^\s*bind\s*=\s*"([^"]*)"', toml, re.M)
    if not m or ":" not in m.group(1):
        print("!! no bind address in velocity.toml")
        return 1
    host, port = m.group(1).rsplit(":", 1)
    host = host.strip("[]")
    if host in ("", "0.0.0.0", "::"):
        host = "127.0.0.1"
    status, err = None, None
    for attempt in range(3):
        try:
            status = ping(host, int(port))
            break
        except (OSError, ValueError) as e:
            err = e
            time.sleep(2)
    if status is None:
        print("!! server list: no answer (%s)" % type(err).__name__)
        return 1
    fav = (status.get("favicon") or "").replace("\n", "")
    if not fav:
        icon = "none"
    else:
        try:
            got = png_rgba(base64.b64decode(fav.split(",", 1)[1]))
        except (ValueError, IndexError, zlib.error, struct.error):
            got = None
        new = png_rgba(open(icon_path, "rb").read())
        old = png_rgba(open(old_path, "rb").read()) if old_path and os.path.isfile(old_path) else None
        icon = "new" if same_picture(got, new) else "old" if same_picture(got, old) else "other"
    desc = json.dumps(status.get("description", "")).lower()
    if "f4d27a" in desc and "d9a441" in desc:
        motd = "brass"
    elif "c99bff" in desc or "cfc7e6" in desc or "8d7aa8" in desc:
        motd = "lavender"
    else:
        motd = "other"
    print("server list: answers, icon %s, MOTD first line %s" % (icon, motd))
    return 0


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        print(__doc__)
        sys.exit(2)
    sys.exit(main(*sys.argv[1:]))
