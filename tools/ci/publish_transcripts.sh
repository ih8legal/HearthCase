#!/usr/bin/env bash
# Puts what transcripts.py has found on the transcripts branch, where the next card list takes it from. Like the card
# list, it replaces the branch's only commit, so the repo stays small.
#
#   bash tools/ci/publish_transcripts.sh transcripts.json heard.json
set -euo pipefail
branch=transcripts
stored() { gzip -9 -n -c "$1" | git hash-object -w --stdin; }
readme=$(git hash-object -w --stdin << END
What two speech models heard in Hearthstone's sounds. \`transcripts.json\` only has the words that they agree on, and ""
if they don't. \`heard.json\` has what each of them heard. See \`tools/transcripts.py\`.
The "Transcripts" job makes this and replaces the branch each time, so don't change anything here by hand.
END
)
tree=$(printf '100644 blob %s\tREADME.md\n100644 blob %s\theard.json.gz\n100644 blob %s\ttranscripts.json.gz\n' \
  "$readme" "$(stored "$2")" "$(stored "$1")" | git mktree)
bot='github-actions[bot]'
email='41898282+github-actions[bot]@users.noreply.github.com'
commit=$(git -c user.name="$bot" -c user.email="$email" commit-tree "$tree" -m "$(jq length "$1") sounds")
git push -q --force origin "$commit:refs/heads/$branch"
echo "Published $(jq length "$1") sounds"
