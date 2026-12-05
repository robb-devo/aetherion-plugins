#!/bin/bash
# Third-run follow-up 6 (2026-12-05): read-only. The hub's middle complex in full (moon, gate, bridge, stairs) for the gate at five wide,
# the hub's NPC and prop files, and the blocks round the Surveyor on mmo-r. Changes nothing.
set -u
ST=$(cd "$(dirname "$0")" && pwd)
. /root/aetherion-ops/ae-lib.sh
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
san() {
  grep -viE 'password|passwd|secret|token|webhook|api[-_]?key|jdbc|mysql|redis' |
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g; s#logged in with entity id.*#logged in#'
}
{
  echo "SURVEY6 thirdrun $(date -u +%FT%TZ)"
  HUB=$(dir_of hub); MMOR=$(dir_of mmor)
  echo "== hub plugin folders:"; ls "$HUB/plugins" | tr '\n' ' '; echo
  python3 "$ST/survey6.py" mmor "$MMOR"
  python3 "$ST/survey6.py" hub "$HUB"
  echo "SURVEY6 END"
} 2>&1 | san
