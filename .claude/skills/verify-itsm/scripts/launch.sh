#!/usr/bin/env bash
set -euo pipefail
mode="${1:-compose}"
root="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
state="${VERIFY_ITSM_STATE:-/tmp/verify-itsm}"

if [ -f "$state/instance.env" ]; then
  echo "an instance is already running (see $state/instance.env); run doctor.sh, or cleanup.sh first" >&2
  exit 1
fi
for port in 8080 5173; do
  if curl -s -o /dev/null --max-time 2 "http://localhost:$port/"; then
    echo "port $port is already in use by something this script did not start; stop it or drive that instance by hand" >&2
    exit 1
  fi
done
mkdir -p "$state"

wait_for() {
  for _ in $(seq 1 "$2"); do
    if curl -fs -o /dev/null --max-time 2 "$1"; then return 0; fi
    sleep 2
  done
  echo "not ready: $1 (logs in $state)" >&2
  return 1
}

case "$mode" in
  compose)
    docker compose --project-directory "$root" -p my-itsm-verify up --build --detach --wait
    printf 'MODE=compose\nBASE_URL=http://localhost:8080/\nCOMMIT=%s\n' "$(git -C "$root" rev-parse HEAD)" > "$state/instance.env"
    ;;
  dev)
    (cd "$root/backend" && setsid sh -c 'echo $$ > "$1"; exec ./mvnw -B -q spring-boot:test-run' _ "$state/backend.pid" > "$state/backend.log" 2>&1 &)
    wait_for http://localhost:8080/readyz 240
    (cd "$root/frontend" && setsid sh -c 'echo $$ > "$1"; exec npx vite --port 5173 --strictPort' _ "$state/frontend.pid" > "$state/frontend.log" 2>&1 &)
    wait_for http://localhost:5173/ 60
    printf 'MODE=dev\nBASE_URL=http://localhost:5173/\nCOMMIT=%s\n' "$(git -C "$root" rev-parse HEAD)" > "$state/instance.env"
    ;;
  *)
    echo "usage: launch.sh [compose|dev]" >&2
    exit 2
    ;;
esac
cat "$state/instance.env"
