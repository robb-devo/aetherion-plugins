#!/usr/bin/env python3
"""Seals the private cockpit lists (cockpit.json) for the panel server: AES-256-GCM, key wrapped with RSA-OAEP(SHA-256)
for the server's public key. The result may be committed to the public repo; only the server's private key opens it.

    python3 tools/cockpit-seal.py cockpit.json [cockpit/cockpit.sealed] [cockpit/cockpit-pub.pem]
"""
import base64, json, os, sys
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

src = sys.argv[1]
out = sys.argv[2] if len(sys.argv) > 2 else "AetherionHelm/cockpit/cockpit.sealed"
pub = sys.argv[3] if len(sys.argv) > 3 else "AetherionHelm/cockpit/cockpit-pub.pem"
data = open(src, "rb").read()
json.loads(data)  # refuse anything that is not JSON
key = serialization.load_pem_public_key(open(pub, "rb").read())
aes, iv = AESGCM.generate_key(256), os.urandom(12)
b = lambda x: base64.b64encode(x).decode()
sealed = {
    "v": 1,
    "k": b(key.encrypt(aes, padding.OAEP(mgf=padding.MGF1(hashes.SHA256()), algorithm=hashes.SHA256(), label=None))),
    "iv": b(iv),
    "ct": b(AESGCM(aes).encrypt(iv, data, None)),
}
open(out, "w").write(json.dumps(sealed))
print(f"sealed {len(data)} bytes -> {out}")
