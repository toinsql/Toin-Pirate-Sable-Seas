# OPT2 — desempenho do Sable Seas

28/11/2026, America/Sao_Paulo. Comparação local em `codex/m8-flooding`. O ensaio começou em `7311c48261b5f9535802ecc85bea580d70ca1a7d`, com a remoção local preexistente de `run/mods/aero_cam_sync-1.4.0.jar`. Essa remoção faz parte dos dois ambientes medidos e ficou fora do commit OPT2. Os testes usaram cópias dos mundos. A primeira comparação mede a espuma sozinha na costa, a segunda mede espuma e busca costeira, e a terceira acrescenta o reaproveitamento do recorte da água embarcada.

O checkout já inclui o calado, a perda progressiva da reserva de empuxo acima de 65% de enchimento e a recuperação ao esvaziar, introduzidos em `7311c48`. Também inclui as correções de contato da crista e do mar calmo em cascos inclinados. A variante do cabrestante em `origin/codex/opt1-performance` (`eeb8acc`) continua independente. As poses, os offsets de câmera e o posicionamento de operador daquela variante ficaram fora do ensaio.

A meta é de pelo menos 50–60 FPS estáveis sem shader pack e pelo menos 30 FPS estáveis com o pack, sem teto. Para avaliar estabilidade, comparo o p95 de quadro com 20,00 ms a 50 FPS, 16,67 ms a 60 FPS e 33,33 ms a 30 FPS. O p99 mostra a cauda além desse critério.

## Ambiente e controle

| Item | Valor |
| --- | --- |
| Máquina | Windows 11 Pro build 26300, Ryzen 5 5600G, 6 núcleos/12 processadores lógicos, 16 GB RAM instalada (16.140.924 KiB visíveis) |
| GPU | Radeon integrada, driver 31.0.21925.1001, OpenGL 4.6.0 Core Profile Context 26.5.2.260413 |
| Java e build | Temurin 21.0.12.1+1, Gradle 9.6.0, Minecraft 1.21.1, NeoForge 21.1.244. O projeto usa `mod_version=0.0.5` e o manifesto de desenvolvimento anuncia `sableseas=1.0.0`. |
| Mods externos | Create 6.0.10, Aeronautics bundled 1.3.2, Player Animator 2.0.4, Sable 2.0.5 e Companion 1.6.0, Wakes Reforged 1.4.1. Sodium 0.8.13 e Iris 1.8.14-beta.1 quando presentes. Veil 4.3.2, Simulated 1.3.2, Flywheel 1.0.6 e Ponder 1.0.82 nas dependências embarcadas. |
| Cliente | Janela de 854 × 480 no framebuffer, VSync desligado, opção maxFps 260, Fancy, renderização/simulação 8/8 chunks, heap de 1–3 GiB, pausa por perda de foco desligada |
| Oceano | HIGH, anéis de 1/4/16 blocos, raios de 24/64/384 blocos antes do limite de distância do jogo, espuma até 128 blocos e até 6 oitavas no anel distante. Espuma texturizada e whitecaps ativas, densidade 1, quantidade 3, concentração 0,1, separação 3. Espectro de oito oitavas, altura padrão na costa e 5× nos cenários do mundo dos navios. Correntes e parâmetros de refração da configuração existente. |
| Shaders | Séries principais com Sodium e Iris carregados e pack desativado. Super Duper Vanilla em `superDuperVanilla (1).zip`, SHA-256 `C1CD481AC7EC81B6CB82F162B235509568F6F1AB9E416CCFEDAEE15E79E1A795`. O modo vanilla usa o renderizador do jogo com o mesmo conjunto de mods de gameplay, retirando Sodium e Iris da cópia. |

- **Costa.** Cópia de `Sable Seas Coastal QA`, seed `-6506535705703011547`, nível médio do mar 63. Câmera parada em (-34,510784, 68, 53,257862), yaw 149,849838°, pitch 47,300019°. Vista de uma enseada arenosa curva. SHA-256 inicial de `level.dat` `22329978CF8CF8D179183A4BB37328CB2A7DF0438D3A408FEB669F028BAD56F4`.
- **Navios.** Cópia de `New World`, seed `-6593393238748402310`. Câmera espectadora parada em (718,5, 74, -1438,5), yaw 40°, pitch 35°. O log registrou quatro sublevels ligados à hidrodinâmica, incluindo o casco de 13 × 10 × 9 blocos. Os navios e entidades continuaram sujeitos à simulação. O arquivo inicial continha dados de alagamento interno e água esparramada no mundo. SHA-256 inicial de `level.dat` `FA0CFF1EEEDFFBB8F2FE2BA236BC7667D3DCD35C1551C6EDF1C5663BA51C377E`.
- Cada execução voltou à mesma cópia inicial, travou o meio-dia e o tempo limpo e usou uma JVM nova. O aquecimento foi de 35 s após a preparação da cena, mais 3 s após a abertura do JFR. A janela de contagem foi de 35 s. O jogo seguiu simulando durante o ensaio. A fase das ondas, o escalonamento de threads e as coletas variam entre execuções, e havia outros JVMs de desenvolvimento já abertos na máquina. Nenhum segundo cliente OPT2 rodou em paralelo às comparações integradas.
- Os hashes de configuração e dos mods estão no `setup.txt` e `mods.txt` de cada execução em `build/opt2/runs/`. Nas séries iniciais, `sableseas-client.toml` foi `5FEAB6F31A67FEE158D208610B247CEDF1B28A3D9FBB0AA6A75D3DDAEA458A1F` e `sableseas-common.toml` foi `2F162C918AE948D7183326049912DD528B59B64D29576860DE6946213861500E`.

## Gargalos observados e alterações

O JFR usou a configuração `profile`, `jdk.ExecutionSample` a 5 ms e `jdk.NativeMethodSample` a 10 ms. Os números abaixo são pilhas que incluem a rotina e podem se sobrepor. As contagens usam as gravações completas de aproximadamente 38–39 s. Os arquivos `jfr-window.txt` também permitem conferir a região central de 30 s, entre os segundos 4 e 34 do início UTC impresso pelo `jfr summary`.

| Prioridade sustentada pelo perfil | Costa / quatro sublevels na linha de base | Decisão |
| --- | --- | --- |
| Renderização do oceano | `OceanRenderer.onRenderLevelStage` 2.781/3.471 e 2.003/2.812 amostras da thread de renderização | O custo inclui malha, costuras LOD, luz/bioma, água, espuma e chamadas de desenho. Luz da água apareceu em 213/115 pilhas. Separar geometria, sombreamento e espera na GPU exige captura por passe. |
| Campo de espuma | `FoamField.update` 684/3.471 e 297/2.812. A amostra da espuma alocava `WaveSample`, vetores e coordenadas inversas. | A primeira alteração reutiliza a solução inversa e calcula apenas altura e jacobiano escalar para a espuma ambiente. A fórmula de crista, ruído e atenuação é compartilhada, e o cálculo conserva inclusive o arredondamento do tick longo pelo `float`. A espuma já recebia o fator ambiente quando havia dados costeiros. A consulta costeira eliminada do caminho escalar não fornecia esse valor. |
| Preparação costeira do servidor | `CoastalWaveField.tick` 329/961 e 326/973 amostras. Dentro de `build`, `distanceToColumn` apareceu em 100/961 e 152/973, e a prova de cluster na costa em 44/961. | A segunda alteração compara distâncias quadradas exatas em unidades de meio bloco e calcula `hypot` apenas para a coluna vencedora. Mantém o raio de 52 blocos, a ordem e os empates de classe, o caminho pela água, a cobertura desconhecida e a distância original na saída. |
| Contato do casco e solver | Na cena dos navios, `HullWaveContact.prepare` 231/2.812 e `HullClippedQuadConsumer.emit` 140/2.812 no cliente. `SableSubLevelHandler.onServerLevelTick` 130/973 e `ShipFloodManager.tick` 40/973 no servidor integrado. | Os custos incluem amostragem para cascos reais. Isolar o efeito da contagem de células, da inclinação, do reprocessamento de mapas, de colisões de jatos e da carga dos cabos requer variar esses fatores. |
| Recorte da água embarcada | Na segunda rodada dos navios, apareceram pilhas de arrays de `HullQuadClip$Polygons.<init>` sob `FloodRenderer.renderShip`, inclusive depois das duas primeiras mudanças. A estimativa JFR para a maior pilha na execução modificada foi de 2.258 MB. | A terceira alteração usa um único `HullQuadClip` na thread de renderização, com o mesmo `reset` por superfície. O buffer numérico é fixo e independe do número de navios. A cobertura parcial, triângulos e UVs mantêm a mesma lógica. |

### Caminhos conferidos no checkout

- `RenderedOceanSurface` referencia os três grids finais do quadro e oferece superfície incidente e superfície com o contato visual. `LevelWaveMixin` usa o caminho físico/analítico para sintetizar fluido cliente. A altura e a solução inversa usadas pela física, as facetas LOD, o tratamento geométrico da amurada e o recorte de água/espuma foram preservados. `OceanShaderPass` rege a distinção dos passes com Iris.
- A busca otimizada roda na preparação do campo do servidor. A fila `CoastalPreparationQueue` prepara até quatro chunks brutos e dois campos por tick. A classificação usa `WaterEnclosureDetector` e `EnclosureMath` e só lê blocos já carregados. LRU, TTL, invalidação e sincronização por dimensão têm os mesmos limites. O retorno `ReturnCurrentMath` e a espuma `ShoreFoamMath` continuam lendo o campo. Os três anéis amostram a espuma costeira. A superfície costeira adicional permanece desativada.
- `FoamField` continua atualizando a grade 64 × 64 a cada quadro, incluindo advecção, difusão, decaimento e reutilização de posições. A mudança usa dois `double` de trabalho por thread e não adiciona alocação ao loop de vértices. O custo de rolar o grid não foi isolado em câmeras paradas. `SableClientWakeHelper` alimenta Wakes Reforged com perímetro e semeadura. `WakeManager` é inoperante, e `AeronauticsHydrodynamicsHandler` é chamado pela demonstração standalone `Main`, fora do caminho do jogo.
- M6 usa os eventos de sublevel e reflexão de `SableSubLevelHandler`, com capstan e controle de operadores integrados, três tamanhos de cabeça, Steel Rope, guias, contato com o fundo e sons. M7 trata a oclusão por `HullInteriorManager`, `HullCrestMask`, `HullSurfaceMask` e `HullClippedQuadConsumer`, com proteção de câmera/entidade e filtros de áudio/partículas. O vidro usa revisão de edição e identidade dos chunks. `MarineViewRenderer` usa a visualização submersa M7, `ShipWindowViewRenderer` a vista através de vidro no nível médio do mar ou acima. A decisão de reverter a névoa de distância permanece.
- M8 liga `ShipFloodManager` e `FloodGrid` à pressão, colisão de gotas, persistência e peso/empuxo novos. Há snapshots completos e deltas quantizados na rede. `SurfaceFloodGrid` mantém a água rasa do mundo, com seu próprio estado. `FloodRenderer`, `FloodIngressRenderer`, `SurfaceFloodRenderer`, `WaveImpactRenderer` e `HullLeakRenderer` desenham corpo de água, escoamento, spray e vazamento. Parâmetros, volumes, tempo de chegada, sincronização de reparo e limite de 65.536 células continuam iguais. Casco muito danificado no carregamento e assentamento pelo eixo vertical local com grande inclinação seguem como limites.
- Foram conferidos caminhos de descarregamento de mundos e chunks, incluindo remoção da costa e do alagamento no servidor e limpeza de snapshots/efeitos do cliente. O JFR e heap no final de janelas curtas não avaliam retenção após muitas mudanças de dimensão ou recargas.

## Resultados

Cada quadro é o intervalo de `RenderFrameEvent.Post` ao próximo, incluindo o restante do loop do cliente entre eles. Cada tick é o intervalo `ServerTickEvent.Pre`–`Post` do servidor integrado, sem espera pelo próximo tick. Taxas são contagens divididas por 35 s, com erro de fronteira e possibilidade de recuperação de ticks atrasados. Os percentis p95/p99 usam posto mais próximo e a mediana é o ponto central.

Os `*.csv` contêm nanossegundos. `tick-starts.csv` contém início dos ticks relativo à janela. Alocação em MB/s decimais usa a diferença de contadores `jdk.ThreadAllocationStatistics` e a duração real coberta, separada da janela dos CSVs. Tempos de GC somam eventos `jdk.GCPhasePause` da gravação inteira. As estimativas ponderadas por classe no JFR podem incluir alocações de startup do gravador.

Os pares abaixo, com o pack desativado, usam o código até a segunda alteração nas linhas “depois”. A primeira rodada começou pela linha de base e a segunda pela versão modificada. A primeira tentativa de iniciar a linha de base da segunda costa parou no Gradle com `Task '-' not found`. O parâmetro do script passou a usar `-Popt2Baseline=true` e a captura válida está em `before-coast-2r`.

| Execução | Quadros, mediana / p95 / p99 em ms | Ticks, mediana / p95 / p99 em ms | Quadros/s · ticks/s |
| --- | ---: | ---: | ---: |
| Costa 1 antes | 1.555 · 21,79 / 33,41 / 40,91 | 706 · 12,07 / 22,29 / 28,73 | 44,43 · 20,17 |
| Costa 1 só espuma | 1.799 · 18,36 / 29,27 / 37,18 | 707 · 11,41 / 21,40 / 27,98 | 51,40 · 20,20 |
| Costa 1 depois | 1.749 · 19,26 / 29,96 / 40,05 | 700 · 11,44 / 21,81 / 28,80 | 49,97 · 20,00 |
| Costa 2 antes | 1.300 · 24,54 / 42,78 / 63,23 | 713 · 15,19 / 34,84 / 47,45 | 37,14 · 20,37 |
| Costa 2 depois | 1.777 · 19,42 / 28,62 / 35,96 | 700 · 11,01 / 20,57 / 25,85 | 50,77 · 20,00 |
| Navios 1 antes | 768 · 36,97 / 72,21 / 219,11 | 690 · 24,30 / 62,30 / 90,88 | 21,94 · 19,71 |
| Navios 1 depois | 869 · 34,76 / 72,43 / 171,63 | 695 · 23,64 / 55,15 / 77,11 | 24,83 · 19,86 |
| Navios 2 antes | 74 · 509,07 / 921,33 / 1.038,26 | 324 · 108,63 / 158,06 / 202,43 | 2,11 · 9,26 |
| Navios 2 depois | 419 · 58,31 / 152,68 / 700,07 | 616 · 37,91 / 109,84 / 138,25 | 11,97 · 17,60 |

| Execução | MB/s render / servidor | Pausas de GC, quantidade / total em ms | Heap usado no fim (MiB) |
| --- | ---: | ---: | ---: |
| Costa 1 antes | 110,65 / 62,15 | 22 / 180,63 | 1.124,3 |
| Costa 1 só espuma | 52,74 / 57,41 | 14 / 130,70 | 1.248,2 |
| Costa 1 depois | 51,81 / 64,56 | 14 / 139,52 | 1.015,0 |
| Costa 2 antes | 99,61 / 58,97 | 19 / 195,19 | 1.301,3 |
| Costa 2 depois | 54,52 / 66,27 | 14 / 133,05 | 1.071,9 |
| Navios 1 antes | 254,55 / 67,13 | 35 / 172,43 | 1.301,7 |
| Navios 1 depois | 241,70 / 64,54 | 33 / 176,28 | 1.340,9 |
| Navios 2 antes | 65,47 / 37,64 | 13 / 156,38 | 1.320,5 |
| Navios 2 depois | 141,51 / 57,02 | 22 / 236,84 | 934,0 |

Na costa, a mediana de quadro caiu 11,6% e 20,9%, e a alocação da thread de renderização caiu 53,2% e 45,3%. O p95 caiu nos dois pares. No primeiro par o p99 variou menos de 1 ms. O ensaio isolado da espuma já reduziu 110,65 para 52,74 MB/s, antes da mudança no servidor. Os valores do heap são instantâneos e dependem da última coleta.

Na preparação costeira, `CoastalWaveField.build` caiu de 233/961 para 130/915 amostras no primeiro par e de 243/1.096 para 124/841 no segundo. A chamada `distanceToColumn` deixou a lista de 25 métodos do mod com mais amostras no servidor em ambos os ensaios modificados. A alocação do servidor aumentou nos dois pares costeiros. O perfil ainda atribui parte da alocação à prova de cluster. O OPT1 rodou em outra revisão, com VSync e condições de execução diferentes. Seus dados de alocação e ticks médios deslizantes servem como histórico.

O cenário de quatro sublevels variou substancialmente, inclusive entre execuções da mesma versão. A segunda linha de base acumulou um aviso de atraso de 19,15 s e teve `CoastalWaveField.scanChunk` em 305/759 amostras do servidor. A thread de renderização também mostrou buscas síncronas em `OceanEnvironment.computeChunkFactors` e Wakes em inicialização. No primeiro par, o p95 de quadro subiu 0,22 ms e as pausas somadas de GC subiram 3,86 ms. Esses dados identificam custos e sobrecarga, mas a cena precisa de poses, contagens de entidades e chunks preparados controlados para quantificar um ganho geral com navios.

### Casco alagado com Iris e Super Duper Vanilla

A versão com as três alterações rodou primeiro. Nos dois lados, `ship-flood` usou a câmera dos navios, altura das ondas 5×, quatro sublevels e preenchimento inicial de 43,0 blocos³ no casco de 86 células. As capturas de fim de janela mostram água, espuma e casco inclinado com o pack carregado. A fase das cristas e a posição dos cascos evoluíram normalmente entre as duas execuções.

| Métrica | Antes | Depois |
| --- | ---: | ---: |
| Quadros em 35 s · quadros/s | 238 · 6,80 | 326 · 9,31 |
| Intervalo entre quadros, mediana / p95 / p99 (ms) | 95,40 / 308,62 / 1.075,53 | 60,83 / 345,40 / 842,93 |
| CPU de renderização, n · mediana / p95 / p99 (ms) | 238 · 62,50 / 125,00 / 437,50 | 327 · 46,88 / 109,38 / 359,38 |
| GPU no mesmo trecho, n · mediana / p95 / p99 (ms) | 239 · 14,58 / 15,82 / 16,54 | 327 · 13,42 / 14,82 / 15,92 |
| Ticks em 35 s · ticks/s | 584 · 16,69 | 614 · 17,54 |
| Tick, mediana / p95 / p99 (ms) | 49,67 / 109,56 / 145,74 | 39,23 / 90,69 / 99,56 |
| Alocação render / servidor (MB/s) | 115,97 / 56,35 | 77,00 / 61,52 |
| Pausas GC, quantidade / total (ms) | 19 / 215,01 | 15 / 174,09 |
| Heap usado ao fim (MiB) | 976,6 | 1.046,0 |

Na cena com SDV, a alocação da renderização caiu e o p95 de quadro piorou. Foi um par. A mediana da CPU dentro de `GameRenderer.render` ainda excede 33,33 ms, enquanto a GPU desse trecho ficou abaixo do orçamento. A medição de CPU no Windows teve passos de 15,625 ms. O JFR final ainda encontrou amostragem de costa, contato com o casco, varredura de chunks e esteiras ativas. Os três ciclos deste OPT2 deixam a meta de estabilidade em aberto. Na costa, mesmo com 49,97–50,77 quadros/s, o p95 ficou em 28,62–29,96 ms. No casco com SDV, a execução otimizada ficou em 9,31 quadros/s.

No mesmo par com SDV, o maior stack ponderado do `new HullQuadClip` em `FloodRenderer.renderShip` representava 1.316 MB estimados na linha de base e saiu do resumo de alocações após a troca. Um ensaio separado usou três JVMs por variante, heap fixo de 128 MiB, 800 chamadas de aquecimento e 1.600 chamadas medidas em cada JVM. O trecho faz o mesmo `reset`, subtrai a mesma caixa parcial e lê um UV e a contagem de polígonos. O `ThreadMXBean` mediu 278.064 bytes/chamada em cada repetição com criação e 0 bytes/chamada em cada repetição com reúso. O checksum foi `1684164054400` nos seis processos. Isso mede o buffer de recorte isolado. A versão modificada retém cerca de 272 KiB de scratch numérico fixo no renderizador.

```powershell
& "$env:JAVA_HOME/bin/javac.exe" -cp build/classes/java/main -d build/opt2 tools/performance/Opt2ClipAllocation.java
foreach ($reuse in 'false','true','true','false','false','true') {
    & "$env:JAVA_HOME/bin/java.exe" -Xms128m -Xmx128m -cp 'build/opt2;build/classes/java/main' Opt2ClipAllocation $reuse
}
```

### Servidor dedicado com dois clientes

Smoke test da versão com as três alterações. Servidor NeoForge em `127.0.0.1:25565` com renderização de chunks e simulação em 8/8, heap de 512 MiB a 2 GiB e dependências Sable/Create. Os dois clientes rodaram no mesmo computador com Sodium, Iris sem pack, Wakes, framebuffer 854 × 480 e limite de 30 quadros/s para o ensaio do servidor. A captura começou 5 s após o gravador iniciar com o segundo cliente presente. O mundo foi uma cópia do cenário dos navios com a mesma posição e altura de ondas 5×. Houve uma tentativa de inicialização com `--server` e `--port`, que o cliente ignorou. O ensaio válido usou `--quickPlayMultiplayer 127.0.0.1:25565`.

- **Ticks individuais.** 624 em 35 s, 17,83 ticks/s, mediana 38,22 ms, p95 119,54 ms e p99 218,34 ms. JFR de 41,223 s com alocação na thread do servidor de 38,52 MB/s em 29,19 s de cobertura dos contadores. Sete pausas de GC somaram 694,24 ms. A métrica de utilização global da máquina no relatório JFR teve média de 95,98% enquanto os três JVMs do ensaio rodavam. O tempo dedicado inclui contenção no mesmo computador.
- **Rede.** Eventos `minecraft.PacketSent` e `minecraft.PacketReceived` totalizaram 14.768.873 bytes enviados (16.360 pacotes) e 2.259 recebidos (115 pacotes). Chunks com iluminação responderam por 10.156.468 bytes enviados, e pacotes genéricos `custom_payload` por 4.406.884. O JFR não separou os payloads de alagamento e costa dos demais mods. É a gravação inteira, com parte da entrada tardia do segundo cliente e sem comparação dedicada anterior.
- **Entrada tardia.** O primeiro cliente recebeu um snapshot de 525 posições com 10,196 blocos³ antes da preparação da cena. O servidor preencheu 43,0 blocos³ nas 86 células internas. Cerca de 129 s após a entrada do primeiro cliente, o segundo entrou e recebeu 42,831 blocos³, dentro da quantização.
- **Reparo.** Após a amostragem, a sonda criou uma perfuração pela API do mod em uma tora de carvalho do casco e acionou o listener com a tábua na mão de um jogador criativo. O servidor confirmou o remendo na face norte e manteve o volume naquele instante em 42,760582 blocos³. Os dois clientes receberam o mesmo estado reparado. Foi um acionamento automatizado do listener.
- **Recarga.** O controlador atingiu seu timeout logo após o reparo do ensaio com dois clientes e encerrou os processos. Houve `Connection reset` e avisos do Sable sobre pacotes de movimento para sublevels ainda ausentes no cliente. A repetição com um cliente e prazo maior refez o remendo e encerrou normalmente. Ao reabrir a cópia, o servidor encontrou a mesma face reparada e 43,505882 blocos³ após 10 s de simulação. O cliente carregou o remendo e registrou 42,705882 blocos³ em um instante anterior. As ondas permaneceram ativas, e os volumes de instantes diferentes verificam recarga do estado sem servir para um ensaio de conservação exata.

O material local está em `build/opt2/dedicated/`, incluindo `server/ticks.csv`, o JFR e seu JSON em `server/debug/` e os logs dos clientes. O init script local usa `runServer -x prepareAnchorTestServer`, `runClient2 -x prepareClient2 -x compileJava` e `runClient3 -x prepareClient3 -x compileJava` com `-I build/opt2/dedicated/dedicated.gradle`. Para repetir manualmente, use o [checklist M8](M8_manual_qa.md) com as mesmas cópias e configurações e execute `/jfr start` e `/jfr stop` no servidor. Guarde o relatório bruto junto da contagem de ticks. Os percentis de médias deslizantes no JSON do Minecraft são uma métrica diferente dos ticks individuais.

### Renderizador vanilla e matriz em aberto

As duas tentativas sem Sodium e Iris, na versão final e em `7311c48`, chegaram ao mundo e falharam antes da janela medida. O mesmo `IllegalStateException: Not building!` saiu de `BufferBuilder.ensureBuilding` via `OceanRenderer.renderQuadTop` e `renderRing1Quad`. Os relatórios estão em `build/opt2/runs/{before,after}-vanilla-sea/crash-reports/`. A câmera a (720,5, 70, -1514,5) estava num bioma `minecraft:forest` próximo da água. Esse resultado é uma reprodução da falha de compatibilidade e deixa o A/B em mar aberto pendente. Os `level.dat` dos dois mundos originais conservaram os hashes iniciais.

| Cenário | Cobertura e verificação restante |
| --- | --- |
| M18, mar aberto e baías | A comparação da enseada curva exercitou os três anéis em HIGH a 8 chunks, e os testes conferem classificação, empate, cobertura incompleta, espuma e corrente. Falta uma rota em oceano profundo e a inspeção de costuras e espuma em vários tipos de costa, a cada distância. |
| Wakes, navios e entidades | O JFR registrou integração de esteiras, quatro sublevels e contato de casco. As pontas variaram entre execuções. Falta controlar poses, velocidades, contagem de navios e outras entidades e repetir com Wakes densas. |
| Âncora e cabrestante | Caminho integrado conferido no código. Faltam ensaios com os três tamanhos, Steel Rope, guias, fundo macio/duro, operadores simultâneos e transições de som no navio em movimento. A variante de capstan da outra branch segue separada. |
| M7 e M8 | Foram executados os testes gráficos de máscara, vidro, SDV e Veil, e observadas capturas externas com o casco inclinado. Faltam inspeção de câmera seca sob o nível do mar, vidro e blocos parciais em movimento, áudio, spray, balde, impacto e amurada numa rota controlada. |
| Rede e ciclo de vida | Houve sessão dedicada com dois clientes, entrada tardia, reparo sincronizado e recarga com um cliente. Faltam A/B dedicado, um ciclo manual completo com balde, varredura de memórias em recargas/trocas de dimensão e tráfego dos payloads por tipo. |

## Verificação final

- Java 21, `./gradlew.bat compileJava --no-daemon` seguido de `./gradlew.bat test --no-daemon`. Compilação bem-sucedida e 411 testes em 74 suítes, com zero falhas, erros ou testes ignorados. Os novos casos verificam a paridade exata da espuma sob perfis, tempo, amortecimento e parâmetros diferentes, a ordem e os empates das distâncias na área completa da busca e a reinicialização do recorte entre navios. A suíte existente cobre altura física, fila e caches, LOD, alagamento, sincronização e conservação.
- Os três ensaios gráficos OpenGL passaram. `sdvMarineCheck` verificou dez variantes reais de SDV e os casos de material e composição. `vanillaMarineFogCheck` verificou nove casos no código reescrito pelo Veil. `shipWindowCheck` passou os 22 resultados impressos.
- Os logs finais estão em `build/opt2/production-{compile,test,shaders}.log`. O build comum deixou de incluir as classes das sondas de medição. As capturas, JFR e CSVs foram preservados localmente em `build/opt2/`.

```powershell
./gradlew.bat -I tools/verify-sdv-marine.gradle -I tools/verify-vanilla-marine-fog.gradle -I tools/verify-ship-window.gradle sdvMarineCheck vanillaMarineFogCheck shipWindowCheck --no-daemon
```

## Como repetir

1. No mesmo checkout e com o Java 21, guarde os arquivos sujos e cópias dos mundos e das configurações. Para o A/B local de OPT2, salve a árvore anterior de fontes Java em `build/opt2/baseline-java`. O switch `-Baseline` usa essa árvore e os recursos/dependências do checkout atual, que são iguais para este A/B. Para outras revisões, use árvores completas independentes.
2. Compare um cliente por vez, com a mesma configuração, seed e câmera. Inverta a ordem após cada par e repita de três a cinco vezes quando possível. Guarde os tempos brutos, as amostras JFR, o número de quadros/ticks, a versão e os hashes de cada execução.
3. Reporte mediana, p95 e p99 por repetição e o intervalo entre repetições. No cenário amplo, acrescente rotas em mar aberto e costa irregular com passagem pelos três anéis, baías/lagos, diferentes contagens de entidades, Wakes densas, viradas de navio e manobras completas de âncora/guia.
4. Em cópias descartáveis, alterne cascos secos e alagados, com vidro e blocos parciais. Faça perfuração, coleta e despejo com balde, reparo, spray de impacto e transbordamento pela amurada. Registre volume e pose em cada estágio. No dedicado, faça um segundo cliente entrar após o alagamento, compare snapshots, repare pelo lado selecionado, reinicie e verifique época e quantização da recarga. Para soak, repita descarregamento e troca de dimensões e compare heap após GC sob a mesma sequência.

