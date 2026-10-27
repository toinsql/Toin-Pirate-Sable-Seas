# M3.1 Foam Pipeline Investigation Findings

### 1. Foam Quad Emitting Rings & Conditions
- **Emitting Rings:** Only Ring 0 (Near LOD, 0..radius0) emits textured foam quads; Ring 1 and Ring 2 do not emit foam quads (`OceanRenderer.java:774-873`).
- **Setup Condition:** `OceanRenderer.java:339-340`: `texturedFoam = !IrisCompat.isShaderPackActive(gameTime) && OceanFoamRenderType.isReady()`, acquiring `foamConsumer = bufferSource.getBuffer(OceanFoamRenderType.get())`.
- **Quad Emission Condition:** `OceanRenderer.java:740-742`: `if (foamConsumer != null && (foamVal0[idx00] > 0.01f || foamVal0[idx01] > 0.01f || foamVal0[idx10] > 0.01f || foamVal0[idx11] > 0.01f))`.
- **Quad Vertex Emission:** `OceanRenderer.java:753-768`: writes 4 quad vertices with `vertY0 + FOAM_Y_OFFSET`, `UV * FOAM_UV_SCALE`, lightmap, and alpha = `foamVal0`.

### 2. Physical Extent of FoamField Grid & Out-of-Bounds Behavior
- **Physical Extent:** 64x64 blocks (`GRID_SIZE = 64`, `FoamField.java:28`). Centered on camera world pos: `originX = floor(camX) - 32`, `originZ = floor(camZ) - 32` (`FoamField.java:53-54`), covering `[camX - 32, camX + 32)` and `[camZ - 32, camZ + 32)`.
- **Out of Bounds:** `FoamField.java:198-200`: `if (localX < 0.0 || localX >= GRID_SIZE - 1 || localZ < 0.0 || localZ >= GRID_SIZE - 1) return 0.0f;`. Returns exactly `0.0f` outside the 64m grid.

### 3. Per-Vertex Foam Value Computation & Jacobian/Crest Terms
- **Ring 0 Vertex Formula:** `OceanRenderer.java:577`: `foamVal0[idx] = FOAM_FIELD.getFoam(wx, wz) * factor;` (cleared to `0.0f` if non-water at line 553 or if enclosure/decay `factor <= 0` at line 568).
- **FoamField Accumulation & Decay:** `FoamField.java:83-97`: samples `GerstnerOcean.getFoamFactor()`, integrates `current += totalInput * spawnRate * dt` when `totalInput > 0.025`, decays by `decayFactor = 1.0 - 0.45 / lifetime * dt`, and advects/diffuses via `advectAndMix()` (`FoamField.java:117-140`).
- **Jacobian & Crest Term:** YES, evaluated in `GerstnerOcean.java:469-492`:
  - Jacobian determinant: `jacobian = jXX * jZZ - (jXZ * jXZ)` (`GerstnerOcean.java:469`).
  - Crest height term: `heightAboveSea = dispY - seaLevel` (`GerstnerOcean.java:475`), `hFactor = min(2.0, heightGain * (heightAboveSea - minCrestHeight) / (0.45 * max(0.5, intensity)))` (`GerstnerOcean.java:482`).
  - Gated by: `heightAboveSea > minCrestHeight && jacobian < 0.985 && intensity > 0.05` (`GerstnerOcean.java:479`).
  - Clumped by 2D noise: `clump = OceanNoise.noise2D(...)` (`GerstnerOcean.java:486-489`).
  - Formula: `foamFactor = min(1.0, comp * hFactor * clumpFactor * (0.90 + 0.40 * intensity))` where `comp = min(1.0, (0.985 - jacobian) / 0.10)` (`GerstnerOcean.java:480, 490`). Scaled by dampening in `GerstnerOcean.java:965`.
  - Shader crest modulation: `ocean_foam.vsh:30` passes `crestHeight = worldPos.y - SeaLevel`, modulated in `ocean_foam.fsh:149-151`.

