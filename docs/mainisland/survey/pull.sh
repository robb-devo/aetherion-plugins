#!/bin/bash
# Runs ON ROBB'S PC (Git Bash), started by a short Remote Control session. Reads the live main world and its configs
# with ONE ssh call (remote.sh), encrypts the bundle for the cloud session that holds the private key, and pushes it
# to a throwaway ref outside refs/heads (normal clones and the deploy clone never download it). Changes nothing on any
# server. Opens no window, starts no game.
#   bash docs/mainisland/survey/pull.sh <mmo-r server folder> [<mmo-d server folder>]
# The server folders and the ssh alias are in the private ops docs (aetherion-ops/docs); LV_SSH overrides the alias.
# Prints the ref at the end, e.g. refs/mainisland/survey-20261215T1200Z.
set -eu
MMOR=${1:?mmo-r server folder (see aetherion-ops/docs)}
MMOD=${2:-}
HOST=${LV_SSH:-aetherion-hetzner}
HERE=$(cd "$(dirname "$0")" && pwd)
REPO=$(cd "$HERE/../../.." && pwd)
KEYFILE="$HERE/key.pub"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

echo "reading the main world over ssh (one call) ..."
ssh "$HOST" bash -s -- "$MMOR" "$MMOD" < "$HERE/remote.sh" > "$WORK/survey.tgz"
SIZE=$(wc -c < "$WORK/survey.tgz")
[ "$SIZE" -gt 100000 ] || { echo "the bundle is only $SIZE bytes: the server side failed (see above)"; exit 1; }
tar tzf "$WORK/survey.tgz" > "$WORK/files.txt"
echo "bundle: $SIZE bytes, $(grep -c '\.mca$' "$WORK/files.txt") region files, $(grep -c '^plugins/' "$WORK/files.txt") config files"

KEY=$(openssl rand -hex 32)
openssl enc -aes-256-cbc -pbkdf2 -iter 100000 -salt -in "$WORK/survey.tgz" -out "$WORK/survey.tgz.enc" -pass "pass:$KEY"
printf '%s' "$KEY" > "$WORK/key.txt"
openssl pkeyutl -encrypt -pubin -inkey "$KEYFILE" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.txt" -out "$WORK/key.enc"
rm -f "$WORK/key.txt"

STAMP=$(date -u +%Y%m%dT%H%MZ)
REF="refs/mainisland/survey-$STAMP"
OUT="$WORK/out"
mkdir -p "$OUT"
cp "$WORK/key.enc" "$OUT/"
split -b 45m -d "$WORK/survey.tgz.enc" "$OUT/survey.tgz.enc.part-"
cp "$WORK/files.txt" "$OUT/files.txt"
URL=$(git -C "$REPO" remote get-url origin)
(
  cd "$OUT"
  git init -q
  git checkout -q --orphan out
  git add .
  git -c user.name="lullvane-survey" -c user.email="survey@localhost" commit -q -m "Main island survey $STAMP (encrypted)"
  for try in 1 2 3; do
    if git push -q -f "$URL" "HEAD:$REF"; then exit 0; fi
    sleep $((try * 15))
  done
  exit 1
)
echo "pushed: $REF"
