#!/usr/bin/env bash
set -uo pipefail
root="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
state="${VERIFY_ITSM_STATE:-/tmp/verify-itsm}"
[ -f "$state/instance.env" ] && . "$state/instance.env"

for part in frontend backend; do
  pid="$(cat "$state/$part.pid" 2>/dev/null)"
  if [ -n "$pid" ] && kill -0 -- "-$pid" 2>/dev/null; then
    kill -- "-$pid" 2>/dev/null
    for _ in $(seq 1 30); do kill -0 -- "-$pid" 2>/dev/null || break; sleep 1; done
    kill -KILL -- "-$pid" 2>/dev/null
    echo "stopped $part (process group $pid)"
  fi
done
if [ "${MODE:-}" = compose ]; then
  docker compose --project-directory "$root" -p my-itsm-verify down --volumes
fi
rm -rf "$state"
echo "evidence kept in $root/.verify-evidence/"
