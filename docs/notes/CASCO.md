# Casco realista, lava e estações do convés na 0.5.0

[Plano aprovado](CASCO_PLANO.md) · [Física naval](CASCO_FISICA.md) · [Plantas](CASCO_OFICINA.md) · [Navegação](NAV.md)

## O que mudou na flutuação

O navio desloca o volume real dos blocos e do porão que estão abaixo da superfície. Cada parte do casco lê a altura da água no seu próprio ponto. Massa e tamanho não reduzem mais o efeito da onda. Um navio grande se move menos em ondas curtas porque elas se compensam ao longo do casco.

- **Flutua** quem desloca mais massa de fluido do que pesa. A água vale 1 por bloco cúbico e a lava 1,6.
- **Tomba** quem leva peso alto num casco estreito. Não há correção artificial de inclinação.
- **Afunda** aos poucos ao embarcar água. Cada bloco cúbico alagado pesa uma vez, no lugar em que está.
- **Anda mais** o casco comprido e afinado na proa e na popa. Área molhada, frente cheia e lava aumentam o arrasto.

A carga também pesa. Entram itens de baús e máquinas, líquidos em tanques, jogadores e criaturas no convés. Itens dentro de outros itens não são contados.

Navios antigos passam a usar essa física. Confira o calado antes de viajar com um navio de uma versão anterior. Para voltar ao cálculo antigo, use `displacement = false` em `config/sableseas-server.toml` e reinicie o mundo.

## O que mudou na 0.7.0

- **Correnteza.** O desconto do freio que o Sable aplica em cada bloco era medido contra as ondas, mas o Sable usa a água plana. Agora os dois usam a mesma conta. Na crista de uma onda o Sable soltava o barco, e os leves escorregavam para a frente. A água de verdade segura todos do mesmo jeito. A inclinação das ondas balança o casco sem empurrá-lo sempre para o mesmo lado.
- **Buraco escuro no mar.** O jogo de quem olha tomava por terra firme o lugar onde um navio passava. Ali as ondas paravam por até 20 segundos e às vezes ninguém desenhava a água, então aparecia o fundo escuro, como uma caverna. Agora o mapa das ondas lê os blocos de verdade, igual ao servidor. Se a água parar por outro motivo, como um píer novo, uma tampa plana cobre o trecho na hora. O mar também só abre espaço para um navio que acabou de aparecer quando o casco dele já está na tela.
- **Água piscando ao lado do casco.** O jogo troca o desenho da água de um chunk alguns quadros depois de recalculá-lo. O Sable Seas agora espera essa troca antes de desenhar a parte dele.
- **Âncora.** Às vezes a cabeça caía tão rápido que atravessava o fundo, o cabo corria até o fim e puxava o navio. Agora ela para no chão que ficou no caminho. Na queda, a ponta da corrente batia na cabeça e a jogava de lado, às vezes para debaixo do casco, e o navio levantava de proa. Agora a cabeça cai reta. Havia outro caso: depois que um cabo comprido saía do mundo, por qualquer motivo, o navio seguinte podia baixar a proa até virar só por estar com a âncora presa. A ponta do cabo ficava espremida dentro do pé do cabrestante. Agora as duas pontas ficam livres. Colada num paredão submarino, a âncora ainda pode dar um pulo de até uns 6 blocos quando o cabo acaba, sem mexer no navio. Arrastada, acompanha subidas e descidas do fundo, para em paredes, cai em barrancos e se solta se cavarem o chão embaixo dela.
- **Multiplayer.** O 0.6.0 com navios tripulados fechava o jogo de quem entrava no mundo de outra pessoa. Corrigido.

## O que mudou na 0.6.0

- **Jangadas.** Cada bloco conta como um elemento de flutuação e o balanço é resolvido junto com a rigidez da linha d'água. Cascos leves não saltam mais.
- **Peso da madeira.** Se outro mod quebrar a tag `#minecraft:logs`, o Sable deixa a madeira com o peso da água. O Sable Seas devolve 0,5 à madeira que ficou sem massa própria.
- **Correnteza.** A água arrasta qualquer navio à deriva, seja qual for a massa. O Sable freava cada bloco molhado como se o mar estivesse parado, e agora esse freio vale em relação à água em movimento. A inclinação da onda também empurra o casco.
- **Vedação por formato.** Lajes, escadas, painéis e outros formatos são cortados pela forma real. O vão do lado do porão fica seco e o vão do lado do mar continua molhado. Por uma fresta no casco aparece a água encostada nela, e não o fundo escuro. Em água sem ondas o corte também segue o casco.
- **Âncora.** Ao tocar o fundo, o cabo ganha folga conforme a profundidade. Se o fundo estiver além do alcance do cabo, a âncora solta em vez de puxar o navio. A cabeça agora também conecta com o navio inclinado pelas ondas. Ela não prende em rocha lisa.
- **Portos.** Uma estrutura a menos de 8 blocos da água baixa as ondas embaixo dela, na proporção do vão, com transição de 12 blocos em volta. Uma obra nova leva até 15 segundos para fazer efeito.
- **Outros mods.** Com `displacement = true`, a flutuação de barcos do Create Deep Seas não age sobre os navios. O lastro e as máquinas de submarino dele continuam funcionando. Ele também engrossa todos os cabos do Simulated, o que deixaria a corrente da nossa âncora mais pesada. Ela mantém o raio original, e os outros cabos ficam como ele quer.
- **Desempenho.** O mar é calculado numa grade por navio, os cascos usam no máximo 384 elementos e o mapa só é refeito quando a forma muda. No cliente, navios fora da vista não são desenhados e suas máquinas animam menos.

