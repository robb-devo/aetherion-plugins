#!/bin/bash
# Runs IN THE CLOUD SESSION. Fetches the newest (or the named) survey ref that pull.sh pushed and opens it.
#   bash docs/mainisland/survey/fetch.sh [ref] [private key] [out dir]
# Default key: /mnt/project-files/mainisland/survey-key.pem (the project's private folder, never committed).
# Default out dir: build/mainisland-survey/ in the repo (build/ is ignored by git). Never commit what comes out:
# the region files are the bought map (its licence is for our server, not for a public repository).
set -eu
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$ROOT"
REF=${1:-}
KEY=${2:-/mnt/project-files/mainisland/survey-key.pem}
OUT=${3:-$ROOT/build/mainisland-survey}
[ -f "$KEY" ] || { echo "no private key at $KEY"; exit 1; }
if [ -z "$REF" ]; then
  REF=$(git ls-remote origin 'refs/mainisland/survey-*' | awk '{print $2}' | sort | tail -1)
  [ -n "$REF" ] || { echo "no survey pushed yet (pull.sh has not run on the PC)"; exit 1; }
fi
git fetch -q -f origin "$REF:$REF"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
git archive "$REF" | tar -x -C "$WORK"
openssl pkeyutl -decrypt -inkey "$KEY" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.enc" -out "$WORK/key.txt"
cat "$WORK"/survey.tgz.enc.part-* > "$WORK/survey.tgz.enc"
openssl enc -d -aes-256-cbc -pbkdf2 -iter 100000 -in "$WORK/survey.tgz.enc" -out "$WORK/survey.tgz" -kfile "$WORK/key.txt"
mkdir -p "$OUT"
tar -xzf "$WORK/survey.tgz" -C "$OUT"
echo "survey $REF -> $OUT"
cat "$OUT/info.txt" | head -20
