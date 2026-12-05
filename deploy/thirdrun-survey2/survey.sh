#!/bin/bash
# Third-run follow-up (2026-12-05): a read-only look at the live switches that decide where NPC talk, quest lines and
# film text go, at ProtocolLib, and at what the last start logged. Changes nothing. Run on the game host: bash survey.sh
set -u
. /root/aetherion-ops/ae-lib.sh
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
san() {
  grep -viE 'password|passwd|secret|token|webhook|api[-_]?key|jdbc|mysql|redis' |
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}
# sect <file> <top-level key> [max lines]: that top-level section of a yaml file
sect() {
  [ -f "$1" ] || { echo "    (no $(basename "$(dirname "$1")")/$(basename "$1"))"; return; }
  awk -v k="$2" -v max="${3:-40}" '
    $0 ~ "^"k":" {on=1; n=0}
    on && n>0 && /^[^ #\t-]/ {on=0}
    on && n<max {print "    " $0; n++}' "$1"
  grep -qE "^$2:" "$1" || echo "    ($2: not in the live file)"
}
{
  echo "SURVEY2 thirdrun $(date -u +%FT%TZ)"
  for a in mmot mmor mmoi mmod mmoc mmom hub; do
    d=$(dir_of "$a"); [ -n "$d" ] || { echo "== $a: not resolved"; continue; }
    p="$d/plugins"
    echo "== $a"
    echo "  jars: $(ls "$p" | grep -iE '^(ProtocolLib|FancyNpcs|packetevents|ViaVersion|Essentials)[^/]*\.jar$' | tr '\n' ' ')"
    echo "  Quests config:"
    sect "$p/AetherionQuests/config.yml" talk-ux 20
    sect "$p/AetherionQuests/config.yml" paged-talk 6
    sect "$p/AetherionQuests/config.yml" hud-cards 4
    echo "  Items config hud / melee:"
    sect "$p/AetherionItems/config.yml" hud 60
    sect "$p/AetherionItems/config.yml" melee 20
    echo "  Core config hud:"
    sect "$p/AetherionCore/config.yml" hud 30
    if [ "$a" = mmot ] || [ "$a" = mmor ]; then
      echo "  Tutorial config isle / main:"
      sect "$p/AetherionTutorial/config.yml" isle 60
      sect "$p/AetherionTutorial/config.yml" main 80
      echo "  AetherMobs config mounts:"
      sect "$p/AetherMobs/config.yml" mounts 40
      sect "$p/AetherMobs/config.yml" mount 40
    fi
    L="$d/logs/latest.log"
    if [ -f "$L" ]; then
      s=$(grep -n 'Starting minecraft server version' "$L" | tail -1 | cut -d: -f1); s=${s:-1}
      echo "  log since the last start (line $s of $(wc -l < "$L")):"
      tail -n +"$s" "$L" | grep -E 'Talk UX|paged talk|ProtocolLib|RideInput|FilmQuiet|Film quiet|HUD|carrier|\[Ferry\]|\[Morningbell\]|classic' \
        | sed 's/^\[[0-9:]* /[/' | cut -c1-220 | head -40 | sed 's/^/    /'
      echo "  warnings and errors since the last start:"
      tail -n +"$s" "$L" | grep -E '(WARN|ERROR|SEVERE)\]' | grep -iE 'aether|de\.aetherion|lullvane|protocol' \
        | sed 's/^\[[0-9:]* /[/' | cut -c1-220 | head -25 | sed 's/^/    /'
      echo "  stack lines at de.aetherion since the last start: $(tail -n +"$s" "$L" | grep -cE 'at de\.aetherion')"
      tail -n +"$s" "$L" | grep -B3 -m6 -E 'at de\.aetherion' | cut -c1-220 | sed 's/^/    /' | head -40
    fi
    echo "  players on classic talk: $(grep -rl 'classic_talk: *true' "$p/AetherionQuests" 2>/dev/null | wc -l) files"
  done
  echo "SURVEY2 END"
} 2>&1 | san
