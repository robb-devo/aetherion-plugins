#!/bin/bash
# Third-run round (2026-12-05): a read-only look at the hub's moon gate and the mmo-r harbour chains.
# Changes nothing on the server. Run on the game host: bash survey.sh
set -u
ST=$(cd "$(dirname "$0")" && pwd)
. /root/aetherion-ops/ae-lib.sh
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
# what may leave the server in a report: no server ids, urls, addresses or ports
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}
HUB=$(dir_of hub)
MMOR=$(dir_of mmor)
[ -n "$HUB" ] && [ -n "$MMOR" ] || { echo "SURVEY: hub or mmor not resolved"; exit 1; }
{
  echo "SURVEY thirdrun $(date -u +%FT%TZ)"
  python3 "$ST/survey.py" hub "$HUB"
  python3 "$ST/survey.py" mmor "$MMOR"
  echo "== FancyNpcs cooldown switch per server"
  for a in mmot mmor mmoi mmod mmoc mmom hub; do
    d=$(dir_of "$a"); f="$d/plugins/FancyNpcs/config.yml"
    [ -f "$f" ] && echo "  $a: $(grep -E '^[a-z_]*cooldown[a-z_]*:' "$f" | tr '\n' ' ')" || echo "  $a: no FancyNpcs config"
  done
  echo "SURVEY END"
} 2>&1 | san
