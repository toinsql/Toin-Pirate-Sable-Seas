# Manobras, postos e velas (0.11.0)

Feito em `manobras-e-velas`, a partir de `navios-tripulados` (`5b5957a`, 0.10.0). [Guia de quem joga](../MANOBRAS_E_VELAS.md).

## Altura na água

- Até a 0.3.3 o calado vinha da caixa do navio inteiro, com mastro e vergas. Um casco de 10 × 7 × 4 com mastro de 14 afundava 3 dos 4 blocos. Da 0.5.0 em diante vale o peso, e o mesmo casco fica em 2,4.
- `Hydrostatics.body` acha o casco de verdade: da quilha até a última camada larga. `ease` aumenta a sustentação de quem pesa mais que madeira (`LADEN` = 0,6 da água que o casco desloca), na proporção de `hullAssist`. Passou de 1,5 vez, está por conta própria: pedra maciça afunda.
- `ballast` dá um lastro oculto a quem tem GM abaixo de 7% da boca, na proporção de `balanceAssist`. O momento some quando o navio deita.
- Os dois auxílios caem com a água no porão e acabam com metade dele cheio. Os navios prontos estão logo abaixo do limite e não recebem nada. O medidor de calado mostra quando há ajuda.
- `HullShape.rim` usa o convés quando não há escotilha aberta. Antes ia até o topo do mastro.

## Postos do convés

`WinchControl` virou a sessão de todo posto. O registro do cliente é `sableseas:deck_station`, e `duty` diz o que as teclas fazem: `REEF`, `BRACE`, `CLEW`, `HAND`, `HELM`, `LOFT`, `SHROUD`, `WEATHER` e `OAR`. O servidor anda com o jogador até o posto, mira a câmera em `focus` e confere distância, dano e cabo a cada tick. O cliente só manda teclas. A caminhada mora em `Footing` e usa as coordenadas do navio: no mundo o convés corre mais que o passo do jogador, e quem ia ao posto ficava para trás. `StationHud` desenha a rosa com o vento, a vela e a marca verde do melhor ângulo.

## Ré

`RigEntity.backing` pede o pano por davante e `aback` (0 a 60 ticks) diz quanto já virou. `set()` vai de 1 a -1 e multiplica a pressão. Com o pano virado, `SailingMath.sternway` dá a velocidade para trás, pouco mais da metade da de avante, em qualquer rumo. É uma licença: um navio de verdade só recua bem com vento da proa ao través. `Navigation.order` manda a ordem a todas as velas do navio, a partir do timão.

## Velas de lado

`ForeAft` tem a geometria, as polares e o recorte das nove velas, sem nada do jogo. O molde é o mesmo da física, do desenho, do tiro e do cabo. `RigFit` instala, procura o que atrapalha e cuida da escota automática, que rende 93% do melhor ângulo. `ForeSail` desenha com 1 malha por vela, sem alocar por quadro.

O cutelo (`SailingMath.STUD`) não é uma vela à parte: fica guardado em `RigEntity.stud` da verga, e `StudSail` desenha. Abre com o vento a mais de 122° da proa e vela toda aberta, fecha abaixo de 112°.

## Remo longo

`Oars` soma o empurrão de cada pá na posição dela, então remar de um bordo só gira o navio. A ordem vai para todos os remos com a proa junto, para os dois bordos concordarem.

## Peças de proa e de convés

São novos `Rig`, no fim do enum, com o bloco e a entidade que o aparelho já usava. `Rig.fitting()` diz quem é peça e `Rig.passive()` quem nem entra no tick.

- `Fittings`: formas, colocação, clique e o que cada peça faz sozinha. A bomba tira 0,12 célula por tique (`HAND`), ou até 4 vezes isso com eixo. O embornal puxa a água de sete blocos de convés, a mais próxima primeiro. O sino vigia `ShipFloodManager.share` e os monstros a 80 blocos.
- O talha-mar entra em `HullShape` na mesma varredura do casco: só contam as peças no primeiro quarto do comprimento. `Hydrostatics.parted` corta até 30% da resistência longitudinal.
- O esporão multiplica por 4,5 a força da batida (`BreachMath.RAM`) e a defensa por 0,3 (`FENDER`). `HullCollisionCallback` sabe qual dos dois cascos levou o esporão.
- `Moorings`: a corda é uma mola amortecida pela massa, com os dois lados somando a mesma conta. Arrebenta com 14 blocos de folga.
- `CourseKeeper`: o piloto da bitácula. Usa o rumo, o giro filtrado e o leme que o vento pede. Esse último ele aprende comparando o giro que esperava com o que o navio fez, então uma curva longa não o engana. `FittingsMathTest` confere com navios leves e pesados.
- `Davits`, `Lookout` (faixa do horizonte no cliente) e `FittingRenderer`.
- Os modelos, receitas, saques e pesos saem de `tools/manobras/assets/fittings.py`. As texturas são as do jogo.

