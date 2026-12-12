#!/bin/bash
# prep.sh [--go]: the ONE call after the upload. The PC copies this folder (with jars/, jars.sha256, served.zip,
# pack.path and live.sha1) to staging/farmisle.up-<time>; this moves it to staging/farmisle, checks it, looks
# for a pending wipe and runs the dry run (stage.sh -> go.sh --dry: the jars against jars.sha256 and this round's
# marks, the served pack against the live one, every server's jars, the isle's cut against mmo-r's world). Without --go nothing on a server changes; with
# --go and a clean dry run stage.sh starts go.sh and follows it. Hashes come only from files (never typed).
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/farmisle
sed -i 's/\r//' "$UP"/*.sh "$UP"/*.py "$UP"/*.json "$UP/expected.sha256" "$UP/SHA256SUMS" \
  "$UP"/farm/*.py "$UP"/farm/*.yml "$UP"/farm/stage/*.py "$UP"/farm/stage/*.json
if [ -e "$DEST" ]; then
  [ -e "$DEST/go.log" ] && { echo "PREP: $DEST has a go.log (the round ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without go.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
for f in jars.sha256 pack.path live.sha1; do [ -f "$f" ] && sed -i 's/\r//' "$f"; done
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
