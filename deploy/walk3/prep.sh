#!/bin/bash
# prep.sh [--go]: the ONE call after the upload (round walk3). The PC copies this folder (with jars/, jars.sha256,
# served.zip, pack.path, live.sha1 and the island's stage patch as stage.patch.tar.xz) to staging/walk3.up-<time>; this
# moves it to staging/walk3, checks it, unpacks the stage (its sha256 must be the one in stage.sha256), looks for a
# pending wipe and runs the dry run (stage.sh -> go.sh --dry: the jars against jars.sha256 and this round's marks,
# every server's live jars against the recent rounds' and the new ones, the graft's own dry run on mmo-r's world, who
# would wake up in a block, the served pack). Without --go nothing on a server changes; with --go
# and a clean dry run stage.sh starts go.sh and follows it. Hashes come only from files (never typed).
set -u
UP=$(cd "$(dirname "$0")" && pwd)
DEST=$(dirname "$UP")/walk3
sed -i 's/\r//' "$UP"/*.sh "$UP"/*.py "$UP"/*.txt "$UP"/*.json "$UP/SHA256SUMS" "$UP/stage.sha256" "$UP/stage.expect"
if [ -e "$DEST" ]; then
  [ -e "$DEST/go.log" ] && { echo "PREP: $DEST has a go.log (the round ran before?) - stop"; exit 1; }
  mv "$DEST" "$DEST.old-$(date +%H%M%S)" && echo "PREP: an earlier staging without go.log moved aside"
fi
mv "$UP" "$DEST" || { echo "PREP: could not move the upload into place"; exit 1; }
cd "$DEST" || exit 1
[ -f jars.sha256 ] && sed -i 's/\r//' jars.sha256
sha256sum -c --quiet SHA256SUMS || { echo "PREP: bundle files damaged (SHA256SUMS)"; exit 1; }
[ -f stage.patch.tar.xz ] || { echo "PREP: stage.patch.tar.xz is missing (written on the PC from the brief)"; exit 1; }
sha256sum -c --quiet stage.sha256 || { echo "PREP: stage.patch.tar.xz is not the round's patch (stage.sha256)"; exit 1; }
rm -rf stage
# round walk3's stage = round walk2's stage on this host (staging/walk2/stage: the live island's 81-chunk delta, its
# tools, scenes.json, island.json) with the regions, manifest and the decor.json changes of the patch
BASE=$(dirname "$DEST")/walk2/stage
[ -f "$BASE/manifest.json" ] && [ -f "$BASE/graft.py" ] && [ -f "$BASE/decor.json" ] || { echo "PREP: round walk2's stage is not on this host ($BASE)"; exit 1; }
mkdir -p stage patch || exit 1
tar xJf stage.patch.tar.xz -C patch --no-same-owner || { echo "PREP: the patch could not be unpacked"; exit 1; }
cp -a "$BASE"/. stage/ || { echo "PREP: could not copy round walk2's stage"; exit 1; }
rm -rf stage/region && cp -a patch/region stage/region && cp patch/manifest.json stage/manifest.json || { echo "PREP: could not lay the patch's regions over the stage"; exit 1; }
( cd stage && patch -s -p0 decor.json < ../patch/decor.diff ) || { echo "PREP: the decor.json patch does not apply"; exit 1; }
rm -rf patch
[ -f stage/manifest.json ] && [ -f stage/graft.py ] && [ -d stage/region ] || { echo "PREP: the stage has no manifest, graft.py or region/"; exit 1; }
# the stage brings island.json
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
