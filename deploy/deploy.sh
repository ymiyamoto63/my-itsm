#!/usr/bin/env bash
set -euo pipefail

tag="${1:?usage: deploy.sh <image-tag>}"
app_dir="$(cd "$(dirname "$0")/.." && pwd)"
cd "$app_dir"

gunzip -c images.tar.gz | docker load
rm -f images.tar.gz
sed -i '/^IMAGE_TAG=/d' .env
printf 'IMAGE_TAG=%s\n' "$tag" >> .env

docker compose -f compose.yaml -f deploy/compose.deploy.yaml up \
  --detach --no-build --remove-orphans --wait --wait-timeout 600

docker images --format '{{.Repository}}:{{.Tag}}' \
  | awk -F: -v tag="$tag" '($1 == "my-itsm-backend" || $1 == "my-itsm-web") && $2 != tag' \
  | xargs -r docker rmi
docker image prune --force
