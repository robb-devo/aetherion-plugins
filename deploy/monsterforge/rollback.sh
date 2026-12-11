#!/bin/bash
# Undo round monsterforge by hand (go.sh undoes a backend that does not come up right on its own).
#   bash rollback.sh --server <alias>   that backend's old jars, one restart (on mmo-c the new Items jar puts the
#                                       map's own gate bars back when it stops, so the old jars find them)
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --all              every backend this round touched, then the pack
# A restart waits for the backend to be empty for a minute; after WAIT minutes it goes ahead with ae-stop's countdown.
# Take the pack back only with the backends (--all) or after them: the new jars with the old pack draw the monsters
# out of the wrong models (codes the old pack does not know fall on older ones) and the Exile weapons as other items.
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
back_pack() {
  local live
  [ -d "$BK/pack" ] || { echo "pack: no backup (the pack was not swapped in this round)"; return 0; }
  live=$(pack_file)
  [ -n "$live" ] || { echo "!! no pack.path"; return 1; }
  if [ "$(sha1_of "$live")" != "$(sha1_of "$ST/served.zip")" ]; then
    echo "!! the served zip is not this round's any more (another swap since?) - left alone"; return 1
  fi
  pack_restore
}
case "${1:-}" in
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" ;;
  --pack) back_pack ;;
  --all) for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a"; done; back_pack ;;
  *) sed -n '2,9p' "$0"; exit 2 ;;
esac
