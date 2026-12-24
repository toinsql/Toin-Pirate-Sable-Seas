# Ondas que quebram e praias vivas

Feito em `ondas-e-praias`, a partir de `navios-tripulados`. A 0.8.0 trouxe aparência e som. A 0.9.0 traz a física, em cima do casco testado em `37922f2`.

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

- `sableseas-surf.toml` (servidor, igual para todos): `enabled`, `wave_height`, `physics` (liga e desliga só a física), `current` (força do puxão e do empurrão, de 0 a 2) e `capsize_boats`.
- `sableseas-surf-client.toml` (cada jogador): `distance`, `wet_ground`, `spray`, `night_glow` e `volume`.

A altura também segue o vento, a altura do mar e o clima que o mod já tem.

## Testar

```
./gradlew test --tests '*Surf*Test'
tools/ship-test/fetch-cannons.sh run/cannons
./gradlew -I tools/surf/verify-surf.gradle runSurfTrial -Ptests=soltos,cascos --no-daemon
./gradlew -I tools/surf/verify-surf.gradle runSurfGallery -Pscene=praia --no-daemon
```

Cenas: `praia`, `falesia` (ergue uma muralha), `terra`, `clima`, `vitrine` (curta, para pacotes de shader), `fisica` (barcos, bichos, caixotes e um corsário na arrebentação) e `medida`. Ensaios no servidor: `soltos`, `barco`, `cascos`, `tripulado`, `custo` e `obra`. Na nuvem, `.github/workflows/testes.yml`, com `ondas:cena` e `praia:ensaio` ([como pedir](JUNCAO.md#testar)). `tools/surf/sounds.py` e `tools/surf/foam_texture.py` refazem os sons e a textura, que são originais.

## Física

### O que o jogador sente

- De 44 blocos até a areia a água puxa para o mar antes da crista, empurra para a praia com ela e volta devagar. O puxão cresce chegando perto.
- Antes da arrebentação ida e volta se compensam: uma boia a 40 blocos vai e volta e fica por ali. Da arrebentação para dentro a onda traz tudo para a areia, com um repuxo mais fraco por baixo entre uma onda e outra.
- A onda quebrada arrasta quem está na superfície. Mergulhar por baixo dela funciona: a força some entre 0,6 e 2,2 blocos de fundo.
- Agachar segura melhor com o pé no chão.
- Barco pequeno pego de lado por onda quebrando vira e joga os passageiros na água. De frente ele passa.
- De pé na areia, a água que sobe empurra e depois puxa. Itens largados na beira vão junto e acabam na praia.
- Navio sobe e desce na onda, acompanha o vai e vem e, na arrebentação, leva o empurrão do rolo de espuma. Quanto maior o casco, menos ele sente. À deriva a 36 blocos, um corsário de 1.307 blocos saiu do lugar uns 5 em quatro minutos. Com vela e tripulação ele sai da praia sozinho.

### Como funciona

| Peça | Papel |
| --- | --- |
| `surf/SurfMotion` | A conta, sem nada do Minecraft: altura, inclinação, subida, correnteza e rolo num ponto, e o filme de água na areia. Acha onde está a crista andando até ela pelo tempo de chegada, para usar a profundidade de lá. Usa o mesmo perfil do desenho, `SurfShape.face` e `heel`, com a frente quase vertical amaciada em 0,9 bloco. |
| `surf/SurfWater` | A pergunta única, igual no cliente e no servidor: `sample`, `height`, `activity`, `film`. Guarda a última resposta, porque uma criatura pergunta do mesmo lugar várias vezes por tick. Responde só na thread dona de cada lado. |
| `surf/SurfServer` | As praias que o servidor conhece. Só resolve um quadrado de 64 quando alguém pergunta dele, lendo até 0,2 ms de chunk por tick, nunca carrega chunk e esquece depois de um minuto sem uso. A conta pesada vai para a thread de prioridade mínima. Bloco mudado relê só o chunk dele. |
| `surf/SurfForces` | Empurrões em criatura, item e barco, todos com teto de 0,06 bloco por tick a cada tick. |
| `surf/SurfGrid` | A onda debaixo de um casco, numa malha mais fina que a do oceano. Só calcula os pontos que o casco pergunta. |

Nada passa pela rede: a mesma hora do mundo e o mesmo terreno dão a mesma onda dos dois lados.

### Onde entra nos arquivos do mar e do casco

| Arquivo | O que mudou |
| --- | --- |
| `ocean/GerstnerOcean` | As funções que recebem `Level` (altura visível, atividade, normal e velocidade da água) somam a onda da praia. `dampedSample` e as versões sem `Level` continuam só com o oceano. |
| `hull/SeaField` | Um `SurfGrid` ao lado da malha do oceano. Dentro do alcance, soma altura, subida e inclinação. |
| `hull/NavalPhysics` | A correnteza da praia entra no mesmo lugar da correnteza do mar, e 60% da mudança dela passa direto para o casco (`SURGE`), porque a água em volta acelera inteira. O rolo de espuma puxa cada pedaço molhado do casco até a velocidade dele, com teto de 5 blocos/s². Longe da praia nenhuma dessas linhas roda. |
| `mixin/PlayerWaveMixin`, `EntityWaveMixin`, `BoatWaveMixin` | Chamam `SurfForces`. Onde a onda da praia manda, o antigo empurrão de costa, o `WaveSurgeMath` e o `ReturnCurrentMath` descansam, senão a força contaria duas vezes. |

## Para juntar com o casco e com os monstros

- Base: `navios-tripulados` em `37922f2`, trazido por merge. O que o casco fez depois disso falta juntar. Ensaio com `72861a5`, sem gravar nada: conflito só em `PROGRESSO_DOS_CHATS.md`, por duas entradas novas no topo. Ficam as duas.
- Quase tudo é arquivo novo: pacote `surf/`, `client/Surf*`, `mixin/SurfEditMixin`, `surf/mixin/SurfServerEditMixin`, `sableseas-surf.mixins.json`, `surf_looks/`, `textures/surf/`, `sounds/surf_*`, `shaders/core/surf_*` e `tools/surf/`.
- Arquivos que já existiam:

| Arquivo | O que mudou | Onde pode bater |
| --- | --- | --- |
| `SableSeasMod.java` | uma linha que liga o `SurfModule` | os monstros também se registram ali |
| `client/OceanRenderer.java` | `oceanBatchOpen()` e a chamada de `SurfRenderer.flushSkin()` em `flushShaderOcean`, para a onda ir logo depois da água com shader pack | o casco mexe neste arquivo. Se `shaderOceanPending` mudar de nome ou de hora, ajustar aqui |
| `ocean/ShoreFoamMath.java` | a espuma antiga da beira se cala onde há onda | ninguém mais mexeu |
| `META-INF/neoforge.mods.toml` | mais um `[[mixins]]` | os monstros podem acrescentar o deles |
| `sounds.json`, `lang/en_us.json`, `lang/pt_br.json` | dois sons e duas legendas | vizinhança de linhas novas dos monstros |
| `ocean/GerstnerOcean.java` | cinco funções com `Level` somam a onda da praia | monstro ou evento que também mexa na altura da água entra nas mesmas funções. As somas convivem |
| `hull/SeaField.java`, `hull/NavalPhysics.java` | a malha da praia e as linhas `surfX`, `surfZ` e `breaker` | se o casco mudou depois de `37922f2`, conferir que a correnteza da praia continua entrando antes de `relative` e de `flowX`/`flowZ` |
| `mixin/PlayerWaveMixin.java`, `mixin/EntityWaveMixin.java`, `mixin/BoatWaveMixin.java` | chamada de `SurfForces` e o descanso das forças antigas de costa | redemoinho ou tentáculo que empurre jogador soma sem problema |
| `PROGRESS.md`, `PROGRESSO_DOS_CHATS.md`, `gradle.properties` | registro e versão 0.9.0 | os dois `PROGRESS` dão conflito, por duas entradas novas no topo. Ficam as duas |

- Ordem de desenho: `SurfRenderer` escuta `AFTER_BLOCK_ENTITIES` com prioridade baixa e precisa vir depois do oceano. Conferir se ninguém mudou esse estágio.
- A onda se cala dentro de navio por `HullInteriorQuery`. Se o casco trocar essa consulta, é só o `aboard` do `SurfRenderer`.
- Monstro que mexe na altura do mar não atrapalha: a onda pega a altura do mar desenhado, por `OceanRenderer.displayedSurfaceHeight`, ponto a ponto. Redemoinho e onda gigante devem ficar a mais de 44 blocos da praia ou baixar a energia dali.
- Depois de juntar, rodar `*Surf*Test`, os ensaios `runSurfTrial`, as cenas `praia`, `falesia`, `fisica` e `medida`, e os testes de mar, de navios e de casco (`-Psuite=sea -Ptests=corrente,cascos,custo,tripulado,ancora`).
