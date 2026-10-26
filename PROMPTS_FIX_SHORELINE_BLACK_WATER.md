# Guia de Prompts Passo a Passo: Correção do Preto na Água nas Margens (Shoreline Black Water)

Este documento contém prompts em **inglês** prontos para copiar e colar, estruturados especificamente para **modelos de IA menores / mais fracos** (ex.: GPT-4o-mini, Claude 3.5 Haiku, Llama 3 8B, etc.).

---

## Instruções para o Usuário (Como usar com seu modelo fraco)

Modelos mais fracos costumam cometer erros de sintaxe ou se perder quando uma instrução pede muitas alterações em vários lugares ao mesmo tempo. Por isso, a correção foi dividida em **4 passos pequenos e cirúrgicos**:

1. **Passo 1 (Prompt 1)**: Adiciona a função utilitária `sampleWaterLight` no topo do arquivo [`OceanRenderer.java`](file:///c:/Projetos/Mod/Toin-Pirate-Sable-Seas/src/main/java/com/toin/piratesableseas/client/OceanRenderer.java).
2. **Passo 2 (Prompt 2)**: Corrige a amostragem de luz e suavização de alpha no **Ring 0** (região próxima à câmera).
3. **Passo 3 (Prompt 3)**: Corrige a iluminação no **Ring 1** e **Ring 2** (médio e longo alcance).
4. **Passo 4 (Prompt 4)**: Impede que a face inferior escura da água seja renderizada quando o jogador está fora d'água.

Envie os prompts **um por um** ao seu modelo. Cada prompt utiliza blocos exatos de `<<<<<<< SEARCH` e `>>>>>>> REPLACE` para que o modelo apenas substitua o trecho sem alucinar.

Se você preferir rodar tudo de uma só vez com um modelo mais capaz, use o **Prompt Unificado (All-in-One)** no final deste arquivo.

---

## Diagnóstico Técnico das Causas Raiz

No arquivo [`OceanRenderer.java`](file:///c:/Projetos/Mod/Toin-Pirate-Sable-Seas/src/main/java/com/toin/piratesableseas/client/OceanRenderer.java), 4 fatores combinados geram a faixa/mancha preta na transição com a terra:
1. **Luz Zero Forçada (`vertLight = 0`)**: Quando um vértice toca a terra (`!water`) ou cai na água calma (`factor <= 0.05f`), o código atribui `vertLight = 0`. Quando o quad conecta a água do mar à margem, a GPU interpola a luz do dia até 0 (preto absoluto).
2. **Amostragem Dentro de Blocos Opostos**: `Math.max(vertY + 0.5f, seaLevel + 1)` tenta ler a luz em Y=64. Em praias e encostas onde há areia ou pedra em Y=64, o Minecraft retorna 0 de iluminação para coordenadas dentro de blocos opacos.
3. **Face Inferior Escura Sobreposta**: O método `renderQuadBottom` (com normal `(0, -1, 0)` apontando para a sombra inferior) é renderizado em `RenderType.translucent()`. Como o translucent não possui backface culling (`NO_CULL`), a face inferior escura sobrepõe a face superior e escurece a superfície.
4. **Falta de Falloff de Transparência (Alpha)**: Os quads da borda terminavam abruptamente com 100% de opacidade sobrepondo a água plana da vanilla, gerando z-fighting e emendas visíveis.

---

### Prompt 1: Add Safe Light Sampling Helper Method

```text
Task: Add a safe light sampling helper method `sampleWaterLight` to OceanRenderer.java to prevent pitch-black water vertices at shorelines.

Target File:
src/main/java/com/toin/piratesableseas/client/OceanRenderer.java

Problem:
When water touches the shoreline, vertices sampled at seaLevel + 1 can land inside solid beach sand or dirt blocks. In Minecraft, sampling light inside opaque blocks returns 0 (pitch black). Furthermore, setting a fallback of 0x00F000F0 causes water to glow like a torch in the dark at night because it contains blockLight=15.

Instruction:
In `src/main/java/com/toin/piratesableseas/client/OceanRenderer.java`, locate the declaration of `cachedWaterSprite` right above `onRenderLevelStage`. Add the new `sampleWaterLight` method immediately after `cachedWaterSprite = null;` and before `public static void onRenderLevelStage`.

Use the following exact SEARCH and REPLACE block:

<<<<<<< SEARCH
    private static long lastGameTime = -1;
    private static float lastPartialTick = 0.0f;
    private static TextureAtlasSprite cachedWaterSprite = null;

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
=======
    private static long lastGameTime = -1;
    private static float lastPartialTick = 0.0f;
    private static TextureAtlasSprite cachedWaterSprite = null;

    /**
     * Safely samples water surface lighting at world position (wx, wz).
     * Steps upward if inside solid beach/cliff terrain to sample open air light,
     * and ensures vertices never receive 0 light or full torch block-light at night.
     */
    private static int sampleWaterLight(ClientLevel level, double wx, double wz, float surfaceY, int seaLevel) {
        int targetY = Math.max((int) Math.ceil(surfaceY + 0.25f), seaLevel);
        mutPos.set(wx, targetY, wz);
        int maxSteps = 6;
        while (maxSteps-- > 0 && targetY < seaLevel + 16 && level.getBlockState(mutPos).canOcclude()) {
            targetY++;
            mutPos.set(wx, targetY, wz);
        }
        int light = LevelRenderer.getLightColor(level, mutPos);
        if (light == 0) {
            mutPos.set(wx, seaLevel, wz);
            light = LevelRenderer.getLightColor(level, mutPos);
            if (light == 0) {
                // Natural sky light fallback (sky=15, block=0).
                // Do NOT use 0x00F000F0 here: that has blockLight=15 which makes water glow like torches at night!
                light = 0x00F00000;
            }
        }
        return light;
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
>>>>>>> REPLACE

Do not change any other lines. Verify the file compiles cleanly.
```

---

### Prompt 2: Fix Shoreline Lighting and Alpha Blending in Ring 0 (Near LOD)

```text
Task: Fix the black water artifact and add smooth shoreline alpha fade in LOD Ring 0 of OceanRenderer.java.

Target File:
src/main/java/com/toin/piratesableseas/client/OceanRenderer.java

Problem:
In LOD Ring 0 (Pass 1), when `!water` (touching land) or `factor <= 0.05f` (calm shoreline water), `vertLight0[idx]` is hardcoded to 0. When a quad spans from active ocean to land, the GPU interpolates vertex light from daylight to pitch black. Additionally, `vertA0[idx]` remains 1.0f, causing hard z-fighting seams against flat vanilla water.

Instruction:
In `src/main/java/com/toin/piratesableseas/client/OceanRenderer.java`, locate the vertex loop in PASS 1 (Ring 0) and replace it with the corrected version that uses `sampleWaterLight` and smooth alpha fading.

Use the following exact SEARCH and REPLACE block:

<<<<<<< SEARCH
                mutPos.set(wx, (int) (seaLevel - 1), wz);
                boolean water = level.getFluidState(mutPos).is(FluidTags.WATER);
                isWaterCol0[idx] = water;

                if (!water) {
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    factorVal0[idx] = 0.0f;
                    vertLight0[idx] = 0;
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = WATER_ALPHA;
                    continue;
                }

                float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                factorVal0[idx] = factor;

                if (factor <= 0.05f) {
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    vertLight0[idx] = 0;
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = WATER_ALPHA;
                    continue;
                }

                foamVal0[idx] = FOAM_FIELD.getFoam(wx, wz) * factor;
                GerstnerOcean.WaveSample sample = GerstnerOcean.sampleWave(wx, wz, gameTime, partialTick);
                double swell = GerstnerOcean.smoothSwell(sample.displacedY() - seaLevel, weather);
                vertY0[idx] = (float) (baseWaterLevel + swell * factor);

                int lightY = Math.max((int) Math.ceil(vertY0[idx] + 0.5f), (int) seaLevel + 1);
                mutPos.set(wx, lightY, wz);
                vertLight0[idx] = LevelRenderer.getLightColor(level, mutPos);

                if (texturedFoam) {
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = WATER_ALPHA;
                } else {
                    computeFoamVertexColor(baseRed, baseGreen, baseBlue, foamVal0[idx], wx, wz, vertY0[idx] - (float) baseWaterLevel, timeSec, colorBuffer);
                    vertR0[idx] = colorBuffer[0];
                    vertG0[idx] = colorBuffer[1];
                    vertB0[idx] = colorBuffer[2];
                    vertA0[idx] = colorBuffer[3];
                }
=======
                mutPos.set(wx, (int) (seaLevel - 1), wz);
                boolean water = level.getFluidState(mutPos).is(FluidTags.WATER);
                isWaterCol0[idx] = water;

                if (!water) {
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    factorVal0[idx] = 0.0f;
                    vertLight0[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = 0.0f;
                    continue;
                }

                float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                factorVal0[idx] = factor;

                if (factor <= 0.05f) {
                    vertY0[idx] = (float) baseWaterLevel;
                    foamVal0[idx] = 0.0f;
                    vertLight0[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = 0.0f;
                    continue;
                }

                foamVal0[idx] = FOAM_FIELD.getFoam(wx, wz) * factor;
                GerstnerOcean.WaveSample sample = GerstnerOcean.sampleWave(wx, wz, gameTime, partialTick);
                double swell = GerstnerOcean.smoothSwell(sample.displacedY() - seaLevel, weather);
                vertY0[idx] = (float) (baseWaterLevel + swell * factor);

                vertLight0[idx] = sampleWaterLight(level, wx, wz, vertY0[idx], (int) seaLevel);

                float boundaryAlpha = (factor < 0.20f) ? (factor / 0.20f) : 1.0f;
                float finalAlpha = WATER_ALPHA * boundaryAlpha;

                if (texturedFoam) {
                    vertR0[idx] = baseRed;
                    vertG0[idx] = baseGreen;
                    vertB0[idx] = baseBlue;
                    vertA0[idx] = finalAlpha;
                } else {
                    computeFoamVertexColor(baseRed, baseGreen, baseBlue, foamVal0[idx], wx, wz, vertY0[idx] - (float) baseWaterLevel, timeSec, colorBuffer);
                    vertR0[idx] = colorBuffer[0];
                    vertG0[idx] = colorBuffer[1];
                    vertB0[idx] = colorBuffer[2];
                    vertA0[idx] = colorBuffer[3] * boundaryAlpha;
                }
>>>>>>> REPLACE

Do not change any other lines. Verify the file compiles cleanly.
```

---

### Prompt 3: Fix Shoreline Lighting in Ring 1 & Ring 2 (Mid and Far LOD)

```text
Task: Fix black water lighting at shorelines in LOD Ring 1 and Ring 2 of OceanRenderer.java.

Target File:
src/main/java/com/toin/piratesableseas/client/OceanRenderer.java

Problem:
In LOD Ring 1 (Pass 2) and LOD Ring 2 (Pass 3), vertices touching land or calm shoreline water set `vertLight = 0`. In addition, active wave vertices sample light at `seaLevel + 1` which lands inside beach blocks.

Instruction:
In `src/main/java/com/toin/piratesableseas/client/OceanRenderer.java`, update the vertex sampling loops in Pass 2 (Ring 1) and Pass 3 (Ring 2) to use `sampleWaterLight`.

Use the following exact SEARCH and REPLACE blocks:

#### Block 1 (Ring 1 in PASS 2):
<<<<<<< SEARCH
                    if (!water) {
                        vertY1[idx] = (float) baseWaterLevel;
                        factorVal1[idx] = 0.0f;
                        vertLight1[idx] = 0;
                        continue;
                    }

                    float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                    factorVal1[idx] = factor;

                    if (factor <= 0.05f) {
                        vertY1[idx] = (float) baseWaterLevel;
                        vertLight1[idx] = 0;
                        continue;
                    }

                    GerstnerOcean.WaveSample sample = GerstnerOcean.sampleWave(wx, wz, gameTime, partialTick);
                    double swell = GerstnerOcean.smoothSwell(sample.displacedY() - seaLevel, weather);
                    vertY1[idx] = (float) (baseWaterLevel + swell * factor);

                    int lightY = Math.max((int) Math.ceil(vertY1[idx] + 0.5f), (int) seaLevel + 1);
                    mutPos.set(wx, lightY, wz);
                    vertLight1[idx] = LevelRenderer.getLightColor(level, mutPos);
=======
                    if (!water) {
                        vertY1[idx] = (float) baseWaterLevel;
                        factorVal1[idx] = 0.0f;
                        vertLight1[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                    factorVal1[idx] = factor;

                    if (factor <= 0.05f) {
                        vertY1[idx] = (float) baseWaterLevel;
                        vertLight1[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    GerstnerOcean.WaveSample sample = GerstnerOcean.sampleWave(wx, wz, gameTime, partialTick);
                    double swell = GerstnerOcean.smoothSwell(sample.displacedY() - seaLevel, weather);
                    vertY1[idx] = (float) (baseWaterLevel + swell * factor);

                    vertLight1[idx] = sampleWaterLight(level, wx, wz, vertY1[idx], (int) seaLevel);
>>>>>>> REPLACE

#### Block 2 (Ring 2 in PASS 3):
<<<<<<< SEARCH
                    if (!water) {
                        vertY2[idx] = (float) baseWaterLevel;
                        factorVal2[idx] = 0.0f;
                        vertLight2[idx] = 0;
                        continue;
                    }

                    float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                    factorVal2[idx] = factor;

                    if (factor <= 0.05f) {
                        vertY2[idx] = (float) baseWaterLevel;
                        vertLight2[idx] = 0;
                        continue;
                    }

                    // Smooth horizon fog taper over the last 32 meters of render distance
                    double dist = Math.hypot(wx - camX, wz - camZ);
                    double fogFade;
                    if (dist >= r2) {
                        fogFade = 0.0;
                    } else if (dist > fogFadeStart) {
                        double t = (dist - fogFadeStart) / (r2 - fogFadeStart);
                        fogFade = 1.0 - (t * t * (3.0 - 2.0 * t)); // smoothstep fade into fog
                    } else {
                        fogFade = 1.0;
                    }

                    float rawWaveY = GerstnerOcean.getWaveHeightFast(wx, wz, gameTime, partialTick);
                    double swell = GerstnerOcean.smoothSwell(rawWaveY - seaLevel, weather);
                    vertY2[idx] = (float) (baseWaterLevel + swell * factor * fogFade);

                    int lightY = Math.max((int) Math.ceil(vertY2[idx] + 0.5f), (int) seaLevel + 1);
                    mutPos.set(wx, lightY, wz);
                    vertLight2[idx] = LevelRenderer.getLightColor(level, mutPos);
=======
                    if (!water) {
                        vertY2[idx] = (float) baseWaterLevel;
                        factorVal2[idx] = 0.0f;
                        vertLight2[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    float factor = OceanEnvironment.getWaveFactor(level, wx, wz);
                    factorVal2[idx] = factor;

                    if (factor <= 0.05f) {
                        vertY2[idx] = (float) baseWaterLevel;
                        vertLight2[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);
                        continue;
                    }

                    // Smooth horizon fog taper over the last 32 meters of render distance
                    double dist = Math.hypot(wx - camX, wz - camZ);
                    double fogFade;
                    if (dist >= r2) {
                        fogFade = 0.0;
                    } else if (dist > fogFadeStart) {
                        double t = (dist - fogFadeStart) / (r2 - fogFadeStart);
                        fogFade = 1.0 - (t * t * (3.0 - 2.0 * t)); // smoothstep fade into fog
                    } else {
                        fogFade = 1.0;
                    }

                    float rawWaveY = GerstnerOcean.getWaveHeightFast(wx, wz, gameTime, partialTick);
                    double swell = GerstnerOcean.smoothSwell(rawWaveY - seaLevel, weather);
                    vertY2[idx] = (float) (baseWaterLevel + swell * factor * fogFade);

                    vertLight2[idx] = sampleWaterLight(level, wx, wz, vertY2[idx], (int) seaLevel);
>>>>>>> REPLACE

Do not change any other lines. Verify the file compiles cleanly.
```

---

### Prompt 4: Cull Dark Underside Faces When Looking from Above Water

```text
Task: Prevent dark underwater bottom faces from darkening water surfaces when viewed from above water in OceanRenderer.java.

Target File:
src/main/java/com/toin/piratesableseas/client/OceanRenderer.java

Problem:
In `RenderType.translucent()`, backface culling is disabled (`NO_CULL`). In Pass 4 (Ring 0 quad rendering), `renderQuadBottom` is called for every quad. Its normal `(0, -1, 0)` points downwards away from the sun, receiving minimum shadow lighting. When viewed from above water, this dark bottom quad renders at the exact same Y position as the top quad, darkening the water near land.

Instruction:
In `src/main/java/com/toin/piratesableseas/client/OceanRenderer.java`, locate the call to `renderQuadBottom` in PASS 4 and wrap it so it only executes when the camera is submerged below the quad surface.

Use the following exact SEARCH and REPLACE block:

<<<<<<< SEARCH
                    // Bottom Face (visible when underwater near surface)
                    renderQuadBottom(
                            consumer, poseMatrix, irisBuilder, waterBlockId,
                            x0, x1, z0, z1,
                            vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                            vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                            vertR0[idx00], vertG0[idx00], vertB0[idx00], vertA0[idx00],
                            vertR0[idx01], vertG0[idx01], vertB0[idx01], vertA0[idx01],
                            vertR0[idx11], vertG0[idx11], vertB0[idx11], vertA0[idx11],
                            vertR0[idx10], vertG0[idx10], vertB0[idx10], vertA0[idx10],
                            u0, u1, v0, v1, camX, camY, camZ
                    );
=======
                    // Bottom Face: only render when player camera is underwater beneath the quad surface
                    float maxQuadY0 = Math.max(Math.max(vertY0[idx00], vertY0[idx01]), Math.max(vertY0[idx11], vertY0[idx10]));
                    if (camY < maxQuadY0 + 0.25) {
                        renderQuadBottom(
                                consumer, poseMatrix, irisBuilder, waterBlockId,
                                x0, x1, z0, z1,
                                vertY0[idx00], vertY0[idx01], vertY0[idx11], vertY0[idx10],
                                vertLight0[idx00], vertLight0[idx01], vertLight0[idx11], vertLight0[idx10],
                                vertR0[idx00], vertG0[idx00], vertB0[idx00], vertA0[idx00],
                                vertR0[idx01], vertG0[idx01], vertB0[idx01], vertA0[idx01],
                                vertR0[idx11], vertG0[idx11], vertB0[idx11], vertA0[idx11],
                                vertR0[idx10], vertG0[idx10], vertB0[idx10], vertA0[idx10],
                                u0, u1, v0, v1, camX, camY, camZ
                        );
                    }
>>>>>>> REPLACE

Do not change any other lines. Verify the file compiles cleanly.
```

---

## Alternative: Single All-in-One Prompt (Para Modelos Médios/Capazes)

Se você preferir executar todas as alterações de uma única vez em um modelo mais capaz, utilize este prompt consolidado:

```text
Task: Fix the black water artifact at the shoreline transition between dynamic waves and calm water in OceanRenderer.java.

Target File:
src/main/java/com/toin/piratesableseas/client/OceanRenderer.java

Root Causes:
1. Hardcoded Zero Lightmap: In LOD Rings 0, 1, and 2, when factor <= 0.05f or !water, vertLight is set to 0. When a quad connects ocean to shore, vertex light interpolates to pitch black.
2. Light Sampling Inside Solid Blocks: Sampling light at seaLevel + 1 lands inside solid beach sand or dirt blocks at shorelines, returning 0 light.
3. Dark Underside Overwrite: In RenderType.translucent() (NO_CULL), renderQuadBottom (normal 0, -1, 0) is drawn at the exact same Y position as top faces, darkening the surface when viewed from above.
4. Hard Shoreline Quad Edge: Quads near the shoreline boundary lack alpha falloff, causing visible seams against resting vanilla water.

Apply the following modifications to `src/main/java/com/toin/piratesableseas/client/OceanRenderer.java`:

1. Add the `sampleWaterLight` helper method right above `onRenderLevelStage`:
```java
    /**
     * Safely samples water surface lighting at world position (wx, wz).
     * Steps upward if inside solid beach/cliff terrain to sample open air light,
     * and ensures vertices never receive 0 light or full torch block-light at night.
     */
    private static int sampleWaterLight(ClientLevel level, double wx, double wz, float surfaceY, int seaLevel) {
        int targetY = Math.max((int) Math.ceil(surfaceY + 0.25f), seaLevel);
        mutPos.set(wx, targetY, wz);
        int maxSteps = 6;
        while (maxSteps-- > 0 && targetY < seaLevel + 16 && level.getBlockState(mutPos).canOcclude()) {
            targetY++;
            mutPos.set(wx, targetY, wz);
        }
        int light = LevelRenderer.getLightColor(level, mutPos);
        if (light == 0) {
            mutPos.set(wx, seaLevel, wz);
            light = LevelRenderer.getLightColor(level, mutPos);
            if (light == 0) {
                // Natural sky light fallback (sky=15, block=0).
                light = 0x00F00000;
            }
        }
        return light;
    }
```

2. In Pass 1 (Ring 0 vertex loop):
   - When `!water` is true: set `vertLight0[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);` and `vertA0[idx] = 0.0f;`.
   - When `factor <= 0.05f` is true: set `vertLight0[idx] = sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);` and `vertA0[idx] = 0.0f;`.
   - For active waves: sample light using `vertLight0[idx] = sampleWaterLight(level, wx, wz, vertY0[idx], (int) seaLevel);`.
   - Modulate alpha by `boundaryAlpha`:
     `float boundaryAlpha = (factor < 0.20f) ? (factor / 0.20f) : 1.0f;`
     `float finalAlpha = WATER_ALPHA * boundaryAlpha;`
     Set `vertA0[idx] = finalAlpha;` for texturedFoam, and multiply colorBuffer[3] by `boundaryAlpha` for procedural foam.

3. In Pass 2 (Ring 1) & Pass 3 (Ring 2):
   - Replace all `vertLight = 0` assignments with `sampleWaterLight(level, wx, wz, (float) baseWaterLevel, (int) seaLevel);`.
   - Replace previous `LevelRenderer.getLightColor` calls with `sampleWaterLight(level, wx, wz, vertY[idx], (int) seaLevel);`.

4. In Pass 4 (Ring 0 quad rendering):
   - Wrap `renderQuadBottom` so it only renders when the camera is underwater:
     ```java
     float maxQuadY0 = Math.max(Math.max(vertY0[idx00], vertY0[idx01]), Math.max(vertY0[idx11], vertY0[idx10]));
     if (camY < maxQuadY0 + 0.25) {
         renderQuadBottom(...);
     }
     ```

Verify that the file compiles cleanly.
```
