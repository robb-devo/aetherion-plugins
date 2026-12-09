#!/bin/bash
# prepvia.sh [--go]: the ONE call after the upload (the PC copies this folder to staging/lastpolishvia.up-<time>).
# Moves it to staging/lastpolishvia, checks it, runs via.sh --dry; with --go and a clean look it starts via.sh in the
# background (via.log) and follows it to "VIA END" (at most about 12 minutes).
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/lastpolishvia
sed -i 's/\r//' "$UP"/*.sh "$UP/SHA256SUMS"
if [ -e "$DEST" ]; then
  [ -e "$DEST/via.log" ] && { echo "PREP: $DEST has a via.log (the step ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without via.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
sha256sum -c --quiet SHA256SUMS || { echo "PREP: bundle files damaged (SHA256SUMS)"; exit 1; }
. "$DEST/lib.sh"
echo "PREP: bundle ok"
bash "$DEST/via.sh" --dry 2>&1 | san
[ "${PIPESTATUS[0]}" = 0 ] || { echo "PREP: the look failed - nothing touched"; exit 1; }
[ "${1:-}" = --go ] || { echo "PREP: look only (no --go)"; exit 0; }
setsid bash "$DEST/via.sh" > "$DEST/via.log" 2>&1 < /dev/null &
end=$((SECONDS + 780))
sleep 2
while (( SECONDS < end )); do
  grep -q '^VIA END' "$DEST/via.log" 2>/dev/null && break
  pgrep -f "bash $DEST/via.sh" > /dev/null || break
  sleep 5
done
san < "$DEST/via.log"
grep -q '^VIA END' "$DEST/via.log" || echo "PREP: via.sh has not ended yet $(date +%T) - see $DEST/via.log"
