#!/bin/bash
# Round codeclean, step "brand" (2026-12-13, inside Robb's Go of 03:49 CET): the proxy's server-list icon and the
# MOTD's first line in brass, which the round itself left out.
# Why go.sh left them out: after go.sh stopped the proxy, the proxy came back on its own (a start loop or watchdog on
# the host) minutes before go.sh wrote the brand files and started "its" proxy. ae-start said "already running", no
# new boot came, so go.sh put icon and MOTD back and stopped the proxy once more; the next start (with the new
# secret) came from that loop again. Here the files are written first (Velocity reads them only at its start), the
# log is marked BEFORE the stop, and whoever starts the proxy again counts (its own loop, else ae-start once), as
# long as a new "Done (" comes after the mark. The proof is a status ping as a client sends it (slp.py).
#   bash brand.sh            the checks, then the step in the background (brand.log) and its report: one chat line,
#                            one proxy restart (the network is gone for a few seconds up to about a minute)
#   bash brand.sh --dry      the checks only, nothing touched
#   bash brand.sh --follow   the report of a step that runs or ran (if the connection dropped)
#   bash brand.sh --back     only on Robb's word: the old icon and MOTD back, one proxy restart (the new secret stays)
set -u
. "$(cd "$(dirname "$0")" && pwd)/lib.sh"
cd "$ST" || exit 1
MODE=${1:-}
LOG=$ST/brand.log
SELF_WAIT=${BRAND_SELF_WAIT:-75}
NOTICE='tellraw @a {"text":"Kurzer Neustart des Proxys für die neue Server-Liste. In einer Minute wieder da.","color":"gold","clickEvent":{"action":"copy_to_clipboard","value":"Neustart"}}'
ICON_NEW=$ST/server-icon.png
ICON_OLD=$BK/proxy/files/server-icon.png