```powershell
$env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot'
New-Item -ItemType Directory -Force build/opt2 | Out-Null
# Em um checkout anterior à alteração, antes de mudar as fontes.
Copy-Item -LiteralPath src/main/java -Destination build/opt2/baseline-java -Recurse
git rev-parse HEAD | Set-Content build/opt2/baseline-head.txt
# No checkout com a alteração, a partir da raiz do projeto.
./tools/performance/opt2/run.ps1 -Run before-coast-3 -Scene coast -Baseline
./tools/performance/opt2/run.ps1 -Run after-coast-3 -Scene coast
./tools/performance/opt2/stats.ps1 after-coast-3
$jfr = 'build/opt2/runs/after-coast-3/live.jfr'
& "$env:JAVA_HOME/bin/jfr.exe" summary $jfr
& "$env:JAVA_HOME/bin/java.exe" tools/performance/Opt1JfrSummary.java $jfr
# Para o perfil OpenGL e CPU dentro de GameRenderer, em ambos os lados.
./tools/performance/opt2/run.ps1 -Run after-sdv-3 -Scene ship-flood -Mode sdv -Gpu
# Remova o código de medição da compilação de distribuição usando o build normal.
./gradlew.bat compileJava --no-daemon
./gradlew.bat test --no-daemon
```

`-Gpu` usa pares assíncronos de timestamps OpenGL no início e fim de `GameRenderer.render`, sem forçar espera pelo resultado. Os CSVs de GPU e CPU da thread têm esse escopo e excluem o swap e o restante do loop. A GPU pode ficar ociosa entre os comandos no intervalo medido. O cliente salva a captura do framebuffer ao fim, depois da janela.

Referências de QA [M18](M18_manual_qa.md), [âncora](M6_manual_qa.md), [oclusão e vidro](M7_manual_qa.md), [alagamento](M8_manual_qa.md), [impactos](M8_wave_impacts.md) e [perfurações e balde](M8_breaches_and_buckets.md).

## Continuação rumo aos pisos de FPS — 28/11/2026

Nova linha de base em `bddeb04`, com o mesmo JAR local ausente. O commit documental `9f70842` chegou ao checkout entre as capturas e preservou as fontes medidas. A comparação reaproveitou a enseada, HIGH, 8/8 chunks, 854 × 480, clima, câmera, 35 s de aquecimento, 3 s de transição e 35 s de contagem. Os ensaios `floor-*` estão em `build/opt2/runs/`. A carga média total do computador no JFR subiu de 37,6% numa captura costeira do OPT2 para 80,6%–82,5% nas novas linhas de base. Use os pares desta rodada para comparar o código sob a carga observada.

- Alturas escalares reaproveitam a solução inversa e a elevação da amostragem de renderização. O alagamento usa o valor de precisão integral antes da atenuação, com o mesmo ramo de água vanilla. A flutuação continua amostrando a altura, a normal e a velocidade analíticas.
- A espuma costeira lê distância, direção, mistura de parede e confiança sem calcular a contribuição de altura desativada do M18. A preparação resolve o chunk já carregado uma vez por varredura, e a luz de cada vértice reaproveita o estado do bloco que já consultou.
- Água, espuma e whitecaps sem pack têm buffers independentes e são liberadas na ordem existente. A marcação de material Iris roda quando o pack está ativo.

| Par costeiro, JFR e CPU/GPU ativos | FPS médios antes → depois | Mediana de quadro antes → depois (ms) | p95 de quadro antes → depois (ms) | p99 de quadro antes → depois (ms) |
| --- | ---: | ---: | ---: | ---: |
| Sodium, shaders desligados | 29,60 → 29,23 | 30,70 → 29,78 | 52,20 → 52,45 | 81,40 → 91,66 |
| Iris + SDV | 22,57 → 20,69 | 39,77 → 44,06 | 76,78 → 78,82 | 141,42 → 217,67 |

Sem pack, as duas janelas contaram 1.036 e 1.023 quadros. A alocação da thread de renderização caiu de 42,48 para 30,37 MB/s, e a soma das pausas de GC caiu de 225,47 para 148,90 ms. A carga total média foi 80,6% e 84,2%. O custo medido dentro de `GameRenderer.render` teve mediana de 31,25 e 15,62 ms na CPU e 2,30 e 2,33 ms na GPU, com granularidade de 15,625 ms nos contadores de CPU do Windows. O p95 e o p99 de quadro mantiveram o piso aberto.

Com SDV na enseada, as janelas contaram 790 e 724 quadros, a carga média total passou de 82,5% para 85,4% e a alocação da renderização caiu de 42,99 para 33,93 MB/s. A mediana/p95 da CPU de renderização permaneceu 31,25/46,88 ms. A GPU mediu 10,23/11,43 ms na linha de base e 10,69/12,13 ms após o ajuste. As capturas de fim de janela mostram a cor, a espuma e o reflexo com fases diferentes. Este par teve quadros mais lentos após as mudanças.

O perfil sem Sodium/Iris completou o mesmo cenário que antes caía com `Not building!`, terminou o salvamento e registrou 666 quadros na janela de 35 s. A cena costeira com navios ao fundo ficou em 19,03 FPS, com mediana de 40,84 ms e p95 de 153,08 ms. É uma verificação da correção dos buffers. A linha de base desse modo encerrou antes de medir.

O casco com SDV completou a janela com 43,0 blocos³ de enchimento inicial. Foram 246 quadros, 7,03 FPS médios, mediana de quadro de 92,50 ms, p95 de 387,98 ms e p99 de 544,46 ms. CPU/GPU na mediana de renderização mediram 62,50/14,72 ms. O resultado é uma observação desta carga, separada do par anterior, e mantém o casco como cenário prioritário.

### Cadência com instrumentação reduzida

`-TimingOnly` mede quadros e ticks sem abrir JFR ou consultar timestamps de GPU e CPU. Foram duas novas execuções do código final na enseada, com o mesmo aquecimento, transição e janela de 35 s.

| Cenário | Quadros | FPS médios | Mediana (ms) | p95 (ms) | p99 (ms) | Quadros acima do orçamento |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Sodium, shaders desligados | 1.339 | 38,26 | 26,08 | 36,46 | 40,88 | 1.176 / 1.339 acima de 20 ms |
| Iris + SDV | 1.090 | 31,14 | 31,28 | 43,74 | 50,58 | 369 / 1.090 acima de 33,33 ms |

Os pisos ficam em aberto. O critério é p95 de até 20 ms para 50 FPS, até 16,67 ms para 60 FPS e até 33,33 ms para 30 FPS. O SDV passou de 30 FPS médios nessa captura, com aproximadamente um terço dos quadros acima do orçamento. As capturas de cadência não têm linha de base nem dados de carga total.

```powershell
./tools/performance/opt2/run.ps1 -Run timing-coast -Scene coast -TimingOnly
./tools/performance/opt2/run.ps1 -Run timing-sdv -Scene coast -Mode sdv -TimingOnly
```

No perfil do casco com SDV, `OceanRenderer.onRenderLevelStage` apareceu em 640 de 1.373 amostras da thread de renderização. `OceanEnvironment.getWaveFactor` apareceu em 96, `HullWaveContact.prepare` em 70 e `HullInteriorManager.getOrCompute` em 63. São contagens inclusivas. No servidor integrado, `CoastalWaveField.tick` apareceu em 181 de 1.008 amostras. A GPU teve p95 de 15,94 ms no trecho de renderização instrumentado. O próximo par deve medir esses caminhos de CPU sob a mesma carga, mantendo a cena e a qualidade fixas.

Java 21 compilou e os 412 testes JUnit passaram em 74 suítes. `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` passaram. A compilação normal deixou a classe `Opt2Capture` fora da saída de produção. Os hashes de `level.dat` dos mundos originais conferem com os iniciais.

## Busca costeira e colunas carregadas — 28/11/2026

O perfil do casco em `b90b79b` encontrou as alocações de `HashSet`, chaves `Long` e nós da busca de margens em `CoastalWaveField.build`. No cliente, `OceanEnvironment.computeChunkFactors` chamava o cache de chunks de Sable para verificar cada coluna e depois para ler os dois blocos na linha d’água. A primeira variante testou os dois caminhos juntos.

- A busca de solo conectado usa um `BitSet` relativo à origem e uma fila de capacidade 32 por thread. A ordem cardinal, o teto de 32 níveis e a saída ao encontrar o número solicitado de colunas continuam iguais. Uma chamada aninhada usa estado próprio.
- O protótipo cliente obteve os chunks `FULL` já carregados uma vez por reconstrução de máscara e leu as duas alturas diretamente deles. A consulta continuava usando o cache de Sable, incluindo os plots, e a matriz local preservava a expiração curta da vizinhança incompleta. O protótipo ficou fora da alteração final após a piora de p95 observada na enseada com as duas mudanças juntas.

A microcomparação local em `build/opt2/cluster-ab` executou as duas versões reais da busca sobre 12 terrenos sintéticos e confirmou igualdade em 20.000 casos de posição e limiar com semente 3573. Após três aquecimentos por versão, cinco pares alternaram a ordem e usaram 250.000 consultas por amostra, com limiar padrão de nove. As medianas foram 203,12 → 85,18 ns/consulta e 593,58 → 0,00 B/consulta, com alocação medida pelo `ThreadMXBean`. O resultado isola a busca sem o custo de consultar um mundo Minecraft.

Os primeiros pares usaram `-TimingOnly`, com 854 × 480, HIGH, 8/8 chunks e janelas de 35 s após aquecimento e transição. Em cada par conferiram os hashes do mundo de origem, da cópia, das opções, das três configurações registradas e dos oito arquivos JAR dos mods locais. O casco recebeu 43,0 blocos³ em 86 células. Cada execução encerrou e salvou a cópia separada.

| Cena e versão | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem pack, `b90b79b` | 1.409 | 40,26 | 24,84 / 33,79 / 39,31 | 700 | 14,71 / 20,75 / 27,04 |
| Enseada sem pack, variante combinada | 1.386 | 39,60 | 24,82 / 35,96 / 42,26 | 700 | 14,26 / 21,31 / 34,50 |
| Enseada sem pack, somente a busca | 1.415 | 40,43 | 25,13 / 33,60 / 39,25 | 700 | 13,94 / 20,12 / 28,03 |
| Casco alagado com SDV, `b90b79b` | 573 | 16,37 | 58,10 / 83,34 / 93,87 | 699 | 31,52 / 56,38 / 113,10 |
| Casco alagado com SDV, variante combinada | 570 | 16,29 | 58,81 / 83,86 / 93,04 | 700 | 31,19 / 51,84 / 86,08 |

O p95 dos ticks no casco caiu 8,1% e a cadência de quadros permaneceu no mesmo patamar. Na enseada, o p95 de quadro piorou 6,4% nesse par. As cenas têm uma execução por versão, fase de onda variável e carga total da máquina sem medição. `cpu-after-sdv-flood` retomou a mesma cópia com o PowerShell 7 após o PowerShell 5.1 interromper o comando em um aviso do compilador antes de abrir o jogo. O Sable registrou uma mensagem de pacote de movimento para sublevel ausente durante o aquecimento após a mudança. A mesma mensagem já apareceu em `floor-after-vanilla`. As duas execuções alagadas completaram a captura e o salvamento.

A versão final só inclui a busca de margens. A cadência da enseada ficou próxima da linha de base e acima dos 20 ms de p95 necessários para 50 FPS. A célula `somente a busca` foi capturada em `cpu-traversal-coast`. Os números do casco com SDV correspondem às variantes anteriores. O custo de reconstrução de mapas do casco e de contato da crista segue no perfil.

Na versão final passaram `compileJava`, 414 testes JUnit em 74 suítes e as verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. Os novos casos cobrem busca aninhada, limite de profundidade e coordenadas inteiras extremas. Os hashes dos mundos de origem e das configurações conferiram com a linha de base, e a compilação normal excluiu `Opt2Capture`.

Para repetir a captura da versão final em uma cópia da enseada, a partir do PowerShell 7 na raiz do projeto:

```powershell
./tools/performance/opt2/run.ps1 -Run traversal-coast-repeat -Scene coast -TimingOnly
./tools/performance/opt2/stats.ps1 traversal-coast-repeat
```

## Reaproveitamento dos mapas do casco — 28/11/2026

`HullInteriorQuery.update` pedia dois mapas por casco, e desde `de5524b` ambas as consultas classificavam a mesma geometria com `computeStructural`. O alagamento consultava as células internas, enquanto a oclusão incluía as faces sólidas e formas parciais junto a essas células. Na nova linha de base, `HullInteriorManager.getOrCompute` apareceu em 57 de 1.023 amostras inclusivas do servidor integrado. O JFR também apontou `snapshot` entre os principais pontos de alocação ponderada do mod.

- O nível lógico e o sublevel identificam um único mapa estrutural. A simulação de alagamento segue usando as células internas, e a renderização segue usando a máscara de oclusão.
- Em cascos de até 20.000 células, a leitura periódica em 40 ticks compara a ocupação e as formas parciais com a última geometria. Se os limites e os dados coincidem, o mapa e a máscara de crista são reaproveitados, e o servidor evita remapear a mesma grade de água. Mudanças de geometria continuam recalculando o interior com a classificação anterior.
- O cache retém até 64 mapas e descarta diretamente o menos usado recentemente. A fila assíncrona para cascos maiores continua publicando pelo identificador da geração, que é invalidado em edição, troca de plot ou descarte.

As capturas usam fontes de `a689b57` arquivadas para a linha de base e cópias de ambos os mundos e configurações em `E:/SableSeas-OPT2-a689b57`, por espaço disponível. Os dois lados leem do mesmo volume. O ensaio usa o mesmo cliente, hardware, mods, predefinição HIGH, distâncias de 8/8 chunks, 854 × 480 e a janela de 35 s indicada acima. A instrumentação JFR e CPU/GPU foi ativada somente no par de perfil do casco. A configuração final de produção exclui o código de medição.

| Captura `-TimingOnly` | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| `before-sdv-flood` | 546 | 15,60 | 62,13 / 83,68 / 95,63 | 699 | 33,21 / 57,61 / 81,05 |
| `after-sdv-flood` | 629 | 17,97 | 52,32 / 81,98 / 111,43 | 711 | 30,80 / 56,89 / 83,05 |
| `before-coast` | 1.279 | 36,54 | 27,14 / 37,27 / 42,11 | 700 | 15,26 / 21,44 / 35,02 |
| `after-coast` | 1.397 | 39,91 | 24,63 / 35,55 / 41,52 | 700 | 14,81 / 22,93 / 30,56 |

No casco com SDV, as duas execuções confirmaram 43,0 blocos³ em 86 células e o mesmo número inicial de aberturas. A média subiu 15,2% e o p95 de quadro caiu 2,0% nesse par. O p99 piorou. A enseada também variou entre as duas execuções. Carga externa e estado preciso da simulação durante as janelas de `-TimingOnly` ficaram sem medição, por isso esses pares indicam a cadência observada e ainda não isolam o ganho de FPS do cache. Os pisos seguem abertos. O cliente alagado depois da alteração registrou `ClosedChannelException` durante o desligamento deliberado, depois de gravar a amostra. O salvamento e o Gradle terminaram com sucesso.

| Perfil do casco com SDV | `before-profile` | `after-profile` |
| --- | ---: | ---: |
| `getOrCompute` nas amostras do servidor integrado | 57 / 1.023 | 12 / 1.187 |
| `getOrCompute` nas amostras da thread de renderização | 21 / 1.140 | 6 / 1.830 |
| Alocação do servidor integrado (MB/s) | 45,77 | 38,29 |
| Alocação da thread de renderização (MB/s) | 58,09 | 61,66 |
| Carga total média da máquina no JFR | 83,75% | 93,52% |
| FPS médios com instrumentação de CPU/GPU | 5,57 | 8,54 |
| Quadro mediana / p95 / p99 (ms) | 89,88 / 675,82 / 805,28 | 81,97 / 447,17 / 550,21 |
| p95 da GPU em `GameRenderer.render` (ms) | 15,68 | 16,40 |

As contagens JFR são inclusivas. Os dois perfis tiveram 11 pausas de GC, somando 204,57 e 220,50 ms, respectivamente. A frequência de amostras do mapa e a alocação do servidor caíram. As capturas ao fim da janela mostram o casco, a água e a espuma no mesmo enquadramento, com fases de onda diferentes. O contato da crista `HullWaveContact.stamp` ainda apareceu em 105 das 1.830 amostras da thread de renderização depois do ajuste.

Os hashes registrados de `level.dat`, opções, configurações, JARs dos mods e ZIP de SDV conferiram entre as versões de cada par. Os snapshots dos mundos originais também conservaram os hashes da linha de base. Os 417 testes JUnit passaram em 75 suítes. Os novos testes exercitam renovação sem recomputar, formas parciais, mudança de limites e conservação ao remapear um casco aberto e reparado.

`map-edit-qa`, em uma cópia independente, verificou que o servidor devolveu o mesmo objeto para as duas consultas e o reaproveitou por 85 ticks. O teste removeu um bloco real da parede e restaurou seu estado no tick seguinte. As duas edições produziram mapas novos. O casco voltou a 86 células, e o volume permaneceu em 43,0 blocos³ durante a abertura e o reparo. Nessa verificação, a taxa de entrada foi temporariamente zerada na cópia para isolar a conservação no remapeamento e voltou ao valor original ao fim. As capturas de desempenho usaram a taxa padrão da configuração copiada durante todo o ensaio.

A compilação normal em Java 21 passou e excluiu as classes de medição `Opt2Capture` e `Opt2HullQa`. As verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` também passaram.

Para repetir a captura do casco em PowerShell 7, nesse checkout com volume externo já preparado:

```powershell
$env:SABLE_OPT2_HULL_RUNS = 'E:/SableSeas-OPT2-a689b57'
./build/opt2/hull-run.ps1 -Run hull-repeat -Scene ship-flood -Mode sdv -TimingOnly
./build/opt2/hull-stats.ps1 hull-repeat
```

## Custo da etapa de oceano — 28/11/2026

O objetivo atualizado é manter pelo menos 60 FPS sem shader pack e 30 FPS com pack. O orçamento de p95 por quadro é de 16,67 ms e 33,33 ms, respectivamente. A verificação dos pisos usa o renderizador completo.

Os quatro ensaios de diagnóstico do handoff concluíram a captura, o salvamento e o Gradle em `3f150d2`. Em cada par coincidem os hashes registrados do nível de origem, das opções, das configurações e dos JARs. O ZIP do SDV também coincide. A sonda manteve HIGH, 854 × 480, 8 chunks de renderização e simulação, câmera fixa, tempo limpo, 35 s de aquecimento e uma janela de 35 s de amostragem. No casco, a preparação confirmou 43,0 blocos³ em 86 células.

| Cena e variante | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks do servidor integrado | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| Enseada com Sodium, oceano completo | 1.239 | 35,40 | 26,62 / 44,71 / 58,96 | 652 | 19,46 / 43,47 / 71,55 |
| Enseada com Sodium, etapa desviada | 9.281 | 265,17 | 3,00 / 8,85 / 14,06 | 699 | 14,34 / 26,27 / 47,25 |
| Casco alagado com Iris + SDV, oceano completo | 642 | 18,34 | 52,28 / 69,69 / 81,93 | 699 | 28,03 / 36,42 / 47,65 |
| Casco alagado com Iris + SDV, etapa desviada | 1.598 | 45,66 | 19,88 / 32,05 / 36,89 | 699 | 31,78 / 42,90 / 65,12 |

O desvio retorna logo após a limpeza do snapshot da superfície exibida, num checkout de fontes exclusivo da sonda. A diferença inclui o desenho do oceano, a espuma e efeitos que dependem desse snapshot. Os valores mostram o custo combinado nessa cena e orientam o perfil dentro da etapa. Há uma captura por variante, com o servidor integrado concorrendo pelo mesmo hardware. As duas cenas completas ficaram acima dos respectivos orçamentos de quadro.

Dados brutos em `E:/SableSeas-OPT2-3f150d2`, nas pastas `stock-coast`, `skip-coast`, `stock-sdv-flood` e `skip-sdv-flood`. Para recalcular, rode `./build/opt2/ocean-stats.ps1 <nome-da-captura>` na raiz do projeto e confira os marcadores `OPT2_DONE`, `All dimensions are saved` e `BUILD SUCCESSFUL` no `gradle.log` de cada captura.

### Perfis do renderizador completo

Os dois perfis repetiram as configurações, a câmera e os hashes das cenas completas. `resume-jfr-coast` e `resume-jfr-sdv-flood` usaram JFR e consultas de timestamp OpenGL durante `GameRenderer.render`. As capturas abaixo incluem o custo da instrumentação e amostram uma nova execução para localizar gargalos.

| Cena | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | GPU mediana / p95 / p99 (ms) | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | --- | --- |
| Enseada sem pack | 2.007 | 57,34 | 16,50 / 25,30 / 28,90 | 1,96 / 2,48 / 2,68 | 9,57 / 16,48 / 21,48 |
| Casco alagado com SDV | 802 | 22,91 | 36,67 / 66,75 / 214,98 | 11,56 / 13,35 / 15,86 | 21,75 / 55,47 / 67,93 |

Na enseada, a etapa de oceano apareceu em 2.909 de 3.490 amostras da thread de renderização. A atualização do campo de espuma apareceu em 439, a luz em 246, a classificação de bioma em 217 e o fator de ondas em 207. No casco com SDV, a etapa apareceu em 1.783 de 2.874 amostras. A conformação do casco apareceu em 220, o campo de espuma em 187, o envio da face de água em 162 e a superfície alagada em 138. As contagens são inclusivas e podem se sobrepor.

Na ordem enseada/casco, o contador de alocação registrou 39,10/100,31 MB/s na renderização e 30,73/44,68 MB/s no servidor integrado. As pausas de GC somaram 116,66/166,18 ms durante as gravações de cerca de 38 s. As duas capturas salvaram as cópias e produziram uma imagem de fim de amostra. A diferença de cadência entre as execuções completas torna prioritária a repetição com instrumentação reduzida.

### Reaproveitamento da amostra de espuma por tick

O campo de espuma já calculava a injeção do espectro no tick inteiro. A grade passou a guardar essa amostra por coordenada. Mudanças de tick, espectro, ajuste de espuma, intensidade climática ou nível da água invalidam a grade. A atenuação da costa é consultada de novo a cada quadro. Advecção, acumulação e dissipação continuam usando o intervalo entre quadros original. A grade limita o armazenamento a 4.096 amostras e reaproveita coordenadas que continuam na área quando a câmera se move.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `foam-before-coast` | 2.182 | 62,34 | 14,35 / 21,48 / 24,93 | 699 | 8,86 / 11,62 / 13,37 |
| `foam-after-coast` | 2.461 | 70,31 | 11,98 / 19,31 / 24,64 | 700 | 8,74 / 11,50 / 15,27 |
| `foam-before-sdv-flood` | 1.065 | 30,43 | 33,49 / 40,94 / 44,97 | 699 | 18,34 / 22,08 / 27,21 |
| `foam-after-sdv-flood` | 1.169 | 33,40 | 32,46 / 38,48 / 42,34 | 700 | 17,50 / 20,65 / 24,17 |

Cada par teve o mesmo hash de `level.dat`, opções, configurações e mods. O p95 reduziu 2,18 ms na enseada e 2,46 ms no casco com SDV em um par por cena. Os pisos sustentados continuam em aberto. O Java 21 compilou e os 418 testes JUnit e as três verificações gráficas passaram. A regressão da grade cobre espuma visível, a atenuação atual, coordenadas negativas e sobrepostas na grade circular, alteração climática, ajuste de espuma e avanço do tick.

Ao dividir os intervalos da variante de espuma em sete janelas de cerca de 5 s, o p95 foi de 18,78 a 19,92 ms na enseada e de 36,94 a 41,39 ms no casco. As sete janelas de cada cena ficaram acima do orçamento de quadro.

### Tentativa de reaproveitar consultas de chunks e atenuação

O protótipo reaproveitou os chunks de colisão das três malhas na leitura de fluido e luz e guardou as quatro amplitudes costeiras vizinhas por thread. Ele consultava novamente a atenuação quando o cliente recebia uma atualização e liberava as referências a chunks no fim da amostragem da malha. A compilação, os 419 testes Java e as três verificações gráficas passaram.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `world-read-coast` | 2.436 | 69,60 | 12,15 / 20,48 / 24,64 | 700 | 8,88 / 11,82 / 17,06 |
| `world-read-sdv-flood` | 1.162 | 33,20 | 32,42 / 39,19 / 44,69 | 700 | 17,61 / 21,41 / 25,17 |
| `world-read-sdv-coast` | 1.993 | 56,94 | 14,73 / 26,25 / 30,53 | 700 | 10,16 / 13,39 / 16,93 |
| `world-read-sea` | 2.233 | 63,80 | 13,51 / 22,34 / 28,17 | 700 | 17,54 / 21,73 / 27,99 |

Em relação às capturas com a alteração de espuma, o p95 piorou na enseada sem pack e no casco com SDV. O protótipo foi removido. A sonda `world-read-sea` confirmou que as coordenadas históricas colocavam a câmera em `minecraft:forest`, perto da água. A captura serve para a borda costeira. A sonda seguinte procura uma área de oceano profundo antes de teleportar a câmera.

### Tentativa de reduzir o trabalho de geometria

A última variante descartou quads afastados do volume visível sem pack, mantendo a amostragem completa da superfície e preservando quads que podiam mudar pelo contato com o casco. Também reuniu distância e deformação do casco na mesma entrada, reaproveitou medidas dos cantos de água sobre o convés e chamou o Iris com parâmetros primitivos. Passaram 420 testes Java, incluindo os limites da projeção nos três LODs e a margem da espuma, e as três verificações gráficas.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `geometry-coast` | 2.418 | 69,09 | 12,28 / 20,25 / 25,36 | 700 | 9,24 / 12,22 / 13,83 |
| `geometry-coast-r2` | 2.460 | 70,29 | 12,02 / 20,06 / 24,30 | 700 | 8,88 / 11,59 / 13,50 |
| `geometry-sdv-flood` | 1.177 | 33,63 | 31,86 / 38,45 / 41,53 | 700 | 18,01 / 20,83 / 24,53 |
| `geometry-sdv-flood-r2` | 1.178 | 33,66 | 31,97 / 38,55 / 44,26 | 700 | 18,48 / 21,44 / 24,23 |
| `geometry-sea` | 2.393 | 68,37 | 12,75 / 19,75 / 24,70 | 700 | 4,54 / 6,02 / 7,19 |
| `geometry-sdv-coast` | 1.905 | 54,43 | 16,25 / 25,54 / 29,31 | 700 | 10,20 / 13,51 / 15,59 |
| `geometry-vanilla` | 2.395 | 68,43 | 12,38 / 19,91 / 24,95 | 699 | 9,04 / 11,83 / 14,24 |

A enseada ficou pior nas duas medições de p95. No casco, a parcela de quadros acima de 33,33 ms diminuiu de 29,60% para 19,46–23,01%. O p95 variou em torno do resultado da espuma e o p99 oscilou para os dois lados. A decisão foi conservar a implementação da espuma e retirar a variante de geometria.

A câmera de mar aberto ficou em `(-559.5, 70, -1770.5)`, yaw 0° e inclinação 12°, em `minecraft:deep_ocean`. A sonda procurou, por amostragem do bioma de geração, uma região de 256 × 256 blocos em torno da posição que passou na busca. A captura vanilla na enseada completou o salvamento com Sodium e Iris ausentes.

### Verificação da versão mantida

A versão final desta rodada conserva a amostra de espuma por tick. A sequência Java 21 `compileJava`, `test --rerun`, `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` passou. A suíte JUnit reexecutou 418 testes, com zero falhas, erros ou casos pulados. As capturas em `retained-*` usam a mesma duração, resolução, preset e distâncias descritos acima, com imagem no fim da janela de medição.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `retained-coast` | 2.472 | 70,63 | 11,88 / 19,67 / 24,79 | 700 | 8,71 / 10,88 / 12,71 |
| `retained-sdv-flood` | 1.153 | 32,94 | 32,07 / 38,79 / 44,14 | 699 | 18,45 / 21,85 / 26,74 |
| `retained-deep-ocean` | 2.308 | 65,94 | 13,15 / 22,12 / 25,90 | 700 | 4,65 / 6,12 / 7,13 |
| `retained-sdv-coast` | 1.942 | 55,49 | 15,44 / 24,68 / 29,26 | 700 | 9,38 / 12,45 / 14,55 |
| `retained-vanilla` | 2.346 | 67,03 | 12,54 / 20,65 / 25,73 | 699 | 8,96 / 12,13 / 16,05 |

As duas execuções da versão mantida na enseada sem pack tiveram p95 de 19,31–19,67 ms. As duas execuções no casco alagado com SDV tiveram p95 de 38,48–38,79 ms. Os respectivos limites continuam em 16,67 e 33,33 ms. A enseada com SDV ficou dentro do orçamento de 30 FPS nessa captura. O oceano profundo com Sodium ficou acima do orçamento de 60 FPS.

As cinco capturas passaram por `OPT2_DONE`, salvamento de todas as dimensões e conclusão bem-sucedida do Gradle. A captura vanilla carregou a enseada com Sodium e Iris ausentes. O ponto em oceano profundo foi o mesmo da variante de geometria e os dados mostram a diferença em um par nesse cenário. Os hashes de `level.dat` dos dois mundos originais e do ZIP do SDV permaneceram iguais. Rotas longas, variação controlada de navios e entidades, esteiras densas, âncoras e uma nova rodada em servidor dedicado seguem na matriz de QA.

Para repetir em PowerShell 7 a partir da raiz, use um nome de captura novo. `-Scene ship-flood -Mode sdv` seleciona o casco alagado e `-Scene sea -Mode sodium` seleciona o ponto de oceano profundo. O lançador e os CSVs desta rodada ficam nas pastas locais indicadas abaixo.

```powershell
$env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot'
$env:SABLE_OPT2_HULL_RUNS = 'E:/SableSeas-OPT2-3f150d2'
./build/opt2/frame-geometry-run.ps1 -Run repetir-enseada -Scene coast -Mode sodium -TimingOnly
./build/opt2/ocean-stats.ps1 repetir-enseada
```

## Amostragem da malha e da espuma — 28/11/2026

A rodada parte de `c0521d8`. A linha de base foi compilada de uma cópia arquivada de suas fontes. As capturas usam as mesmas posições, o preset HIGH, 854 × 480, oito chunks e as janelas de 35 s da rodada anterior. As cópias de execução e os CSVs desta rodada ficam em `F:/SableSeas-OPT2-c0521d8`.

1. `shared-*` compartilha a posição deformada no anel próximo e o cosseno por oitava nos anéis médio e distante. A altura e a espuma conservam seus limites de oitavas. A solução inversa do anel próximo mantém a mesma convergência.
2. `effects-*` também recusa candidatos a espuma ambiente que estão fora do alcance geométrico do núcleo e dos satélites. A consulta de bioma ocorre quando a amostra tem intensidade. A malha solicita geometria costeira somente onde pode aplicar espuma de margem baixa. A comparação bit a bit com a função anterior cobriu 400.000 entradas, incluindo 8.948 amostras de espuma com intensidade positiva.
3. `near-*` também usa o jacobiano da primeira iteração da solução inversa para a espuma do anel próximo e usa a atenuação já consultada pela grade de espuma nas coordenadas que ela cobre naquele quadro. Fora da grade, a consulta segue pelo ambiente do oceano.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | --- |
| `baseline-coast` | 2.454 | 70,11 | 11,88 / 20,31 / 24,84 | 8,68 / 11,62 / 13,79 |
| `baseline-coast-r2` | 2.465 | 70,43 | 11,85 / 20,80 / 25,27 | 8,59 / 11,31 / 16,92 |
| `shared-coast` | 2.463 | 70,37 | 12,06 / 19,44 / 24,21 | 8,57 / 10,99 / 13,79 |
| `effects-coast` | 2.638 | 75,37 | 10,94 / 19,35 / 23,83 | 8,67 / 11,34 / 16,46 |
| `near-coast` | 2.700 | 77,14 | 10,88 / 18,16 / 23,19 | 8,91 / 11,45 / 14,15 |
| `baseline-flood` | 1.051 | 30,03 | 33,03 / 51,06 / 56,22 | 18,20 / 27,86 / 30,23 |
| `baseline-flood-r2` | 1.184 | 33,83 | 31,77 / 38,05 / 40,93 | 18,05 / 20,62 / 24,48 |
| `shared-flood` | 1.156 | 33,03 | 32,07 / 38,91 / 43,69 | 18,25 / 21,46 / 26,01 |
| `effects-flood` | 1.221 | 34,89 | 30,83 / 37,19 / 41,04 | 18,37 / 21,21 / 23,93 |
| `near-flood` | 1.281 | 36,60 | 30,48 / 36,60 / 38,17 | 17,15 / 20,17 / 22,69 |

A variante final ficou abaixo do p95 das duas execuções de base em ambas as cenas. No casco, a primeira execução de base também teve p95 de tick mais alto. A segunda, de 38,05 ms por quadro e 20,62 ms por tick, é a referência com carga de simulação mais próxima de `near-flood`.

### Repetições e armazenamento — 01/12/2026

As primeiras repetições de dezembro tiveram maior tempo de tick e passaram por avisos de atraso durante o aquecimento. O `level.dat` do mundo de origem `New World` também mudou desde novembro. Os JARs das cenas principais coincidiram. Estes resultados registram as condições de dezembro para a variante final. A comparação de desempenho usa pares colhidos no mesmo período.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | --- |
| `near-coast-r2` | 1.485 | 42,43 | 23,66 / 34,68 / 39,96 | 16,89 / 25,57 / 48,24 |
| `near-flood-r2` | 655 | 18,71 | 50,82 / 71,40 / 84,78 | 29,09 / 43,03 / 57,62 |
| `near-ocean` | 1.904 | 54,40 | 16,61 / 27,05 / 31,14 | 7,76 / 9,96 / 13,33 |
| `near-vanilla` | 1.507 | 43,06 | 23,13 / 34,37 / 39,07 | 15,92 / 21,47 / 31,20 |

Cada uma dessas quatro capturas tem `sample-end.png`, CSVs, log e cópia do mundo no disco F. A cena `near-vanilla` carregou sem Sodium e Iris e salvou a cópia. `near-ocean` confirmou `minecraft:deep_ocean` e a posição da rodada anterior.

#### Perfil por etapa

Uma cópia instrumentada marcou o tempo decorrido em nove etapas. O perfil da enseada teve 1.504 quadros e p95 de 36,59 ms. O do casco teve 622 quadros e p95 de 83,80 ms. A tabela mostra a mediana da etapa em todos os quadros e no subconjunto de quadros a partir do p95 do tempo total.

| Etapa | Enseada, global / quadros lentos (ms) | Casco com SDV, global / quadros lentos (ms) |
| --- | --- | --- |
| Campo de espuma | 0,72 / 4,37 | 4,04 / 4,97 |
| Amostragem do anel próximo | 4,68 / 6,27 | 5,96 / 8,10 |
| Envio das faces | 0,85 / 1,21 | 3,19 / 4,80 |
| Contato do casco | 0,02 / 0,02 | 1,96 / 2,42 |
| Tempo fora das nove marcações | 11,75 / 21,48 | 30,93 / 60,78 |

O tempo fora das marcações inclui outras etapas do cliente e espera entre quadros. A expansão do campo de espuma nos quadros lentos da enseada e a preparação do anel próximo são os próximos custos específicos a isolar. Os CSVs por etapa e o resumo estão em `F:/SableSeas-OPT2-c0521d8/phase-near-*` e `_qa/evidence/phase-summary.txt`.

#### Execução no disco F

Os prints, CSVs, logs e mundos de teste ficam em `F:/SableSeas-OPT2-c0521d8/<captura>`. O lançador em `_qa/run.ps1` usa as cópias congeladas de mundos, mods, opções e packs em `_qa/fixtures` e grava as saídas de Gradle e os temporários em `_qa`. O arquivo `_qa/fixtures/sha256.txt` identifica todos os arquivos de entrada. A compilação Java 21, os 421 testes JUnit e as três verificações gráficas passaram com os relatórios gravados no F.

Oito capturas concluídas que ocupavam espaço em C foram movidas para `F:/SableSeas-OPT2-c0521d8/archived-from-c`. Os hashes de logs, CSVs e prints presentes foram verificados. As junções nos caminhos antigos de `build/opt2/runs` apontam para os arquivos físicos no F.

As quatro capturas abaixo completaram a medição e o salvamento. Cada par usou o mesmo save inicial, as mesmas opções e os mesmos JARs, confirmados pelos hashes em `_qa/evidence/f-pair-input-verification.txt`. As duas execuções do casco registraram 86 células internas, 43,0 blocos³ e 46 aberturas.

| Captura no F | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `f-baseline-coast` | 1.448 | 41,37 | 23,87 / 36,86 / 42,97 | 700 | 15,27 / 23,70 / 36,52 |
| `f-candidate-coast` | 1.797 | 51,34 | 17,56 / 30,50 / 34,30 | 700 | 13,62 / 22,39 / 34,25 |
| `f-baseline-flood` | 629 | 17,97 | 52,41 / 78,17 / 85,93 | 699 | 29,63 / 63,28 / 114,63 |
| `f-storage-flood` | 573 | 16,37 | 61,06 / 82,54 / 98,65 | 659 | 33,87 / 90,94 / 174,91 |

Na enseada, o p95 de quadro caiu 6,36 ms e o p95 de tick caiu 1,32 ms. No casco, o p95 de quadro aumentou 4,37 ms e o p95 de tick aumentou 27,66 ms. A diferença na carga de simulação limita a atribuição do resultado do casco à mudança no renderizador. A implementação foi mantida com base na paridade automatizada e no par de novembro do casco, que teve tempos de tick mais próximos. Os limites de 16,67 ms sem pack e 33,33 ms com pack seguem abertos. Os prints selecionados estão na pasta `prints`.

Para repetir uma captura no F a partir da raiz do projeto, use um nome novo. Acrescente `-Baseline` para compilar as fontes de `c0521d8` ou use `-Scene ship-flood -Mode sdv` para medir o casco alagado.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/run.ps1' -Run nova-enseada -Scene coast -Mode sodium -TimingOnly
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' nova-enseada
```

