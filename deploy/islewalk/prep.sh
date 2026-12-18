#!/bin/bash
# prep.sh [--go]: the ONE call after the upload (round islewalk). The PC copies this folder (with jars/, jars.sha256,
# served.zip, pack.path, live.sha1 and the island's delta stage as stage.tar.gz) to staging/islewalk.up-<time>; this
# moves it to staging/islewalk, checks it, unpacks the stage (its sha256 must be the one in stage.sha256), looks for a
# pending wipe and runs the dry run (stage.sh -> go.sh --dry: the jars against jars.sha256 and this round's marks,
# every server's live jars against the recent rounds' and the new ones, the graft's own dry run on mmo-r's world, who
# would wake up in a block, the served pack). Without --go nothing on a server changes; with --go
# and a clean dry run stage.sh starts go.sh and follows it. Hashes come only from files (never typed).
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/islewalk
sed -i 's/\r//' "$UP"/*.sh "$UP"/*.py "$UP"/*.txt "$UP"/*.json "$UP/SHA256SUMS" "$UP/stage.sha256" "$UP/stage.expect"
if [ -e "$DEST" ]; then
  [ -e "$DEST/go.log" ] && { echo "PREP: $DEST has a go.log (the round ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without go.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
[ -f jars.sha256 ] && sed -i 's/\r//' jars.sha256
sha256sum -c --quiet SHA256SUMS || { echo "PREP: bundle files damaged (SHA256SUMS)"; exit 1; }
[ -f stage.tar.gz ] || { echo "PREP: stage.tar.gz is missing (the island's stage from the PC)"; exit 1; }
sha256sum -c --quiet stage.sha256 || { echo "PREP: stage.tar.gz is not the round's stage (stage.sha256)"; exit 1; }
rm -rf stage
# the stage's files lie under stage/ in the tarball (round islewalk's does), or at its top: both go to stage/
if tar tzf stage.tar.gz | grep -q '^stage/'; then
  tar xzf stage.tar.gz --no-same-owner || { echo "PREP: stage.tar.gz could not be unpacked"; exit 1; }
else
  mkdir stage && tar xzf stage.tar.gz -C stage --no-same-owner || { echo "PREP: stage.tar.gz could not be unpacked"; exit 1; }
fi
[ -f stage/manifest.json ] && [ -f stage/graft.py ] && [ -d stage/region ] || { echo "PREP: the stage has no manifest, graft.py or region/"; exit 1; }
# round islewalk: the stage brings island.json (the notice board, the casino's machines, the herds, the hidden chests)
[ -f stage/island.json ] && [ -f stage/decor.json ] && [ -f stage/scenes.json ] || { echo "PREP: the stage has no island.json, decor.json or scenes.json"; exit 1; }
echo "PREP: stage ok ($(ls stage/region | grep -c '\.mca$') region files, island.json, $(du -sh stage | cut -f1))"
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
