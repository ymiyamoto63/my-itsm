#!/usr/bin/env bash
set -euo pipefail

directory=${1:?usage: deploy/backup.sh <directory> [days to keep]}
keep_days=${2:-14}
read -r -a compose <<< "${COMPOSE:-docker compose}"

mkdir -p "$directory"
file="$directory/my-itsm-$(date -u +%Y%m%dT%H%M%SZ).dump"
"${compose[@]}" exec -T db sh -c 'pg_dump --username="$POSTGRES_USER" --dbname="$POSTGRES_DB" --format=custom' \
  > "$file.partial"
mv "$file.partial" "$file"
find "$directory" -name 'my-itsm-*.dump' -mtime "+$keep_days" -delete
echo "$file"
