# Ondas que quebram e praias vivas

Feito em `ondas-e-praias`, a partir de `navios-tripulados` em `22f0973` (0.7.0). Só aparência e som por enquanto. A física está desenhada no fim deste arquivo e entra depois que o casco assentar.

## O que o jogador vê

- A onda cresce a partir de 44 blocos da praia, vira para encarar a areia, fica em pé, joga a crista, faz tubo e cai. Ela quebra onde a altura passa de 0,74 da profundidade: onda grande quebra mais longe, onda pequena quase na beira, e um banco de areia no meio do caminho faz ela quebrar ali e se refazer depois.
- O fundo gerado pelo Minecraft despenca a poucos blocos da areia, e assim quase nenhuma onda teria onde cair. Por isso a praia ganha um banco de areia que só as ondas sentem: sobe 0,15 bloco por bloco e tem falhas onde a onda quebra mais perto. Paredão não ganha banco: ali a onda chega inteira.
- A espuma nasce onde a onda caiu, afina até virar renda e se move com a água: puxa para o mar antes da crista, empurra para a praia quando ela passa e volta devagar.
- A água sobe pela areia, dá a volta nos obstáculos, escala degraus de até um bloco gastando força e volta. Fica uma linha de bolhas onde ela parou.
- O chão molhado escurece e seca em mais ou menos meio minuto. Terra e grama viram lama na aparência. O bloco do mundo não muda.
- Em paredão a onda chega inteira e estoura para cima.
- Nas três noites mais escuras da lua (nova e as duas vizinhas) a água revirada brilha em azul, como o plâncton de verdade.
- Cada onda tem o som dela, no lugar e na hora em que cai.

## Como funciona

| Peça | Papel |
| --- | --- |
| `surf/SurfSolver` | Recebe 160×160 colunas e resolve 64×64. Marcha as cristas a partir da linha da praia com a velocidade que a profundidade permite, o que já dá a refração. Guarda por canto: tempo até a praia, distância, profundidade, empinamento, energia e direção. Guarda também, para doze alturas de onda, há quanto tempo a crista que está ali quebrou ou quanto falta: por isso fundo irregular não faz a onda piscar, e onda que quebra num recife se recompõe aos poucos na água funda. |
| `surf/SurfTrain` | As ondas do instante. A onda `n` chega sempre na mesma hora do mundo com a mesma altura. Nada é enviado pela rede e todo mundo vê a mesma onda. |
| `surf/SurfShape` | Perfil da onda em seis poses desenhadas à mão, guardadas em tabela. |
| `surf/SurfMesher` | Por quadro: as cristas são as linhas `tempo = chegada − agora`. Monta a fita de cada crista, a névoa, o estouro no paredão e a espuma deitada. Vetores fixos, sem alocar. |
| `surf/SurfShore` + `surf_shore` | A faixa que a água alcança é uma malha parada na placa de vídeo. O shader calcula a subida, a descida, o molhado e as bolhas. |
| `client/SurfWorld` | Lê os chunks carregados em fatias de 0,35 ms por tick e só relê o que mudou de bloco. Resolve numa thread própria de prioridade mínima. |
| `client/SurfRenderer` | Desenha depois do oceano, no mesmo estágio. Com shader pack, a fita vai como água logo depois do oceano e o resto por cima da imagem final. |

As contas de `SurfMath` marcadas como repetidas estão também em `surf.glsl` e `surf_shore.vsh`. `SurfTest` confere que batem.

## Molhar blocos de outros mods

Qualquer mod ou resource pack pode criar `assets/<mod>/surf_looks/<nome>.json`:

```json
{
  "looks": [
    {"blocks": ["meumod:turfa", "#meumod:terras"], "becomes": "minecraft:block/mud", "cover": 0.94, "darken": 0.12, "gloss": 0.55},
    {"blocks": ["meumod:areia_rosa"], "darken": 0.42, "gloss": 0.6}
  ]
}
```

`becomes` troca a textura enquanto está molhado. `darken` escurece, `gloss` é o brilho do filme de água, `cover` é o quanto a textura nova esconde a antiga. Bloco que ninguém citou escurece 30%. Vale a última regra que citar o bloco.

## Configuração

- `sableseas-surf.toml` (servidor, igual para todos): `enabled` e `wave_height`.
- `sableseas-surf-client.toml` (cada jogador): `distance`, `wet_ground`, `spray`, `night_glow` e `volume`.

A altura também segue o vento, a altura do mar e o clima que o mod já tem.

## Testar

```
./gradlew test --tests '*SurfTest'
./gradlew -I tools/surf/verify-surf.gradle runSurfGallery -Pscene=praia --no-daemon
```

Cenas: `praia`, `falesia` (ergue uma muralha), `terra`, `clima`, `vitrine` (curta, para pacotes de shader) e `medida`. Na nuvem, `.github/workflows/ondas.yml` roda só nesta branch e entrega em `ondas-ci/*`. `tools/surf/sounds.py` e `tools/surf/foam_texture.py` refazem os sons e a textura, que são originais.

## Física: o desenho

Ainda não implementada. Fica escrita aqui para que o casco, as ondas e os monstros se encaixem sem um desfazer o outro.

### Uma pergunta só

```java
/** Mar da praia num ponto e instante. Falso fora do alcance das ondas. */
SurfWater.sample(level, x, z, tick, out)
// out.height     blocos acima do mar em volta (envelope da pose, sem a parte que tomba)
// out.vx, vz     correnteza na superfície, em blocos por segundo
// out.vy         subida e descida da superfície
// out.breaking   0 a 1, quanto daquele ponto é onda quebrando
```

