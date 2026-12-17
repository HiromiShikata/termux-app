#!/usr/bin/env bash
set -uo pipefail

GITLEAKS_BIN="${GITLEAKS_BIN:-./gitleaks}"
GITLEAKS_LOG="${GITLEAKS_LOG:-$(mktemp)}"

GIT_AUTH_HEADER=$(printf 'x-access-token:%s' "$GIT_AUTH_TOKEN" | base64 -w0)
echo "::add-mask::$GIT_AUTH_HEADER"
export GIT_CONFIG_COUNT=1
export GIT_CONFIG_KEY_0="http.https://github.com/.extraheader"
export GIT_CONFIG_VALUE_0="AUTHORIZATION: basic $GIT_AUTH_HEADER"

"$GITLEAKS_BIN" detect --no-color \
  --log-opts="$BASE_SHA..$HEAD_SHA" \
  --config=.gitleaks.toml \
  --verbose \
  --redact 2>&1 | tee "$GITLEAKS_LOG"
gitleaks_status=${PIPESTATUS[0]}
if [ "$gitleaks_status" -ne 0 ]; then
  exit "$gitleaks_status"
fi
if grep -q ' ERR ' "$GITLEAKS_LOG"; then
  echo "gitleaks reported an error, so the pull request commits were not fully scanned" >&2
  exit 1
fi