## Construir o primeiro casco

1. Faça um fundo fechado de 11 × 7 e três anéis de parede. Paredes ligadas só pela quina não vedam.
2. Ponha máquinas e baús embaixo e no centro.
3. Monte o navio e use o **medidor de calado** no casco. Com Shift, ele projeta o mesmo casco na lava.
4. Leia a borda livre e o GM. Procure pelo menos 1 bloco de borda e GM positivo.
5. Compare com carga e corrija o que o medidor sugerir.

O botão do medidor alterna entre dados e corte transversal. **G** é o centro de massa e **B** o centro de empuxo. O **manual do construtor naval** traz as plantas.

| Bloco | Massa |
|---|---|
| Tábua ou tronco | 0,5 |
| Forro naval | 0,22 |
| Antepara naval | 0,25 |
| Canto de bojo | 0,42 |
| Pedra ou obsidiana comum | 2 |
| Placa oca de obsidiana | 1,35 |
| Canto de bojo de obsidiana | 1,25 |
| Bloco de ferro | 4 |

Pela conta de volume, a balsa A em tábuas (173 blocos, massa 86,5) cala 1,12 bloco. O cargueiro D em placas ocas (531 blocos, massa 717) cala 3,10 na água e 1,94 na lava, sem equipamentos. Obsidiana comum também flutua se o casco for grande e oco.

## Navegar na lava

São necessários os dois itens abaixo.

- Toda a parte externa em contato com a lava feita de obsidiana, placa oca, canto de bojo de obsidiana ou passa-eixo.
- Uma **hélice de obsidiana** na horizontal, fora da popa, encostada num **passa-eixo de obsidiana**, com o bloco à frente dela livre.

Ligue a rotação do Create ao passa-eixo por dentro. Inverter a rotação dá ré. A tração cai quando a pá sai da lava. Com o eixo parado, o navio continua flutuando.

Se a hélice se perder ou algum bloco comum tocar a lava, aparece um aviso e a proteção cai de 100% a zero em cerca de 8 segundos. O casco perde sustentação na mesma medida. Consertar recupera a proteção em cerca de 4 segundos. Quem entra na lava já incompatível não recebe esse tempo.

A lava que entra por um rombo pesa e queima. Vede com **remendo térmico** e retire com balde de ferro e Shift. Água e lava não se misturam no mesmo porão.

Modpacks podem liberar outros blocos pela tag `sableseas:obsidian_hull`.

## Lugares sem vento

O Nether fica sem vento por padrão. As regras ficam em `calmZones`, em `config/sableseas-server.toml`, separadas por ponto e vírgula.

```toml
calmZones = "dimension minecraft:the_nether;biome #minecraft:is_ocean minecraft:overworld;box minecraft:overworld 0 50 0 100 90 100"
```

| Regra | Formato |
|---|---|
| Dimensão | `dimension <id>` |
| Bioma ou tag, com dimensão opcional | `biome <id ou #tag> [dimensão]` |
| Caixa | `box <dimensão> x1 y1 z1 x2 y2 z2`, do menor para o maior |

Uma regra inválida é ignorada com aviso no log e mantém as regras anteriores. As ondas não mudam.

Outro mod pode registrar um provedor. O valor 0 bloqueia o vento, 1 libera e o intermediário atenua. Vale o menor entre os provedores.

```java
WindZones.register(ResourceLocation.fromNamespaceAndPath("meumod", "cupula"),
        (level, pos, tick) -> dentroDaCupula(pos) ? 0 : 1);
```

A posição está em coordenadas do mundo. O provedor não deve carregar chunks. Se lançar uma exceção, é desativado com aviso no log.

## Timão, âncora e guincho

A caminhada até o timão, o cabrestante e o guincho da vela usa barras pretas, passos e giro suave da câmera. O efeito é próprio do Sable Seas. O mod Cinematic Interactions não está em `run/mods` e não há integração direta com ele.

Interaja com um guincho ligado a uma vela. O marinheiro vai até ele e olha para o pano. **Segure W para recolher e S para abrir.** Solte para parar e use Shift para sair. O curso completo leva cerca de 1,5 segundo. Os braços e o tambor acompanham o cabo. Eixo e redstone continuam funcionando quando ninguém está no guincho.

## Avarias e reparo

O rombo é desenhado em pixels de 1/16 de bloco, sem esticar em faces parciais. Um novo golpe reabre o reparo e aumenta o rombo, até três níveis, com mais entrada de água. O remendo usa uma tábua só, e cada colocação sorteia uma rotação diferente da anterior.

## Capturas e limites

[Peças](casco-050/parts.jpg) · [Caminhada](casco-050/approach.jpg) · [Guincho em primeira pessoa](casco-050/haul.jpg) · [Terceira pessoa](casco-050/haul3.jpg) · [Rombos e tábuas](casco-050/holes.jpg) · [Casco na lava](casco-050/lavaMoved.jpg) · [Medidor](casco-050/gauge.jpg) · [Corte](casco-050/section.jpg) · [Manual](casco-050/manual.jpg)

As capturas são da 0.5.0, sem shaders. Os ensaios da 0.7.0 no Nether, em multiplayer, com shaders, com o Create Deep Seas e em mar aberto estão no [PROGRESS.md](../../PROGRESS.md). Os textos do medidor e do guincho estão só em português. Navios acima de 500 × 200 × 500 blocos recebem apenas uma sustentação simplificada.

Para repetir as capturas, feche outros clientes e rode `./gradlew -I tools/verify-navigation.gradle -PhullView runNavigationGallery`.
