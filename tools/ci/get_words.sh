#!/usr/bin/env bash
# Gets what is known about the words in the sounds: what computers heard, and what people have corrected. See words.py.
# What was never made yet is left out. Any other problem has to stop this, or the next list would lose all of it.
set -euo pipefail
get() {
  local from="https://raw.githubusercontent.com/$GITHUB_REPOSITORY/$1" to
  to=$(basename "$1")
  rm -f "$to" "${to%.gz}"
  local status
  status=$(curl -sS --retry 5 --retry-all-errors -o "$to" -w '%{http_code}' "$from") || status=none
  if [ "$status" = 200 ]; then
    if [[ "$to" == *.gz ]]; then gunzip -f "$to"; fi
  elif [ "$status" = 404 ]; then
    rm -f "$to"
    echo "There is no $1 yet."
  else
    echo "::error::$1 couldn't be downloaded ($status)."
    exit 1
  fi
}
get transcripts/transcripts.json.gz
get transcripts/heard.json.gz
get words/corrections.txt
get words/people.json
