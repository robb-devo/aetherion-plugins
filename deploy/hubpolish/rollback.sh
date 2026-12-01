#!/bin/bash
# Undo the hub polish round of 2026-12-01 by hand (go.sh does the same on its own when something does not come up).
#   rollback.sh --hub      the hub's old AetherionPit jar, TAB config.yml + groups.yml, Core config.yml back, the hub
#                          music data pack out of the world, one restart
#   rollback.sh --pack     the served pack from before this round back (the proxy hands it out within a minute)
#   rollback.sh --proxy    the proxy's old AetherionProxy jar back, one proxy restart (disconnects everyone online)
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
  --pack)
    [ -d "$BK/pack" ] || { echo "nothing of this round on the pack ($BK/pack missing)"; exit 1; }
    echo "=== pack back $(date +%T)"
    s=$(snap "$PX")
    pack_restore || exit 1
    want=$(sha1_of "$(pack_file)")
    # only what the proxy logged since the swap counts (its log names the old sha1 from before this round, too)
    for i in $(seq 1 25); do boot_log "$PX" $s | grep -q "sha1 $want" && break; sleep 3; done
    if boot_log "$PX" $s | grep -q "sha1 $want"; then echo "the proxy hands out the old pack again"; else echo "!! the proxy has not logged the old pack's sha1 within 75 s"; fi
    ;;
  --proxy)
    [ -d "$BK/proxy" ] || { echo "nothing of this round on the proxy ($BK/proxy missing)"; exit 1; }
    echo "=== proxy stop $(date +%T)"
    stop_proxy || { echo "!! the proxy is still running - nothing changed"; exit 1; }
    proxy_restore || exit 1
    if proxy_up 'Done ('; then echo "proxy up $(date +%T)"; else echo "!! proxy: no Done within 90 s"; fi
    proxy_lines
    ;;
  *) echo "usage: rollback.sh --hub | --pack | --proxy"; exit 2 ;;
esac
echo "ROLLBACK DONE $(date +%T)"
