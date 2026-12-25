#!/usr/bin/env bash
# Procura qual mudança trouxe um problema: pega um commit, devolve algumas partes ao que eram noutro, e repete os mesmos testes de navio.
#   tools/leve/volta.sh <commit ou aqui>+<parte>.../<testes>     parte: nada, espia (conta o que houve com cada âncora solta), nan (quem empurrou o navio que perdeu a posição), fresco (mar resolvido todo tique, como perto de alguém na 0.13.0), perto (como perto de alguém agora), compara (a água da 0.13.0 e a de agora no mesmo ponto), casco, agua, mar, costa, leme (ver abaixo); quatro voltas. Sem testes roda todos, e junto.nome vai para a junção
set -uo pipefail
what=$1 testes=${1#*/}; what=${what%%/*}; commit=${what%%+*} partes=${what#*+}
[ "$commit" = aqui ] && commit=$(git rev-parse HEAD)
antes=46c4939b2 S=src/main/java/com/toin/piratesableseas
here=$PWD dir=$PWD/../leve-volta; mkdir -p out
git fetch -q --depth 1000 origin leve && git worktree add -q --detach "$dir" "$commit" || exit 1
mkdir -p "$dir/run/cannons"; tools/ship-test/fetch-cannons.sh "$dir/run/cannons" > out/cannons.txt
cd "$dir" && chmod +x gradlew
for p in ${partes//+/ }; do case $p in
  nada) ;;
  espia) python3 "$here/tools/leve/espia.py" $S || exit 1 ;;
  compara) git show 345ae410:$S/hull/SeaField.java > ../SeaFieldAntes.txt; python3 "$here/tools/leve/partes.py" $p . || exit 1 ;;
  nan) python3 "$here/tools/leve/partes.py" $p . || exit 1 ;;
  fresco) sed -i 's/age==0 || age>0 \&\& age<3 \&\& /age==0 || false \&\& /; s/int keep=alone?3:.*;/int keep=1;/' $S/hull/SeaField.java ;;
  perto) sed -i 's/boolean alone=level.players().*;/boolean alone=false;/' $S/hull/SeaField.java ;;
  casco) git checkout -q "$antes" -- $S/compat $S/hull/HullInteriorQuery.java ;;
  agua) git checkout -q "$antes" -- $S/flood/FloodGrid.java $S/flood/ShipFloodManager.java ;;
  mar) git checkout -q "$antes" -- $S/hull/SeaField.java ;;
  costa) git checkout -q "$antes" -- $S/ocean/CoastalWaveField.java && sed -i '/forgetKinds/d' $S/SableSeasMod.java ;;
  leme) git checkout -q "$antes" -- $S/navigation/Navigation.java $S/crew/Sailor.java ;;
esac; done
git status --short > "$here/out/partes.txt"
sed -i 's/if(age%100==0 || done) say("oficio/if(age%10==0 || done) say("oficio/' tools/ship-test/FleetTrials.java
for volta in 1 2 3 4; do
  case $testes in junto.*) ensaio=(tools/juncao/verify-junto.gradle runJointTrial "-Ptests=${testes#junto.}") ;; *) ensaio=(tools/verify-ships.gradle runShipTest "-Ptests=$testes") ;; esac
  timeout -k 20 900 ./gradlew --console=plain -I "${ensaio[@]}" > "$here/out/volta-$volta.log" 2>&1 || echo "exit $?" >> "$here/out/volta-$volta.log"
  grep -hE 'NAVIOS|^JUNTO|^MAR|failed at|FAIL|error:|^exit' "$here/out/volta-$volta.log" | cut -c1-600 | sed "s/^/$volta /" >> "$here/out/voltas.txt"
  gzip -f "$here/out/volta-$volta.log"
done
grep -E 'FAIL|exit|error:' "$here/out/voltas.txt" | head -40; true