# ------------------------------------------------------------------ helpers
px_ping() { python3 "$ST/slp.py" "$PX" "$ICON_NEW" "$ICON_OLD" 2>&1 | tail -1; }
# px_mark / px_log: latest.log's inode, lines and first line before the stop; what came since (the whole file once
# the log was rotated, even when the new file got the old inode back)
px_mark() {
  local L="$PX/logs/latest.log"
  echo "$(stat -c %i "$L" 2>/dev/null || echo 0) $(wc -l < "$L" 2>/dev/null || echo 0) $(head -1 "$L" 2>/dev/null | md5sum | cut -c1-12)"
}
px_log() {
  local L="$PX/logs/latest.log"
  [ -f "$L" ] || return 0
  if [ "$(stat -c %i "$L")" != "$1" ] || [ "$(wc -l < "$L")" -lt "$2" ] || [ "$(head -1 "$L" | md5sum | cut -c1-12)" != "$3" ]; then
    cat "$L"
  else
    tail -n +"$(( $2 + 1 ))" "$L"
  fi
}
px_lines() {
  px_log $PX_MARK | grep -aE 'Booting up|Listening|Done \(|favicon|icon|ERROR|SEVERE|Exception|Caused by' \
    | grep -aviE 'secret[^ ]* *[:=] *[A-Za-z0-9_-]{12,}' | san | cut -c1-200 | head -12 | sed 's/^/  /'
}
# px_under <pid>: what started the proxy java, by name only
px_under() {
  local pp what args unit
  pp=$(ps -o ppid= -p "$1" 2>/dev/null | tr -d ' ')
  [ -n "$pp" ] || { echo "unknown"; return; }
  if [ "$pp" = 1 ]; then what="pid 1 (init/systemd)"; else what=$(ps -o comm= -p "$pp" 2>/dev/null); fi
  args=$(tr '\0' ' ' < "/proc/$pp/cmdline" 2>/dev/null)
  case "$args" in *"while "*|*"until "*|*"for "*) what="$what, a loop in its command line" ;; esac
  unit=$(sed -n 's#^0::.*/##p' "/proc/$1/cgroup" 2>/dev/null | head -1)
  case "$unit" in *.service) what="$what; unit $unit" ;; *.scope) what="$what; a login session" ;; esac
  echo "$what"
}
# new_java <old pids>: a proxy java that is not one of them
new_java() { local x; for x in $(java_all "$PX"); do [[ " $1 " == *" $x "* ]] || { echo "$x"; return 0; }; done; return 1; }
# px_restart: one proxy restart; whoever starts it again counts: its own loop (the process that started it lives on
# after the stop), else ae-start once. Then a new "Done (" after PX_MARK, which is taken before the stop.
px_restart() {
  local old x i how="" parent="" alive loop=0 limit
  old=$(java_all "$PX")
  for x in $old; do parent=$(ps -o ppid= -p "$x" 2>/dev/null | tr -d ' '); done
  PX_MARK=$(px_mark)
  echo "=== proxy stop $(date +%T)"
  for x in $old; do kill -15 "$x"; done
  for i in $(seq 1 30); do
    alive=""; for x in $old; do kill -0 "$x" 2>/dev/null && alive=1; done
    [ -z "$alive" ] && break
    sleep 1
  done
  [ -z "$alive" ] || { echo "!! the proxy java did not end within 30 s"; return 1; }
  [ -n "$parent" ] && [ "$parent" != 1 ] && kill -0 "$parent" 2>/dev/null && loop=1
  echo "  proxy down $(date +%T)$( [ "$loop" = 1 ] && echo " (the process that started it is still there: waiting for its own restart)")"
  limit=$SELF_WAIT; [ "$loop" = 1 ] && limit=$((SELF_WAIT + 120))
  for i in $(seq 1 "$limit"); do
    new_java "$old" > /dev/null && { how="it came back by itself after $i s"; break; }
    # a start that already ended again (a proxy that cannot boot) still shows in its log
    px_log $PX_MARK | grep -aq 'Booting up' && { how="a new start is in its log after $i s"; break; }
    [ "$i" -ge "$SELF_WAIT" ] && { [ "$loop" = 0 ] || ! kill -0 "$parent" 2>/dev/null; } && break
    sleep 1
  done
  if [ -z "$how" ]; then
    echo "  nothing started it within $i s - ae-start"
    start_server proxy "$PX" || { echo "!! no proxy java after ae-start"; return 1; }
    how="ae-start"
  fi
  echo "  proxy up again $(date +%T) ($how)"
  for i in $(seq 1 60); do
    px_log $PX_MARK | grep -aq 'Done (' && { px_lines; return 0; }
    sleep 2
  done
  px_lines
  echo "!! no \"Done (\" within 120 s after that start"
  return 1
}
# in_effect: how many of the eight running processes started after the round wrote their new secret (the copy the
# round kept just before writing marks the time; Paper writes paper-global.yml at its start, so not that file's time)
in_effect() {
  local args a d p
  p=$(java_of "$PX"); args="proxy=${p:-}"
  for a in $ORDER; do d=$(dir_of "$a"); p=$(java_of "$d"); args="$args $a=${p:-}"; done
  python3 - "$BK" $args <<'PY'
import os, sys, time
bk = sys.argv[1]
boot = time.time() - float(open("/proc/uptime").read().split()[0])
hz = os.sysconf("SC_CLK_TCK")
ok, bad = [], []
for pair in sys.argv[2:]:
    alias, pid = pair.split("=", 1)
    ref = None
    for root, _, files in os.walk(os.path.join(bk, alias, "secret")):
        for f in files:
            ref = max(ref or 0.0, os.stat(os.path.join(root, f)).st_ctime)
    if ref is None:
        ref = os.stat(os.path.join(bk, "secret.new")).st_mtime
    if not pid:
        bad.append(alias + " (not running)")
        continue
    try:
        start = boot + int(open("/proc/%s/stat" % pid).read().rsplit(")", 1)[1].split()[19]) / hz
    except (OSError, ValueError, IndexError):
        bad.append(alias + " (not readable)")
        continue
    (ok if start > ref else bad).append(alias)
print("secret in effect %d/%d%s" % (len(ok), len(ok) + len(bad),
      "" if not bad else " - started before their new secret was written: " + ", ".join(bad)))
PY
}
running_step() { pgrep -f "bash $ST/brand.sh --run" > /dev/null; }

# ------------------------------------------------------------------ --follow: the report
follow() {
  local end=$((SECONDS + ${1:-600}))
  sleep 2
  while (( SECONDS < end )); do
    grep -q '^BRAND END' "$LOG" 2>/dev/null && break
    running_step || break
    sleep 3
  done
  san < "$LOG"
  grep -q '^BRAND END' "$LOG" 2>/dev/null && return 0
  if running_step; then echo "FOLLOW: the step is still running $(date +%T) - bash brand.sh --follow"
  else echo "FOLLOW: the step ended without BRAND END $(date +%T)"; fi
  return 1
}
if [ "$MODE" = --follow ]; then follow 600; exit $?; fi