### Perfil do casco e teste de reaproveitamento da última iteração

A nova linha de base é `7c8ca17`. A captura `profile-7c8ca17-flood` registrou 291 quadros com JFR e consultas de duração da CPU e da GPU. O p95 de quadro foi 420,83 ms. Dentro da renderização medida, o p95 da CPU foi 140,62 ms, com resolução de 15,625 ms, e o da GPU foi 14,90 ms. Essas durações cobrem etapas diferentes do quadro e as consultas adicionam custo. Na janela central de 30 s, a carga média total da CPU foi 89,04% e a da JVM foi 45,40%. Os ensaios de comparação abaixo foram executados sem JFR.

O perfil contou 151 de 676 amostras da thread do servidor em `CoastalWaveField.tick`, incluindo 79 em `build`, 39 em `scanChunk` e 23 na distância quadrática. Na renderização, `OceanRenderer.onRenderLevelStage` apareceu em 520 de 1.009 amostras, com 76 em contato com o casco e 58 na atualização da espuma. São contagens inclusivas. A maior pilha de alocação ponderada do mod nessa janela passou pela criação de matrizes das esteiras do Wakes. O JFR e os CSVs do perfil estão em `F:/SableSeas-OPT2-c0521d8/profile-7c8ca17-flood`.

A variante `converged-new-*` reutilizou os cossenos e o jacobiano da última iteração quando a inversão retornava as mesmas coordenadas. Se o limite de iterações avançava mais uma vez ou os parâmetros mudavam, a avaliação original rodava. No ensaio isolado da configuração padrão, a mediana por amostra de malha próxima passou de 1.115 para 950 ns. A espuma de tick inteiro passou de 1.335 para 1.430 ns com maior dispersão. As duas versões produziram os mesmos checksums do ensaio. Passaram 421 testes JUnit e as três verificações gráficas.

| Captura | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `converged-base-coast` | 1.724 | 49,26 | 18,97 / 31,39 / 37,09 | 700 | 14,21 / 21,06 / 30,23 |
| `converged-new-coast` | 1.524 | 43,54 | 22,12 / 37,98 / 44,50 | 699 | 15,96 / 33,70 / 55,45 |
| `converged-base-flood` | 706 | 20,17 | 48,11 / 72,18 / 80,03 | 700 | 26,71 / 46,88 / 90,62 |
| `converged-new-flood` | 506 | 14,46 | 66,28 / 85,42 / 99,64 | 589 | 45,82 / 131,05 / 237,16 |

As quatro capturas completaram a janela de 35 s e salvaram todas as dimensões. Os hashes dos mundos e opções iniciais e os oito JARs coincidiram dentro de cada par. A variante finalizou com p95 de quadros e de ticks mais altos nas duas cenas. A diferença de carga limita a atribuição e a variante foi retirada. O patch, os testes, a confirmação dos hashes e as janelas aproximadas de 5 s estão em `F:/SableSeas-OPT2-c0521d8/_qa/converged`.

### Busca pela costa mais próxima

A variante `coastal-row-new-*` procura os candidatos por fileira na fase de preparação do servidor. Em cada fileira, somente os dois candidatos junto à posição em X podem ser os mais próximos. A busca elimina as fileiras que ultrapassam a menor distância quadrática. Nos empates, considera todos os tipos empatados e conserva a primeira coluna na ordem original para verificar o caminho de água. Os primeiros pares mantiveram a varredura direta abaixo de 16 candidatos.

A implementação de produção coincidiu com a varredura antiga em 78.848 consultas, incluindo coordenadas negativas e perto do limite do mundo, presença, posição da costa, tipo e ambiguidade. Em um traçado curvo sintético com 120 colunas elegíveis, numa JVM Java 21 e cinco repetições alternadas, a mediana caiu de 295 para 118 ns por célula. Com 360 colunas, caiu de 819 para 123 ns. Esse ensaio mede a etapa isolada de seleção. A compilação, os 422 testes JUnit e as três verificações gráficas passaram. A fonte do ensaio e os números estão em `F:/SableSeas-OPT2-c0521d8/_qa/coastal-row`.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `coastal-row-base-coast` | 2.099 | 59,97 | 14,73 / 26,62 / 31,56 | 700 | 11,39 / 17,79 / 23,21 |
| `coastal-row-new-coast` | 2.089 | 59,69 | 15,00 / 25,17 / 29,13 | 700 | 11,72 / 16,23 / 23,08 |
| `coastal-row-new-flood` | 629 | 17,97 | 55,50 / 76,05 / 87,85 | 699 | 31,49 / 80,93 / 111,40 |
| `coastal-row-base-flood` | 862 | 24,63 | 40,27 / 53,32 / 63,50 | 700 | 23,05 / 30,74 / 38,80 |
| `coastal-row-repeat-flood` | 899 | 25,69 | 39,38 / 49,99 / 57,31 | 700 | 22,16 / 28,94 / 33,29 |

As cinco capturas completaram a janela e o salvamento. Os hashes dos insumos coincidiram dentro de cada cena. O casco teve 86 células internas e 43,0 blocos³ nas três execuções. A primeira captura do candidato no casco teve p95 de tick de 80,93 ms. A repetição imediatamente após a linha de base teve p95 de tick de 28,94 ms, próximo dos 30,74 ms da base, e p95 de quadro 3,33 ms menor. Na enseada, a média ficou próxima de 60 FPS e o p95 caiu 1,46 ms. Os alvos de 16,67 ms sem pack e 33,33 ms com pack continuam abertos.

Uma cópia instrumentada no cenário do casco alternou a ordem das duas buscas sobre os mesmos dados do servidor. Pelo menos 2.112 campos passaram pela comparação da escolha e dos empates, com 443.864 consultas cronometradas depois dos 96 primeiros campos. Para campos com 64–127 candidatos, o custo médio da busca foi de 203 para 169 ns por consulta. Para campos com 128 ou mais, foi de 439 para 200 ns. De 16 a 63 candidatos, a varredura direta foi mais rápida. A versão final usa fileiras a partir de 64 candidatos e manteve a paridade em 78.848 consultas sintéticas. Com 120 colunas no ensaio sintético, a nova mediana foi de 302 para 123 ns. A seleção ocupa parte da preparação da costa. Os pares de FPS também refletem a variação dos tempos de tick. [Resumo por faixa](F:/SableSeas-OPT2-c0521d8/_qa/coastal-row/live-audit/audit-summary.txt)

| Captura final sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `coastal-row-final-coast` | 2.232 | 63,77 | 13,19 / 23,33 / 27,72 | 700 | 10,58 / 13,95 / 18,21 |
| `coastal-row-final-flood` | 951 | 27,17 | 37,45 / 48,31 / 54,02 | 699 | 22,00 / 28,64 / 35,09 |

As duas capturas finais voltaram a usar as mesmas entradas de `coastal-row-base-*` e completaram o salvamento. A versão de 64 candidatos reduziu o p95 observado de 26,62 para 23,33 ms na enseada e de 53,32 para 48,31 ms no casco. Ficaram acima do limite 879 de 2.232 quadros na enseada e 713 de 951 no casco. A compilação, os 422 testes JUnit e as três verificações gráficas passaram novamente. [Verificação dos pares e janelas de 5 s](F:/SableSeas-OPT2-c0521d8/_qa/coastal-row/final/pair-inputs-and-gates.txt)

Para repetir, use o mesmo diretório de trabalho e um nome novo de captura. Este lançador usa `7c8ca17` quando recebe `-Baseline`.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/converged/run.ps1' -Run repetir-busca-casco -Scene ship-flood -Mode sdv -TimingOnly
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' repetir-busca-casco
```

## Leitura da atenuação da espuma em lote — 04/12/2026

Os perfis de `1868b9a` usaram o mesmo preset, os mesmos mundos e a mesma câmera das capturas anteriores. Na janela central do perfil da enseada, o oceano apareceu em 2.031 das 2.600 amostras da thread de renderização. A iluminação da água apareceu em 234 e o campo de espuma em 214. No casco, foram 705 de 1.428 amostras para o oceano, 99 para a projeção do contato com o casco e 59 para o renderizador de água sobre o convés. São contagens inclusivas. O p95 da GPU no trecho instrumentado foi de 2,74 ms na enseada e 14,71 ms no casco. [Perfis da enseada e do casco](F:/SableSeas-OPT2-c0521d8/profile-1868-coast/jfr-window.txt) · [JFR do casco](F:/SableSeas-OPT2-c0521d8/profile-1868-flood/jfr-window.txt)

O campo de espuma agora consulta a atenuação de cada chunk uma vez por quadro no cliente e usa uma cópia das amplitudes de corpos d'água vizinhos para interpolar as células. A consulta escalar continua em uso para o servidor e para as coordenadas fora do campo. A expiração e a chave do cache de atenuação são as mesmas da consulta escalar.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `foam-grid-base-coast` | 2.321 | 66,31 | 12,56 / 23,37 / 27,45 | 700 | 10,77 / 14,27 / 18,55 |
| `foam-grid-new-coast` | 2.379 | 67,97 | 12,43 / 21,53 / 26,77 | 700 | 10,01 / 13,35 / 15,16 |
| `foam-grid-base-flood` | 924 | 26,40 | 38,28 / 48,27 / 55,15 | 699 | 22,35 / 29,86 / 40,19 |
| `foam-grid-new-flood` | 944 | 26,97 | 38,12 / 47,18 / 55,43 | 700 | 21,30 / 26,26 / 29,67 |

Os pares de 01/12 coincidiram nos hashes dos insumos e completaram a janela e o salvamento. O p95 de quadro caiu nas duas cenas. O p99 do casco subiu 0,28 ms. O tempo de tick também variou. Ficaram acima do orçamento 862 de 2.379 quadros na enseada e 710 de 944 no casco.

A auditoria em 04/12 alternou as duas leituras no mesmo cliente e comparou o resultado bit a bit em 1.261.568 células, com 959.863 fatores positivos e zero divergências. Incluiu origens em diferentes posições relativas às fronteiras de chunks e amostras fora da região carregada. O tempo médio da leitura de uma grade de 64 × 64 células caiu de 273,44 para 20,76 µs na enseada e de 331,86 para 24,15 µs no casco. A janela cronometrada começa após oito leituras de aquecimento. O tempo de quadro oficial vem dos pares sem essa instrumentação. A compilação com Java 21, 422 testes JUnit e as três verificações gráficas passaram. [Comparação de FPS](F:/SableSeas-OPT2-c0521d8/_qa/render-profile/foam-grid/pair-inputs-and-gates.txt) · [Auditoria no jogo](F:/SableSeas-OPT2-c0521d8/_qa/render-profile/foam-grid/audit)

### Variante de contato com o casco e água sobre o convés

A variante passou pela mesma interpolação triangular com índices já calculados, reutilizou uma entrada para distância e deslocamento do contato, evitou chamar o recorte em quads fora dos limites horizontais dos cascos e reutilizou as profundidades de canto entre snapshots de alagamento. Para a distância de contato, a raiz quadrada manteve o resultado em `float` com retorno a `hypot` quando o arredondamento pudesse divergir. Um ensaio isolado comparou 2,5 milhões de valores e mediu mediana de 15,87 para 4,13 ns por distância. Passaram 425 testes JUnit e as três verificações gráficas na variante.

| Captura sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `hull-render-base-coast` | 2.402 | 68,63 | 12,59 / 23,28 / 27,57 | 700 | 10,06 / 14,96 / 18,81 |
| `hull-render-new-coast` | 1.827 | 52,20 | 17,50 / 29,69 / 36,51 | 700 | 12,45 / 18,09 / 26,04 |
| `hull-render-base-flood` | 798 | 22,80 | 43,13 / 60,59 / 68,91 | 699 | 24,82 / 37,65 / 46,29 |
| `hull-render-new-flood` | 692 | 19,77 | 49,33 / 66,73 / 78,67 | 699 | 30,02 / 42,59 / 55,02 |

A linha de base das quatro capturas incluiu a leitura em lote da espuma. Os hashes de mundos, opções e mods coincidiram por cena. A versão experimental teve tempos de quadro e tick maiores nas duas capturas. Os logs, prints e as fontes da sonda estão no F. [Comparação bruta](F:/SableSeas-OPT2-c0521d8/_qa/render-profile/hull-render/pair-inputs-and-gates.txt)

A auditoria executou as duas projeções do contato no mesmo quadro e alternou a ordem a cada amostra. Em 80 verificações, as 482.687 distâncias e os deslocamentos correspondentes coincidiram bit a bit. Após oito verificações de aquecimento, a média da preparação do contato caiu de 2,078 para 1,524 ms em 72 pares. As alterações no recorte e no cache do convés foram retiradas para medir separadamente as mudanças de contato e a reutilização dos índices da malha. [Resumo da auditoria](F:/SableSeas-OPT2-c0521d8/_qa/render-profile/hull-render/audit/summary.txt)

| Captura final sem JFR | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `contact-only-coast` | 2.557 | 73,06 | 11,67 / 19,88 / 24,29 | 699 | 9,35 / 12,61 / 15,52 |
| `contact-only-flood` | 1.149 | 32,83 | 32,11 / 39,92 / 46,36 | 699 | 19,47 / 23,93 / 27,34 |

As capturas finais completaram o salvamento e coincidiram nos hashes dos insumos com `hull-render-base-*`. Os tempos de tick diminuíram de 14,96 para 12,61 ms na enseada e de 37,65 para 23,93 ms no casco, ambos no p95. A auditoria de contato mede o ganho da etapa diretamente. A variação entre as execuções também contribui para a diferença de tempo de quadro. Ficaram acima do orçamento 743 de 2.557 quadros na enseada e 365 de 1.149 no casco. A implementação restrita ao contato foi mantida após a compilação Java 21, 423 testes JUnit e três verificações gráficas. [Verificação dos pares](F:/SableSeas-OPT2-c0521d8/_qa/render-profile/hull-render/contact-only/pair-inputs-and-gates.txt)

Para repetir uma captura, use a raiz do projeto e um nome novo. O parâmetro `-Baseline` seleciona as fontes da rodada com a leitura em lote da espuma. Para a enseada, use `-Scene coast -Mode sodium`.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/render-profile/hull-render/run.ps1' -Run repetir-contato-casco -Scene ship-flood -Mode sdv -TimingOnly
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' repetir-contato-casco
```

## Atualização da cor da água por região — 04/12/2026

A linha de base `11be653` preenchia a grade inteira de 129 × 129 pontos a cada atualização, mesmo com oito chunks de distância. Na sonda da enseada, 229 de 2.291 quadros atualizaram a grade. A etapa teve mediana de 6,031 ms e p95 de 7,403 ms. O p95 de quadro foi 29,357 ms quando houve atualização e 23,022 ms nos demais quadros. A nova versão preenche a área usada pelos três anéis e a margem para o encaixe da câmera em blocos de 16. Ela mantém a posição da grade, o espaçamento de oito blocos, a interpolação e os gatilhos de atualização. Aumentar o raio desenhado também solicita um preenchimento. Consultas ocasionais fora da área preenchida usam os pontos correspondentes da mesma grade.

| Captura sem sonda | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `biome-base-coast` | 2.659 | 75,97 | 11,11 / 18,52 / 23,63 | 700 | 9,42 / 12,64 / 17,36 |
| `biome-new-coast` | 2.722 | 77,77 | 11,13 / 18,51 / 20,97 | 700 | 9,40 / 12,98 / 15,71 |
| `biome-base-flood` | 1.122 | 32,06 | 33,31 / 40,23 / 44,17 | 700 | 19,70 / 23,05 / 29,63 |
| `biome-new-flood` | 1.125 | 32,14 | 33,05 / 40,24 / 53,17 | 700 | 20,04 / 25,58 / 35,62 |

Os quatro ensaios usaram o mesmo preset e completaram o salvamento. Os hashes dos seis arquivos de configuração e mundo inicial e dos oito JARs coincidiram dentro de cada par. O p95 de quadro variou menos de 0,01 ms nas duas cenas. O p99 caiu 2,66 ms na enseada e subiu 9,00 ms no casco. No casco, a proporção de quadros acima de 33,33 ms caiu de 49,8% para 45,1%, e o p99 de tick subiu de 29,63 para 35,62 ms. Na enseada, 668 de 2.722 quadros ultrapassaram 16,67 ms. A compilação, 424 testes Java 21 e as três verificações gráficas passaram. [Pares e janelas de 5 s](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/pair-inputs-and-gates.txt) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/junit-report/index.html)

| Sonda da atualização | Consultas por atualização | Mediana da etapa antes → depois | p95 da etapa antes → depois |
| --- | ---: | ---: | ---: |
| Enseada | 16.641 → 1.521 | 6,031 → 0,727 ms | 7,403 → 0,798 ms |
| Casco com SDV | 16.641 → 1.521 | 6,163 → 0,607 ms | 7,518 → 0,826 ms |

A sonda conferiu 112.520 cores interpoladas contra o preenchimento completo, incluindo posições fracionárias e a margem do próximo encaixe. As duas execuções coincidiram em todos os pontos. A primeira sonda da base com SDV encerrou por falta de memória nativa da JVM antes da janela. A repetição com as mesmas opções completou a janela e o salvamento. A implementação regional foi mantida pelo ganho direto da atualização. [Medição da etapa](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/biome-phase-summary.json)

Após a mudança, o p95 dos quadros sem tick do cliente foi de 12,20 ms na enseada e 26,64 ms no casco. Nos quadros com tick, foi de 19,15 e 40,92 ms. Nos 5% mais lentos, a mediana do tick foi de 5,50 ms na enseada e 11,63 ms no casco. A mediana da passagem do oceano nesses quadros foi de 10,15 e 17,08 ms. O casco gerou 72.904 nós de esteira, dos quais 51.368 foram descartados por estarem em interiores secos, depois da criação. No JFR anterior, `WakeHandler.tick` apareceu em 157 de 550 amostras de execução do tick do cliente no casco. O ensaio isolado de cópias em lote dos buffers do Wakes teve custo maior nas três resoluções testadas. [Tempos de quadro e tick](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/remaining-stalls.txt) · [Pilhas do tick com SDV](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/historical-tick-flood.txt) · [Ensaio dos buffers](F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/wake-advance-bench.txt)

