#!/usr/bin/env bash
# Abre o mundo num cliente, espera a porta e entra com o segundo. Precisa de Xvfb.
set -uo pipefail
root=$PWD/build/lan md=$PWD/build/moddev
start() {
  local role=$1 mem=$2
  (cd "$root/$role" && exec xvfb-run -a -s "-screen 0 854x480x24" java "-Xmx$mem" @launch.txt "@$md/lan${role}RunVmArgs.txt" "@$md/lan${role}RunProgramArgs.txt") > "$root/$role.log" 2>&1 &
}
start Host 4G; host=$!
for _ in $(seq 1 300); do [ -f "$root/open" ] && break; kill -0 $host 2>/dev/null || break; sleep 1; done
[ -f "$root/open" ] || { echo "o mundo nao abriu"; tail -40 "$root/Host.log"; kill $host 2>/dev/null; exit 1; }
start Guest 3G; guest=$!
wait $host; sleep 5; kill $guest 2>/dev/null
wait $guest 2>/dev/null
exit 0
