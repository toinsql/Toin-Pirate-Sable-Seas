# Notas da 0.14.0: cliente e servidor mais leves

Branch `leve`, a partir da 0.13.0 (`345ae410`). O guia de quem joga e de quem cuida do servidor está em [DESEMPENHO.md](../DESEMPENHO.md).

## Regra

O perfil só muda o desenho. `GerstnerOcean`, `SurfWater`, `LiveWater`, `SeaSwell` e tudo que o servidor soma dão o mesmo número em qualquer perfil, então o convés que o jogador pisa é o que o servidor calcula.

## Cliente

- **Perfis.** `client/Quality` com arquivo próprio, `sableseas-qualidade.toml`. `Quality.now()` é o que o resto do código lê. A variável `SABLESEAS_PERFIL` escolhe um nas máquinas de teste.
- **Mar.** `OceanRenderer` guarda duas leituras inteiras do mar e mistura as duas a cada quadro (`Keys`). No Fraco há uma leitura a cada dois tiques.
- **Costa e lagos.** `OceanEnvironment` renova os pedaços aos poucos, em vez de um chunk inteiro no meio de um quadro.
- **Casco contra onda.** `HullWaveContact` só olha os quadrados de 4 blocos onde a onda pode passar do convés. `HullViewMaskTest.skippingCalmTilesLeavesTheSameContact` compara com a conta inteira. `HullInteriorQuery.RenderHulls` separa os cascos do quadro e `HullInteriorMap.BoxGrid` acha as caixas de perto sem percorrer todas.
- **Cabos, vela e peças.** `RigLoom` tece as cordas num trabalho só por navio e `RigBrush` escreve direto no buffer. Corda longe não balança e vira fita. `CanvasTexture` e `CardTexture` seguram as texturas prontas.
- **Alagamento.** `FloodRenderer` e `ClientFloodCache` só refazem a malha do porão que mudou.
- **Rastro.** `OceanTrails` só pinta até onde o perfil desenha espuma, no ritmo de `mar_ticks`.
- **Vistas.** A passada extra da janela do navio e da água atrás do vidro não roda no Fraco.
- **Borrifo.** `SeaFx` e `WaterSpray` seguem a parte pedida pelo perfil.

## Servidor

- **Mar por navio.** `SeaField` lê o mar numa grade por casco, guarda por 1 a 3 tiques conforme o mar e quem está perto, e pula pedaço de casco que nem a crista alcança. Perto de alguém são 2 tiques, com a altura subindo no segundo. Longe são 3 com tudo parado, como na 0.13.0: subir a altura com a velocidade parada por mais tempo fazia o bote balançar 37 graus em vez de 35 e pegar um terço de água a mais (`volta:aqui+nada/cascos`, parte `compara` para ver ponto a ponto).
- **Navio longe.** Com todos a mais de `performance.far_ships` blocos, `HullShape.few()` troca até 384 pedaços por até 48 de mesmo volume e mesmo momento. O porão seco é olhado duas vezes por segundo.
- **Tripulação longe.** `CrewShip` em paz e longe mantém o rumo e pensa a cada 5 tiques (`performance.far_crews`).
- **Porão.** `ShipFloodManager` manda só o que mudou. `FloodGrid.inside` evita perguntar ao mapa do casco célula por célula.
- **Costa.** `CoastalWaveField` reaproveita chunks entre jogadores, não calcula mar aberto e guarda o tipo de cada chunk.
- **Lagos.** `LakeEnclosureScheduler.corners` responde os quatro chunks em volta de uma vez, com uma trava só.
- **Sable.** `SableSubLevelHandler` chama os tipos do Sable direto, sem procurar método por reflexão a cada tique.

`solid`, `awash` e `ENGINE_DRAG` em `NavalPhysics`, e os nomes `NavalPhysics.tick(ServerLevel, ServerSubLevel)` e `ShipFloodManager.tick(ServerLevel, ...)`, ficam como estão. O mod separado que alivia o Sable conta com eles e se encaixa por cima. O Sable Seas não sabe que ele existe.