Para repetir, execute na raiz do projeto com um nome novo. Acrescente `-Baseline` para comparar com `11be653` ou use `-Scene ship-flood -Mode sdv` para a cena do casco.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/biome-refresh/run.ps1' -Run repetir-cor-enseada -Scene coast -Mode sodium -TimingOnly
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' repetir-cor-enseada
```

## Simulação de esteiras fora do interior seco — 04/12/2026

A geração de esteiras do casco no Wakes 1.4.1 inicializa quatro grades de 18 × 18 por nó na resolução `SIXTEEN`. A auditoria anterior mostrou que 51.368 de 72.904 nós acabavam descartados em pontos secos. Na variante, a consulta ocorria antes de criar essas grades. O nó seco mantinha sua posição no conjunto temporário da fábrica e usava uma única simulação compartilhada que ignorava a inicialização dos pixels. O envio ao simulador pulava esses nós. O contexto valia apenas durante a chamada da fábrica que recebia os rastros do casco.

Na cópia de auditoria, a fábrica rodou também pelo caminho original a cada 20 chamadas. Em 206 lotes comparou a ordem, as posições, a altura, o nível de propagação e a decisão de descarte dos 7.279 nós. Os 2.143 nós úmidos tiveram as mesmas grades e intensidades iniciais. Os 5.136 secos usaram o marcador e o teste terminou com zero diferenças. As chamadas de referência fora do contexto criaram as simulações completas. [Auditoria](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/audit-counts.txt)

O teste de cadência usou `d70df9b` como base, com preset HIGH, 854 × 480, oito chunks de renderização e simulação, 35 s de aquecimento e 35 s de medição. Os pares usaram a mesma cópia inicial de cada mundo, configurações, mods e ZIP de SDV. A câmera ficou parada. Na segunda comparação com SDV, a ordem foi invertida e a variante rodou antes da base. As seis capturas concluíram a amostra e salvaram as dimensões. [Hashes e janelas de 5 s](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/pair-inputs-and-gates.txt)

| Captura | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Ticks | Tick mediana / p95 / p99 (ms) |
| --- | ---: | ---: | --- | ---: | --- |
| `wakes-base-coast` | 2.765 | 79,00 | 11,06 / 18,20 / 19,73 | 700 | 9,39 / 11,98 / 14,72 |
| `wakes-new-coast` | 2.825 | 80,71 | 10,75 / 18,02 / 20,20 | 700 | 9,27 / 12,44 / 16,04 |
| `wakes-base-flood` | 1.104 | 31,54 | 32,89 / 43,14 / 55,36 | 700 | 20,54 / 26,76 / 30,76 |
| `wakes-new-flood` | 1.168 | 33,37 | 32,98 / 37,19 / 44,51 | 700 | 19,03 / 22,60 / 29,43 |
| `wakes-repeat-base-flood` | 1.157 | 33,06 | 33,39 / 37,92 / 43,97 | 700 | 19,16 / 22,97 / 26,14 |
| `wakes-repeat-new-flood` | 1.097 | 31,34 | 34,58 / 39,77 / 46,54 | 700 | 19,52 / 24,25 / 28,82 |

A variante foi retirada. Com SDV, a primeira comparação reduziu o p95 em 5,95 ms e manteve aproximadamente 44% dos quadros acima de 33,33 ms. Na repetição, o p95 subiu 1,85 ms e a parcela acima do orçamento aumentou de 50,9% para 63,0%. A auditoria confirmou a redução das alocações da fábrica para os nós secos. A cadência na enseada e nos dois pares com SDV ficou acima dos limites de 16,67 e 33,33 ms em todas as janelas de 5 s. Passaram a compilação Java 21, 424 testes JUnit e as verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` da variante. Os prints registram a água e o casco com fases de onda distintas. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/junit-report/index.html) · [Gráficos](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/graphics.log) · [Enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-verificacao-esteiras.png) · [Casco com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-esteiras-secas.png)

O ensaio isolado que alterna as referências das três grades do Wakes comparou 16.000 passos por resolução, incluindo bordas e vizinhos. Teve paridade nos buffers. O tempo mediano por passo variou de 298,9 para 307,7 ns a 8 pixels, de 851,3 para 827,2 ns a 16 e de 2.916,6 para 2.741,1 ns a 32. O ganho de 2,8% na resolução do cenário com SDV ficou restrito ao ensaio isolado. O protótipo não foi aplicado ao mod. [Ensaio das grades](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/wake-ring-bench.txt)

Na raiz do projeto, o primeiro comando reproduz a base com SDV e o segundo usa a cópia da variante no F. Troque o nome a cada execução e recalcule as métricas com o terceiro comando. As cópias, os prints e os relatórios são gravados no F.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/run.ps1' -Run repetir-esteiras-base -Scene ship-flood -Mode sdv -TimingOnly -Baseline
& 'F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/run.ps1' -Run repetir-esteiras-variante -Scene ship-flood -Mode sdv -TimingOnly -CandidateSnapshot
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' repetir-esteiras-variante
```

## Consultas de fluido abaixo da altura mínima — 04/12/2026

A sonda na enseada encontrou 2.183.557 consultas que calculavam a superfície completa. Em 949.967 delas, o bloco estava abaixo da altura de repouso convertida para `float`, e a consulta completa devolveu a mesma resposta de submersão em todos os casos. A sonda incluiu o aquecimento e a janela de amostragem. [Contadores](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/fluid-audit-counts.txt)

A transformação visual soma uma elevação não negativa à altura de repouso para o espectro ambiente finito. O protótipo no F usou essa propriedade depois de confirmar a coluna ondulada e a presença de água na altura do mar. Na comparação inicial com Sodium e sem shader pack, o p95 passou de 18,96 para 18,15 ms, o p99 de 21,17 para 19,87 ms e a média de 77,66 para 78,49 FPS. A base mediu 2.718 quadros e o protótipo, 2.747. O p95 do tick do servidor integrado subiu de 11,56 para 12,55 ms. [Base](F:/SableSeas-OPT2-c0521d8/fluid-base-coast/frames.csv) · [Protótipo](F:/SableSeas-OPT2-c0521d8/fluid-new-coast/frames.csv)

A segunda versão limitou a saída rápida a espectros gerados com coeficientes finitos e amplitudes representáveis, nível do mar dentro da faixa inteira e intensidade climática até 2. Os demais casos usaram a consulta completa. Os dois testes de regressão exercitaram a comparação após o arredondamento, mar abaixo de zero, tempestade e retorno ao caminho completo para espectros mais extremos ou personalizados. Passaram a compilação Java 21, os 426 testes e as três verificações gráficas. A primeira captura desta versão encerrou durante o aquecimento por falta de memória em uma alocação nativa do Sodium. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/fluid-final-junit-report/index.html) · [Relatório da interrupção](F:/SableSeas-OPT2-c0521d8/fluid-final-coast/crash-reports/crash-2026-12-04_16.56.11-client.txt)

O par completo no casco alagado com SDV confirmou 86 células e 43,0 blocos³ antes da amostragem em ambas as cópias. A média passou de 31,91 para 33,20 FPS. O p95 passou de 39,75 para 39,81 ms e o p99 de 46,14 para 47,43 ms. O p95 do tick integrado passou de 25,02 para 25,51 ms. A parcela de quadros acima de 33,33 ms caiu de 539/1.117 (48,3%) para 416/1.162 (35,8%). A comparação usou 3.072 MiB de heap máximo nos dois lados. Uma segunda captura da enseada com outro Minecraft ativo foi descartada da comparação. A base seguinte encerrou ao reservar memória nativa para Metaspace. [Casco com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-consulta-de-fluido.png) · [Falha da base da enseada](F:/SableSeas-OPT2-c0521d8/fluid-guard-base-coast-quiet/hs_err_pid20920.log)

Na repetição da enseada, os dois lados usaram 2.560 MiB de heap máximo, com o mesmo preset HIGH, 854 × 480, oito chunks de renderização e simulação e 35 s de amostragem. A base produziu 2.975 quadros a 85,00 FPS médios e a variante, 2.842 a 81,20 FPS. O p95 e o p99 passaram de 17,47/19,18 para 18,09/22,29 ms. O p95 dos ticks passou de 11,73 para 12,69 ms. A parcela acima de 16,67 ms passou de 390/2.975 (13,1%) para 411/2.842 (14,5%). Os hashes dos mundos iniciais, das opções, das configurações, dos mods e do ZIP de SDV coincidiram em cada par. A variante da consulta foi retirada. [Dados e hashes](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/fluid-pair-inputs-and-gates.txt) · [Print da variante sem pack](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-consulta-de-fluido.png)

Para repetir o par sem shaders, use a raiz do projeto e altere os nomes das capturas. O script também aceita `-Scene ship-flood -Mode sdv -HeapMiB 3072` nos dois lados para reproduzir o par do casco.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/run.ps1' -Run fluid-guard-minha-base -Scene coast -Mode sodium -HeapMiB 2560 -TimingOnly -Baseline
& 'F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/run.ps1' -Run fluid-guard-minha-variante -Scene coast -Mode sodium -HeapMiB 2560 -TimingOnly -GuardedFluidSnapshot
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' fluid-guard-minha-base
& 'F:/SableSeas-OPT2-c0521d8/_qa/stats.ps1' fluid-guard-minha-variante
```

## Iluminação de vértices secos da malha — 04/12/2026

No perfil histórico da enseada, `sampleWaterLight` apareceu em 290 das 2.441 amostras da passagem do oceano. A variante no F adiou luz, alpha e cor dos vértices secos que nenhuma face de água ou emenda de LOD lê. Um teste isolado enumerou as faces e emendas com 2.492.796 decisões, das quais 1.452.417 permitiram pular a leitura. A implementação e a enumeração coincidiram em todos os casos. [Perfil histórico](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/historical-ocean-stacks.txt) · [Teste isolado](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/dry-quad-parity.txt)

A versão experimental completou a captura e o salvamento na enseada. Em 2.762 quadros, obteve 78,91 FPS médios e p95/p99 de 19,19/23,27 ms. A referência anterior com os mesmos hashes e 3.072 MiB máximos teve 77,66 FPS médios e p95/p99 de 18,96/21,17 ms. A base contemporânea foi interrompida na alocação de memória nativa. A variante da malha fica no F para reprodução. [Captura da variante](F:/SableSeas-OPT2-c0521d8/prints/enseada-teste-iluminacao-da-malha.png) · [Hashes e janelas](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/fluid-pair-inputs-and-gates.txt)

## Base mantida após os três ensaios — 04/12/2026

O código mantido é o de `d70df9b`. Na enseada sem shaders, a última base mediu 85,00 FPS médios e quadro p95 de 17,47 ms, ante o limite de 16,67 ms. No casco alagado com SDV, mediu 31,91 FPS médios e p95 de 39,75 ms, ante o limite de 33,33 ms. As duas capturas concluíram a amostra e salvaram a cópia. As metas sustentadas e as cenas em movimento seguem em aberto. [Enseada sem shaders](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-base-validada.png) · [Casco com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-base-validada.png)

Na verificação final, passaram a compilação em Java 21, 424 testes JUnit em 75 suítes e as três verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/retained-junit-report/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/retained-graphics.log)

## Distâncias da malha e leitura do amortecimento — 04/12/2026

O perfil histórico da passagem do oceano com SDV registrou 42 amostras de execução em `FdLibm.Hypot.compute` e 22 em `StrictMath.hypot`, de 929 amostras dentro do renderizador. A variante de distância reaproveita o mesmo `Math.hypot` por vértice e quadro na opacidade, na cor das faces e no desvanecimento distante. Os valores usam as mesmas coordenadas horizontais, inclusive nas emendas, onde só a altura muda. O ensaio isolado comparou 5.632.000 posições de armazenamento de cantos nas três escalas e incluiu coordenadas próximas às bordas do mundo. As saídas coincidiram. A mediana do trecho sintético foi de 0,284 para 0,120 ms por quadro. A compilação direta Java 21 e os 425 testes JUnit, incluindo a regressão das cores emitidas nos três espaçamentos, passaram. O ensaio sintético mede o trecho de cálculo e deixa a cadência em jogo a verificar. [Perfil histórico](F:/SableSeas-OPT2-c0521d8/_qa/wakes-dry/historical-ocean-stacks.txt) · [Ensaio das distâncias](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/distance-parity.txt) · [JUnit da variante](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/distance-full-tests.log)

A segunda variante resolve o nível uma vez e lê as quatro amplitudes locais do cliente sob a mesma trava. As chamadas do servidor continuam buscando ou calculando cada amplitude pelo método existente. A comparação isolada com as quatro leituras escalares coincidiu em 70.941 posições, com amplitudes cadastradas e ausentes. Sem concorrência no ensaio, as medianas variaram de 29,77–31,26 para 22,55–23,18 ns por consulta. A sonda de estresse com outro escritor manteve o resultado numérico e variou conforme a disputa pela trava. O escritor publica continuamente durante esse ensaio sintético. [Ensaio do amortecimento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/macro-measurements.txt)

A sonda salva, por quadro, doze intervalos da passagem do oceano, o tick do cliente e a linha do tempo do servidor integrado. A checagem do relatório usou tempos sintéticos conhecidos para conferir percentis, quadros acima do limite e sobreposição de ticks. A janela inicial de oito minutos terminou antes de iniciar o jogo. Outro Minecraft continuou ativo durante a espera e restavam cerca de 1–2 GiB de memória virtual livre. As duas variantes e a sonda ficaram no F. O código mantido continua sendo o da última base validada. [Espera por recursos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/quiet-window.txt) · [Checagem do relatório](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/analyzer-selftest.txt)

O comando abaixo usa o mesmo cenário, modo gráfico e limite de memória nos dois lados. Troque `-DistanceCandidate` por `-MacroCandidate` para medir a segunda variante em outra execução. Use `-Scene coast -Mode sodium` nos dois lados para medir a enseada sem shaders. O script captura o print ao fim e salva os CSVs no F.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run.ps1' -Run phase-base-flood -Scene ship-flood -Mode sdv -TimingOnly
& 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run.ps1' -Run phase-distance-flood -Scene ship-flood -Mode sdv -TimingOnly -DistanceCandidate
& 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/report.ps1' phase-base-flood phase-distance-flood
```

A primeira rodada em jogo completou cinco capturas. O cliente e o Gradle da referência com SDV encerraram por falha na reserva de memória nativa enquanto outro Minecraft executava. A repetição da referência completou a captura e o salvamento, com p95 de 38,11 ms e 34,17 FPS médios. Com tick do cliente, o p95 foi de 40,41 ms. Nos demais quadros, foi de 25,67 ms. Nos 5% mais lentos, as medianas da amostragem da malha próxima e da espuma foram de 5,03 e 3,51 ms. A etapa de envio dos buffers ao Iris teve p95 de 0,30 ms na CPU, que mede a chamada de envio. [Diagnósticos de memória e CPU](F:/SableSeas-OPT2-c0521d8/phase-base-flood/) · [Print do perfil com shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-perfil-por-etapas.png)

Na primeira referência da enseada, o p95 foi de 18,26 ms e a média, 83,91 FPS. A repetição mediu 23,19 ms e 70,94 FPS. O monitor estimou menos de um segundo de CPU de outros clientes durante cada amostra de referência da enseada. As duas referências mostram a variação entre execuções do mesmo código. As primeiras amostras das variantes tiveram outras instâncias ativas consumindo CPU, e foram mantidas apenas para diagnóstico. [Monitor de concorrência](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/client-overlap-initial.csv) · [Print do perfil sem shaders](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-perfil-por-etapas.png)

Na segunda comparação com SDV, a variante de distância reduziu a mediana do envio da malha próxima de 1,376 para 1,270 ms. O p95 do quadro inteiro subiu para 39,70 ms. A variante de amortecimento mediu 37,57 ms de p95 e 46,08 ms de p99, diante de 38,11 e 43,77 ms na base. As três capturas tiveram os mesmos hashes de mundo, configurações e mods. [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/flood-current-hashes.txt)

### Adiantamento do cálculo de espuma

O protótipo calcula até 1.024 amostras do próximo tick em cada quadro que reutiliza o tick atual. As amostras têm a mesma posição, o mesmo tempo e os parâmetros do espectro registrados durante o cálculo. Alterações de configuração, clima ou nível da água invalidam o lote. O caminho síncrono atende posições novas, saltos de tick e amostras ainda não antecipadas. O ensaio isolado comparou 786.432 amostras entre as revisões, incluindo deslocamento, teleporte, mudanças de tempo e 36.271 amostras acima do limiar de injeção. Os hashes das amostras coincidiram. [Paridade da espuma](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-parity.txt)

Para reduzir a variação entre processos, a captura alterna a antecipação em blocos de cinco segundos no mesmo cliente. O relatório descarta os primeiros 700 ms de cada bloco e os 50 ms finais. A base desse teste usa o mesmo protótipo com a antecipação desativada, incluindo a captura dos parâmetros por lote.

```powershell
& 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run.ps1' -Run phase-meu-teste-espuma -Scene coast -Mode sodium -TimingOnly -FoamCrossover
& 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/compare-foam.ps1' phase-meu-teste-espuma
```

No teste alternado de 1.024 amostras, o p95 do quadro na enseada passou de 17,94 para 15,91 ms e atingiu o orçamento de 16,67 ms nos três blocos ligados. O p95 da etapa de espuma caiu de 2,68 para 1,09 ms. No casco com SDV, o p95 do quadro passou de 35,19 para 34,35 ms e o p99 de 38,47 para 36,64 ms. O p95 de espuma nos quadros com tick caiu de 3,46 para 3,11 ms. Nos quadros sem tick, subiu de 0,21 para 1,26 ms.

O teste de 05/12 com 4.096 amostras teve seu próprio controle. Na enseada, o p95 do quadro caiu de 19,56 para 17,21 ms e o da espuma passou de 2,96 para 2,97 ms. No casco com SDV, o p95 do quadro caiu de 51,47 para 45,37 ms, e o trabalho de espuma nos quadros sem tick passou de 0,23 para 4,57 ms no p95. A versão final foi testada com 1.024, o menor lote já verificado, para limitar o trabalho extra por quadro. Cada comparação alternada é relativa à captura em que foi medida. [Relatório dos testes alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-crossover-report.txt)

### Comparação sem a sonda por etapas — 05/12/2026

A base `2412f68` e a variante de 1.024 amostras rodaram com Java 21, preset HIGH, 854 × 480, renderização e simulação de oito chunks e heap máximo de 2.560 MiB. Cada lado usou 35 s de aquecimento e 35 s de amostra, com cópia do mundo, clima limpo e câmera fixa em cada cena. No casco, a carga inicial foi de 43,0 blocos³ em 86 células. As capturas de cadência gravam quadros e ticks do servidor integrado, sem a sonda da passagem do oceano, JFR ou temporizadores da GPU.

| Cena e versão | Quadros | FPS médios | Mediana / p95 / p99 do quadro (ms) | Quadros acima do orçamento | p95 do tick (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem shaders, base | 2.677 | 76,49 | 11,29 / 18,63 / 22,56 | 693 (25,89%) | 13,30 |
| Enseada sem shaders, variante | 2.805 | 80,14 | 11,36 / 16,84 / 20,47 | 152 (5,42%) | 12,73 |
| Casco com SDV, base | 1.125 | 32,14 | 33,37 / 41,60 / 47,76 | 577 (51,29%) | 25,07 |
| Casco com SDV, variante | 1.069 | 30,54 | 33,61 / 47,84 / 54,17 | 579 (54,16%) | 28,18 |
| Casco com SDV, base na ordem inversa | 1.151 | 32,89 | 33,49 / 38,09 / 42,95 | 606 (52,65%) | 22,25 |
| Casco com SDV, variante na ordem inversa | 1.142 | 32,63 | 33,05 / 37,99 / 45,64 | 515 (45,10%) | 22,41 |

Na enseada, quatro das sete janelas de 5 s da variante ficaram abaixo de 16,67 ms no p95. Na base, nenhuma janela atingiu esse orçamento. O p95 total da variante ficou 0,18 ms acima do limite. No primeiro par com SDV, o p95 cresceu 6,25 ms, junto com o p95 dos ticks do servidor integrado. Todas as janelas de 5 s dos dois lados excederam 33,33 ms. [Percentis por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-capture-stats.txt) · [Hashes e conferência do salvamento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-capture-checks.txt) · [Monitor de instâncias](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-client-overlap.csv)

No segundo par com SDV, a variante rodou primeiro, compilada da cópia arquivada conferida contra a versão do primeiro par. O p95 caiu 0,11 ms e o p99 subiu 2,70 ms. A repetição confirmou a piora do p99, e nenhuma janela com SDV atingiu 33,33 ms no p95. As seis capturas completaram a amostragem e salvaram o mundo. Os hashes dos insumos coincidiram dentro de cada par. Durante as amostras, o monitor não observou outro Minecraft. [Medições na ordem inversa](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-repeat-capture-stats.txt) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-repeat-capture-checks.txt) · [Monitor](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/production-repeat-client-overlap.csv) · [Print da base](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-espuma-referencia-repeticao.png) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-espuma-antecipada-repeticao.png)

A antecipação saiu da branch por piorar o p99 nos dois pares com SDV. As variantes de distância da malha e leitura de amortecimento também ficaram nas cópias de ensaio no F. Na referência mantida desta rodada, a enseada mediu 76,49 FPS médios e p95 de 18,63 ms. No casco com SDV, a referência mediu 32,14–32,89 FPS médios e p95 de 38,09–41,60 ms. Os dois orçamentos de quadro seguem em aberto. A comparação usou cenas fixas e não cobre rotas mais longas, viradas de casco, diferentes contagens de entidades ou as manobras de âncora.

A variante passou na compilação Java 21, em 425 testes de 75 suítes e nas verificações gráficas `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. Os prints registram a mesma vista em fases distintas da onda. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-production-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-production-graphics.log) · [Enseada sem shaders](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-espuma-antecipada.png) · [Casco com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-espuma-antecipada.png)

Depois de retirar a variante, a base passou na compilação Java 21, nos 424 testes de 75 suítes e nas mesmas três verificações gráficas. [JUnit da base](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/final-base-junit/index.html) · [Verificações gráficas da base](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/final-base-graphics.log)

Para repetir em PowerShell a partir da raiz do projeto, execute os dois comandos de captura em sequência e use nomes inéditos. Use os sufixos `-coast` e `-flood` para selecionar o orçamento no relatório. Para repetir na enseada sem shaders, use `-Scene coast -Mode sodium` e altere os nomes nas três linhas. O script copia a cena e grava os resultados no F. A opção `-FoamSnapshot` compila a cópia arquivada da variante. [Patch da variante](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-production.patch)

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
& "$qa/run.ps1" -Run repetir-espuma-base-flood -Scene ship-flood -Mode sdv -HeapMiB 2560 -TimingOnly -RawBaseline
& "$qa/run.ps1" -Run repetir-espuma-variante-flood -Scene ship-flood -Mode sdv -HeapMiB 2560 -TimingOnly -FoamSnapshot
& "$qa/production-gates.ps1" -Run repetir-espuma-base-flood,repetir-espuma-variante-flood | Format-List
```

## Atribuição do tick do cliente e acesso ao terreno — 05/12/2026

Dois perfis JFR do casco alagado com SDV usaram a base mantida, a mesma cópia inicial de 86 células com 43,0 blocos³ e os parâmetros de captura da seção anterior. O primeiro agrupou as pilhas pela presença de `Minecraft.tick`. O segundo sincronizou os eventos JFR com os intervalos medidos de cada tick e quadro. Nas 2.282 amostras Java da thread de renderização do segundo perfil, 2.266 concordaram entre os critérios de pilha e de horário. Esse perfil registrou 704 ticks do cliente e 632 quadros. [Pilhas do primeiro perfil](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-jfr-flood.txt) · [Pilhas alinhadas com os quadros](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clock-jfr-flood.txt) · [Print do perfil](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-perfil-do-tick.png)

As rotinas `WakeSimulation.advance` e `solve` foram o topo de 110 das 540 amostras durante o tick do primeiro perfil e de 108 das 555 no segundo. Nos quadros dos 5% mais lentos do segundo perfil, elas foram o topo de 13 das 23 amostras durante o tick. Fora do tick, `OceanRenderer.onRenderLevelStage` apareceu em 1.234 das 1.727 pilhas na thread de renderização. `RenderedOceanSurface.rawHeightAt` e `PalettedContainer.get` foram o topo de 110 e 89 amostras. As gravações com JFR tiveram p95 de 151,21 e 135,30 ms, acima da faixa recente das capturas simples de 38,09–41,60 ms. Os dados do JFR servem para localizar as rotinas mais frequentes nas pilhas.

O ensaio isolado de esteiras comparou três mudanças nos acessos às grades de simulação. Os resultados coincidiram após 16.000 atualizações de nós por variante e resolução, incluindo bordas e vizinhos. A 32 pixels, a mediana foi de 3.389,6 ns na base, 3.368,2 ns ao reusar linhas na passagem de avanço, 4.129,0 ns com cópias de intervalo e 3.365,4 ns ao reusar linhas no cálculo da onda. A 8 e 16 pixels, as medianas das variantes subiram. O ensaio ficou arquivado no F. [Comparação das grades](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-rows-bench.txt)

A rodada também comparou duas hipóteses em jogo. A malha reaproveitou a consulta do chunk enquanto percorria vértices vizinhos. Cada vértice leu o estado do fluido da sua própria coluna, inclusive em terreno seco, água sob cascos e fronteiras de chunks. No SDV, o JFR atribuiu 102,0 MB de peso amostrado a alocações cujo primeiro método do Sable Seas é `IrisCompat.beginWaterBlock` durante a janela. A segunda hipótese usou uma chamada com argumentos primitivos para a mesma marcação de água. [Estimativas de alocação do JFR](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clock-jfr-allocations.txt)

O ensaio isolado da marcação do Iris conferiu um total acumulado de argumentos em 2.400.000 pares de chamadas por versão. Nas rodadas medidas, o caminho reflexivo alocou 80 bytes por par e a chamada tipada registrou zero. Os tempos variaram de 27,3 a 42,0 ns com reflexão e de 7,4 a 9,7 ns com a chamada tipada. O ensaio isolou o despacho e usou um receptor de teste. [Comparação do despacho](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-dispatch-benchmark.txt)

### Reuso do chunk na amostragem da malha

As quatro capturas sem JFR usaram o preset HIGH, 854 × 480, oito chunks de renderização e simulação, 2.560 MiB de heap máximo e 35 s de aquecimento mais 35 s de amostragem. Os pares conferiram os hashes do mundo inicial, das configurações, dos mods e do shader pack. O monitor não observou outro Minecraft. A atividade de outros aplicativos variou entre as cenas e dentro delas. A captura inicial do casco teve uma leitura pontual da atividade da máquina. O monitor contínuo iniciou antes das três capturas restantes. [Verificação dos pares](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns-capture-checks.txt) · [Carga durante a janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns-host-load.txt)

| Cena e versão | Quadros | FPS médios | Mediana / p95 / p99 de quadro (ms) | Quadros acima do orçamento | p95 do tick (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem shaders, base | 2.191 | 62,60 | 14,06 / 23,26 / 29,07 | 760 | 16,82 |
| Enseada sem shaders, variante | 2.241 | 64,03 | 13,32 / 25,13 / 33,46 | 807 | 18,08 |
| Casco com SDV, base | 951 | 27,17 | 36,79 / 54,13 / 63,03 | 689 | 33,58 |
| Casco com SDV, variante | 1.030 | 29,43 | 36,10 / 42,60 / 49,74 | 699 | 26,74 |

A variante compilou em Java 21 e passou 425 testes, incluindo a regressão de leitura de fluido por coluna e de travessia de chunks, e as três verificações gráficas. No casco com SDV, a redução no p95 dos quadros coincidiu com a redução no p95 dos ticks do servidor integrado. Na enseada, a média subiu e o p95 e o p99 pioraram. As duas cenas continuaram acima de 16,67 e 33,33 ms no p95. [Medições por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns-capture-stats.txt) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns-junit/index.html) · [Testes gráficos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns-graphics.log) · [Enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-chunks-da-malha.png) · [Casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-chunks-da-malha.png)

Na auditoria em jogo, as decisões de água e de terreno seco coincidiram em 136.044 colunas. A variante pediu 28.152 consultas de chunk, redução de 79,3%. Nos blocos alternados de 5 s dentro de cada cliente, o p95 de quadro subiu de 51,63 para 53,21 ms com SDV e de 21,32 para 21,69 ms na enseada. O p99 também subiu nos dois cenários. O p95 da amostragem da malha passou de 11,26 para 11,47 ms no casco e de 8,16 para 8,26 ms na enseada. Cada bloco excluiu os primeiros 700 ms e os 50 ms finais. A variante saiu da branch após esse resultado. [Teste alternado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/columns-crossover-report.txt) · [Auditoria no casco](F:/SableSeas-OPT2-c0521d8/phase-columns-crossover-flood/gradle.log) · [Auditoria na enseada](F:/SableSeas-OPT2-c0521d8/phase-columns-crossover-coast/gradle.log) · [Patch](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/water-columns.patch)

### Marcação da água no Iris

Os dois clientes com Iris e SDV ativos entregaram os mesmos seis argumentos à interface de marcação de bloco do Iris, incluindo coordenadas fora da faixa de cache de inteiros da JVM. Ambos chamaram o fim da marcação exatamente uma vez após o início. As duas capturas salvaram o mundo e conferiram os hashes de insumos. Na base houve 787 quadros a 22,49 FPS médios e p95/p99 de 55,88/68,09 ms. Na variante houve 699 quadros a 19,97 FPS e p95/p99 de 79,88/93,03 ms. O p95 do tick integrado variou de 34,94 para 47,98 ms. Na variante, as janelas de 5 s registraram p95 entre 47,50 e 93,03 ms. A variação do servidor e da atividade da máquina dificulta atribuir essa diferença ao despacho do Iris. [Medições](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-handle-capture-stats.txt) · [Carga da máquina](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-handle-host-load.txt) · [Print da base](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-marcacao-iris-referencia.png) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-marcacao-iris.png)

O teste alternado de 65 s teve 1.642 quadros e 1.299 ticks do servidor integrado. As estatísticas abaixo incluem os quadros entre 700 ms e 4.950 ms de cada bloco de 5 s. O contador da JVM registrou a alocação da thread de renderização entre quadros. No grupo reflexivo, foram 756 quadros, p95/p99 de 51,25/59,46 ms e alocação média de 4.314,66 KiB/quadro. No grupo de argumentos primitivos, foram 641 quadros, p95/p99 de 53,44/62,20 ms e alocação média de 4.113,38 KiB/quadro, redução de 4,7%. O grupo com alocação menor teve p95 e p99 mais altos. A variante do Iris ficou arquivada no F. [Dados por bloco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-crossover-report.csv) · [Hashes e salvamento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-crossover-capture-checks.txt) · [Print do teste alternado](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-iris-alternado.png) · [Código da variante](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/iris-handle-snapshot/src/main/java/com/toin/piratesableseas/client/IrisCompat.java)

As três hipóteses desta rodada ficaram no F. Com o código mantido, a enseada registrou 62,60 FPS médios e p95 de 23,26 ms na captura simples. O casco com SDV registrou de 22,49 a 27,17 FPS médios e p95 de 54,13 a 55,88 ms nas duas referências simples. As capturas anteriores do mesmo código foram mais rápidas, e a atividade da máquina variou durante a rodada. As metas de 16,67 e 33,33 ms em p95 e a validação prolongada em movimento permanecem abertas.

Na revisão final, a versão mantida compilou em Java 21 e passou nos 424 testes de 75 suítes e nas três verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. [JUnit final](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-final-junit/index.html) · [Verificações gráficas finais](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-final-graphics.log)

### Reprodução dos testes alternados

Execute os pares de comandos no PowerShell 7 a partir da raiz do projeto. Escolha um nome de captura inédito e repita o mesmo nome no relatório. Cada script copia o cenário e grava o print, os CSVs e os logs no F.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
& "$qa/run.ps1" -Run repetir-colunas-coast -Scene coast -Mode sodium -TimingOnly -ColumnsCrossover -FlipCrossover
& "$qa/compare-columns.ps1" repetir-colunas-coast
& "$qa/run.ps1" -Run repetir-iris-flood -Scene ship-flood -Mode sdv -TimingOnly -IrisCrossover
& "$qa/compare-iris.ps1" repetir-iris-flood
```