- Mesmas tabelas e mesma hora do mundo do desenho. O que o jogador vê é o que empurra.
- A correnteza é `SurfMath.current(s) * slosh(altura, velocidade da crista)` na direção da praia, com `s` = segundos desde a crista. É a mesma função que já move a espuma: puxa para o mar, empurra, volta. Quebrando, soma a velocidade do rolo: `speed(profundidade) * 0,8 * breaking` na camada de cima.
- Fora dos tiles resolvidos, em rio, lago ou porto, devolve falso e nada muda.

### Servidor

`SurfWorld` hoje é do cliente. O servidor ganha um irmão que resolve só os tiles com jogador, barco, navio ou bicho a até 48 blocos de uma praia, com o mesmo `SurfSolver`, na mesma thread de baixa prioridade. Sem chunk carregado não resolve, e nunca carrega chunk. Enquanto o tile não está pronto, vale o comportamento de hoje.

### Quem consome

| Quem | Onde entra | O quê |
| --- | --- | --- |
| Jogador | `PlayerWaveMixin`, no cliente dono do movimento | Arrasto em direção à correnteza. Onda quebrando dá um tranco limitado e empurra para baixo por instantes. |
| Bichos e itens | `EntityWaveMixin` | Só o arrasto, uma amostra por entidade a cada 2 ticks. |
| Barcos | `BoatWaveMixin` | Altura da onda, correnteza e chance de virar com onda alta de lado. |
| Navios | `hull/SeaField.solve`, na grade de nós que já existe | Soma `height` à superfície e a correnteza à velocidade da água. O casco já responde a isso por elemento: sobe, aderna, encalha e é arrastado sem código novo. Uma linha por nó. |
| Pancada no casco | `NavalPhysics` | Com `breaking` e velocidade relativa altas, impulso no costado no ponto atingido, com teto por massa. |
| Água na areia | `PlayerWaveMixin` e `EntityWaveMixin` | De pé na água que sobe: empurra praia acima, depois puxa de volta. Usa `SurfMath.rush` e a altura do filme. |

### Para não brigar com o que existe

- `ReturnCurrentMath` e `WaveSurgeMath` já puxam perto da praia. Onde `SurfPresence.at` é verdadeiro, eles valem zero, senão a força conta duas vezes.
- `dampedSample` apaga as ondas do oceano a 16 blocos da terra. A altura da praia soma por cima disso, então não há degrau.
- Tudo é função da hora do mundo. Não há estado para salvar, sincronizar ou dessincronizar.
- Tetos: 0,06 bloco/tick² no jogador, 1 g no casco. Valor não finito descarta a amostra.
- Ligado por `physics` em `sableseas-surf.toml`, separado de `enabled`.

### Testes que ela precisa trazer

1. Boia solta a 40 blocos: vai e volta, e o balanço médio em 10 ondas não passa de 3 blocos.
2. Jogador parado com água na cintura: é puxado e empurrado, nunca passa de 6 blocos/s nem atravessa bloco.
3. Navio de 1.300 blocos ancorado na praia: não treme, não ganha energia com o tempo.
4. Mesmo navio sem o módulo: física idêntica à do casco, número por número.
5. Custo: até 0,1 ms por tick com um navio e 20 bichos na água.

## Para juntar com o casco e com os monstros

- Base: `navios-tripulados` em `22f0973`. De `71c5a60` vieram só `crew/ShipDefinition.java` e o teste dele, idênticos, para o jogo não cair ao entrar em servidor.
- Quase tudo é arquivo novo: pacote `surf/`, `client/Surf*`, `mixin/SurfEditMixin`, `sableseas-surf.mixins.json`, `surf_looks/`, `textures/surf/`, `sounds/surf_*`, `shaders/core/surf_*` e `tools/surf/`.
- Arquivos que já existiam, 15 linhas ao todo:

| Arquivo | O que mudou | Onde pode bater |
| --- | --- | --- |
| `SableSeasMod.java` | uma linha que liga o `SurfModule` | os monstros também se registram ali |
| `client/OceanRenderer.java` | `oceanBatchOpen()` e a chamada de `SurfRenderer.flushSkin()` em `flushShaderOcean`, para a onda ir logo depois da água com shader pack | o casco mexe neste arquivo. Se `shaderOceanPending` mudar de nome ou de hora, ajustar aqui |
| `ocean/ShoreFoamMath.java` | a espuma antiga da beira se cala onde há onda | ninguém mais mexeu |
| `META-INF/neoforge.mods.toml` | mais um `[[mixins]]` | os monstros podem acrescentar o deles |
| `sounds.json`, `lang/en_us.json`, `lang/pt_br.json` | dois sons e duas legendas | vizinhança de linhas novas dos monstros |
| `PROGRESS.md`, `PROGRESSO_DOS_CHATS.md`, `gradle.properties` | registro e versão 0.8.0 | os dois `PROGRESS` dão conflito, por duas entradas novas no topo. Ficam as duas |

- Ordem de desenho: `SurfRenderer` escuta `AFTER_BLOCK_ENTITIES` com prioridade baixa e precisa vir depois do oceano. Conferir se ninguém mudou esse estágio.
- A onda se cala dentro de navio por `HullInteriorQuery`. Se o casco trocar essa consulta, é só o `aboard` do `SurfRenderer`.
- Monstro que mexe na altura do mar não atrapalha: a onda pega a altura do mar desenhado, por `OceanRenderer.displayedSurfaceHeight`, ponto a ponto. Redemoinho e onda gigante devem ficar a mais de 44 blocos da praia ou baixar a energia dali.
- Depois de juntar, rodar `*SurfTest`, as cenas `praia`, `falesia` e `medida`, e os testes de mar e de navios.
