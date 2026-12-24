# Como os gigantes funcionam por dentro

Guia de quem joga: [Monstros, animais gigantes e eventos do mar](../MONSTROS_E_EVENTOS.md).

## Um corpo só

Cada criatura é uma malha de peças convexas presas a ossos. As mesmas faces são desenhadas, colidem e levam golpe, então não existe hitbox separada pra ficar errada. `GiantBodyTest` confere isso face por face em todos os 24 corpos.

- `tools/giants/sculpt.py` e `tools/giants/beasts/*.py` esculpem e pintam. A tinta é procedural em 3D, com sombra de contato calculada por raios. Rodar um arquivo de `beasts/` regrava `assets/sableseas/giants/<nome>.body` e as texturas.
- `giants/body/` lê o corpo e resolve colisão, raio e distância. É Java puro, sem Minecraft, e roda igual no cliente e no servidor.
- `giants/anim/` calcula a pose a partir de número de ato, tempo e fase. Os dois lados chegam na mesma pose sem mandar ossos pela rede.
- `giants/creature/` decide o que cada um faz.

`tools/giants/bench/` desenha qualquer corpo em qualquer pose fora do jogo, com os shaders do jogo. Foi onde os modelos foram afinados.

## Andar em cima

`GiantEdgeMixin`, `GiantFootingMixin` e `GiantSteadyMixin` entram na colisão da entidade: o corpo devolve caixas pequenas alinhadas ao mundo, quem está em cima é levado junto com a peça onde pisa (rotação incluída), e o servidor não expulsa por voo. `GiantPickMixin` faz a mira achar o corpo.

Na água não há gravidade que segure o pé: `Footing.take` mantém quem já estava em cima preso à peça (`held`) até a pessoa apertar o pulo ou levar um golpe, e segura a correnteza de quem está parado. Só o cliente do próprio jogador decide isso.

O Sable lembra o último navio em que a pessoa pisou e continua somando o movimento dele até ela bater em alguma coisa que ele conheça. Corpo de gigante não é bloco, então `Ships.release` avisa: pisou no bicho, larga o navio. Se um convés de verdade está segurando a pessoa naquele tique (`Ships.holds`), quem manda é o navio.

`Giants` guarda a lista dos corpos sólidos. O NeoForge avisa quando a entidade sai da área carregada, mas não quando ela volta sem ter sido guardada, então cada gigante se inscreve de novo a cada tique (`Giants.enter`). Sem isso ele voltava pra tela sem corpo. A cena `memoria` prova.

## Navios

`Ships.meet` compara as peças do corpo com os blocos do sublevel a cada tick, empurra os dois conforme a massa e quebra blocos acima de certa força. Golpes usam `Ships.smash`, que respeita a resistência do bloco e a configuração. Água entra por `ShipFloodManager`.

Navios tripulados perto de uma luta recebem o monstro como alvo pela API pública (`SeaCrewApi.active`, `CrewedShip.target`). Quem tem canhão atira, quem não tem foge.

## O mar

`ocean/SeaSwell` soma ondulações passageiras à superfície: a parede da onda gigante, o funil do Sorvedouro e o inchaço da erupção. Entra na altura desenhada, na física dos navios e na água do jogador, com a mesma conta nos três. Sem nenhuma ativa, custa uma leitura de lista vazia.

`client/giants/SeaMoods` cuida de névoa, cor, granizo, tornado e lanternas. `OceanRenderer` só pergunta a ele a cor e a luz da água.

## A barriga

Dimensão `sableseas:belly`, vazia, com uma cela por baleia. Quem sai do jogo lá dentro volta pro mar na próxima entrada. A baleia mantém carregado só o pedaço de mar onde está.

## Arquivos que já existiam e mudaram

| Arquivo | O quê |
|---|---|
| `SableSeasMod.java`, `client/SableSeasClient.java` | uma linha de registro em cada |
| `ocean/GerstnerOcean.java` | `getVisualSurfaceHeight`, `getVisualSurfaceHeightFast` e `dampedSample` somam `SeaSwell` |
| `client/OceanRenderer.java` | os três níveis de malha somam `SeaSwell`; cor e luz da água passam por `SeaMoods` |
| `mixin/client/LevelWaveMixin.java` | a altura do fluido soma a ondulação |
| `sableseas.mixins.json` | cinco mixins novos |
| `crew/Captain.java`, `crew/Quarry.java` | uma linha em cada: monstro por perto vem antes da briga entre navios, e o canhão mira na parte fora d'água |
| `data/neoforge/data_maps/item/furnace_fuels.json` | banha de baleia |

Textos e sons ficam no espaço próprio `sableseas_giants`, e a configuração em `sableseas-giants.toml`, pra não disputar arquivo com ninguém.

## Testar

Na nuvem, `.github/workflows/testes.yml`. No texto do commit: `[testes: monstros:luta_boiuna monstros:peso]`. As cenas são `retrato_<bicho>`, `luta_<bicho>`, `tripulado_<bicho>`, `andar_baleia`, `barriga`, `evento_<evento>`, `peso`, `segredos`, `bichos`, `trofeus`, `sozinho`, `memoria`, `tripulantes`, `estrelas` e `abordagem`. `monstros+iris:cena` roda com Iris, `monstros+pacote:bsl-shaders/cena` com um pacote de shaders do Modrinth e `rede+monstros` com um segundo jogador de verdade. O resto está em [JUNCAO.md](JUNCAO.md#testar).
