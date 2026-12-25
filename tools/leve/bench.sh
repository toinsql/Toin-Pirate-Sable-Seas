#!/usr/bin/env bash
# Mede as mesmas cenas no código de antes (tools/leve/BASE) e no de agora, uma vez cada, na mesma máquina.
#   tools/leve/bench.sh <cenas> [variantes]
#   variantes: antes, agora, agora:FRACO ... (padrão: antes agora:BONITO agora:FRACO)
set -uo pipefail
cenas=$1; shift
[ $# -eq 0 ] && set -- antes agora:BONITO agora:FRACO
here=$PWD; mkdir -p out/fotos
opts=(); [ -n "${JANELA:-}" ] && opts+=("-Pjanela=$JANELA"); [ -n "${FOTOS:-}" ] && opts+=(-Pfotos)
[ -n "${MEMORIA:-}" ] && mkdir -p "$here/heap" && opts+=("-Pfoto_memoria=$here/heap")
for v in "$@"; do
  code=${v%%:*} perfil=; case "$v" in *:*) perfil=${v#*:} ;; esac
  dir=$here
  if [ "$code" = antes ]; then
    dir=$here/../leve-antes
    if [ ! -d "$dir" ]; then
      git fetch -q --depth 1 origin "$(cat tools/leve/BASE)" && git worktree add -q --detach "$dir" "$(cat tools/leve/BASE)" || exit 1
      mkdir -p "$dir/run/cannons"; cp run/cannons/*.jar "$dir/run/cannons/"
    fi
    rm -rf "$dir/tools/leve"; cp -r tools/leve "$dir/tools/leve"
  fi
  name=$(printf '%s' "$v" | tr ':' '-')
  echo "==== $name"
  # Só servidor: os ensaios de custo da junção, sem ninguém desenhando ao lado.
  if [ -n "${PURO:-}" ]; then
    for volta in 1 2; do
      (cd "$dir" && chmod +x gradlew && timeout -k 20 900 ./gradlew --console=plain -I tools/juncao/verify-junto.gradle runJointTrial "-Ptests=$cenas") > "out/$name-$volta.log" 2>&1 || echo "exit $?" >> "out/$name-$volta.log"
      grep -hE '^JUNTO (custo|perfil|tudo)|error:|^exit ' "out/$name-$volta.log" | cut -c1-1500 | sed "s/^JUNTO/PURO $name $volta/" > "out/$name-$volta.txt"
      gzip -f "out/$name-$volta.log"
    done
    continue
  fi
  (cd "$dir" && rm -rf build/leve && chmod +x gradlew && timeout -k 20 "${TEMPO:-1500}" xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew --console=plain -I tools/leve/leve.gradle runLeve \
     "-Pcenas=$cenas" "-Pvariante=$name" "-Pperfil=$perfil" "${opts[@]}") > "out/$name.log" 2>&1 || echo "exit $?" >> "out/$name.log"
  cp "$dir"/build/leve/screenshots/*.png out/fotos/ 2>/dev/null
  cp "$dir"/build/leve/crash-reports/*.txt out/ 2>/dev/null
  grep -hE '^LEVE |error:|^exit |Caused by|FAIL' "out/$name.log" | cut -c1-6000 > "out/$name.txt"
  gzip -f "out/$name.log"
  for h in heap/*.hprof; do [ -f "$h" ] && java -Xmx6g tools/leve/Heap.java "$h" > "out/memoria-$(basename "$h" .hprof).txt" 2>&1; rm -f "$h"; done
done
cat out/*.txt | grep -E 'medida|memoria|texturas|FAIL|exit|error:|mediana' | cut -c1-1500
! grep -qE 'FAIL|^exit|error:' out/*.txt
