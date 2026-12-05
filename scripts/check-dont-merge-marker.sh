#!/usr/bin/env bash
set -uo pipefail

directory=${1:-.}
marker='DONTMERGE'
script_path="$directory/scripts/check-dont-merge-marker.sh"
result=$(find "$directory" -type f ! -name '*.snap' -exec grep -aHn "$marker" {} + 2>/dev/null || true)
status=0
while IFS=: read -r file line content; do
  [ -n "$file" ] || continue
  trimmed=$(printf '%s' "$content" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')
  if { [ "$file" = "$directory/.github/workflows/umino-project.yml" ] ||
       [ "$file" = "$directory/.github/workflows/commit-lint.yml" ] ||
       [ "$file" = "$directory/scripts/check-dont-merge-marker.sh" ]; } &&
     { [ "$trimmed" = "- name: Check for $marker" ] ||
       [ "$trimmed" = "-exec grep -Hn '$marker' {} \\;)" ] ||
       [ "$trimmed" = "marker='$marker'" ]; }; then
    :
  else
    printf '%s:%s:%s\n' "$file" "$line" "$content"
    status=1
  fi
done <<< "$result"
exit "$status"