## Alturas de contato e amostragem paralela — 05/12/2026

A base foi a revisão `2fcfb7e`, com código Java igual ao de `2412f68`. Os ensaios alternaram cada variante em blocos de 5 s durante 65 s no mesmo processo, após 35 s de aquecimento. Foram usados o preset HIGH, 854 × 480, oito chunks de renderização e simulação e heap máximo de 2.560 MiB. A amostra de cada bloco descartou os primeiros 700 ms e os 50 ms finais. Cada cena usou uma cópia do mundo. O casco começou com 43,0 blocos³ distribuídos em 86 células.

O protótipo de contato reutilizou a altura incidente em pontos cuja posição inteira identificava a malha de quartos de bloco no quadro atual. A auditoria comparou 408.822 leituras com a interpolação original e acertou o cache em 237.698 delas. No casco com SDV, o p95 do trecho de contato e escoamento passou de 2,76 para 2,87 ms. O p95 de quadro foi de 49,98 para 50,38 ms, e o p99 de 60,29 para 58,41 ms. O protótipo ficou no F. [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-contact-lattice-flood/gradle.log) · [Medições](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-lattice-report.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-alturas-de-contato.png)

Na primeira captura de espuma, uma thread auxiliar calculou parte das amostras cheias do tick corrente enquanto a de renderização calculou as demais. O cálculo recebeu os parâmetros do espectro, e a dispersão das amostras no terreno e a aplicação da espuma continuaram na thread de renderização. O ensaio comparou 159.744 valores de espuma do casco com a função escalar. No p95, a etapa de espuma passou de 4,25 para 2,54 ms e o quadro inteiro de 47,74 para 45,57 ms. O p99 de quadro passou de 54,89 para 58,06 ms. [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-split-foam-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-espuma-em-duas-threads.png)

Na enseada sem shaders, o mesmo ensaio comparou 202.380 amostras de espuma. O p95 da espuma passou de 3,01 para 1,88 ms, o p95 de quadro de 20,36 para 19,40 ms e o p99 de 23,51 para 22,43 ms. Nos sete quadros mais lentos do casco com o processamento paralelo, a espuma levou de 2,09 a 2,84 ms. [Medições da espuma](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/split-foam-report.csv) · [Quadros lentos no casco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/split-foam-flood-tail.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-espuma-em-duas-threads.png)

O ensaio da malha próxima reuniu na thread de renderização as colunas molhadas, o amortecimento e a espuma costeira. As duas threads calcularam altura ambiente e espuma de crista para posições distintas e sincronizaram os resultados antes da emissão da malha. A auditoria conferiu bit a bit 287.699 pares de altura e espuma de crista da enseada e 103.243 do casco. Na enseada, o p95 da amostragem próxima passou de 4,72 para 3,62 ms, o p95 de quadro de 20,29 para 19,22 ms e o p99 de 23,44 para 21,83 ms. Com SDV, o p95 da etapa passou de 6,64 para 5,08 ms, e o p95/p99 de quadro passaram de 50,40/56,75 para 55,10/64,39 ms. [Resultados da malha](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/split-near-report.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-malha-em-duas-threads.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-malha-em-duas-threads.png)

### Versão combinada sem a sonda por etapas

A versão combinada usou uma única thread auxiliar para os dois estágios e recompôs os resultados antes de desenhar. A compilação Java 21, os 426 testes em 75 suítes e as três verificações gráficas passaram. Os quatro clientes concluíram as capturas de 35 s e salvaram os mundos. Os hashes de insumos coincidiram em cada par. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-production-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-production-graphics.log) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-production-hashes.txt)

| Cena e versão | Quadros | FPS médios | Mediana / p95 / p99 do quadro (ms) | Quadros acima do orçamento | p95 do tick integrado (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem shaders, base | 2.362 | 67,49 | 12,61 / 22,57 / 26,93 | 724 | 13,74 |
| Enseada sem shaders, combinada | 2.151 | 61,46 | 14,92 / 23,25 / 26,77 | 776 | 19,66 |
| Casco com SDV, base | 973 | 27,80 | 37,30 / 46,43 / 54,96 | 701 | 28,90 |
| Casco com SDV, combinada | 1.120 | 32,00 | 33,14 / 40,49 / 47,70 | 530 | 27,49 |

No casco, o p95 ficou 5,94 ms abaixo da base, ainda acima do limite de 33,33 ms. Na enseada, o p95 piorou 0,68 ms e o p95 do servidor integrado subiu 5,92 ms no mesmo par. A comparação entre clientes inclui essa variação de carga. [Dados por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-production-report.txt) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-ondas-em-duas-threads.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-ondas-em-duas-threads.png)

### Comparação das duas mudanças no mesmo cliente

Cada cena usou 80 s, com quatro blocos de 5 s para cada modo de execução. A ordem distribuiu os quatro modos entre o começo, meio e fim da amostra. Cada bloco descartou 700 ms iniciais e 50 ms finais. Todos os modos usaram a mesma passagem de renderização e a mesma thread auxiliar, que recebeu trabalho quando um estágio paralelo estava ativo. Com SDV, o p95 do quadro foi de 41,07 ms no modo serial, 37,70 ms com espuma paralela, 39,50 ms com malha paralela e 36,95 ms com as duas. A combinação baixou o p99 de 48,98 para 46,17 ms e a proporção de quadros acima de 33,33 ms de 303/521 para 109/581. [Blocos e percentis com SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-four-flood-report.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-quatro-modos-de-onda.png)

Na enseada, o p95 de quadro foi de 19,65 ms no modo serial, 17,77 ms com espuma paralela, 18,91 ms com malha paralela e 16,90 ms na combinação. A média foi de 73,91 para 84,89 FPS. O p99 passou de 21,71 para 20,43 ms e a proporção acima de 16,67 ms caiu de 344/1.254 para 94/1.442. O resultado ficou a 0,23 ms do orçamento no p95. No modo combinado com SDV, 107 dos 109 quadros acima do orçamento incluíram um tick de cliente. Considerando toda a amostra desse modo, o p95 foi de 39,03 ms nos quadros com tick e de 27,41 ms nos quadros sem tick. [Dados da enseada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-four-coast-report.csv) · [Monitor de outros clientes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-four-overlap.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-quatro-modos-de-onda.png)

O par da enseada sem a sonda foi repetido na ordem inversa. A base mediu 2.506 quadros a 71,60 FPS médios e p95/p99 de 21,18/24,75 ms. A versão combinada mediu 2.975 quadros a 85,00 FPS e p95/p99 de 16,75/18,28 ms. O p95 do servidor integrado passou de 13,17 para 13,26 ms. As duas cópias salvaram e os hashes de insumos coincidiram. O limite de 16,67 ms ficou a 0,08 ms nessa execução. O ganho na repetição da enseada e nos dois ensaios do casco sustentou a adoção da versão combinada em `codex/m8-flooding`. Os dois limites sustentados e as rotas em movimento seguem em aberto. [Repetição da enseada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-coast-repeat-report.txt) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-coast-repeat-hashes.txt) · [Print da repetição](F:/SableSeas-OPT2-c0521d8/prints/enseada-ondas-em-duas-threads-repeticao.png)

Para repetir o ensaio de quatro modos, execute no PowerShell 7 a partir da raiz do projeto. Escolha identificadores inéditos e use os mesmos identificadores no relatório. Para capturas do código ativo sem sondas, use `-Production` no lugar de `-WaveFactorial` e confira os percentis com `production-gates.ps1`.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
& "$qa/run.ps1" -Run repetir-ondas-flood -Scene ship-flood -Mode sdv -TimingOnly -WaveFactorial
& "$qa/run.ps1" -Run repetir-ondas-coast -Scene coast -Mode sodium -TimingOnly -WaveFactorial -FlipCrossover
& "$qa/compare-wave-four.ps1" -Run repetir-ondas-flood,repetir-ondas-coast | Format-Table
```

## Câmera em movimento e quadros que incluem um tick — 05/12/2026

A revisão `5faa199` rodou por 65 s em cada cena após 35 s de aquecimento. O cliente em modo espectador manteve a direção e a altura da câmera do cenário. As teclas de movimento lateral alternaram a direção ao atingir 16 blocos de cada lado da posição inicial. As duas capturas registraram 14 inversões e offsets de −17,28 a +17,28 blocos com a desaceleração do movimento. Mantiveram HIGH, 854 × 480, oito chunks e 2.560 MiB de heap. O casco começou com 43,0 blocos³ em 86 células. Os dois clientes salvaram as cópias. O monitor não observou outro Minecraft durante as amostras. A rota desloca a câmera. Navegação controlada do casco e testes de âncora continuam pendentes. [Trajeto na enseada](F:/SableSeas-OPT2-c0521d8/phase-moving-current-coast/camera-route.csv) · [Trajeto no casco](F:/SableSeas-OPT2-c0521d8/phase-moving-current-flood/camera-route.csv) · [Monitor](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-frames-overlap.csv)

| Cena em movimento | Quadros | FPS médios | Mediana / p95 / p99 de quadro (ms) | Acima do orçamento | p95 do tick integrado (ms) |
| --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem shaders | 5.091 | 78,32 | 11,35 / 19,65 / 22,03 | 979 | 11,48 |
| Casco alagado com SDV | 2.080 | 32,00 | 33,19 / 40,35 / 47,14 | 1.003 | 26,90 |

Na enseada, o p95 foi de 13,11 ms nos quadros sem tick de cliente e de 21,45 ms nos quadros com tick. No casco, foi de 28,24 e 41,87 ms. Incluíram um tick 974 dos 979 quadros acima do limite na enseada e 997 dos 1.003 no casco. Nenhuma janela de 5 s atingiu o limite de p95. [Dados por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-frames-report.txt) · [Separação por tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-frames-by-client-tick.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sem-shaders-camera-em-movimento.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-camera-em-movimento.png)

Uma simulação sobre esses mesmos quadros preservou cada quadro sem tick e retirou o mesmo tempo de cada quadro com tick. O p95 atingiria o orçamento com uma redução de 2,99 ms na enseada e 7,16 ms no casco. O cálculo dimensiona a diferença observada. A latência do render e do servidor também pode variar quando o trabalho do cliente muda. [Cálculo sobre os tempos brutos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-tick-budget.txt)

### Perfil da atividade durante os ticks

O JFR amostrou pilhas Java a cada 5 ms e alinhou os eventos aos intervalos reais de tick. Na enseada, a operação final da amostra foi a leitura de estado em `PalettedContainer.get` em 58 de 592 pilhas, `getNoiseBiome` em 44 e a inversão Gerstner em 41. Parte do acesso ao bioma veio de `ClientLevel.doAnimateTick`. A inversão apareceu tanto em consultas de fluido de `Level` quanto em consultas de altura de entidades. No casco, 114 de 1.170 pilhas tiveram o avanço do Wakes no topo, 90 a propagação, 120 a leitura de estado e 80 a inversão Gerstner. Entre 108 amostras de ticks nos 5% de quadros mais lentos do casco, a propagação apareceu no topo 19 vezes e o avanço nove vezes. Esses números são frequências de amostragem de código Java. Os valores de p95 instrumentados foram 20,36 ms na enseada e 74,56 ms no casco, com p95 integrado de 19,39 e 70,26 ms. A captura diagnóstica do casco teve um aviso de atraso do servidor já no começo da amostra, e os cenários de referência usam as capturas sem JFR. [Pilhas na enseada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-jfr-coast-paths.txt) · [Pilhas no casco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-jfr-flood-paths.txt) · [Tempos diagnósticos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-jfr-timing-diagnostic.txt) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-perfil-em-movimento.png)

### Atualização das esteiras antes da propagação

O protótipo separou o avanço dos buffers de nós de esteira dentro de cada camada do Wakes 1.4.1. A seleção de nós ativos continuou serial. As duas partes concluíram antes de o Wakes ler os nós vizinhos e propagar a onda. O primeiro teste alternado com SDV conferiu 262.144 células e registrou 996 lotes com 249.228 atualizações de nós. O p95 do tempo do Wakes durante o tick passou de 2,24 para 1,42 ms nos quadros com tick, e o p95 do quadro inteiro de 48,66 para 39,68 ms. [Primeira execução](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-advance-first-report.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-wake-advance-flood/gradle.log)

A repetição na ordem inversa confirmou as 262.144 células da nova auditoria. O p95 do Wakes nos quadros com tick passou de 2,30 para 1,78 ms. O p95 de quadro variou de 50,00 para 50,91 ms e o p99 caiu de 66,89 para 53,85 ms. O p95 de quadro com a variante ficou em 51,14 ms usando os primeiros seis blocos por modo e 45,23 ms usando os últimos seis. As duas capturas salvaram o cenário com SDV. [Comparação das duas execuções](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-advance-crossover.csv) · [Verificação por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-crossover-balanced-windows.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-avanco-de-esteiras.png)

Com a câmera em movimento, 990 lotes processaram 247.366 atualizações de nós e a auditoria voltou a verificar 262.144 células. Os dois modos alternados mediram p95/p99 de quadro de 52,25/63,41 ms no modo serial e 48,80/54,79 ms no paralelo. O p95 do Wakes nos quadros com tick passou de 2,00 para 1,76 ms, e o p95 do tick de cliente de 15,41 para 13,69 ms. A vantagem do p95 de quadro apareceu tanto nos primeiros quanto nos últimos seis blocos por modo. O cliente completou 14 inversões e salvou o casco com SDV. [Comparação em movimento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-advance-moving-crossover.csv) · [Verificação por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-advance-moving-balanced.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-avanco-de-esteiras-em-movimento.png)

Em execuções separadas de 65 s, a variante para Wakes 1.4.1 rodou sempre ativa, sem alternância nem cronômetro no método do Wakes. A exportação de classes confirmou os dois redirecionamentos. Na enseada, o p95/p99 do quadro passou de 22,11/26,39 para 24,88/28,25 ms, e o p95 do servidor integrado de 13,75 para 15,93 ms. As execuções também tiveram carga de fora do jogo registrada no monitor do computador. [Classe do controlador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-wake-handler-transformed.txt) · [Classe do nó](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-wake-node-transformed.txt) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/enseada-esteiras-sem-sonda-base.png) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/enseada-esteiras-sem-sonda-new.png)

No casco com SDV, o p95/p99 do quadro passou de 45,23/51,13 para 42,87/49,06 ms. O p95 integrado passou de 30,11 para 28,03 ms. As quatro execuções salvaram as cópias, completaram 14 inversões e usaram os mesmos insumos em cada par. O monitor registrou a carga das outras aplicações e não detectou outro Minecraft durante as quatro janelas. A melhora com SDV veio acompanhada de piora na enseada. A variante independente ficou arquivada no F, junto com o protótipo usado no ensaio alternado. [Tempos por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-wake-frame-times.csv) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-wake-hashes.csv) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-wake-host-cpu.txt) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-esteiras-sem-sonda-base.png) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-esteiras-sem-sonda-new.png)

### Transporte da espuma junto à câmera

A variante reaproveitou a grade de transporte e calculou uma vez por eixo os índices e os pesos de interpolação de cada deslocamento. A auditoria na enseada em movimento conferiu bit a bit 507.904 células de 101 advecções e 23 deslocamentos da grade. Em blocos alternados de 5 s, o p95 do transporte passou de 0,085 para 0,065 ms e o p95 do tick de cliente de 7,56 para 7,47 ms. O p95 de quadro passou de 21,05 para 19,68 ms nesse ensaio. A redução de 0,020 ms medida diretamente no transporte é pequena para explicar toda essa diferença no quadro. A variante ficou arquivada no F. [Tempos por bloco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/foam-transport-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-foam-transport-moving-coast/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-transporte-de-espuma.png)

### Cache do cálculo inverso usado em consultas de fluido

O protótipo guardou até 1.024 alturas brutas por coluna na thread principal do cliente. Cada consulta continuou aplicando a atenuação local. A invalidação levou em conta o tick, o espectro, a configuração, o nível médio e o clima. Na auditoria de cinco segundos durante o aquecimento, o valor bruto coincidiu bit a bit com a implementação original em 109.963 consultas na enseada, com 70.723 acertos de cache. Na janela cronometrada, habilitar o cache elevou o p95 do tick de 8,06 para 8,34 ms, e o p95 de quadro de 20,80 para 22,30 ms. A auditoria de paridade ocorreu antes dos blocos cronometrados. [Comparação na enseada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/fluid-columns-coast-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-fluid-columns-moving-coast/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-cache-altura-por-coluna.png)

No casco com SDV, a auditoria conferiu mais 92.714 consultas e encontrou 52.988 acertos de cache. O p95 do tick passou de 14,90 para 14,43 ms, e o p95 de quadro de 51,64 para 50,15 ms. As duas cenas completaram 14 inversões e salvaram. O ganho no casco veio acompanhado de piora na enseada, e a variante permaneceu no F. [Comparação das duas cenas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/fluid-columns-moving-crossover.csv) · [Auditoria no casco](F:/SableSeas-OPT2-c0521d8/phase-fluid-columns-moving-flood/gradle.log) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-alagado-sdv-cache-altura-por-coluna.png)

### Reprodução das capturas com a câmera em movimento

Na revisão `5faa199`, a compilação com Java 21 e uma execução nova do JUnit passaram, com 426 testes em 75 suítes. Passaram também `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`, executados depois do JUnit. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-stock-compile.log) · [Relatório de testes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-stock-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-stock-graphics.log)

Execute a partir da raiz do mod. Use nomes novos para manter as capturas anteriores e os mundos copiados. Os CSVs, o print de fim de amostra e o mundo salvo ficam no diretório de cada execução no F.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
& "$qa/run.ps1" -Run repetir-movimento-coast -Scene coast -Mode sodium -Production -Motion -TimingOnly
& "$qa/run.ps1" -Run repetir-movimento-flood -Scene ship-flood -Mode sdv -Production -Motion -TimingOnly
& "$qa/production-gates.ps1" -Run repetir-movimento-coast,repetir-movimento-flood -Seconds 65 | Format-List
& "$qa/moving-tick-budget.ps1" -Run repetir-movimento-coast,repetir-movimento-flood | Format-List
```

## Biomas, propagação das esteiras e espuma costeira — 05/12/2026

### Coordenadas do bioma no cliente

O protótipo reaproveitou o deslocamento do ruído por célula de quatro blocos e a escolha da célula por bloco. Cada consulta continuou lendo o bioma do mundo. A auditoria em movimento devolveu o mesmo `Holder<Biome>` do caminho original em 200.038 consultas na enseada e 282.384 no casco. Na enseada, habilitar o cache elevou o p95 de quadro de 15,87 para 17,15 ms e o p95 do tick de 6,26 para 6,61 ms. No casco com SDV, o p95 de quadro passou de 39,04 para 45,48 ms e o do tick de 13,28 para 14,30 ms. As duas capturas salvaram suas cópias. O protótipo ficou no F após a perda nas duas cenas. [Resultados alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/biome-zoom-crossover.csv) · [Auditoria da enseada](F:/SableSeas-OPT2-c0521d8/phase-biome-zoom-moving-coast/gradle.log) · [Auditoria do casco](F:/SableSeas-OPT2-c0521d8/phase-biome-zoom-moving-flood/gradle.log) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-coordenadas-de-bioma.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-coordenadas-de-bioma.png)

### Propagação das esteiras

A variante manteve no cliente a leitura das bordas na ordem original da árvore do Wakes 1.4.1. Depois calculou em duas threads apenas as células internas de buffers independentes. O preenchimento de novas esteiras continuou serial. A auditoria do casco comparou os buffers com a simulação original em 165.888 células. A janela de 65 s registrou 423 lotes e 125.245 atualizações de nós com a variante. O p95 da rotina nos quadros com tick passou de 2,11 para 2,03 ms. No quadro inteiro com SDV, o p95 passou de 49,21 para 49,98 ms e o p99 de 55,02 para 62,09 ms. [Comparação em movimento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-solve-flood-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-wake-solve-moving-flood/gradle.log) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-propagacao-de-esteiras.png)

Na enseada, a auditoria conferiu 262.144 células. Nenhum lote atingiu o limiar de execução paralela. O p95 da rotina nos quadros com tick passou de 0,200 para 0,169 ms e o p95 de quadro de 21,28 para 18,91 ms. A redução de tempo medida na rotina foi pequena em relação à diferença de quadro. As duas cenas salvaram suas cópias. A piora de p95 e p99 com SDV levou a arquivar o protótipo no F. [Resultados das duas cenas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-solve-crossover.csv) · [Auditoria da enseada](F:/SableSeas-OPT2-c0521d8/phase-wake-solve-moving-coast/gradle.log) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-propagacao-de-esteiras.png)

### Patches da espuma costeira

O protótipo reaproveitou o raio, a origem, o movimento lateral e o tempo de vida de cada patch entre vértices do mesmo quadro. O deslocamento na direção da costa continuou sendo calculado por vértice. Uma margem antes do cálculo de distância permitiu descartar patches fora do alcance. O teste isolado conferiu 262.144 resultados `float` bit a bit em 64 quadros, com mudanças de posição, tempo e velocidade e pontos próximos das coordenadas-limite do mundo. [Teste isolado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/shore-patch-synthetic.log)

Em jogo, a auditoria conferiu bit a bit 613.423 amostras na enseada e 159.774 perto do casco. A primeira compilação do protótipo encontrou uma inicialização da grade fora do método de renderização. A compilação corrigida completou as duas capturas e salvou as cópias. Na enseada, o p95 da rotina por quadro passou de 0,558 para 0,286 ms e o do quadro inteiro de 21,58 para 19,06 ms. Com SDV, o p95 da rotina caiu de 0,434 para 0,240 ms, enquanto o de quadro subiu de 46,05 para 48,88 ms e o p99 de 51,91 para 60,50 ms. O teste alternado manteve o mesmo relógio de renderização e o mesmo amortecimento nos dois modos. A variante ficou arquivada no F. [Resultados alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/shore-patch-crossover.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/espuma-costeira-patches-coast.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/espuma-costeira-patches-flood.png)

### Referência de dois minutos com câmera em movimento

O código de `5faa199` completou 120 s em cada cena, após 35 s de aquecimento, com a rota lateral e as mesmas configurações das capturas de 65 s. Foram 25 inversões em cada rota. Nenhuma das 24 janelas de cinco segundos de cada cena atingiu o p95 alvo. A carga de outros aplicativos foi registrada, e a monitoração não observou outro Minecraft durante a amostra. [Tempos por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-stock-frame-times.csv) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-stock-host-cpu.txt) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/estabilidade-dois-minutos-coast.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/estabilidade-dois-minutos-flood.png)

| Cena | Quadros | FPS médios | Quadro p95 / p99 (ms) | Tick integrado p95 (ms) |
| --- | ---: | ---: | ---: | ---: |
| Enseada sem shaders | 9.015 | 75,12 | 20,51 / 23,60 | 13,07 |
| Casco alagado com SDV | 3.385 | 28,21 | 45,38 / 53,84 | 29,97 |

A repetição em 06/12 usou o mesmo código, as mesmas cópias iniciais e a mesma rota. A carga dos outros aplicativos foi menor durante a janela. A enseada registrou 10.270 quadros a 85,58 FPS médios, p95/p99 de 17,59/20,15 ms e sete janelas de cinco segundos no limite. O casco registrou 3.855 quadros a 32,12 FPS médios, p95/p99 de 41,45/49,12 ms e nenhuma janela no limite. O p95 do servidor integrado foi de 11,56 e 29,32 ms. Cada cena completou 25 inversões. Os dois orçamentos de quadro continuam em aberto. [Tempos por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-quiet-frame-times.csv) · [Hashes dos insumos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-reference-inputs.csv) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-quiet-host-cpu.txt) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/estabilidade-dois-minutos-repeticao-coast.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/estabilidade-dois-minutos-repeticao-flood.png)

Na repetição, 984 dos 1.006 quadros fora do orçamento na enseada e 1.540 dos 1.560 no casco incluíram um tick de cliente. Mantendo os quadros sem tick como medidos, uma redução uniforme de 0,95 ms nos quadros com tick bastaria na enseada. No casco, seriam necessários 8,53 ms. A conta aplica uma redução hipotética aos tempos já medidos. [Cálculo sobre os quadros da repetição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/stability-quiet-tick-budget.txt)

## Emissão dos vértices e máscaras de espuma de SDV — 06/12/2026

### Reúso do ajuste de cor na malha próxima

A variante reutiliza a cor ajustada ao ângulo da câmera quando várias faces superiores leem o mesmo vértice. O cache começa depois das emendas entre os LODs. Altura, alpha, iluminação, recorte e ordem de emissão seguem o caminho original. Nos ensaios de 65 s, a auditoria conferiu bit a bit 1.713.438 reúsos na enseada e 705.609 no casco. Na enseada, o p95 da emissão da malha próxima caiu de 0,649 para 0,538 ms e o de quadro de 19,39 para 18,11 ms. Com SDV, o p95 da emissão passou de 2,054 para 2,184 ms e o p95 de quadro de 40,65 para 42,48 ms. [Resultados por bloco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-tint-crossover.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/cor-malha-proxima-coast.png) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/cor-malha-proxima-flood.png)

A repetição da enseada inverteu a ordem e conferiu 1.685.132 reúsos. O p95 da emissão ficou em 0,560 ms na referência e 0,561 ms com a variante. O p95/p99 de quadro subiu de 18,21/20,65 para 19,83/22,82 ms. As três capturas completaram as rotas e salvaram. O protótipo ficou arquivado no F. [Três execuções](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-tint-final-crossover.csv) · [Print da repetição](F:/SableSeas-OPT2-c0521d8/prints/cor-malha-proxima-repeticao-coast.png)

### Máscaras vazias no adaptador SDV

O protótipo deixa de calcular a posição relativa e de interpolar as máscaras de espuma ambiente, espuma de tempestade e whitecaps quando a camada correspondente é zero no quad inteiro. A auditoria do primeiro ensaio conferiu 4.424.892 valores bit a bit. O p95 da emissão dos três LODs passou de 3,72 para 3,89 ms e o p95/p99 de quadro de 41,87/48,49 para 44,59/58,42 ms. [Primeiro ensaio](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/sdv-mask-first-crossover.csv) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-mascaras-vazias.png)

