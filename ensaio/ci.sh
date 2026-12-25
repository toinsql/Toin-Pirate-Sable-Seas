#!/usr/bin/env bash
# Um trabalho de .github/workflows/calmaria.yml. O Sable Seas fica em ../mar, com os jars do Sable e do Create.
#   compila                    só o jar
#   par:navios                 o ensaio sem o Calmaria e depois com ele, na mesma máquina
#   com:rota,terreno           só com o Calmaria
#   ajuste/nada:navios         com ensaio/ajustes/nada.toml
#   sem:rota                   só sem o Calmaria
#   novo:navios                com o Calmaria e o Sable de ensaio/SABLE no lugar do 2.0.5
#   sozinho                    só com o Sable: com o Calmaria inteiro e com tudo desligado
#   junto:navios               sem o Calmaria e com ele, os dois ao lado dos mods de ensaio/VIZINHOS
#   leve:navios                par, com o Sable Seas de ensaio/LEVE (branch leve) no lugar do de ensaio/MAR
#   cliente:frota[/FRACO]      a bancada de cliente do Sable Seas (branch leve, versão de ensaio/CLIENTE), sem o Calmaria e com ele
# Ensaios: navios (1, 5 e 10 parados), porto (20), batalha, dormir, lado (pares encostados), guardar, rota, terreno, firme (um passo por tique).
set -uo pipefail
JOB=$1 kind=${1%%:*} what=
case "$JOB" in *:*) what=${JOB#*:} ;; esac
if [ "$kind" = leve ]; then
  sha=$(cat ensaio/LEVE); rm -rf mar; git fetch -q --depth 1 origin "$sha" && git worktree add -q --detach mar "$sha" || exit 1
fi
here=$PWD mar=$(cd mar && pwd)
rm -rf out; mkdir -p out
chmod +x gradlew mar/gradlew mar/tools/ship-test/*.sh
G="./gradlew --console=plain"
tenta() { for i in 1 2 3 4 5; do "$@" > out/prepara.log 2>&1 && return 0; grep -q 'error:\|warning: \[.*\] error' out/prepara.log && break; sleep $((i*15)); done; grep -A4 -E 'error:|FAILURE|went wrong' out/prepara.log | head -120; return 1; }
(cd mar && for i in 1 2 3 4 5; do $G classes > ../out/mar.log 2>&1 && exit 0; sleep $((i*15)); done; tail -30 ../out/mar.log; exit 1) || exit 1
tenta $G build -Psable_seas="$mar" || exit 1
grep -E 'warning:' out/prepara.log | head -20
cp build/libs/*.jar out/
[ "$kind" = compila ] && exit 0
if [ "$kind" = sozinho ]; then
  for v in inteiro nada; do
    aj=(); [ $v = nada ] && aj=("-Pajustes=$here/ensaio/ajustes/nada.toml")
    timeout -k 20 1200 $G -I ensaio/sozinho.gradle runSozinho -Psable_seas="$mar" "${aj[@]}" > "out/$v.log" 2>&1 || echo "exit $?" >> "out/$v.log"
    grep -hE 'CALMA|CalmariaMod|FAIL|LogTestReporter|error:|^exit|Exception|Caused by|at com.toin.calmaria|tests? (passed|failed)' "out/$v.log" | cut -c1-2000 > "out/$v.txt"
  done
  cat out/*.txt | cut -c1-400
  grep -q 'required tests passed' out/inteiro.txt && ! grep -qE 'FAIL|required tests failed|^exit [0-9]|error:' out/inteiro.txt; exit
fi
for i in 1 2 3 4; do (cd mar && tools/ship-test/fetch-cannons.sh run/cannons) > out/cannons.txt && break; sleep $((i*15)); done

if [ "$kind" = cliente ]; then
  perfis=FRACO; case "$what" in */*) perfis=${what#*/}; what=${what%%/*} ;; esac
  sudo apt-get update -qq && sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 mesa-utils libopenal1 >/dev/null
  export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe ALSOFT_DRIVERS=null
  git fetch -q --depth 1 origin "$(cat ensaio/CLIENTE)" && git worktree add -q --detach ../leve "$(cat ensaio/CLIENTE)" || exit 1
  cd ../leve; mkdir -p run/cannons out; cp "$here"/mar/run/cannons/*.jar run/cannons/
  sed -i "/^            \/\/ Four hulls with crews/{
r $here/ensaio/cliente/frota.txt
N
}" tools/leve/play/LeveBench.java
  grep -c 'case "frota"' tools/leve/play/LeveBench.java
  sed -i 's/rm -rf build\/leve \&\&/rm -rf build\/leve \&\& { [ -z "${CALMARIA:-}" ] || { mkdir -p build\/leve\/config \&\& echo "perfil = \\"$CALMARIA\\"" > build\/leve\/config\/calmaria-client.toml; }; } \&\&/' tools/leve/bench.sh
  grep -c 'calmaria-client.toml' tools/leve/bench.sh
  chmod +x gradlew tools/ship-test/*.sh tools/leve/*.sh
  for i in 1 2 3 4 5; do ./gradlew --console=plain classes > out/prepara.log 2>&1 && break; sleep $((i*15)); done
  export JANELA=${JANELA:-854x480} FOTOS=1
  for perfil in ${perfis//,/ }; do
    rm -f run/cannons/calmaria*.jar; tools/leve/bench.sh "$what" "sem:$perfil"
    cp "$here"/build/libs/calmaria*.jar run/cannons/; tools/leve/bench.sh "$what" "com:$perfil"
    # O mesmo com o perfil LEVE do Calmaria, o de PC com pouca memória.
    CALMARIA=LEVE tools/leve/bench.sh "$what" "comleve:$perfil"
  done
  cp -r out/* "$here/out/"; cd "$here"
  ! grep -qE 'FAIL|^exit|error:' out/com-*.txt; exit
fi

roda() { # nome, opções
  local name=$1; shift
  for try in 1 2 3; do
    (cd mar && timeout -k 20 1700 $G -I "$here/ensaio/mar.gradle" runCalmaria "-Pcalmaria=$here" "-Ptests=$what" "$@") > "out/$name.log" 2>&1 && break
    echo "exit $?" >> "out/$name.log"
    grep -qE 'was not found in any of the following sources|Could not (GET|HEAD|resolve|download)' "out/$name.log" || break
    sleep $((try*20))
  done
  echo "posições inválidas (NaN) que o Sable recuperou: $(grep -c 'Invalid position' "out/$name.log")" > "out/$name.txt"
  grep -hE 'CALMA|CalmariaMod|FAIL|LogTestReporter|error:|^exit|Exception|Caused by|at com.toin.calmaria|tests? (passed|failed)' "out/$name.log" | cut -c1-3000 >> "out/$name.txt"
  find mar -maxdepth 6 \( -path '*crash-reports*.txt' -o -name 'hs_err*.log' \) -exec cp {} out/ \; 2>/dev/null
}
case "$kind" in
  par) roda sem -Pjar=nao; roda com ;;
  com) roda com ;;
  leve) roda sem -Pjar=nao; roda com ;;
  sem) roda sem -Pjar=nao ;;
  junto) mkdir -p "$here/vizinhos"; while read -r url; do curl -fsSL --retry 5 -o "$here/vizinhos/$(basename "$url")" "$url" || exit 1; done < ensaio/VIZINHOS; roda nada -Pjar=nao; roda vizinhos -Pjar=nao "-Pextra=$here/vizinhos"; roda com; roda juntos "-Pextra=$here/vizinhos" ;;
  novo) curl -fsSL --retry 5 -o "$here/out/sable-novo.jar" "$(cat ensaio/SABLE)" && mkdir -p "$here/novo" && mv "$here/out/sable-novo.jar" "$here/novo/sable-neoforge-novo.jar" && roda sem -Pjar=nao "-Psable=$here/novo/sable-neoforge-novo.jar" && roda com "-Psable=$here/novo/sable-neoforge-novo.jar" ;;
  ajuste/*) roda "${kind#*/}" "-Pajustes=$here/ensaio/ajustes/${kind#*/}.toml" ;;
  *) echo "trabalho desconhecido: $JOB"; exit 1 ;;
esac
for f in out/*.txt; do echo "==== $f"; grep -E 'inválidas|firme|medida|salvar|guardar|seres|caixas|parte|contas|conta|terreno|LogTestReporter|FAIL|error:|^exit|passed|failed|Exception|Caused|at com.toin.calmaria' "$f" | cut -c1-400 | head -150; done
! grep -qE 'FAIL|required tests failed|^exit [0-9]|error:' out/*.txt
