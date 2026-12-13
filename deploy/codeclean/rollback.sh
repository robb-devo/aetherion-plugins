#!/bin/bash
# Undo round codeclean by hand (go.sh undoes a backend that does not come up right on its own). Only on Robb's word.
#   bash rollback.sh --server <alias>   that backend's old jars, TAB files and hush.yml, one restart (keeps the new
#                                       forwarding secret, so the proxy still reaches it)
#   bash rollback.sh --pack             the served pack from before (only while the served zip is still this round's)
#   bash rollback.sh --proxy            the proxy's old server-list icon and MOTD, one proxy restart (new secret stays)
#   bash rollback.sh --all              everything: every backend (old jars, files AND the old secret), then the
#                                       proxy (old icon, MOTD AND old secret), then the pack
# A restart happens at once, players or not, after one line in the chat (Robb 2026-12-11).
# The new Core draws the tab header in glyphs only the new pack has: take the pack back only with the backends (--all)
# or after them. The old secret is public (git history): --all brings that hole back.
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
NOTICED=0
back_server() { # back_server <alias> <with the old secret: 0|1>
  local a=$1 d s
  d=$(dir_of "$a")
  [ -n "$d" ] && [ -d "$BK/$a" ] || { echo "!! $a: no server dir or no backup $BK/$a"; return 1; }
  notice "$a"; [ "$NOTICED" = 0 ] || sleep 5
  echo "=== $a stop $(date +%T)"
  stop_server "$a" "$d" || { echo "!! $a java still running - nothing put back"; return 1; }
  restore_server "$a" "$d"
  [ "$2" = 1 ] && secret_restore "$a" "$d"
  s=$(snap "$d")
  start_server "$a" "$d" || echo "!! no java for $a after the start"
  if wait_boot "$d" $s 240; then echo "$a up again $(date +%T)"; else echo "!! $a: no Done ( within 240 s"; fi
}
back_proxy() { # back_proxy <with the old secret: 0|1>
  [ -d "$BK/proxy" ] || { echo "proxy: no backup (the proxy was not touched)"; return 0; }
  echo "=== proxy stop $(date +%T)"
  stop_proxy || { echo "!! proxy java still running - nothing put back"; return 1; }
  files_restore proxy "$PX"
  [ "$1" = 1 ] && secret_restore proxy "$PX"
  if proxy_up; then proxy_lines; echo "proxy up again $(date +%T)"; else proxy_lines; echo "!! the proxy did not come up within 90 s"; fi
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
  --server) [ -n "${2:-}" ] || { echo "usage: rollback.sh --server <alias>"; exit 2; }; back_server "$2" 0 ;;
  --pack) back_pack ;;
  --proxy) back_proxy 0 ;;
  --all)
    for a in $ORDER; do [ -d "$BK/$a" ] && back_server "$a" 1; done
    back_proxy 1
    back_pack ;;
  *) sed -n '2,12p' "$0"; exit 2 ;;
esac
