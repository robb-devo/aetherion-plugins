#!/bin/bash
# The last mining polish, proxy step (2026-12-09 morning). The round "lastpolish" went live with a files.py that only
# knew ViaVersion's old top-level max-pps / tracking-period; the live proxy runs the current ViaVersion, whose limit
# sits in a "packet-limiter:" block, so the round left the proxy alone. This step does only that part (C2 / R26: the
# "You are sending too many packets!" kicks after a client hitch): packet-limiter enabled false in the proxy's
# ViaVersion config (copy first), then a proxy restart once the whole network has been empty for a minute (waits at
# most NET_WAIT_MINUTES; else the file waits for the proxy's next restart). Paper's own limiter on the backends stays.
#   bash via.sh --dry        look only
#   bash via.sh              the step (prepvia.sh starts it in the background, via.log)
#   bash via.sh --rollback   the old Via config back (takes effect at the proxy's next restart)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
MODE=${1:-}
NET_WAIT_MINUTES=${NET_WAIT_MINUTES:-8}
echo "step $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"

if [ "$MODE" = --rollback ]; then
  [ -f "$BK/proxy/files/$VIA_CONF" ] || { echo "!! no Via config in $BK/proxy/files"; echo "VIA END"; exit 1; }
  files_restore proxy "$PX"
  echo "  the old Via config is back; it takes effect at the proxy's next restart"
  echo "VIA END"; exit 0
fi

fail=0
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || { echo "!! bundle files damaged (SHA256SUMS)"; fail=1; }
[ -n "$PX" ] && [ -d "$PX/plugins" ] || { echo "!! proxy: server folder not found"; fail=1; }
[ -f "$PX/$VIA_CONF" ] || { echo "!! proxy: no $VIA_CONF"; fail=1; }
# the round must be over: no go.sh of any round running, and lastpolish ended with ALL DONE
for x in $(pgrep -f 'bash .*/staging/[^ ]*/go\.sh'); do echo "!! a round's go.sh is still running (pid $x)"; fail=1; done
LP="$OPS/staging/lastpolish/go.log"
if [ -f "$LP" ]; then
  grep -q '^ALL DONE' "$LP" || { echo "!! the round lastpolish has not printed ALL DONE"; fail=1; }
else
  echo "!! no go.log of the round lastpolish"; fail=1
fi
[ "$fail" = 0 ] || { echo "VIA END (preflight failed, nothing touched)"; exit 1; }
vout=$(python3 "$ST/files.py" via "$PX/$VIA_CONF" --check 2>&1 | tail -1)
echo "  proxy $vout"
echo "  proxy java: $(java_all "$PX" | grep -c .), players on the network: $(net_count)"
if [ "$MODE" = --dry ]; then echo "VIA END (dry run)"; exit 0; fi

case "$vout" in
  *" TODO "*)
    if keep_file proxy "$PX" "$VIA_CONF"; then
      vout=$(python3 "$ST/files.py" via "$PX/$VIA_CONF" 2>&1 | tail -1); echo "  $vout"
    else
      vout="via SKIP no copy could be made"; echo "  $vout"
    fi ;;
esac
restart=0
case "$vout" in
  *" DONE "*) restart=1 ;;
  *" ALREADY "*)
    # already off in the file: a restart only if the running proxy started before the file was written
    p=$(java_of "$PX")
    if [ -n "$p" ] && [ "$(stat -c %Y "$PX/$VIA_CONF")" -gt "$(stat -c %Y /proc/$p)" ]; then restart=1; fi ;;
esac
if [ "$restart" = 0 ]; then
  case "$vout" in
    *" ALREADY "*) RESULT="already off and in effect (${vout#via })" ;;
    *) RESULT="left alone (${vout#via })" ;;
  esac
elif [ "$(java_all "$PX" | grep -c .)" -lt 1 ]; then
  RESULT="config ${vout#via } (proxy not running)"
elif wait_net_empty "$NET_WAIT_MINUTES"; then
  echo "=== proxy restart $(date +%T) (the network was empty for a minute)"
  if stop_proxy && proxy_up; then
    proxy_lines
    RESULT="OK, restarted, limit off (${vout#via })"
  else
    proxy_lines
    echo "!! the proxy did not come back within 90 s - the old Via config goes back"
    stop_proxy || echo "!! proxy java still running"
    files_restore proxy "$PX"
    if proxy_up; then RESULT="ROLLED BACK (old Via config runs)"; else RESULT="DOWN - needs a hand"; fi
  fi
else
  RESULT="config written (${vout#via }), takes effect at the next proxy restart (players online: $(net_count))"
  echo "=== proxy: the network was not empty for a minute within $NET_WAIT_MINUTES min - no restart"
fi
echo "  proxy: $RESULT"
echo "  rollback: bash $ST/via.sh --rollback"
echo "VIA END"
