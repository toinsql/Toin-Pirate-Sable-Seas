#!/usr/bin/env bash
# Baixa o Create Big Cannons e a Ritchie's Projectile Library para os testes, só pela API do Modrinth.
#   tools/ship-test/fetch-cannons.sh <pasta>
set -euo pipefail
out=${1:-run/cannons}
mkdir -p "$out"
grab() {
  local url
  url=$(curl -fsSL --retry 4 -A 'sable-seas-tests' -G "https://api.modrinth.com/v2/project/$1/version" \
    --data-urlencode 'loaders=["neoforge"]' --data-urlencode 'game_versions=["1.21.1"]' \
    | jq -r --arg v "$2" 'first(.[] | select(.version_number | contains($v)) | .files[] | select(.primary) | .url) // empty')
  [ -n "$url" ] || { echo "sem $1 $2 no Modrinth"; return 1; }
  curl -fsSL --retry 4 -o "$out/$3-$2.jar" "$url"
  echo "$1 $2 <- $url"
}
grab create-big-cannons 5.11.7 createbigcannons
grab ritchies-projectile-library 2.1.2 ritchiesprojectilelib