# ------------------------------------------------------------------ the checks (nothing is touched)
fail=0
need() { echo "!! $1"; fail=1; }
echo "brand step of round $NAME $(date '+%F %T %Z'), mode ${MODE:-go}"
( cd "$ST" && sha256sum -c --quiet SHA256SUMS ) || need "bundle files damaged (SHA256SUMS)"
python3 -c 'import ast,sys; [ast.parse(open(p).read()) for p in sys.argv[1:]]' "$ST/slp.py" "$ST/proxy_brand.py" \
  "$ST/secret.py" || need "a bundle script is broken"
grep -q '^ALL DONE' "$ST/go.log" 2>/dev/null || need "go.log has no ALL DONE (the round is not through)"
[ -n "$PX" ] && [ -f "$PX/velocity.toml" ] || need "proxy: server folder or velocity.toml not found"
[ -s "$SECRET_NEW" ] || need "the round's new secret is not in the backups"
[ -f "$BK/proxy/files/velocity.toml" ] || need "the round kept no copy of velocity.toml ($BK/proxy/files)"
PXJ=$(java_all "$PX")
[ "$(echo "$PXJ" | grep -c .)" = 1 ] || need "proxy: $(echo "$PXJ" | grep -c .) java processes (expected 1)"
[ -n "$PXJ" ] && echo "  proxy runs under: $(px_under "$(echo "$PXJ" | head -1)")" | san
if [ "$MODE" != --run ]; then
  anc=" $$ "; p=$$
  while [ "${p:-1}" -gt 1 ]; do p=$(ps -o ppid= -p "$p" 2>/dev/null | tr -d ' '); anc="$anc${p:-} "; done
  busy=$(ps -eo pid,args | grep -E "ae-(stop|start|deploy)|go\.sh|brand\.sh|world\.sh|rollback\.sh|restart\.sh|swap\.(sh|py)|apply_config\.py|wipe\.sh" | grep -v grep \
    | while read -r pid rest; do [ "$(readlink -f /proc/$pid/cwd 2>/dev/null)" = "$ST" ] || [[ "$anc" == *" $pid "* ]] || echo "$pid $rest"; done)
  [ -n "$busy" ] && { echo "!! another deploy or wipe is running:"; echo "$busy" | san; fail=1; }
fi
# the brand files: what proxy_brand.py would do, and a file it would change must still be the round's copy
BR=$(python3 "$ST/proxy_brand.py" "$PX" "$ICON_NEW" --check 2>&1)
echo "$BR" | grep -E '^(proxy plugins|icon|motd|!!)' | sed 's/^/  proxy brand: /' | san
echo "$BR" | grep -q '^!!' && fail=1
ICON_TODO=0; MOTD_TODO=0
echo "$BR" | grep -q '^icon TODO' && ICON_TODO=1
echo "$BR" | grep -q '^motd TODO' && MOTD_TODO=1
MOTD_SKIP=0; echo "$BR" | grep -q '^motd SKIP' && MOTD_SKIP=1
if [ "$MODE" = --back ]; then
  :
else
  [ "$MOTD_TODO" = 1 ] && ! cmp -s "$PX/velocity.toml" "$BK/proxy/files/velocity.toml" \
    && need "velocity.toml changed since the round kept its copy - look first"
  if [ "$ICON_TODO" = 1 ] && [ -f "$PX/server-icon.png" ] && [ -f "$ICON_OLD" ]; then
    cmp -s "$PX/server-icon.png" "$ICON_OLD" || need "server-icon.png changed since the round kept its copy - look first"
  fi
fi
pt=$(grep -m1 -E '^[[:space:]]*ping-passthrough[[:space:]]*=' "$PX/velocity.toml" | cut -d= -f2- | tr -d ' "\r' | cut -c1-20)
[ -n "$pt" ] && [ "${pt^^}" != DISABLED ] && echo "  note: ping-passthrough is $pt (not DISABLED: the list may show a backend's icon and MOTD)"
SHOWN=$(px_ping)
echo "  now: $SHOWN" | san
case "$SHOWN" in "server list: answers"*) ;; *) need "the server list does not answer now - look first" ;; esac
out=$(python3 "$ST/secret.py" match "$SECRET_NEW" "$PX" $(all_pairs) 2>&1 | tail -1)
echo "  forwarding secret: $out"
case "$out" in match*) ;; *) need "the secret is not the round's everywhere any more - look first" ;; esac
echo "  $(in_effect)"
ONLINE=0
for a in $ORDER; do n=$(count "$a"); ONLINE=$((ONLINE + ${n:-0})); done
echo "  players online on the backends: $ONLINE"
[ "$fail" = 0 ] || { echo "!! checks failed - nothing touched"; exit 1; }
WANT="icon new, MOTD first line brass"; [ "$MOTD_SKIP" = 1 ] && WANT="icon new"
if [ "$MODE" != --back ] && [ "$ICON_TODO$MOTD_TODO" = 00 ] && [[ "$SHOWN" == *"$WANT"* ]]; then
  echo "checks ok - nothing to do: the files are the brand's and the server list shows them"
  [ "$MODE" = --run ] && echo "BRAND END $(date +%T)"
  exit 0
