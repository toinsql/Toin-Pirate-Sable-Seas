#!/usr/bin/env bash
# Baixa o Create Big Cannons e as dependências dele para os testes, só pela API do Modrinth.
#   tools/ship-test/fetch-cannons.sh <pasta>
set -euo pipefail
out=${1:-run/cannons}
mkdir -p "$out"
api=https://api.modrinth.com/v2
get() { curl -fsSL --retry 4 -A 'sable-seas-tests' -G "$@"; }
versions() {
  get "$api/project/$1/version" --data-urlencode 'loaders=["neoforge"]' --data-urlencode 'game_versions=["1.21.1"]'
}
cannon=$(versions create-big-cannons | jq -c 'first(.[] | select(.version_number | contains("5.11.7")))')
url=$(jq -r 'first(.files[] | select(.primary) | .url)' <<<"$cannon")
get -o "$out/createbigcannons.jar" "$url" && echo "createbigcannons <- $url"
for id in $(jq -r '.dependencies[] | select(.dependency_type=="required") | .project_id' <<<"$cannon"); do
  slug=$(get "$api/project/$id" | jq -r .slug)
  [ "$slug" = create ] && continue
  url=$(versions "$id" | jq -r 'first(.[].files[] | select(.primary) | .url) // empty')
  [ -n "$url" ] && get -o "$out/$slug.jar" "$url" && echo "$slug <- $url"
done
