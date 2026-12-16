#!/bin/bash
# Runs ON ROBB'S PC (Git Bash). Packs a folder of downloaded builds, encrypts it for the cloud session that holds the
# private key (the survey's key.pub) and pushes it to a throwaway ref outside refs/heads. The files never enter a
# branch of this public repository. Opens no window.
#   bash docs/mainisland/builds/push.sh <folder with the downloads>
# Prints the ref at the end, e.g. refs/mainisland/builds-20261216T0400Z.
set -eu
SRC=${1:?folder with the downloaded builds}
HERE=$(cd "$(dirname "$0")" && pwd)
REPO=$(cd "$HERE/../../.." && pwd)
KEYFILE="$HERE/../survey/key.pub"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
tar -czf "$WORK/builds.tgz" -C "$SRC" .
tar tzf "$WORK/builds.tgz" > "$WORK/files.txt"
echo "bundle: $(wc -c < "$WORK/builds.tgz") bytes, $(grep -vc '/$' "$WORK/files.txt") files"
KEY=$(openssl rand -hex 32)
openssl enc -aes-256-cbc -pbkdf2 -iter 100000 -salt -in "$WORK/builds.tgz" -out "$WORK/builds.tgz.enc" -pass "pass:$KEY"
printf '%s' "$KEY" > "$WORK/key.txt"
openssl pkeyutl -encrypt -pubin -inkey "$KEYFILE" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.txt" -out "$WORK/key.enc"
rm -f "$WORK/key.txt"
STAMP=$(date -u +%Y%m%dT%H%MZ)
REF="refs/mainisland/builds-$STAMP"
OUT="$WORK/out"
mkdir -p "$OUT"
cp "$WORK/key.enc" "$OUT/"
split -b 45m -d "$WORK/builds.tgz.enc" "$OUT/builds.tgz.enc.part-"
URL=$(git -C "$REPO" remote get-url origin)
(
  cd "$OUT"
  git init -q
  git checkout -q --orphan out
  git add .
  git -c user.name="lullvane-builds" -c user.email="builds@localhost" commit -q -m "Main island builds $STAMP (encrypted)"
  for try in 1 2 3; do
    if git push -q -f "$URL" "HEAD:$REF"; then exit 0; fi
    sleep $((try * 15))
  done
  exit 1
)
echo "pushed: $REF"
