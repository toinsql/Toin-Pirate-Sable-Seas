#!/usr/bin/env bash
# Um trabalho de .github/workflows/leve.yml.
#   medir:mar,praia[/antes,agora,agora:FRACO]   tools/leve/bench.sh
#   medir+memoria:...                           também diz quem segura a memória
#   medir+hd:...                                o mesmo em 1280x720, com fotos
#   medir+puro:custo,tudo/antes,agora           só servidor: os ensaios de custo de tools/juncao, duas voltas cada
#   volta:028684f4+mar+casco/oficio             tools/leve/volta.sh, para achar que mudança trouxe um problema
#   calma+navios                                qualquer trabalho daqui ou de tools/ci.sh com o Calmaria 1.0.0 junto
#   antes+monstros:x                            qualquer trabalho de tools/ci.sh com o mod como era na 0.13.0
#   a+navios b+navios                           o mesmo trabalho mais de uma vez
#   o resto vai para tools/ci.sh
set -uo pipefail
JOB=$1
case "$JOB" in [abcd]+*) JOB=${JOB#?+} ;; esac  # a letra só separa as repetições
case "$JOB" in antes+*)  # o mod da 0.13.0 na bancada de agora
  JOB=${JOB#antes+}; git fetch -q --depth 1 origin "$(cat tools/leve/BASE)" && rm -rf src && git checkout -q FETCH_HEAD -- src gradle.properties || exit 1 ;;
esac
case "$JOB" in calma+*)  # o jar entregue do Calmaria ao lado, como na pasta mods de quem joga
  JOB=${JOB#calma+}; mkdir -p run/cannons
  git fetch -q --depth 1 origin calmaria-ci && git show FETCH_HEAD:compila/calmaria-1.0.0.jar > run/cannons/calmaria-1.0.0.jar || exit 1
  echo "4c260753d62a164cda0f439f1ea31ef671c53d595fd0ae1f51e6e60e9b666052  run/cannons/calmaria-1.0.0.jar" | sha256sum -c || exit 1 ;;
esac
case "$JOB" in volta:*) chmod +x tools/ship-test/*.sh; exec bash tools/leve/volta.sh "${JOB#*:}" ;; esac
case "$JOB" in medir*) ;; *) exec bash tools/ci.sh "$JOB" ;; esac
kind=${JOB%%:*} what=${JOB#*:}
variants=(); case "$what" in */*) IFS=, read -ra variants <<< "${what#*/}"; what=${what%%/*} ;; esac
chmod +x gradlew tools/ship-test/*.sh tools/leve/*.sh
mkdir -p out
for i in 1 2 3 4 5; do ./gradlew --console=plain classes > out/prepara.log 2>&1 && break; grep -q 'error:' out/prepara.log && { grep -A3 'error:' out/prepara.log; exit 1; }; sleep $((i*20)); done
for i in 1 2 3 4; do tools/ship-test/fetch-cannons.sh run/cannons > out/cannons.txt && break; sleep $((i*15)); done
sudo apt-get update -qq && sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 mesa-utils libopenal1 pngquant >/dev/null
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe ALSOFT_DRIVERS=null
[ "$kind" = medir+memoria ] && export MEMORIA=1
[ "$kind" = medir+puro ] && export PURO=1
[ "$kind" = medir+hd ] && export JANELA=1280x720 FOTOS=1
tools/leve/bench.sh "$what" "${variants[@]}"; code=$?
find out/fotos -name '*.png' -print0 | xargs -0 -r -n 20 -P 4 pngquant --force --ext .png --quality 75-95 --speed 4 || true
exit $code
