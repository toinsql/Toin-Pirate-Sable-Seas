# Tudo no mesmo jar

## 0.13.0: frota, manobras e água viva

A 0.13.0, em `navios-tripulados`, traz `frota-npc` (`0f7008b`, com `manobras-e-velas` `2af41d9` dentro) e `agua-viva` (`137e293`) pra cima da 0.10.0. Guias: [frota](../FROTA_NPC.md), [manobras e velas](../MANOBRAS_E_VELAS.md), [água viva](../AGUA_VIVA.md). O código Java juntou sozinho. O que mudou depois foi pra uma parte reagir à outra:

- **Capitão e água viva.** `SeaPilot.weather` só conhecia a onda gigante e o redemoinho. `slap` olha a água viva em volta do navio, a cada passo do piloto e só quando ela passa de 1,2 bloco (1,7 em navio de 24 blocos ou mais), acha de onde vem a crista e vira a ponta mais próxima pra ela. Quem está ancorado, encostando ou amarrado não larga o que faz.
- **Navio pequeno e onda gigante.** Os cascos novos são leves e saltavam até 10 blocos da crista. `spray` tira até 23% da subida por tique de quem já está todo fora da água. Quem ainda toca nela continua com 14%.
- **Quem mexe a água.** `WaterBodies` aceita 16 cascos. Com mais que isso valem os mais perto de algum jogador.
- **Casco furado no ar.** Navio com água no porão e sem tocar o mar dividia zero por zero no bloco da água viva em `NavalPhysics`.
- **Amarrado com o mar batendo.** Um cabo entre dois cascos passa por uma vaga de lado, uma pancada entre os dois e a onda gigante sem soltar.
- **Modo combate.** Briga com navio de NPC continua ligando o modo e abrindo o conserto com a água viva empurrando os dois cascos (`navios+agua:combate`).

### Medidas da 0.13.0

GitHub Actions, 4 núcleos, sem placa de vídeo. Ensaio `junto:tudo`: dez navios, oito com tripulação (do bote ao galeão), seis gigantes batendo, onda gigante e redemoinho.

@@MEDIDAS@@

### Ensaios novos

- `junto:frota`: dez navios pequenos e médios, com tripulação, na onda gigante. `junto:vaga`: a pancada de lado e a reação do capitão. `junto:amarrados`: dois cascos com cabo. `junto:tudo`: o custo de tudo ao mesmo tempo, com e sem a água viva.
- `navios+agua`, `casco+agua` e `manobras+agua` repetem os ensaios de cada parte com `sableseas.waterEverywhere`, que mexe a água do mar inteiro mesmo sem jogador perto.
- `encontro:encontro_armada_onda`, `encontro_krakhul_onda` e `encontro_baleia_onda`, em cliente.

@@RODADA@@

# A primeira junção: casco, navios, ondas e monstros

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
- **Navio voando da crista.** A frente da onda gigante sobe mais rápido do que qualquer casco consegue descer. Sem freio, os cascos saltavam até 17 blocos. Agora o pior fica perto de 9 e a maioria abaixo de 5. `NavalPhysics.leaving` tira 14% da velocidade de subida por tique enquanto o casco está saindo da água, só com onda gigante no mundo.
- **Praia e onda gigante.** `SeaSwell.landfall` diz quando a parede chega em cada ponto da praia, e `SurfTrain.lift` aumenta a rebentação daquela hora em até duas vezes e meia, com teto de 4 blocos. Longe da onda gigante a conta para na primeira linha.
- **Capitão.** `SeaPilot.weather` põe a proa ou a popa na onda gigante e foge do redemoinho e da erupção. Vale para tripulação de qualquer mod que não troque a IA (`crew.brain`).
- **Canhões.** `Giant.crest` dá a parte do monstro que está mesmo fora d'água. Antes a tripulação atirava na cabeça mergulhada.
- **Monstro encostado no casco.** O empurrão de cada tique girava o navio até ele virar. Depois de uns 20 graus de inclinação, só pancada ou salto continua girando.
- **Redemoinho e âncora.** O puxão dos monstros e a onda gigante só valem para navio na água (`Ships.afloat`). Dirigível e âncora no fundo ficam de fora.
- **Dois navios fantasmas.** Os dois ficam. O tripulado, de madeira, que se toma e se leva, virou **Navio amaldiçoado** (o id `sableseas:ghost` é o mesmo). O translúcido, que some de manhã, continua sendo o evento **Navio fantasma**. Um não surge enquanto o outro está por perto.

