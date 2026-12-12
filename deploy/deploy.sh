#!/usr/bin/env bash
set -euo pipefail

tag="${1:?usage: deploy.sh <image-tag>}"
app_dir="$(cd "$(dirname "$0")/.." && pwd)"
cd "$app_dir"

gunzip -c images.tar.gz | docker load
rm -f images.tar.gz
compose_file=compose.yaml:deploy/compose.deploy.yaml
app_host="$(sed -n 's#^APP_BASE_URL=https://\([^/:]*\).*#\1#p' .env)"
if [ -n "$app_host" ]; then
  compose_file="$compose_file:deploy/compose.https.yaml"
fi
sed -i '/^IMAGE_TAG=/d; /^COMPOSE_FILE=/d; /^APP_HOST=/d' .env
printf 'IMAGE_TAG=%s\nCOMPOSE_FILE=%s\nAPP_HOST=%s\n' "$tag" "$compose_file" "$app_host" >> .env

docker compose up \
  --detach --no-build --remove-orphans --wait --wait-timeout 600

docker images --format '{{.Repository}}:{{.Tag}}' \
  | awk -F: -v tag="$tag" '($1 == "my-itsm-backend" || $1 == "my-itsm-web") && $2 != tag' \
  | xargs -r docker rmi
docker image prune --force
