# Deixar o Sable Seas leve

Vale a partir da 0.14.0. A altura das ondas, a física dos navios e tudo que o servidor decide são iguais em todos os perfis. Quem joga no notebook fraco e quem joga no PC bom estão no mesmo mar, no mesmo instante.

## Perfis de quem joga

O mod olha a memória, o processador e a placa de vídeo quando o jogo abre e escolhe sozinho. `/sableseas quality` mostra qual ficou e por quê.

| O que muda | Fraco | Médio | Bonito | Ultra |
| --- | --- | --- | --- | --- |
| Pra quem | Notebook com 8 GB e vídeo integrado | Vídeo integrado novo ou placa antiga | PC com placa de vídeo | PC forte |
| Mar detalhado em volta | 24 blocos | 48 | 64 | 96 |
| Mar até | 128 blocos | 256 | 384 | 512 |
| Conta do mar inteiro | A cada 2 tiques, suavizada | Todo tique | Todo tique | Todo tique |
| Onda quebrando e chão molhado até | 64 blocos | 96 | 160 | 160 |
| Borrifo e respingo | 40% | 70% | 100% | 100% |
| Corda balança até | 10 blocos | 20 | 40 | 64 |
| Corda redonda até | 4 blocos | 8 | 14 | 24 |
| Pano da vela | 12 quadrados | 16 | 24 | 24 |
| Texturas do mod | Metade | Inteiras | Inteiras | Inteiras |
| Vista limpa pela janela do navio | Desligada | Ligada | Ligada | Ligada |
| Peças pequenas do convés até | 48 blocos | 96 | 256 | 256 |

O Bonito tem o visual de antes, gastando menos.

### Trocar o perfil

- **Dentro do jogo:** `/sableseas quality fraco`, `medio`, `bonito`, `ultra`, `auto` ou `personalizado`.
- **Na tela:** Mods, Sable Seas, Configurar.
- **No arquivo:** `config/sableseas-qualidade.toml`, linha `perfil`.

As texturas mudam depois de F3+T. O resto muda na hora.

### Ajuste fino

Em `[ajustes]`, cada valor manda no lugar do perfil. `-1` deixa o perfil decidir. O mar usa `CUSTOM` pra isso.

| Opção | O que faz | Se baixar |
| --- | --- | --- |
| `mar` | Tamanho da malha: `LOW`, `MEDIUM`, `HIGH`, `ULTRA` | É o que mais alivia em mar aberto. O detalhe das ondas some mais perto |
| `mar_ticks` | De quantos em quantos tiques o mar é recalculado (1 a 4) | Aqui é ao contrário: maior é mais leve. Em 3 ou 4 a crista fica mais mole |
| `praia` | Até onde aparecem onda quebrando e chão molhado (32 a 160) | A praia longe fica com o mar liso |
| `corda_balanca` | Até onde a corda balança (0 a 128) | Corda longe fica parada na mesma curva |
| `corda_volume` | Até onde a corda é redonda (0 a 64) | Corda longe vira uma fita |
| `vela` | Quadrados no pano: 8, 12, 16, 24 | A barriga da vela fica mais reta |
| `borrifo` | Borrifo, névoa e respingo, em porcento | Menos gota |
| `texturas` | 1 inteira, 2 metade, 4 um quarto | Menos memória de vídeo, bloco do mod mais borrado |
| `janelas` | 1 liga, 0 desliga | A água atrás do vidro fica turva, sem a segunda passada de desenho |
| `pecas` | Até onde aparecem canhão, leme, sino e bomba de NPC | Convés longe fica mais vazio |

### No notebook de 8 GB

- Distância de visão 6 a 8 e distância de simulação 5. O terreno pesa mais que o mod.
- Sodium ligado, sem shader.
- Uns 3 a 4 GB pro Minecraft. Dar mais que isso num PC de 8 GB faz o Windows usar o disco.
- Se ainda pesar com muito navio perto: `corda_balanca = 0`, `vela = 8`, `pecas = 24`.

## Servidor

Em `config/sableseas-server.toml`, na parte `[performance]`:

| Opção | Padrão | O que faz |
| --- | --- | --- |
| `far_ships` | 96 | Navio com todo mundo a mais de 96 blocos flutua numa conta mais grossa: o casco vira até 48 pedaços grandes com o mesmo volume e o mesmo peso, e o porão seco é olhado duas vezes por segundo. 0 desliga |
| `far_crews` | true | Tripulação de NPC longe assim, em paz, mantém o rumo e pensa quatro vezes por segundo. Tiro, abordagem ou alguém chegando acordam ela na hora |

O navio longe continua de blocos de verdade e continua no mar: ele anda, sobe na onda e pode afundar.

Pra 8 pessoas espalhadas, o que mais mexe no tique é o próprio Minecraft com os pedaços de mundo em volta de cada uma. Em `server.properties`:

- `simulation-distance=6`. Oito pessoas longe umas das outras com 10 são 3.500 pedaços de mundo andando; com 6 são 1.350.
- `view-distance=8` a `10`.

Quantos navios de NPC existem ao mesmo tempo fica em `config/sableseas-crew.toml`: `ship_limit` (8) e `spawn_chance` (0.2 por jogador, por minuto). Cada navio a mais custa principalmente no motor do Sable.

## Alívio pedido por outro mod (0.15.0)

`Quality.relief(nivel)` desenha menos por um tempo, de 0 (como a pessoa escolheu) a 3. Não grava nada e volta com `relief(0)`. No FLOODBORN, quem chama é o tpirateswg quando o jogo fica abaixo de 30 quadros. Sozinho, o Sable Seas nunca chama.
