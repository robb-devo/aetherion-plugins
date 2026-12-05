#!/bin/bash
# Third-run follow-up 4 (2026-12-05): read-only. Where is the Surveyor's table (Quests NpcProps, iron nugget CMD 8612)?
# What the log said about it, what npc-props.yml remembers, where the Surveyor stands, and whether the served pack
# carries the model. Changes nothing.
set -u
. /root/aetherion-ops/ae-lib.sh
dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
san() {
  grep -viE 'password|passwd|secret|token|webhook|api[-_]?key|jdbc|mysql|redis' |
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g; s#logged in with entity id.*#logged in#'
}
{
  echo "SURVEY4 thirdrun $(date -u +%FT%TZ)"
  for a in mmor mmot mmoi mmod mmoc mmom; do
    d=$(dir_of "$a"); [ -n "$d" ] || { echo "== $a: not resolved"; continue; }
    L="$d/logs/latest.log"
    echo "== $a"
    echo "  log lines about the table (all starts of today):"
    grep -E "Surveyor's table|NpcProps|npc-props" "$L" | cut -c1-220 | tail -8 | sed 's/^/    /'
    Q="$d/plugins/AetherionQuests"
    echo "  npc-props.yml:"
    [ -f "$Q/npc-props.yml" ] && sed 's/^/    /' "$Q/npc-props.yml" || echo "    (no file)"
    echo "  config npc-props section:"
    awk '/^npc-props:/{f=1;print;next} f&&/^[^ ]/{f=0} f' "$Q/config.yml" 2>/dev/null | head -8 | sed 's/^/    /'
    echo "  surveyor in npcs.yml:"
    awk '/^  surveyor:|^surveyor:|^    surveyor:/{f=1;print;next} f&&/^ {0,4}[A-Za-z_]+:$/{f=0} f' "$Q/npcs.yml" 2>/dev/null | head -12 | sed 's/^/    /'
    grep -n -i 'surveyor' "$Q/npcs.yml" 2>/dev/null | head -5 | sed 's/^/    line /'
  done
  echo "== served pack"
  P=$(head -1 /root/aetherion-ops/staging/thirdrun/pack.path 2>/dev/null | tr -d '\r'); P=$(readlink -f "$P" 2>/dev/null)
  if [ -n "$P" ] && [ -s "$P" ]; then
    echo "  sha1 $(sha1sum "$P" | cut -c1-8), $(unzip -l "$P" | tail -1 | awk '{print $2}') files"
    echo "  files naming surveyor_table:"
    unzip -l "$P" | grep -i 'surveyor_table' | awk '{print "    " $4 " (" $1 " bytes)"}'
    echo "  iron_nugget item files and whether they carry 8612:"
    for f in $(unzip -l "$P" | awk '{print $4}' | grep -E 'models/item/iron_nugget\.json$'); do
      n=$(unzip -p "$P" "$f" | grep -c '8612'); t=$(unzip -p "$P" "$f" | tr -d ' \n' | grep -oE '"custom_model_data":8612\},"model":"[^"]+"' | head -1)
      echo "    $f: 8612 x$n $t"
    done
  else
    echo "  pack path not readable"
  fi
  echo "SURVEY4 END"
} 2>&1 | san
