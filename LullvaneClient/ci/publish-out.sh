#!/bin/bash
# Hands CI output (the API dump, screenshots, logs) to the cloud session that builds this mod. The session cannot reach
# GitHub's artifact storage, only git, so the files go to a throwaway branch ci/lv-out/<sha> - encrypted with the
# session's public key (ci/out-key.pub.pem), so nothing readable lands in the public repository.
#   publish-out.sh <dir-or-file>...
set -eu
[ "$#" -gt 0 ] || exit 0
WORK=$(mktemp -d)
tar czf "$WORK/out.tgz" "$@"
KEY=$(openssl rand -hex 32)
openssl enc -aes-256-cbc -pbkdf2 -iter 100000 -salt -in "$WORK/out.tgz" -out "$WORK/out.tgz.enc" -pass "pass:$KEY"
printf '%s' "$KEY" | openssl pkeyutl -encrypt -pubin -inkey ci/out-key.pub.pem -pkeyopt rsa_padding_mode:oaep -out "$WORK/key.enc"
BRANCH="ci/lv-out/${GITHUB_SHA:0:12}"
REPO_DIR="$WORK/repo"
mkdir -p "$REPO_DIR"
cp "$WORK/out.tgz.enc" "$WORK/key.enc" "$REPO_DIR/"
printf '%s run %s attempt %s\n' "$GITHUB_SHA" "$GITHUB_RUN_ID" "${GITHUB_RUN_ATTEMPT:-1}" > "$REPO_DIR/RUN"
cd "$REPO_DIR"
git init -q
git checkout -q --orphan out
git add .
git -c user.name="github-actions[bot]" -c user.email="41898282+github-actions[bot]@users.noreply.github.com" \
  commit -q -m "Lullvane client CI output for ${GITHUB_SHA:0:12} (encrypted, throwaway)"
git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "HEAD:refs/heads/$BRANCH"
echo "::notice title=out::$BRANCH $(stat -c %s "$WORK/out.tgz.enc") bytes"
