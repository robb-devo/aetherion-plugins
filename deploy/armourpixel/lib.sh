# The armour in 16x16, worn like its icon (2026-12-10, PR 380): what go.sh, rollback.sh, stage.sh, prep.sh and
# waitdone.sh share. A round of the served pack alone: no jar, no server is stopped or started.
# Sourced, never run.
. /root/aetherion-ops/ae-lib.sh
ST=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
NAME=$(basename "$ST")
BK=/root/aetherion-ops/backups/$NAME
OPS=/root/aetherion-ops
shopt -s nullglob

dir_of() { readlink -f "$(ae_resolve "$1" 2>/dev/null)" 2>/dev/null; }
sha1_of() { sha1sum < "$1" | cut -c1-40; }
# what may leave the server in a report: no server ids, urls, addresses or ports
san() {
  sed -E 's#[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}#<id>#g; s#[a-z]+://[^ ,)]*[^ ,):]#<url>#g;
          s#[0-9]{1,3}(\.[0-9]{1,3}){3}#<ip>#g; s#:[0-9]{4,5}([^0-9]|$)#:<port>\1#g'
}

# the served pack: its file on disk (pack.path, from the PC's ops docs) and the url the proxy hands out
PX=$(dir_of proxy)
pack_file() { [ -s "$ST/pack.path" ] && readlink -f "$(head -1 "$ST/pack.path" | tr -d '\r')"; }
pack_url() {
  local f; f=$(ls "$PX"/plugins/*/pack.properties 2>/dev/null | head -1)
  [ -n "$f" ] && grep -E '^url=' "$f" | head -1 | cut -d= -f2- | sed 's/\\//g' | tr -d '\r'
}
# the sha1 of the served zip the PC built served.zip from (live.sha1): a swap only over exactly that zip
live_sha1() { [ -s "$ST/live.sha1" ] && head -1 "$ST/live.sha1" | tr -d '\r\n ' | tr 'A-F' 'a-f' | cut -c1-40; }
url_sha1() { curl -sfL -m 40 "$1" 2>/dev/null | sha1sum | cut -c1-40; }

# pack_restore: the served pack from before this round back over the served zip (the proxy notices within a minute)
pack_restore() {
  local f t live
  live=$(pack_file)
  f=$(cd "$BK/pack" 2>/dev/null && ls *.zip 2>/dev/null | head -1)
  [ -n "$f" ] && [ -n "$live" ] || { echo "!! no pack backup in $BK/pack or no pack.path"; return 1; }
  t="$live.$NAME-tmp"
  cp -p "$BK/pack/$f" "$t" && mv -f "$t" "$live" || { echo "!! the old pack could not be put back"; return 1; }
  echo "  served pack back: sha1 $(sha1_of "$live" | cut -c1-8)"
}
