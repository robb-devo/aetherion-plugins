#!/bin/bash
# Undo the Exile's rebuild by hand (go.sh undoes a backend that does not come up right on its own).
#   bash rollback.sh --server <alias>   that backend's old Items jar, one restart. mmoc: the old world goes back
#                                       with it (the Exile's four region files and their poi files as they were
#                                       before the patch), always both together.
#   bash rollback.sh --all              every backend this round touched
# A restart waits for the backend to be empty for a minute; after WAIT minutes it goes ahead with ae-stop's countdown.
# The new jar on a server without the Exile changes nothing there, so mmoc alone is enough to take the round back.
# Never the jar without the world on mmoc: the old jar knows no street-lamp props, the patched world has no lamp
# posts of blocks any more. No pack in this round.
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
  *) sed -n '2,10p' "$0"; exit 2 ;;
esac
