#!/bin/bash
# Undo the private island round of 2026-12-01 by hand (go.sh does it on its own when Guilds does not come up right).
#   rollback.sh          the old Guilds jar back on mmo-i, one restart; island progress made since stays
#   rollback.sh --data   the same, and plugins/AetherionGuilds as it was at the swap: everything since is lost (the
#                        newer folder is kept as guilds-data-after.tgz in the backup)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
case "${1:-}" in "" | --data) ;; *) echo "usage: rollback.sh [--data]"; exit 2 ;; esac
[ -d "$BK" ] || { echo "nothing of this round on $SRV ($BK missing)"; exit 1; }
echo "=== $SRV stop $(date +%T)"
stop_srv || { echo "!! $SRV is still running - nothing changed"; exit 1; }
jar_restore || exit 1
[ "${1:-}" = --data ] && data_restore
s=$(snap "$D")
echo "=== $SRV start $(date +%T)"
start_srv || echo "!! no $SRV java after the start"
if wait_boot "$D" $s 300; then echo "$SRV Done $(date +%T)"; else echo "!! $SRV: no Done within 300 s"; fi
echo "$SRV java=$(java_of "$D" || echo NONE)"
echo "ROLLBACK DONE $(date +%T)"
