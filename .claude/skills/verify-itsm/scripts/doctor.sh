#!/usr/bin/env bash
set -uo pipefail
root="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
state="${VERIFY_ITSM_STATE:-/tmp/verify-itsm}"
fail=0
say() {
  printf '%s %s\n' "$1" "$2"
  if [ "$1" = NG ]; then fail=1; fi
  return 0
}

if [ ! -f "$state/instance.env" ]; then
  say NG "no instance started by launch.sh ($state/instance.env is missing)"
  exit 1
fi
. "$state/instance.env"
say OK "mode $MODE, base $BASE_URL"

if [ "$MODE" = dev ]; then
  for part in backend frontend; do
    if kill -0 "$(cat "$state/$part.pid" 2>/dev/null)" 2>/dev/null; then say OK "$part process is ours and running"; else say NG "$part process is gone (see $state/$part.log)"; fi
  done
else
  running="$(docker compose --project-directory "$root" -p my-itsm-verify ps --status running --services 2>/dev/null | sort | tr '\n' ' ')"
  [ "$running" = "backend db mailpit web " ] && say OK "compose services running: $running" || say NG "compose services running: '$running'"
fi

curl -fsS -o /dev/null --max-time 5 http://localhost:8080/readyz && say OK "backend ready (/readyz)" || say NG "backend not ready"
curl -fsS --max-time 5 "$BASE_URL" | grep -q '<div id="app"' && say OK "web serves the app" || say NG "web does not serve the app at $BASE_URL"
code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 5 -H 'Authorization: Bearer mitsm_dev-admin-api-token' "${BASE_URL}api/departments")"
[ "$code" = 200 ] && say OK "dev data loaded (admin API token works)" || say NG "admin API token got HTTP $code (dev data missing or token expired)"

if [ "$COMMIT" != "$(git -C "$root" rev-parse HEAD)" ] || [ -n "$(git -C "$root" status --porcelain -- backend/src frontend/src)" ]; then
  say WARN "the code changed since launch ($COMMIT); dev mode reloads the frontend only, relaunch to test backend changes"
fi
exit $fail