fi
echo "checks ok $(date +%T)"
[ "$MODE" = --dry ] && { echo "dry run, nothing touched"; exit 0; }

# ------------------------------------------------------------------ the step in the background, then its report
if [ "$MODE" = "" ]; then
  if [ -e "$LOG" ]; then
    running_step && { echo "!! a brand step is running already - bash brand.sh --follow"; exit 1; }
    mv "$LOG" "$LOG.$(date +%H%M%S)"
  fi
  setsid nohup bash "$ST/brand.sh" --run > "$LOG" 2>&1 < /dev/null &
  echo "BRAND: the step started $(date +%T) (brand.log)"
  follow 600
  exit $?
fi

# ------------------------------------------------------------------ --run / --back
NOTICED=0
echo "=== chat notice $(date +%T)"
for a in $ORDER; do notice "$a"; done
[ "$NOTICED" = 0 ] || sleep 5
RESULT="?"
if [ "$MODE" = --back ]; then
  echo "=== the old icon and MOTD back $(date +%T)"
  files_restore proxy "$PX"
  if px_restart; then RESULT="OK (old icon and MOTD)"; else RESULT="!! DOWN or no Done - needs a hand"; fi
  WANT="icon old"
else
  echo "=== brand files $(date +%T)"
  ok=1
  keep_file proxy "$PX" velocity.toml || { echo "!! no copy of velocity.toml could be made"; ok=0; }
  if [ -f "$PX/server-icon.png" ]; then
    keep_file proxy "$PX" server-icon.png || { echo "!! no copy of server-icon.png could be made"; ok=0; }
  elif ! grep -qx server-icon.png "$BK/proxy/created.txt" 2>/dev/null; then
    mkdir -p "$BK/proxy"; echo server-icon.png >> "$BK/proxy/created.txt"
  fi
  if [ "$ok" = 0 ]; then
    RESULT="NOT DONE (no copy of the files; nothing changed, no restart)"
  else
    python3 "$ST/proxy_brand.py" "$PX" "$ICON_NEW" --apply 2>&1 | grep -E '^(icon|motd|!!)' | sed 's/^/  /'
    for f in velocity.toml server-icon.png; do
      [ -f "$BK/proxy/files/$f" ] && [ -f "$PX/$f" ] && chown --reference="$BK/proxy/files/$f" "$PX/$f"
    done
    if ! toml_ok "$PX/velocity.toml"; then
      echo "!! velocity.toml does not parse after the brand - it goes back, no restart"
      files_restore proxy "$PX"
      RESULT="NOT DONE (velocity.toml would not parse; put back, no restart)"
    elif px_restart; then
      RESULT="OK"
    else
      echo "!! the proxy did not come up with the new icon and MOTD - they go back, one more restart"
      files_restore proxy "$PX"
      if px_restart; then RESULT="PUT BACK (old icon and MOTD; the proxy runs)"; else RESULT="!! DOWN - needs a hand"; fi
    fi
  fi
fi
echo "=== after $(date +%T)"
SHOWN=$(px_ping)
echo "  $SHOWN" | san
case "$RESULT" in OK*) [[ "$SHOWN" == *"$WANT"* ]] || { echo "!! the server list does not show $WANT"; RESULT="$RESULT, but the list does not show $WANT"; } ;; esac
out=$(python3 "$ST/secret.py" match "$SECRET_NEW" "$PX" $(all_pairs) 2>&1 | tail -1)
echo "  forwarding secret: $out"
echo "  $(in_effect)"
echo "  proxy java: $(java_all "$PX" | grep -c .) running"
echo "=== summary $(date +%T)"
echo "  brand: $RESULT"
echo "  copies of the old files: backups/$NAME/proxy/files (bash brand.sh --back puts them back)"
echo "BRAND END $(date +%T)"