## Medidas

GitHub Actions, 4 núcleos, sem placa de vídeo. Ensaio `junto:custo`: oito cascos na praia, dois deles corsários de 1.307 blocos com tripulação, seis gigantes, onda gigante e redemoinho.

| O que | Mediana | 95% dos tiques | Pico |
| --- | --- | --- | --- |
| Casco de 8 navios na praia | 0,38 ms | 0,57 ms | 2,97 ms |
| Os mesmos 8 com onda gigante e redemoinho | 0,41 ms | 0,77 ms | 1,20 ms |
| Duas tripulações | 0,15 ms | 0,18 ms | 0,19 ms |
| Seis gigantes nadando | 0,04 ms | 0,06 ms | 0,06 ms |
| Servidor inteiro, praia vazia | 1,9 ms | 3,6 ms | 4,9 ms |
| Servidor inteiro com 8 navios, 2 tripulados | 7,5 ms | 10,4 ms | 27,6 ms |
| Servidor inteiro com tudo ao mesmo tempo | 8,2 ms | 11,8 ms | 24,6 ms |

O tique tem 50 ms. Com tudo ligado, 54% do tempo é o Sable movendo os navios, 29% é o Sable Seas e 15% é o próprio Minecraft (perfil por amostra do mesmo ensaio). Em outras rodadas, em máquinas mais lentas, o servidor inteiro ficou em até 11,9 ms e o casco em até 0,58.

## Testar

O texto do commit em `navios-tripulados` diz o que a nuvem roda, uma máquina por palavra: `[testes: mar casco:ancora,porto junto:onda encontro:encontro_tudo]`. Sem a etiqueta só compila. A lista completa está no começo de `tools/ci.sh`, e cada trabalho entrega uma pasta na branch `testes-ci`.

- `junto:` roda em servidor (`tools/juncao/trial`): `onda`, `fundeado`, `capitao`, `praia` e `custo`.
- `encontro:` roda no cliente e tira fotos (`tools/giants/play/JointScenes.java`): `encontro_praia`, `encontro_praia_navio`, `encontro_onda`, `encontro_redemoinho`, `encontro_fantasmas` e `encontro_tudo`.

As cenas do cliente só começam quando o mar em volta está carregado e ativo. Antes disso o navio não nasce, e em máquina lenta a cena travava. Um cliente parado sete minutos é encerrado com a lista de threads no log.

Em casa:

```
tools/ship-test/fetch-cannons.sh run/cannons
./gradlew -I tools/juncao/verify-junto.gradle runJointTrial -Ptests=onda --no-daemon
./gradlew -I tools/juncao/verify-junto.gradle runJointGallery -Pscene=encontro_tudo --no-daemon
```

### A rodada de 24/12/2026

73 trabalhos, com o mesmo código do mod em todos: os testes JUnit da compilação, os ensaios de mar, navios, casco (com Create Deep Seas e com `#minecraft:logs` quebrada), praia e junção, dois clientes no mesmo mundo, as onze lutas, os doze eventos, os segredos, a baleia por dentro e as cenas com Iris e com BSL. Todos terminaram verdes. Sete só passaram depois de um conserto no próprio ensaio ou de uma nova rodada, quase sempre por começarem antes de o mar carregar. Nenhum pediu mudança no mod.

## Limites conhecidos

- Barco pequeno e aberto pode virar na onda gigante, ancorado ou solto. O cabo da âncora aguenta.
- Ainda não rodou no modpack, em servidor dedicado nem em placa de vídeo de verdade.
