#!/bin/bash
# Hands the UI probe's output (video, frames, logs) to the cloud session that runs it. The session cannot reach
# GitHub's artifact storage, only git, so the files go to a throwaway ref refs/ui-out/<sha> - encrypted with the
# session's public key (ci/ui-probe/out-key.pub, an RSA public key; the private half stays in the session), so nothing
# readable lands in the repository. Copied from LullvaneClient/ci/publish-out.sh (the client mod's CI). The ref sits outside refs/heads/, so normal clones and fetches (the deploy clone too) never
# download it; the session fetches it by name. A failed push is tried again; only if GitHub refuses the ref itself does
# it fall back to a branch ci/ui-out/<sha>, pushed with the same retries. Nothing deletes old output automatically;
# refs that are no longer needed can be deleted by hand: git push origin --delete refs/ui-out/<sha>
#   publish-out.sh <dir-or-file>...
set -u
KEYFILE=$(cd "$(dirname "$0")" && pwd)/out-key.pub
[ "$#" -gt 0 ] || exit 0
WORK=$(mktemp -d)
tar czf "$WORK/out.tgz" "$@" || { echo "::error title=tar::failed"; exit 1; }
KEY=$(openssl rand -hex 32)
openssl enc -aes-256-cbc -pbkdf2 -iter 100000 -salt -in "$WORK/out.tgz" -out "$WORK/out.tgz.enc" -pass "pass:$KEY" \
  || { echo "::error title=encrypt::openssl enc failed"; exit 1; }
printf '%s' "$KEY" > "$WORK/key.txt"
openssl pkeyutl -encrypt -pubin -inkey "$KEYFILE" -pkeyopt rsa_padding_mode:oaep -in "$WORK/key.txt" -out "$WORK/key.enc" \
  || { echo "::error title=encrypt key::openssl pkeyutl failed"; exit 1; }
rm -f "$WORK/key.txt"
REF="refs/ui-out/${GITHUB_SHA:0:12}"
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
  commit -q -m "UI probe output for ${GITHUB_SHA:0:12} (encrypted, throwaway)"
URL="https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"
clean() { echo "$1" | tr '\n' ' ' | sed "s/${GITHUB_TOKEN}/***/g" | cut -c1-900; }
# GitHub refuses the ref itself (git's hidden refs, rulesets, hooks, permissions): a retry will not change that
REFUSED='hidden ref|rule violation|declined|denied|forbidden|protected|not allowed|refusing'
# server-side and network failures, also when GitHub reports them as "[remote rejected]": worth another try, never a
# reason for a branch. Anything not known as a refusal is tried again and ends in an error, not in a branch.
TRANSIENT='internal server error|commit_refs|unpacker error|unpack failed|failed to update ref|cannot lock ref|timed out|timeout'
refused() { echo "$1" | grep -qiE "$REFUSED" && ! echo "$1" | grep -qiE "$TRANSIENT"; }
# push_ref <ref>: up to 3 tries, 15 and 30 s apart; a refusal ends at once. git's output of the last try stays in ERR.
push_ref() {
  local try
  for try in 1 2 3; do
    ERR=$(git push -f "$URL" "HEAD:$1" 2>&1) && return 0
    refused "$ERR" && return 1
    [ "$try" -lt 3 ] && sleep $((try * 15))
  done
  return 1
}
if ! push_ref "$REF"; then
  if ! refused "$ERR"; then
    echo "::error title=push $REF::$(clean "$ERR")"
    exit 1
  fi
  echo "::warning title=push $REF refused - using a branch::$(clean "$ERR")"
  REF="refs/heads/ci/ui-out/${GITHUB_SHA:0:12}"
  if ! push_ref "$REF"; then
    echo "::error title=push $REF::$(clean "$ERR")"
    exit 1
  fi
fi
echo "::notice title=out::$REF $(stat -c %s "$WORK/out.tgz.enc") bytes"
