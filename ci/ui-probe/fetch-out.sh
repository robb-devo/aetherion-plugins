#!/bin/bash
# Fetches and opens the UI probe's output of one commit: the encrypted ref refs/ui-out/<sha12> that publish-out.sh
# pushes (or its fallback branch ci/ui-out/<sha12>). Needs the private key whose public half was in
# ci/ui-probe/out-key.pub when that commit ran (new-key.sh). Git Bash on Windows or Linux.
#   fetch-out.sh <commit sha, 12+ characters> [private key, default ~/.uiprobe/key.pem] [out dir]
# Result: <out dir>/build/ui-probe/ with frames/ (PNG per change + index.txt), probe.mp4, server.log, drive.log,
# client-latest.log, shader-lines.txt, errors.txt (only when something failed). Default out dir:
# build/ui-probe-out/<sha12> in the repo (build/ is ignored by git).
set -eu
SHA=${1:?commit sha (12 or more characters)}
SHA12=${SHA:0:12}
KEY=${2:-$HOME/.uiprobe/key.pem}
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
OUT=${3:-$ROOT/build/ui-probe-out/$SHA12}
[ -f "$KEY" ] || { echo "no private key at $KEY (ci/ui-probe/new-key.sh makes one)"; exit 1; }
cd "$ROOT"
LOCAL=refs/ui-out/$SHA12
if ! git fetch -q -f origin "refs/ui-out/$SHA12:$LOCAL" 2>/dev/null \
    && ! git fetch -q -f origin "refs/heads/ci/ui-out/$SHA12:$LOCAL" 2>/dev/null; then
  echo "no output for $SHA12 yet: the run is still going, failed before it could publish, or the commit message had no [probe]"
  exit 1
fi
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
git archive "$LOCAL" | tar -x -C "$WORK"
openssl pkeyutl -decrypt -inkey "$KEY" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.enc" -out "$WORK/key.txt"
cat "$WORK"/out.tgz.enc.part-* > "$WORK/out.tgz.enc"
openssl enc -d -aes-256-cbc -pbkdf2 -iter 100000 -in "$WORK/out.tgz.enc" -out "$WORK/out.tgz" -pass "file:$WORK/key.txt"
mkdir -p "$OUT"
tar -xzf "$WORK/out.tgz" -C "$OUT"
echo "run: $(cat "$WORK/RUN")"
echo "output: $OUT/build/ui-probe"
[ -f "$OUT/build/ui-probe/errors.txt" ] && { echo "errors:"; cat "$OUT/build/ui-probe/errors.txt"; }
exit 0
