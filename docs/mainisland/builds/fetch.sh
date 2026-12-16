#!/bin/bash
# Runs IN THE CLOUD SESSION. Fetches every builds ref that push.sh pushed (or the named one) and unpacks it.
#   bash docs/mainisland/builds/fetch.sh [ref] [private key] [out dir]
# Default out dir: /mnt/project-files/mainisland/builds (private, lasts). Never commit what comes out.
set -eu
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
cd "$ROOT"
REF=${1:-}
KEY=${2:-/mnt/project-files/mainisland/survey-key.pem}
OUT=${3:-/mnt/project-files/mainisland/builds}
[ -f "$KEY" ] || { echo "no private key at $KEY"; exit 1; }
if [ -z "$REF" ]; then
  REFS=$(git ls-remote origin 'refs/mainisland/builds-*' | awk '{print $2}' | sort)
  [ -n "$REFS" ] || { echo "no builds pushed yet"; exit 1; }
else
  REFS=$REF
fi
mkdir -p "$OUT"
for R in $REFS; do
  git fetch -q -f origin "$R:$R"
  WORK=$(mktemp -d)
  git archive "$R" | tar -x -C "$WORK"
  openssl pkeyutl -decrypt -inkey "$KEY" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.enc" -out "$WORK/key.txt"
  cat "$WORK"/builds.tgz.enc.part-* > "$WORK/builds.tgz.enc"
  openssl enc -d -aes-256-cbc -pbkdf2 -iter 100000 -in "$WORK/builds.tgz.enc" -out "$WORK/builds.tgz" -kfile "$WORK/key.txt"
  tar -xzf "$WORK/builds.tgz" -C "$OUT"
  rm -rf "$WORK"
  echo "builds $R -> $OUT"
done
