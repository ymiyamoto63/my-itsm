#!/usr/bin/env bash
set -euo pipefail

directory=${1:?usage: deploy/restore-drill.sh <backup directory>}
read -r -a compose <<< "${COMPOSE:-docker compose}"
here=$(dirname "$0")
drill=restore_drill

dump=$("$here/backup.sh" "$directory")
"$here/restore.sh" "$dump" "$drill"

counts() {
  "${compose[@]}" exec -T -e TARGET="$1" db sh -c \
    'psql --username="$POSTGRES_USER" --dbname="${TARGET:-$POSTGRES_DB}" --tuples-only --no-align --set ON_ERROR_STOP=1' <<'SQL'
SELECT format('SELECT %L || '' '' || count(*) FROM public.%I', table_name, table_name)
FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE'
ORDER BY table_name
\gexec
SQL
}

live=$(counts "")
restored=$(counts "$drill")
"${compose[@]}" exec -T -e TARGET="$drill" db sh -c \
  'psql --username="$POSTGRES_USER" --dbname=postgres --quiet --command="DROP DATABASE \"$TARGET\" WITH (FORCE)"'
if [ "$live" != "$restored" ]; then
  diff <(echo "$live") <(echo "$restored") >&2 || true
  echo "the restored database differs from the live one" >&2
  exit 1
fi
echo "restored $(echo "$restored" | wc -l) tables from $dump with the same row counts"
