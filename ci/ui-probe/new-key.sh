#!/bin/bash
# Makes the key pair for the UI probe's output (Git Bash on Windows - Git for Windows ships openssl - or Linux).
# The private key stays on this machine and is NEVER committed; the public key replaces ci/ui-probe/out-key.pub, which
# is committed so the next [probe] run encrypts for it. An existing private key is kept and only its public half written.
#   new-key.sh [private key, default ~/.uiprobe/key.pem]
set -eu
KEY=${1:-$HOME/.uiprobe/key.pem}
HERE=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$(dirname "$KEY")"
if [ -f "$KEY" ]; then
  echo "using the existing private key $KEY"
else
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$KEY"
  chmod 600 "$KEY" 2>/dev/null || true
fi
openssl pkey -in "$KEY" -pubout -out "$HERE/out-key.pub"
echo "public key: ci/ui-probe/out-key.pub (commit it); private key: $KEY (keep it, never commit it)"
