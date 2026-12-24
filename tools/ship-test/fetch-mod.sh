#!/usr/bin/env bash
# Baixa mods do Modrinth para os testes, só pela API oficial.
#   tools/ship-test/fetch-mod.sh <pasta> <slug>[@versão] ...
set -euo pipefail
out=$1; shift
mkdir -p "$out"
api=https://api.modrinth.com/v2
for want in "$@"; do
  slug=${want%@*} version=; [[ $want == *@* ]] && version=${want#*@}
  file=$(curl -fsSL --retry 4 -A 'sable-seas-tests' -G "$api/project/$slug/version" --data-urlencode 'game_versions=["1.21.1"]' \
    | jq -c --arg v "$version" 'first(.[] | select($v=="" or .version_number==$v) | select((.loaders|index("neoforge")) or (.loaders|index("iris")))) | first(.files[]|select(.primary))')
  curl -fsSL --retry 4 -A 'sable-seas-tests' -o "$out/$(jq -r .filename <<<"$file")" "$(jq -r .url <<<"$file")"
  (cd "$out" && jq -r '.hashes.sha512+"  "+.filename' <<<"$file" | sha512sum -c -)
done