A repetição na ordem inversa conferiu 4.615.716 valores bit a bit. O p95 da emissão passou de 3,46 para 3,01 ms e o p95/p99 de quadro de 45,05/51,71 para 39,42/45,59 ms. A comparação de janelas com o mesmo número de blocos por modo manteve os resultados opostos entre as duas execuções. A variante ficou arquivada no F. [As duas execuções](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/sdv-mask-crossover.csv) · [Janelas com blocos equilibrados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/sdv-mask-balanced.csv) · [Print da repetição](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-mascaras-vazias-repeticao.png)

### Gravação dos vértices de água em lote

O caminho em teste usou a gravação de vértice completo do `BufferBuilder` para faces superiores de água sem shaders. Os consumidores responsáveis por recorte mantiveram a emissão por atributo. Uma auditoria no cliente comparou os atributos de 1.024 vértices em Sodium e outros 1.024 no renderizador vanilla. Cada comparação incluiu posição transformada, RGBA, UV, luz e normal e ignorou o byte de preenchimento do formato. Na enseada com Sodium, o p95 da emissão passou de 0,916 para 0,835 ms e o p95 de quadro de 18,09 para 19,26 ms. Em vanilla, o p95 da emissão passou de 1,008 para 0,816 ms e o p95 de quadro de 21,32 para 19,57 ms. As duas capturas salvaram sem erro de buffer. A variante ficou arquivada no F. [Resultados por bloco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/bulk-ocean-crossover.csv) · [Janelas com blocos equilibrados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/bulk-ocean-balanced.csv) · [Print com Sodium](F:/SableSeas-OPT2-c0521d8/prints/enseada-vertices-em-lote-sodium.png) · [Print em vanilla](F:/SableSeas-OPT2-c0521d8/prints/enseada-vertices-em-lote-vanilla.png)

Após os ensaios, a compilação Java 21, 426 testes em 75 suítes e as verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` passaram nas fontes de produção equivalentes a `5faa199`. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/render-round-stock-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/render-round-stock-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/render-round-stock-graphics.log)

## Sobreposição das amostras, partículas ambientais e whitecaps — 06/12/2026

### Amostragem da malha próxima durante o preparo dos anéis externos

O protótipo antecipou a coleta de água, amortecimento e espuma costeira da malha próxima na thread do cliente. A thread auxiliar começou sua metade das amostras puras enquanto o cliente preparava os anéis médio e distante. Depois, o cliente calculou a metade local e aguardou a auxiliar antes de acessar as matrizes. A validação do espectro foi mantida. A primeira execução selecionou o protótipo de vértices em lote devido à configuração do executor e foi descartada. [Log da seleção incorreta](F:/SableSeas-OPT2-c0521d8/phase-near-overlap-moving-flood/gradle.log)

No casco com SDV, o teste correto conferiu 191.506 pares de altura e espuma de crista bit a bit, além de verificar água e amortecimento. A sobreposição ocorreu em 1.161 quadros. O p95 da preparação subiu de 5,71 para 6,05 ms e o p95 de quadro de 42,67 para 43,33 ms. A rota completou 14 inversões e o mundo copiado foi salvo. [Comparação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-overlap-flood-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-near-overlap-retry-moving-flood/gradle.log) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-sobreposicao-dos-aneis.png)

Na enseada, a auditoria conferiu 499.846 pares e houve sobreposição em 2.592 quadros. O p95 da preparação passou de 5,12 para 4,58 ms e o p95 de quadro de 18,76 para 17,22 ms. No modo sobreposto, o p95 da espera pela thread auxiliar foi de 0,002 ms na enseada e 0,003 ms no casco. Janelas com o mesmo número de blocos por modo preservaram o sentido dos resultados dos dois cenários. [Resultados completos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-overlap-crossover.csv) · [Janelas equilibradas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-overlap-balanced.csv) · [Tempo de espera](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-overlap-wait.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-sobreposicao-dos-aneis.png)

A repetição na enseada inverteu a ordem das variantes. Conferiu mais 551.579 pares e registrou sobreposição em 3.021 quadros. O p95 da preparação passou de 4,77 para 4,99 ms e o de quadro de 17,62 para 19,10 ms. A variante ficou arquivada. [Repetição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/near-overlap-reverse-crossover.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-sobreposicao-repeticao.png)

### Consulta de partículas ambientais pela paleta de biomas

O protótipo pulou a consulta individual de bioma no fim de `ClientLevel.doAnimateTick` quando as oito células candidatas estavam na mesma seção carregada e a paleta inteira descartava partículas ambientais. Manteve a consulta original junto às bordas de seção, com paleta inconclusiva ou quando havia partículas possíveis. A verificação de colisão, os efeitos de blocos e de fluidos e a sequência de chamadas ao gerador aleatório seguiram o fluxo original. No casco, 57.448 consultas auditadas confirmaram ausência de partículas ambientais. O p95 do tick passou de 10,72 para 11,43 ms e o de quadro de 37,30 para 38,11 ms. [Comparação no casco](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ambient-palette-flood-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-ambient-palette-moving-flood/gradle.log) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-paleta-sem-particulas.png)

Na enseada, 51.228 consultas auditadas confirmaram ausência de partículas. O p95 do tick caiu de 6,28 para 6,05 ms. O p95 de quadro caiu de 17,71 para 16,44 ms nos blocos com a variante. Esse resultado cobre os blocos medidos de uma execução alternada e ficou abaixo do limite de 16,67 ms. A comparação com janelas equilibradas também mediu 16,44 ms. [Comparação das duas cenas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ambient-palette-crossover.csv) · [Janelas equilibradas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ambient-palette-balanced.csv) · [Auditoria da enseada](F:/SableSeas-OPT2-c0521d8/phase-ambient-palette-moving-coast/gradle.log) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-paleta-sem-particulas.png)

A repetição na ordem inversa conferiu 50.821 consultas. O p95 do tick novamente caiu, de 6,96 para 6,78 ms. O p95 do quadro subiu de 17,68 para 18,56 ms e o p99 caiu de 21,50 para 20,52 ms. As duas passagens na enseada salvaram suas cópias. [Repetição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ambient-palette-reverse-crossover.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-paleta-repeticao.png)

### Descrição compartilhada das células de whitecaps

O protótipo criou uma grade temporária de células compatível com a área dos três anéis e guardou, a cada quadro, o centro, os satélites e a intensidade de cada grupo consultado. O teste isolado incluiu fases positivas e negativas, posições próximas dos limites do mundo e variações de densidade, quantidade, concentração e separação. Os 524.288 resultados coincidiram bit a bit, com 4.853 valores positivos. [Teste isolado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-cells-synthetic.log)

Com SDV, a primeira captura conferiu 432.126 amostras em jogo. O p95 da amostragem caiu de 0,568 para 0,251 ms e o p95 do quadro subiu de 38,07 para 40,21 ms. A consulta ao bioma para restringir as whitecaps ao oceano seguiu o caminho original. [Primeiro ensaio](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-cells-flood-crossover.csv) · [Auditoria](F:/SableSeas-OPT2-c0521d8/phase-whitecap-cells-moving-flood/gradle.log) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-celulas-de-whitecaps.png)

Na enseada foram conferidas 959.051 amostras em jogo. O p95 da amostragem passou de 0,498 para 0,208 ms e o p95 do quadro de 17,96 para 16,44 ms. A rota completou as 14 inversões e salvou. [Comparação nas duas cenas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-cells-crossover.csv) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-celulas-de-whitecaps.png)

A repetição com SDV na ordem inversa conferiu mais 428.237 amostras bit a bit. O p95 da amostragem caiu de 0,690 para 0,265 ms. O p95/p99 de quadro passou de 46,91/61,49 para 40,57/46,65 ms. As duas capturas de SDV confirmaram a economia na amostragem. Os tempos de quadro inteiro variaram em direções opostas. [Repetição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-cells-reverse-crossover.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-celulas-de-whitecaps-repeticao.png)

### Comparação em execuções separadas

A referência usou as fontes de produção de `5faa199`. A variante combinou a paleta de partículas sem pack com o compartilhamento das células de whitecaps nos dois modos. Cada captura começou em uma cópia da cena, após 35 s de aquecimento, com preset Alto, 854×480, oito chunks de renderização e simulação e heap de 2.560 MiB. A rota lateral completou 25 inversões em 120 s na enseada e 14 em 65 s no casco. O SDV carregou nas duas execuções do casco, com 43,0 blocos³ em 86 células de alagamento. Todas as execuções salvaram. Os hashes dos insumos iniciais conferiram dentro de cada par. [Configuração e mods](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-coast-production-hashes.csv) · [CSV com tempos e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-coast-production-results.csv)

| Cena | Versão | Quadros | FPS médios | Quadro mediana / p95 / p99 (ms) | Tick integrado p95 (ms) | Janelas de 5 s no orçamento |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Enseada sem pack, 120 s | Referência | 9.754 | 81,28 | 10,98 / 18,72 / 21,33 | 11,70 | 2/24 |
| Enseada sem pack, 120 s | Variante | 11.012 | 91,77 | 9,89 / 16,31 / 18,24 | 10,90 | 19/24 |
| Casco alagado com SDV, 65 s | Referência | 2.471 | 38,02 | 28,19 / 33,05 / 39,10 | 23,07 | 9/13 |
| Casco alagado com SDV, 65 s | Variante | 2.334 | 35,91 | 29,56 / 35,54 / 42,41 | 25,03 | 3/13 |

O monitor não encontrou outro cliente de Minecraft durante as amostras. A carga de fundo variou entre execuções. Na enseada, o tempo de CPU estimado de OpenNOW foi de 48,2 s na referência e 5,3 s com a variante. No casco, o tempo estimado de ChatGPT foi de 1,3 s na referência e 14,9 s com a variante. A diferença de p95 de quadro mistura o efeito do código e a variação entre execuções. A produção usa as duas otimizações somente sem pack. [Carga por execução](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-coast-production-host.txt) · [Outros clientes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-coast-production-overlap.csv) · [Enseada de referência](F:/SableSeas-OPT2-c0521d8/prints/enseada-paleta-whitecaps-referencia.png) · [Enseada com a variante](F:/SableSeas-OPT2-c0521d8/prints/enseada-paleta-whitecaps-dois-minutos.png) · [Casco de referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-paleta-whitecaps-referencia.png) · [Casco com a variante](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-paleta-whitecaps.png)

### Verificações da produção

A compilação Java 21, os 427 testes em 75 suítes e as verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` passaram. O teste novo confere o resultado `float` bit a bit depois de trocar o tempo, a cobertura e a separação das células. Ele usa coordenadas negativas, amostras próximas ao limite do mundo e pontos fora da área preparada que acionam o cálculo original. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-production-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-production-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-production-graphics.log) · [Patch testado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-production.patch)

Com as fontes de produção, o casco alagado com SDV completou 120 s e 25 inversões. Foram 4.132 quadros e 34,43 FPS médios, com mediana de 30,81 ms, p95 de 38,69 ms e p99 de 47,14 ms. Nenhuma das 24 janelas de 5 s cumpriu o limite de 33,33 ms. Dos 945 quadros que excederam o orçamento, 936 incluíram um tick de cliente. Aplicado aos tempos medidos, um corte uniforme de 5,61 ms nos quadros com tick de cliente seria suficiente para alcançar o p95 global. O p95 do tick do servidor integrado foi de 25,92 ms. O Sable registrou uma mensagem de pacote de movimento para sublevel ausente durante a amostra. A captura completou a rota e salvou a cópia. [Dados por quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-motion-frame-times.csv) · [Cálculo sobre os ticks](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-motion-tick-frames.txt) · [Log do casco](F:/SableSeas-OPT2-c0521d8/phase-whitecap-production-flood-sdv/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-producao-dois-minutos.png)

A enseada completou 120 s com as fontes de produção. Foram 10.828 quadros a 90,23 FPS médios, com mediana de 10,03 ms, p95 de 16,73 ms e p99 de 19,57 ms. Quatorze das 24 janelas de 5 s cumpriram o orçamento de 16,67 ms. O p95 do tick integrado foi de 11,71 ms. A versão integrada ficou 0,06 ms acima do orçamento global nessa repetição. [Dados e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-motion-frame-times.csv) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-motion-host.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-sodium-producao-dois-minutos.png)

A enseada sem Sodium nem Iris completou a captura de 65 s e 14 inversões. Foram 5.118 quadros a 78,74 FPS médios, com p95 de 19,35 ms e p99 de 24,46 ms. Todas as 13 janelas de 5 s ficaram acima do limite de 16,67 ms. O cliente salvou a cópia sem reproduzir o erro de buffer `Not building!`. [Log vanilla](F:/SableSeas-OPT2-c0521d8/phase-whitecap-production-coast-vanilla/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-vanilla-producao.png)

A segunda referência da enseada usou uma cópia das fontes de `5faa199` no F, sem trocar a branch. O mundo inicial, as configurações e os mods conferiram os 14 hashes da versão integrada. Em 120 s, registrou 10.290 quadros e 85,75 FPS médios, com p95 de 17,83 ms, p99 de 21,48 ms e 5 de 24 janelas dentro do orçamento. Em relação a essa referência, a versão integrada reduziu o p95 em 1,10 ms e o p99 em 1,91 ms. Spotify e Vivaldi tiveram carga semelhante nas duas amostras. A carga dos demais processos variou. O monitor não encontrou outro Minecraft na janela. [Referência repetida](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-reference-frame-times.csv) · [Carga da referência](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-cove-ref-host.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-referencia-repetida-dois-minutos.png)

### Mar aberto sem casco no enquadramento

O roteiro buscou o bioma `deep_ocean` em uma cópia do mundo do casco e iniciou a câmera em `(-559.5, 70.0, -1770.5)`, com tempo limpo e escala de onda de 5×. O preset Alto, 854×480, oito chunks, heap de 2.560 MiB e 35 s de aquecimento foram mantidos. Com SDV, a rota de 120 s completou 25 inversões e 7.395 quadros a 61,62 FPS médios. A mediana foi de 15,27 ms, o p95 de 22,35 ms e o p99 de 26,33 ms. As 24 janelas de 5 s ficaram dentro do orçamento de 33,33 ms. Dezesseis quadros individuais ficaram acima dele. O p95 do tick integrado foi de 8,89 ms. A cópia salvou e o monitor não encontrou outro Minecraft na janela de medição. [CSV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-reference-frame-times.csv) · [Log SDV](F:/SableSeas-OPT2-c0521d8/phase-whitecap-open-sea-sdv/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/mar-aberto-sdv-producao-dois-minutos.png)

Com Sodium sem pack, a mesma rota completou 25 inversões e 9.711 quadros a 80,92 FPS médios. A mediana foi de 11,29 ms, o p95 de 18,83 ms e o p99 de 22,93 ms. Seis das 24 janelas ficaram dentro do orçamento de 16,67 ms. O p95 do tick integrado foi de 8,92 ms. A configuração de Iris foi a única diferença nos hashes dos insumos. As duas cenas salvaram e o monitor não encontrou outro Minecraft. O Vivaldi acumulou 41,4 s estimados de CPU na amostra com SDV e 157,7 s na amostra sem pack. A carga de fundo impede atribuir a diferença entre as amostras apenas ao pack. A compilação Java 21 após as capturas passou e excluiu a classe de medição da saída de produção. [Log sem pack](F:/SableSeas-OPT2-c0521d8/phase-whitecap-open-sea-sodium/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/mar-aberto-sodium-producao-dois-minutos.png) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-host.txt) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-input-hashes.csv) · [Compilação final](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-open-ocean-root-compile.log)

A repetição sem pack usou o mesmo código de produção e os mesmos 14 hashes de configuração, mundo e mods. Após 35 s de aquecimento, a rota completou 120 s, 25 inversões e 10.976 quadros a 91,47 FPS médios. O p95/p99 caiu para 15,51/18,81 ms e 20 de 24 janelas ficaram dentro do orçamento de 16,67 ms. O p95 do tick integrado foi de 7,04 ms. O tempo estimado de CPU de Vivaldi foi de 39,3 s, perto dos 41,4 s observados na execução com SDV. As duas execuções sem pack mostram o intervalo observado para o mesmo código com variação de carga de fundo. [Comparação sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-sodium-retake-frame-times.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-sodium-retake-host.txt) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/whitecap-sea-sodium-retake-inputs.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/mar-aberto-sodium-repeticao-dois-minutos.png)

### Repetir as medições

Para repetir, abra o PowerShell 7 na raiz do repositório. Execute as capturas em sequência e use um nome novo em cada medição. O script preserva o mundo original e grava as cópias, os CSVs, os logs e `sample-end.png` no F. Compare o p95 da captura completa e a proporção de janelas de 5 s que ficam dentro do orçamento.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
& "$qa/run.ps1" -Run phase-repeticao-enseada-coast -Scene coast -Mode sodium -Production -Motion -TimingOnly -SampleSeconds 120
& "$qa/run.ps1" -Run phase-repeticao-casco-flood -Scene ship-flood -Mode sdv -Production -Motion -TimingOnly -SampleSeconds 120
& "$qa/production-gates.ps1" -Run 'phase-repeticao-enseada-coast','phase-repeticao-casco-flood' -Seconds 120
```

Para o mar aberto, use `-Scene sea`, o modo `sodium` ou `sdv` e um nome de execução novo. Use `-TargetFps 60` ou `-TargetFps 30` no relatório para escolher o orçamento correspondente.

## Altura inversa e atividade das esteiras — 06/12/2026

O perfil anterior do casco ligou 80 de 1.170 amostras do tick de cliente ao cálculo inverso Gerstner e 29 ao teste `SimulationNode.isQuiet` do Wakes. Os primeiros ensaios alternaram blocos de 5 s após 35 s de aquecimento. O relatório exclui os 120 ms próximos de cada troca de modo. Os temporizadores por chamada servem para comparar a rotina durante o tick. As capturas em separado continuam sendo a referência para o ritmo de jogo. [Perfil anterior](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/moving-jfr-flood-paths.txt) · [Relatório dos ensaios](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/report-tick-probe.ps1)

### Reúso dos cossenos da inversão Gerstner

O protótipo guardou os cossenos já calculados na última iteração da inversão para obter a altura no mesmo ponto. A altura continua usando os mesmos cossenos, os mesmos ajustes de forma e a soma original, na mesma ordem. O cálculo original é usado quando a inversão esgota as iterações ou quando o espectro muda. A sonda aplicou a variante a consultas escalares durante o tick de cliente.

No casco com SDV, a auditoria comparou 262.404 alturas bit a bit. Todas as chamadas à variante durante a auditoria reutilizaram o cosseno da inversão. A média medida por consulta passou de 700,9 para 642,9 ns e o p95 do total da rotina em quadros com consultas de 1,618 para 1,518 ms. O p95/p99 de quadro passou de 37,67/40,86 para 41,04/50,09 ms. A captura confirmou 43,0 blocos³ em 86 células, completou 14 inversões da rota e salvou a cópia. [Resultados alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/inverse-cosines-crossover-results.csv) · [Log do casco](F:/SableSeas-OPT2-c0521d8/phase-inverse-cosines-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-reuso-cossenos.png)

Na enseada, com a ordem invertida, foram 168.110 alturas conferidas e nenhuma chamada auditada precisou recalcular os cossenos. A média medida por consulta caiu de 741,2 para 641,8 ns, e o p95 da rotina nos quadros com consultas passou de 1,094 para 1,031 ms. No quadro inteiro, o p95 subiu de 17,42 para 18,70 ms e o p99 caiu de 22,57 para 21,23 ms. A rota completou 14 inversões e salvou a cópia. O protótipo permanece no F após o p95 de quadro subir nas duas cenas. [Resultados alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/inverse-cosines-crossover-results.csv) · [Log da enseada](F:/SableSeas-OPT2-c0521d8/phase-inverse-cosines-moving-coast/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-reuso-cossenos.png)

### Última célula ativa da esteira

O Wakes 1.4.1 verifica a atividade de dois buffers do nó depois que ele atinge a idade mínima. A variante guarda a última célula que impediu o descarte e a reavalia antes de percorrer as duas grades. Uma célula ainda acima do limiar prova que o nó continua ativo. Caso contrário, a variante percorre as mesmas células com o limiar original. O limite máximo de vida e a ordem de avanço e propagação são preservados.

O primeiro ensaio com SDV conferiu 12.417 decisões. Na auditoria e nas chamadas adicionais à variante durante o mesmo intervalo, a verificação direta da célula guardada resolveu 12.362 de 16.415 consultas. A média medida passou de 914,4 para 795,9 ns por consulta. A contagem na janela de teste foi de 38.816 consultas em 670 quadros de referência e 50.756 consultas em 570 quadros da variante. O p95 da rotina nesses quadros passou de 0,095 para 0,137 ms. No quadro inteiro, o p95/p99 passou de 42,67/50,69 para 38,78/44,52 ms. A rota completou 14 inversões e salvou. [Tempos alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-quiet-crossover-results.csv) · [Log](F:/SableSeas-OPT2-c0521d8/phase-wake-quiet-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-ultima-celula-esteira.png)

Na ordem inversa, outras 18.829 decisões coincidiram com o original. A célula guardada resolveu 28.032 de 33.069 consultas na auditoria e nas chamadas à variante durante o mesmo intervalo. A média por consulta passou de 854,3 para 817,6 ns. O p95 da rotina caiu de 0,135 para 0,088 ms, enquanto o p95/p99 de quadro subiu de 41,43/46,70 para 42,80/51,85 ms. A repetição completou 14 inversões e salvou. O Sable voltou a registrar mensagens de movimento para sublevel ausente, também vistas na referência anterior. Multiplicada pelo número médio de consultas por quadro, a economia ficou na ordem de 0,01 ms nas duas execuções. O protótipo permanece no F. [Comparação das duas execuções](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-quiet-crossover-results.csv) · [Log da repetição](F:/SableSeas-OPT2-c0521d8/phase-wake-quiet-reverse-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-ultima-celula-esteira-repeticao.png)

### Repetição de produção no casco com SDV

A captura de 120 s usou as fontes de `30a1cd1` e conferiu os 14 hashes da passagem anterior no casco. Repetiu 43,0 blocos³ em 86 células, completou 25 inversões e salvou. Foram 4.099 quadros a 34,16 FPS médios, com mediana de 30,65 ms, p95 de 37,66 ms e p99 de 43,61 ms. Nenhuma das 24 janelas de 5 s atingiu o p95 de 33,33 ms. Dos 885 quadros acima do orçamento, 870 incluíram um tick do cliente. Com os demais quadros mantidos como medidos, uma redução uniforme de 4,56 ms nos quadros com tick bastaria para atingir o p95 global nessa amostra. O p95 do tick integrado foi de 25,97 ms. O Sable registrou mensagens de movimento para sublevel ausente durante a amostra. [Tempos e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/quiet-flood-production-retake-frame-times.csv) · [Cálculo dos ticks](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/quiet-flood-production-retake-tick-budget.txt) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/quiet-flood-production-retake-inputs.csv) · [Carga do computador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/quiet-flood-production-retake-host.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-repeticao-producao-dois-minutos.png)

A verificação final passou na compilação Java 21, nos 427 testes em 75 suítes e nas três verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. A saída da compilação normal ficou sem a classe de captura. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-reuse-final-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-reuse-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/tick-reuse-final-graphics.log)

## Perfil atualizado do casco com SDV — 06/12/2026

Na captura de produção sem JFR, o casco com SDV teve p95 de 39,61 ms nos 2.400 quadros com tick do cliente e 28,37 ms nos 1.699 quadros sem tick. Subtrair o tempo do tick medido de cada quadro resulta em p95 de 28,38 ms e p99 de 32,83 ms. O restante do quadro inclui renderização e outras esperas. Em mar aberto com SDV, o p95 dos quadros sem tick foi de 17,81 ms. [Separação por tick nas capturas de produção](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/current-production-frame-tick-split.csv)

Uma captura diagnóstica de 90 s com JFR em Java 21 coletou 1.562 amostras durante o tick de cliente e 6.447 fora dele. Durante o tick, 101 pilhas passaram por `ClientLevel.doAnimateTick` e `LevelReader.getNoiseBiome`. Em 49, o topo foi a inversão de Gerstner a partir da consulta de fluido. Fora do tick, 345 topos foram leituras do mapa `Long2LongOpenHashMap` em `HullWaveContact.stamp` e 107 foram sondagens de escrita no mesmo caminho. Outras 69 passaram pela consulta de bioma em `SurfaceFloodRenderer`. O p95 de 50,02 ms da captura instrumentada serve para localizar o grupo de quadros lentos. [JFR](F:/SableSeas-OPT2-c0521d8/phase-current-flood-profile/live.jfr) · [Pilhas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/current-flood-profile-lookup-paths.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-perfil-atual.png)

### Reúso da paleta dentro do tick de ambiente

O ensaio guardou por seção a resposta à consulta de partículas, somente durante a passagem de `ClientLevel.animateTick`. As bordas de seção e as paletas inconclusivas continuam consultando o bioma. O teste comparou as seções com a consulta vanilla durante o aquecimento. Foram conferidas 80.422 verificações no casco e 72.315 na enseada, com mais de 90% de acertos na tabela durante as auditorias. O p95 da rotina e do quadro no casco passou de 1,29 e 37,21 ms para 1,23 e 38,74 ms. Na enseada, em ordem inversa, passou de 1,11 e 16,75 ms para 1,25 e 17,98 ms. As duas capturas completaram 14 inversões e salvaram. A variante ficou no F. [Comparação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ambient-sections-crossover-results.csv) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-paleta-secoes.png) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-paleta-secoes.png)

### Fator costeiro compartilhado em consultas de fluido

O protótipo usa o fator de atenuação que já decide se a coluna tem ondas para calcular a altura com o mesmo fator. A função de altura conserva a conversão por `float` da onda bruta, o limiar de atividade, a consulta à água armazenada e as decisões de colisão. A primeira execução, com heap de 2.560 MiB, terminou por falha de alocação nativa após começar a coleta e antes de salvar os tempos. O relatório da JVM registrou 11 MiB ainda disponíveis no limite de memória comprometida. O arquivo de falha e as cópias ficaram no F. [Log da primeira execução](F:/SableSeas-OPT2-c0521d8/phase-fluid-factor-moving-flood/gradle.log) · [Relatório da JVM](F:/SableSeas-OPT2-c0521d8/phase-fluid-factor-moving-flood/hs_err_pid19124.log)

A repetição com 2.304 MiB no casco conferiu bit a bit 123.916 alturas. A rotina de fluido passou de 1,80 para 1,34 ms no p95 dos quadros em que foi chamada. O p95 do tick de cliente nesses quadros passou de 16,69 para 15,18 ms e o do quadro inteiro de 54,98 para 48,87 ms. As duas variantes compartilharam o mesmo heap na mesma execução. A rota completou 14 inversões, manteve 43,0 blocos³ em 86 células e salvou. [Tempos alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/fluid-factor-crossover-results.csv) · [Log](F:/SableSeas-OPT2-c0521d8/phase-fluid-factor-retry-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-fator-fluido-unico.png)

Na enseada, com 2.304 MiB e ordem invertida, o ensaio conferiu mais 117.168 alturas bit a bit. O p95 da rotina subiu de 1,47 para 1,51 ms, e o p95/p99 de quadro de 19,26/25,90 para 21,70/26,73 ms. A rota completou 14 inversões e salvou. A variante ficou no F após os resultados divergirem entre as duas cenas. [Tempos alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/fluid-factor-crossover-results.csv) · [Log da enseada](F:/SableSeas-OPT2-c0521d8/phase-fluid-factor-retry-moving-coast/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-fator-fluido-unico.png)

### Blocos contíguos de amostras de contato

O protótipo agrupa as amostras de contato num conjunto esparso de blocos de 16 × 16 posições da grade de um quarto de bloco. Dentro de cada linha, a rotina consulta o mapa uma vez ao entrar em cada bloco e acessa as posições pelo índice. As amostras conservam os mesmos bits de distância e de deslocamento. A reserva reaproveita até 512 blocos de amostras, com o mapa original como alternativa para regiões que excedam esse limite.

No primeiro teste de 65 s com SDV, 1.370.063 leituras de contato e interpolação coincidiram com o mapa original. O p95 da rotina de contato e o tempo médio por chamada caíram de 1,61 ms e 10,63 µs para 1,15 ms e 7,85 µs. O p95/p99 de quadro passou de 46,98/57,45 para 42,71/51,12 ms. O casco teve os mesmos 43,0 blocos³ em 86 células, percorreu 14 inversões e salvou. [Resultados alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-tiles-crossover-results.csv) · [Log](F:/SableSeas-OPT2-c0521d8/phase-contact-tiles-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-blocos-contato.png)

O teste em ordem inversa conferiu 1.769.236 leituras, completou 14 inversões e salvou. O p95 da rotina de contato caiu de 1,55 para 1,28 ms, e o tempo médio por chamada de 10,49 para 8,44 µs. O p95/p99 de quadro mudou de 46,12/59,73 para 51,90/65,24 ms. Os dois testes repetiram a economia na rotina de contato e tiveram resultados opostos no quadro inteiro. [Comparação das duas ordens](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-tiles-crossover-results.csv) · [Log da repetição](F:/SableSeas-OPT2-c0521d8/phase-contact-tiles-reverse-moving-flood/gradle.log) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-blocos-contato-repeticao.png)

### Comparação contínua dos blocos de contato

A variante sem alternância ou temporizadores internos rodou antes da referência de `30a1cd1`. Os dois clientes usaram SDV, heap de 2.304 MiB, preset Alto, 854×480, oito chunks de renderização e simulação, 35 s de aquecimento e 120 s de amostra. Os 14 hashes do cenário, da configuração e dos mods conferiram. As duas execuções confirmaram 43,0 blocos³ em 86 células e salvaram. [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-contact-tiles-inputs.csv) · [Log da variante](F:/SableSeas-OPT2-c0521d8/phase-clean-contact-tiles-flood/gradle.log) · [Log da referência](F:/SableSeas-OPT2-c0521d8/phase-clean-contact-stock-flood/gradle.log)

| Execução | Quadros | FPS médios | Quadro p95 / p99 (ms) | Quadro sem tick p95 (ms) | Janelas de 5 s no orçamento |
| --- | ---: | ---: | ---: | ---: | ---: |
| Referência | 3.562 | 29,68 | 47,32 / 54,56 | 31,84 | 0/24 |
| Blocos de contato | 3.860 | 32,17 | 41,55 / 48,92 | 29,15 | 0/24 |

A variante reduziu o p95 em 5,77 ms nesse par. A referência teve mais atividade de Edge e Telegram. A variante teve mais atividade de Spotify e ChatGPT, além de atividade de `tar`. O p95 do servidor integrado também variou, de 30,93 ms na referência para 28,64 ms com a variante. A diferença do quadro inteiro inclui essa variação de carga. A rotina manteve o ganho local nas duas ordens alternadas e o código da captura contínua entrou em produção. A meta de 33,33 ms no casco continua aberta. [Tempos e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-contact-tiles-frame-times.csv) · [Quadros com e sem tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-contact-tiles-frame-tick-split.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clean-contact-tiles-host.txt) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-contato-referencia-dois-minutos.png) · [Print com os blocos de contato](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-contato-em-blocos-dois-minutos.png)

O arquivo de produção integrado conferiu o SHA-256 da versão usada na captura contínua. Passaram a compilação em Java 21, os 428 testes em 75 suítes e `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. O novo teste verifica interpolação em coordenadas negativas entre blocos de amostras, leitura além das 512 unidades reservadas e limpeza da grade e do mapa de excedentes. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-tiles-final-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-tiles-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-tiles-final-graphics.log)

