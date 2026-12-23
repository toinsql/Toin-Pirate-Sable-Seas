# Sable Seas — contexto para agentes

Sable Seas é um mod Minecraft Java 1.21.1 para NeoForge 21.1.244, com Java 21. O ID do mod é `sableseas` e o pacote base é `com.toin.piratesableseas`. O mod renderiza ondas Gerstner e usa a mesma superfície para a física de jogadores, barcos e navios. Sable fornece os *sublevels* móveis usados por Create Aeronautics. O Gradle usa os JARs locais de `run/mods` como dependências de compilação.

## Por onde começar

1. Leia [AGENTS.md](AGENTS.md) e os arquivos citados no pedido. Confira `git status --short --branch`, a ponta do checkout e os padrões no código antes de editar. O checkout de um chat pode ter commits que a `main` ainda não recebeu.
2. Consulte [PROGRESSO_DOS_CHATS.md](PROGRESSO_DOS_CHATS.md) para decisões do usuário, estado por sistema e links para as conversas. Use [PROGRESS.md](PROGRESS.md) para o histórico técnico e [docs/notes](docs/notes) para resultados e roteiros de QA.
3. O [roadmap M0–M18 e OPT1/OPT2](ROADMAP_PROMPTS_M1_M8.md) está encerrado como ciclo de planejamento e permanece como histórico. Para novas tarefas, use o [Roadmap 2 — M19+ (Casco Realista)](ROADMAP_PROMPTS_M19_PLUS.md). Os testes pendentes, as metas de FPS e a cobertura ainda sem evidência do primeiro ciclo continuam registrados no índice.

## Onde mexer

Os caminhos Java abaixo são relativos a `src/main/java/com/toin/piratesableseas/`.

| Sistema | Entradas |
| --- | --- |
| Onda, costa, espuma e correntes | `ocean/GerstnerOcean.java`, `ocean/OceanEnvironment.java`, `ocean/CoastalWaveField.java`, `client/OceanRenderer.java`, `mixin/client/LevelWaveMixin.java` |
| Física e integração Sable | `compat/aeronautics/SableSubLevelHandler.java` e mixins de jogadores, entidades e barcos |
| Âncora, cabrestante, Steel Rope e guias | `anchor/AnchorBlockEntity.java`, `anchor/SteelRopeHolderBehavior.java`, `item/SteelRopeItem.java`, `client/CapstanAnimation.java`, `network/Capstan*Payload.java` e [fontes Blockbench](tools/blockbench/README.md) |
| Casco, empuxo, lava e vento local | `hull/NavalPhysics.java`, `hull/HullShape.java`, `hull/Hydrostatics.java`, `hull/NavalParts.java`, `navigation/WindZones.java`, `navigation/WinchControl.java`, `client/DeckCinema.java` e [guia](docs/notes/CASCO.md) |
| Oclusão, interior seco e vidro | `hull/HullInteriorManager.java`, `hull/HullInteriorQuery.java`, `client/HullWaveContact.java`, `client/MarineViewRenderer.java`, `client/SdvMarineView.java`, `client/ShipWindowViewRenderer.java` |
| Alagamento, peso e renderização interna | `flood/FloodGrid.java`, `flood/ShipFloodManager.java`, `flood/FloodBuoyancyMath.java`, `flood/FloodSavedData.java`, `network/FloodSyncPayload.java`, `client/FloodRenderer.java` |
| Configuração, comandos e recursos | `SableSeasConfig.java`, `ocean/OceanConfig.java`, `command/`, `src/main/resources/sableseas.mixins.json` e `src/main/resources/assets/sableseas/` a partir da raiz |

## Invariantes e decisões

- Preserve a paridade da altura de onda entre `OceanRenderer`, `GerstnerOcean` e `LevelWaveMixin`. No contato M8, a deformação local da crista é visual. Flutuação, entrada de água e impacto leem a onda incidente original. Preserve a oclusão física finita e use a altura local da amurada.
- Reuse os arrays pré-alocados e mantenha os loops de vértices sem alocações. Respeite os limites e a expiração dos caches em `OceanEnvironment`. Compare o mesmo cenário, qualidade e estado dos chunks ao medir desempenho. Registre mediana e p95, além de FPS médio.
- Siga o padrão de integração do ponto que você alterar. `SableSubLevelHandler` usa reflexão para vários caminhos opcionais e mantém fallback seguro quando a integração falha. A corda e outros pontos também usam APIs diretas disponíveis no build. Evite carregar classes exclusivas do cliente no servidor dedicado.
- O M7 cuida da visão marinha abaixo do nível médio do mar em interiores ocluídos. O pass independente do M8 atende à janela visível e desobstruída até 20 blocos, com a câmera no nível médio ou acima dele. Mantenha a separação dos passes, a cor por bioma e a restauração do estado gráfico. O experimento de névoa distante foi revertido a pedido do usuário.
- O servidor é a autoridade sobre o volume alagado. Vedar ou reparar corta a entrada e preserva a água acumulada. O balde de madeira carrega o volume exato retirado. O peso atua no centro da água acumulada. Antes do M19, a reserva de empuxo diminuía acima de 65% de enchimento; apenas a integração física M19.5 poderá substituir essa heurística pela contabilidade de deslocamento/massa de água testada no novo roadmap.
- A costa usa a onda ambiente, a espuma junto à margem e a corrente de retorno em margem baixa. O usuário retirou a onda costeira adicional do M18.

## Implementação e verificação

- Faça a menor alteração que resolva o pedido. Preserve estilo, comentários e trabalho alheio. Prefira helpers estáticos para matemática pura e amplie os testes JUnit 5 de `src/test/java` quando houver uma regressão específica a cobrir ou o pedido exigir.
- No PowerShell, a instalação usada nas verificações foi `C:/Program Files/Eclipse Adoptium/jdk-21.0.12.101-hotspot`. Aponte `JAVA_HOME` para um JDK 21 disponível e execute `./gradlew compileJava --no-daemon`. Use `./gradlew test --no-daemon` para mudanças de lógica ou testes. Para render, consulte os harnesses `tools/verify-*.gradle` e as [notas OPT2](docs/notes/OPT2_performance.md). Para exportar, use `./gradlew build --no-daemon`; o JAR sai em `build/libs`.
- Registre testes Java, harnesses gráficos, observação em jogo e multiplayer conforme o que foi efetivamente executado. Para testes em mundo existente, prefira uma cópia isolada. Ao esbarrar três vezes na mesma falha, reavalie a abordagem e relate as evidências se o bloqueio persistir.
- Atualize o índice de chats e as notas afetadas no mesmo conjunto de mudanças. Faça um commit descritivo apenas dos seus arquivos, quando permitido. Preserve alterações locais alheias, como a remoção de `run/mods/aero_cam_sync-1.4.0.jar` observada no checkout de M8. No relatório final, inclua status, arquivos, verificações e pendências.
