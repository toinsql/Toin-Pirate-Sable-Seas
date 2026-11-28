# Sable Seas – Roadmap de Prompts (M0 … M18)

O usuário encerrou este roadmap como ciclo de planejamento em 28/11/2026. Consulte [CONTEXT.md](CONTEXT.md) para navegar pelo código e o [índice dos chats](PROGRESSO_DOS_CHATS.md) para o estado real, a cobertura de QA, as metas pendentes de OPT2 e a discussão de Casco Realista.

## Atualização de progresso após uma tarefa

Depois de cada subtarefa, peça a atualização abaixo no mesmo chat. Ao acrescentar, remover ou reorganizar tarefas, atualize também a sequência neste prompt e as tabelas de ordem e de chats. Atualize o escopo de OPT2 com os novos sistemas e mantenha OPT2 como a última tarefa, depois de todos os outros marcos. Para tarefas opcionais ignoradas, registre a decisão e siga para a próxima aplicável.

```text
TASK: Update PROGRESS.md and PROGRESSO_DOS_CHATS.md based on what we just did. Do not change any code.

1. Add one line to "Done" with the prompt ID, a few words about the completed work, and the main files created or changed. If the task was partial or skipped, record that honestly instead of claiming it was completed.
2. Rewrite "Current state" to reflect the project now; replace the old text rather than appending. Use available evidence and do not assume unverified behavior.
3. Update "Known problems": remove what was fixed, add anything still failing or skipped, and identify tests or manual checks that were not run or did not pass. Write "none" if empty.
4. Keep "Next step" aligned with the user's current plan and the latest verified state. Record incomplete checks and any decision to skip an optional task. Use this roadmap's dependency order when resuming one of its tasks.
5. Keep new handoff summaries under 40 lines and preserve historical evidence.
6. Update the linked chat entry in PROGRESSO_DOS_CHATS.md. Record the date, branch, verification and remaining work. Keep other chats' contributions.
```

Cada bloco de tarefa é independente: selecione o modelo e effort do título e cole P0 seguido da tarefa. Execute uma subtarefa por vez. As escolhas são estimativas, sem garantia de custo ou qualidade; disponibilidade e franquia dependem da conta. Ciclos são instruções no prompt, não repetição automática. Use Goal apenas se disponível e necessário para um trabalho longo e incerto, com orçamento definido.

**Perfil ChatGPT Plus:** priorize um agente e o menor effort indicado. Subagentes consomem recursos adicionais; use-os apenas quando a tarefa pedir explicitamente ou quando você autorizar uma investigação independente necessária. Os títulos são recomendações, não promessa de consumo: limites, modelos e ferramentas disponíveis variam. Se faltar um modelo, use outro disponível e relate a troca. Escale para GPT-6.1 Sol High somente se o modelo inicial não conseguir resolver um problema complexo comprovado, como paridade, concorrência ou integração, usando as evidências e verificações já obtidas; não há garantia de que a alternativa escolhida consumirá menos franquia.

Confira o código e os commits antes de cada tarefa: o roadmap é histórico e várias funcionalidades podem existir. Se os critérios já estiverem satisfeitos, apresente evidências e não reimplemente. Relate conflitos relevantes entre prompt e código. Investigações só produzem os relatórios solicitados. Faça commit das suas alterações quando permitido, sem incluir alterações anteriores do usuário.

## Ordem dos chats e tarefas

Use esta tabela como sequência de conversas. Cada linha é um chat novo; faça as tarefas listadas na ordem e só avance depois de verificar e registrar as alterações da tarefa anterior. As dependências ainda valem mesmo se você reorganizar a ordem. Se uma sessão ficar longa, abra outro chat na fronteira entre subtarefas concluídas e leve o último commit, relatórios e pendências.

| Chat | Tarefas neste chat (nesta ordem) | Pré-requisitos / observações |
|---|---|---|
| **1 — Base do oceano** | M0.1 → M0.2 → M2.1 → M2.2 → M2.3 → M2.4 | M0 é independente. M2.4 fecha a configuração antes de seguir. |
| **2 — Ondas e costa** | M10.1 → M10.2 → M10.3 → M10.4 → M1.1 → M1.2 → M1.3 → M1.4 → M12.1 → M12.2 → M12.3 → M12.4 | M1 antes de M12. M10 é independente e prepara M11. |
| **3 — Espuma e renderização** | M3.1 → M3.2 → M3.3 → M3.4 → M11.1 → M11.2 → M11.3 → M11.4 → M13.1 → M13.2 → M13.3 → M13.4 → M14.1 → M14.2 → M14.3 → M14.4 → M14.5 | M3, M11 e M13 precedem M14. M3.1 é pesquisa sem edição de código. |
| **4 — Cor, textura e dinâmica das ondas** | M9.1 → M9.2 → M15.1 → M16.1 → M16.2 | M16.1 precede sua integração M16.2. As demais são independentes. |
| **5 — Barcos e correntes** | M4.1 → M4.2 → M4.3 → M5.1 → M5.2 → M5.3 → M5.4 → M5.5 → M5.6 | M5.1 e M5.2 antes de integrar correntes. M5.6 é opcional. |
| **6 — Refração costeira** | M17.1 | M1 e M12 são recomendados; independente dos marcos de casco. |
| **7 — Ondas costeiras e retorno ao mar** | M18.1 → M18.2 → M18.3 → M18.4 | Após M1, M12, M14 e M17; M5 prepara a integração com correntes. |
| **8 — Otimização intermediária** | OPT1 | Após M18 e antes de M6; registre medições e limitações. |
| **9 — Âncora e corda de aço** | M6.1 → M6.0 → M6.2 → M6.3 → M6.4 → M6.5 → M6.6 → M6.7 | M6.1 prepara o registro; M6.0 pesquisa a integração antes do código dependente. M6.5–M6.7 exigem revisão cuidadosa da integração Sable. |
| **10 — Oclusão do casco** | M7.1 → M7.2 → M7.3 → M7.4 → M7.5 → M7.6 → M7.7 → M7.8 → M7.9 | M7.8 é opcional; faça apenas se o culling de CPU deixar bordas visíveis. |
| **11 — Alagamento do casco** | M8.1 → M8.2 → M8.3 → M8.4 → M8.5 → M8.6 → M8.7 → M8.8 → M8.9 | Requer M7 e M6.1. Por ser um fluxo integrado complexo, mantenha um chat próprio para este marco. |
| **12 — Otimização suprema** | OPT2 | Sempre por último, depois de todos os marcos atuais e futuros. |

Dentro de cada chat, continue na mesma conversa para corrigir uma subtarefa. Ao trocar de modelo ou retomar depois de uma interrupção, passe um resumo curto e peça para conferir o estado atual no código e no Git. Se Luna não concluir em até três ciclos, encaminhe erros e evidências para Terra; use Sol para dificuldades de arquitetura ou paridade.

