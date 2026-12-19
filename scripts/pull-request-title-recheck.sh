#!/usr/bin/env bash
set -euo pipefail

PR_NUMBER="${PR_NUMBER:-$(jq -r '.pull_request.number // empty' "$GITHUB_EVENT_PATH")}"
run_json=$(gh run list --workflow umino-project.yml -R "$REPOSITORY" --commit "$HEAD_SHA" --event pull_request --limit 1 --json databaseId,status)
run_id=$(jq -r '.[0].databaseId // empty' <<< "$run_json")
if [[ -z "$run_id" ]]; then
  echo "No umino-project.yml run found for $HEAD_SHA; title recheck is not required"
  exit 0
fi

status=$(jq -r '.[0].status' <<< "$run_json")
for attempt in {1..30}; do
  [[ "$status" == completed ]] && break
  if (( attempt == 30 )); then
    echo "umino-project.yml run $run_id did not complete in time" >&2
    exit 1
  fi
  sleep 10
  status=$(gh run view "$run_id" -R "$REPOSITORY" --json status --jq .status)
done

current_head_sha=$(gh api "repos/$REPOSITORY/pulls/$PR_NUMBER" --jq .head.sha)
if [[ "$current_head_sha" != "$HEAD_SHA" ]]; then
  echo "Pull request head moved from $HEAD_SHA to $current_head_sha; title recheck is not required"
  exit 0
fi

gh run rerun "$run_id" -R "$REPOSITORY"
