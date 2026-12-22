# Handoff da otimização do Sable Seas

Atualizado em 28/11/2026, horário de Brasília. O objetivo continua aberto. A última revisão de código verificada é `3f150d2`, na branch `codex/m8-flooding`.

## Objetivo e critério de verificação

O usuário confirmou que **50–60 FPS estáveis sem shader pack e 30 FPS estáveis com shader pack são pisos**. FPS acima deles é desejável. Nas medições, use p95 de tempo de quadro de até **20 ms para 50 FPS**, **16,67 ms para 60 FPS** e **33,33 ms para 30 FPS**. Registre também p99, mediana, FPS médio e ticks do servidor. Confirme os pisos em execuções repetidas e em cenários representativos com a qualidade, os efeitos e a simulação pretendidos. Uma média acima do piso com p95 acima do orçamento deixa a meta aberta.

## Onde o trabalho parou

O ambiente medido usa Minecraft 1.21.1, NeoForge 21.1.244, Java 21, Ryzen 5 5600G com Radeon integrada e 16 GB de RAM. As capturas comparáveis usam HIGH, 854 × 480, 8 chunks de renderização e simulação, câmera fixa, clima limpo e cópias dos mundos. A janela de 35 s começa após 35 s de aquecimento e 3 s de transição.

Os últimos pares completos de cadência, com o código de `3f150d2` na coluna “depois”, foram:

| Cena | FPS médio antes → depois | p95 antes → depois | p99 depois |
| --- | ---: | ---: | ---: |
| Enseada sem shader pack | 36,54 → 39,91 | 37,27 → 35,55 ms | 41,52 ms |
| Casco de 86 células com 43,0 blocos³, Iris + Super Duper Vanilla | 15,60 → 17,97 | 83,68 → 81,98 ms | 111,43 ms |

São pares com uma execução por versão, com variação de carga e fase das ondas. A rodada anterior também registrou 31,14 FPS médios e p95 de 43,74 ms na enseada com SDV. O casco alagado com SDV segue como a cena mais lenta medida.

- `bddeb04` reduziu o custo da espuma, da busca costeira e do recorte da água embarcada.
- `b90b79b` eliminou trabalho desnecessário nas alturas escalares e corrigiu o erro `Not building!` no renderizador sem Sodium e Iris.
- `a689b57` reaproveitou a fila e o conjunto de visitados da busca de margens. Manteve paridade em 20 mil casos sintéticos. Um protótipo de leitura de chunks em `OceanEnvironment.computeChunkFactors` saiu após a piora do p95 na variante combinada.
- `3f150d2` fez oclusão e alagamento compartilharem um mapa por nível lógico e casco. Reaproveita o mapa, a máscara da crista e a grade de alagamento se a geometria de um casco pequeno for idêntica. A alocação do servidor no perfil caiu de 45,77 para 38,29 MB/s. Os **417 testes Java** e três verificações gráficas passaram. Num mundo copiado, retirar e recolocar um bloco de parede atualizou o mapa e conservou 43,0 blocos³ com a entrada temporariamente zerada para o teste.

As mudanças de desempenho estão em commits locais. Antes de editar, execute `git status --short --branch` e `git log -7 --oneline`. A remoção de `run/mods/aero_cam_sync-1.4.0.jar` já estava no checkout e ficou fora dos commits. A branch também contém trabalho de outros chats. Preserve essas alterações e os mundos originais.

## Diagnóstico em execução

O próximo ensaio já foi iniciado em `E:/SableSeas-OPT2-3f150d2`. Às 18h03, `stock-sdv-flood` havia concluído com **18,34 FPS médios, p95 de 69,69 ms e 642 quadros**, e `skip-sdv-flood` estava iniciando o cliente. A sessão local `88193` tem quatro capturas sequenciais:

1. `stock-sdv-flood` com o renderizador completo.
2. `skip-sdv-flood` com o estágio de renderização do oceano desviado.
3. `stock-coast` com o renderizador completo.
4. `skip-coast` com o mesmo desvio.

Confira cada `gradle.log` nessa pasta por `OPT2_DONE` e `BUILD SUCCESSFUL` antes de usar seus CSVs. Se a sessão ainda estiver viva, acompanhe os logs. Se tiver terminado com falha, leia o erro e retome só os cenários faltantes com nomes novos.

O desvio existe exclusivamente na cópia de fontes `build/opt2/ocean-baseline`, selecionada por `-Baseline` nos scripts locais. Ele pula todo o estágio de oceano depois de limpar o snapshot do quadro. Isso afeta o desenho e os efeitos que dependem desse snapshot. Use a diferença para dimensionar o custo do estágio nessa cena. Valide o piso sempre com o renderizador completo. As fontes de produção para as próximas tentativas continuam em `src/main/java`.

## Próximos passos, em ordem

