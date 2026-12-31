#!/usr/bin/env bash
# Puts what transcripts.py has found on the transcripts branch, where the next card list takes it from. Like the card
# list, it replaces the branch's only commit, so the repo stays small.
#
#   bash tools/ci/publish_transcripts.sh transcripts.json
set -euo pipefail
branch=transcripts
zipped=$(gzip -9 -n -c "$1" | git hash-object -w --stdin)
readme=$(git hash-object -w --stdin << END
What is said in Hearthstone's sounds, as far as two speech models agree on it. "" means that they don't.
The "Transcripts" job makes this and replaces the branch each time, so don't change anything here by hand.
END
)
tree=$(printf '100644 blob %s\tREADME.md\n100644 blob %s\ttranscripts.json.gz\n' "$readme" "$zipped" | git mktree)
bot='github-actions[bot]'
email='41898282+github-actions[bot]@users.noreply.github.com'
commit=$(git -c user.name="$bot" -c user.email="$email" commit-tree "$tree" -m "$(jq length "$1") sounds")
git push -q --force origin "$commit:refs/heads/$branch"
echo "Published $(jq length "$1") sounds"
