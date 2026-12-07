#!/usr/bin/env bash
set -euo pipefail

app_user="${1:?usage: bootstrap.sh <user> <app-dir> <base-url>}"
app_dir="${2:?usage: bootstrap.sh <user> <app-dir> <base-url>}"
base_url="${3:?usage: bootstrap.sh <user> <app-dir> <base-url>}"

install_docker() {
  apt-get update
  apt-get install -y ca-certificates curl openssl
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  . /etc/os-release
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu ${VERSION_CODENAME} stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update
  DEBIAN_FRONTEND=noninteractive apt-get install -y \
    docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
}

configure_docker_logs() {
  if [ -f /etc/docker/daemon.json ]; then return; fi
  install -d /etc/docker
  printf '%s\n' '{ "log-driver": "json-file", "log-opts": { "max-size": "10m", "max-file": "3" } }' \
    > /etc/docker/daemon.json
  systemctl restart docker
}

add_swap_on_small_machines() {
  local memory_kb
  memory_kb="$(awk '/^MemTotal:/ { print $2 }' /proc/meminfo)"
  if [ -n "$(swapon --show --noheadings)" ] || [ "$memory_kb" -ge 4000000 ]; then return; fi
  fallocate -l 2G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
}

set_env() {
  local file="$1" key="$2" value="$3"
  sed -i "/^${key}=/d" "$file"
  printf '%s=%s\n' "$key" "$value" >> "$file"
}

set_env_once() {
  local file="$1" key="$2"
  grep -q "^${key}=" "$file" || set_env "$file" "$key" "$(openssl rand -hex 24)"
}

if ! command -v docker > /dev/null || ! docker compose version > /dev/null 2>&1; then
  install_docker
fi
systemctl enable --now docker
configure_docker_logs
usermod -aG docker "$app_user"
add_swap_on_small_machines

install -d -o "$app_user" -g "$app_user" "$app_dir" "$app_dir/deploy"
env_file="$app_dir/.env"
touch "$env_file"
chown root:root "$env_file"
chmod 600 "$env_file"
set_env_once "$env_file" POSTGRES_PASSWORD
set_env_once "$env_file" APP_DB_PASSWORD
set_env_once "$env_file" APP_INBOUND_MAIL_TOKEN
set_env "$env_file" APP_BASE_URL "$base_url"
