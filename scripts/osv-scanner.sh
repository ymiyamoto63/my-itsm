#!/usr/bin/env bash
set -euo pipefail

version=v2.7.1
sha256=fb7dab19a8bd9bbe5c3189f09d4b7ee1820c9553a23bac202648a56efd2f6ee8
binary="${RUNNER_TEMP:-${TMPDIR:-/tmp}}/osv-scanner-$version"

if [ ! -x "$binary" ]; then
  curl -fsSL --retry 4 -o "$binary.download" \
    "https://github.com/google/osv-scanner/releases/download/$version/osv-scanner_linux_amd64"
  echo "$sha256  $binary.download" | sha256sum --check --quiet
  chmod +x "$binary.download"
  mv "$binary.download" "$binary"
fi

exec "$binary" "$@"
