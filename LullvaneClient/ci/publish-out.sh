#!/bin/bash
# Hands CI output (the API dump, screenshots, logs) to the cloud session that builds this mod. The session cannot reach
# GitHub's artifact storage, only git, so the files go to a throwaway branch ci/lv-out/<sha> - encrypted with the
# session's public key (ci/out-key.pub, an RSA public key; the private half stays in the session), so nothing readable
# lands in the repository.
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
BRANCH="ci/lv-out/${GITHUB_SHA:0:12}"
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
if ! ERR=$(git push -f "$URL" "HEAD:refs/heads/$BRANCH" 2>&1); then
  echo "::error title=push $BRANCH::$(echo "$ERR" | tr '\n' ' ' | sed "s/${GITHUB_TOKEN}/***/g" | cut -c1-900)"
  BRANCH="lv-out-${GITHUB_SHA:0:12}"
  if ! ERR=$(git push -f "$URL" "HEAD:refs/heads/$BRANCH" 2>&1); then
    echo "::error title=push $BRANCH::$(echo "$ERR" | tr '\n' ' ' | sed "s/${GITHUB_TOKEN}/***/g" | cut -c1-900)"
    exit 1
  fi
fi
echo "::notice title=out::$BRANCH $(stat -c %s "$WORK/out.tgz.enc") bytes"
