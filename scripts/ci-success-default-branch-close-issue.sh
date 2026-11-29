#!/usr/bin/env bash
set -euo pipefail

if [ -z "${REPOSITORY:-}" ]; then
  echo "REPOSITORY environment variable is required" >&2
  exit 1
fi
if [ -z "${ISSUE_TITLE:-}" ]; then
  echo "ISSUE_TITLE environment variable is required" >&2
  exit 1
fi
if [ -z "${RUN_URL:-}" ]; then
  echo "RUN_URL environment variable is required" >&2
  exit 1
fi
if [ -z "${HEAD_SHA:-}" ]; then
  echo "HEAD_SHA environment variable is required" >&2
  exit 1
fi
if [ -z "${HEAD_BRANCH:-}" ]; then
  echo "HEAD_BRANCH environment variable is required" >&2
  exit 1
fi

CURRENT_HEAD_SHA=$(gh api "repos/$REPOSITORY/commits/$HEAD_BRANCH" --jq .sha)
if [ "$CURRENT_HEAD_SHA" != "$HEAD_SHA" ]; then
  echo "Skipped close: run for ${HEAD_SHA} is not the current default-branch head of ${HEAD_BRANCH} (${CURRENT_HEAD_SHA})."
  exit 0
fi

BODY="CI succeeded on the default branch. [View the successful run](${RUN_URL})"

EXISTING_ISSUE_NUMBER=$(gh issue list \
  --repo "$REPOSITORY" \
  --state open \
  --search "$ISSUE_TITLE in:title" \
  --json number,title,author \
  | jq -r --arg title "$ISSUE_TITLE" '.[] | select(.title == $title and .author.login == "app/github-actions") | .number' \
  | head -n1)

if [ -n "$EXISTING_ISSUE_NUMBER" ]; then
  gh issue comment "$EXISTING_ISSUE_NUMBER" \
    --repo "$REPOSITORY" \
    --body "$BODY"
  gh issue close "$EXISTING_ISSUE_NUMBER" \
    --repo "$REPOSITORY" \
    --reason completed
  CURRENT_HEAD_SHA=$(gh api "repos/$REPOSITORY/commits/$HEAD_BRANCH" --jq .sha)
  if [ "$CURRENT_HEAD_SHA" != "$HEAD_SHA" ]; then
    gh issue reopen "$EXISTING_ISSUE_NUMBER" --repo "$REPOSITORY"
    echo "Notice reopened because the default-branch head moved during close: ${HEAD_SHA} -> ${CURRENT_HEAD_SHA}."
  fi
fi
