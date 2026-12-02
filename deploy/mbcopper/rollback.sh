#!/bin/bash
# Undo the copper round by hand (go.sh undoes a backend that does not come up right on its own).
#   bash rollback.sh --server <alias>   that backend's old jar, one restart; on mmo-t first the quarry's cells back
#                                       (while it still runs)
#   bash rollback.sh --all              every backend this round touched (mmo-t first)
#   bash rollback.sh --cells forward|back   only the quarry's cells on the running mmo-t (a retry)
# A restart waits for the backend to be empty for a minute; after WAIT minutes it goes ahead with ae-stop's countdown.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
WAIT=${WAIT:-5}
wait_empty() {
  local empty=0 i n
  for i in $(seq 1 $(($2 * 3))); do
    n=$(count "$1"); n=${n:-x}
    if [ "$n" = 0 ]; then empty=$((empty + 1)); else empty=0; fi
    [ "$empty" -ge 3 ] && return 0
    sleep 20
  done
  return 1
}
back_server() {
  local a=$1 d s
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  wait_empty "$a" "$WAIT" || echo "$a has players ($(players "$a")) - ae-stop's countdown"
  if [ "$a" = mmot ]; then
    echo "=== mmo-t quarry $(date +%T): the coal and stone come back"
    cells "$d" back || echo "!! the quarry cells did not go back - after the restart: bash rollback.sh --cells back"
  fi
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  restore_server "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done ;;
  --cells) case "${2:-}" in forward|back) cells "$(dir_of mmot)" "$2" ;; *) echo "usage: rollback.sh --cells forward|back"; exit 2 ;; esac ;;
  *) sed -n '2,7p' "$0"; exit 2 ;;
esac
