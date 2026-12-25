#!/usr/bin/env bash
# Um trabalho de .github/workflows/testes.yml. Deixa tudo em out/ e termina com erro se algum teste falhou.
#   build                       compila e roda os JUnit; build:pkg.Classe,...  mostra também as assinaturas dessas classes
#   mar                         testes de navegação que o mod já tinha
#   navios[:duelo,posse]        navios com tripulação
#   navios+agua, casco+agua, manobras+agua: o mesmo com a água se movendo no mar inteiro, mesmo sem jogador por perto
#   casco[:ancora,porto]        casco em mar aberto, âncora, porto, Nether
#   casco+mod:slug[/testes]     o mesmo com um mod do Modrinth junto
#   casco+toras[:testes]        o mesmo com #minecraft:logs quebrada
#   praia[:soltos,cascos]       a física da onda na praia
#   junto[:onda,ancorado]       casco, ondas, navios e monstros no mesmo lugar
#   fisica[:pancada,viagem]     navios na água que se move
#   rede, rede+monstros         dois clientes no mesmo mundo
#   galeria:sea[+iris]          galerias antigas do casco e do mar
#   fotos:cena                  cenas dos navios; fotos+pacote:slug/cena com shader; fotos+mod:slug/cena com outro mod
#   ondas:cena[+iris|+slug]     cenas da praia
#   monstros:cena               cenas dos gigantes e eventos; monstros+iris:cena; monstros+pacote:slug/cena
#   manobras[:calado,re]       altura na água, ré, velas e estações, em servidor; manobras+toras com #minecraft:logs quebrada
#   cena:nome                   cenas das velas e das estações; cena+iris:nome; cena+pacote:slug/nome
#   agua:cena                   cenas da água que se move, filmadas; agua+iris:cena; agua+pacote:slug/cena
#   encontro:cena               cenas da junção; encontro+pacote:slug/cena
set -uo pipefail
# Máquina de teste não tem placa de vídeo e cairia sozinha no perfil fraco. As cenas conferem o visual completo.
export SABLESEAS_PERFIL=BONITO
JOB=$1 kind=${1%%:*} what=
case "$JOB" in *:*) what=${JOB#*:} ;; esac
mkdir -p out/fotos
chmod +x gradlew tools/ship-test/*.sh
G="./gradlew --console=plain"

if [ "$kind" = build ]; then
  $G build --stacktrace 2>&1 | tee out/build.log; ok=$?
  jar=$(find build/moddev/artifacts -name '*merged*.jar' -o -name 'neoforge-*[0-9].jar' | grep -v sources | head -1)
  [ -n "$what" ] && for c in ${what//,/ }; do javap -protected -cp "$jar" "$c"; done > out/api.txt 2>&1
  exit $ok
fi

# O Maven e o Modrinth às vezes recusam muitas máquinas ao mesmo tempo.
for i in 1 2 3 4 5; do $G classes > out/prepara.log 2>&1 && break; grep -q 'error:' out/prepara.log && { grep -A3 'error:' out/prepara.log; exit 1; }; sleep $((i*20)); done
for i in 1 2 3 4; do tools/ship-test/fetch-cannons.sh run/cannons > out/cannons.txt && break; sleep $((i*15)); done

# run <segundos> <script do gradle> <tarefa> [opções]
run() {
  local time=$1 init=$2; shift 2
  # Teste que trava deixa a lista de threads antes de o tempo acabar.
  (sleep $((time-40)); pkill -QUIT java) >/dev/null 2>&1 &
  # Cliente parado sete minutos sem dizer nada travou: deixa a lista de threads e termina.
  [ ${#screen[@]} -gt 0 ] && (while sleep 20; do
    [ -f out/run.log ] && [ $(($(date +%s)-$(stat -c %Y out/run.log))) -gt 420 ] && { pkill -QUIT java; sleep 10; echo "FAIL travou" >> out/run.log; pkill java; exit; }
  done) >/dev/null 2>&1 &
  for try in 1 2 3 4; do
    timeout -k 20 "$time" "${screen[@]}" $G -I "$init" "$@" > out/run.log 2>&1 && break
    echo "exit $?" >> out/run.log
    # Só repete quando o Maven recusou antes de o jogo abrir. Teste que falhou não ganha outra chance.
    grep -qE 'was not found in any of the following sources|Could not (GET|HEAD|resolve|download)' out/run.log || break
    sleep $((try*25))
  done
}
screen=()
case "$kind" in agua*|cena*|fotos*|rede*|galeria|ondas|monstros*|encontro*)
  sudo apt-get update -qq && sudo apt-get install -y -qq xvfb libgl1-mesa-dri libglx-mesa0 mesa-utils libopenal1 pngquant ffmpeg >/dev/null
  export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe ALSOFT_DRIVERS=null
  screen=(xvfb-run -a -s "-screen 0 1280x720x24") ;;
esac
shots=
lan() {
  $G -I "$1" runLanHost runLanGuest > out/gradle.log 2>&1 || true
  timeout 2000 tools/ship-test/lan.sh > out/lan.log 2>&1 || echo "exit $?" >> out/lan.log
  cp build/lan/*.log out/ || true
  shots='build/lan/*/screenshots'
}
case "$kind" in
  mar) run 900 tools/verify-navigation.gradle runNavigationTest ;;
  navios) run 1200 tools/verify-ships.gradle runShipTest "-Ptests=$what" ;;
  navios+agua) run 1500 tools/verify-ships.gradle runShipTest "-Ptests=$what" -PlivingWater ;;
  casco|casco+mod|casco+toras|casco+agua)
    extra=(); [ "$kind" = casco+agua ] && extra=(-PlivingWater)
    if [ "$kind" = casco+mod ]; then tools/ship-test/fetch-mod.sh run/extra "${what%%/*}"; extra=(-PextraMods=run/extra); case "$what" in */*) what=${what#*/} ;; *) what= ;; esac; fi
    [ "$kind" = casco+toras ] && extra=(-PbrokenLogs)
    run 1500 tools/verify-ships.gradle runShipTest -Psuite=sea "-Ptests=$what" "${extra[@]}" ;;
  praia) run 1800 tools/surf/verify-surf.gradle runSurfTrial "-Ptests=$what" ;;
  fisica) run 1800 tools/water/verify-water.gradle runWaterTrial "-Ptests=$what" ;;
  junto) run 1800 tools/juncao/verify-junto.gradle runJointTrial "-Ptests=$what" ;;
  manobras|manobras+toras|manobras+agua)
    extra=(); [ "$kind" = manobras+agua ] && extra=(-PlivingWater)
    [ "$kind" = manobras+toras ] && extra=(-PbrokenLogs)
    run 1800 tools/manobras/verify.gradle runManeuverTrial "-Ptests=$what" "${extra[@]}" ;;
  cena|cena+iris|cena+pacote)
    extra=(); [ "$kind" = cena+iris ] && extra=(-Pshaders)
    if [ "$kind" = cena+pacote ]; then python3 tools/giants/shader-profile.py "${what%%/*}" build/maneuver-gallery | tee out/pacote.txt; what=${what#*/}; extra=(-Pshaders -Prate=5); fi
    case "$what" in *filme*) extra+=(-Prate=3) ;; postos*) extra+=(-Prate=7) ;; esac
    run 2700 tools/manobras/verify.gradle runManeuverGallery "-Pscene=$what" "${extra[@]}"; shots=build/maneuver-gallery/screenshots ;;
  rede) lan tools/verify-lan.gradle ;;
  rede+monstros) lan tools/giants/verify-giants-lan.gradle ;;
  galeria)
    shader= ; case "$what" in *+iris) shader=-PmarineShader; what=${what%+iris} ;; esac
    run 2400 tools/verify-navigation.gradle runNavigationGallery "-P${what}View" $shader -Ppatience=1500
    mkdir -p build/fotos && find build/navigation-gallery -name '*.png' -exec cp {} build/fotos/ \;
    shots=build/fotos ;;
  fotos) run 2400 tools/verify-ships.gradle runShipGallery "-Pscenes=$what" -Pwarm=60; shots=build/ship-gallery/screenshots ;;
  fotos+pacote)
    tools/ship-test/fetch-mod.sh run/packs "${what%%/*}"
    mkdir -p run/extra && cp run/mods/iris-*.jar run/mods/sodium-*.jar run/extra/
    python3 tools/ship-test/shader-profile.py "$(ls run/packs/*.zip | head -1)" build/ship-gallery | tee out/pacote.txt
    run 2700 tools/verify-ships.gradle runShipGallery "-Pscenes=${what#*/}" -PextraMods=run/extra -Prate=5 -Phd; shots=build/ship-gallery/screenshots ;;
  fotos+mod)
    tools/ship-test/fetch-mod.sh run/extra "${what%%/*}"
    cp run/mods/sodium-*.jar run/extra/ # O Deep Seas exige o Sodium no cliente.
    run 600 tools/verify-ships.gradle runShipGallery "-Pscenes=${what#*/}" -PextraMods=run/extra; shots=build/ship-gallery/screenshots ;;
  ondas)
    extra=()
    case "$what" in
      filme|mergulho|fisica) extra=(-Prate=5) ;;
      *+iris) what=${what%+iris}; extra=(-Piris) ;;
      *+*) python3 tools/surf/shader-profile.py "${what#*+}" build/surf-gallery | tee out/pacote.txt; what=${what%%+*}; extra=(-Piris -Ppack -Prate=5) ;;
    esac
    run 2400 tools/surf/verify-surf.gradle runSurfGallery "-Pscene=$what" "${extra[@]}"; shots=build/surf-gallery/screenshots ;;
  monstros|monstros+iris|monstros+pacote)
    extra=(); [ "$kind" = monstros+iris ] && extra=(-Pshaders)
    if [ "$kind" = monstros+pacote ]; then python3 tools/giants/shader-profile.py "${what%%/*}" build/giant-gallery | tee out/pacote.txt; what=${what#*/}; extra=(-Pshaders -Prate=5); fi
    run 2400 tools/giants/verify-giants.gradle runGiantGallery "-Pscene=$what" "${extra[@]}"; shots=build/giant-gallery/screenshots ;;
  agua|agua+iris|agua+pacote)
    # Um quadro por tick: o jogo espera o desenho.
    extra=(-Phd -Prate=3); [ "$kind" = agua+iris ] && extra=(-Prate=4 -Pshaders)
    if [ "$kind" = agua+pacote ]; then python3 tools/giants/shader-profile.py "${what%%/*}" build/giant-gallery | tee out/pacote.txt; what=${what#*/}; extra=(-Pshaders -Prate=4); fi
    run 2700 tools/giants/verify-giants.gradle runGiantGallery "-Pscene=agua_$what" "${extra[@]}"; shots=build/giant-gallery/screenshots ;;
  encontro|encontro+pacote)
    extra=()
    # As cenas filmadas guardam um quadro por tick: o jogo tem que esperar o desenho.
    case "$what" in *praia*|*onda) extra=(-Prate=3) ;; esac
    if [ "$kind" = encontro+pacote ]; then python3 tools/giants/shader-profile.py "${what%%/*}" build/joint-gallery | tee out/pacote.txt; what=${what#*/}; extra=(-Pshaders -Prate=5); case "$what" in *_onda) extra=(-Pshaders -Prate=2) ;; esac; fi
    run 2700 tools/juncao/verify-junto.gradle runJointGallery "-Pscene=$what" "${extra[@]}"; shots=build/joint-gallery/screenshots ;;
  *) echo "trabalho desconhecido: $JOB"; exit 1 ;;
