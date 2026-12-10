#!/bin/bash
# prep.sh [--go]: the ONE call after the upload. The PC copies this folder (with served.zip, live.sha1, pack.path)
# to staging/armourpixel.up-<time>; this moves it to staging/armourpixel, checks it and runs the dry run
# (stage.sh). Without --go nothing changes; with --go and a clean dry run stage.sh starts go.sh and follows it.
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/armourpixel
sed -i 's/\r//' "$UP"/*.sh "$UP"/*.py "$UP/SHA256SUMS" "$UP/expected.sha256"
if [ -e "$DEST" ]; then
  [ -e "$DEST/go.log" ] && { echo "PREP: $DEST has a go.log (the round ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without go.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
for f in live.sha1 pack.path; do [ -f "$f" ] && sed -i 's/\r//' "$f"; done
sha256sum -c --quiet SHA256SUMS || { echo "PREP: bundle files damaged (SHA256SUMS)"; exit 1; }
echo "PREP: bundle ok"
exec bash "$DEST/stage.sh" "$@"
