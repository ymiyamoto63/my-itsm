#!/usr/bin/env bash
set -uo pipefail

if [ "$#" -eq 0 ]; then
  echo "usage: $0 <command> [args...]" >&2
  exit 2
fi

log_dir=${QUIET_LOG_DIR:-${TMPDIR:-/tmp}/quiet-logs}
mkdir -p "$log_dir"
log=$(mktemp "$log_dir/$(date +%Y%m%d-%H%M%S)-XXXXXX.log")

"$@" > "$log" 2>&1
status=$?
if [ "$status" -eq 0 ]; then
  echo "ok: $* (log: $log)"
  exit 0
fi

pattern='ERROR|FAIL|Tests run:.*(Failures|Errors): [1-9]|[Ww]arning|WARN|✗|×|::error::'
echo "failed with $status: $* (full log: $log)"
echo "--- lines with errors or warnings (first 80) ---"
grep -nE "$pattern" "$log" | head -n 80
echo "--- last 40 lines ---"
tail -n 40 "$log"
exit "$status"
