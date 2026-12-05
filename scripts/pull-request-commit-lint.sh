#!/usr/bin/env bash
set -uo pipefail

FROM_REF="$DEFAULT_BRANCH_REF"
echo "Computed commit-lint range start (--from): $FROM_REF"
TO_REF="$(git rev-parse HEAD)"
if [ -n "$PR_HEAD_SHA" ] && git cat-file -e "$PR_HEAD_SHA^{commit}" 2>/dev/null; then
  TO_REF="$PR_HEAD_SHA"
fi
echo "Computed commit-lint range end (--to): $TO_REF"
"$COMMITLINT_BIN" --from="$FROM_REF" --to="$TO_REF" --config "$COMMITLINT_CONFIG"
