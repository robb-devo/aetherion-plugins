#!/bin/bash
# Undo the private island round of 2026-12-01 by hand (go.sh does it on its own when Guilds does not come up right).
#   rollback.sh          the old Guilds jar back on mmo-i, one restart; island progress made since stays
#   rollback.sh --data   the same, and plugins/AetherionGuilds as it was at the swap: everything since is lost (the
#                        newer folder is kept as guilds-data-after.tgz in the backup)
# Without --data two things of this round would outlive the jar, so they are handled here:
#  - broker parts still waiting for room in a bag ("owed:" in an island file): the old jar drops them on its first
#    save. They are listed in the backup (owed-at-rollback.txt) to hand out by hand: kit:/spare:<GOOD> = 1 Quarry Core
#    and 8 Compressed <GOOD>, core:N = N Quarry Cores, quarry:<GOOD> = that quarry.
#  - the cleared starter templates: the old jar keeps whatever lies in templates/, so an untouched cleared one is
#    removed and the old jar extracts its own (with the hut, tent and boat its texts describe) on start.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
case "${1:-}" in "" | --data) ;; *) echo "usage: rollback.sh [--data]"; exit 2 ;; esac
[ -d "$BK" ] || { echo "nothing of this round on $SRV ($BK missing)"; exit 1; }
echo "=== $SRV stop $(date +%T)"
stop_srv || { echo "!! $SRV is still running - nothing changed"; exit 1; }
jar_restore || exit 1
if [ "${1:-}" = --data ]; then
  data_restore
else
  isl="$D/plugins/AetherionGuilds/islands"
  owed=$(grep -l '^[[:space:]]*owed:' "$isl"/*.yml 2>/dev/null | wc -l)
  if [ "$owed" -gt 0 ]; then
    grep -H -A4 '^[[:space:]]*owed:' "$isl"/*.yml > "$BK/owed-at-rollback.txt" 2>/dev/null
    echo "!! $owed island(s) had broker parts waiting: hand them out by hand (list: $BK/owed-at-rollback.txt)"
  else
    echo "owed: none waiting"
  fi
  for id in $STARTERS; do
    f="$D/plugins/AetherionGuilds/templates/$id.schem"
    if [ -f "$f" ] && [ "$(starter_sum "$f")" = "$(bundled_sum "$ST/jars/$JAR" "$id")" ]; then
      rm -f "$f" && echo "starter $id: the cleared one removed, the old jar extracts its own"
    else
      echo "starter $id: left as it is"
    fi
  done
fi
s=$(snap "$D")
echo "=== $SRV start $(date +%T)"
start_srv || echo "!! no $SRV java after the start"
if wait_boot "$D" $s 300; then echo "$SRV Done $(date +%T)"; else echo "!! $SRV: no Done within 300 s"; fi
echo "$SRV java=$(java_of "$D" || echo NONE)"
echo "ROLLBACK DONE $(date +%T)"