## Repetições após os blocos de contato — 08/12/2026

Para manter os arquivos no F:, a compactação transparente do NTFS liberou 45,2 MiB na cópia piloto, que conservou os 349 hashes. O lote compactou outras 41 cópias de teste e liberou cerca de 1,71 GiB, sem divergências nos 82 arquivos amostrados. As capturas novas partiram das cópias de referência sem compactação. [Verificação do piloto](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/opt2-save-compression-pilot.csv) · [Registro do lote](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/opt2-save-compression-batch.csv)

As novas referências rodaram `c1e5d71` por 120 s após 35 s de aquecimento, com preset Alto, framebuffer 854×480, distância de oito chunks e heap de 2.304 MiB. As duas rotas completaram 25 inversões e salvaram. A enseada com Sodium sem pack mediu 86,81 FPS médios e p95/p99 de 21,65/27,84 ms. As primeiras nove janelas ficaram acima de 16,67 ms e as últimas 15 ficaram dentro desse orçamento. Nos primeiros 45 s, os processos Java consumiram em média 4,37 núcleos e o ChatGPT 0,67. Nos 75 s seguintes, as estimativas foram 2,10 e 0,24. A medição global inclui os dois períodos. [Tempos de quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/after-tiles-dec08-frame-times.csv) · [Carga por período](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/after-tiles-coast-host-split.csv) · [Print](F:/SableSeas-OPT2-c0521d8/prints/enseada-pos-contato-dez08.png)

O casco com SDV mediu 34,97 FPS médios e p95/p99 de 42,90/50,92 ms. Quatro das 24 janelas ficaram dentro de 33,33 ms. O p95 integrado foi de 29,17 ms. Em 4.196 quadros, apenas 12 dos quadros sem tick de cliente excederam 33,33 ms. Os tempos medidos exigiriam uma redução uniforme de 9,94 ms nos quadros com tick para alcançar o p95 global, mantendo os outros quadros como estavam. [Tempos de quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/after-tiles-dec08-frame-times.csv) · [Cálculo sobre os ticks](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/after-tiles-dec08-flood-tick-budget.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-pos-contato-dez08.png)

O perfil separado de 90 s no casco com SDV registrou 1.806 ticks de cliente e 1.984 amostras do servidor integrado. A rotina costeira estava em 420 dessas pilhas, das quais 145 passavam pela construção de campos e 101 pela busca de dependências da preparação inicial. Em 82, o topo era a busca no mapa de terreno em `State.flags` durante a construção. No cliente, o cálculo das esteiras de Wakes respondeu por 244 topos em `WakeSimulation.advance` e `solve`. Das 1.491 pilhas amostradas durante ticks de cliente, 141 passavam por `SableClientWakeHelper.tickClientSubLevel`. [JFR](F:/SableSeas-OPT2-c0521d8/phase-after-tiles-profile-flood/live.jfr) · [Pilhas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/after-tiles-profile-paths.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-perfil-pos-contato-dez08.png)

### Três variantes alternadas de costa e esteiras

Cada captura de 65 s alternou referência e variante a cada 5 s, completou 14 inversões e salvou sua própria cópia. As quatro capturas do casco usaram SDV e registraram o cenário inicial com 43,0 blocos³ em 86 células. Os p95 abaixo comparam trechos da mesma execução após excluir amostras próximas às trocas.

| Variante | Cena | P95 da rotina, referência → variante (ms) | P95 de quadro, referência → variante (ms) |
| --- | --- | ---: | ---: |
| Janela de terreno por construção do campo | Casco com SDV | 1,035 → 0,985 | 32,45 → 34,29 |
| Janela de terreno por construção do campo | Enseada sem shaders, ordem invertida | 1,437 → 1,207 | 15,40 → 16,84 |
| Limite conservador de altura para esteiras | Casco com SDV | 2,015 → 1,847 | 38,24 → 38,33 |
| Limite conservador de altura para esteiras | Casco com SDV, ordem invertida | 1,612 → 1,468 | 33,11 → 34,66 |
| Reúso de chunks presentes na preparação inicial | Casco com SDV | 0,240 → 0,260 | 32,03 → 31,54 |
| Reúso de chunks presentes na preparação inicial | Enseada sem shaders, ordem invertida | 0,202 → 0,223 | 14,52 → 15,88 |

A janela de 9 × 9 chunks conferiu 20.854.720 leituras contra o mapa durante o aquecimento, sem consultas fora da janela. O limite das esteiras conferiu 68.539 exclusões contra a altura original. O reúso na preparação revalidou 178.549 acertos durante o aquecimento e repetiu a consulta de prontidão antes de construir o campo. Os ganhos em trechos específicos não se repetiram no quadro completo. As variantes ficaram arquivadas no F. [Tempos da janela de terreno](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/coastal-window-crossover-results.csv) · [Tempos dos limites de esteira](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-surface-bounds-crossover-results.csv) · [Tempos da preparação costeira](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/coastal-loaded-chunks-crossover-results.csv) · [Prints](F:/SableSeas-OPT2-c0521d8/prints)

## Repetições contínuas — 11/12/2026

As novas capturas usaram o código de `c1e5d71`, com 35 s de aquecimento, 120 s de amostra, preset Alto, framebuffer 854×480 e oito chunks. A ordem foi enseada, casco, casco e enseada. A conferência usa os hashes gravados antes de abrir o mundo, incluindo o `level.dat` copiado, as opções, as configurações e os mods. A posição da câmera seguiu a rota lateral automática em modo espectador. [Entradas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-stock-inputs.csv) · [Tempos de quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-stock-frame-times.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-stock-host.txt)

| Cena | Quadros | FPS médios | Quadro p95 / p99 (ms) | Janelas de 5 s no orçamento | Print |
| --- | ---: | ---: | ---: | ---: | --- |
| Enseada sem shaders, 1 | 11.682 | 97,35 | 16,43 / 18,53 | 16/24 | [Enseada 1](F:/SableSeas-OPT2-c0521d8/prints/enseada-dez11-1.png) |
| Casco com SDV, 1 | 4.562 | 38,02 | 34,79 / 42,19 | 11/24 | [Casco 1](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-dez11-1.png) |
| Casco com SDV, 2 | 4.678 | 38,98 | 32,63 / 39,39 | 16/24 | [Casco 2](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-dez11-2.png) |
| Enseada sem shaders, 2 | 12.213 | 101,78 | 15,56 / 17,09 | 22/24 | [Enseada 2](F:/SableSeas-OPT2-c0521d8/prints/enseada-dez11-2.png) |

As quatro capturas completaram 25 inversões e salvaram. As duas da enseada cumpriram o p95 global de 16,67 ms, e a segunda do casco cumpriu o p95 global de 33,33 ms. Todas tiveram janelas acima do respectivo limite. Um tick de cliente ocorreu em 616 dos 635 quadros acima de 16,67 ms na enseada e em 509 dos 517 acima de 33,33 ms no casco. Na melhor amostra de cada cena, as janelas mais lentas tiveram p95 de 16,77 ms e 36,89 ms, respectivamente. Os perfis e as janelas apontam o tick de cliente para a próxima investigação. Condução do casco, âncoras, esteiras densas e a matriz multiplayer continuam pendentes. [Quadros com e sem tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-stock-tick-split.csv) · [Janelas com relógio da captura](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-stock-exact-windows.csv)

A verificação final em Java 21 confirmou `compileJava`, os 428 testes de 75 suítes sem falhas ou ignorados e `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. A saída de produção foi conferida para garantir que as classes de captura ficassem restritas ao ambiente de teste. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-final-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-final-graphics.log)

### Consultas de casco, água rasa e percurso comparável

A consulta para a água das entidades passou por uma única travessia no protótipo. Ele usa a mesma transformação local para verificar a máscara de exclusão, a proteção da crista e a célula de alagamento. O teste conferiu 116.411 decisões no casco com SDV e 129.615 na enseada sem shaders durante o aquecimento. No primeiro ensaio, o p95 da rotina mudou de 0,244 para 0,070 ms no casco e de 0,043 para 0,039 ms na enseada. [Tempos alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/hull-membership-balanced-results.csv) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-consulta-interna-dez11.png) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-consulta-interna-dez11.png)

Ao cruzar a posição da câmera com o modo de cada quadro, as janelas de cinco segundos deram cobertura desigual dos trechos. Na enseada, o trecho mais à esquerda registrou 203 quadros de referência e 1.186 da variante. No trecho mais à direita, foram 1.437 e 153. As duas ordens de início em cenas diferentes não compensaram essa concentração. A captura por percursos completos mantém cada modo durante uma ida e volta. A ordem referência–variante–variante–referência se repete, e só entram na comparação os grupos completos, com margem de 120 ms nas bordas. [Distribuição por posição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-hull-membership-route-split.csv) · [Lançador](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run-dec11-full-route.ps1)

Na repetição de 120 s, cada modo teve seis viagens completas de ida e volta em cada cena. Entre os modos, o tempo por faixa de posição diferiu em até 0,064 s. O p95 da consulta passou de 0,243 para 0,081 ms no casco e de 0,042 para 0,037 ms na enseada. O p95 de quadro passou de 35,19 para 35,38 ms e de 15,73 para 15,82 ms, respectivamente. A auditoria repetida conferiu outras 241.059 decisões. A variante ficou no F, junto com a comparação que controla o percurso. [Tempos por modo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/hull-membership-full-route-results.csv) · [Cobertura da câmera](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/hull-membership-full-route-coverage.csv) · [Print do casco](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-consulta-ida-volta-dez11.png) · [Print da enseada](F:/SableSeas-OPT2-c0521d8/prints/enseada-consulta-ida-volta-dez11.png)

A variante da água rasa lê até oito vizinhos uma vez por célula desenhada e aproveita o valor central, que já vem da iteração. Conserva a ordem das somas em cada canto e a média dos valores positivos. Os dois aquecimentos conferiram 1.279.272 alturas de canto bit a bit. Nas duas ordens alternadas, o p95 da rotina passou de 1,160 para 0,949 ms e de 1,147 para 0,969 ms. O quadro inteiro passou de 34,49 para 33,01 ms e de 34,62 para 32,84 ms. O JFR identificou chamadas tanto no passe de sombras do Iris quanto no passe visível. O protótipo manteve os dois desenhos e as entradas de cor, luz e pose. [Tempos alternados](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/flood-corners-balanced-results.csv) · [Pilhas dos passes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-surface-stage-paths.txt) · [Print 1](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-cantos-alagamento-dez11-1.png) · [Print 2](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-cantos-alagamento-dez11-2.png)

No par contínuo de 120 s com SDV, o p95/p99 de quadro foi de 35,12/46,89 ms com a variante e 33,63/39,94 ms na referência. Ficaram dentro do orçamento 13 e 12 das 24 janelas. Os dois mundos partiram do cenário de 43,0 blocos³ em 86 células, percorreram 25 inversões e salvaram. Os hashes de mundo inicial, opções, configurações, mods e pack coincidiram. A variante ficou no F após a comparação contínua. [Tempos contínuos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-clean-performance.csv) · [Entradas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-clean-inputs.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-clean-host.txt) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-cantos-continuo-dez11.png) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-cantos-referencia-dez11.png)

### Mesmos cenários com o modo de shaders invertido

O código de `af60895` completou as duas rotas de 120 s na matriz cruzada, com preset Alto, framebuffer 854×480, oito chunks e 25 inversões por captura. As duas cópias salvaram. O casco começou com 43,0 blocos³ em 86 células.

| Cena | Quadros | FPS médios | Quadro p95 / p99 (ms) | Janelas de 5 s no orçamento |
| --- | ---: | ---: | ---: | ---: |
| Enseada com SDV | 8.693 | 72,44 | 20,45 / 22,53 | 24/24 |
| Casco alagado sem shaders | 6.087 | 50,72 | 26,26 / 31,30 | 0/24 |

Na enseada com SDV, os quadros sem tick de cliente mediram p95 de 14,40 ms. No casco sem shaders, esses quadros mediram 18,92 ms, acima dos 16,67 ms para 60 FPS. Isso confirma que a rota alagada precisa de redução também fora do tick de cliente. [Tempos de quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-matrix-performance.csv) · [Quadros com e sem tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-matrix-tick-split.csv) · [Enseada com SDV](F:/SableSeas-OPT2-c0521d8/prints/enseada-sdv-matriz-dez11.png) · [Casco sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-matriz-dez11.png)

O perfil separado de 90 s do casco sem shaders registrou 3.986 quadros. Entre as 2.307 pilhas Java da thread de renderização nos quadros acima de 16,67 ms que não incluíram um tick, 1.740 passavam por `OceanRenderer.onRenderLevelStage`. Dessas, 206 incluíam a preparação de contato `HullWaveContact.stamp`, 137 incluíam `OceanRenderer.sampleWaterLight` e 72 passavam pela consulta de atenuação de onda da malha. As pilhas localizam o custo nessas rotinas. A captura contínua acima fornece o resultado de FPS. [JFR](F:/SableSeas-OPT2-c0521d8/phase-dec11-flood-no-shaders-profile/live.jfr) · [Pilhas por orçamento de quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-flood-no-shaders-frame-budget-paths.txt) · [Print](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-perfil-dez11.png)

A rodada terminou com a compilação Java 21, 428 testes de 75 suítes e três verificações gráficas aprovados na versão de produção. As 11 capturas PNG foram conferidas em 854×480. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-probes-final-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-probes-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-probes-final-graphics.log)

### Renderização do oceano no casco alagado

As comparações partiram de `a89e580` com preset Alto, 854×480, distâncias de oito chunks e heap de 2.304 MiB. O ensaio de 120 s usa seis percursos completos de ida e volta por modo, com blocos de quatro em ordem equilibrada. A análise retira 120 ms das bordas de cada percurso. Os mundos partem do casco com 43,0 blocos³ em 86 células. As seis capturas completaram 25 inversões e salvaram com os mesmos hashes de entradas que as referências de cada modo. [Hashes, auditorias e prints](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-ocean-inputs.csv) · [Perfil por linha de origem](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-flood-no-shaders-source-lines.txt)

O atalho de recorte deixou passar diretamente as faces fora da zona horizontal de todos os cascos e da grade de contato. A mesma verificação horizontal se aplica à água e às camadas elevadas de espuma. No aquecimento, 588.630 faces sem shaders e 414.199 com SDV foram conferidas com a máscara original. Sem shaders, o p95 da passagem do oceano caiu de 12,34 para 12,07 ms, e o p95 de quadro passou de 25,93 para 26,11 ms. Com SDV, os respectivos p95 passaram de 13,52 para 13,96 ms e de 36,72 para 37,40 ms. O protótipo ficou no F. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/ocean-mask-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-mascara-horizontal-dez11.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-mascara-horizontal-dez11.png)

O protótipo do contato reaproveitou a altura incidente quando apoios do casco alcançavam a mesma amostra de um quarto de bloco durante a preparação do quadro. As distâncias e deslocamentos de cada apoio continuaram a ser calculados. A auditoria conferiu 1.967.367 reúsos sem shaders e 1.605.713 com SDV bit a bit. O p95 da preparação foi de 1,054 para 0,929 ms sem shaders e de 1,011 para 0,938 ms com SDV. O p95/p99 de quadro mudou de 27,16/33,72 para 26,96/34,93 ms, e de 33,13/37,81 para 32,82/38,71 ms, respectivamente. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-height-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-reuso-altura-dez11.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-reuso-altura-dez11.png)

O ensaio das transições de LOD omitiu a interpolação na malha mais grossa para os vértices fora da zona de mistura. A auditoria conferiu 466.187 alturas bit a bit. Sem shaders, o p95 da passagem do oceano passou de 12,55 para 12,59 ms, e o do quadro, de 26,12 para 26,38 ms. Com SDV, os respectivos p95 passaram de 12,56 para 12,48 ms e de 33,35 para 33,03 ms. O protótipo ficou no F. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/lod-transition-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-transicao-lod-dez11.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-transicao-lod-dez11.png)

No primeiro par contínuo de reúso da altura incidente com SDV, a variante rodou antes da referência. O p95/p99 de quadro foi de 32,63/37,44 ms com a variante e 34,95/44,70 ms na referência. A variante cumpriu 16 de 24 janelas de 5 s, e a referência cumpriu 19. Ambas completaram os 120 s e salvaram. Os hashes de mundo, opções, configurações, mods e pack coincidiram. [Capturas contínuas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-contact-clean-performance.csv) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec11-contact-clean-inputs.csv) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-altura-apoios-continuo-dez11.png) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-altura-apoios-referencia-dez11.png)

### Repetição contínua do reúso de altura — 12/12/2026

O par com SDV rodou na ordem inversa em 12/12. O par sem shaders usou o mesmo casco e a mesma rota. As quatro capturas de 120 s conferiram as entradas dentro de cada modo, completaram 25 inversões e salvaram.

| Cena | Versão | FPS médios | Quadro p95 / p99 (ms) | Janelas de 5 s no orçamento |
| --- | --- | ---: | ---: | ---: |
| Casco com SDV | Referência | 34,58 | 37,71 / 44,23 | 0/24 |
| Casco com SDV | Reúso da altura | 32,83 | 38,75 / 46,05 | 0/24 |
| Casco sem shaders | Referência | 43,51 | 31,07 / 36,60 | 0/24 |
| Casco sem shaders | Reúso da altura | 42,27 | 33,76 / 40,49 | 0/24 |

O ganho de quadro da primeira captura contínua de SDV não se repetiu. O servidor integrado também variou, com p95 de 25,11 ms na referência sem shaders e 29,22 ms na variante. O monitor registrou carga de fundo diferente entre as capturas, incluindo Discord, Explorer e OpenNOW. A variante ficou no F. [Quadros e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-contact-height-performance.csv) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-contact-height-inputs.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-contact-height-host.txt) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-altura-apoios-variante-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-altura-apoios-variante-12dez.png)

### Geometria recortada do oceano — 12/12/2026

O protótipo das subcélulas calculou uma vez cada altura compartilhada pela água e pela espuma dentro da mesma face subdividida. A auditoria conferiu 531.309 alturas bit a bit. No casco sem shaders, o p95 da passagem do oceano passou de 13,90 para 13,87 ms, e o p95 de quadro de 30,43 para 30,26 ms. Com SDV, as mesmas métricas passaram de 14,22 para 14,80 ms e de 39,22 para 39,48 ms. Os quadros sem tick de cliente passaram de 21,90 para 22,21 ms de p95 sem shaders, e de 26,79 para 26,99 ms com SDV. A variante ficou no F. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-cell-height-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-altura-subcelulas-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-altura-subcelulas-12dez.png)

O índice do recorte agrupa caixas consecutivas da lista original. Uma face pode pular um grupo quando a caixa que contém o grupo inteiro fica fora dos seus limites em coordenadas do casco. A visita às caixas restantes conserva a ordem de corte. O cenário chegou a 55 caixas por casco durante a auditoria. Foram conferidos 259.949 descartes de grupo sem shaders e 133.752 com SDV. O teste isolado comparou 8.000 saídas de polígonos e coordenadas UV, incluindo coordenadas próximas ao limite do mundo, e conferiu outros 39.986 descartes. [Paridade isolada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clip-index-parity.log)

Nos percursos alternados, o p95 da passagem do oceano passou de 14,40 para 14,08 ms sem shaders e de 15,21 para 14,53 ms com SDV. O p95/p99 de quadro passou de 31,50/37,90 para 30,51/36,17 ms e de 41,84/59,35 para 39,43/47,37 ms, respectivamente. Nos quadros sem tick de cliente, o p95 passou de 22,10 para 21,57 ms sem shaders e de 29,63 para 29,43 ms com SDV. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clip-box-index-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-indice-caixas-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-indice-caixas-12dez.png)

O par contínuo de cada modo usou 35 s de aquecimento e 120 s de captura. A variante compilou sem auditoria de polígonos e sem alternância durante a medição. As quatro capturas completaram 25 inversões e salvaram. Os hashes do mundo inicial, das opções, das configurações, dos mods e do pack coincidiram dentro de cada modo.

| Casco alagado | Versão | Quadros | FPS médios | Mediana / p95 / p99 de quadro (ms) | Janelas de 5 s no orçamento | Pior p95 de janela (ms) |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Sem shaders | Referência | 5.340 | 44,50 | 20,44 / 29,84 / 35,49 | 0/24 | 33,30 |
| Sem shaders | Índice | 5.353 | 44,61 | 20,57 / 29,52 / 36,05 | 0/24 | 32,53 |
| Com SDV | Referência | 3.811 | 31,76 | 32,69 / 40,96 / 48,00 | 0/24 | 45,52 |
| Com SDV | Índice | 3.858 | 32,15 | 33,03 / 41,01 / 48,09 | 0/24 | 45,80 |

Nos quadros sem tick de cliente, o p95 mudou de 21,83 para 21,93 ms sem shaders e de 30,13 para 28,01 ms com SDV. O p95 de tick do servidor integrado mudou de 25,37 para 24,88 ms e de 28,18 para 26,75 ms, respectivamente. O monitor registrou OpenNOW, Discord e ChatGPT usando CPU nas quatro capturas. O custo local do recorte caiu nos percursos alternados, mas o índice não sustentou o ganho no p95 e p99 do quadro completo nas duas modalidades. O protótipo ficou arquivado no F. Os limites de 16,67 e 33,33 ms continuam abertos para o casco alagado. [Quadros e ticks](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-clip-index-performance.csv) · [Janelas pelo relógio da captura](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-clip-index-exact-windows.csv) · [Quadros com e sem tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-clip-index-tick-split.csv) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-clip-index-inputs.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-clean-clip-index-host.txt)

No código de produção, o Java 21 compilou, os 428 testes de 75 suítes passaram sem falhas, erros ou testes ignorados e `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck` passaram. Foram conferidos 12 PNGs de 854×480 do dia 12. Builds, registros, mundos de teste e capturas estão no F. [Compilação](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-final-compile.log) · [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-final-graphics.log) · [Índice dos prints](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-screenshots.csv) · [Sem shaders, referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-indice-continuo-referencia-12dez.png) · [Sem shaders, índice](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-indice-continuo-variante-12dez.png) · [SDV, referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-indice-continuo-referencia-12dez.png) · [SDV, índice](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-indice-continuo-variante-12dez.png)

### Reúso de amostras e atributos — 12/12/2026

As comparações partiram do código de produção presente em `a9a6edb` e usaram as mesmas cópias do casco com 43,0 blocos³ em 86 células, preset Alto, 854×480, 8/8 chunks, 35 s de aquecimento e 120 s de amostra. A variante e a referência ficaram ativas por seis idas e voltas completas cada, com 120 ms de margem nos limites de cada percurso. Entre as pilhas de renderização acima de 16,67 ms e sem tick de cliente, 138 terminaram na altura da superfície durante a preparação de contato. A análise também encontrou 62 no mapa de amostras da mesma preparação e 86 no sombreamento de modelos do próprio Sable. [Pilhas de origem filtradas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-flood-hot-leaf-paths.txt)

O primeiro protótipo mantém a mesma face e seus quatro cantos enquanto uma linha de contato avança em pontos espaçados por um quarto de bloco. Ele refaz a seleção ao cruzar as bordas de uma face ou ao entrar num LOD mais próximo. A auditoria isolada conferiu 6.161.417 resultados bit a bit, com malhas secas, ausentes e sobrepostas e coordenadas próximas às bordas positiva e negativa do mundo. Em jogo, a auditoria conferiu 2.376.392 amostras sem shaders e 1.457.346 com SDV. O p95 da preparação do contato caiu de 1,143 para 1,072 ms e de 1,133 para 1,094 ms. Sem shaders, o p95/p99 do quadro mudou de 31,93/38,45 para 30,83/39,46 ms. Com SDV, passou de 40,03/46,43 para 41,18/50,44 ms. O protótipo ficou no F. [Paridade isolada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-contact-height-row-parity.log) · [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/contact-height-row-full-route-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-faixas-contato-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-faixas-contato-12dez.png)

O protótipo de emissão calcula os pesos de interpolação uma vez por vértice e reaproveita os atributos interpolados do vértice repetido na saída de um triângulo. A ordem, a posição, os atributos e as chamadas ao consumidor final foram mantidos. A auditoria conferiu 2.407.826 vértices sem shaders e 260.264 com SDV. O p95 da passagem do oceano subiu de 15,24 para 15,77 ms sem shaders e de 14,67 para 15,53 ms com SDV. O p95/p99 do quadro passou de 33,30/40,05 para 35,81/46,10 ms e de 41,49/48,56 para 44,25/51,16 ms, respectivamente. As quatro execuções dos dois protótipos completaram o percurso e salvaram. A variante de emissão também ficou no F. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/clip-vertices-full-route-results.csv) · [Hashes e auditorias](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-reuse-inputs.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-vertices-recortados-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-vertices-recortados-12dez.png)

### Divisão do tempo de quadro no casco — 12/12/2026

A revisão dos ensaios anteriores confirmou que a amostragem em duas threads baixou o p95 da enseada de 21,18 para 16,75 ms na repetição em ordem inversa. O p95 de tick integrado variou de 13,17 para 13,26 ms. Já o melhor p95 contínuo sem shaders no casco ficou em 26,26 ms, 9,59 ms além do orçamento. A variante ainda enfileirada de distâncias de câmera foi retirada antes de iniciar. O diagnóstico novo mede a mesma rota em cada modo, com código de produção e temporizadores somente no ambiente de teste. [Repetição que sustentou a amostragem em paralelo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wave-coast-repeat-report.txt)

A captura alinha cada quadro com o tick de cliente, a renderização, a preparação do oceano, o envio das faces e os timestamps OpenGL assíncronos. O intervalo OpenGL inclui esperas entre comandos e pode crescer quando a CPU demora a emitir o próximo comando. Ele serve para examinar a cadência dessa etapa. A diferença de tempos é calculada quadro a quadro antes do percentil. Ela indica o tamanho exigido da melhoria e ainda depende das interações entre CPU, renderização e simulação. [Lançador do diagnóstico](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run-dec12-critical-path.ps1)

| Medida p95 (ms) | Sem shaders | Com SDV |
| --- | ---: | ---: |
| Quadro completo | 32,87 | 40,68 |
| Renderização, tempo decorrido | 23,75 | 29,20 |
| Amostragem da malha nos três LODs | 7,71 | 8,32 |
| Passagem completa do oceano, incluindo o envio adiado por SDV | 15,11 | 15,53 |
| Tick de cliente por quadro | 9,83 | 11,89 |
| Intervalo de timestamps OpenGL | 23,52 | 30,43 |
| Resto do quadro após subtrair o custo medido do oceano | 18,46 | 25,79 |
| Resto do quadro após subtrair o tick medido | 24,28 | 29,93 |
| Resto do quadro após subtrair ambos | 9,75 | 15,14 |

Os 5.214 quadros sem shaders e os 3.974 com SDV foram alinhados. Dos 4.756 quadros sem shaders acima de 16,67 ms, 2.356 ocorreram sem tick de cliente. Com SDV, 1.422 dos 1.432 quadros acima de 33,33 ms incluíram um tick. Nas duas cenas, a amostragem dos LODs ocupou mais tempo do que o recorte de contato e a emissão dos vértices somados. O alvo com SDV favorece atacar primeiro o tick, incluindo a amostragem de fluido e as esteiras encontradas no JFR. O alvo sem shaders exige reduzir juntos o custo da malha e o tick. A prioridade para o próximo protótipo é ampliar o reaproveitamento em lote das entradas dos LODs e dos cálculos puros de onda para reduzir a parte serial, com a mesma malha e os mesmos dados de física. A comparação de aceitação volta ao lançador sem temporizadores e conserva a cena e as opções. [Percentis por etapa](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-critical-path-summary.csv) · [Cobertura e quadros acima do orçamento](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-critical-path-coverage.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-cpu-gpu-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-cpu-gpu-12dez.png)

Após o diagnóstico, a compilação de produção com Java 21, os 428 testes em 75 suítes e as três verificações gráficas passaram. As classes de captura ficaram no ambiente de QA. A conferência de tamanho e hashes incluiu os 18 prints de 12/12 no F. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-reuse-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-render-reuse-final-graphics.log) · [Índice dos prints](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-screenshots.csv)

### Compartilhamento da atenuação entre malha e tick — 12/12/2026

A sonda comparou o código de `c46a83a` com uma variante que reutiliza no cliente as quatro amplitudes de borda dos chunks até chegar nova revisão da rede. A variante também passa para a consulta de altura o fator que a mesma coluna de água já calculou. Os dois ensaios conservaram os 120 s, o preset Alto, a resolução de 854×480 e seis percursos por modo. A auditoria conferiu 818.560 comparações sem shaders e 815.622 com SDV. As duas execuções completaram 25 inversões e salvaram.

| Casco alagado | p95 da passagem do oceano (ms) | p95 do tick de cliente (ms) | p95 / p99 de quadro (ms) |
| --- | ---: | ---: | ---: |
| Sem shaders | 13,11 → 13,30 | 9,24 → 9,55 | 27,36 / 31,76 → 28,15 / 33,31 |
| Com SDV | 13,27 → 13,22 | 11,39 → 11,63 | 36,23 / 41,77 → 36,03 / 42,46 |

A variante fica arquivada no F. O p99 subiu em ambos os modos e o p95 sem shaders também subiu. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/shared-wave-factors-full-route-results.csv) · [Hashes e auditoria](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec12-shared-wave-factors-inputs.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-fatores-compartilhados-12dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-fatores-compartilhados-12dez.png)

### Cliente de distribuição NeoForge — 13/12/2026

O teste usa o JAR de `c46a83a` com o capturador de QA empacotado, iniciado diretamente pelo `forgeclient` do NeoForge 21.1.244. O jogo usa Java 21, Sodium 0.8.13, o mesmo conjunto de mods e o mesmo mundo inicial. A execução usa 2.304 MiB de heap, preset Alto, 854×480, 8/8 chunks, VSync desligado e limite de 260 FPS. Cada captura amostra 120 s após o aquecimento. O armazenamento do cliente e as cópias do mundo ficam no F. A tentativa com VSync herdado do arquivo inicial foi excluída antes da amostra comparável. As capturas anteriores usaram `runClient` e foram feitas em outro momento. Os tempos abaixo caracterizam a execução do JAR no cliente de distribuição. [Lançador e argumentos](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/run-dec13-released-client.ps1)

| Casco alagado | Quadros | FPS médios | Quadro p95 / p99 (ms) | Quadro p95 sem tick (ms) | Janelas de 5 s no orçamento |
| --- | ---: | ---: | ---: | ---: | ---: |
| Sem shaders | 5.807 | 48,39 | 27,88 / 33,15 | 19,25 | 0/24 |
| Com SDV | 4.413 | 36,78 | 35,47 / 41,51 | 25,10 | 5/24 |

Os dois percursos completaram 25 inversões e salvaram o mundo. Começaram com 43,0 blocos³ no casco de 86 células. Os hashes iniciais do mundo, das opções e dos mods da cena conferiram. O hash e o carregamento do SDV também foram verificados. O p95 do servidor integrado foi de 23,09 ms sem shaders e 24,97 ms com SDV. As piores janelas mediram 33,15 e 39,56 ms, respectivamente. Passaram a compilação Java 21 e o empacotamento do JAR de QA. Os 428 testes e as três verificações gráficas da mesma árvore de código são os da rodada anterior. [Quadros e janelas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-released-client-results.csv) · [Tempos com e sem tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-released-client-tick-split.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-neoforge-distribuicao-13dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-neoforge-distribuicao-13dez.png)

### Última iteração do cálculo inverso de onda — 13/12/2026

A mesma inversão de Gerstner atende a malha próxima, a espuma e as consultas escalares de água durante o tick. A variante calcula um limite superior para o resíduo da próxima iteração a partir da derivada local, de um limite da segunda derivada e de uma margem de arredondamento. Quando esse limite cabe na tolerância original, ela devolve a posição que a iteração seguinte devolveria após confirmar a convergência. A variante só aplica o atalho dentro de limites de posição, tempo, intensidade e coeficientes do espectro. Ondas com deformação de fase seguem pelo cálculo completo. O teste isolado comparou duas coordenadas bit a bit em 230.400 amostras, incluindo 57.600 casos de retorno obrigatório ao cálculo completo. O atalho evitou 74.780 iterações. [Teste isolado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-residual/parity.log)

No cliente de distribuição, a referência e a variante rodaram em seis idas e voltas completas por modo, com 120 ms de margem junto às trocas. O preset e as entradas corresponderam aos ensaios anteriores do casco alagado. A auditoria em jogo comparou 623.391 retornos sem shaders e 490.206 com SDV, incluindo coordenadas e espuma de crista quando solicitada. Ambas as execuções salvaram.

| Casco alagado | p95 da passagem do oceano (ms) | p95 do tick de cliente (ms) | p95 / p99 de quadro (ms) |
| --- | ---: | ---: | ---: |
| Sem shaders | 13,49 → 12,43 | 9,05 → 8,52 | 28,17 / 33,97 → 26,36 / 29,95 |
| Com SDV | 13,40 → 13,14 | 11,35 → 11,20 | 35,66 / 42,13 → 34,62 / 39,44 |

O relógio registrou a maior redução na passagem do oceano sem shaders. Com SDV, o p95 dos quadros sem tick oscilou de 26,63 para 26,81 ms. O p95 e o p99 do quadro inteiro caíram nos dois modos nos trechos alternados. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/newton-residual-full-route-results.csv) · [Hashes e auditoria](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-residual-inputs.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-newton-13dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-newton-13dez.png)

A versão de produção conserva o teste de resíduo original. O atalho só elimina a reavaliação que provaria a convergência um passo depois. O teste de regressão verifica a mesma posição obtida pelas etapas originais dentro e fora dos limites do atalho. A compilação Java 21, os 429 testes em 75 suítes sem falhas e as três verificações gráficas passaram. A compilação normal ficou livre do capturador de QA. [JUnit](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-final-junit/index.html) · [Verificações gráficas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-final-graphics.log)

As capturas contínuas do JAR com a variante mantiveram o mundo, o preset e a rota de 120 s. Sem shaders, foram 49,28 FPS médios, p95/p99 de 27,33/31,61 ms e 0/24 janelas no orçamento. No primeiro ensaio contínuo com SDV, foram 31,12 FPS médios, p95/p99 de 47,12/56,47 ms e 1/24 janelas no orçamento. Em relação à captura anterior de SDV, o servidor integrado variou de 24,97 para 33,85 ms no p95. Essas capturas ocorreram em momentos diferentes. [Capturas contínuas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-clean-results.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-newton-continuo-13dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-newton-continuo-13dez.png)

O controle com SDV mediu os dois JARs em sequência, primeiro a variante. O p95/p99 de quadro passou de 43,28/50,92 ms na referência para 40,90/47,58 ms na variante, com 30,10 e 31,69 FPS médios e 0/24 janelas para cada JAR. O p95 integrado passou de 29,78 para 28,10 ms. O monitor estimou 184,5 e 172,1 s de CPU do Blockbench durante os 120 s da referência e da variante, respectivamente. O Discord consumiu cerca de 60 s nas duas amostras. A direção do resultado acompanha o teste alternado no mesmo cliente. A variação da carga impede usar todo o ganho contínuo como estimativa isolada da alteração. O cálculo com o limite de resíduo foi mantido pelos ganhos alternados nos dois modos, pela paridade e pelo controle subsequente. Os dois pisos sustentados continuam abertos no casco alagado. [Controle SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-control-results.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-newton-control-host.csv) · [Print da referência](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-newton-controle-referencia-13dez.png) · [Print da variante](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-newton-controle-variante-13dez.png)

### Cálculo de alturas do casco em lote para esteiras — 13/12/2026

O protótipo de `4c487da` prepara na thread do cliente a posição e a atenuação de cada bloco do casco. Ele distribui a inversão das ondas entre duas threads quando há pelo menos 128 amostras elegíveis. A leitura do mundo, a escolha da linha d'água e a emissão de partículas e esteiras continuam na ordem original. A auditoria conferiu 49.320 alturas bit a bit em cada modo. A execução sem shaders processou 1.515 lotes e a com SDV processou 1.720. Cada execução deu seis idas e voltas completas a cada versão nos 120 s de captura e salvou a cópia do mundo. [Auditorias e hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-wake-wave-batch-inputs.csv)

| Casco alagado | p95 da rotina do casco (ms) | p95 do tick de cliente (ms) | p95 / p99 de quadro (ms) |
| --- | ---: | ---: | ---: |
| Sem shaders | 1,61 → 1,46 | 10,59 → 10,25 | 32,32 / 37,36 → 31,18 / 36,22 |
| Com SDV | 1,92 → 1,94 | 13,24 → 13,52 | 42,16 / 48,62 → 42,68 / 53,13 |

A variante ficou no F após a piora com SDV. Descontar todo o tempo medido da rotina do casco na referência deixaria o p95 em 31,05 ms sem shaders e 40,52 ms com SDV nessa amostra. É uma estimativa sobre os quadros registrados. Com o mesmo cálculo para todo o tick, os p95 seriam 23,90 e 31,06 ms. O custo de esteiras do casco sozinho é pequeno demais para alcançar o orçamento de 33,33 ms com SDV. Sem shaders, o p95 também fica acima de 16,67 ms após descontar todo o tick. A próxima investigação deve considerar a propagação das esteiras no Wakes junto de outras etapas do tick e a amostragem da malha do oceano. [Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/wake-wave-batch-full-route-results.csv) · [Estimativa por quadro](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-wake-wave-batch-budget.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-wake-wave-batch-host.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-esteiras-em-lote-13dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-esteiras-em-lote-13dez.png)

### Amostragem antecipada dos LODs externos — 13/12/2026

A thread auxiliar calcula alturas e espuma para vértices dos anéis médio e distante que tiveram água e atividade no quadro anterior. A previsão é usada quando origem, espaçamento e tamanho da grade conferem. O cliente continua lendo o estado atual do mundo e aceita uma amostra pronta somente depois de verificar o espectro. Sem uma amostra pronta ou com entradas diferentes, o vértice segue o caminho escalar. As costuras, a iluminação e a sequência de emissão do oceano conservam as etapas originais. Os testes alternaram referências e variantes por seis idas e voltas completas de cada modo no cliente de distribuição.

A auditoria conferiu 180.973 pares de altura e espuma sem shaders e 126.609 com SDV, bit a bit. Durante os ensaios foram reaproveitadas 3.038.165 e 2.541.623 amostras, respectivamente. As execuções completaram 25 inversões e salvaram o mesmo casco inicial de 43,0 blocos³ em 86 células.

| Casco alagado | p95 da passagem do oceano (ms) | p95 de quadro sem tick (ms) | p95 / p99 de quadro (ms) |
| --- | ---: | ---: | ---: |
| Sem shaders | 15,96 → 15,21 | 23,99 → 23,48 | 35,14 / 43,51 → 33,79 / 39,48 |
| Com SDV | 14,82 → 14,57 | 29,68 → 30,08 | 41,63 / 48,22 → 41,56 / 46,69 |

[Resultados por percurso](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/outer-prepass-full-route-results.csv) · [Hashes e auditoria](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-outer-prepass-inputs.csv) · [Carga de fundo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-outer-prepass-host.csv) · [Print sem shaders](F:/SableSeas-OPT2-c0521d8/prints/casco-sem-shaders-lods-externos-13dez.png) · [Print com SDV](F:/SableSeas-OPT2-c0521d8/prints/casco-sdv-lods-externos-13dez.png)

### Repetir a captura contínua

Execute a partir do checkout do mod. O lançador copia o cenário congelado para o F e grava o print, o mundo e as séries no diretório da captura. Rode uma cena de cada vez e leia o p95 global e as 24 janelas de 5 s.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
$date = Get-Date -Format yyyyMMdd-HHmmss
& "$qa/run.ps1" -Run "phase-$date-coast" -Scene coast -Mode sodium -Production -Motion -TimingOnly -SampleSeconds 120 -HeapMiB 2304 -GradleHeapMiB 1600
& "$qa/run.ps1" -Run "phase-$date-flood-no-pack" -Scene ship-flood -Mode sodium -Production -Motion -TimingOnly -SampleSeconds 120 -HeapMiB 2304 -GradleHeapMiB 1600
& "$qa/run.ps1" -Run "phase-$date-flood" -Scene ship-flood -Mode sdv -Production -Motion -TimingOnly -SampleSeconds 120 -HeapMiB 2304 -GradleHeapMiB 1600
& "$qa/production-gates.ps1" -Run "phase-$date-coast","phase-$date-flood-no-pack" -TargetFps 60 -Seconds 120
& "$qa/production-gates.ps1" -Run "phase-$date-flood" -TargetFps 30 -Seconds 120
```

