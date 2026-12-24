#!/bin/bash
# Banco de prova das ondas sem abrir o jogo: usa as mesmas classes e shaders numa praia inventada.
#   LIBS=pasta/com/jars tools/surf/bench/run.sh beach saida/foto 960 540 2.0 118 68.2 172 -150 14 105 107 109.5 113
# cena (beach, cliff, reef, pier), prefixo, largura, altura, altura da onda, câmera x y z, giro, inclinação e os instantes.
# LIBS: lwjgl, lwjgl-opengl, lwjgl-glfw e lwjgl-stb 3.3.3 com os natives do sistema, joml e fastutil (Maven Central).
# Para medir só a conta: MAIN=Perf LIBS=... tools/surf/bench/run.sh
set -e
cd "$(dirname "$0")/../../.."
CP=$(ls "$LIBS"/*.jar | tr '\n' ':') OUT=$(mktemp -d)
javac -nowarn -cp "$CP" -d "$OUT" $(ls src/main/java/com/toin/piratesableseas/surf/*.java | grep -v 'SurfConfig\|SurfModule') tools/surf/bench/*.java
LIBGL_ALWAYS_SOFTWARE=1 xvfb-run -a java -cp "$OUT:$CP" ${MAIN:-Bench} "$@"