Estas indicações seguem a orientação geral de [seleção de modelos](https://developers.openai.com/api/docs/guides/model-selection). [Subagentes](https://developers.openai.com/api/docs/guides/responses-multi-agent) podem aumentar o consumo e ajudam mais em investigações independentes. Preços da API não equivalem diretamente à franquia do Plus; avalie consumo e resultados no seu uso.

## Ordem recomendada e dependências

A ordem abaixo foi organizada em fases progressivas. As tarefas visuais e espaciais (M0, M2, M10, M9, M1, M12, M3, M11, M13, M14, M15, M16, M17) foram priorizadas no início; confirme as dependências e o estado atual antes de executar.

| Ordem | Meta | Depende de | Observação |
|---|---|---|---|
| **0** | **M0** 🐛 Fix: Espuma de navio em terra | – | **Pode ser feito imediatamente!** Corrige navios Sable gerando esteiras e borrifos em terra firme ou no ar (`SableClientWakeHelper` e `SableSubLevelHandler`). |
| **1** | **M2** Config de qualidade | – | Cria `SableSeasConfig`; fornece a base de configurações para os demais |
| **2** | **M10** Ondas pontudas seletivas | – | **Pode ser feita a qualquer momento!** Mexe só em `GerstnerOcean`/`WaveOctave` mantendo paridade física/render |
| **3** | **M1** Calmaria só no bloco da ilha | M2.1 (opcional) | Mexe só em `OceanEnvironment` (micro-escala: ondas diminuem perto da praia) |
| **4** | **M12** Amortecimento de lagos, baías e estreitos | M1 (recomendado) | Raycast 4 direções (até 500m) em `OceanEnvironment`; amortece ondas em baías (25-80%), estreitos (50%) e lagos (95%) |
| **5** | **M3** Espuma à distância | M2 | Espuma analítica nos anéis 1 e 2 do `OceanRenderer` + shader |
| **6** | **M11** Espuma de tempestade (>2.5x) | M3, M10 (recomendado) | Feita após M3 e M10; whitecaps concentrados **nas ondas mais pontudas e maiores** |
| **7** | **M13** 🐛 Fix: Renderização de face única na onda | M3, M11 | Elimina visão simultânea dos dois lados do mesh (culling estrito de renderQuadBottom acima d'água + opacidade de face frontal em ângulo rasante) |
| **8** | **M14** Espuma avançada, cáusticas e whitecaps | M3, M11, M13 | Camadas dinâmicas usando as texturas de FoamTextures (cáusticas pós-onda, carneirinhos estocásticos e cristas agudas) |
| **9** | **M9** Transição de cor de biomas | – | **Pode ser feita a qualquer momento!** Mexe só em `OceanRenderer` |
| **10** | **M15** Textura d'água animada e direcionada | – | Animação do fluxo da textura d'água vanilla na direção da onda (apenas no anel de alta qualidade Ring 0) |
| **11** | **M16** Ressaca e empurrão dinâmico de ondas grandes | – | Puxa o jogador no sentido inverso quando uma onda grande está vindo (ressaca) e empurra pra frente após passar a crista |
| **12** | **M4** Tilt do barco vanilla | – | `BoatWaveMixin` / `BoatRenderMixin` (mantém inclinação suave no ar) |
| **13** | **M5** Correntes marítimas | M2.1 | Campo determinístico que afeta jogadores, barcos e navios Sable |
| **14** | **M17** Refração costeira de ondas em direção à praia (raio 35m) | M1, M12 (recomendado) | Ondas a menos de 35m de terra firme viram em direção à costa para levar jogadores, barcos e náufragos à praia |
| **15** | **M18** Ondas costeiras, espuma e corrente de retorno | M1, M12, M14, M17; M5 recomendado | Ondas junto à terra, com comportamento distinto para costa baixa e parede alta. |
| **16** | **OPT1** Otimização intermediária | M18 | Medir e otimizar o estado anterior à integração de âncora e casco. |
| **17** | **M6** Âncoras + corda de aço | M5 (opcional) | Bloco/item usando a mecânica do `rope_coupling` do Create: Simulated |
| **18** | **M7** 🔴 Oclusão de água no casco | – | Base do M8; culling da água dentro do casco oco de navios Sable |
| **19** | **M8** 🔴 Alagamento + balde | M6.1, M7 | Simulação de água fina entrando no casco + mecânica de balde |
| **20** | **OPT2** Otimização suprema | Todos os marcos aplicáveis | Última tarefa do projeto; revisar o escopo quando surgirem novos marcos. |

## Estado do projeto

As descrições e caminhos são hipóteses históricas. Consulte CONTEXT.md, as regras em vigor e o código atual antes de alterar qualquer coisa.

---

## P0 – Preâmbulo (cole no INÍCIO de TODO prompt)

O `CONTEXT.md` já contém o contexto estável do projeto e suas regras gerais. Mantenha-o atualizado e disponível no workspace; não duplique seu conteúdo aqui. Cole este P0 antes de cada tarefa para direcionar a leitura do contexto e aplicar as regras ao escopo específico.

```text
Read `CONTEXT.md` and follow its project rules, invariants, verification commands, stop condition, and final report format. Then read every file named in this task and inspect current code/API patterns before editing; treat paths, line numbers, and assumptions in this historical roadmap as leads to verify, not facts.

Implement only this task's smallest necessary change. Preserve unrelated user work. Follow its verification instructions and report what actually ran, including blockers; do not claim manual QA you did not perform. Commit only your own changes when permitted. If this prompt conflicts with `CONTEXT.md` or current code, preserve project invariants and explain the conflict before making a risky change.
```

---

# M0 – 🐛 Fix: Navios gerando esteiras e espuma em terra firme

**Problema:** Atualmente, navios do Sable (`SableClientWakeHelper.java` e `SableSubLevelHandler.java`) calculam a altura da água através de `GerstnerOcean.getVisualSurfaceHeight(worldPos.x, worldPos.z, ...)`. Como a função matemática de onda do Gerstner existe de forma contínua em qualquer coordenada `(X, Z)` do mundo, um navio ou veículo que se move sobre terra firme (grama, areia, pedra) na altura do nível do mar (Y=64) detecta `deltaY = worldPos.y - waveY` entre -2.0 e 1.8, gerando esteiras no chão, borrifos de proa e sons de água (`GENERIC_SPLASH`) em terra seca.
**Objetivo:** Garantir que esteiras, partículas de borrifo de proa, splash ao cair e sons de impacto ocorram **estritamente quando houver água real ou oceano** na posição.

### M0.1 – Filtro de presença de água no cliente (`SableClientWakeHelper`) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M0.1: Prevent ship wake trails and bow splash clouds from appearing on dry land.

Files to read:
- src/main/java/com/toin/piratesableseas/compat/aeronautics/SableClientWakeHelper.java (around lines 220-310: cachedHullBlocks loop, touchingBlocks, deltaY check, generateFallbackPerimeter, spawnBowSplashClouds).
- src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java (getWaveFactor).

Context:
Currently, SableClientWakeHelper checks `deltaY = worldPos.y - waveY` where waveY is GerstnerOcean.getVisualSurfaceHeight. But GerstnerOcean is a mathematical formula that returns heights across the entire world, even over dry mountains, plains, or deserts! When a ship moves on land around Y=64, deltaY falls within [-2.0, 1.8], causing hull blocks to register into touchingBlocks, emitting bow splash particles and wake trails across grass and sand.

Do:
1. In SableClientWakeHelper.java, inside the cachedHullBlocks loop:
   Before adding a block to touchingBlocks and currentWaterlinePositions, verify that the column actually contains ocean water:
   - Check `float factor = OceanEnvironment.getWaveFactor(level, worldPos.x, worldPos.z);`
   - If `factor <= 0.02f`, also check if the block or fluid at that position is water:
     `BlockPos fluidPos = BlockPos.containing(worldPos.x, waveY, worldPos.z);`
     `boolean hasWater = level.getFluidState(fluidPos).is(FluidTags.WATER) || level.getFluidState(BlockPos.containing(worldPos)).is(FluidTags.WATER);`
   - If `factor <= 0.02f && !hasWater`, SKIP this block (do not add to touchingBlocks or currentWaterlinePositions).
2. In the fallback branch (generateFallbackPerimeter):
   Apply the same check: if `OceanEnvironment.getWaveFactor(level, pt.x, pt.z) <= 0.02f` and neither `level.getFluidState(BlockPos.containing(pt.x, waveY, pt.z)).is(FluidTags.WATER)` nor the fluid at `BlockPos.containing(pt)` is water, skip adding to fallbackWaterline.
3. In spawnBowSplashClouds:
   Ensure splash particles only spawn if the position is actually over water: verify `OceanEnvironment.getWaveFactor(level, pos.x, pos.z) > 0.02f || level.getFluidState(BlockPos.containing(pos.x, pos.y, pos.z)).is(FluidTags.WATER)`.
4. Keep all existing reflection, performance optimizations, and pre-allocated/zero-allocation patterns untouched.

Run ./gradlew compileJava --no-daemon and report.
```

### M0.2 – Filtro de água no servidor e sons de impacto (`SableSubLevelHandler`) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M0.2: Prevent ship impact splash sounds and drop splashes from triggering on dry land, and add manual QA checklist.

Files to read:
- src/main/java/com/toin/piratesableseas/compat/aeronautics/SableSubLevelHandler.java (isNearWater, spawnDropSplash, spawnBowSplash, simulateSubLevelHydrodynamics).
- src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java (getWaveFactor).

Context:
In SableSubLevelHandler, `isNearWater` currently only checks vertical Y coordinates (`pos.y` within +/-50 blocks of seaLevel). When an airship or land vehicle moves on dry ground, `spawnDropSplash` or `spawnBowSplash` can trigger generic water splash sounds on solid terrain.

Do:
1. In SableSubLevelHandler.java:
   - In `spawnDropSplash(ServerLevel level, WaveVec3 pos, ...)`: add an early return at the top:
     `if (OceanEnvironment.getWaveFactor(level, pos.x(), pos.z()) <= 0.02f && !level.getFluidState(BlockPos.containing(pos.x(), pos.y(), pos.z())).is(FluidTags.WATER)) return;`
   - In `spawnBowSplash(ServerLevel level, WaveVec3 pos, ...)`: add the exact same early return.
   - In `isNearWater(Object subLevel, double seaLevel)`: if the sublevel's position has `OceanEnvironment.getWaveFactor(level, pos.x, pos.z) <= 0.001f` and the fluid at `BlockPos.containing(pos.x, effectiveSeaLevel, pos.z)` is not water, return false so land sublevels bypass hydrodynamics and splash logic entirely.
2. Verify with ./gradlew compileJava test --no-daemon.
3. Create docs/notes/M0_manual_qa.md with a manual test checklist:
   - Assemble a Sable ship on land (grass/stone/sand) at Y=64 and drive it forward: no wake trails, no bow spray clouds, and no splash sounds occur.
   - Drive or drop the ship into an ocean or water body: normal wakes, bow spray, and water splashes appear as expected.
   - Fly an airship over land at Y=64: no wakes appear on the ground underneath.
4. Also, at the end of your response, provide a brief summary and a mini-tutorial (how the land-foam bug was resolved, what conditions gate ship water interactions, and verification steps) covering everything added and modified in milestone M0.
```

---

# M1 – Calmaria só no bloco encostado na ilha (ondas diminuem um pouco antes)

**Objetivo:** a água só fica **totalmente reta (fator 0) nas colunas coladas em um bloco sólido no nível do mar**. Antes disso, as ondas só **diminuem um pouco** (ex.: de 100% para ~45%) conforme chega perto da ilha. Profundidade rasa e o relevo submerso **deixam de achatar** a água; só contam blocos ao nível do mar (y = `seaY-1` e `seaY`).

**Regras definidas para o modelo (decisão de design):**
- *Coluna de contato* = coluna cujo bloco em `seaY-1` ou `seaY` é sólido (`blocksMotion()`) e não é água, **ou** coluna não-oceano (bioma não-oceano/rio), **ou** chunk não carregado, **ou** com teto sólido sobre a água.
- `d` = distância (em blocos) até a coluna de contato mais próxima.
- `d <= flatRadius` (padrão **1.5**) → fator **0**.
- Depois de `flatRadius` → fator sobe suavemente até `attenuated(d) = minFactor + (1 - minFactor) * smoothstep(0, falloffRadius, d)`, usando uma rampa curta (`blendWidth` = 2.0) para não haver degrau: `factor = smoothstep(flatRadius, flatRadius+blendWidth, d) * attenuated(d)`.
- Padrões: `minFactor = 0.45`, `falloffRadius = 24.0`.

### M1.1 – Função pura do fator + parâmetros + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M1.1: Add the new shoreline factor function and its tunable parameters, with unit tests. Do NOT change computeChunkFactors yet.

Files to read: src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java (fields shorelineRadius, DEFAULT_SHORELINE_RADIUS, setShorelineRadius, smoothstep) and src/test/java/com/toin/piratesableseas/ocean/GerstnerOceanTest.java (test style).

Do:
1. In OceanEnvironment add public static constants: DEFAULT_FLAT_RADIUS = 1.5, DEFAULT_BLEND_WIDTH = 2.0, DEFAULT_MIN_FACTOR = 0.45, DEFAULT_FALLOFF_RADIUS = 24.0.
2. Add private static volatile fields flatRadius, blendWidth, minFactor, falloffRadius initialised to those defaults, plus public getters and setters. Each setter clamps (flatRadius 0.5..4, blendWidth 0.5..8, minFactor 0..1, falloffRadius 4..64) and calls clearCache().
3. Keep the old getShorelineRadius()/setShorelineRadius() methods working (other code and commands use them) but make getShorelineRadius() return falloffRadius and setShorelineRadius(r) call setFalloffRadius(r) (note: its old clamp was 1..16; keep it compatible by delegating).
4. Add `public static float shoreFactorForDistance(double dist, double flat, double blend, double min, double falloff)` as a PURE static method implementing:
     attenuated = min + (1-min) * smoothstep(0, falloff, dist)
     ramp = smoothstep(flat, flat + blend, dist)
     return clamp(ramp * attenuated, 0, 1)
   (use the existing private smoothstep). Also add a convenience overload without parameters that uses the current static fields.
5. Create src/test/java/com/toin/piratesableseas/ocean/ShoreFactorTest.java with JUnit 5 tests: factor is 0 at dist 0 and at dist == flat; factor is monotonic non-decreasing over dist 0..40; factor at dist 100 equals 1.0 (within 1e-4); factor at dist = flat+blend is approximately min + (1-min)*smoothstep(0,falloff,dist) (within 1e-3); with min=0.45 the factor never drops below 0.4 once dist >= flat + blend.
Run ./gradlew test --no-daemon and report.
```

### M1.2 – Reescrever o cálculo por chunk (máscara de contato + distância) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M1.2: Rewrite OceanEnvironment.computeChunkFactors to use the new "contact column" rule and shoreFactorForDistance (added in M1.1).

File: src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java (read the whole file first).

Current behaviour: a column is a "boundary" if it is not isOpenOcean() (which requires depth >= MIN_OCEAN_DEPTH=2 and open sky) or has solid blocks at seaY-1..seaY+1; the factor is smoothstep(0, shorelineRadius, minDistance). We want a NEW rule:

A column (wx,wz) is a CONTACT column if ANY of these is true:
  a) its chunk is not loaded,
  b) its biome at (wx, seaY-1, wz) is not BiomeTags.IS_OCEAN,
  c) the block at seaY-1 is not water AND blocksMotion() (land/dock/beach top),
  d) the block at seaY is solid (blocksMotion() and not water) (pillars, docks, hull-less structures, cliffs),
  e) the block at seaY-1 is not water at all (land with a non-solid top like grass/flowers/air),
  f) a solid roof (blocksMotion and not water) at seaY+1 (caves / covered water).
Important: seabed depth is IGNORED now. Shallow water (depth 1) far from land is NOT a contact column. Do not look below seaY-1.

Implementation steps:
1. Let scanDist = (int) Math.ceil(falloffRadius). The boundary mask size is 16 + 2*scanDist per side (it is already built like that; reuse the layout and the `boundary[]` array, filling it with the new contact rule).
2. Replace the O(n^2) brute-force nearest-boundary search with a two-pass chamfer distance transform over the whole mask (forward pass + backward pass, using weights 1 for 4-neighbours and 1.4142 for diagonals) to compute distance-to-nearest-contact `dist[]` (float array). Contact cells have dist 0; initialise others to a large number.
3. For each of the 256 columns of the chunk: factor = shoreFactorForDistance(dist, flatRadius, blendWidth, minFactor, falloffRadius); store (byte) Math.clamp((int)(factor*255), 0, 255). Keep the ALL_ZERO (no ocean probes) early exit, the ALL_ONE fast path (no contact anywhere in mask AND factor would be 1), and ALL_ONE_IF_UNIFORM.
4. "complete" flag: neighbouring chunks that must be loaded now span ceil(scanDist/16) chunks in every direction (not just 1). Update the loop so partial data keeps the short PARTIAL_TTL.
5. Cache bytes: 255 = 1.0. minFactor means most open-ocean columns near but not touching an island have factor ~0.45..1, never 0.
6. Keep isOpenOcean(...) public and unchanged in signature (other code calls it), but change the constant MIN_OCEAN_DEPTH from 2 to 1 so a single water block at seaY-1 is enough. Do not use isOpenOcean inside computeChunkFactors anymore.
7. Do not allocate per-column; allocate the mask/dist arrays once per chunk computation only (that is OK, it is cached for 15 seconds).
Run ./gradlew compileJava --no-daemon and ./gradlew test --no-daemon. Report.
```

### M1.3 – Consistência com os mixins de culling e com o renderer — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M1.3: Verify and adapt consumers of the wave factor so the new rule has no visual seams.

Read: OceanEnvironment.isOpenOceanWaterSurface (threshold factor > 0.05f), mixin/client/VanillaFluidRenderMixin.java, SodiumFluidRenderMixin.java, client/OceanRenderer.java (search for "0.05f", "factor", "water", "vertLight"), PROMPTS_FIX_SHORELINE_BLACK_WATER.md (shoreline black water fixes: do not undo them).

Goal: with the new rule, columns touching an island have factor 0 (vanilla flat water, UP face NOT culled) and everything beyond ~3.5 blocks has factor >= ~0.1 (UP face culled, dynamic mesh). Make sure:
1. isOpenOceanWaterSurface still returns false for contact columns and true for the first non-contact columns. If the 0.05 threshold causes a 1-block gap or overlap between vanilla water and the dynamic mesh, adjust only that threshold constant (keep the same value in OceanRenderer, VanillaFluidRenderMixin and SodiumFluidRenderMixin; grep for "0.05f").
2. Wave height at factor 0 columns equals the vanilla resting height (DEFAULT_SEA_LEVEL - 1 + 8/9) exactly, as before.
3. Do NOT change wave formulas.
4. If M9 (biome water color blend) was already implemented before this task, remember that vertex colors use sampleWaterColor(wx, wz) instead of a single baseRed/baseGreen/baseBlue.
Only edit what is needed. Run ./gradlew compileJava --no-daemon. Report which lines you changed and why (or "no change needed" with evidence).
```

### M1.4 – Comandos para ajustar e checklist manual — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M1.4: Expose the new shoreline parameters in the existing /sableseas wave commands.

Read: src/main/java/com/toin/piratesableseas/command/WaveCommands.java. Find the existing command that calls OceanEnvironment.setShorelineRadius (grep "shoreline").
Do: following EXACTLY the same style (argument types, permission level, feedback messages), add sub-commands under the same parent: "shore flat <double>", "shore blend <double>", "shore min <double>", "shore falloff <double>" that call the matching OceanEnvironment setters (flatRadius, blendWidth, minFactor, falloffRadius) and print the new value. Add a "shore status" sub-command that prints all four current values. Keep the old command working.
Also add a short test in src/test/java/com/toin/piratesableseas/ocean/OceanSpectrumAndCommandsTest.java ONLY if that file already tests command registration; otherwise skip tests.
Run ./gradlew compileJava --no-daemon. Report.
Finally, write the following manual QA checklist into docs/notes/M1_manual_qa.md: (1) stand on a beach: only the water block touching sand is flat; (2) 6 blocks away waves are ~50-60% height; (3) 30+ blocks away full height; (4) a 1x1 dock pillar flattens only the 8 blocks around it; (5) a sand bar at depth 1 in open ocean does NOT flatten the water; (6) rivers/lakes remain flat; (7) no black/dark water at the transition.
Also, at the end of your response, provide a brief summary and a mini-tutorial (commands, test locations, and what to observe) covering everything added and modified in milestone M1.
```

---

# M2 – Opções de qualidade gráfica (distância até baixa qualidade, etc.)

**Objetivo:** configuração (arquivo TOML + tela de configuração do NeoForge) com presets LOW/MEDIUM/HIGH/ULTRA/CUSTOM controlando: raio do anel 0 (alta qualidade), raio do anel 1 (média), distância máxima do anel 2 (baixa), distância da espuma texturizada e quantidade de oitavas de onda no anel distante.

### M2.1 – Classe de configuração (ModConfigSpec) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M2.1: Create the mod's client config with graphics quality options. No renderer changes yet.

Read: SableSeasMod.java (constructor takes IEventBus), client/SableSeasClient.java, ocean/FoamSettings.java (existing settings style).
Do:
1. Create src/main/java/com/toin/piratesableseas/client/GraphicsPreset.java: enum GraphicsPreset { LOW, MEDIUM, HIGH, ULTRA, CUSTOM } where each non-custom preset exposes public final int fields: nearRadius, midRadius, farDistance, foamDistance, farOctaves. Values:
   LOW:    nearRadius 8,  midRadius 24,  farDistance 128, foamDistance 24,  farOctaves 3
   MEDIUM: nearRadius 16, midRadius 48,  farDistance 256, foamDistance 64,  farOctaves 4
   HIGH:   nearRadius 24, midRadius 64,  farDistance 384, foamDistance 128, farOctaves 6   (this equals today's look)
   ULTRA:  nearRadius 32, midRadius 96,  farDistance 512, foamDistance 256, farOctaves 8
   CUSTOM uses the user's raw values (give it the HIGH values as placeholders).
2. Create src/main/java/com/toin/piratesableseas/SableSeasConfig.java using net.neoforged.neoforge.common.ModConfigSpec (CLIENT type). Fields: EnumValue<GraphicsPreset> preset (default HIGH); IntValue nearRadius (8..48), midRadius (nearRadius..128), farDistance (64..512), foamDistance (0..512), farOctaves (1..16), BooleanValue texturedFoam (default true). Comments describing each. Expose `public static final ModConfigSpec CLIENT_SPEC` and a static helper class `SableSeasConfig.Resolved` with static methods nearRadius(), midRadius(), farDistance(), foamDistance(), farOctaves() that return the preset values unless preset == CUSTOM (then the raw config values), always clamped so nearRadius < midRadius < farDistance.
3. Register it: change the SableSeasMod constructor to also accept `ModContainer modContainer` (net.neoforged.fml.ModContainer) and call modContainer.registerConfig(ModConfig.Type.CLIENT, SableSeasConfig.CLIENT_SPEC). Only register when FMLEnvironment.dist == Dist.CLIENT is NOT required (client config is fine on both), keep the rest identical.
4. Add a pure unit test src/test/java/com/toin/piratesableseas/client/GraphicsPresetTest.java: for all presets, nearRadius < midRadius < farDistance.
Do not touch OceanRenderer. Run ./gradlew compileJava test --no-daemon. Report.
```

### M2.2 – Renderer: tornar anel 0 configurável — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M2.2: Make Ring 0 radius of OceanRenderer runtime-configurable.

File: src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (read lines 1-330 and every usage of RADIUS_0, STEP_0, STEPS_0, COUNT_0_1D, TOTAL_VERT_0).
Do:
1. Keep STEP_0 = 1 constant. Add MAX_RADIUS_0 = 48 and size the pre-allocated Ring 0 arrays (vertY0, foamVal0, factorVal0, vertLight0, vertR0..vertA0, isWaterCol0) for MAX_RADIUS_0 (TOTAL_VERT_0_MAX = (2*48+1)^2).
2. Replace the uses of the compile-time RADIUS_0/STEPS_0/COUNT_0_1D/TOTAL_VERT_0 inside the render method with local ints computed ONCE per frame at the start: radius0 = SableSeasConfig.Resolved.nearRadius() (rounded down to a multiple of 4 so it stays aligned with the 16-block snapping and with Ring 1 step 4), steps0, count0 = steps0 + 1. Index arrays with count0 (so the flat index math must use count0, not the max).
3. Make sure the hole that Ring 1 leaves for Ring 0 and the C0 border interpolation (search for "border", "C0", "interp") use radius0 instead of the constant.
4. No allocations in loops, no change to wave math.
Run ./gradlew compileJava --no-daemon. Report the list of places changed. If any place is ambiguous (ring seams), describe it instead of guessing.
```

### M2.3 – Renderer: anéis 1 e 2 configuráveis — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M2.3: Make Ring 1 radius and Ring 2 max distance of OceanRenderer runtime-configurable, and use farOctaves.

File: src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (M2.2 already made Ring 0 dynamic; follow the same pattern).
Do:
1. Ring 1: keep STEP_1 = 4. Add MAX_RADIUS_1 = 128 and size vertY1/factorVal1/vertLight1/isWaterCol1 for it. Use per-frame locals radius1 = SableSeasConfig.Resolved.midRadius() rounded to a multiple of 16 and >= radius0 + 16, steps1/count1 computed from it. The hole left for Ring 0 and the seam with Ring 2 must use radius0/radius1.
2. Ring 2: keep step 16 and MAX_STEPS_2 = 64. The effective radius is min(SableSeasConfig.Resolved.farDistance(), mc render distance in blocks, 512), rounded to a multiple of 16; compute steps2 from it (<= MAX_STEPS_2). The far fog taper must use this effective radius.
3. Far octaves: find where Rings 1 and 2 evaluate the wave height (fast Gerstner path). If GerstnerOcean has a method that accepts an octave limit, use farOctaves for Ring 2 (and half way between for Ring 1). If it does not, add an overload `GerstnerOcean.getHeightFast(x, z, time, octaveLimit)` or the nearest-equivalent that only sums the FIRST octaveLimit octaves (the largest wavelengths), without changing the existing full method. Parity note: this only affects distant visual LOD, physics keeps using all octaves. (Note on M10: if M10 peaked waves was already implemented before this task, ensure any loop in getHeightFast preserves the WaveProfileMath.peakedCos call when oct.sharpness > 1.001).
4. No allocations in loops. Do not change wave math of the full evaluation.
Run ./gradlew compileJava test --no-daemon. Report.
```

### M2.4 – Tela de configuração + recarga em tempo real — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M2.4: Add the in-game config screen and live reload.

Read: client/SableSeasClient.java, SableSeasConfig.java.
Do:
1. In SableSeasClient.init (it receives the mod event bus) register `modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new)` (NeoForge 21.1: net.neoforged.neoforge.client.gui.IConfigScreenFactory and net.neoforged.neoforge.client.gui.ConfigurationScreen). If init() has no ModContainer, add a parameter and pass it from SableSeasMod (which already has it from M2.1).
2. Add English entries in src/main/resources/assets/sableseas/lang/en_us.json (create the file if missing) for the config screen: "sableseas.configuration.title", and translation keys NeoForge uses for each config value ("sableseas.configuration.preset" etc. – the key pattern is "<modid>.configuration.<configPath>"). Check how the keys are formed by looking at the ConfigurationScreen sources in the NeoForge jar if needed; if you cannot verify them, add the lang keys you believe are right and mention it in Issues.
3. Config changes must take effect immediately: because OceanRenderer reads SableSeasConfig.Resolved every frame (M2.2/M2.3) no extra event is needed. Just confirm there is no caching of radii in static fields; fix if there is.
4. Add a client command /sableseas quality <low|medium|high|ultra> in WaveCommands (client-side if there is a client command registration; otherwise skip this step and say so) that sets the preset value and saves the spec.
Run ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how to open the config screen, available quality presets, configuration file location, and options) covering everything added and modified in milestone M2.
```

---

# M3 – Espuma visível mesmo com onda longe / baixa qualidade

**Contexto:** hoje a espuma texturizada só existe no anel 0 e depende do `FoamField` (grade centrada na câmera, tamanho limitado). Precisamos de espuma analítica nos anéis 1 e 2 (crista da onda), com a mesma textura, que continue visível e sem moiré à distância.

### M3.1 – 🔎 Investigação do pipeline de espuma — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M3.1 (INVESTIGATION ONLY, do not edit code): Map the foam pipeline and write docs/notes/M3_foam_findings.md.

Read: client/OceanRenderer.java (everything that mentions foam/Foam/texturedFoam/foamConsumer/computeFoamVertexColor), client/OceanFoamRenderType.java, ocean/FoamField.java, ocean/FoamSettings.java, resources/assets/sableseas/shaders/core/ocean_foam.vsh/.fsh/.json.
Answer in the notes file (max 60 lines, bullet points with file:line):
1. Which ring(s) emit foam quads and where is the condition (line numbers)?
2. What is the physical extent (in blocks) of the FoamField grid around the camera, and what does getFoam() return outside it?
3. How is the per-vertex foam value computed (formula) in Ring 0, and is a Jacobian/crest term used? Where?
4. Which vertex format/attributes does the foam RenderType use; does the fragment shader take any distance/fade uniform?
5. What happens when an Iris shader pack is active (texturedFoam=false)? How does computeFoamVertexColor fake foam?
6. List the exact functions you would extend to emit foam in Ring 1 and Ring 2 without allocations.
```

### M3.2 – Função analítica de espuma de crista — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M3.2: Add an analytic crest-foam function independent of FoamField, with tests.

Read: docs/notes/M3_foam_findings.md, ocean/GerstnerOcean.java (find the Jacobian / displacement derivative code used for foam or normals), ocean/FoamField.java (how crest foam is computed in update()).
Do:
1. In GerstnerOcean add `public static float getCrestFoam(double x, double z, double time, int octaveLimit)` that returns 0..1: use the horizontal-displacement Jacobian determinant J of the Gerstner sum over the first octaveLimit octaves (same formula FoamField already uses; reuse a shared private helper instead of duplicating if possible). foam = smoothstep(jMax, jMin, J) with jMin/jMax chosen so that foam is 0 on calm sea and 1 on sharp crests; multiply by the existing weather/steepness scaling used by FoamField so storms produce more foam. Do not allocate objects (return float, no WaveVec3).
2. Add a unit test in src/test/java/com/toin/piratesableseas/ocean/FoamAndWakeTest.java (extend, keep existing tests): crest foam is within [0,1] across a 64x64 sample grid; it is > 0 for at least some points with heightScale 3.0 (storm); it is 0 everywhere when heightScale = 0.0.
Run ./gradlew test --no-daemon. Report.
```

### M3.3 – Espuma nos anéis 1 e 2 — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M3.3: Emit textured foam quads for Ring 1 and Ring 2 (distant waves) in OceanRenderer.

Read: docs/notes/M3_foam_findings.md and OceanRenderer.java (Ring 0 foam pass for the exact quad emission pattern, renderQuadTop, foam UV scale FOAM_UV_SCALE, FOAM_Y_OFFSET).
Do:
1. Add pre-allocated float arrays foamVal1 and foamVal2 sized like vertY1/vertY2 (max sizes).
2. In the Ring 1 and Ring 2 sampling passes compute foamVal = GerstnerOcean.getCrestFoam(wx, wz, time, octaves) * factor. Ring 1 may additionally blend FOAM_FIELD.getFoam(wx,wz) when the position is inside the FoamField extent (see findings) using max(). Use the same octave limit as the height evaluation of that ring (SableSeasConfig.Resolved.farOctaves()).
3. Emit foam quads for these rings using the SAME foamConsumer and the same renderQuad* helper as Ring 0, only for quads whose 4 corner foam values are not all < 0.05 (skip empty quads). Respect SableSeasConfig.Resolved.foamDistance(): do not emit foam quads whose centre is farther than that distance from the camera, and fade the vertex alpha linearly to 0 over the last 25% of that distance so there is no pop.
4. Quads of Ring 1 and 2 are bigger (4m and 16m): scale the foam UVs so that the texel density in world space stays the same as Ring 0 (FOAM_UV_SCALE is per world unit, so this should already hold; verify) and raise FOAM_Y_OFFSET proportionally with distance (offset = 0.02 + dist*0.0004) to avoid z-fighting.
5. If an Iris shader pack is active (texturedFoam == false) keep the existing computeFoamVertexColor fallback and apply it to rings 1 and 2 using foamVal1/foamVal2.
6. Do not change Ring 0 behaviour. No allocations in loops.
Run ./gradlew compileJava --no-daemon. Report.
```

### M3.4 – Fade por distância no shader (sem moiré) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M3.4: Reduce texture aliasing of foam at long distance in the foam shader.

Read: resources/assets/sableseas/shaders/core/ocean_foam.fsh/.vsh/.json and client/OceanFoamRenderType.java.
Do: in ocean_foam.fsh, derive the camera distance from the already-available view-space position (add a varying from the vertex shader if needed: `out float vDist = length(viewPos)`), then (a) sample the foam texture with a mip bias that grows with distance: textureLod-equivalent via `texture(Sampler0, uv, bias)` with bias = clamp(dist / 64.0, 0.0, 4.0) (the stochastic/tiling sampling code stays), and (b) lerp the sampled texture value toward its average brightness (use 0.6 as constant average) by smoothstep(80.0, 200.0, dist). Do not add new uniforms (JSON shader definitions need matching uniform entries; avoid that). Keep the shader compatible with the existing JSON.
Run ./gradlew compileJava --no-daemon (shader compile errors only appear in game: re-read the GLSL carefully for syntax, `#version` consistency and varying names matching between .vsh and .fsh). Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how distance foam behaves, shader changes, what to look for at long distances) covering everything added and modified in milestone M3.
```

---

# M4 – Tilt do barco vanilla persistente ao sair da água

**Objetivo:** ao se desconectar da água (voando por cima de uma crista), o barco **mantém o pitch/roll** que tinha, sem endireitar nem "alinhar com a trajetória", até encostar na água de novo; ao reencostar, o tilt faz transição suave (sem snap). Se o barco estiver em terra firme, aí sim volta ao reto suavemente.

### M4.1 – Helper puro de tilt + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M4.1: Create a pure helper for boat tilt holding/blending, with tests.

Create src/main/java/com/toin/piratesableseas/ocean/BoatTiltMath.java (final class, static methods only, no Minecraft imports):
 - `static float holdTilt(float current)`  -> returns current unchanged (documented intent: no decay while airborne over ocean).
 - `static float decayToLevel(float current, float rate)` -> current * (1 - rate) clamped so that |result| < 0.01 returns 0.
 - `static float blendToTarget(float held, float target, int ticksSinceContact, int blendTicks)` -> smoothstep blend from held to target: t = clamp(ticksSinceContact / (float) blendTicks, 0, 1); s = t*t*(3-2*t); return held + (target - held) * s.
 - `static float clampTilt(float deg, float maxDeg)`.
Create src/test/java/com/toin/piratesableseas/ocean/BoatTiltMathTest.java (JUnit 5): holdTilt identity; decayToLevel reaches exactly 0 after a few hundred iterations with rate 0.1; blendToTarget returns held at tick 0 and target at tick >= blendTicks and is monotonic in between; clampTilt bounds.
Run ./gradlew test --no-daemon. Report.
```

### M4.2 – Lógica no BoatWaveMixin (manter tilt no ar) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M4.2: Make BoatWaveMixin keep the wave tilt while airborne instead of straightening/aligning it.

Read: src/main/java/com/toin/piratesableseas/mixin/BoatWaveMixin.java (focus on the fields sableSeas$wavePitch/waveRoll/isAirborne and the tick logic around lines 260-560: search for "isAirborne", "aerodynamically", "decay", "trajectory"), ocean/WaveBoatAccess.java, ocean/BoatTiltMath.java (M4.1).
Current behaviour: when airborne the code decays roll and aligns pitch with the flight trajectory ("While airborne, aerodynamically decay roll and align pitch with flight trajectory").
Do:
1. Replace that airborne branch so pitch and roll are HELD (BoatTiltMath.holdTilt) for as long as the boat is airborne over an ocean-wave column (OceanEnvironment.getWaveFactor > 0.05 at the boat position). Keep prevWavePitch/prevWaveRoll updated every tick (set prev = current before changing) so client interpolation stays smooth.
2. Add @Unique int sableSeas$ticksSinceContact (reset to 0 on the tick the boat re-enters water after being airborne; incremented otherwise) and @Unique boolean sableSeas$tiltHeld (true while airborne with a held tilt). Expose them through WaveBoatAccess with default-free abstract getters/setters following the existing naming (sableSeas$getTicksSinceContact, sableSeas$isTiltHeld, ...). The mixin class already implements WaveBoatAccess; add the implementations.
3. On re-contact, do NOT snap: the physics target tilt computed in water must be reached through BoatTiltMath.blendToTarget(heldPitch, targetPitch, ticksSinceContact, 10) (same for roll) for the first 10 ticks. Store heldPitch/heldRoll at the moment of leaving the water.
4. If the boat is on solid ground (onGround and not in water) or over a column with wave factor <= 0.05, decay the tilt to 0 with BoatTiltMath.decayToLevel(value, 0.12f) per tick, and set tiltHeld=false.
5. Keep server/client symmetry: the logic must run on both sides exactly as the existing tilt computation does (look at how the existing code guards with level().isClientSide()).
Run ./gradlew compileJava test --no-daemon (existing BoatWavePhysicsTest must still pass). Report.
```

### M4.3 – Render do tilt mantido — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M4.3: Make BoatRenderMixin render the held tilt while the boat is out of the water.

Read: src/main/java/com/toin/piratesableseas/mixin/client/BoatRenderMixin.java (lines 40-150). It currently applies pitch/roll only if waveBoat.sableSeas$isInOceanWaves(), and when airborne it lerps prev/current values; when not airborne it also blends toward targetPitch/targetRoll with factor 0.85.
Do:
1. Apply the tilt when `isInOceanWaves() || sableSeas$isTiltHeld()` (all three places in the file that gate on isInOceanWaves for rotation; do NOT change the ones that gate sinking/bobbing Y offsets unless the boat would visibly snap in Y: in that case keep the last wave Y offset while tilt is held).
2. While airborne/tiltHeld use ONLY Mth.lerp(partialTicks, prev, current) of the mixin's stored tilt (no target blending), so the visual equals the physics tilt.
3. Do not touch rider rendering (BoatRiderRenderMixin) except if it duplicates the same gate – then apply the same condition there.
Run ./gradlew compileJava --no-daemon. Report. Then write docs/notes/M4_manual_qa.md with: launch off a wave crest and watch the tilt stay frozen mid-air; land on water and see a 0.5s smooth blend; beach the boat on sand and see it settle flat in ~1s; boat in a river stays flat.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how the new boat tilt physics works, how to test launching off waves, visual expectations) covering everything added and modified in milestone M4.
```

---

# M5 – Correntes marítimas

**Objetivo:** campo de correntes determinístico (sem rede por tick), que empurra barcos vanilla, jogadores na água e navios Sable. Baseado em ruído de baixa frequência + semente do oceano; some perto de ilhas (fator de onda) e é configurável.

### M5.1 – Campo de corrente puro + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.1: Create the deterministic current field with unit tests (pure math, no Minecraft imports).

Read: ocean/OceanNoise.java (public API), ocean/GerstnerOcean.java (how seed and world time are obtained: getConfig().seed(), getCurrentWorldTime()).
Create src/main/java/com/toin/piratesableseas/ocean/OceanCurrents.java:
 - public record Current(double vx, double vz) with `double speed()`.
 - private static volatile fields: enabled=true, strength=0.06 (blocks/tick at full strength, = 1.2 b/s), scale=600.0 (metres per noise feature), timeScale=1/6000.0 (slow drift).
 - public static getters/setters with clamps (strength 0..0.3, scale 100..4000, timeScale 0..1/600).
 - `public static Current sample(long seed, double x, double z, double timeTicks)`: build a 2D vector field from two decorrelated low-frequency noise samples (OceanNoise) -> angle = noiseA * 2*PI, magnitude = 0.35 + 0.65*abs(noiseB) (range 0.35..1) ; result = (cos(angle), sin(angle)) * magnitude * strength; return (0,0) when disabled. Divergence-free is NOT required. The result must be deterministic and continuous in x, z and time.
 - `public static Current sampleWithShore(long seed, double x, double z, double timeTicks, float waveFactor)`: sample(...) multiplied by smoothstep(0, 0.5, waveFactor) so current dies next to land.
Create src/test/java/com/toin/piratesableseas/ocean/OceanCurrentsTest.java: deterministic for same inputs; speed <= strength + 1e-9 everywhere on a 100x100 grid; continuity (|sample(x)-sample(x+0.5)| < 0.2*strength); returns zero when disabled; waveFactor 0 gives zero.
Run ./gradlew test --no-daemon. Report.
```

### M5.2 – Sincronização de config (servidor → clientes) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.2: Sync the current settings from server to clients, so client prediction matches the server.

Read: network/FoamConfigSyncPayload.java (copy its structure), SableSeasMod.registerPayloads and onPlayerLoggedIn, command/WaveCommands.java (how FoamConfigSyncPayload is broadcast after a command change).
Do:
1. Create network/CurrentConfigSyncPayload.java mirroring FoamConfigSyncPayload with fields: boolean enabled, double strength, double scale, double timeScale. Its handle() applies OceanCurrents setters on the client main thread (copy how FoamConfigSyncPayload handles threading).
2. Register it in SableSeasMod.registerPayloads (playToClient) and send it in onPlayerLoggedIn next to the other two payloads.
3. Add commands in WaveCommands: "/sableseas current on|off", "current strength <double>", "current scale <double>", "current status" (prints the sampled vector at the executor position using OceanCurrents.sampleWithShore). After each change broadcast the payload to all players exactly like the foam command does.
Run ./gradlew compileJava --no-daemon. Report.
```

### M5.3 – Barcos vanilla — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.3: Apply the current to vanilla boats.

Read: mixin/BoatWaveMixin.java (find where horizontal motion / deltaMovement is updated while the status is IN_WATER and the boat is in ocean waves; see injectWaveBoatStatus and the tick injection).
Do: when the boat is in ocean waves (sableSeas$isInOceanWaves() and not airborne), compute `OceanCurrents.sampleWithShore(seed, x, z, level.getGameTime(), OceanEnvironment.getWaveFactor(level, x, z))` once per tick and add to deltaMovement: dv = (current - horizontalVelocity) * 0.04 (a gentle pull toward the water velocity; per-tick), but only the horizontal components. Scale dv by the submerged fraction if the mixin already computes one (otherwise by 1). Do not apply when a player-controlled input is stronger than the current (it will naturally be, since the pull is gentle). Must run identically on client and server (same guards as existing code). Add no new fields unless needed.
Run ./gradlew compileJava test --no-daemon. Report.
```

### M5.4 – Jogador — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.4: Apply the current to players/living entities swimming in ocean water.

Read: mixin/PlayerWaveMixin.java (injectWaveHydrodynamics at travel HEAD) and mixin/EntityWaveMixin.java (isInsideOceanWaterColumn).
Do: inside the existing travel injection, after the code decides the entity is in ocean water (use the same condition the file already uses for "in ocean water", do not add a new one), add the current: entity.setDeltaMovement(dm.add(cx * k, 0, cz * k)) where (cx,cz) = OceanCurrents.sampleWithShore(...) and k = 0.15 for entities with isSwimming()/in water, 0.08 for entities merely standing in waves; never apply for creative-flying players, spectators, or when entity is passenger of a boat (getVehicle() != null). Must be identical on client and server for prediction.
Run ./gradlew compileJava --no-daemon. Report.
```

### M5.5 – Navios Sable (sublevels) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.5: Apply the current to Sable ship sublevels through the hydrodynamics solver.

Read: compat/aeronautics/AeronauticsHydrodynamicsHandler.java (computeHydrodynamics and the drag computation: look for velocity used in drag/damping) and compat/aeronautics/SableSubLevelHandler.java (simulateSubLevelHydrodynamics, around lines 581-970: where the point velocity is computed and passed in).
Goal: drag must act on the velocity RELATIVE to the moving water, so a hull in a current is dragged along with it.
Do: in the place where the point/body velocity is passed to the drag computation, subtract the current vector (cx, cz, 0 for y) sampled at the hull point (OceanCurrents.sampleWithShore, converted blocks/tick to the unit that velocity uses there: inspect the code: if velocity is in blocks/second multiply by 20). Apply only for hull points that are submerged (the existing code has a submersion/depth value). Do not alter buoyancy. Add a unit test in src/test/java/com/toin/piratesableseas/compat/aeronautics/AeronauticsHydrodynamicsHandlerTest.java: a body at rest in a current of 1 m/s receives a net force along the current direction; with current = 0 behaviour is unchanged (existing tests still pass).
Run ./gradlew test --no-daemon. Report.
```

### M5.6 – Feedback visual (opcional, simples) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M5.6: Add subtle visual feedback for currents: surface foam streaks drifting with the current.

Read: ocean/FoamField.java (advectAndMix and FoamSettings drift fields) and client/OceanRenderer.java (where FOAM_FIELD.update is called).
Do: make the FoamField advection drift include the local current vector: in advectAndMix add OceanCurrents.sample(...) at the grid centre to the existing drift velocity (convert blocks/tick to the grid's dt units). Keep it a single global vector for the whole grid (no per-cell sampling). Respect OceanCurrents.enabled. No other visual changes.
Run ./gradlew compileJava test --no-daemon (FoamAndWakeTest must still pass). Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (commands to toggle/tune currents, how players, boats, and ships are affected in-game) covering everything added and modified in milestone M5.
```

---

# OPT1 – Otimização intermediária após M18

### OPT1 – Medir e otimizar o oceano antes de M6 — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Work in at most three evidence-driven diagnose/change/verify cycles, stopping early when no justified improvement remains. If the same failure persists for three attempts, stop and report the evidence. Read CONTEXT.md, PROGRESS.md, the latest M18 results and existing performance/QA notes first. Preserve unrelated user changes.

TASK OPT1: Measure and improve performance of the implemented mod after M18 and before M6. Inspect the actual code and enabled features first; do not assume a roadmap feature exists. Prioritize bottlenecks by measured impact, and implement the smallest safe improvements instead of speculative rewrites.

Investigate as relevant: OceanRenderer's mesh rings, sampling, biome colors and water/foam passes; GerstnerOcean and LevelWaveMixin surface sampling; FoamField and wakes; OceanEnvironment shoreline/refraction caches, WaterEnclosureDetector and M18 coastal work; player/boat currents and surge; SableSubLevelHandler, AeronauticsHydrodynamicsHandler and SableClientWakeHelper. Check allocation and GC pressure, repeated computations, cache misses and expiration, GPU/render cost, client frame time and server tick time. These are investigation candidates, not presumed bottlenecks.

Before changes, record a reproducible baseline where feasible: build/commit, hardware, Java, game and mod versions, quality preset, resolution, render distance, shader/Sodium/Iris state, world/seed, weather, camera/route, duration and warm-up. Compare matched scenarios: open ocean, moving along complex coasts/enclosures, dense foam and wakes, swimming/vanilla boats, and Sable ships where available. Capture frame-time median and p95/p99 or 1% lows, server tick time/TPS, allocations/GC and relevant CPU/GPU profiler evidence where tools allow. Repeat comparable runs after changes; identify bottlenecks and quantify results, variability and regressions. Do not infer a real-world FPS gain from code inspection or microbenchmarks alone.

Preserve wave render/physics parity, feature behavior, visual quality and server authority; do not secretly reduce wave/foam quality, distances or simulation frequency to claim a win. Never allocate inside OceanRenderer vertex loops; preserve cache size/TTL, invalidation, world isolation and thread safety. Keep compatibility with Sable, Sodium and Iris where applicable. Do not introduce permanent expensive profiling or new dependencies without a demonstrated need. Reuse data only when correctness and invalidation are established.

Add or adapt meaningful tests for changed math and cache behavior. Run Java 21 compileJava and test, plus the relevant targeted checks. Create docs/notes/OPT1_performance.md with setup, exact reproducible scenarios, before/after evidence and units, changes, trade-offs, tests, unmeasured claims and remaining bottlenecks. If the game, profiler, representative world or hardware is unavailable, do the safe code and test work supported by evidence, mark game measurements and visual/multiplayer checks as not run, and provide a manual checklist; do not invent numbers or promise a particular FPS. Commit only your changes and push as requested by the user. Finish with Status, Files changed, Verification, Issues, a short summary and a mini-tutorial explaining how to repeat the measurements.
```

---

# M6 – Âncoras + corda de aço (Integrado com Create: Simulated)

**Objetivo:** bloco de âncora no navio (sublevel Sable) acoplado a uma **corda de aço** baseada no sistema de `rope_coupling` do Create: Simulated. Clique direito com a corda ou redstone **solta** a âncora: ela desce em direção ao fundo do mar até tocar o chão (mundo) e, travada, **segura o navio** (tração elástica + amortecimento horizontal via `SableSubLevelHandler.applyImpulseToPhysicsHandle`). Clique/redstone de novo **recolhe**.

> [!NOTE]
> O código-fonte completo do Create: Simulated já está **decompilado na raiz do projeto** na pasta `create-aeronautics-1.3.2-decompiled/simulated/`!
> Ele contém a implementação de referência completa:
> - Item Rope Coupling: `dev/simulated_team/simulated/content/items/rope/RopeItem/RopeItem.java`
> - Bloco e Tile Connector: `dev/simulated_team/simulated/content/blocks/rope/rope_connector/RopeConnectorBlock.java` e `RopeConnectorBlockEntity.java`
> - Física de filamento de corda: `dev/simulated_team/simulated/content/blocks/rope/strand/server/ServerRopeStrand.java`
> - Renderização de corda: `dev/simulated_team/simulated/content/blocks/rope/strand/client/RopeStrandRenderer.java` e `RopeConnectorRenderer.java`
> - Modelos e Texturas: `assets/simulated/models/item/rope_coupling.json`, `assets/simulated/textures/item/rope_coupling.png`, `assets/simulated/textures/block/launched_rope.png`

### M6.1 – Infraestrutura de registro (primeiros blocos/itens do mod) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.1: Create the registry infrastructure (the mod registers nothing yet).

Read: SableSeasMod.java, src/main/resources/META-INF/neoforge.mods.toml.
Do:
1. Create package com.toin.piratesableseas.registry with: ModBlocks (DeferredRegister.Blocks), ModItems (DeferredRegister.Items), ModBlockEntities (DeferredRegister<BlockEntityType<?>>), ModCreativeTabs (DeferredRegister<CreativeModeTab>) each with `public static void register(IEventBus bus)`. Use net.neoforged.neoforge.registries.DeferredRegister; mod id = SableSeasMod.MOD_ID.
2. Add one creative tab "sableseas_tab" with title key "itemGroup.sableseas" and icon = Items.HEART_OF_THE_SEA. Items add themselves to the tab through the `displayItems` lambda reading a static `List<Supplier<? extends ItemLike>> TAB_ITEMS` in ModItems.
3. Call the four register() methods in the SableSeasMod constructor (modEventBus).
4. Create src/main/resources/assets/sableseas/lang/en_us.json with {"itemGroup.sableseas": "Sable Seas"} if it does not exist; if it exists add only the key.
Do not add real blocks yet. Run ./gradlew compileJava --no-daemon. Report.
```

### M6.0 – 🔎 Estudo do Rope Coupling do Create: Simulated e Sublevels Sable — **GPT-6.1 Terra · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.0 (INVESTIGATION ONLY, no code edits). Write docs/notes/M6_rope_research.md (max 80 lines).

Explore the decompiled source of Create: Simulated in create-aeronautics-1.3.2-decompiled/simulated/ and compat/aeronautics/SableSubLevelHandler.java.
Investigate:
1. Create: Simulated's Rope Coupling (`RopeItem.java` in `content/items/rope/RopeItem/RopeItem.java`): how right-click interaction validates attachments (`isValidRopeAttachment`), retrieves behaviors (`RopeStrandHolderBehavior`), and spawns rope strands.
2. `RopeConnectorBlock.java`, `RopeConnectorBlockEntity.java`, and `RopeConnectorRenderer.java` in `content/blocks/rope/rope_connector/`: how attachment points (`getAttachmentPoint`, `getVisualAttachmentPoint`), state, and render bounding box are implemented.
3. Assets in `create-aeronautics-1.3.2-decompiled/simulated/assets/simulated/`: locate `rope_coupling.json`, `rope_coupling.png`, and `launched_rope.png` so we can reuse and adapt them for `sableseas:steel_rope` and anchor rendering.
4. Sable sublevel integration: how `SableSubLevelHandler.java` accesses poses (position, orientation) and applies forces via `applyImpulseToPhysicsHandle(handle, linearImpulse, angularImpulse, ...)`.
Report: a concise integration plan for `sableseas:anchor` (the mount block) and `sableseas:steel_rope` (the coupling item) connected to Sable's physics handle.
```

### M6.2 – Item "Steel Rope" (Corda de Aço baseada no Rope Coupling) — **GPT-6.1 Terra · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.2: Add the Steel Rope item based on Create Simulated's rope coupling.

Use the configured Blockbench desktop MCP from https://github.com/jasonjgardner/blockbench-mcp-plugin. Discover the tools exposed in the current session and confirm the connection before creating or editing assets; do not assume tool names or APIs from another Blockbench MCP. Use the available tools to inspect and prepare the Minecraft Java item model and texture where appropriate. Keep the generated-item format if a flat icon is sufficient. Save editable source where appropriate, visually inspect the result using an available preview or screenshot tool, and export game-ready assets. If the plugin or a required capability is unavailable, report the blocker and do not claim visual inspection was performed.

Read: docs/notes/M6_rope_research.md, create-aeronautics-1.3.2-decompiled/simulated/dev/simulated_team/simulated/content/items/rope/RopeItem/RopeItem.java, registry/ModItems.java.
Do:
1. Register item `steel_rope` (class SteelRopeItem extends Item, stack size 16) in ModItems and add it to the creative tab list.
2. Model: src/main/resources/assets/sableseas/models/item/steel_rope.json (parent "item/generated", texture "sableseas:item/steel_rope").
3. Texture: copy or adapt `create-aeronautics-1.3.2-decompiled/simulated/assets/simulated/textures/item/rope_coupling.png` to src/main/resources/assets/sableseas/textures/item/steel_rope.png (or generate a steel/dark-grey shaded variant of the rope coupling).
4. Shaped recipe src/main/resources/data/sableseas/recipe/steel_rope.json: 3 iron ingots in a column + 2 strings (pattern [" S ","ISI"," S "] with I = c:ingots/iron, S = c:strings, result 2x sableseas:steel_rope).
5. Lang key: item.sableseas.steel_rope = "Steel Rope".
6. Expose constants MAX_ROPE_LENGTH = 48.0 and BREAK_FORCE = 120_000.0 in a helper class SteelRopeStats.
Run ./gradlew compileJava --no-daemon. Report.
```

### M6.3 – Matemática pura da âncora/tether + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.3: Create the pure math for the anchor tether and test it.

Create src/main/java/com/toin/piratesableseas/anchor/AnchorTetherMath.java (no Minecraft imports; use plain doubles or org.joml Vector3d which is already on the classpath via Sable usage, prefer plain doubles).
Static methods:
 - `static double[] tetherForce(double ax, double ay, double az, double px, double py, double pz, double vx, double vy, double vz, double ropeLength, double stiffness, double damping)`: anchor point A, ship attach point P, ship point velocity V. If |P-A| <= ropeLength return {0,0,0} (slack rope). Else stretch = |P-A| - ropeLength; direction d = (A-P)/|A-P|; force = d*stretch*stiffness - damping * (V·(-d) clamped >=0) * d_toward... Implement as: spring along d, plus damping only on the velocity component moving AWAY from the anchor (v_away = V·(-d), if v_away>0 force += d * (-?)...). Document the formula in Javadoc; result must pull the ship toward A and oppose outward velocity, never push it away.
 - `static double[] horizontalDrag(double vx, double vz, double coefficient)` -> returns {-vx*coefficient, -vz*coefficient} (anchor "brake" when grounded).
 - `static double nextRopeLength(double current, double max, double speed, boolean lowering)` -> clamps to [0,max].
Create src/test/java/com/toin/piratesableseas/anchor/AnchorTetherMathTest.java: slack rope gives zero force; taut rope gives force pointing toward the anchor; outward velocity increases the force magnitude, inward velocity does not reduce it below the pure spring; horizontalDrag opposes velocity; nextRopeLength clamps.
Run ./gradlew test --no-daemon. Report.
```

### M6.4 – Bloco âncora + BlockEntity (estado, sem física) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.4: Add the Anchor block and block entity inspired by RopeConnectorBlock.

Use the configured Blockbench desktop MCP from https://github.com/jasonjgardner/blockbench-mcp-plugin. Discover the tools exposed in the current session and confirm the connection; do not assume tool names or APIs from another Blockbench MCP. Create and texture a Minecraft Java block model for the anchor mechanism, compatible with the existing asset conventions. Save an editable source, visually inspect it with an available preview or screenshot tool, export the model and textures, and integrate the game-ready assets. If the plugin or a required capability is unavailable, report the blocker; do not claim visual inspection was performed.

Read: registry/ModBlocks.java, ModItems.java, ModBlockEntities.java (M6.1), anchor/AnchorTetherMath.java (M6.3), create-aeronautics-1.3.2-decompiled/simulated/dev/simulated_team/simulated/content/blocks/rope/rope_connector/RopeConnectorBlock.java, RopeConnectorBlockEntity.java.
Do:
1. Block `anchor` (class anchor/AnchorBlock extends BaseEntityBlock, hardness 4, requires tool, sound METAL, properties via BlockBehaviour.Properties.of()). Implement codec(), getRenderShape -> MODEL, newBlockEntity.
2. BlockEntity anchor/AnchorBlockEntity with fields: enum State {RAISED, LOWERING, GROUNDED, RAISING}, double ropeLength (current), double maxRopeLength = 48, double headWorldX/Y/Z (only valid when GROUNDED), boolean powered. Save/load with saveAdditional/loadAdditional (1.21.1 signatures take HolderLookup.Provider) and sync to clients with getUpdateTag/getUpdatePacket (ClientboundBlockEntityDataPacket.create(this)).
3. Interaction: AnchorBlock.useWithoutItem (server side): toggle: RAISED/RAISING -> LOWERING, LOWERING/GROUNDED -> RAISING; send a chat actionbar message "Anchor lowering"/"Anchor raising". neighborChanged: on redstone rising edge do the same toggle. If player right-clicks with sableseas:steel_rope, link or adjust rope length.
4. A static ticker (BlockEntityTicker server side only) that: when LOWERING: ropeLength = AnchorTetherMath.nextRopeLength(ropeLength, max, 0.25, true); when RAISING: decrease to 0 then state RAISED. NO ground detection yet. setChanged + sendBlockUpdated when state changes.
5. Register block, BlockItem (add to creative tab), BlockEntityType. Add blockstates/anchor.json, the exported models/block/anchor.json and its textures, models/item/anchor.json (parent block), loot table data/sableseas/loot_table/blocks/anchor.json (drops itself), lang "block.sableseas.anchor" = "Anchor", recipe data/sableseas/recipe/anchor.json (shaped: 5 iron ingots in a V + 1 sableseas:steel_rope on top centre, result 1 anchor).
Run ./gradlew compileJava --no-daemon. Report.
```

### M6.5 – Detecção de chão (mundo) com Sable — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.5: Make the anchor detect the ground in WORLD space even when the block sits on a moving sublevel.

Read: docs/notes/M6_rope_research.md (pose access), compat/aeronautics/SableSubLevelHandler.java (getPose, getPositionFromPose, getOrientationFromPose, transformVector, how it finds the sublevel containing a block position: grep "getContaining").
Do:
1. In SableSubLevelHandler add PUBLIC static helpers (reflection style of the file): `Vector3d localToWorld(Level level, Vec3 localPos)` and `Vector3d worldToLocal(Level level, Vec3 worldPos, BlockPos referenceLocalBlock)` and `Quaterniond getOrientationFor(Level level, BlockPos localBlock)` (return null when the block is not in a sublevel; then the block position is already world space: callers must handle null by using the position as is). Use the existing private helpers; do not duplicate reflection code.
2. In AnchorBlockEntity ticker (server): compute world start S = localToWorld(block centre). The anchor head falls straight DOWN in WORLD space (0,-1,0). While LOWERING each tick: headY = S.y - ropeLength; check the block at (S.x, headY - 0.5, S.z) with level.getBlockState: if it is solid (blocksMotion) OR below the min build height, OR is a water/lava fluid block whose block below is solid, then state = GROUNDED and store head world X/Y/Z (X,Z = S.x,S.z at the moment of grounding; Y = ground top). Also stop at maxRopeLength: state = GROUNDED with the head hanging free is NOT allowed; instead set state RAISING and send the player an actionbar "Anchor cannot reach the seabed".
3. When RAISING the head world position is irrelevant. When block removed or sublevel destroyed nothing else is needed.
Run ./gradlew compileJava --no-daemon. Report.
```

### M6.6 – Força de tração no navio — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.6: Apply the tether force to the ship when the anchor is GROUNDED.

Read: SableSubLevelHandler.applyImpulseToPhysicsHandle (private; lines ~1063-1100), getRigidBodyHandle, getVelocities, getMass; anchor/AnchorBlockEntity.java; anchor/AnchorTetherMath.java.
Do:
1. Make a PUBLIC wrapper in SableSubLevelHandler: `public static void applyForceAtWorldPoint(ServerLevel level, BlockPos localBlock, double fx, double fy, double fz, double px, double py, double pz, double dt)` that finds the sublevel containing localBlock, its handle, and calls applyImpulseToPhysicsHandle with impulse = force*dt (reuse the existing method signature; read how other callers use it).
2. In AnchorBlockEntity server ticker, when state == GROUNDED: P = world position of the block; V = point velocity of the ship at P (use getVelocities and v + omega x r if the file already has such code; otherwise use linear velocity only); F = AnchorTetherMath.tetherForce(head, P, V, ropeLength, stiffness = 4.0 * mass, damping = 1.5 * mass) ; add horizontal brake AnchorTetherMath.horizontalDrag(V.x, V.z, 0.6 * mass) only when the ship is within 1 block of the rope length. Call applyForceAtWorldPoint with dt = 1/20.
3. Mass: use SableSubLevelHandler.getMass(subLevel) (make a small public accessor if needed). Cap |F| at 40 * mass per tick to avoid instability.
4. If more than one anchor is grounded on the same ship, both apply (no special handling).
Run ./gradlew compileJava test --no-daemon. Report.
```

### M6.7 – Render da corda e da âncora (Adaptado de RopeStrandRenderer) — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M6.7: Render the anchor head and the steel rope strand.

Use the configured Blockbench desktop MCP from https://github.com/jasonjgardner/blockbench-mcp-plugin. Discover the tools exposed in the current session and confirm the connection; do not assume tool names or APIs from another Blockbench MCP. Create and texture a Minecraft-compatible anchor-head model, save an editable source, visually inspect it with an available preview or screenshot tool, and export game-ready assets. Integrate it with the moving head renderer, checking scale and orientation in game. Keep the variable-length rope procedural. If the plugin or a required capability is unavailable, report the blocker and do not claim visual checks were performed.

Read: docs/notes/M6_rope_research.md, anchor/AnchorBlockEntity.java, create-aeronautics-1.3.2-decompiled/simulated/dev/simulated_team/simulated/content/blocks/rope/strand/client/RopeStrandRenderer.java, RopeConnectorRenderer.java.
Do:
1. Create client/AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity>. Register it with EntityRenderersEvent.RegisterRenderers on the mod event bus inside SableSeasClient.init.
2. The rope is rendered as a ribbon or strand (width 0.08 m) drawn from the block attachment point to the anchor head in world space, following the quad ribbon techniques from RopeStrandRenderer.
3. Head position (client): if state is GROUNDED use the stored head world position converted to the block's local space with SableSubLevelHandler.worldToLocal (null sublevel -> same space); otherwise head = block centre + (0, -ropeLength, 0) in WORLD down converted likewise. Use RenderType.entityCutout with the steel rope texture (sableseas:textures/item/steel_rope.png or textures/block/steel_rope.png) or RenderType.lines if needed. Light = LevelRenderer.getLightColor at the block.
4. The head: render the exported anchor-head model at the head position, approximately 0.5 m in size, using the appropriate existing Minecraft rendering APIs.
5. getRenderBoundingBox: override `getRenderBoundingBox(AnchorBlockEntity)` returning an AABB expanding from the block to the anchor head, ensuring it is never culled off-screen.
Run ./gradlew compileJava --no-daemon. Report. Then add docs/notes/M6_manual_qa.md: place anchor on a Sable ship; right click lowers; head touches seabed; ship stops drifting with M5 currents on; right click again raises; save/reload world keeps GROUNDED state.
Also, at the end of your response, provide a brief summary and a mini-tutorial (anchor crafting recipes, how to place and operate the anchor on a ship, redstone integration, controls) covering everything added and modified in milestone M6.
```

---

# M7 – 🔴 Oclusão da água dentro do casco

**Objetivo:** com o casco abaixo do nível do mar, **nem a malha do oceano, nem a física/efeitos de água** devem existir dentro do navio (mesmo oco). O jogador anda livremente por dentro sem nadar, sem tela azul e sem ver ondas.

**Design adotado (para o modelo fraco seguir):**
- Cada sublevel tem um **`HullInteriorMap`**: um bitset de células locais (x,y,z do bloco no espaço do sublevel) classificadas como **interior**.
- Classificação por **leque de raios** por célula não-sólida: dispara raios axiais horizontais (±X, ±Z) e diagonais (4) até `maxRayLength` (32). Se **≥ 6 de 8** raios acertam sólido **e** existe sólido abaixo na mesma coluna (piso/quilha) → célula **interior**. Isso tolera buracos pequenos/portas e convés aberto sem exigir selamento perfeito (um buraco de 1 bloco ainda é "interior" – o alagamento do M8 cuida da entrada d'água).
- Consulta mundo→local usa a pose do sublevel (reflection existente).
- Visual: no `OceanRenderer`, **quads cujos 4 cantos + centro caem em células interiores são omitidos**; opcional (M7.8) refinamento no shader.
- Física/efeitos: mixins consultam `HullInteriorQuery.isDryInterior(level, x, y, z)`.

### M7.1 – Mapa de interior puro + testes — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.1: Create HullInteriorMap (pure Java, unit-tested). No Sable/Minecraft imports.

Create src/main/java/com/toin/piratesableseas/hull/HullInteriorMap.java:
 - `@FunctionalInterface public interface SolidQuery { boolean isSolid(int x, int y, int z); }` (nested).
 - Constructor-less factory: `public static HullInteriorMap compute(SolidQuery solid, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int maxRayLength, int minRayHits)` building a BitSet over the box [min..max] (inclusive) where bit index = ((y-minY)*sizeZ + (z-minZ))*sizeX + (x-minX).
 - For each NON-solid cell: count hits among 8 horizontal rays (dirs: +x,-x,+z,-z,+x+z,+x-z,-x+z,-x-z; step through integer cells, diagonal steps move both coordinates) that reach a solid cell within maxRayLength (stop when leaving the box: no hit). Cell is interior if hits >= minRayHits AND there is a solid cell somewhere below it in the same column inside the box. Default values used by callers: maxRayLength 32, minRayHits 6.
 - Accessors: `boolean isInterior(int x, int y, int z)` (false outside the box), `int interiorCount()`, box getters, `long version` field set from a constructor argument `long version` (callers pass game time).
 - Complexity note in Javadoc; computing must be O(cells * 8 * maxRayLength) worst-case; optimise by skipping columns that have no solid cell at all in the box.
Create src/test/java/com/toin/piratesableseas/hull/HullInteriorMapTest.java with synthetic ships built from a boolean 3D array: (a) closed 9x4x5 hull with floor and walls and NO roof -> cells inside are interior, cells outside are not; (b) same hull with a 1-block hole in a wall -> inner cells still interior; (c) a hull without floor -> no interior; (d) a flat plank (no walls) -> no interior; (e) two separated rooms both interior.
Run ./gradlew test --no-daemon. Report.
```

### M7.2 – Gerenciador por sublevel (cache + recomputação) — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.2: Create HullInteriorManager that owns a HullInteriorMap per sublevel and refreshes it when blocks change. Works on server AND client.

Read: compat/aeronautics/SableSubLevelHandler.java: generateHullData (lines ~1493-1666: how it reads the sublevel's blocks, bounding box, caching by gameTime), CachedHullData, getAllSubLevels, isValidBoundingBox; docs/notes/M6_rope_research.md section 3 (sublevel unique id and pose).
Do:
1. Create hull/HullInteriorManager.java with `public static HullInteriorMap getOrCompute(Level level, Object subLevel, long gameTime)`; cache in a ConcurrentHashMap keyed by the sublevel's unique id (or System.identityHashCode if no id) with a recompute interval of 40 ticks (and immediately when the bounding box changed). Use the same SolidQuery source as generateHullData (the sublevel's plot blocks: BlockState.blocksMotion()). Run the compute on the calling thread only if the box has <= 20_000 cells; otherwise submit to a single daemon background thread and keep returning the previous map (or null) until ready.
2. Remove entries for removed sublevels (use isRemoved(subLevel)) in a `cleanup(Level)` method called from SableSubLevelHandler.onServerLevelTick and onClientTick every 200 ticks.
3. Memory: cap the cache at 64 maps (LRU eviction).
4. Never throw: wrap in try/catch(Throwable) and return null on failure.
Do not use it anywhere yet. Run ./gradlew compileJava --no-daemon. Report.
```

### M7.3 – API de consulta mundo → célula — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.3: Create the world-space query API and its pure math test.

Read: hull/HullInteriorManager.java, hull/HullInteriorMap.java, SableSubLevelHandler public helpers added in M6.5 (localToWorld, worldToLocal, getOrientationFor) – if M6.5 was not done, add equivalent PUBLIC reflection helpers `worldToLocal(Object subLevel, double x, double y, double z)` into SableSubLevelHandler using getPose.
Do:
1. Create hull/HullInteriorQuery.java: `public static boolean isDryInterior(Level level, double x, double y, double z)`: (a) quick reject if no sublevels exist in level (cache a boolean per tick); (b) iterate sublevels whose world-space bounding sphere/AABB (from CachedHullData or pose position + radius) contains the point (use preallocated Vector3d via ThreadLocal, NO allocation per call); (c) convert point to the sublevel local space; (d) look up HullInteriorMap.isInterior(floor(lx), floor(ly), floor(lz)). Also `isDryInteriorAabb(Level, AABB)` returning true only if the entity's centre and eye points are both interior.
2. Pure helper hull/HullTransformMath.java (no Minecraft imports): `static void worldToLocal(double px,py,pz, double ox,oy,oz, double qx,qy,qz,qw, double[] out)` inverse-rotating (p - o) by quaternion q. Unit test hull/HullTransformMathTest.java: identity pose; 90° yaw rotation; round trip with a known forward transform.
3. Performance rule: the whole isDryInterior call must cost ~O(number of nearby sublevels) with zero allocations; add a comment on that.
Run ./gradlew test --no-daemon. Report.
```

### M7.4 – Física: entidades dentro do casco não ficam na água — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.4: Entities inside a dry hull interior must not be in water physically.

Read: mixin/EntityWaveMixin.java (injections: isInWater, isEyeInFluid, getFluidHeight, updateFluidHeightAndDoFluidPushing), mixin/PlayerWaveMixin.java (injectWaveHydrodynamics, travel), mixin/BoatWaveMixin.java (getStatus, checkInWater, isUnderwater injection).
Important: the REAL water source blocks of the ocean physically exist in the world where the ship hull is, so vanilla fluid checks would say "in water" too. We must also override vanilla.
Do:
1. In each injection above that returns/sets a fluid state for an entity, add an EARLY RETURN at HEAD: if HullInteriorQuery.isDryInterior(level, x, feetY + 0.1, z) (use eye position for isEyeInFluid) then: isInWater -> false, isEyeInFluid(water) -> false, getFluidHeight(water) -> 0.0, updateFluidHeightAndDoFluidPushing(water) -> false (and set the entity's fluidHeight map entry for water to 0 if the mixin has access, mimic what vanilla does when not in fluid), PlayerWaveMixin travel: skip the hydrodynamics code, BoatWaveMixin: treat as not in ocean waves (boats are not inside hulls normally; only guard to avoid crashes).
2. Only apply to FluidTags.WATER queries; lava untouched.
3. Make the check cheap: do the interior query only if entity.level() has sublevels (HullInteriorQuery does the quick reject) and only on both sides identically.
4. Also add `@Inject` into Entity#isInWaterOrBubble / isInWaterRainOrBubble ONLY if they do not already call isInWater() internally (check Minecraft 1.21.1 source behaviour by reasoning; if they call isInWater() skip).
Run ./gradlew compileJava test --no-daemon. Report.
```

### M7.5 – Câmera, neblina e overlay azul — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.5: No underwater camera effects (fog tint, blue overlay, bobbing) while the camera is in a dry hull interior.

Read: mixin/client/CameraWaveMixin.java, client/SableSeasClient.java (onComputeFogColor, onRenderFog), mixin/client/LevelWaveMixin.java.
Do: in CameraWaveMixin and the two fog handlers, return early (leave the vanilla/default values untouched, i.e. treat the camera as NOT underwater) when HullInteriorQuery.isDryInterior(level, cam.x, cam.y, cam.z). Also, vanilla's underwater screen overlay uses player.isEyeInFluid(WATER), already handled by M7.4; verify by reading how ScreenEffectRenderer is hooked (if there is a mixin for the overlay in this project, add the check there too). Also check Camera#getFluidInCamera/FogType: if CameraWaveMixin overrides it, add the same guard.
Run ./gradlew compileJava --no-daemon. Report.
```

### M7.6 – Visual: omitir malha do oceano dentro do casco — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.6: In OceanRenderer, skip ocean surface quads that lie inside a dry hull interior (CPU culling, conservative).

Read: client/OceanRenderer.java: the quad emission loops of Ring 0 and Ring 1 (renderQuadTop / foam quad emission), and hull/HullInteriorQuery.java. Respect the project rules: NO allocations in vertex loops.
Do:
1. Add a pre-allocated boolean array interior0 (and interior1) sized like isWaterCol0/1 (max sizes). Per frame, BEFORE the quad loops, if HullInteriorQuery has any sublevel near the camera (add `HullInteriorQuery.hasNearbySubLevels(Level, camX, camZ, radius)` cached per tick), fill interior0[idx] for each vertex of Ring 0 (and Ring 1) = HullInteriorQuery.isDryInterior(level, wx, vertY, wz) where vertY is the vertex's water surface Y. Otherwise skip the whole step (fast path: zero cost when no ships).
2. In the quad loops: omit the top quad (and any foam quads, including storm foam if M11 is present, and the bottom face) when ALL FOUR corner vertices have interior=true. Quads with some interior corners are still drawn (conservative so no gaps appear outside the hull).
3. Ring 2 is never culled.
4. Also skip foam injection into FoamField and wake/splash particles whose position is a dry interior: find where SableSubLevelHandler.spawnDropSplash/spawnBowSplash/spawnImpactEffects and FoamField.injectFoam are called for hull points and add `if (HullInteriorQuery.isDryInterior(level, x, y, z)) return;` at the top of the spawn functions.
Run ./gradlew compileJava --no-daemon. Report.
```

### M7.7 – Vanilla/Sodium: faces de água reais dentro do casco — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.7: Make sure vanilla/Sodium water blocks do not show inside the hull either.

Read: mixin/client/VanillaFluidRenderMixin.java, SodiumFluidRenderMixin.java and OceanEnvironment.isOpenOceanWaterSurface.
Context: UP faces of ocean water at seaY-1 are already culled in open ocean. But inside a hull that is partially outside the "open ocean" classification (e.g. a hull in shallow/coastal water where factor is 0) vanilla flat water would render inside the ship.
Do: in both mixins, additionally cull ALL faces of a water block whose centre is a dry hull interior (HullInteriorQuery.isDryInterior(level, x+0.5, y+0.5, z+0.5)). Careful: chunk meshing runs on worker threads; HullInteriorQuery must be thread-safe (it reads cached maps only; make sure it never calls into Minecraft main-thread-only state – if it does, add a thread-safe path using only the cached HullInteriorMap and pose snapshot stored in a volatile field updated each client tick). Mark clearly with comments.
Additionally, chunk meshes are cached: when interior maps change or the ship moves, meshes are NOT rebuilt, so this step only helps for static hulls. Add a TODO comment documenting this limitation and do NOT attempt re-meshing.
Run ./gradlew compileJava --no-daemon. Report; if thread-safety cannot be guaranteed, revert your changes and report why.
```

### M7.8 – (Opcional) Refinamento no shader — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.8 (OPTIONAL, only if CPU quad culling leaves visible jagged water edges inside hulls): Per-fragment discard in the ocean shaders.

Read: client/OceanRenderer.java (RenderType setup), client/OceanFoamRenderType.java, shaders core/ocean_wave.* and ocean_foam.* (.json uniform lists), client/IrisCompat.java.
Do:
1. Choose the simplest approach: pass ONE uniform array of up to 4 oriented boxes (center vec3, inverse-rotation mat3, half-extents vec3) describing the nearest sublevels' hull BOUNDING boxes shrunk by 0.5 block, plus `HullCount`. Declare them in both .json files (type float, count) – look at how existing uniforms are declared there.
2. In the fragment shaders: transform the fragment WORLD position (camera-relative + camera pos uniform; add what is missing) into each box local space; if inside the shrunk box AND below sea level + 2 -> `discard`.
3. Set the uniforms from OceanRenderer each frame using the pre-allocated arrays (Shader.getUniform(...).set(...)).
4. With an Iris shader pack active, this path is unavailable: keep relying on CPU culling.
Because this uses a bounding box (not the real room shapes) the result is only correct for convex ships. State this limitation in a comment. Run ./gradlew compileJava --no-daemon. Report.
```

### M7.9 – Checklist manual M7 — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M7.9: Write docs/notes/M7_manual_qa.md (no code). Contents, as a checkbox list: (1) Build a hollow wooden hull with a floor, walls and open deck on a Sable ship, float it: ocean surface does not appear inside; (2) walk inside while the keel is 3 blocks under the sea: no swimming, no blue overlay, no bubbles; (3) stand at the open deck edge: normal behaviour; (4) enter water outside the hull: swimming works; (5) hull with a 1-block hole is still "dry" visually (flooding comes in M8); (6) move the ship at speed and rotate it: culled quads follow without flicker; (7) a plain raft (no walls) shows normal water between planks; (8) 20 ships nearby do not drop FPS below 80% of baseline. List any failures as TODOs.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how to build a sealed ship hull, what to expect when walking inside below sea level, limitations) covering everything added and modified in milestone M7.
```

---

# M8 – 🔴 Alagamento do casco + balde

**Objetivo:** buraco no casco abaixo do nível do mar → a água **entra aos poucos** (camadas finas por célula, estilo Flowing Fluids, nunca um bloco cheio de uma vez), o peso extra faz o navio **afundar**. O jogador **retira a água com balde vazio** e **joga a água do balde longe com Shift + botão direito**.

**Design adotado:**
- `FloodGrid` por navio: `byte[]/float[]` por célula **interior** (mesmo box do `HullInteriorMap`), valor 0..1 de preenchimento. Gravidade = **eixo −Y local do navio** (simplificação: ignora inclinação; documentado).
- **Aberturas**: célula interior vizinha (face a face) de célula **não-sólida e não-interior** (= exterior) cujo centro (em mundo) está **abaixo da superfície do mar** naquele ponto (altura Gerstner). Vazão `q = k * sqrt(head)` por abertura, limitada à capacidade; fluxo inverso se a água interna estiver mais alta que a externa (navio drena).
- Simulação servidor a cada 2 ticks; **peso** = soma da água × massa por célula, aplicado como força para baixo no centro de massa; sincronização por **deltas** para clientes.
- Render: quads finos (altura = nível da célula) no espaço do sublevel.

### M8.1 – FloodGrid puro + testes — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.1: Create the pure flooding simulation (no Minecraft/Sable imports) with tests.

Create src/main/java/com/toin/piratesableseas/flood/FloodGrid.java:
 - Constructor `FloodGrid(HullInteriorMap interior)` (read-only reference to hull/HullInteriorMap from M7.1). Water storage: float[] level (0..1 per cell, same indexing as the map; expose `int index(x,y,z)`; public `float get(int x,int y,int z)`, `void set(...)`, `float totalVolume()` = sum of levels).
 - `public interface InflowSource { double headAt(int x, int y, int z); }` : for an EXTERIOR non-solid neighbour cell returns the water head in blocks (>0 means that outside cell is under sea water by that many blocks, <=0 dry). Also `public interface SolidQuery` reuse HullInteriorMap.SolidQuery.
 - `public boolean step(HullInteriorMap.SolidQuery solid, InflowSource sea, double dt, double k)`: one simulation step, returns true if any level changed by > 0.001:
     1. For each interior cell with an exterior non-solid face neighbour with head h > 0 (opening): inflow = min(1 - level, k * sqrt(h) * dt). If the interior level (in blocks above the cell bottom) + cell Y exceeds the outside surface, outflow instead. Openings are only horizontal and vertical (6-neighbourhood).
     2. Vertical settling: each cell with water and a non-solid interior cell below with free capacity moves water down: move = min(level, 1 - below.level, 0.5).
     3. Horizontal equalisation: for each of the 4 horizontal interior non-solid neighbours of a cell whose level is higher by more than 0.02 and whose cell below is full or solid: move = (diff) * 0.25 (conserve mass; process in a deterministic order, use a second buffer to avoid order bias).
   Conservation: aside from openings, total volume must be conserved within 1e-4.
 - `float[] snapshot()` / `void load(float[] data)` for persistence.
Tests src/test/java/com/toin/piratesableseas/flood/FloodGridTest.java using the synthetic hull of M7.1 tests: (a) sealed hull with no openings, no water ever appears; (b) 1-block hole under sea (head 2.0): after N steps the total volume grows monotonic and slowly (< 0.5 cell/s at dt=0.1,k=0.3) and the lowest cells fill first; (c) water spreads horizontally across the floor, not stacked in one column; (d) conservation with openings disabled (pre-fill then step); (e) with sea head <= 0 at the hole, water drains out.
Run ./gradlew test --no-daemon. Report.
```

### M8.2 – Gerenciador servidor (por navio) + peso — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.2: Server-side flood manager per sublevel + weight.

Read: flood/FloodGrid.java, hull/HullInteriorManager.java, hull/HullTransformMath.java, compat/aeronautics/SableSubLevelHandler.java (onServerLevelTick, processSubLevels, applyImpulseToPhysicsHandle, getMass, getCenterOfMass, getPose), ocean/GerstnerOcean.java (how SableSubLevelHandler.sampleHullPointWater gets the sea height at a world x,z).
Do:
1. Create flood/ShipFloodManager.java (static): `Map<id, ShipFlood>` where ShipFlood holds FloodGrid, the HullInteriorMap version it was built for, a tick counter. `public static void tick(ServerLevel level, Object subLevel, long gameTime)` called from SableSubLevelHandler.processSubLevels for each sublevel: every 2 ticks run FloodGrid.step with dt = 0.1, k from config. If the HullInteriorMap instance changed (new version), create a new FloodGrid and copy over levels for cells that still are interior (water in cells that stopped being interior is dropped).
2. InflowSource implementation: for an exterior cell (local x,y,z) compute its WORLD centre with the pose (HullTransformMath inverse in reverse: write the forward transform helper `localToWorld` if missing, pure and tested in HullTransformMathTest), sample the sea surface height there with the same sampler as hydrodynamics (GerstnerOcean wave height at world x,z, wave factor included) and return head = surfaceY - cellWorldCentreY (+0.5 if centre is above the cell bottom, keep it simple: head = surfaceY - (centreY - 0.5)).
3. Weight: totalVolume * WATER_MASS_PER_CELL (config default 1000.0 mass units/cell; SableSubLevelHandler.getMass defines the unit: read it and adapt so that a fully flooded 100-cell hull adds roughly the hull's own mass * 0.5, document the formula) as a constant DOWNWARD force at the world position of the water's centre of mass (average of cell centres weighted by level, transformed to world). Apply with applyImpulseToPhysicsHandle every tick using impulse = force * (1/20).
4. Config: add to SableSeasConfig a COMMON/SERVER ModConfigSpec section? Use a separate static SERVER spec `SableSeasConfig.SERVER_SPEC` with floodingEnabled (true), floodRate k (0.3), waterMassPerCell (1000.0), registered with ModConfig.Type.SERVER in SableSeasMod.
5. Persistence: create flood/FloodSavedData extends SavedData keyed in ServerLevel.getDataStorage() holding a Map<UUID-or-string id, float[] levels> (store as byte[] quantised to 0..255 to keep NBT small); load on first access, save on level save by marking dirty every 100 ticks when changed.
Do not sync to clients yet. Run ./gradlew compileJava test --no-daemon. Report.
```

### M8.3 – Sincronização com clientes — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.3: Network sync of flood levels.

Read: network/FoamConfigSyncPayload.java (payload structure), SableSeasMod.registerPayloads, flood/ShipFloodManager.java.
Do:
1. Create network/FloodSyncPayload implements CustomPacketPayload: fields: String shipId, int boxMinX/Y/Z, int sizeX/Y/Z, boolean full, int[] indices (changed cells; empty when full), byte[] values (0..255 quantised levels; for a full snapshot values.length == sizeX*sizeY*sizeZ). STREAM_CODEC with ByteBufCodecs; limit arrays to 65536 entries.
2. Server side in ShipFloodManager: after each step, compute the cells whose quantised value changed since the last sent state; every 4 ticks send a delta payload to players tracking/near the ship (use PacketDistributor.sendToPlayersInDimension if there is no tracking helper, limiting to players within 128 blocks). Send a full snapshot to a player when they log in (onPlayerLoggedIn) or when the box dimensions changed.
3. Client: create flood/ClientFloodCache with a Map<String, ClientFlood> (box + float[] levels) updated by the payload handler (enqueueWork on main thread); clear it when the level changes (hook ClientPlayerNetworkEvent.LoggingOut). Expose `static ClientFlood get(String shipId)`.
4. Register the payload in SableSeasMod.registerPayloads (playToClient).
Run ./gradlew compileJava --no-daemon. Report.
```

### M8.4 – Render: água fina no chão do casco — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.4: Render the thin flood water layers inside ships on the client.

Read: flood/ClientFloodCache.java, client/OceanRenderer.java (RenderLevelStageEvent usage, renderQuadTop for the vertex format and biome water tint), compat/aeronautics/SableSubLevelHandler (client pose: processClientSubLevel, getPose), mixin/client/CameraWaveMixin.
Do:
1. Create client/FloodRenderer.java, registered on the NeoForge event bus in SableSeasClient.init for RenderLevelStageEvent at Stage.AFTER_TRANSLUCENT_BLOCKS (same stage OceanRenderer uses).
2. For each sublevel near the camera that has a ClientFlood: push the pose (translate by the interpolated sublevel position relative to the camera, rotate by its orientation quaternion; use the same pose source the project already has for client sublevels), then for every cell with level > 0.03 whose cell below is solid OR full (level >= 0.98) draw ONE horizontal quad at height = cellY + min(level, 0.95) * 0.9 (thin layer) using the water sprite (minecraft:block/water_still) via RenderType.translucent(), the biome water colour (reuse OceanRenderer's colour code) at ~0.8 alpha, light from the level at the cell (fallback full-bright 15 if unavailable). Add small vertical side quads only when the neighbour cell is dry-but-not-solid to avoid hover-looking edges? NO: skip sides (keep it simple).
3. Zero allocation per cell: reuse a single PoseStack frame and loop over primitive arrays. Cap at 4096 quads per ship per frame.
4. Cull ships farther than 96 blocks.
Run ./gradlew compileJava --no-daemon. Report.
```

### M8.5 – Interação: vadear, nadar e overlay dentro da água do navio — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.5: Make flood water affect entities (wading, swimming, eye overlay) – server and client identically.

Read: hull/HullInteriorQuery.java, flood/ShipFloodManager.java (server levels) and flood/ClientFloodCache.java (client levels), mixin/EntityWaveMixin.java and PlayerWaveMixin.java (M7.4 early returns added there).
Do:
1. Add `public static float HullInteriorQuery.floodLevelAt(Level level, double x, double y, double z)` returning the flood level (0..1) of the cell containing the point (server: ShipFloodManager; client: ClientFloodCache; 0 if not in a ship or no water). Zero allocation.
2. In the M7.4 early-return blocks: instead of returning "not in water" unconditionally for dry interiors, compute `f = floodLevelAt(feet)`. If f < 0.4 -> keep "not in water" but apply wading slow-down: multiply horizontal deltaMovement by (1 - 0.35*f) in PlayerWaveMixin travel. If f >= 0.4 and the cell above is also flooded or f >= 0.9 -> behave as in water: isInWater true, getFluidHeight = f (cell-local) so swimming works. isEyeInFluid(water) = true only if floodLevelAt(eye) >= 0.7.
3. Keep the ocean water (outside) logic untouched.
Run ./gradlew compileJava --no-daemon. Report.
```

### M8.6 – Balde: retirar a água do casco — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.6: Let players scoop flood water with an empty bucket.

Read: flood/ShipFloodManager.java, hull/HullInteriorQuery.java, network/FloodSyncPayload (sync is automatic after server changes).
Do:
1. In a new class flood/FloodBucketEvents (register on NeoForge.EVENT_BUS in SableSeasMod) handle PlayerInteractEvent.RightClickItem and RightClickBlock (server side only) when the player's held item is Items.BUCKET (empty) AND the player is standing inside a ship hull interior (HullInteriorQuery.isDryInterior at the player's position).
2. Find the target cell: ray trace the player's look vector up to 4.5 blocks in WORLD space ignoring fluids; convert the hit point (or the cell at the player's feet if nothing hit) to the ship's local cell via SableSubLevelHandler worldToLocal. Collect water from cells within a 5x3x5 box around that cell (nearest first) into an accumulator until it reaches 1.0.
3. If the collected total >= 1.0: remove exactly that amount from those cells (clamp each to >= 0), mark the FloodGrid dirty for sync, replace the empty bucket with a minecraft:water_bucket (respect creative mode: do not consume; give the water bucket via ItemUtils.createFilledResult), play SoundEvents.BUCKET_FILL, cancel the event (so vanilla does not also act), swing arm. Else send an actionbar message "Not enough water here" and do nothing.
4. Add a public method ShipFloodManager.drain(ServerLevel, String shipId, int cellIndex, float amount) used by the above.
Run ./gradlew compileJava --no-daemon. Report.
```

### M8.7 – Balde: jogar a água longe (Shift + botão direito) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.7: Throw the water of a water bucket far away with Shift + right click.

Read: registry/ModItems.java and ModBlocks.java (registries from M6.1; add a new DeferredRegister<EntityType<?>> ModEntities following the same pattern and call its register() in the SableSeasMod constructor).
Do:
1. Create entity/ThrownWaterEntity extends ThrowableProjectile (net.minecraft.world.entity.projectile.ThrowableProjectile): getDefaultGravity() = 0.06, tick: spawn WATER_SPLASH or DRIPPING_WATER particles each tick on the client. onHit (server): spawn 20 SPLASH particles at the hit location via ServerLevel.sendParticles, play SoundEvents.GENERIC_SPLASH, extinguish fire at the hit block position (if the block at hitPos or its neighbour is Blocks.FIRE, set it to air), then discard. It does NOT place any water block and does NOT add water to ships (the user wants the water thrown away).
2. Register EntityType `thrown_water` (MobCategory.MISC, size 0.25x0.25, clientTrackingRange 4, updateInterval 10) in ModEntities, and register the renderer with EntityRenderersEvent.RegisterRenderers in SableSeasClient using ThrownItemRenderer<ThrownWaterEntity> (implement ItemSupplier: getItem() returns new ItemStack(Items.WATER_BUCKET)). Make the entity implement net.minecraft.world.entity.projectile.ItemSupplier.
3. Event handler in a new class entity/ThrowWaterEvents (register on NeoForge.EVENT_BUS in SableSeasMod): on PlayerInteractEvent.RightClickItem AND PlayerInteractEvent.RightClickBlock, server side, when player.isShiftKeyDown() and the held item is Items.WATER_BUCKET: cancel the event (setCancellationResult(InteractionResult.SUCCESS)), spawn a ThrownWaterEntity at the eye position with shootFromRotation(player, xRot, yRot, 0.0F, 1.2F, 1.0F), replace the bucket with Items.BUCKET (not in creative), play SoundEvents.SPLASH_POTION_THROW, set item cooldown 10 ticks. Do not intercept when the player is NOT sneaking (vanilla water placing stays).
4. Lang key entity.sableseas.thrown_water = "Thrown Water".
Run ./gradlew compileJava --no-daemon. Report.
```

### M8.8 – Reparo: tampar o buraco e recomputar — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.8: Make sure plugging a hole and breaking hull blocks behave sensibly with flooding.

Read: hull/HullInteriorManager.java (refresh interval 40 ticks), flood/ShipFloodManager.java.
Do:
1. Expose `HullInteriorManager.invalidate(Level, Object subLevel)` that forces recompute on the next call. Call it from a NeoForge BlockEvent.EntityPlaceEvent and BlockEvent.BreakEvent handler (server side) when the block position belongs to a sublevel (Sable.HELPER.getContaining(level, pos) != null; this API is already used in OceanEnvironment.isInSubLevel).
2. In ShipFloodManager, when the new interior map differs, drop water only from cells that are no longer interior (already implemented in M8.2: verify with a unit test of the pure copy function `FloodGrid.remap(oldMap, oldLevels, newMap)` – add it to FloodGrid and test: levels preserved for cells interior in both maps, zero for the rest, total volume never increases).
3. Verify that after plugging the hole (no more openings) water stays in the hull and can be scooped (M8.6).
Run ./gradlew test --no-daemon. Report.
```

### M8.9 – Comandos de debug e checklist final — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M8.9: Add debug commands and the final QA checklist.

Read: command/WaveCommands.java style.
Do:
1. Add under /sableseas (permission level 2): "flood fill <amount 0..1>" fills all interior cells of the nearest ship (within 32 blocks) to that level; "flood clear" empties it; "flood status" prints the nearest ship's id, interior cell count, total volume and number of detected openings; "flood rate <double>" and "flood weight <double>" set the SERVER config values at runtime.
2. Write docs/notes/M8_manual_qa.md checklist: (1) sealed hull never floods; (2) punch a 1-block hole 2 blocks below sea level: water appears slowly as a thin film on the floor, not a full block; (3) ship gets visibly heavier and sinks lower over ~1-2 minutes; (4) plugging the hole stops the inflow; (5) empty bucket right click scoops water (needs >= 1.0 volume nearby); (6) Shift + right click with water bucket throws it ~8-12 blocks with splash particles; normal right click (no shift) still places water; (7) ocean water never appears inside the hull (M7) except the thin flood layer; (8) save/quit/reload keeps flood levels; (9) multiplayer: second player sees the same water layer.
Run ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how flooding works, debug commands, how to scoop water with a bucket and throw it far with Shift + Right Click) covering everything added and modified in milestone M8.
```

---

## Observações finais / riscos

- **M7/M8** dependem de leitura de blocos do plot do Sable por reflection; se M6.0 mostrar que a API direta é melhor, atualize os prompts M7.2/M7.3 antes de executar.
- A gravidade do alagamento usa o eixo −Y **local** do navio (simplificação): quando o navio inclina muito, a água não "escorre" para o lado baixo. Evolução futura: usar a gravidade em mundo.
- A detecção de interior por leque de raios é heurística: salões muito grandes abertos ao lado (ex.: convés sem muretas) podem ser classificados como exterior – isso é aceitável e ajustável por `minRayHits`/`maxRayLength`.
- Shift + clique direito com balde de água também intercepta o clique em blocos (conforme pedido). Se atrapalhar a construção, restrinja a só `RightClickItem` (ar).

---

# M9 – Transição suave de cor entre biomas aquáticos

**Contexto:** em `OceanRenderer.java` (~linha 200) a cor da água é lida UMA vez do bioma da câmera (`level.getBiome(mutPos).value().getWaterColor()` → `baseRed/baseGreen/baseBlue`) e aplicada a todos os vértices dos anéis. Por isso todas as ondas mudam de cor de uma vez e não dá para ver o próximo bioma de longe. Pode ser feita a qualquer momento (independente das outras metas).

### M9.1 – Cor por vértice com mistura entre biomas — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M9.1: Make the ocean water colour depend on the biome at each vertex, blended smoothly, instead of one colour for the whole ocean.

Read: src/main/java/com/toin/piratesableseas/client/OceanRenderer.java: the lines that compute `waterColor/baseRed/baseGreen/baseBlue` (~line 200), every use of baseRed/baseGreen/baseBlue in the Ring 0, Ring 1 and Ring 2 sampling passes, computeFoamVertexColor, and the vertex colour arrays (vertR0.. vertA0). Also check how Ring 1/2 currently get their colour (grep renderQuadTopUniformColor).
Do:
1. Add a small pure helper class src/main/java/com/toin/piratesableseas/client/WaterColorBlend.java (no Minecraft imports): `static int lerpRgb(int a, int b, float t)` and `static void smoothBlend(int[] colors, int count, ...)` is NOT needed; keep only lerpRgb plus a unit test src/test/java/com/toin/piratesableseas/client/WaterColorBlendTest.java (t=0 gives a, t=1 gives b, t=0.5 is the per-channel average, channels never overflow).
2. Add a pre-allocated int[] biomeColorGrid sized for a coarse grid: one sample per 8x8 blocks covering Ring 2's maximum extent (compute size from the existing max radius constants; allocate once as static final). Every frame (or every 10 frames if the camera moved less than 4 blocks since the last fill; keep lastFillX/Z fields) fill it with `level.getBiome(mutPos).value().getWaterColor()` using the existing mutPos at y = sea level - 1. Use the vanilla-style BLENDED colour is not required.
3. Add `private static int sampleWaterColor(float wx, float wz)`: bilinear interpolation of the 4 nearest grid cells using WaterColorBlend.lerpRgb (no allocations; return packed RGB int). Then write the result into the vertex colour: replace the single baseRed/Green/Blue by per-vertex values derived from sampleWaterColor(wx, wz) in Ring 0, Ring 1 and Ring 2 (including the arguments passed to computeFoamVertexColor and renderQuadTopUniformColor; if a ring uses one colour per quad, use the quad centre).
4. Because wave factor 0 columns near land are rendered by vanilla water (vanilla tints by its own biome blend), keep the grid sampling at sea level so the colours match at the seam; do not change anything else.
5. Rules: NO allocations in the vertex loops, wave height math untouched, shader packs path (Iris) unchanged.
Run ./gradlew compileJava test --no-daemon. Report which lines changed.
```

### M9.2 – Verificação manual — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M9.2: Write docs/notes/M9_manual_qa.md (no code) with this checklist: (1) fly/sail toward a border between a warm ocean and a cold ocean: the colour changes gradually over ~8-16 blocks and is visible from far away; (2) standing exactly on the border, the left and right waves have different colours; (3) no flicker or colour jumps while moving the camera; (4) the seam between the dynamic mesh and vanilla flat water near an island has no visible colour step; (5) FPS cost is under 1 ms per frame (compare with the previous build); (6) with an Iris shader pack nothing is broken.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how biome water color blending works, how to observe the smooth color gradient across ocean biome boundaries) covering everything added and modified in milestone M9.
```

---

# M10 – Ondas pontudas / cristas agudas seletivas (Sharp / Peaked Crests)

**Contexto:** atualmente todas as ondas usam perfil harmônico suave ($\cos\theta$), fazendo com que todas as cristas sejam arredondadas de maneira uniforme. Queremos que **algumas ondas** tenham cristas visivelmente **pontudas e agudas** (estilo *peaked trochoidal waves*), enquanto outras permanecem arredondadas e suaves, gerando variedade orgânica no oceano.
**Regra obrigatória de paridade (Regra 3):** a matemática de altura e normais em `OceanRenderer.java`, `GerstnerOcean.java` e `LevelWaveMixin.java` precisa ser idêntica. A função de perfil deve ser executada igualmente em `sampleRest` e em `getWaveHeightFast`.

### M10.1 – Helper puro de perfil de crista pontuda + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M10.1: Create WaveProfileMath pure static helper and unit tests. No Minecraft imports.

Create src/main/java/com/toin/piratesableseas/ocean/WaveProfileMath.java:
 - Pure static mathematical helper for crest sharpening.
 - `public static double peakedCos(double cosTheta, double sharpness)`:
   When sharpness <= 1.0: returns cosTheta unmodified.
   When sharpness > 1.0 (clamped max 3.0): applies a smooth crest-peaking transformation that sharpens positive peaks (crests) while keeping troughs smooth and ensuring f(theta=0) == 1.0, f(theta=PI) == -1.0. Formula:
     normalized = (cosTheta + 1.0) * 0.5; // in [0, 1]
     peaked = Math.pow(normalized, sharpness);
     return peaked * 2.0 - 1.0;
 - `public static double peakedDerivativeFactor(double cosTheta, double sharpness)`:
   Derivative factor d(peakedCos)/d(theta) / (-sinTheta).
   When sharpness <= 1.0: returns 1.0.
   When sharpness > 1.0:
     normalized = Math.max(1e-6, (cosTheta + 1.0) * 0.5);
     return sharpness * Math.pow(normalized, sharpness - 1.0);
   (so d(peakedCos)/d(theta) = -sinTheta * peakedDerivativeFactor(cosTheta, sharpness)).
Create src/test/java/com/toin/piratesableseas/ocean/WaveProfileMathTest.java (JUnit 5):
 - Identity check: with sharpness = 1.0, peakedCos(c, 1.0) equals c for all c in [-1, 1].
 - Peak check: peakedCos(1.0, s) == 1.0 and peakedCos(-1.0, s) == -1.0 for s in [1.0, 2.5].
 - Sharpness check: for theta in (0, PI/4), peakedCos(cos(theta), 2.0) is strictly lower than cos(theta), meaning the crest falls off steeper (pointed peak).
 - Derivative continuity check: compare analytical derivative (-sin(theta) * peakedDerivativeFactor) against numerical differentiation (peakedCos(cos(theta+h)) - peakedCos(cos(theta-h))) / (2h) for h = 1e-5 across [0, 2*PI]; maximum absolute difference must be < 1e-4.
Run ./gradlew test --no-daemon. Report.
```

### M10.2 – Integração nas oitavas de onda (GerstnerOcean & WaveOctave) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M10.2: Integrate selective wave sharpness into WaveOctave and GerstnerOcean.

Read: src/main/java/com/toin/piratesableseas/ocean/WaveOctave.java (constructors, fields) and src/main/java/com/toin/piratesableseas/ocean/GerstnerOcean.java (generateOctaves, sampleRest around line 360-410, getWaveHeightFast).
Do:
1. In WaveOctave, add `public final double sharpness;` (default 1.0 in existing constructors for backwards compatibility). Add an overload accepting `double sharpness`.
2. In GerstnerOcean.generateOctaves: select a subset of octaves to be sharp/peaked while leaving others rounded. For example: octave index 0 (primary swell) and index 2 (cross swell) receive sharpness = 1.8 * config.sharpnessScale(), while octave 1 and smaller ripple octaves (i >= 3) receive sharpness = 1.0 (smooth). Clamp octave sharpness to [1.0, 2.8].
3. In GerstnerOcean.sampleRest: inside the octave loop, when `oct.sharpness > 1.001`:
   - Evaluate `cosSharp = WaveProfileMath.peakedCos(cosTheta, oct.sharpness)`.
   - Displace Y: `dispY += a * cosSharp;` (instead of `a * cosTheta`).
   - Evaluate `sharpDeriv = WaveProfileMath.peakedDerivativeFactor(cosTheta, oct.sharpness)`.
   - Multiply `dY_dx_sum` and `dY_dz_sum` and vertical velocity `velY` contributions by `sharpDeriv`.
   - Horizontal displacements (dispX, dispZ) and their derivatives stay unchanged (Gerstner trochoidal horizontal shift).
4. In GerstnerOcean.getWaveHeightFast: apply the exact same `WaveProfileMath.peakedCos` when `oct.sharpness > 1.001` so that LOD rings 1 and 2 and fast height queries match sampleRest exactly (Rule 3: render/physics parity).
5. Existing tests in GerstnerOceanTest and BoatWavePhysicsTest must pass or be updated to match the selective sharpness.
Run ./gradlew test --no-daemon. Report.
```

### M10.3 – Configuração e comando /sableseas wave sharpness — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M10.3: Expose wave sharpness in OceanConfig and /sableseas commands.

Read: src/main/java/com/toin/piratesableseas/ocean/OceanConfig.java, src/main/java/com/toin/piratesableseas/network/OceanConfigSyncPayload.java, src/main/java/com/toin/piratesableseas/command/WaveCommands.java.
Do:
1. In OceanConfig: add `double sharpnessScale` (default 1.0, clamped [0.5, 3.0]) to the record fields. Update existing constructors to default sharpnessScale to 1.0 for backwards compatibility. Add `withSharpnessScale(double)`.
2. Update OceanConfigSyncPayload STREAM_CODEC to read/write the sharpnessScale double.
3. In WaveCommands: add command `/sableseas wave sharpness <double>` (permission level 2) which updates the config, triggers GerstnerOcean.resetToDefaultOctaves() / config update, and broadcasts OceanConfigSyncPayload to players. Add sharpness to the `/sableseas wave status` output.
Run ./gradlew compileJava --no-daemon. Report.
```

### M10.4 – Checklist manual M10 — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M10.4: Write docs/notes/M10_manual_qa.md (no code) with this checklist: (1) ocean surface exhibits visible sharp/peaked crests on dominant swells instead of uniformly rounded hills; (2) smaller ripples between swells remain rounded, creating natural visual contrast; (3) /sableseas wave sharpness 2.2 produces noticeably sharper wave peaks without mesh self-intersection or visual tears; (4) boats and ships pitch and roll convincingly over sharp crests without physics jitter (test in F5 view); (5) parity: boat contact height matches visible water surface exactly at the sharp peaks; (6) /sableseas wave sharpness 1.0 restores smoother waves.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how to use /sableseas wave sharpness, visual difference between sharp and rounded swells, recommended values) covering everything added and modified in milestone M10.
```

---

# M11 – Espuma de tempestade e alta energia (Whitecaps nas ondas mais pontudas e maiores)

**Contexto:** queremos uma camada adicional de espuma que utiliza a **mesma textura** (`textures/ocean/foam.png` / `ocean_foam.png`), mas possui **comportamento e aparência bem distintos**:
- Aparece **principalmente nas ondas mais pontudas e maiores**: ondas suaves e arredondadas (mesmo que altas) não quebram e não geram carneirinhos; já ondas com cristas pontudas/agudas (`waveSharpness >= 1.3`, trocoidal de M10) e grande altura quebram violentamente sob o vento.
- Requer tempestade / alta energia: altura/intensidade efetiva **acima de 2.5x** (tempestades, furacões ou ventos fortes).
- É **bem mais clara (branco puro intenso 1.0)** e **muito mais opaca (alpha alto ~0.85-0.95)** do que a espuma comum de esteira/marola.
- Apresenta um **padrão rasgado pelo vento**: faixas turbulentas (*crest-tearing wind streaks* e borrifos rápidos) concentradas especificamente nas pontas das cristas mais agudas.

### M11.1 – Helper puro de espuma de tempestade + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M11.1: Create StormFoamMath pure static helper focusing whitecaps on the sharpest and largest waves. No Minecraft imports.

Create src/main/java/com/toin/piratesableseas/ocean/StormFoamMath.java:
 - Pure static mathematical helper for high-energy storm whitecap calculation.
 - `public static final double DEFAULT_TRIGGER_THRESHOLD = 2.5;`
 - `public static float computeStormFoamIntensity(double crestElevationAboveRest, double heightMultiplier, double waveSharpness, double windSpeed, double timeSec, double wx, double wz, double threshold)`:
   1. Inactive check: if `heightMultiplier < threshold`, returns 0.0f immediately (dormant during calm/normal seas).
   2. Sharpness gate (whitecaps only on sharp/peaked waves):
      if (waveSharpness <= 1.05) return 0.0f; // Rounded swells do not break into whitecaps
      sharpnessFactor = smoothstep(1.1, 1.6, waveSharpness); // Scales from 0 to 1 as crest sharpens
   3. Crest height gate: only crests sufficiently above sea level receive storm foam:
      excess = crestElevationAboveRest - (threshold * 0.7);
      if (excess <= 0.0) return 0.0f;
   4. Wind-sheared high-frequency turbulent pattern:
      Generate high-frequency streaks aligned with the wind direction (e.g. coordinates stretched 3x along wind, scaled at frequency 0.45, drifting with time). Combine with high-frequency harmonic ripple noise.
   5. Intensity calculation:
      baseIntensity = smoothstep(0.0, 1.8, excess) * smoothstep(threshold, threshold + 1.0, heightMultiplier);
      pattern = smoothstep(0.35, 0.75, turbulenceNoise);
      alpha = clamp(baseIntensity * sharpnessFactor * pattern * 1.35, 0.0, 0.95);
      return (float) alpha;
 - `public static boolean isStormActive(double heightMultiplier, double threshold)` returns heightMultiplier >= threshold.
Create src/test/java/com/toin/piratesableseas/ocean/StormFoamMathTest.java (JUnit 5):
 - Threshold gate: with heightMultiplier = 1.0 or 2.0 (below 2.5), returns strictly 0.0f for any crest elevation.
 - Rounded swell gate: with heightMultiplier = 3.0 and high elevation, but waveSharpness = 1.0 (smooth swell), returns strictly 0.0f.
 - Sharp peaked crest trigger: with heightMultiplier = 3.0, high elevation (3.5m), and waveSharpness = 1.8, returns values > 0.70f at crest peaks.
 - Trough gate: with heightMultiplier = 3.0 and waveSharpness = 1.8, but negative or near-zero crest elevation (troughs), returns strictly 0.0f.
 - High opacity ceiling: returned values never exceed 0.95f.
 - Deterministic: identical inputs yield identical output.
Run ./gradlew test --no-daemon. Report.
```

### M11.2 – Arrays pré-alocados e amostragem no OceanRenderer — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M11.2: Add pre-allocated storm foam buffers and sampling passes in OceanRenderer, passing wave sharpness.

Read: src/main/java/com/toin/piratesableseas/client/OceanRenderer.java: pre-allocated arrays (vertY0, foamVal0, TOTAL_VERT_0_MAX from M2.2), sampling pass of Ring 0 (lines ~240-300) and Ring 1. Respect Rule 3: ZERO allocations in render loops.
Do:
1. In OceanRenderer, add static final pre-allocated arrays:
   `private static final float[] stormFoam0 = new float[TOTAL_VERT_0];`
   `private static final float[] stormFoam1 = new float[TOTAL_VERT_1];`
   (or sized to the MAX constants if M2 is already implemented).
2. At the start of onRenderLevelStage, evaluate:
   `double heightMultiplier = GerstnerOcean.getConfig().heightScale() * GerstnerOcean.getWeatherIntensity();`
   `boolean stormActive = StormFoamMath.isStormActive(heightMultiplier, 2.5);`
   `double sharpness = GerstnerOcean.getConfig().sharpnessScale();` (or 1.6 during storms if M10 is not yet done).
3. In Ring 0 sampling pass:
   If !stormActive: set `stormFoam0[idx] = 0.0f;`
   If stormActive and factor > 0.0f:
     `stormFoam0[idx] = StormFoamMath.computeStormFoamIntensity(vertY0[idx] - baseWaterLevel, heightMultiplier, sharpness, GerstnerOcean.getConfig().windSpeed(), timeSec, wx, wz, 2.5) * factor;`
4. In Ring 1 sampling pass: if M3 is already implemented, do the same for `stormFoam1[idx]` and emit storm quads in Ring 1; if M3 is not yet implemented, applying storm foam to Ring 0 is sufficient.
Run ./gradlew compileJava --no-daemon. Report.
```

### M11.3 – Emissão de quads e suporte a shaders / fallback — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M11.3: Render storm foam quads with high brightness and high opacity on sharpest wave crests.

Read: src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (textured foam quad emission in Ring 0 and Ring 1, computeFoamVertexColor around line 800) and src/main/resources/assets/sableseas/shaders/core/ocean_foam.fsh.
Do:
1. In the quad emission loop of Ring 0 (and Ring 1):
   When `foamConsumer != null` and any of the 4 quad corners has `stormFoam0 > 0.02f`:
   Emit storm foam vertices into `foamConsumer` (the SAME OceanFoamRenderType):
   - Position: same (wx, wz), height = vertY0 + (FOAM_Y_OFFSET + 0.015f) - camY (raised slightly above regular foam to avoid z-fighting).
   - Vertex Color: pure radiant white with high opacity on sharp peaked crests:
     `consumer.addVertex(...).setColor(1.0f, 1.0f, 1.0f, stormFoam0[cornerIdx])`
   - UVs: use scaled coordinates with high-speed offset so the storm whitecap texture flows with wave surge.
2. In fallback path without textured shaders (`computeFoamVertexColor`):
   When `stormFoamAmount > 0.05f`:
   Blend the water color strongly toward pure bright white `(1.0f, 1.0f, 1.0f)` with weight `clamp(stormFoamAmount * 1.4f, 0.0f, 0.95f)`, overriding dark biome water on violent crests.
3. No allocations in loops; maintain identical behavior when storm is inactive (heightMultiplier < 2.5).
Run ./gradlew compileJava --no-daemon. Report.
```

### M11.4 – Comando de teste e checklist manual M11 — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M11.4: Add /sableseas foam storm command and manual QA checklist.

Read: src/main/java/com/toin/piratesableseas/command/WaveCommands.java.
Do:
1. In WaveCommands: add sub-command `/sableseas foam storm <threshold>` (default 2.5, permission level 2) allowing players/testers to lower the threshold (e.g. to 1.0 or 1.5) to test the storm foam visual effect under gentle seas, or raise it to 3.0.
2. Write docs/notes/M11_manual_qa.md (no code) with this checklist: (1) on normal/calm sea (height scale 1.0), storm foam is completely absent; (2) run `/sableseas preset stormy` or `/sableseas wave height 2.8` with sharp waves: intense, brilliant white, opaque foam patches appear predominantly on the sharpest, peaked wave crests; (3) rounded swells remain relatively clear of whitecaps, showing realistic selective wave breaking; (4) storm foam is visibly whiter, brighter, and more opaque (~90% opacity) than regular advecting foam trails; (5) storm foam pattern features wind-sheared turbulent streaks rather than gentle floating bubbles; (6) when weather clears or height returns below 2.5x, storm foam vanishes smoothly; (7) no frame rate drop or memory spikes during heavy storms.
Run ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (commands to trigger or test storm whitecaps, height thresholds, and visual appearance on sharp peaked waves vs rounded swells) covering everything added and modified in milestone M11.
```

---

# M12 – Detecção de lagos, baías e estreitos (Amortecimento macro-espacial)

**Contexto:** reduzir a altura e movimento das ondas em corpos d'água confinados ou próximos a terra (lagos fechados, baías, canais/estreitos entre ilhas), mantendo ondas 100% normais em mar aberto.
- **Definição de Terra Sólida:** blocos sólidos no nível do mar pertencentes a um grupo conectado de pelo menos 9 blocos sólidos apoiados no chão. Blocos isolados e ilhotas minúsculas (< 9 blocos) não contam.
- **Direções e Alcance:** 4 direções cardeais (Norte, Sul, Leste, Oeste) a partir do centro do chunk d'água, até 500 blocos por direção.
- **Classificação:**
  - 0 direções com terra: mar aberto (0% redução = fator 1.00).
  - 1 direção com terra: costa aberta (10% redução = fator 0.90).
  - 2 direções adjacentes (ex.: Norte + Leste): canto de baía (20% redução = fator 0.80).
  - 2 direções opostas (Norte + Sul ou Leste + Oeste): canal/estreito (50% redução = fator 0.50).
  - 3 direções com terra: baía protegida (75% redução = fator 0.25).
  - 4 direções com terra: lago fechado (95% redução = fator 0.05, configurável entre 90% e 100%, água praticamente lisa sem movimento).
- **Arquitetura Server-Side + Network Sync (Funciona com qualquer Render Distance):**
  - O raycast de 500m é computado **no servidor** (ServerLevel / chunk cache) sem travar a thread.
  - O servidor envia os fatores calculados para o cliente através do payload leve `LakeEnclosureSyncPayload` (1 byte por chunk).
  - O cliente **NÃO** roda raycast pesado a 500m (preservando FPS); ele apenas consulta o cache sincronizado recebido do servidor e faz interpolação bilinear contínua.
  - Isso garante **paridade visual/física total** mesmo que o jogador jogue com 6 ou 8 chunks de render distance!

### M12.1 – Helper puro de cálculo de confinamento e cluster de terra + testes — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M12.1: Create EnclosureMath pure static helper and unit tests. No Minecraft imports.

Create src/main/java/com/toin/piratesableseas/ocean/EnclosureMath.java:
 - Pure static mathematical helper for water body enclosure classification.
 - `public static final float DEFAULT_MAX_REDUCTION = 0.95f;`
 - `public static float calculateReduction(boolean north, boolean south, boolean east, boolean west, float maxReduction)`:
   Count the number of true directions:
     count == 0 -> 0.0f (open ocean)
     count == 1 -> 0.10f (open coast)
     count == 2 -> if opposite (north && south) || (east && west) return 0.50f (channel/strait); else return 0.20f (adjacent bay corner)
     count == 3 -> 0.75f (enclosed bay)
     count == 4 -> Math.clamp(maxReduction, 0.90f, 1.00f) (enclosed lake)
 - `public static float amplitudeMultiplier(float reduction)`: returns Math.clamp(1.0f - reduction, 0.0f, 1.0f).
 - Byte quantization for network sync:
   `public static byte factorToByte(float factor)` -> (byte) Math.clamp((int)(factor * 255.0f), 0, 255).
   `public static float byteToFactor(byte b)` -> (b & 0xFF) / 255.0f.
 - `public static float interpolateBilinear(float c00, float c10, float c01, float c11, float tx, float tz)`:
   Standard bilinear interpolation across normalized coordinates [0, 1] x [0, 1].
 - `@FunctionalInterface public interface SolidGridQuery { boolean isSolid(int x, int z); }`
 - `public static boolean hasConnectedCluster(SolidGridQuery query, int startX, int startZ, int minSize)`:
   Breadth-first search / flood-fill across 4-cardinal neighbors on a 2D grid at sea level starting at (startX, startZ).
   Early exit as soon as visited solid count reaches minSize (default 9). Returns true if count >= minSize, false otherwise.
   Cap maximum search depth/queue to 32 to ensure bounded execution time.
Create src/test/java/com/toin/piratesableseas/ocean/EnclosureMathTest.java (JUnit 5):
 - Direction combinations: 0 directions returns 0.0f; 1 returns 0.10f; N+E returns 0.20f; N+S returns 0.50f; E+W returns 0.50f; 3 directions returns 0.75f; 4 directions returns 0.95f.
 - Multiplier check: 0.95f reduction yields 0.05f amplitude multiplier.
 - Network byte round-trip: factorToByte and byteToFactor roundtrip within 0.005 for values in [0, 1].
 - Cluster checker: a single 1x1 block returns false (< 9); a 2x2 platform (4 blocks) returns false; a 3x3 platform (9 blocks) returns true; a line of 9 blocks returns true; empty space returns false.
 - Bilinear interpolation: tx=0, tz=0 returns c00; tx=1, tz=1 returns c11; tx=0.5, tz=0.5 returns average of 4 corners.
Run ./gradlew test --no-daemon. Report.
```

### M12.2 – Raycaster de 4 direções e detector de terra no servidor — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M12.2: Create WaterEnclosureDetector for server-side 4-direction land raycasting.

Read: src/main/java/com/toin/piratesableseas/ocean/EnclosureMath.java (M12.1) and src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java.
Create src/main/java/com/toin/piratesableseas/ocean/WaterEnclosureDetector.java:
 - Public static class performing cardinal raycasts at sea level up to 500 blocks on ServerLevel.
 - `public static final int MAX_RAY_DISTANCE = 500;`
 - `public static final int WATER_STEP = 16;` // coarse step across open water for high performance
 - `public static final int MIN_CLUSTER_SIZE = 9;`
 - `public record EnclosureResult(boolean north, boolean south, boolean east, boolean west, float reduction, float amplitude)` {}
 - `public static EnclosureResult evaluateChunkEnclosure(ServerLevel level, int chunkX, int chunkZ, float maxReduction)`:
   1. Origin world coordinates = chunk center: cx = (chunkX << 4) + 8, cz = (chunkZ << 4) + 8, seaY = (int) Math.round(GerstnerOcean.getSeaLevel()) - 1.
   2. For each of the 4 cardinal directions:
      Vector dirs: North (0, -1), South (0, 1), East (1, 0), West (-1, 0).
      March along direction up to MAX_RAY_DISTANCE:
      - First step in chunks/16-block intervals (`WATER_STEP`) while blocks are loaded water.
      - Check if the target coordinate is in a loaded chunk via `level.hasChunk(targetX >> 4, targetZ >> 4)`. If not loaded, stop ray safely to avoid triggering synchronous disk generation lag.
      - When a non-water block is detected: back up by WATER_STEP and march in 1-block steps to find the exact first solid block at sea level.
      - Check if the hit block is motion-blocking and non-fluid (`state.blocksMotion() && !state.getFluidState().is(FluidTags.WATER)`).
      - If solid: run BFS cluster check using EnclosureMath.hasConnectedCluster (check 4-neighbors at sea level, verifying at least MIN_CLUSTER_SIZE=9 connected solid blocks resting on ground). If cluster >= 9, mark this direction as TRUE (land hit) and break ray.
      - If cluster < 9 (e.g. single buoy, isolated fence/pillar, or tiny 2-block reef): ignore and continue raycasting forward.
   3. Calculate reduction and amplitude multiplier via EnclosureMath.calculateReduction and EnclosureMath.amplitudeMultiplier.
   4. Return EnclosureResult.
 - Thread safety: use ThreadLocal MutableBlockPos; never allocate in loops.
Run ./gradlew compileJava --no-daemon. Report.
```

### M12.3 – Sincronização de rede (Server -> Client) e integração no OceanEnvironment — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M12.3: Create LakeEnclosureSyncPayload, server-to-client sync, and integrate with OceanEnvironment.

Read: src/main/java/com/toin/piratesableseas/network/OceanConfigSyncPayload.java (codec structure), SableSeasMod.java (registerPayloads, onPlayerLoggedIn), and ocean/OceanEnvironment.java.
Do:
1. Create network/LakeEnclosureSyncPayload.java implements CustomPacketPayload:
   - Fields: `long[] chunkKeys`, `byte[] amplitudes` (1 byte per chunk using EnclosureMath.factorToByte).
   - STREAM_CODEC with ByteBufCodecs.
   - On client handle (enqueueWork): stores entries into a client-side `Long2FloatOpenHashMap CLIENT_LAKE_CACHE` in OceanEnvironment.
2. Register LakeEnclosureSyncPayload in SableSeasMod.registerPayloads (playToClient).
3. Server side:
   - In OceanEnvironment, add server cache `Long2FloatOpenHashMap SERVER_LAKE_CACHE` (thread-safe with CACHE_LOCK).
   - In SableSeasMod, listen to `net.neoforged.neoforge.event.level.ChunkWatchEvent.Watch`: when a player watches a chunk, if the chunk's enclosure is cached or computed via WaterEnclosureDetector, send a LakeEnclosureSyncPayload for that chunk (and immediate neighbors) to the player.
   - On player logged in (onPlayerLoggedIn), send the initial batch for chunks surrounding the spawn/player position.
4. Integrate with `OceanEnvironment.getWaveFactor(BlockGetter level, double x, double z)`:
   - Calculate macro enclosure factor via bilinear interpolation:
     Sample the 4 nearest chunk centers surrounding (x, z):
     On client side: look up in `CLIENT_LAKE_CACHE` (default 1.0f if not yet received).
     On server side: look up in `SERVER_LAKE_CACHE` (or evaluate via WaterEnclosureDetector).
     Interpolate between the 4 chunk amplitudes with EnclosureMath.interpolateBilinear.
   - Multiply macro factor by shoreline factor:
     `float shore = ...; // existing factor in [0, 1]`
     `return shore * macroFactor;`
     (In a 4-direction closed lake, macroFactor = 0.05f, dropping waves to ~0 leaving resting vanilla water).
5. Ensure clearCache() resets both server and client lake caches.
Run ./gradlew compileJava test --no-daemon. Report.
```

### M12.4 – Configuração, comandos e checklist manual M12 — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M12.4: Expose lake enclosure dampening commands and write manual QA checklist.

Read: src/main/java/com/toin/piratesableseas/command/WaveCommands.java and src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java.
Do:
1. In WaveCommands: add sub-commands under /sableseas (permission level 2):
   - `/sableseas lake maxreduction <double>`: sets OceanEnvironment.setMaxLakeReduction (0.90 to 1.00), broadcasts to clients, prints new value.
   - `/sableseas lake status`: evaluates WaterEnclosureDetector at player's current position and prints: number of directions with land (0-4), which cardinal directions hit land, detected reduction percentage, and final wave amplitude multiplier.
   - `/sableseas lake clear`: clears the enclosure chunk cache on server and triggers a resync to clients.
2. Write docs/notes/M12_manual_qa.md (no code) with this checklist:
   - (1) Open Ocean: standing in the middle of a vast ocean, `/sableseas lake status` reports 0 directions, 0% reduction (full waves).
   - (2) Open Coastline: standing near an open ocean coast, status reports 1 direction (land), 10% reduction.
   - (3) Corner Bay: standing in an inlet flanked on two adjacent sides (e.g. North and East), status reports 20% reduction.
   - (4) Narrow Strait/Channel: water between two opposing landmasses (North and South), status reports 50% reduction.
   - (5) Enclosed Bay: deep bay flanked on 3 sides, status reports 75% reduction.
   - (6) Enclosed Lake: standing in an inland lake enclosed on all 4 sides within 500m, status reports 95% reduction (virtually flat water).
   - (7) Small Island Filter: a small 2x2 rock or single pillar in the ocean does NOT trigger land detection (ignored because < 9 connected blocks).
   - (8) Low Render Distance Parity: set render distance to 8 chunks; inland lakes still remain flat and ocean waves remain full, matching physics and visuals with zero desync.
   - (9) Smooth Transitions: sailing from open ocean into a bay and then into an inland lake shows smooth, continuous wave height reduction without jarring steps at chunk boundaries.
Run ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (commands, explanation of the 0 to 4 direction classification, and how to verify lake vs open ocean wave damping) covering everything added and modified in milestone M12.
```

---

# M13 – 🐛 Fix: Renderização de face única na onda (Eliminar visão dos dois lados do mesh e acúmulo de opacidade)

**Problema e Ideia Central:** Como a malha da onda é transparente, quando o jogador olha para uma onda alta, ele acaba vendo **tanto um lado quanto o outro do mesh** (o topo e o verso/inferior da onda, ou o declive frontal e o declive traseiro). Isso acumula as opacidades das duas superfícies em uma só, escurecendo a água em um azul saturado e esquisito, lavando a textura e fazendo a espuma sumir.
**Solução (Face Única Visível):** O jogador deve ver **apenas um dos lados da onda** — estritamente a face frontal visível à sua frente —, eliminando completamente o acúmulo de duas camadas translúcidas sobrepostas.

**Causas Raízes no Código:**
1. **O bug do `renderQuadBottom` acima da água:**
   - No `OceanRenderer.java` (linha ~785), havia a condição:
     `if (camY < maxQuadY0 + 0.25) { renderQuadBottom(...); }`
   - `maxQuadY0` é a crista mais alta daquele quad. Quando uma onda tem crista a Y=66 e o jogador está num barco a Y=64, `camY < 66.25` é VERDADEIRO!
   - O código desenhava **ao mesmo tempo** a face superior (`renderQuadTop`) e a face inferior invertida (`renderQuadBottom`) da mesma onda! O jogador via os dois lados do mesh ao mesmo tempo, dobrando a opacidade e gerando o aspecto escuro e sem textura.
2. **Transparência excessiva através da própria onda:**
   - A textura vanilla `water_still` tem 53% de alfa fixo. Sem Fresnel na face frontal, a crista da onda funciona como celofane fino, revelando o declive traseiro e a onda de trás, acumulando opacidade.
   - Em ângulos rasantes (olhando para a onda de frente), a face frontal deve ser substancialmente opaca ($\alpha \approx 0.94-0.96$), mostrando apenas a superfície da frente com sua textura e espuma nítidas, enquanto a visão vertical de cima para baixo mantém a transparência suave (~0.55) para enxergar o fundo do mar.
3. **Occlusão de profundidade da espuma no Z-buffer:**
   - O lote de água gravava no Depth Buffer antes do lote de espuma, fazendo com que a espuma sofresse descarte precoce.

---

### M13.1 – Culling estrito do verso da malha (renderQuadBottom exclusivo para mergulho) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M13.1: Strictly cull the underside face (renderQuadBottom) so it is NEVER rendered when the player camera is above water.

Files to read:
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (around lines 780-800: where renderQuadBottom is checked and called).
- src/main/java/com/toin/piratesableseas/ocean/GerstnerOcean.java (getVisualSurfaceHeight).

Context:
Currently in OceanRenderer, renderQuadBottom is invoked with `if (camY < maxQuadY0 + 0.25)`.
When a wave crest rises to Y=66 and the player is standing on a boat or beach at Y=64 (breathing air), this condition evaluates to TRUE! As a result, OceanRenderer renders BOTH the top face (renderQuadTop) AND the underside face (renderQuadBottom) of the wave at the exact same location!
Because both faces are translucent, the player sees both sides of the mesh simultaneously, their opacities combine into a dark, murky blue, and the texture and foam are degraded.

Do:
1. In OceanRenderer.java:
   At the start of onRenderLevelStage, evaluate if the camera is truly submerged underwater:
   `boolean isCameraUnderwater = (camera.getFluidInCamera() == net.minecraft.world.level.material.FogType.WATER);`
   If getFluidInCamera is not water, do a secondary physical check at the camera's world position:
   `if (!isCameraUnderwater) {`
   `    float waveYAtCam = GerstnerOcean.getVisualSurfaceHeight((float) camPos.x, (float) camPos.z, gameTime, partialTick);`
   `    isCameraUnderwater = (camPos.y < waveYAtCam - 0.05);`
   `}`
2. In the quad rendering loops:
   - When `!isCameraUnderwater`: ONLY call `renderQuadTop`. DO NOT call `renderQuadBottom` under any circumstance! 100% of underside quads are skipped!
   - When `isCameraUnderwater`: ONLY call `renderQuadBottom` (the underside view looking up at the sky/surface from inside the water) and SKIP `renderQuadTop`.
3. Mutual exclusion: under no circumstances should BOTH renderQuadTop and renderQuadBottom be rendered for the same quad in the same frame.
4. Keep all existing zero-allocation performance rules.

Run ./gradlew compileJava --no-daemon and report.
```

### M13.2 – Opacidade da face frontal da onda (Fresnel rasante vs visão de topo) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M13.2: Make the front-facing wave surface nearly opaque at grazing viewing angles, eliminating see-through double-layer mesh artifacts.

Files to read:
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (where vertA0, vertA1, vertA2 are calculated, and renderQuadTop).

Context:
Real ocean water viewed horizontally across waves exhibits strong Fresnel reflection: the front slope of a wave crest facing the viewer is nearly opaque (alpha ~0.94-0.96). Only when looking down vertically into the water does it become transparent (alpha ~0.55-0.65) to reveal the seabed.
Currently, the mesh uses uniform ~53% alpha from water_still everywhere, allowing the player to see right through the front slope into the back slope of the wave, compounding opacities into an unnatural dark blue.

Do:
1. In OceanRenderer.java vertex sampling loops (Ring 0, Ring 1, Ring 2):
   - For each vertex at (wx, wz, vertY), evaluate grazing angle relative to camera:
     `double horizDist = Math.hypot(wx - camX, wz - camZ);`
     `double dy = Math.abs(vertY - camY);`
     `float grazingFactor = (float) Math.min(1.0, horizDist / (horizDist + dy * 2.2 + 0.8));`
   - Modulate vertex alpha smoothly:
     At horizontal grazing view (looking directly at wave crests from boat/shore): alpha = 0.94f - 0.97f (nearly opaque front face; completely blocks seeing the back slope or interior of the wave).
     At vertical overhead view (looking straight down into water): alpha = 0.58f - 0.65f (gentle natural water translucency).
     `vertA0[idx] = Mth.lerp(grazingFactor, 0.60f, 0.95f);`
2. In renderQuadTop:
   - Ensure the front-most quad receives the full, vibrant water texture and biome color. Because alpha is ~0.95 at grazing angles, the wave looks solid and crisp, without double-tinting or see-through mesh artifacts.
3. Zero allocation: compute using local primitive variables only.

Run ./gradlew compileJava --no-daemon and report.
```

### M13.3 – Desacoplamento da profundidade e ordem de renderização (Proteção da Espuma) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M13.3: Use OceanWaterRenderType with COLOR_WRITE and back-to-front pass ordering so wave water never occludes foam.

Files to read:
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (bufferSource, endBatch calls, and ring pass order).
- src/main/java/com/toin/piratesableseas/client/OceanFoamRenderType.java.
- src/main/java/com/toin/piratesableseas/client/IrisCompat.java.

Context:
Currently, OceanRenderer renders Ring 0 (near) before Ring 1 and Ring 2, and draws water with COLOR_DEPTH_WRITE enabled. When endBatch(translucent) finishes, the water has written depth, which causes the subsequent OceanFoamRenderType pass to discard foam on overlapping crests.
By inverting ring order (Ring 2 -> Ring 1 -> Ring 0) and using COLOR_WRITE for ocean water, ocean quads test against existing terrain, ship hulls, and docks, but never write a depth buffer that occludes ocean foam!

Do:
1. Create src/main/java/com/toin/piratesableseas/client/OceanWaterRenderType.java extending RenderType:
   - Mode QUADS, format DefaultVertexFormat.BLOCK, shader RENDERTYPE_TRANSLUCENT_SHADER, texture BLOCK_SHEET_MIPPED, depth test LEQUAL_DEPTH_TEST, cull CULL, write mask COLOR_WRITE.
   - Expose `public static RenderType get()`.
2. In OceanRenderer.java:
   - Render rings in back-to-front order: Ring 2 (Far) first, Ring 1 (Mid) second, Ring 0 (Near) third.
   - Use OceanWaterRenderType.get() when no Iris shaderpack is active (when Iris shaderpack is active, use RenderType.translucent() so Iris intercepts).
   - Flush water buffer, then flush foam buffer.
3. Result: foam on wave crests renders brightly on the front surface without premature depth clipping or z-fighting.

Run ./gradlew compileJava --no-daemon and report.
```

### M13.4 – Checklist Manual de Validação M13 — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M13.4: Write docs/notes/M13_manual_qa.md with manual QA checklist.

Contents of docs/notes/M13_manual_qa.md:
1. (Single-Face Mesh Check): Stand on a boat or beach with waves rising above eye level. Verify that you ONLY see the front surface of the wave. The underside face (renderQuadBottom) is NEVER drawn while the camera is in the air.
2. (No Opacity Stacking): Waves do NOT turn dark, muddy blue or gain excessive stacked opacity. The wave crest has crisp, clean water texture and bright foam.
3. (Grazing Angle Opacity): Looking horizontally across swells shows solid, vibrant water (alpha ~0.95). Looking straight down into water near your feet retains transparency (alpha ~0.60) showing the seabed and marine life.
4. (Underwater Transition): Jump underwater: the view smoothly transitions to underwater fog, and now ONLY the underside surface (renderQuadBottom) is rendered looking up at the sky.
5. (Foam Visibility): Wave crest foam and storm whitecaps remain 100% visible, bright, and continuous, with zero z-fighting or flickering.
6. (Dock and Ship Occlusion): Solid blocks (docks, ship hulls, terrain) are cleanly occluded by waves in front and occlude waves behind them without artifacts.
7. (Zero Allocations): FPS remains stable with no garbage collection stutter.

Run ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how single-face rendering eliminated mesh double-layering, how grazing opacity works, and how to verify in-game) covering everything added and modified in milestone M13.
```

---

# M14 – Espuma Avançada, Cáusticas e Whitecaps Estocásticos (FoamTextures)

**Objetivo:** Elevar o realismo visual do oceano integrando as novas texturas de alta fidelidade da pasta `FoamTextures` como **camadas puramente adicionais** (as espumas já existentes de cristas, esteiras de navios e tempestade M11 são 100% mantidas e **NUNCA removidas ou substituídas**):
1. **Trailing Caustics / Dissolving Foam Lace (`water_caustics`):** Padrão rendado de cáusticas e espuma residual que persiste nos vales (*troughs*) por 3.5 a 5.0 segundos logo após a passagem de uma crista energética.
2. **Ambient Stochastic Whitecaps (`whitecaps`):** Carneirinhos orgânicos transitórios que surgem e dissipam suavemente na água aberta em mar aberto/agitado, dando vida e dinamismo contínuo ao horizonte.
3. **Sharp Wave Peak Whitecaps (`wave_peak_white`):** Destaque de espuma branca pura e nítida no ápice das maiores ondas geradas por Gerstner.

---

### M14.1 – Instalação de Texturas e Novos RenderTypes (`OceanFoamRenderType.java`) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M14.1: Copy ocean foam textures from FoamTextures/ to assets and register custom RenderTypes in OceanFoamRenderType.java.

Files to read:
- FoamTextures/ (list of files).
- src/main/java/com/toin/piratesableseas/client/OceanFoamRenderType.java.
- src/main/resources/assets/sableseas/textures/ocean/ (existing foam.png).

Context:
The folder FoamTextures/ in the project root contains high quality textures:
- water_caustics.png, water_caustics_minecraft.png, water_caustics_transparent.png
- wave_peak_white.png, wave_peak_white_minecraft.png, wave_peak_white_transparent.png
- whitecaps.png, whitecaps_minecraft.png, whitecaps_transparent.png
We need to copy these into src/main/resources/assets/sableseas/textures/ocean/ so Minecraft can bind them, and expose dedicated RenderTypes in OceanFoamRenderType.java.

CRITICAL REQUIREMENT (STRICTLY ADDITIVE):
NEVER remove, rename, or replace existing textures (foam.png) or the existing FOAM RenderType. The existing foam system remains 100% untouched. You are ONLY adding new texture files and new RenderType helper methods.

Do:
1. Copy textures from FoamTextures/ to src/main/resources/assets/sableseas/textures/ocean/:
   - water_caustics_transparent.png (and water_caustics_minecraft.png)
   - wave_peak_white_transparent.png (and wave_peak_white_minecraft.png)
   - whitecaps_transparent.png (and whitecaps_minecraft.png)
2. In OceanFoamRenderType.java:
   - Define ResourceLocations:
     CAUSTICS_TEXTURE = ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/water_caustics_transparent.png");
     WHITECAPS_TEXTURE = ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/whitecaps_transparent.png");
     WAVE_PEAK_TEXTURE = ResourceLocation.fromNamespaceAndPath("sableseas", "textures/ocean/wave_peak_white_transparent.png");
   - Create RenderTypes using RenderType.create(...):
     Mode QUADS, format DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, bufferSize 262144,
     TRANSLUCENT_TRANSPARENCY, LIGHTMAP, LEQUAL_DEPTH_TEST, CULL, POLYGON_OFFSET_LAYERING, COLOR_WRITE.
     Use the existing foamShader (or translucent block shader if foamShader is uninitialized).
   - Expose public static methods:
     public static RenderType getCaustics()
     public static RenderType getWhitecaps()
     public static RenderType getWavePeak()
   - Keep existing get() returning base foam overlay intact.

Run ./gradlew compileJava --no-daemon and report.
```

### M14.2 – Matemática Pura e Testes Unitários (`OceanFoamMath.java` + Testes JUnit 5) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M14.2: Implement pure math helper OceanFoamMath.java and comprehensive JUnit 5 unit tests in OceanFoamMathTest.java.

Files to read:
- src/main/java/com/toin/piratesableseas/ocean/StormFoamMath.java (reference for pure math helpers).
- src/main/java/com/toin/piratesableseas/ocean/GerstnerOcean.java.
- src/test/java/com/toin/piratesableseas/ocean/ (existing JUnit 5 tests).

Do:
1. Create src/main/java/com/toin/piratesableseas/ocean/OceanFoamMath.java (pure Java, zero Minecraft imports):
   - public static float sampleAmbientWhitecap(double wx, double wz, float timeSec, double windSpeed, double waveFactor, float densityMultiplier):
     * Evaluates a deterministic 2-frequency continuous procedural noise function with temporal drift:
       Offset coordinates with wind direction and drift: nx = (wx + windDirX * timeSec * 0.5) * 0.08, nz = (wz + windDirZ * timeSec * 0.5) * 0.08.
     * Generates smooth transient whitecap pulses that last ~2.5 to 3.8 seconds using smoothstep / bell curve over periodic time.
     * Returns 0.0f when waveFactor == 0.0 (beaches, calm lakes, bays).
     * Returns float in [0.0f, 1.0f], scaling with windSpeed and densityMultiplier.
   - public static float computeTrailingCausticFactor(double waveHeightRel, double previousCrestEnergy, double waveFactor):
     * Activates in troughs / depressions behind passing wave crests (where waveHeightRel < -0.1 and previousCrestEnergy > 0.05).
     * Smoothly scales between 0.0f and 1.0f.
     * Returns 0.0f when waveFactor == 0.0.
   - public static float computePeakFoamFactor(double waveHeightRel, double maxAmplitude, double sharpness, double waveFactor):
     * Activates strictly at the highest 12-15% apex of Gerstner crests (waveHeightRel > maxAmplitude * 0.85).
     * Boosted when sharpness > 0.6.
     * Smoothstep transition to prevent harsh clipping; returns float in [0.0f, 1.0f].
2. Create src/test/java/com/toin/piratesableseas/ocean/OceanFoamMathTest.java (JUnit 5):
   - testRangeBounds: test across grid of 1000 points; assert all returned values are within [0.0f, 1.0f] and never NaN or infinite.
   - testDeterminism: same coordinates and time return identical results.
   - testCalmWaterZero: verify waveFactor == 0.0 yields 0.0f for all 3 functions.
   - testPeakFoamOnlyAtCrest: verify crest gets > 0.0f while trough gets 0.0f.
   - testCausticsInTrough: verify trough with energy gets > 0.0f while crest gets 0.0f.
   - testWhitecapTemporalLifecycle: verify whitecap intensity rises smoothly and fades away over 4 seconds.

Run ./gradlew test --no-daemon and report.
```

### M14.3 – Buffer de Cáusticas e Renda Residual em `FoamField.java` — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M14.3: Add persistent trailing caustics and dissolving foam lace simulation grid to FoamField.java.

Files to read:
- src/main/java/com/toin/piratesableseas/ocean/FoamField.java.
- src/main/java/com/toin/piratesableseas/ocean/FoamSettings.java.

Context:
When waves break and pass by, they leave behind dissolving lace and water caustics in the trough. FoamField already has a 64x64 foamGrid with camera-scrolling and decay. We add a causticsGrid[GRID_SIZE][GRID_SIZE] that decays slightly slower (lingering ~4.5 seconds) to simulate realistic trailing sea-lace.

Do:
1. In FoamField.java:
   - Add field: private final float[][] causticsGrid = new float[GRID_SIZE][GRID_SIZE];
   - In shiftGrid(int shiftX, int shiftZ):
     * Also shift causticsGrid alongside foamGrid when player/camera moves across block boundaries.
     * Clear causticsGrid when moving completely beyond grid size.
   - In update(double centerWorldX, double centerWorldZ, double deltaTime, long worldTime):
     * Caustics decay factor: slower dissipation (half-life ~4.0s; decay rate ~0.22f).
     * If a cell has active crest foam or totalInput > 0.05, inject trailing caustic energy into causticsGrid.
     * Advect caustics slightly with wind drift and decay exponentially.
   - Add method: public float getCaustics(double worldX, double worldZ):
     * Bilinear interpolation sampling over causticsGrid (matching getFoam style), returning [0.0f, 1.0f].
     * Returns 0.0f outside grid bounds or when uninitialized.

Run ./gradlew compileJava --no-daemon and report.
```

### M14.4 – Renderização Multicamada com Zero Alocações em `OceanRenderer.java` — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M14.4: Add pre-allocated buffers and emit layered foam quads (caustics, whitecaps, wave peaks) in OceanRenderer.java with zero allocations.

Files to read:
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java.
- src/main/java/com/toin/piratesableseas/client/OceanFoamRenderType.java.
- src/main/java/com/toin/piratesableseas/ocean/OceanFoamMath.java.

Context:
OceanRenderer renders water and foam across 3 rings. Rule 3 strictly forbids object allocations in vertex loops. We pre-allocate arrays at class load and reuse them per frame.
To prevent z-fighting between multiple transparent layers, we use staggered Y-offsets:
- Water surface: y + 0.000f
- Caustics lace: y + 0.012f
- Base foam & wakes: y + 0.018f (FOAM_Y_OFFSET)
- Ambient whitecaps: y + 0.024f
- Sharp wave peak: y + 0.030f

CRITICAL REQUIREMENT (STRICTLY ADDITIVE):
NEVER remove, rename, or replace any existing foam arrays (foamVal0/1/2, stormFoam0/1/2) or rendering calls (foamConsumer, renderFoamQuad, renderStormFoamQuad). The existing foam for wave crests, storm waves (M11), and ship wakes is completely preserved. You are ONLY adding new arrays, samplers, and quad passes for caustics, whitecaps, and wave peaks.

Do:
1. In OceanRenderer.java:
   - Add pre-allocated static arrays:
     private static final float[] causticsVal0 = new float[TOTAL_VERT_0_MAX];
     private static final float[] causticsVal1 = new float[TOTAL_VERT_1_MAX];
     private static final float[] causticsVal2 = new float[TOTAL_VERT_2];
     private static final float[] whitecapVal0 = new float[TOTAL_VERT_0_MAX];
     private static final float[] whitecapVal1 = new float[TOTAL_VERT_1_MAX];
     private static final float[] whitecapVal2 = new float[TOTAL_VERT_2];
     private static final float[] peakFoam0 = new float[TOTAL_VERT_0_MAX];
     private static final float[] peakFoam1 = new float[TOTAL_VERT_1_MAX];
     private static final float[] peakFoam2 = new float[TOTAL_VERT_2];
   - In ring calculations (Ring 2, Ring 1, Ring 0):
     * Sample caustics from FOAM_FIELD.getCaustics(wx, wz).
     * Sample ambient whitecaps from OceanFoamMath.sampleAmbientWhitecap(wx, wz, timeSec, windSpeed, factor, density).
     * Sample sharp peak foam from OceanFoamMath.computePeakFoamFactor(vertY - baseWaterLevel, maxAmplitude, sharpness, factor).
     * Store in pre-allocated arrays; zero out outside ocean or underwater.
   - Add dedicated quad emission helpers:
     * renderCausticsQuad(VertexConsumer consumer, Matrix4f poseMatrix, ... yOffset + 0.012f, ...)
     * renderWhitecapsQuad(VertexConsumer consumer, Matrix4f poseMatrix, ... yOffset + 0.024f, ...)
     * renderWavePeakQuad(VertexConsumer consumer, Matrix4f poseMatrix, ... yOffset + 0.030f, ...)
     * Each helper checks if at least one corner > 0.02f before adding vertices to avoid redundant quad overhead.
   - In renderOcean(...):
     * Obtain VertexConsumers from bufferSource:
       VertexConsumer causticsConsumer = texturedFoam ? bufferSource.getBuffer(OceanFoamRenderType.getCaustics()) : null;
       VertexConsumer whitecapsConsumer = texturedFoam ? bufferSource.getBuffer(OceanFoamRenderType.getWhitecaps()) : null;
       VertexConsumer peakConsumer = texturedFoam ? bufferSource.getBuffer(OceanFoamRenderType.getWavePeak()) : null;
     * Pass consumers to renderRing0Quad, renderRing1Quad, renderRing2Quad.
     * Flush causticsConsumer, whitecapsConsumer, and peakConsumer after water and foam.
     * Strictly zero heap allocations inside the vertex loops.

Run ./gradlew compileJava --no-daemon and report.
```

### M14.5 – Configuração, Comandos de Depuração e Checklist Manual QA — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M14.5: Add config toggles, chat debug commands, and write docs/notes/M14_manual_qa.md.

Files to read:
- src/main/java/com/toin/piratesableseas/config/SableSeasConfig.java.
- src/main/java/com/toin/piratesableseas/command/WaveCommands.java.
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java.

Do:
1. In SableSeasConfig.java:
   - Add Client configs:
     * enableCaustics (default: true)
     * causticsIntensity (double 0.0 to 2.0, default: 1.0)
     * enableWhitecaps (default: true)
     * whitecapsDensity (double 0.0 to 2.0, default: 1.0)
     * enableWavePeaks (default: true)
     * wavePeakIntensity (double 0.0 to 2.0, default: 1.0)
     * useMinecraftRetroTextures (boolean, default: false; when true, uses _minecraft.png texture variants)
   - Expose in SableSeasConfig.Resolved helper methods.
2. In WaveCommands.java:
   - Add subcommands under /sableseas foam:
     * /sableseas foam caustics <true|false>
     * /sableseas foam whitecaps <true|false>
     * /sableseas foam peaks <true|false>
     * /sableseas foam retro <true|false>
3. Create docs/notes/M14_manual_qa.md:
   - Checklist for in-game verification:
     1. (Trailing Caustics): Watch a large wave pass. In its wake/trough, observe the dissolving caustic lace pattern lingering for ~4 seconds before fading into deep water.
     2. (Ambient Whitecaps): Look at the open ocean during normal/windy weather. Observe transient organic whitecap patches appearing and fading smoothly across the swells.
     3. (Sharp Wave Peaks): In stormy or large waves, inspect the sharp crests. The top 15% apex displays crisp, bright white foam highlighting the wave ridge.
     4. (Calm Water & Bays): Fly into a bay, enclosed lake (M12) or shore (M1). Verify that whitecaps, caustics, and peak foam naturally vanish as wave amplitude dampens to zero.
     5. (Zero Z-Fighting): Look at overlapping foam layers from all camera angles (standing on boat, flying high, grazing water level). Confirm no flickering or z-fighting occurs due to staggered Y-offsets.
     6. (Performance): Toggle F3 and verify stable frame rates with no GC spikes or memory leaks.

Run ./gradlew compileJava --no-daemon and report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how each of the 3 new foam layers works, how the staggered Y-offsets prevent z-fighting, and how to tune them in config) covering everything added and modified in milestone M14.
```

---

# M15 – Textura d'Água Animada na Direção da Onda (Alta Qualidade / Ring 0)

**Objetivo:** Fazer com que a textura d'água vanilla nas ondas de alta qualidade (Ring 0 / ondas próximas) flua dinamicamente na exata direção em que a onda está se propagando no momento (`windDirX`, `windDirZ`), mantendo a textura estática original de água parada nos anéis distantes (Ring 1 e Ring 2) para preservar performance.

### M15.1 – Animação Direcional da Textura de Água nas Ondas de Alta Qualidade — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M15.1: Animate water texture flowing along the wave propagation direction exclusively on high-quality waves (Ring 0).

Files to read:
- src/main/java/com/toin/piratesableseas/client/OceanRenderer.java (cachedWaterSprite, renderRing0Quad, renderQuadTop).
- src/main/java/com/toin/piratesableseas/ocean/GerstnerOcean.java (getConfig().windDirX(), getConfig().windDirZ()).
- src/main/java/com/toin/piratesableseas/config/SableSeasConfig.java (client configs).

Context:
Currently, OceanRenderer renders ocean wave quads using Minecraft's default animated water sprite ("block/water_still").
However, the UV coordinates on every 1x1m quad are static corner coordinates (u0, v0, u1, v1), so the water texture ripples in place without flowing in the direction the waves are traveling.
The user wants the water texture on high-quality waves (Ring 0, closest to the player, 1m step) to flow in the exact direction the wave swell is currently moving, while distant LOD waves (Ring 1 and Ring 2) remain simple and standard to save performance.

How Minecraft flowing liquid UV rotation works:
1. In Minecraft's block atlas, "block/water_flow" is the vanilla animated flowing water texture.
2. When liquid flows in a direction (dirX, dirZ), vanilla computes the heading angle:
   flowAngle = Math.atan2(dirZ, dirX) - Math.PI / 2.0.
3. Vanilla rotates the 4 corner UV coordinates around the sprite center.
   To ensure the rotated square never bleeds into adjacent textures on the block atlas sheet, scale the half-dimensions by 0.35355f (which is (u1 - u0) * 0.5f * (1 / sqrt(2))):
   float uMid = (u0 + u1) * 0.5f;
   float vMid = (v0 + v1) * 0.5f;
   float du = (u1 - u0) * 0.35355f;
   float dv = (v1 - v0) * 0.35355f;
   float cos = (float) Math.cos(flowAngle);
   float sin = (float) Math.sin(flowAngle);

   // 4 rotated corners:
   float rU0 = uMid + (-cos + sin) * du;
   float rV0 = vMid + (-sin - cos) * dv;
   float rU1 = uMid + (-cos - sin) * du;
   float rV1 = vMid + (-sin + cos) * dv;
   float rU2 = uMid + ( cos - sin) * du;
   float rV2 = vMid + ( sin + cos) * dv;
   float rU3 = uMid + ( cos + sin) * du;
   float rV3 = vMid + ( sin - cos) * dv;

Do:
1. In OceanRenderer.java:
   - Add cachedWaterFlowSprite:
     Resolve "block/water_flow" from TextureAtlas.LOCATION_BLOCKS (cached similarly to cachedWaterSprite; fallback to cachedWaterSprite if unavailable).
   - In renderOcean(...):
     * Query wave propagation direction:
       OceanConfig cfg = GerstnerOcean.getConfig();
       double dirX = cfg.windDirX();
       double dirZ = cfg.windDirZ();
     * Compute flowAngle:
       float flowAngle = (float) Math.atan2(dirZ, dirX) - (float) (Math.PI / 2.0);
     * Compute rotated UVs (rU0, rV0, rU1, rV1, rU2, rV2, rU3, rV3) for waterFlowSprite using the safe 0.35355f diagonal factor.
     * Pass these rotated UVs to renderRing0Quad (high-quality ring).
     * Keep passing standard (u0, u1, v0, v1) of water_still to renderRing1Quad and renderRing2Quad (mid and far rings) so lower-quality distant waves do NOT do extra calculations.
   - Update renderQuadTop in OceanRenderer.java:
     * Support per-vertex UV coordinates:
       Vertex 0: (rU0, rV0)
       Vertex 1: (rU1, rV1)
       Vertex 2: (rU2, rV2)
       Vertex 3: (rU3, rV3)
     * For backward compatibility with helper methods, keep an overload renderQuadTop(...) that takes standard (u0, u1, v0, v1) and maps to (u0, v0), (u0, v1), (u1, v1), (u1, v0).
   - Also apply rotated UVs to renderQuadBottom when camera is underwater in Ring 0.
2. In SableSeasConfig.java:
   - Add client boolean config: enableFlowingWaterTexture (default: true).
   - If false, Ring 0 uses standard water_still UVs.
3. Verification:
   - In-game, stand near ocean waves with high quality. Observe the water ripple surface visibly streaming in the direction the waves are heading.
   - Look into the distance (Ring 1 and 2): water renders normally without artifacts or atlas bleeding.

Run ./gradlew compileJava --no-daemon and report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how directional UV rotation works without atlas bleeding, and how to verify in-game) covering everything added and modified.
```

---

# M16 – Ressaca e Empurrão Dinâmico de Ondas Grandes (Wave Undertow & Crest Surge)

**Objetivo:** Adicionar a física realista de orbital/ressaca nas ondas grandes:
1. **Ressaca / Sucção de aproximação:** Quando uma onda grande está vindo em direção ao jogador (parede de água subindo à frente), a água puxa o jogador e barcos **no sentido inverso** ao avanço da onda.
2. **Empurrão da Crista (Surge):** Assim que a crista passa pelo jogador (o jogador atinge o topo e o vale fica para trás), o fluxo acelera e empurra o jogador **para a frente**, na mesma direção da onda.
3. Em ondas pequenas (< 1.0m de altura) ou águas calmas (baías/lagos), o efeito é nulo para preservar a navegabilidade tranquila.

---

### M16.1 – Matemática Pura de Ressaca/Surge (`WaveSurgeMath.java` + Testes JUnit 5) — **GPT-6 Luna · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M16.1: Implement WaveSurgeMath.java pure math helper and comprehensive JUnit 5 unit tests in WaveSurgeMathTest.java.

Files to read:
- src/main/java/com/toin/piratesableseas/ocean/StormFoamMath.java (pure math reference).
- src/main/java/com/toin/piratesableseas/ocean/OceanCurrents.java.
- src/test/java/com/toin/piratesableseas/ocean/ (existing JUnit 5 tests).

Do:
1. Create src/main/java/com/toin/piratesableseas/ocean/WaveSurgeMath.java (pure Java, zero Minecraft imports):
   - Record: public record SurgeVelocity(double vx, double vz) { public static final SurgeVelocity ZERO = new SurgeVelocity(0.0, 0.0); }
   - Constants:
     public static final double MIN_WAVE_HEIGHT_THRESHOLD = 1.2; // meters; only large waves create noticeable undertow/surge
     public static final double MAX_UNDERTOW_SPEED = 0.08;       // blocks/tick backward pull
     public static final double MAX_SURGE_SPEED = 0.12;          // blocks/tick forward push
   - Method:
     public static SurgeVelocity computeSurge(
             double waveHeight, double waveHeightAhead, double seaLevel,
             double windDirX, double windDirZ, double waveFactor, double strengthMultiplier
     ):
     * If waveFactor <= 0.05 or strengthMultiplier <= 0.0: return SurgeVelocity.ZERO.
     * Calculate wave amplitude: double waveAmp = Math.max(waveHeight - seaLevel, waveHeightAhead - seaLevel).
     * If waveAmp < MIN_WAVE_HEIGHT_THRESHOLD: return SurgeVelocity.ZERO (gentle ripples have no undertow).
     * Calculate slope along wave direction: double slope = (waveHeightAhead - waveHeight) / 1.5.
     * Size scale factor: double sizeFactor = Math.min(1.0, (waveAmp - MIN_WAVE_HEIGHT_THRESHOLD) / 2.5);
     * If slope > 0.05 (wave wall rising ahead -> wave is approaching):
       Undertow pulls in the OPPOSITE direction of wave travel (-windDirX, -windDirZ).
       double pullFactor = Math.min(1.0, slope / 0.8) * sizeFactor;
       double speed = -pullFactor * MAX_UNDERTOW_SPEED * waveFactor * strengthMultiplier;
       return new SurgeVelocity(windDirX * speed, windDirZ * speed);
     * If slope < -0.05 (wave crest is passing/descending ahead -> crest pushes player):
       Surge pushes in the SAME direction of wave travel (+windDirX, +windDirZ).
       double pushFactor = Math.min(1.0, -slope / 0.8) * sizeFactor;
       double speed = pushFactor * MAX_SURGE_SPEED * waveFactor * strengthMultiplier;
       return new SurgeVelocity(windDirX * speed, windDirZ * speed);
     * If |slope| <= 0.05 (crest peak or flat trough):
       Return SurgeVelocity.ZERO (smooth transition).
2. Create src/test/java/com/toin/piratesableseas/ocean/WaveSurgeMathTest.java (JUnit 5):
   - testUndertowOnApproachingWave: when waveHeightAhead > waveHeight + 0.5 (large wave approaching), verify returned velocity vector opposes windDir.
   - testSurgeOnPassingCrest: when waveHeightAhead < waveHeight - 0.5 (crest passing), verify returned velocity vector aligns with windDir.
   - testSmallWaveZero: when waveAmp < 1.2m, verify returns ZERO.
   - testCalmWaterZero: when waveFactor == 0.0, verify returns ZERO.
   - testSafetyBounds: verify output never exceeds MAX_SURGE_SPEED under extreme wave inputs.

Run ./gradlew test --no-daemon and report.
```

### M16.2 – Integração no Jogador e Barcos (`PlayerWaveMixin` & `BoatWaveMixin`) — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect and implement this scoped task directly. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M16.2: Apply wave undertow and surge forces to swimming players and boats, add config toggles, and write manual QA checklist.

Files to read:
- src/main/java/com/toin/piratesableseas/mixin/PlayerWaveMixin.java (lines 90-112 where motion is updated).
- src/main/java/com/toin/piratesableseas/mixin/BoatWaveMixin.java.
- src/main/java/com/toin/piratesableseas/ocean/WaveSurgeMath.java.
- src/main/java/com/toin/piratesableseas/config/SableSeasConfig.java.

Do:
1. In SableSeasConfig.java:
   - Add Server/Common config:
     * enableWaveSurge (boolean, default: true)
     * waveSurgeMultiplier (double 0.0 to 2.0, default: 1.0)
   - Expose in SableSeasConfig.Resolved helper methods.
2. In PlayerWaveMixin.java:
   - In water wave handling (where inWater && waveColumn):
     * Query cfg = GerstnerOcean.getConfig().
     * Query waveHeight = GerstnerOcean.getVisualSurfaceHeight(world, posX, posZ, worldTime, partialTick).
     * Query waveHeightAhead = GerstnerOcean.getVisualSurfaceHeight(world, posX + cfg.windDirX() * 1.5, posZ + cfg.windDirZ() * 1.5, worldTime, partialTick).
     * Call WaveSurgeMath.computeSurge(waveHeight, waveHeightAhead, GerstnerOcean.getSeaLevel(), cfg.windDirX(), cfg.windDirZ(), waveFactor, SableSeasConfig.Resolved.waveSurgeMultiplier()).
     * Apply horizontal force to updatedMotion:
       updatedMotion = updatedMotion.add(surge.vx(), 0.0, surge.vz());
     * (Do NOT touch motion.y - vertical position remains governed by buoyancy and waves without flinging the player).
3. In BoatWaveMixin.java:
   - When boat isInOceanWaves():
     * Also sample WaveSurgeMath.computeSurge(...) and apply 0.75x force to boat motion.
     * Gives boats the realistic physical sensation of being sucked back while climbing a giant wave face and surfing forward over the crest.
4. Create docs/notes/M16_manual_qa.md:
   - Checklist for in-game verification:
     1. (Approaching Wave Undertow): Swim in stormy or high waves. When a huge swell rises ahead, observe your character being pulled backwards into the trough.
     2. (Passing Crest Surge): Once the crest reaches you and rolls past, feel the water surging you forward in the direction of the wave travel.
     3. (Calm Water Safety): Swim near an island beach or enclosed lake (M1/M12). Verify no undertow or surge occurs (water remains calm).
     4. (Boat Surfing): Paddle a vanilla boat over large waves. Verify that climbing a steep swell feels heavier due to undertow, and surfing down the crest gives a forward burst.
     5. (No Vertical Teleportation): Confirm player and boat never get launched into the air or dragged through the ocean floor.

Run ./gradlew compileJava --no-daemon and report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how wave undertow vs crest surge is determined by surface slope, how it affects swimming and boats, and how to adjust strength in config) covering everything added and modified in milestone M16.
```

---

# M17 – Refração Costeira de Ondas em Direção à Terra Firme (Raio 35m)

**Objetivo:** Fazer com que as ondas a menos de 35 blocos de distância de uma terra firme mudem suavemente de direção para apontar diretamente para a praia/costa:
1. **Regra de Terra Firme:** Apenas blocos sólidos ao nível do mar pertencentes a um grupo conectado de pelo menos 9 blocos sólidos (`MIN_CLUSTER_SIZE = 9`) e conectados ao fundo/chão contam. Blocos isolados, vitórias-régias, cercas ou destroços pequenos não contam.
2. **Refração Contínua:** No mar aberto (> 35m de distância), as ondas seguem o vento global. Conforme se aproxima da terra firme (35m -> 0m), o vetor de propagação da onda gira suavemente (`smoothstep`) para apontar para a praia mais próxima.
3. **Efeito Físico e Visual:** Jogadores nadando, barcos e náufragos são levados naturalmente em direção à terra pelas ondas e corrente costeira, e as cristas visuais quebram alinhadas à praia.

---

### M17.1 – Refração Costeira de Ondas em Direção à Praia — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Investigate directly, using existing findings and code. Before changing anything, check the current implementation and dependencies against the acceptance criteria. If already satisfied, report evidence and stop without reimplementing. Treat paths and APIs below as hypotheses. Work in at most three diagnose/implement/verify cycles; stop early on success. After three failed attempts at the same error, report evidence and escalate. Do not claim manual in-game checks were run unless actually performed.

Task M17.1: Implement coastal wave refraction within 35 blocks of solid land to steer waves, swimming players, and boats towards shore.

Files to read:
- src/main/java/com/toin/piratesableseas/ocean/WaterEnclosureDetector.java (connected solid land cluster check MIN_CLUSTER_SIZE=9, isGroundBlock).
- src/main/java/com/toin/piratesableseas/ocean/EnclosureMath.java (hasConnectedCluster).
- src/main/java/com/toin/piratesableseas/ocean/OceanEnvironment.java (distance transform and shoreline cache).
- src/main/java/com/toin/piratesableseas/mixin/PlayerWaveMixin.java (lines 90-112).
- src/main/java/com/toin/piratesableseas/mixin/BoatWaveMixin.java.
- src/main/java/com/toin/piratesableseas/config/SableSeasConfig.java.

Context:
In coastal oceanography, as ocean waves approach shallow beaches and islands, they refract and bend so that wave crests roll directly towards the shoreline.
The user wants waves within 35 blocks of solid land to steer towards the island, naturally washing players, boats, and drift ashore onto the beach.
Solid land rule (same as M12):
- Must be solid blocks at sea level (seaY - 1 and seaY) resting on ground blocks (isGroundBlock down to seabed).
- Must belong to a connected cluster of at least 9 solid blocks (EnclosureMath.hasConnectedCluster >= 9).
- Single isolated blocks, floating posts, fences, or tiny reefs (< 9 blocks) do NOT count as solid land.

Do:
1. Create src/main/java/com/toin/piratesableseas/ocean/CoastalRefractionMath.java (pure Java, zero Minecraft imports):
   - Record: public record RefractedDirection(double dirX, double dirZ, double shoreWeight, double distanceToLand) {}
   - Method: public static RefractedDirection computeRefractedDirection(
         double windDirX, double windDirZ, double toLandDirX, double toLandDirZ,
         double distanceToLand, double maxRadius
     ):
     * If distanceToLand >= maxRadius or distanceToLand < 0.0:
       return new RefractedDirection(windDirX, windDirZ, 0.0, distanceToLand);
     * Compute shoreWeight = smoothstep(maxRadius, 0.0, distanceToLand).
     * Blend directions:
       double bx = (1.0 - shoreWeight) * windDirX + shoreWeight * toLandDirX;
       double bz = (1.0 - shoreWeight) * windDirZ + shoreWeight * toLandDirZ;
       double len = Math.hypot(bx, bz);
       if (len < 1e-6) return new RefractedDirection(windDirX, windDirZ, 0.0, distanceToLand);
       return new RefractedDirection(bx / len, bz / len, shoreWeight, distanceToLand);
   - Unit tests in src/test/java/com/toin/piratesableseas/ocean/CoastalRefractionMathTest.java (JUnit 5):
     * testOpenOceanReturnsPureWind: distance 40m -> weight 0.0, exact wind vector.
     * testBeachReturnsPureShore: distance 0m -> weight 1.0, exact shore vector.
     * testMidpointBlends: distance 17.5m -> weight ~0.5, normalized intermediate vector.
     * testNormalizedOutput: assert length is always 1.0 +- 1e-6.
2. In OceanEnvironment.java:
   - Expose public static RefractedDirection getRefractedWaveDirection(BlockGetter level, double x, double z):
     * Queries distance to nearest valid solid land cluster within 35 blocks.
       (Valid land: solid block at sea level, connected to ground, cluster >= 9 using WaterEnclosureDetector / EnclosureMath checks).
     * If nearest land found within 35 blocks:
       Vector towards land: toLandDirX = landX - x, toLandDirZ = landZ - z (normalized).
       Calls CoastalRefractionMath.computeRefractedDirection(windDirX, windDirZ, toLandDirX, toLandDirZ, dist, 35.0).
     * Cache results in chunk distance cache to avoid repeated raycasting or block scans per tick.
3. In PlayerWaveMixin.java & BoatWaveMixin.java:
   - When in ocean water near an island, use the refracted wave direction from OceanEnvironment.getRefractedWaveDirection(world, posX, posZ) when applying wave flow and surge drift:
     * Swimming players near an island are naturally steered and carried towards the nearest beach/coastline!
     * Small boats drifting near the shore are washed directly onto the sand.
4. In SableSeasConfig.java:
   - Add configs:
     * enableCoastalRefraction (boolean, default: true)
     * coastalRefractionRadius (double 10.0 to 64.0, default: 35.0)
5. Create docs/notes/M17_manual_qa.md:
   - Checklist for in-game verification:
     1. (35m Coastal Refraction): Swim 30 blocks away from an island beach. Observe the waves and water currents turning towards the island.
     2. (Carried to Beach): Stop moving (idle in water) within 35 blocks of the coast. Confirm the water naturally carries your character all the way to dry sand.
     3. (Cluster Size Check): Place a single 1x1 pillar or 3-block floating raft in open ocean. Verify waves do NOT turn towards it (ignored because cluster < 9).
     4. (Open Ocean Wind Preserved): Swim 40+ blocks away into open ocean. Verify waves travel 100% in the global wind direction.
     5. (Zero GC lag): Verify smooth frame rates with no allocation stutter.

Run ./gradlew test --no-daemon and ./gradlew compileJava --no-daemon. Report.
Also, at the end of your response, provide a brief summary and a mini-tutorial (how coastal refraction detects valid land clusters >= 9, blends directions using smoothstep over 35m, and how to verify in-game) covering everything added and modified in milestone M17.
```







# M18 – Ondas costeiras, espuma e corrente de retorno

**Objetivo:** Criar ondas direcionadas à terra, espuma que avança após a quebra e uma corrente de retorno. A classificação depende da geometria da terra, sem exigir bioma de praia ou blocos específicos. Distâncias são horizontais, em blocos, até a costa válida mais próxima. As regras abaixo descrevem o comportamento desejado; confirme como integrá-las aos sistemas existentes antes de alterar a matemática das ondas.

### M18.1 – Investigação e classificação da costa — **GPT-6.1 Terra · Medium · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Inspect the relevant systems directly and produce a concise evidence-based plan. Use at most three diagnose/implement/verify cycles and stop early on success.

Task M18.1: Inspect the existing shoreline, enclosure, coastal refraction, wave, foam and current systems. Document an integration plan in docs/notes/M18_coastal_waves_findings.md. Identify actual APIs, existing behavior, performance risks, affected entities and conflicts with M1, M12, M14 and M17. Do not change gameplay code.

Define a geometry-based classification using the existing valid land/connected-ground rules where appropriate: low shore is land meeting the water at sea level; a high wall has solid land extending at least four blocks above sea level at the relevant water-facing shoreline column. Do not use biome names or specific block types. Describe how to handle missing, obstructed or ambiguous samples safely and how to reuse bounded caches and invalidation. Verify the plan preserves render/physics parity and does not scan blocks or allocate per rendered vertex. Report findings, remaining uncertainties, a brief summary and a mini-tutorial explaining the classification.
```

### M18.2 – Ondas direcionadas à costa — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Use the M18.1 findings and investigate any missing details directly. Use at most three diagnose/implement/verify cycles and stop early on success.

Task M18.2: Using the M18.1 findings and current code, implement coastal waves directed towards the nearest valid land, with the same surface used by rendering and physics.

For low shore, coastal waves form at a horizontal distance of 50 blocks, travel towards land, progressively decrease in size between 50 and 20 blocks, and disappear at 20 blocks. For high walls, coastal waves form at 25 blocks, travel towards the wall and retain their size until they hit it; do not apply the low-shore fade. Blend at boundaries to avoid visible discontinuities while retaining these distances. This is a coastal wave contribution; preserve unrelated open-ocean waves and existing enclosure behavior unless integration requires an explicitly documented adjustment.

Do not infer shore from biome or a specific block material. Reuse existing cached land direction and classification where feasible; respect cache limits and TTL, preserve render/physics parity, and avoid per-vertex allocations or block scans. Add meaningful pure-math tests for distances, direction, classification boundaries and continuity; run the relevant tests and compile. Report verification, a brief summary and a mini-tutorial.
```

### M18.3 – Espuma após a quebra — **GPT-6.1 Terra · High · sem subagentes · ciclos**

```text
Do not create subagents. Inspect existing foam and M18.1–M18.2 first. Use at most three diagnose/implement/verify cycles and stop early on success.

Task M18.3: When a low-shore coastal wave disappears at 20 blocks from land, generate foam that travels towards that land. Its travel distance varies naturally: some foam reaches the water's edge and some dissipates earlier. Keep the foam oriented towards the shore throughout its movement, including on irregular coastlines. Use bounded, stable variation and the existing foam rendering/simulation infrastructure where practical; avoid per-vertex allocations, unbounded state, floating foam on dry blocks and abrupt changes. High-wall waves do not use the low-shore disappearance rule.

Add meaningful tests for any extracted pure motion or decay math, and a manual QA checklist for varied shore shapes and distances. Run relevant tests and compile. Report actual checks, a brief summary and a mini-tutorial.
```

### M18.4 – Corrente de retorno e validação — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Use the existing M18.1 findings and inspect the remaining entity/current integration directly. Use at most three diagnose/implement/verify cycles and stop early on success. If a complex integration or parity issue remains unresolved, report evidence for escalation to Sol.

Task M18.4: Within 25 horizontal blocks of a low shore, water pulls floating objects away from land towards the sea, even while foam visually moves shoreward. Integrate with the existing server-authoritative current and entity systems, covering existing supported floating entities such as items, boats and Sable ships where their integration supports it. Identify any unsupported object types rather than claiming universal coverage. Blend the force smoothly at the 25-block boundary, bound its strength and avoid applying it twice or introducing vertical launches. Preserve normal movement beyond this zone. For high walls, retain existing current behavior; the specified return current applies to low shores.

Resolve interaction with M17's shoreward drift explicitly so the net coastal force in the low-shore return zone points seaward. Add meaningful tests for direction, threshold, blending and interaction with existing forces. Add docs/notes/M18_manual_qa.md covering low shore at 50, 25 and 20 blocks, foam reaching or failing to reach shore, a four-block wall, mixed terrain, different solid materials and biomes, floating objects, multiplayer parity and performance. Run relevant tests and compile; distinguish checklist instructions from actual in-game results. Finish with status, changed files, verification, issues, a brief summary and a mini-tutorial.
```

---

# OPT2 – Otimização suprema do projeto completo

Este prompt é sempre a última etapa. Ao adicionar tarefas, atualize seu escopo com os novos sistemas e preserve a ordem final de OPT2 nas duas tabelas e no prompt de progresso.

### OPT2 – Otimização suprema, baseada em medições — **GPT-6.1 Terra · High · sem subagentes · até 3 ciclos**

```text
Do not create subagents. Work directly, using existing findings, in at most three evidence-driven diagnose/change/verify cycles; stop early when no justified improvement remains. Stop and report evidence after three failed attempts at the same error. First read CONTEXT.md, PROGRESSO_DOS_CHATS.md, PROGRESS.md, docs/notes/OPT1_performance.md and the current roadmap. Inspect current code, branch, Git status and relevant QA notes: this prompt describes the 28 November 2026 checkout as a starting point, not an authoritative inventory. Include features added since then. Respect other chats' work, dirty files and branches. Do not reset, replace user worlds, merge divergent branches, or claim their contents are integrated merely to run this task.

TASK OPT2: Perform the final, comprehensive performance optimization of the completed Sable Seas project. Aim for the smoothest practical gameplay on the measured hardware while preserving the intended visuals, behavior, physics and compatibility. Measure before changing anything, rank observed bottlenecks by impact, and implement the highest-value safe improvements. “Supreme” means thorough investigation and evidence-based work, not a promise of unlimited FPS or an instruction to rewrite the project.

Investigate candidates across the current implementation and rank them only after profiling:
- OceanRenderer, RenderedOceanSurface, OceanShaderPass, GerstnerOcean and LevelWaveMixin: mesh LOD and seams, inverse/surface samples, water and foam passes, biome/lighting sampling, frame snapshots and CPU/GPU costs.
- OceanEnvironment, WaterEnclosureDetector, CoastalPreparationQueue, CoastalWaveField, ShoreFoamMath and ReturnCurrentMath: chunk preparation, cache misses/expiry/invalidation, coastal foam and currents. The extra coastal wave surface was intentionally removed; do not restore it. Check existing M18 behavior and all three LOD rings.
- FoamField, SableClientWakeHelper and the active Wakes integration: foam grid updates, scrolling, allocation and wake rendering. Verify active call paths before optimizing: OPT1 found the internal wake displacement disabled and AeronauticsHydrodynamicsHandler absent from the live path at that time.
- SableSubLevelHandler and M6: live hull sampling, reflection, capstan, multiplayer operation, three anchor sizes, Steel Rope, cable guides, ground contact and sounds. The independent capstan branch has unresolved divergence; measure only the integrated version available and report missing functionality without merging it.
- M7: HullInteriorManager, HullCrestMask/HullSurfaceMask, HullClippedQuadConsumer, glass revision/cache, ocean and Wakes clipping, dry camera/entity/audio/particles, MarineViewRenderer, ShipWindowViewRenderer, Iris/SDV and relevant shaders. Preserve the approved appearance and the reverted distance-fog decision.
- M8: ShipFloodManager/FloodGrid/SurfaceFloodGrid, persistence and FloodSyncPayload; FloodRenderer, FloodIngressRenderer, SurfaceFloodRenderer, WaveImpactRenderer and HullLeakRenderer; rim overtopping, breaches, repairs, buckets, damage and splash. Examine bounded per-ship effects, collision queries, cache invalidation, loaded chunks and network traffic without changing authoritative volume, landing timing or gameplay. Check the 65,536-cell snapshot limit and existing large/tilted-hull constraints; report them rather than silently altering protocol or scope.
- Include all new systems added after this prompt, lifecycle transitions, cache cleanup, memory growth, multiple ships and entities, and client/server behavior. Distinguish measured hotspots from hypotheses.

Establish reproducible before/after measurements with the same revision plus recorded dirty changes, hardware, Java/game/mod versions, dependencies, quality preset, resolution, render/simulation distance, world/seed, weather, camera route, warm-up and sampling duration. Use copies for destructive gameplay scenarios. Include open ocean, irregular coasts and enclosures; dense foam/Wakes; moving and tilted ships, anchors and guides; dry and flooded hulls, glass/partial blocks, breaches, buckets, rim overflow and impact spray; and several ship/entity counts. Compare shader-off, Sodium and Iris with SDV where available, and a dedicated server with two clients, including late join, reload and repair. Capture frame-time median and p95/p99 or 1% lows, server tick times/TPS, allocations/GC, CPU/GPU timings, memory and network traffic where measurable; distinguish integrated-server from dedicated-server data. Repeat comparable runs, identify actual sample counts and variability, and compare with OPT1 only where settings and workload truly match. OPT1's prior allocation observations and rolling tick samples do not establish an FPS gain or individual tick percentiles. Never claim an improvement without comparable evidence.

Preserve wave height parity across render and physics, the distinction between original physical waves and displayed hull-clipped/modified geometry, server authority and client sync, existing gameplay, appearance and configuration semantics. Preserve flooding volume/conservation, persistence, interaction and visual/physics alignment; do not change 65,536-cell behavior without a separately justified compatible design. Do not hide costs by silently lowering quality, visibility, simulation fidelity, effect density or update frequency. Preserve the renderer's zero-allocation vertex-loop rule, bounded caches and TTL, invalidation, dimension isolation and thread safety. Check Sable/Create, Wakes, vanilla, Sodium, Iris/SDV and relevant shader paths as available. Avoid speculative rewrites, new dependencies and permanent profiling overhead. Validate each optimization against the measured bottleneck; revert only your own changes if they regress results or correctness.

Run Java 21 compileJava and the full test suite sequentially; add meaningful regression tests for affected math, caching, shaders, synchronization and physics, and run existing relevant shader/visual regression tools when applicable. Record actual test counts and distinguish automated checks from manual gameplay. Create docs/notes/OPT2_performance.md with exact setup, profiling tools/commands, scenarios, before/after results and units, variability, changes, quality/behavior checks, trade-offs and unmeasured items. Update PROGRESS.md and PROGRESSO_DOS_CHATS.md with actual results and remaining work. If a game, profiler, dedicated server or representative workload is unavailable, complete only safe work supported by evidence, mark unrun checks clearly and supply a reproducible checklist. Do not fabricate results, claim untested compatibility or guarantee smoothness on every machine. Commit only your changes and push as requested by the user; if the branch diverged, do not force push or incorporate unrelated work without resolving it safely. Finish with Status, Files changed, Verification, Issues, a concise summary and a mini-tutorial for repeating the measurements.
```
