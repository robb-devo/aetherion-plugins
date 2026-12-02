#!/bin/bash
# Undo the no-lanterns round of 2026-12-02 by hand (go.sh does the same on its own when the hub does not come up right):
# the hub's old AetherionPit jar back from backups/<this folder's name>/hub, one hub restart.
#   rollback.sh --hub
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
case "${1:-}" in
  --hub)
    [ -d "$BK/hub" ] || { echo "nothing of this round on the hub ($BK/hub missing)"; exit 1; }
    echo "=== hub stop $(date +%T)"
    stop_hub || { echo "!! the hub is still running - nothing changed"; exit 1; }
    hub_restore || exit 1
    s=$(snap "$HUB")
    echo "=== hub start $(date +%T)"
    start_server hub "$HUB" || echo "!! no hub java after the start"
    if wait_boot "$HUB" $s 180; then echo "hub Done $(date +%T)"; else echo "!! hub: no Done within 180 s"; fi
    echo "hub java=$(java_of "$HUB" || echo NONE)"
    ;;
  *) echo "usage: rollback.sh --hub"; exit 2 ;;
esac
echo "ROLLBACK DONE $(date +%T)"