esac
for dir in $shots; do cp "$dir"/*.png out/fotos/ 2>/dev/null || true; done
# Quadros numerados viram vídeo.
for base in $(ls out/fotos/ | grep -E -- '-q[0-9]{4}\.png$' | sed -E 's/[0-9]{4}\.png$//' | sort -u); do
  base=out/fotos/$base
  ffmpeg -loglevel error -y -framerate 20 -pattern_type glob -i "$base*.png" -c:v libx264 -pix_fmt yuv420p -crf 22 -movflags +faststart "${base%-q}.mp4" && rm -f "$base"[0-9][0-9][0-9][0-9].png
done
find out/fotos -name '*.png' -print0 | xargs -0 -r -n 20 -P 4 pngquant --force --ext .png --quality 75-95 --speed 4 || true
find build -path '*crash-reports*' -name '*.txt' -exec cp {} out/ \; || true
grep -hE 'MANOBRA|NAVIOS|^MAR |PRAIA|ONDAS|MONSTROS|JUNTO|^AGUA |REDE|SEA_|GameTest|FAIL|PASS|tests? (passed|failed)|Exception|Caused by|at com.toin|error:|^exit' out/run.log out/lan.log out/Host.log out/Guest.log 2>/dev/null | grep -v 'at java\.' | cut -c1-600 > out/resumo.txt || true
echo "::group::resumo"; tail -400 out/resumo.txt; echo "::endgroup::"
echo "==== falhas"
bad=$(cat out/resumo.txt out/run.log out/lan.log 2>/dev/null | grep -E 'FAIL|required tests failed|^exit [0-9]|^BUILD FAILED' | cut -c1-400 | sort -u | tail -40)
[ -z "$bad" ] && echo nenhuma && exit 0
echo "$bad"
exit 1