1. **Fechar o diagnóstico.** Compare `stock` e `skip` separadamente para cada cena. Se o desvio deixar muita folga, priorize a preparação e o envio de geometria do oceano. Se o p95 continuar além do piso, perfile também os caminhos fora desse estágio antes de investir em ajustes pequenos.
2. **Isolar o trabalho por quadro.** No último perfil alagado, `OceanRenderer.onRenderLevelStage` apareceu em 920 de 1.830 amostras inclusivas da renderização, `OceanEnvironment.getWaveFactor` em 152 e `HullWaveContact.stamp` em 105. O p95 do trecho GPU medido dentro de `GameRenderer.render` foi 16,40 ms. Comece pelo custo de CPU. Três candidatos ainda sem alteração de produção:
   - Em [OceanRenderer.java](src/main/java/com/toin/piratesableseas/client/OceanRenderer.java), testar reaproveitar por quadro a consulta de chunk carregado e de colisão para as três malhas. Preserve a leitura do fluido armazenado que permite espuma e ondas sob um casco seco. Esse caminho é distinto do protótipo descartado em `computeChunkFactors`.
   - Em [HullWaveContact.java](src/main/java/com/toin/piratesableseas/client/HullWaveContact.java) e [RenderedOceanSurface.java](src/main/java/com/toin/piratesableseas/client/RenderedOceanSurface.java), medir o custo de interpolar a mesma face e calcular distância e deformação em pontos sobrepostos. Preserve a precedência da superfície mais próxima, os empates, os limites das três malhas e a altura incidente usada pelo escoamento.
   - Se o envio da malha dominar sem pack, testar rejeição conservadora de quads fora da câmera antes de enviar vértices. Mantenha o snapshot completo para casco e efeitos. Cubra bordas de tela, espuma elevada, casco inclinado e os três LODs antes de manter a alteração.
3. **Repetir a cadência com o renderizador completo.** Inclua enseada e mar aberto sem pack, enseada e casco alagado com SDV, variação de câmera e quantidade de navios. Comece com os mesmos 43,0 blocos³ do casco e depois cubra também o casco cheio. Use as janelas de perfil para localizar custos e as janelas de cadência para decidir se os pisos foram atingidos. Depois, amplie para as rotas e a matriz de multiplayer registradas no relatório.

## Loop usado para cada otimização

1. Revalidar branch, alterações locais e último resultado bruto. Escolher um custo observado em JFR ou em um contador específico.
2. Capturar a linha de base verificando os hashes de mundo, opções, configurações, mods e pack. Usar a mesma cena, qualidade, volume, câmera, aquecimento e duração nos dois lados. Rodar os clientes de medição em série.
3. Fazer uma mudança isolada. Rodar `compileJava` e `test` com Java 21. Para renderização, rodar `sdvMarineCheck`, `vanillaMarineFogCheck` e `shipWindowCheck`. Para estado do casco, verificar abertura, reparo, conservação e invalidação em uma cópia do mundo.
4. Comparar mediana/p95/p99 de quadros e ticks, contagem de amostras, alocação e CPU/GPU quando instrumentados. Separar efeitos de instrumentação, carga da máquina e variação da cena. Se a cadência piorar ou o efeito visual mudar, isolar a causa e reverter apenas a alteração experimental se ela for a responsável.
5. Registrar resultado, limitações e próximos passos nas notas e no índice. Fazer commit só dos arquivos da rodada. Trabalhar diretamente, sem subagentes. Depois de três falhas equivalentes, reavaliar a abordagem a partir dos logs.

## Comandos para retomar

Na raiz do projeto, com PowerShell 7:

```powershell
$env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot'
$env:SABLE_OPT2_HULL_RUNS = 'E:/SableSeas-OPT2-3f150d2'
./build/opt2/ocean-stats.ps1 stock-sdv-flood
./build/opt2/ocean-stats.ps1 skip-sdv-flood
./build/opt2/ocean-stats.ps1 stock-coast
./build/opt2/ocean-stats.ps1 skip-coast
```

Se faltar a captura alagada com desvio, reproduza-a após a sessão atual terminar com `./build/opt2/ocean-run.ps1 -Run skip-sdv-flood-r2 -Scene ship-flood -Mode sdv -Baseline -TimingOnly -SkipOceanStage`. Para a variante completa, tire `-SkipOceanStage` e atribua outro nome. Para a enseada, troque a cena por `coast` e use `-Mode sodium`.

Os scripts e as fontes sob `build/opt2` são locais e ficam fora do Git. Se receber só a branch, use os scripts versionados em [tools/performance/opt2](tools/performance/opt2). Para cenas alagadas, reserve espaço para cada cópia de mundo e seus mods. O volume `C:` tinha cerca de 0,5 GB livres no momento do handoff e motivou o uso de `E:` para as capturas.

```powershell
./tools/performance/opt2/run.ps1 -Run novo-casco -Scene ship-flood -Mode sdv -TimingOnly
./tools/performance/opt2/stats.ps1 novo-casco
./gradlew.bat compileJava --no-daemon
./gradlew.bat test --no-daemon
./gradlew.bat -I tools/verify-sdv-marine.gradle -I tools/verify-vanilla-marine-fog.gradle -I tools/verify-ship-window.gradle sdvMarineCheck vanillaMarineFogCheck shipWindowCheck --no-daemon
```

Leia [CONTEXT.md](CONTEXT.md) e [AGENTS.md](AGENTS.md) para as regras do projeto. Os números completos, as diferenças de cada rodada e os cenários pendentes estão em [OPT2_performance.md](docs/notes/OPT2_performance.md), [PROGRESS.md](PROGRESS.md) e [PROGRESSO_DOS_CHATS.md](PROGRESSO_DOS_CHATS.md). As capturas anteriores dos mapas do casco estão em `E:/SableSeas-OPT2-a689b57`.
