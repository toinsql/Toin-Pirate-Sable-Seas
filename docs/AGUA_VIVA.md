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

A altura entra em um lugar só, `SeaSwell`. Desenho, jogador, bicho, barco e casco já perguntam a altura do mar ali, então
todos sentem a mesma água. A espuma entra em `OceanTrails.FIELD`, que também alimenta os shaders.

## O que mexe a água

| Causa | O que acontece |
|---|---|
| Monstro ou animal gigante | Desloca água com o corpo inteiro: morro quando sobe, buraco quando mergulha, rastro quando nada, cratera e anéis em cada pancada |
| Navio | Onda de proa e rastro; se cai no mar, joga a água pros lados |
| Explosão | Cratera e anel, mais forte perto da superfície |
| Bala de canhão, saco de areia, jogador que pula do mastro | Anel do tamanho da queda |
| Barco e nadador | Rastro pequeno |

## O que a água empurra

Navio (altura, inclinação, empurrão e giro, em `NavalPhysics`), barco pequeno, jogador, bicho e item.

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
- `/sableseas water info`: pedaços em movimento e o custo por tique.

## Configuração

`serverconfig/sableseas-water.toml`: liga e desliga cada fonte, tamanho de tudo (`strength`), empurrão nos navios
(`ship_push`) e nos nadadores (`swimmer_push`), tamanho do rastro (`hull_wake`) e limite de pedaços (`max_tiles`).
`config/sableseas-water-client.toml`: borrifo.

## Testes

- `WaterGridTest`: volume, eco, simetria, limite e pancada absurda.
- `tools/ci.sh fisica[:pancada,viagem,queda,miudos,peso]`: navios de verdade, sem tela.
- `tools/ci.sh agua:cena`: cenas filmadas (`anel`, `navio`, `rastro`, `baleia`, `krakhul`, `bombas`, `mergulho`).