### 4. Vertex Format, Attributes, and Shader Uniforms
- **Vertex Format:** `DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP` with mode `QUADS` (`OceanFoamRenderType.java:29-30, 63`).
- **Shader Attributes:** `Position` (vec3), `Color` (vec4), `UV0` (vec2), `UV2` (ivec2) (`ocean_foam.json:9-14`, `ocean_foam.vsh:3-6`).
- **Distance / Fade Uniform:** NO custom distance or ring-fade uniforms. The only distance uniforms are vanilla Minecraft fog parameters (`FogStart`, `FogEnd`, `FogColor` in `ocean_foam.json:23-25`, `ocean_foam.fsh:20-22, 169-172`).

### 5. Iris Shader Pack Behavior & computeFoamVertexColor
- **Iris Active Behavior:** `IrisCompat.isShaderPackActive()` is true -> `texturedFoam` is false (`OceanRenderer.java:339`), `foamConsumer` is null (`OceanRenderer.java:340`), textured foam quads are skipped (`OceanRenderer.java:740`), and no foam batch is ended (`OceanRenderer.java:884-887`).
- **Fake Foam Mechanism:** Ring 0 water vertices tint their RGB via `computeFoamVertexColor()` (`OceanRenderer.java:598-604`).
- **Algorithm:** In `OceanRenderer.java:1017-1096`:
  - Early-out below threshold: leaves base color if `foamAmount <= 0.020f` (lines 1022-1028).
  - Wave propagation advection drift: `driftX, driftZ` (lines 1033-1043).
  - Anisotropic surge elongation (wind streaks) & orbital harmonic distortion: `stretchedX/Z + distortX/Z` (lines 1045-1056).
  - Height modulation: `crestFactor = clamp((crestHeight + 0.15) * heightGain * 0.85, ...)` & cubic smoothstep (lines 1059-1064).
  - Procedural 2-frequency trigonometric bubble froth cells: `sin`/`cos` interference grid (lines 1067-1076).
  - Sheared flow macro clumping mask (lines 1079-1081).
  - Color lerp: lerps base water RGB toward white foam `(0.94..1.0, 0.97..1.0, 1.0)` by `finalFoam * 0.88f` with `alpha = 1.0` (lines 1088-1095).

### 6. Functions to Extend for Ring 1 & Ring 2 Foam Without Allocations
- **Pre-allocated Buffers:** In `OceanRenderer.java:72-82`, add static float arrays `foamVal1[TOTAL_VERT_1_MAX]` and `foamVal2[TOTAL_VERT_2]` (reused every frame).
- **Sampling in `OceanRenderer.renderOcean()`:**
  - Pass 1 (Ring 2, lines 351-395): compute per-vertex foam into `foamVal2[idx]` (via `GerstnerOcean.getFoamFactor()` or analytical crest/Jacobian formula since `FoamField` is bounded to 64m).
  - Pass 2 (Ring 1, lines 408-450): compute per-vertex foam into `foamVal1[idx]`.
- **Quad Emission in `OceanRenderer.renderOcean()`:**
  - Pass 5 (Ring 1, lines 782-822): add foam quad emission branch to `foamConsumer` when quad vertices have `foamVal1 > threshold`.
  - Pass 6 (Ring 2, lines 833-873): add foam quad emission branch to `foamConsumer` when quad vertices have `foamVal2 > threshold`.
  - Helper extraction (recommended zero-allocation pattern): extract `renderFoamQuad(VertexConsumer, Matrix4f, ...)` to share quad emission across Passes 4, 5, and 6.
  - Iris Fallback: extend `renderQuadTopUniformColor` (`OceanRenderer.java:923-960`) or vertex sampling to evaluate `computeFoamVertexColor` for Rings 1 and 2.
- **Foam Source Extension:** In `FoamField.java` / `GerstnerOcean.java`, use `GerstnerOcean.getFoamFactor()` (`GerstnerOcean.java:851-853`) or an expanded/analytical instantaneous crest evaluator for distances beyond `FoamField`'s 64m bounds.