### Malha próxima, espuma e compilação do oceano — 14/12/2026

A base é o checkout local de `dd6dd09` com a preparação dos anéis externos deixada pelo chat anterior. O [patch de entrada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/incoming.patch) preserva essas diferenças de código. A remoção local de Aero Cam Sync permaneceu fora desta alteração. As duas capturas contínuas que ficaram sem relatório em 13/12 completaram 120 s e salvaram. O p95 foi 34,84 ms sem shaders e 43,38 ms com SDV, com 0/24 janelas aprovadas em cada modo. [Medições anteriores](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec13-outer-clean-results.csv)

O teste de 14/12 concentrou-se no casco de 86 células com 43,0 blocos³ e câmera em movimento. Cada cliente de distribuição usou uma cópia nova do mesmo mundo, seed -6593393238748402310, tempo limpo, meio-dia, HIGH, 854 × 480, 8 chunks de renderização e simulação, VSync desligado e heap máximo de 2.304 MiB. Ryzen 5 5600G, Radeon integrada, Java 21, Minecraft 1.21.1, NeoForge 21.1.244, Sodium 0.8.13, Iris 1.8.14-beta.1 e Super Duper Vanilla no modo SDV. O aquecimento de 35 s e a transição de 3 s precederam 60 s com 13 inversões, JFR profile e 12 janelas de 5 s. Percentis por posição arredondada para cima, janelas pelo instante central do quadro. Os orçamentos são 16,67 e 33,33 ms. Uma execução por combinação, em série. Na referência SDV o Gradle executou testes durante parte da coleta. A carga foi diferente e o ganho sobre essa linha não pode ser atribuído integralmente ao código.

1. A primeira variante usa uma fila auxiliar para calcular as ondas da malha próxima durante o início do quadro e a espuma ambiente do próximo tick durante a renderização. A fila não lê o mundo. A máscara anterior seleciona trabalho. O cliente verifica coordenadas, tempo, espectro, parâmetros e cobertura atual antes do uso. Um atraso ou uma entrada diferente preserva o caminho síncrono. O campo ainda aplica o amortecimento e o transporte a cada quadro. Sem pack, a projeção atual permite eliminar faces fora da câmera antes do recorte. A superfície continua completa para as consultas. Faces deformadas pelo casco e o passe adiado com pack ficam fora desse descarte.
2. O JFR classificou todas as ocorrências de `renderOcean` como interpretadas na referência, 3.014 sem pack e 1.869 com SDV. A rotina compartilhada `OceanSeam` substituiu os dois blocos que fechavam as bordas, reduzindo o método de 10.346 para 6.906 bytes de bytecode na comparação das variantes. A conferência isolada contra os dois trechos originais comparou 4.158.720 valores sem divergência em 1.912 combinações de raios, incluindo as luzes entre vértices. [Auditoria](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/seams.txt)

O build Java 21 passou com 434 testes em 79 suítes, sem falhas ou testes ignorados. Passaram também `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. O JAR de distribuição contém as mesmas 297 classes de produção do JAR de medição e exclui o capturador. [Build](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/final-build.log) · [Comparação dos JARs](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/jar-compare.txt)

| Casco alagado | Quadros | FPS médios | Quadro p50 / p95 / p99 (ms) | Tick cliente por quadro p95 (ms) | Tick servidor integrado p95 (ms) | Janelas |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Sem pack, base | 2887 | 48,12 | 18,618 / 29,052 / 33,603 | 9,198 | 24,997 | 0/12 |
| Sem pack, antecipação e descarte | 3458 | 57,63 | 15,58 / 23,749 / 30,279 | 8,053 | 25,769 | 0/12 |
| Sem pack, com bordas compartilhadas | 4458 | 74,3 | 11,748 / 19,432 / 23,316 | 7,218 | 23,744 | 0/12 |
| SDV, base com carga do Gradle | 1971 | 32,85 | 30,318 / 46,267 / 52,085 | 14,54 | 31,544 | 1/12 |
| SDV, antecipação | 2350 | 39,17 | 26,369 / 32,946 / 39,159 | 10,596 | 26,088 | 7/12 |
| SDV, com bordas compartilhadas | 2810 | 46,83 | 18,886 / 28,99 / 35,174 | 10,472 | 25,234 | 12/12 |

Com as bordas compartilhadas, o JFR registrou somente código compilado para o método principal, em [2.213 amostras sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/jit-sodium-modes.txt) e [1.592 com SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/jit-sdv-modes.txt). Sem pack, 35 dos 3.258 quadros sem tick e 1.081 dos 1.200 quadros com tick excederam o orçamento. Na amostragem Java do tick, 82 de 444 pilhas incluíram Wakes e 121 incluíram o mod. Essas categorias podem se sobrepor. O p95 de quadro após descontar o tick medido em cada quadro foi de 13,86 ms. A etapa de contato com o casco também continua visível no perfil. [Pilhas](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/jit-sodium.txt) · [Medições por janela](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/results.csv) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/inputs.csv)

O log do Sable registrou um pacote de movimento para sublevel inexistente em parte das execuções, inclusive na base. Os clientes completaram a rota e o salvamento. A conferência visual por prints em fases diferentes da onda não substitui a validação manual de contato, alagamento, iluminação ou bordas ao navegar. Não foram reexecutados os percursos de mar aberto e enseada, o servidor dedicado ou a matriz de múltiplos jogadores nesta rodada.

#### Confirmação sem JFR

| Modo | Quadros | FPS médios | p50 / p95 / p99 (ms) | Ticks integrados | p95 integrado (ms) | Janelas no orçamento |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [Sem shaders](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/final-sodium.csv) | 4.446 | 74,10 | 11,462 / 20,150 / 23,429 | 1.200 | 23,785 | 0/12 |
| [Super Duper Vanilla](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/final-sdv.csv) | 2.840 | 47,33 | 18,966 / 27,603 / 32,817 | 1.199 | 24,950 | 12/12 |

Na mesma rota de 60 s, SDV ficou no orçamento de 33,33 ms em todas as janelas nas duas capturas finais. Sem shaders, [1.193 dos 1.229 quadros lentos incluíram tick](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/final-sodium-ticks.txt). O p95 excedeu a meta em 3,48 ms. O p95 do tempo de tick do cliente por quadro foi de 7,74 ms sem pack e 9,42 ms com SDV. Priorizar os quadros que incluem tick, medindo entidades e Wakes em conjunto com o contato do casco. [Print sem shaders](F:/SableSeas-OPT2-c0521d8/phase-dec14-final-sodium/sample-end.png) · [Print SDV](F:/SableSeas-OPT2-c0521d8/phase-dec14-final-sdv/sample-end.png) · [Hashes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/final-inputs.csv)

O [JAR de distribuição](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/Toin-Pirate-Sable-Seas-0.0.5.jar) inclui a preparação dos anéis externos do checkout. O commit desta rodada deixa essa alteração anterior e o respectivo teste fora dele. A compilação independente do código do commit passou em [433 testes](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/dec14/index-build.log). As medições em jogo correspondem ao checkout completo.

#### Reproduzir no ambiente de QA do F

O lançador local utiliza o JAR de QA com as classes de produção e o capturador. Na raiz do projeto, use um nome novo por execução. Para ligar o JFR, troque `run-dec14-release.ps1` por `run-dec14.ps1`.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
$env:OPT2_VARIANT = 'dec14-jit'
foreach ($mode in 'sodium','sdv') {
    $name = "$(Get-Date -Format yyyyMMdd-HHmmss)-$mode"
    & "$qa/run-dec14-release.ps1" -Run "phase-dec14-$name" -Mode $mode
    & "$qa/dec14/stats.ps1" $name
}
```

### 14/12/2026 · Consulta de navios do Sable no `runClient`

Na versão 2.0.5 do Sable, os contêineres do servidor e do cliente sobrescrevem `getAllSubLevels`. A primeira classe consultada fornecia o método usado pelos dois lados. Ao invocá-lo na outra classe, a falha de reflexão levava a uma varredura da matriz de lotes. O tamanho padrão dessa matriz é 128 × 128. Agora cada classe tem seu próprio método em `ClassValue`. Cada chamada lê a lista atual, inclusive quando está vazia. A descoberta por campos continua disponível para versões sem o método público.

O cálculo de contato usa a pose capturada e a malha fechada do quadro atual. A thread do jogo continua responsável por consultar mundo, luz, bioma e velocidade da água. O cálculo das bordas precede a interpolação dos atributos. Para a malha próxima, a busca costeira reutiliza os dados dos chunks com a margem de uma coluna exigida pela interpolação. Outras mudanças evitam recortes fora do alcance do casco, descartam soluções de altura desnecessárias abaixo do repouso e reaproveitam as profundidades dos cantos alagados até o próximo pacote.

#### Medições com o Gradle

O lançador no F executou `runClient` com uma cópia do cenário `ship-flood`, 86 células internas e volume inicial 43. A rota movimenta uma câmera espectadora lateralmente. Não houve condução do navio. Usamos 854 × 480, HIGH, 8 chunks de renderização e simulação, VSync desligado, limite de 260 FPS, heap de 2.304 MiB, Sodium 0.8.13, Iris 1.8.14-beta.1 e Wakes 1.4.1. As capturas usaram 35 s de aquecimento e 60 s de medição. Cada janela de 5 s exige p95 de até 1/60 s sem pack ou 1/30 s com Super Duper Vanilla. Esse critério permite quedas isoladas. Os tempos abaixo estão em milissegundos.

| Captura | FPS médios | Mediana | p95 | p99 | Janelas aprovadas |
|---|---:|---:|---:|---:|---:|
| [Referência local sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/devbase-sodium.csv) | 76,85 | 11,441 | 18,483 | 22,806 | 0/12 |
| [Primeiro ensaio de contato paralelo](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/pair-sodium.csv) | 74,92 | 11,462 | 19,954 | 24,164 | 0/12 |
| [Antes de separar os métodos do Sable](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/mid-sodium.csv) | 80,63 | 10,968 | 17,972 | 23,471 | 1/12 |
| [Após a correção, sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/sides-sodium-windows.csv) | 92,85 | 9,656 | 15,354 | 18,582 | 12/12 |
| [Após a correção, SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/sides-sdv-windows.csv) | 54,37 | 16,914 | 24,569 | 29,927 | 12/12 |
| [Repetição final, sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/ocean-sodium-windows.csv) | 94,70 | 9,577 | 15,206 | 17,733 | 12/12 |
| [Repetição final, SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/ocean-sdv-windows.csv) | 57,52 | 15,593 | 23,458 | 27,270 | 12/12 |
| [Ajustes da sessão, referência sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/settingsbase-sodium.csv) | 67,77 | 12,695 | 21,589 | 27,222 | 0/12 |
| [Ajustes da sessão, sem pack](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/settings-sodium-windows.csv) | 85,82 | 10,424 | 16,680 | 19,184 | 7/12 |
| [Ajustes da sessão, SDV](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/settings-sdv-windows.csv) | 53,62 | 16,863 | 26,702 | 35,541 | 10/12 |

Na verificação final foram 5.682 quadros sem pack e 3.451 com SDV. As janelas mais lentas tiveram p95 de 16,6151 e 24,9609 ms, respectivamente. A margem sem pack foi de apenas 0,052 ms nessa janela. No minuto inteiro, 1,87% e 0,20% dos quadros ultrapassaram os respectivos limites. A auditoria usa o instante central de cada quadro e o tempo em nanossegundos antes do arredondamento. [Medições por captura](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/official.csv) · [Imagem final sem pack](F:/SableSeas-OPT2-c0521d8/phase-dec14-ocean-sodium/sample-end.png) · [Imagem final com SDV](F:/SableSeas-OPT2-c0521d8/phase-dec14-ocean-sdv/sample-end.png).

A rota de referência força altura 5. O ensaio adicional reproduz os nove comandos observados no log do jogador. Altura 3, nitidez 2, distância 2, aleatoriedade 3, opacidade da espuma 2, gatilho de tempestade 0,5, quantidade e separação das cristas 3 e concentração 0,1. Na sessão original o VSync estava ligado. Os arquivos e as opções do jogador ficaram intactos. A [variante descartada](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/surf-sodium.csv) agrupava as consultas de compartimentos, estendia a leitura costeira à malha média e mudava a etapa da espuma de tempestade. Ela mediu 86,35 FPS, p95 de 16,882 ms e 5/12 janelas sem pack com os nove ajustes. A versão mantida preserva o cálculo anterior dessas etapas.

Os logs ainda registram mensagens do Sable sobre movimento de subnível inexistente, inclusive na referência anterior à correção. As capturas completaram a rota e o salvamento. [Imagem sem pack](F:/SableSeas-OPT2-c0521d8/phase-dec14-sides-sodium/sample-end.png) · [Imagem com SDV](F:/SableSeas-OPT2-c0521d8/phase-dec14-sides-sdv/sample-end.png) · [Configuração da sessão com SDV](F:/SableSeas-OPT2-c0521d8/phase-dec14-settings-sdv/gradle.log).

O [build do diretório de trabalho](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/final-build.log) passou nos 437 testes e nas verificações `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. O [build do índice isolado](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/index-test.log) passou nos 436 testes disponíveis e nas mesmas verificações. As medições de FPS incluem o pré-cálculo das malhas externas que já estava no diretório, separado do commit desta etapa. O [JAR do diretório](F:/SableSeas-OPT2-c0521d8/_qa/frame-phases/pace/Toin-Pirate-Sable-Seas-0.0.5.jar) não inclui o capturador de QA.

Para repetir, use um nome novo na raiz do projeto. O arquivo `run-pace.ps1` aplica os nove comandos na cópia do mundo e `run.ps1` usa a altura de referência.

```powershell
$qa = 'F:/SableSeas-OPT2-c0521d8/_qa/frame-phases'
foreach ($mode in 'sodium','sdv') {
    $name = "$(Get-Date -Format yyyyMMdd-HHmmss)-$mode"
    & "$qa/run.ps1" -Scene ship-flood -Run "phase-dec14-$name" -Mode $mode -Production -Motion -TimingOnly -SampleSeconds 60 -HeapMiB 2304 -GradleHeapMiB 1600
    & "$qa/pace/stats.ps1" $name
    & "$qa/pace/verify.ps1" $name
}
```
