#!/bin/bash
# Fourth-run survey (2026-12-06): read-only. What the servers logged during Robb's fourth run ([Proof] lines, the
# lines the chat net moved to the plate), where NPCs stand on mmo-r and mmo-t, the blocks round a few of them, the
# mooring ropes on Morningbell, and a top-down table of mmo-r's main world (file map_mmor.bin.gz) for a wall map.
# Changes nothing. Run on the game host: bash survey.sh > out.txt 2>&1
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
  echo "SURVEY7 fourthrun $(date -u +%FT%TZ)"
  for a in mmot mmor mmoi mmod mmoc mmom hub; do
    d=$(dir_of "$a"); [ -n "$d" ] || { echo "== $a: not resolved"; continue; }
    L="$d/logs/latest.log"
    echo "== LOG $a"
    [ -f "$L" ] || { echo "  (no latest.log)"; continue; }
    s=$(grep -n 'Starting minecraft server version' "$L" | tail -1 | cut -d: -f1); s=${s:-1}
    echo "  since the last start: line $s of $(wc -l < "$L"); first line: $(sed -n "${s}p" "$L" | cut -c1-12)"
    echo "  [Proof] lines, chat>plate left out ($(tail -n +"$s" "$L" | grep -c '\[Proof\]') in all):"
    tail -n +"$s" "$L" | grep '\[Proof\]' | grep -v 'chat>plate' | sed 's/ INFO\]://' | cut -c1-260 | tail -120 | sed 's/^/    /'
    echo "  [Proof] chat>plate, each text once ($(tail -n +"$s" "$L" | grep -c 'chat>plate')):"
    tail -n +"$s" "$L" | grep 'chat>plate' | sed -E 's/^.*chat>plate [^:]*: //' | cut -c1-200 | awk '!seen[$0]++' | head -200 | sed 's/^/    /'
    echo "  the same in order for the last 150, with time:"
    tail -n +"$s" "$L" | grep 'chat>plate' | sed -E 's/^\[([0-9:]*)[^]]*\].*chat>plate ([^:]*): /\1 \2: /' | cut -c1-150 | tail -150 | sed 's/^/    /'
    echo "  players: joins, leaves, commands (last 120):"
    tail -n +"$s" "$L" | grep -E 'joined the game|left the game|issued server command|lost connection' | sed 's/ INFO\]://' | cut -c1-180 | tail -120 | sed 's/^/    /'
    echo "  warnings and errors of ours since the last start:"
    tail -n +"$s" "$L" | grep -E '(WARN|ERROR|SEVERE)\]' | grep -iE 'aether|de\.aetherion|lullvane|skin|fancynpc' \
      | sed 's/^\[[0-9:]* /[/' | cut -c1-240 | awk '!seen[$0]++' | head -40 | sed 's/^/    /'
    echo "  stack lines at de.aetherion since the last start: $(tail -n +"$s" "$L" | grep -cE 'at de\.aetherion')"
    tail -n +"$s" "$L" | grep -B4 -m4 -E 'at de\.aetherion' | cut -c1-220 | sed 's/^/    /' | head -40
    if [ "$a" = mmot ]; then
      echo "  skin lines:"
      tail -n +"$s" "$L" | grep -iE 'skin|grett' | cut -c1-220 | awk '!seen[$0]++' | head -30 | sed 's/^/    /'
    fi
  done
  MMOR=$(dir_of mmor); MMOT=$(dir_of mmot)
  python3 "$ST/survey7.py" mmot "$MMOT" "$ST/out"
  python3 "$ST/survey7.py" mmor "$MMOR" "$ST/out"
  echo "SURVEY7 END"
} 2>&1 | san
