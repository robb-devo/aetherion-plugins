#!/bin/bash
# Hands CI output (the API dump, screenshots, logs) to the cloud session that builds this mod. The session cannot reach
# GitHub's artifact storage, only git, so the files go to a throwaway ref refs/lv-out/<sha> - encrypted with the
# session's public key (ci/out-key.pub, an RSA public key; the private half stays in the session), so nothing readable
# lands in the repository. The ref sits outside refs/heads/, so normal clones and fetches (the deploy clone too) never
# download it; the session fetches it by name. A failed push is tried again; only if GitHub refuses the ref itself does
# it fall back to a branch ci/lv-out/<sha>. Nothing deletes old output automatically; refs that are no longer needed
# can be deleted by hand: git push origin --delete refs/lv-out/<sha>
#   publish-out.sh <dir-or-file>...
set -u
[ "$#" -gt 0 ] || exit 0
WORK=$(mktemp -d)
tar czf "$WORK/out.tgz" "$@" || { echo "::error title=tar::failed"; exit 1; }
KEY=$(openssl rand -hex 32)
openssl enc -aes-256-cbc -pbkdf2 -iter 100000 -salt -in "$WORK/out.tgz" -out "$WORK/out.tgz.enc" -pass "pass:$KEY" \
  || { echo "::error title=encrypt::openssl enc failed"; exit 1; }
printf '%s' "$KEY" > "$WORK/key.txt"
openssl pkeyutl -encrypt -pubin -inkey ci/out-key.pub -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.txt" -out "$WORK/key.enc" \
  || { echo "::error title=encrypt key::openssl pkeyutl failed"; exit 1; }
rm -f "$WORK/key.txt"
REF="refs/lv-out/${GITHUB_SHA:0:12}"
REPO_DIR="$WORK/repo"
mkdir -p "$REPO_DIR"
cp "$WORK/key.enc" "$REPO_DIR/"
# GitHub refuses files over 100 MB and warns above 50 MB: split the encrypted archive into 45 MB parts
split -b 45m -d "$WORK/out.tgz.enc" "$REPO_DIR/out.tgz.enc.part-"
printf '%s run %s attempt %s\n' "$GITHUB_SHA" "$GITHUB_RUN_ID" "${GITHUB_RUN_ATTEMPT:-1}" > "$REPO_DIR/RUN"
cd "$REPO_DIR"
git init -q
git checkout -q --orphan out
git add .
git -c user.name="github-actions[bot]" -c user.email="41898282+github-actions[bot]@users.noreply.github.com" \
  commit -q -m "Lullvane client CI output for ${GITHUB_SHA:0:12} (encrypted, throwaway)"
URL="https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"
clean() { echo "$1" | tr '\n' ' ' | sed "s/${GITHUB_TOKEN}/***/g" | cut -c1-900; }
REFUSED='rejected|refus|denied|forbidden|hidden|protected|not allowed'
# server-side failures GitHub also reports as "[remote rejected]": worth another try, never a reason for a branch
TRANSIENT='internal server error|unpacker error|unpack failed|failed to update ref|cannot lock ref|timed out|timeout'
refused() { echo "$1" | grep -qiE "$REFUSED" && ! echo "$1" | grep -qiE "$TRANSIENT"; }
OK=0
for TRY in 1 2 3; do
  if ERR=$(git push -f "$URL" "HEAD:$REF" 2>&1); then
    OK=1
    break
  fi
  # a refusal of the ref itself will not change on a retry; a network or server error may
  refused "$ERR" && break
  [ "$TRY" -lt 3 ] && sleep $((TRY * 15))
done
if [ "$OK" -ne 1 ]; then
  if ! refused "$ERR"; then
    echo "::error title=push $REF::$(clean "$ERR")"
    exit 1
  fi
  echo "::warning title=push $REF refused - using a branch::$(clean "$ERR")"
  REF="refs/heads/ci/lv-out/${GITHUB_SHA:0:12}"
  if ! ERR=$(git push -f "$URL" "HEAD:$REF" 2>&1); then
    echo "::error title=push $REF::$(clean "$ERR")"
    exit 1
  fi
fi
echo "::notice title=out::$REF $(stat -c %s "$WORK/out.tgz.enc") bytes"
