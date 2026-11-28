#!/usr/bin/env bash
set -uo pipefail

if [ "$#" -eq 0 ]; then
  echo "usage: $0 <command> [args...]" >&2
  exit 2
fi

pattern='(^|[^[:alnum:]_])(WARN|WARNING|ERROR)([^[:alnum:]_]|$)|^npm warn|\[Vue warn\]|[Ww]arning:|^\(!\) |\[(warn|error|crit|alert|emerg)\]'
log=$(mktemp)
trap 'rm -f "$log"' EXIT

"$@" 2>&1 | tee "$log"
status=${PIPESTATUS[0]}
if [ "$status" -ne 0 ]; then
  exit "$status"
fi

if grep -nE "$pattern" "$log" >&2; then
  echo "::error::'$*' printed the warnings above. Fix their cause; do not hide them." >&2
  exit 1
fi