## Âncora que levava o navio

Ao soltar a âncora, o navio às vezes descia uns 10 blocos em segundo e meio, e às vezes levantava de proa. Vinha de antes da 0.13.0 e estava anotado como não reproduzido. Só aparece depois que outros cabos compridos já saíram do mundo, porque aí o motor deixa um cabo encostar no próprio navio.

A corrente sai pela última guia, e cada elo novo nasce ali. Encostando, o elo travava dentro da própria guia. Enquanto a âncora cai, a ponta de baixo fica presa no mundo no lugar da cabeça, e a cabeça descia puxando o elo travado com força sem limite: o empuxo chegava a 11.500 com o navio pesando 2.000, e ele descia mesmo assim.

- `HullColliders` não põe mais nada sólido na guia para o motor, como já fazia com o cabrestante. Peso, desenho e a colisão com jogador não mudam.
- `AnchorTetherMath.runOut` solta também tanto cabo quanto a cabeça caiu no tique. Antes media só a linha reta, que não cresce quando o navio vai junto.

Em 20 largadas, quatro rodadas do grupo inteiro de ensaios, a altura do navio mudou no máximo 0,1 bloco. Antes eram de 2 a 10. Prender a ponta na cabeça, prender as duas pontas no mundo ou encolher o cabo antes de tirá-lo do motor não resolveram. `tools/leve/volta.sh` com a parte `espia` conta tique por tique o que a corrente e a flutuação fizeram.

## Navio que perde a posição quando dois cascos se encostam

O registro do Sable mostra às vezes `Invalid position (NaN ...)` e `Attempting to recover physics state` no meio de uma batalha. Já acontecia na 0.13.0. A parte `nan` de `volta.sh` guarda os últimos 45 empurrões de cada navio e quem os deu. Em sete ocorrências, tudo que entrou no motor era número normal, e os navios que se perderam juntos estavam a 11 a 25 blocos um do outro, com os cascos encostados. A conta quebra dentro do passo do Rapier, no contato entre os dois.

É do motor do Sable, e ele mesmo põe os navios de volta no último lugar bom, parados. Do nosso lado, `NavalPhysics` não deixa mais uma velocidade quebrada entrar nas médias da flutuação, que sem isso ficariam quebradas pra sempre.

## Medir

`tools/leve` tem a bancada. A tag `[leve: ...]` no commit escolhe os trabalhos, e os resultados vão para a branch `leve-ci`.

- `medir:mar,praia,navios,tudo/antes,agora:BONITO,agora:FRACO`: cliente de verdade, uma variante depois da outra na mesma máquina. `antes` é a versão de `tools/leve/BASE`.
- `medir:servidor/...`: um jogador e mais oito simulados, cada um num navio, longe uns dos outros, e depois oito navios de NPC.
- `medir+puro:custo,tudo/antes,agora`: só servidor.
- `medir+memoria:...`: objetos, texturas e sons.
- `medir+hd:...`: 1280 × 720, com foto.
- `calma+<trabalho>`: o mesmo trabalho com o Calmaria 1.0.0 junto.
- `volta:<commit>+<parte>/<testes>`: repete os ensaios de navio quatro vezes, com partes do código como eram antes.

Só compare variantes do mesmo trabalho. As máquinas da nuvem variam até o dobro entre si. Navio de NPC que surge por acaso no meio da medida estraga a comparação, por isso a bancada desliga os surgimentos.

O filtro `casco:cascos` roda dois testes com o mesmo nome: o de `OpenSea` e o de `FleetTrials`, que é feito para mar parado (`navios`) e reprova nas ondas altas do outro. Para o casco use `casco` sem filtro ou outros nomes.

