# Manobras, postos e velas (0.11.0)

Feito em `manobras-e-velas`, a partir de `navios-tripulados` (`5b5957a`, 0.10.0). [Guia de quem joga](../MANOBRAS_E_VELAS.md).

## Altura na água

- Até a 0.3.3 o calado vinha da caixa do navio inteiro, com mastro e vergas. Um casco de 10 × 7 × 4 com mastro de 14 afundava 3 dos 4 blocos. Da 0.5.0 em diante vale o peso, e o mesmo casco fica em 2,4.
- `Hydrostatics.body` acha o casco de verdade: da quilha até a última camada larga. `ease` aumenta a sustentação de quem pesa mais que madeira (`LADEN` = 0,6 da água que o casco desloca), na proporção de `hullAssist`. Passou de 1,5 vez, está por conta própria: pedra maciça afunda.
- `ballast` dá um lastro oculto a quem tem GM abaixo de 7% da boca, na proporção de `balanceAssist`. O momento some quando o navio deita.
- Os dois auxílios caem com a água no porão e acabam com metade dele cheio. Os navios prontos estão logo abaixo do limite e não recebem nada. O medidor de calado mostra quando há ajuda.
- `HullShape.rim` usa o convés quando não há escotilha aberta. Antes ia até o topo do mastro.

## Postos do convés

`WinchControl` virou a sessão de todo posto. O registro do cliente é `sableseas:deck_station`, e `duty` diz o que as teclas fazem: `REEF`, `BRACE`, `CLEW`, `HAND`, `HELM`, `LOFT`, `SHROUD`, `WEATHER` e `OAR`. O servidor anda com o jogador até o posto, mira a câmera em `focus` e confere distância, dano e cabo a cada tick. O cliente só manda teclas. `StationHud` desenha a rosa com o vento, a vela e a marca verde do melhor ângulo.

## Ré

`RigEntity.backing` pede o pano por davante e `aback` (0 a 60 ticks) diz quanto já virou. `set()` vai de 1 a -1 e multiplica a pressão. Com o pano virado, `SailingMath.sternway` dá a velocidade para trás, pouco mais da metade da de avante, em qualquer rumo. É uma licença: um navio de verdade só recua bem com vento da proa ao través. `Navigation.order` manda a ordem a todas as velas do navio, a partir do timão.

## Velas de lado

`ForeAft` tem a geometria, as polares e o recorte das nove velas, sem nada do jogo. O molde é o mesmo da física, do desenho, do tiro e do cabo. `RigFit` instala, procura o que atrapalha e cuida da escota automática, que rende 93% do melhor ângulo. `ForeSail` desenha com 1 malha por vela, sem alocar por quadro.

O cutelo (`SailingMath.STUD`) não é uma vela à parte: fica guardado em `RigEntity.stud` da verga, e `StudSail` desenha. Abre com o vento a mais de 122° da proa e vela toda aberta, fecha abaixo de 112°.

## Remo longo

`Oars` soma o empurrão de cada pá na posição dela, então remar de um bordo só gira o navio. A ordem vai para todos os remos com a proa junto, para os dois bordos concordarem.

## Ensaios

`.github/workflows/manobras.yml` usa os trabalhos de `tools/ci.sh`:

- `manobras:calado`, `re`, `velas`, `remos`, `postos` e `prontos`, em servidor. `manobras+toras:calado` repete com `#minecraft:logs` quebrada.
- `cena:frota`, `re`, `postos`, `molde`, `cutelo` e `filme`, em cliente.

## Arquivos que já existiam e mudaram

- `hull/`: `Hydrostatics`, `HullShape`, `NavalPhysics`. `flood/ShipFloodManager` ganhou `share`.
- `navigation/`: `CanvasMesh`, `DeckWheel`, `LoftEdit`, `LoftScreen`, `NavalCombat`, `Navigation`, `NavigationPonder`, `Rig`, `RigBlock`, `RigEntity`, `RigLayout`, `RigRenderer`, `RunningRigging`, `SailingMath`, `SheetTool`, `WheelControl`, `WinchControl`.
- `client/`: `CapstanPlayerAnimation`, `DeckCinema`, `RigGuide`, `SableSeasClient`.
- `compat/aeronautics/SableSubLevelHandler` chama o Sable direto, sem reflexão. `SableSeasConfig`, `lang/pt_br.json`, `lang/en_us.json`, `tags/block/mineable/axe.json`, `HydrostaticsTest`, `tools/ci.sh` e `tools/ci-entrega.sh`.
