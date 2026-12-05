#!/bin/bash
# Third-run follow-up 3 (2026-12-05): read-only. Is ProtocolLib healthy (the header of its stack trace, how often),
# which Java runs, and what the logs say about the two testers' sessions on mmo-t and mmo-r. Changes nothing.
set -u
. /root/aetherion-ops/ae-lib.sh
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
san() {
  grep -viE 'password|passwd|secret|token|webhook|api[-_]?key|jdbc|mysql|redis' |
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g; s#logged in with entity id.*#logged in#'
}
{
  echo "SURVEY3 thirdrun $(date -u +%FT%TZ)"
  for a in mmot mmor; do
    d=$(dir_of "$a"); [ -n "$d" ] || { echo "== $a: not resolved"; continue; }
    L="$d/logs/latest.log"
    s=$(grep -n 'Starting minecraft server version' "$L" | tail -1 | cut -d: -f1); s=${s:-1}
    T=$(mktemp); tail -n +"$s" "$L" > "$T"
    echo "== $a (log since the last start: $(wc -l < "$T") lines)"
    echo "  java / server:"
    grep -m3 -E 'Running Java|Java HotSpot|OpenJDK|This server is running|Starting minecraft server version|Loading Paper' "$T" | cut -c1-200 | sed 's/^/    /'
    pid=$(for x in $(pgrep -x java); do [ "$(readlink -f /proc/$x/cwd 2>/dev/null)" = "$d" ] && echo "$x"; done | head -1)
    [ -n "$pid" ] && echo "    java binary: $(readlink -f /proc/$pid/exe | sed -E 's#.*/(jdk|java|jre|temurin|openjdk)#\1#I' | cut -c1-80)"
    [ -n "$pid" ] && echo "    jvm flags of note: $(tr '\0' ' ' < /proc/$pid/cmdline | grep -oE '\-\-sun-misc-unsafe-memory-access=[a-z]+|--add-opens[= ][^ ]+|-Dnet.bytebuddy[^ ]+' | tr '\n' ' ')"
    echo "  ProtocolLib stack blocks: $(grep -c 'TemporaryPlayerFactory.<clinit>' "$T")"
    n=$(grep -n -m1 'bytebuddy' "$T" | cut -d: -f1)
    if [ -n "$n" ]; then
      echo "  the 8 lines before the first bytebuddy stack line (line $n):"
      sed -n "$((n > 8 ? n - 8 : 1)),$((n + 1))p" "$T" | cut -c1-240 | sed 's/^/    /'
      echo "  the 6 lines after that block:"
      e=$(awk -v n="$n" 'NR>n && !/^\tat |^[[:space:]]+at /{print NR; exit}' "$T")
      [ -n "$e" ] && sed -n "${e},$((e + 5))p" "$T" | cut -c1-240 | sed 's/^/    /'
    fi
    echo "  ProtocolLib / netty / packet lines with a level:"
    grep -E '\]: ' "$T" | grep -iE 'protocollib|packet listener|exceptionCaught|InjectionFactory|NoClassDefFound|could not inject|Unable to inject' | cut -c1-240 | head -20 | sed 's/^/    /'
    echo "  all WARN/ERROR lines (any plugin), first 40:"
    grep -E '(WARN|ERROR|SEVERE)\]' "$T" | grep -vE 'SlowTick|tried to register permission|has registered a listener' | cut -c1-240 | head -40 | sed 's/^/    /'
    echo "  the testers' lines (joins, commands, plugin lines naming them), last 120:"
    grep -E 'A3therion|vlxd1scuf' "$T" | cut -c1-230 | tail -120 | sed 's/^/    /'
    rm -f "$T"
  done
  echo "SURVEY3 END"
} 2>&1 | san
