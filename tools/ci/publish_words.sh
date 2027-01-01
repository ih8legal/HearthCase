#!/usr/bin/env bash
# Puts the tables with what is said in every sound on the "words" branch, next to the corrections. Unlike the other
# branches it keeps its history, so every change can be found and undone. Does nothing if nothing has changed.
#
#   bash tools/ci/publish_words.sh table
set -euo pipefail
tables=$(realpath "$1")
here=$(mktemp -d)
bot='github-actions[bot]'
email='41898282+github-actions[bot]@users.noreply.github.com'
# Somebody may be writing a correction at the same time. Then this starts again with it.
for attempt in 1 2 3; do
  rm -rf "$here"
  if [ -n "$(git ls-remote --heads origin words)" ]; then
    git fetch -q --depth 1 origin words
    git worktree prune
    git worktree add -q --detach "$here" FETCH_HEAD
  else
    git worktree prune
    git worktree add -q --detach "$here"
    # After a push that failed, a branch of this name would still be there.
    git -C "$here" checkout -q --orphan "words-$$-$attempt"
    git -C "$here" rm -rqf .
    cp tools/ci/words/* "$here"/
  fi
  rm -rf "$here/table"
  cp -r "$tables" "$here/table"
  git -C "$here" add -A
  if git -C "$here" diff --cached --quiet; then
    echo "The words are still the same"
    exit 0
  fi
  git -C "$here" diff --cached --shortstat
  git -C "$here" -c user.name="$bot" -c user.email="$email" commit -qm "What is said in the sounds, $(date -u +%F)"
  if git -C "$here" push -q origin HEAD:refs/heads/words; then
    echo "Published"
    exit 0
  fi
done
echo "::error::The words couldn't be published."
exit 1