`ShipControls` é a porta para quem não é jogador: pendura, abre e ajusta velas, dá ré, governa, rema, bombeia, toca o sino e amarra. É por ela que a tripulação NPC deve usar tudo isto. O ensaio `marujos` é um navio inteiro comandado assim.

## Leme

O Create devolve uma contraption a blocos quando ela para a menos de 22,5 graus da posição inicial. Uma pá com 10 graus de leme voltava reta e o timão perdia a referência. `RudderBearingMixin` agora responde por `isNearInitialAngle` quando há pá de leme: ela só volta com o timão no meio. `RudderDrive.align` desfaz o arredondamento que cada inversão causa. As duas coisas só valem com os eixos inteiros entre o timão e o rolamento, conferidos bloco a bloco.

Nas velas de lado, a força deixou de agir em cima da água, onde o mastro inclinado a leva. Fica um décimo do braço, para o barco pequeno não orçar sozinho mais do que o leme segura: com 30 graus de inclinação, um quinto já pedia o dobro do que ele tem. O ensaio `rumo` mede com cinco ventos.

## Estante na aba do Aeronautics

`ShipSection` põe 56 itens na aba do Simulated. A faixa vem de `assets/sableseas/simulated/sections/sable_seas.json` e o desenho de `tools/manobras/assets/banner.py`, feito do zero: a arte do Aeronautics não pode ser copiada. Se outra versão do Simulated não tiver seções, nada quebra e a aba do mod continua completa.

## Ponder

`NavigationPonder` tem 21 aulas escritas com a mesma classe `Stage`. O texto em inglês mora no código e o português em `tools/manobras/assets/lessons.py`, que grava os dois idiomas e recusa se faltar fala. `cena:aulas1` a `aulas3` fotografam cada fala dentro do jogo.

## Ensaios

`.github/workflows/testes.yml` usa os trabalhos de `tools/ci.sh`, pela etiqueta `[testes: …]` no texto do commit:

- `manobras:calado`, `re`, `velas`, `remos`, `postos`, `prontos`, `proa`, `porao`, `rumo`, `cais`, `marujos`, `estante` e `bordo` (nove postos com o barco correndo), em servidor. `manobras+toras:calado` repete com `#minecraft:logs` quebrada.
- `cena:frota`, `re`, `postos`, `postos2`, `molde`, `cutelo`, `pecas`, `aba`, `aulas1` a `aulas3` e `filme`, em cliente.

## Arquivos que já existiam e mudaram

- `hull/`: `BreachMath`, `HullDamageManager`, `HullShape`, `Hydrostatics`, `NavalGuide`, `NavalPhysics`. `flood/`: `FloodGrid`, `ShipFloodManager`.
- `giants/Giants` e `giants/event/Sirens`: perguntam pela figura de proa.
- `navigation/`: `CanvasMesh`, `DeckWheel`, `LoftEdit`, `LoftScreen`, `NavalCombat`, `Navigation`, `NavigationPonder`, `Rig`, `RigBlock`, `RigEntity`, `RigLayout`, `RigPlacement`, `RigRenderer`, `RudderDrive`, `RunningRigging`, `SailingMath`, `SheetTool`, `WheelControl`, `WinchControl`. `mixin/RudderBearingMixin`.
- `client/`: `CapstanPlayerAnimation`, `DeckCinema`, `RigGuide`, `SableSeasClient`. `registry/`: `ModBlocks`, `ModItems`.
- `compat/aeronautics/`: `SableSubLevelHandler` chama o Sable direto, sem reflexão, e `HullCollisionCallback` conhece o esporão.
- `SableSeasConfig`, `lang/pt_br.json`, `lang/en_us.json`, `tags/block/mineable/axe.json`, `FloodGridTest`, `BreachMathTest`, `HydrostaticsTest`, `tools/ci.sh` e `tools/ci-entrega.sh`.
