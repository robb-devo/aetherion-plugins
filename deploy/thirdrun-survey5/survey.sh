#!/bin/bash
# Third-run follow-up 5 (2026-12-05): read-only. The hub's axis block by block (for the moon gate at five wide), every
# placed thing near it, ProtocolLib on the hub, and what the logs say since round thirdrun2 (Surveyor's table, proof
# lines). Changes nothing.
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
  echo "SURVEY5 thirdrun $(date -u +%FT%TZ)"
  HUB=$(dir_of hub); MMOR=$(dir_of mmor)
  echo "== plugins (jar names) hub:"
  ls "$HUB/plugins" | grep -i '\.jar$' | tr '\n' ' '; echo
  echo "== ProtocolLib jars:"
  for a in hub mmor mmot; do
    d=$(dir_of "$a")
    for j in "$d"/plugins/*.jar; do
      case "$(basename "$j" | tr 'A-Z' 'a-z')" in protocollib*) echo "  $a: $(basename "$j") $(stat -c %s "$j") bytes sha256 $(sha256sum < "$j" | cut -c1-12)";; esac
    done
  done
  echo "== server version (version_history.json) hub / mmor:"
  for a in hub mmor; do d=$(dir_of "$a"); echo "  $a: $(tr -d '\n' < "$d/version_history.json" 2>/dev/null | cut -c1-200)"; done
  echo "== log lines since the last start"
  for a in mmor mmot mmoi mmod mmoc mmom hub; do
    d=$(dir_of "$a"); L="$d/logs/latest.log"
    n=$(grep -n 'Starting minecraft server version' "$L" | tail -1 | cut -d: -f1); n=${n:-1}
    echo "-- $a (last start at line $n of $(wc -l < "$L"))"
    tail -n +"$n" "$L" | grep -aE "Surveyor's table|\[Proof\]|chat is for people|ProtocolLib" | cut -c1-230 | head -60 | sed 's/^/    /'
  done
  python3 "$ST/survey5.py" hub "$HUB"
  echo "SURVEY5 END"
} 2>&1 | san