O teste `bomba` ficava em cima da linha: pedia mais de 20 tiques de bomba e 0,0040 de água no pior momento, e a tripulação costuma dar 20 a 50 tiques e chegar a 0,0040 a 0,0058. Falhava em cerca de 1 a cada 7 voltas, na 0.13.0 também (1 de 4). Agora pede 15 tiques e 0,0035.

Outros testes têm sorte no meio, e na 0.13.0 também: `monstros:tripulado_cipactra` (o monstro às vezes ganha), `monstros:abordagem` em máquina que desenha a 1 quadro por segundo, e `FleetTrials.cascos` com ondas altas e `tomado` na tempestade, porque olham um instante só (a quilha sob a onda no temporal: 6,9 blocos em média nas duas versões, e o teste corta em 9). Com ondas altas, a inclinação final dos navios da frota é a mesma: 4,3 graus na 0.13.0 e 4,5 agora nas rodadas repetidas, 3,1 e 3,0 nas outras, com 3% e 4% dos navios acima de 10 graus. Com o Calmaria junto e nenhum jogador no mundo do teste, os navios dormem: `corrente`, `nether` e `ancora`, que esperam navio andando sozinho, reprovam por isso, na 0.13.0 também (`antes+calma+casco`). O mesmo vale para `junto` com onda gigante e `manobras` (`rumo`, `cais`). Antes de culpar uma mudança, rode `a+antes+<trabalho>` e `a+<trabalho>` algumas vezes.

## Resultado

Média geométrica das rodadas em ms, `antes` (igual à 0.13.0) > Bonito > Fraco, sempre comparando dentro do mesmo trabalho. Processador de nuvem sem placa de vídeo.

| Cena (rodadas) | Mod por quadro | Quadro inteiro | p95 do quadro |
| --- | --- | --- | --- |
| mar.navegando (4) | 12,8 > 10,4 > 5,5 | 27,2 > 27,2 > 23,0 | 45,2 > 41,1 > 34,9 |
| mar.parado (4) | 11,1 > 8,4 > 5,0 | 24,4 > 22,7 > 20,1 | 30,4 > 28,6 > 26,2 |
| praia.rebentacao (3) | 11,3 > 9,3 > 4,4 | 23,4 > 22,5 > 19,5 | 27,1 > 26,5 > 23,1 |
| navios.quatro (5) | 51,2 > 28,1 > 18,4 | 64,7 > 50,9 > 43,4 | 161,3 > 107,2 > 82,3 |
| tudo.tudo (2) | 31,1 > 24,9 > 14,1 | 46,5 > 43,8 > 29,9 | 72,7 > 64,6 > 46,5 |

Entre rodadas o quadro inteiro do Bonito em `mar` varia de -18% a +10%: ali não há ganho que se possa afirmar.

| Servidor (mediana, p95 entre parênteses) | antes | agora |
| --- | --- | --- |
| 8 cascos na praia (4 voltas) | 0,49 (0,70) | 0,33 (0,48) |
| 8 cascos, onda gigante e redemoinho (4) | 0,62 (1,15) | 0,43 (0,79) |
| 8 tripulações (4) | 0,89 (1,50) | 0,72 (1,27) |
| água viva no jogo (4) | 0,17 (0,23) | 0,10 (0,21) |
| 6 gigantes (4) | 0,09 (0,15) | 0,12 (0,23) |
| servidor inteiro, tudo ligado (4) | 12,7 (21,1) | 12,5 (20,5) |
| 9 jogadores e 8 navios: parte do mod (4 rodadas) | 13,5 | 10,6 |
| 9 jogadores e 8 navios: tique inteiro (4) | 31,6 (72,9) | 32,4 (77,9) |
| 9 jogadores e 16 navios: parte do mod (4) | 19,6 | 15,9 |
| 9 jogadores e 16 navios: tique inteiro (4) | 62,3 (113,4) | 52,3 (100,2) |

O tique inteiro com jogadores é quase todo `Rapier3D.step` e `ServerChunkCache.tickChunks`, e varia de 14% a mais até 38% a menos de uma rodada para a outra.
