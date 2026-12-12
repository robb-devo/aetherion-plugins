#!/bin/bash
# Undo round fishisle by hand (go.sh undoes a backend that does not come up right on its own).
#   bash rollback.sh --server <alias>   that backend's old jars (on mmo-r also its world, Fishing and Hub config), one restart
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --all              every backend this round touched, then the pack
# A restart happens at once, players or not, after one line in the chat (Robb 2026-12-11).
# Take the pack back only with the backends (--all) or after them: the new jars with the old pack draw the new menus and
# HUD with missing glyphs.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
back_server() {
  local a=$1 d s
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  notice "$a"
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  restore_server "$a" "$d"
  world_back "$a"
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
  *) sed -n '2,8p' "$0"; exit 2 ;;
esac
