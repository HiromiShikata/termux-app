#!/usr/bin/env bash
set -uo pipefail

failed=0
for check in commit-lint-checkout bare-issue commit-lint-title commit-lint-run \
  gitleaks-download gitleaks-run linked-issues-checkout linked-issues dont-merge; do
  variable=$(printf '%s' "$check" | tr '[:lower:]-' '[:upper:]_')_OUTCOME
  outcome=${!variable-}
  if [[ "$outcome" != success && "$outcome" != skipped ]]; then
    printf 'Pull request check failed: %s\n' "$check"
    failed=1
  fi
done
exit "$failed"
