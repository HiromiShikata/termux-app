#!/usr/bin/env bash
set -euo pipefail

title=$(gh api "repos/$REPOSITORY/pulls/$PR_NUMBER" --jq .title)
types='build|chore|ci|docs|feat|fix|perf|refactor|revert|style|test|autogen|prep|adapt'

pattern="^($types)(\\([^()]+\\))?(!)?: [^[:upper:]].*$"
if [[ ! "$title" =~ $pattern ]]; then
  printf 'Invalid pull request title: %s\n' "$title" >&2
  exit 1
fi
