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
  | grep -E '^my-itsm-(backend|web):' \
  | grep -v ":${tag}\$" \
  | xargs -r docker rmi
docker image prune --force
