#!/bin/bash
# prep.sh [--go]: the ONE call after the upload (round deeppolish). The PC copies this folder (with jars/, jars.sha256,
# served.zip, pack.path and live.sha1) to staging/deeppolish.up-<time>; this moves it to staging/deeppolish, checks it,
# looks for a pending wipe and runs the dry run (stage.sh -> go.sh --dry: the jars against jars.sha256 and this round's
# marks, every server's live jars against the recent rounds' and the new ones, the one Dungeons config line, the served
# pack). Without --go nothing on a server changes; with --go and a clean dry run stage.sh starts go.sh and follows it.
# Hashes come only from files (never typed).
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/deeppolish
sed -i 's/\r//' "$UP"/*.sh "$UP"/*.py "$UP"/*.txt "$UP"/*.json "$UP/SHA256SUMS"
if [ -e "$DEST" ]; then
  [ -e "$DEST/go.log" ] && { echo "PREP: $DEST has a go.log (the round ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without go.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
[ -f jars.sha256 ] && sed -i 's/\r//' jars.sha256
sha256sum -c --quiet SHA256SUMS || { echo "PREP: bundle files damaged (SHA256SUMS)"; exit 1; }
. "$DEST/lib.sh"
flags=""
for a in $ORDER hub; do
  d=$(dir_of "$a"); [ -n "$d" ] || continue
  [ -e "$d/plugins/AetherionCore/pending-beta-wipe" ] && flags="$flags $a"
done
root=$(dirname "$(dirname "$(dir_of mmot)")")
[ -d "$root" ] && [ "$root" != / ] && n=$(find "$root" -maxdepth 3 -name pending-beta-wipe 2>/dev/null | grep -c .) && [ "$n" != 0 ] && flags="$flags shared($n)"
[ -n "$flags" ] && { echo "PREP: a pending-beta-wipe flag lies at:$flags - stop (the next start would wipe all player data)"; exit 1; }
echo "PREP: bundle ok, no wipe flag"
exec bash "$DEST/stage.sh" "$@"
