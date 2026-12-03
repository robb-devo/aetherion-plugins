#!/bin/bash
# rollback.sh: the isle's four region files from before the rework back (mmo-r waits WAIT minutes to be empty, then
# ae-stop's countdown; one restart). Anything built or changed on those regions since the rework is lost too.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
WAIT=${WAIT:-5}
D=$(dir_of $A); W=$(world_of "$D"); RD="$D/$W/region"
[ -n "$D" ] && [ -d "$RD" ] || { echo "!! mmor world not resolved"; exit 1; }
for r in $REGIONS; do [ -f "$BK/region/$r" ] || { echo "!! no backup $BK/region/$r"; exit 1; }; done
wait_empty $A "$WAIT" || echo "mmor has players ($(players $A)) - ae-stop's countdown"
echo "=== mmor stop $(date +%T)"
stop_server $A "$D" || { echo "!! mmor java still running - nothing put back"; exit 1; }
for r in $REGIONS; do cp -p "$BK/region/$r" "$RD/$r" && echo "  $r back ($(short "$RD/$r"))"; done
rm -f "${D:?}/${W:?}/${MARK:?}"
s=$(snap "$D")
start_server $A "$D" || echo "!! no java for mmor after the start"
if wait_boot "$D" $s 240; then echo "mmor up again $(date +%T)"; else echo "!! mmor: no Done ( within 240 s"; fi
