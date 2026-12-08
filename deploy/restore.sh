#!/usr/bin/env bash
set -euo pipefail

dump=${1:?usage: deploy/restore.sh <dump file> [database]}
database=${2:-}
read -r -a compose <<< "${COMPOSE:-docker compose}"

if [ -z "$database" ]; then
  "${compose[@]}" stop backend
fi
"${compose[@]}" exec -T -e TARGET="$database" db sh -c '
  set -e
  export PGOPTIONS="-c client_min_messages=warning"
  target=${TARGET:-$POSTGRES_DB}
  psql --username="$POSTGRES_USER" --dbname=postgres --quiet --set ON_ERROR_STOP=1 \
    --command="DROP DATABASE IF EXISTS \"$target\" WITH (FORCE)" \
    --command="CREATE DATABASE \"$target\""
  pg_restore --username="$POSTGRES_USER" --dbname="$target" --no-owner --role="$POSTGRES_USER" --exit-on-error
' < "$dump"
if [ -z "$database" ]; then
  "${compose[@]}" start backend
fi
