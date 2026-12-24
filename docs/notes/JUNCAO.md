# Casco, navios, ondas e monstros no mesmo jar

A 0.10.0, em `navios-tripulados`, junta `navios-tripulados` (`9ee54e0`), `ondas-e-praias` (`6934ac3`) e `monstros-e-eventos` (`e6597b5`). Cada parte continua com o seu guia: [navios](../NAVIOS_TRIPULADOS.md), [casco](CASCO.md), [ondas](ONDAS.md), [monstros e eventos](../MONSTROS_E_EVENTOS.md). Aqui fica só o que existe por causa da junção.

## Uma altura do mar para todo mundo

| Quem soma | Onde |
| --- | --- |
| Ondas do mar aberto | `ocean/GerstnerOcean` |
| Onda da praia | `surf/SurfWater`, a até 44 blocos da areia |
| Onda gigante, redemoinho e erupção | `ocean/SeaSwell`, multiplicado pelo fator de costa |

O desenho, o casco, o jogador e os bichos perguntam ao mesmo lugar. As três somam nas mesmas funções de `GerstnerOcean`.

## O que as partes fazem umas com as outras

- **Casco e onda gigante.** `hull/SeaField` procurava água só até 15 blocos acima do mar e a onda gigante passa disso. O alcance agora cresce com `SeaSwell.peak`. Os mixins de altura do fluido seguem a mesma folga.
- **Navio voando da crista.** A frente da onda gigante sobe mais rápido do que qualquer casco consegue descer. Sem freio, os cascos saltavam de 10 a 17 blocos. `NavalPhysics.leaving` tira 14% da velocidade de subida por tique enquanto o casco está saindo da água, só com onda gigante no mundo.
- **Praia e onda gigante.** `SeaSwell.landfall` diz quando a parede chega em cada ponto da praia, e `SurfTrain.lift` aumenta a rebentação daquela hora em até duas vezes e meia, com teto de 4 blocos. Longe da onda gigante a conta para na primeira linha.
- **Capitão.** `SeaPilot.weather` põe a proa ou a popa na onda gigante e foge do redemoinho e da erupção. Vale para tripulação de qualquer mod que não troque a IA (`crew.brain`).
- **Canhões.** `Giant.crest` dá a parte do monstro que está mesmo fora d'água. Antes a tripulação atirava na cabeça mergulhada.
- **Monstro encostado no casco.** O empurrão de cada tique girava o navio até ele virar. Depois de uns 20 graus de inclinação, só pancada ou salto continua girando.
- **Redemoinho e âncora.** O puxão dos monstros e a onda gigante só valem para navio na água (`Ships.afloat`). Dirigível e âncora no fundo ficam de fora.
- **Dois navios fantasmas.** Os dois ficam. O tripulado, de madeira, que se toma e se leva, virou **Navio amaldiçoado** (o id `sableseas:ghost` é o mesmo). O translúcido, que some de manhã, continua sendo o evento **Navio fantasma**. Um não surge enquanto o outro está por perto.

## Medidas

GitHub Actions, 4 núcleos, sem placa de vídeo. Ensaio `junto:custo`: oito cascos na praia, dois deles corsários de 1.307 blocos com tripulação, seis gigantes, onda gigante e redemoinho.

@@MEDIDAS@@

## Testar

O texto do commit em `navios-tripulados` diz o que a nuvem roda, uma máquina por palavra: `[testes: mar casco:ancora,porto junto:onda encontro:encontro_tudo]`. Sem a etiqueta só compila. A lista completa está no começo de `tools/ci.sh`, e cada trabalho entrega uma pasta na branch `testes-ci`.

- `junto:` roda em servidor (`tools/juncao/trial`): `onda`, `fundeado`, `capitao`, `praia` e `custo`.
- `encontro:` roda no cliente e tira fotos (`tools/giants/play/JointScenes.java`): `encontro_praia`, `encontro_praia_navio`, `encontro_onda`, `encontro_redemoinho`, `encontro_fantasmas` e `encontro_tudo`.

Em casa:

```
tools/ship-test/fetch-cannons.sh run/cannons
./gradlew -I tools/juncao/verify-junto.gradle runJointTrial -Ptests=onda --no-daemon
./gradlew -I tools/juncao/verify-junto.gradle runJointGallery -Pscene=encontro_tudo --no-daemon
```

## Limites conhecidos

- Barco pequeno e aberto pode virar na onda gigante, ancorado ou solto. O cabo da âncora aguenta.
- Ainda não rodou no modpack, em servidor dedicado nem em placa de vídeo de verdade.
