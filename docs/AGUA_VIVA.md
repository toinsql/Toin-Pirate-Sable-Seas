# Água viva

A água do mar se move de verdade: o que bate, cai, nada ou navega empurra a água, e a água empurra de volta. As ondas
do oceano continuam as mesmas; esta água é somada por cima delas.

## Como funciona

- `water/WaterGrid`: a simulação, sem nada de Minecraft. Uma célula por bloco, um passo por tique. Cada célula guarda a
  altura e a velocidade da água nas bordas com as vizinhas. A água corre do alto pro baixo e nada é criado nem perdido;
  anel, rastro em V, eco num rochedo e a calmaria atrás de uma ilha saem todos daí.
- O mar é dividido em pedaços de 16 por 16. Só existe o pedaço onde algo se mexe: ele acorda quando a onda chega e some
  quando acalma. Mar parado custa uma leitura.
- `water/LiveWater`: a água de um mundo, de um lado. Servidor e cliente calculam cada um a sua, com as mesmas causas.
- `water/WaterBodies`: gigantes e cascos. Onde o corpo chega a água tem que sair, onde ele sai ela volta.
- `water/WaterTouch`: bichos, barcos, itens e projéteis: caem, nadam e são levados.
- `water/WaterCue`: pancada que só o servidor conhece (explosão, comando, outro mod), mandada pra quem está perto.

A conta roda ao lado do jogo, em outro núcleo, entre um tique e outro. O jogo só espera por ela se ainda não acabou
quando alguém pergunta a altura do mar.

A altura entra em um lugar só, `SeaSwell`. Desenho, jogador, bicho, barco e casco já perguntam a altura do mar ali, então
todos sentem a mesma água. A espuma entra em `OceanTrails.FIELD`, que também alimenta os shaders.

## O que mexe a água

| Causa | O que acontece |
|---|---|
| Monstro ou animal gigante | Desloca água com o corpo inteiro: morro quando sobe, buraco quando mergulha, rastro quando nada, e em cada golpe uma cratera, anéis e uma onda que sai no rumo da pancada |
| Navio | Onda de proa e rastro; se cai no mar, joga a água pros lados |
| Explosão | Cratera e anel, mais forte perto da superfície |
| Bala de canhão, saco de areia, jogador que pula do mastro | Anel do tamanho da queda |
| Barco e nadador | Rastro pequeno |
| Tambor da Maré | Onda pra onde o jogador olha. Agachado, um anel em volta |

## O que a água empurra

Navio (altura, inclinação, empurrão e giro, em `NavalPhysics`), barco pequeno, jogador, bicho e item. A crista empurra
mais que o vale, então a onda leva o casco embora em vez de só balançar no lugar. Quem recebe de lado anda mais e inclina
mais, quem põe a proa corta a onda.

## Tambor da Maré

`sableseas:tide_drum`. Receita: couro em cima, concha de náutilo e bola de slime no meio, tábuas em volta. Serve pra
empurrar um navio encalhado, afastar quem quer abordar, virar bote e brincar. Gasta com o uso e funciona até 12 blocos
acima do mar, então dá pra tocar do convés.

## Para outros mods

```java
SeaWater.splash(level, pos, 6, 4);              // cratera de 6 blocos de raio e 4 de fundo
SeaWater.wave(level, pos, direcao, 10, 3);      // onda que sai pra um lado
SeaWater.flow(level, x, z);                     // velocidade da água ali
SeaWater.lift(level, x, z);                     // quanto ela sobe ali
```

Quanto cada entidade mexe a água fica no mapa de dados `data/sableseas/data_maps/entity_type/water_touch.json`:

```json
{ "values": { "meumod:baleote": { "weight": 6, "radius": 3, "drift": 0.4 } } }
```

`weight` é quanta água ela joga ao cair, `radius` o raio do anel (0 usa o tamanho dela) e `drift` quanto a correnteza a
leva. A etiqueta `#sableseas:cannon_shot` junta as balas de canhão.

## Comandos

- `/sableseas water splash [raio] [fundo]`: pancada na frente de quem pede.
- `/sableseas water wave [raio] [altura]`: onda na direção do olhar.
- `/sableseas water info`: pedaços em movimento, quanto o jogo esperou e quanto a conta levou ao lado.

## Configuração

`serverconfig/sableseas-water.toml`: liga e desliga cada fonte, tamanho de tudo (`strength`), empurrão nos navios
(`ship_push`) e nos nadadores (`swimmer_push`), tamanho do rastro (`hull_wake`) e limite de pedaços (`max_tiles`).
`config/sableseas-water-client.toml`: borrifo.

## Testes

- `WaterGridTest`: volume, eco, simetria, limite e pancada absurda.
- `tools/ci.sh fisica[:pancada,viagem,queda,miudos,peso]`: navios de verdade, sem tela.
- `tools/ci.sh agua:cena`: cenas filmadas (`anel`, `navio`, `rastro`, `baleia`, `krakhul`, `bombas`, `mergulho`, `tambor`). `agua+pacote:bsl-shaders/cena` filma com o pacote de shader.

## Pra juntar com as outras partes

Sai de `navios-tripulados` (`5b5957aa`). Quase tudo é arquivo novo, em `water/`, `api/water/` e `client/water/`.
Estes já existiam e mudaram:

| Arquivo | Mudança |
|---|---|
| `hull/NavalPhysics.java` | Um bloco `if(sea.runs)` que soma o empurrão da água, a constante `RUSH` e três campos no estado |
| `hull/SeaField.java` | Lê a velocidade da água junto com a altura (`runX`, `runZ`, `runs`) |
| `ocean/SeaSwell.java` | Soma a água viva em `height`, `peak` e `lift` |
| `client/OceanRenderer.java` | O topo do mar no recorte de câmera conta com a crista |
| `client/OceanTrails.java`, `client/TrailField.java` | Espuma da água viva no mesmo quadro das esteiras |
| `mixin/BoatWaveMixin.java`, `mixin/PlayerWaveMixin.java` | O arrasto das ondas do oceano desconta a água viva, que já empurra por conta própria |
| `giants/Fx.java`, `giants/body/Shape.java`, `giants/Trophies.java`, `client/giants/SeaFx.java` | Pancada mexe a água, corpo diz onde começa e acaba |
| `giants/Giant.java` e `giants/creature/` (`Baleia`, `Tamarutaca`, `Krakhul`, `Bernardo`, `Boiuna`, `Carranca`, `Cipactra`, `Breu`) | `wash`: cada golpe no mar manda uma onda no rumo da pancada |
| `SableSeasMod.java` | Uma linha, `WaterModule.init` |
| `tools/ci.sh`, `tools/ci-entrega.sh`, `tools/giants/play/` | Trabalhos `fisica` e `agua` |

`Hydrostatics` e `HullShape` não mudaram. Se a altura do navio na água mudar em `NavalPhysics`, o bloco da água viva pode
ficar como está: ele usa a área lateral molhada e a velocidade do casco, não o calado.

`docs/notes/JUNCAO.md` continua valendo. Ensaio de merge feito em 24/12 com `manobras-e-velas` e `frota-npc`: `NavalPhysics` se
junta sozinho, e o conflito que sobra é só no histórico (`PROGRESS.md`, `PROGRESSO_DOS_CHATS.md`), na versão
(`gradle.properties`) e em `tools/ci.sh` e `tools/ci-entrega.sh`, onde cada parte pôs os seus trabalhos.
