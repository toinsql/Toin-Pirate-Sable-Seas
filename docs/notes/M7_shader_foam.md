# M7: textured foam with Iris shader packs

## Shared coverage and native water integration

The user reported that foam still covered the sun's reflection and density 1 with SDV looked much stronger than density 1 without shaders. The generic material conversion approximated the standalone shader: it omitted the macro/noise envelope, transformed opacity/density before interpolation, and added a final 3x alpha gain. Its separate material also replaced water's reflection inputs where foam overlapped.

The standalone shader and the SDV adapter now call the same `foam_coverage.glsl` functions. Noise, stochastic texture sampling, transport, mixing, stretch, height sensitivity, contrast, density and opacity retain the original standalone formula. SDV uses the original texture's red channel rather than a pre-converted coverage image. Temporal masks stay raw until fragment evaluation; no density multiplier calibrates one mode to the other. The generic fallback for other packs remains approximate.

For generated ocean quads, SDV receives regular foam in the otherwise unused vertex alpha and storm/whitecap masks in normal x/z. Its vertex adapter restores the original up/down normal before computing TBN. Only the recognized, fully bound Overworld adapter enables this transport. Existing clipping interpolates the masks, and near/mid/far fade and whitecap controls remain applied. Base coverage has the original 8-bit precision; the two masks transported by normalized signed normal bytes have 1/127 precision. This is a small quantization difference, not a density-scale conversion.

The fragment shader evaluates the shared pattern once for all three layers and blends their pigment into the WATER albedo before native lighting. Water's normal, smoothness, dielectric reflectance and reflection outputs are retained, so native sunlight/SSR is evaluated together with foam instead of hidden by a second matte material. Pigment composition happens in linear space with premultiplied alpha; it is equivalent to overlay coverage on translucent water without attenuating the foam twice. Each layer respects the original discard threshold and saturates its blend coverage before combining.

Separate overlays remain for whitecaps outside the generated ocean surface (for example static coastal water), with the shared SDV coverage formula. Other packs/dimensions use their existing generic path. The source ZIP is unchanged. Sampler filtering matches the standalone source texture, and pipeline destruction clears the native transport and shader-state cache. The implementation reuses existing mask arrays/vertex fields and adds no per-frame foam texture upload, wave evaluation, vertex-loop allocation or full-screen pass. No FPS gain is claimed.

Verification on Java 21:

```
.\gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon
```

Passed: 271 Java tests, ten actual SDV program pairs, the existing marine/alpha/MRT GPU checks, 192 coverage cases comparing the ORIGINAL standalone fragment shader with both shared and native-helper paths (pixel alpha tolerance 0.00005), and 20 transparent-water/pigment composition cases. Density 0.1 and 1, disabled controls, opacity/contrast, crests/troughs, clipping interpolation, raw-mask transport and underside normal preservation are covered. The original shader is retained only as an independent test fixture.

Automated captures on the copied `M7FoamLiveQA` world used density 1 and confirmed native integration active with SDV, inactive with shaders off and active again after re-enabling. `run/screenshots/M7FoamIntegratedSDV.png`, `M7FoamMatchedVanilla.png` and `M7FoamIntegratedSun.png` show the corresponding views and preserved sunlight. The wave/foam fields advanced between captures, so these images are not a pixel-parity assertion; the controlled GPU fixtures provide that comparison. The confirmed run and its shader toggle completed successfully. An earlier run with shaders disabled by saved configuration was rejected as a native-path check. Temporary time/rotation/settings/capture controls were removed, the original world was not opened, and `iris.properties` was restored with an identical SHA-256 hash. This is not a storm/ship-shadow stress test or a benchmark. The existing Veil dynamic `marine_view` recompile warning also occurred; no native SDV or `ocean_foam` compile failure occurred.

## Earlier wave-normal lighting follow-up (fallback overlays)

The native water integration above supersedes this separate material on generated ocean quads. Smooth foam normals and the rough dielectric material remain for fallback overlays outside that surface.

The user confirmed the render-phase correction and requested sunlight/shader interaction for foam. Previously its adapter always supplied an upward normal; SDV used its default entity material and flat TBN. Foam therefore lacked the changing surface orientation of the displaced waves.

`FoamSurfaceNormals` caches central finite-difference slopes from the final stitched height grids, with one-sided differences at grid edges. ShaderFoamConsumer samples those slopes at the emitted world position, including fractional vertices produced by hull clipping, and supplies a normalized upward-facing normal. The three grids reuse about 140 KiB at maximum configured sizes, update only for textured shader foam, and add no wave evaluations, block queries or vertex-loop allocations. Normals are computed from existing geometry, so Gerstner height/physics math is unchanged. No frame-time improvement is claimed.

The SDV source adapter retains ordinary entities' flat TBN and material but gives foam a separate smooth normal varying. Foam uses smoothness 0.28, dielectric reflectance 0.02, no emissive light and modest native subsurface scattering (0.12). These are an optical approximation for wet porous foam: a broad highlight with diffuse light, rather than the glassy water material. Native sun/moon illumination, shadow maps, GGX highlights, composite reflections, fog and exposure remain responsible for the result. Texture coverage/opacity, hull masks and the corrected post-deferred draw phase are unchanged. Other packs receive the mesh normals through their native entity material; the specific material adaptation targets SDV 1.3.8.

Java 21 `compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed with 269 tests and ten real SDV program pairs. New regressions cover flat/tilted surfaces at each LOD spacing, continuous normals across quad edges, fractional sampling with a nonzero camera origin, grid recentering and the smooth foam-only source adaptation. Existing alpha/MRT/marine GPU checks passed.

An automated launch on the copied `M7FoamLiveQA` world switched that copy to day and night and saved engine framebuffers at `run/screenshots/M7FoamSunlight.png` and `M7FoamMoonlight.png`. They show the foam adapting to bright daytime light and darker blue nighttime light without restoring the white blanket. `runClient` completed successfully, including world saving. The original world was not opened or changed, and the temporary capture/time-control code was removed. This was not a dedicated ship-shadow, storm, shader-toggle or performance benchmark.

## Cause and change

OceanRenderer explicitly disabled its textured foam and whitecaps whenever an Iris shader pack was active. Its fallback tinted the water vertices, which did not preserve the detailed foam texture through the pack's water shading.

The generic shader-pack fallback draws foam, storm foam and whitecaps with a separate standard **entity-translucent** material. Iris replaces that standard shader with the pack's native lit program; foam is not tagged as water or emissive. The existing custom `ocean_foam` shader remains the path without a shader pack. SDV now uses the water integration above for generated ocean geometry. The shader-pack ZIP is unchanged; the SDV-specific corrections adapt expanded sources in memory.

The source texture's red channel is coverage; its original alpha is nearly opaque. A cached RGBA derivative turns that coverage into transparency and uses white RGB even in transparent pixels, preserving lace gaps without dark filtering fringes. Contrast changes or resource reloads rebuild the derivative. A mip chain and trilinear filtering reduce distance aliasing. This generic material conversion approximates the custom foam shader's coverage: it does not reproduce its stochastic sampling and per-fragment noise mixing exactly.

The reusable vertex adapters supply normal, neutral overlay and the original block/sky light to the native material. Density, opacity, brightness, height response, scale, wind advection and stretch use the existing settings. UV transformation is calculated once per frame; the vertex loops allocate no objects. The pack controls final lighting, shadows, fog, HDR and exposure, so the foam is not a fullbright post overlay.

Hull clipping runs before these adapters, including raised foam/storm/whitecap layers. Separate reusable fixed buffers retain the interleaved geometry and draw water before overlays: Iris's global fully-buffered source can defer `endBatch(RenderType)`. Overlay passes test depth but do not write depth. Textures and buffers are released on resource reload, shader disable or level unload. Missing source resources fall back to the existing vertex-colour path and are not reopened every frame.

## Opacity and square-cut follow-up

The user's first runtime check found transparent foam and grid-shaped cuts. SDV 1.3.8's native entity shader uses flat vertex alpha/lightmap varyings and only applies vertex alpha in a nametag special case. Its water vertex shader also adds a separate 0.05-block current animation, making the Gerstner water intersect the separately drawn foam.

The SDV adapter now adds smooth coverage and lightmap varyings exclusively for the mod's foam batch. Ordinary entities retain the original flat values and nametag branch. Near-zero resulting foam alpha is discarded before MRT outputs. Dense texture cores and strong simulated foam now reach full opacity at default settings; empty lace gaps remain transparent and low-density edges still fade to zero.

A dynamic per-draw Iris uniform marks foam and ocean batches and is restored in a `finally` block. Only the mod's ocean mesh skips SDV's additional water displacement; ordinary water retains the pack's animation. No Gerstner height calculation, hull mask, shader-pack ZIP or per-vertex allocation was changed. Other packs receive the denser generic material and controlled draw order, but the smooth-varying/displacement adapter is specific to SDV 1.3.8.

## Verification

### Native material buffers and moving-block compilation

A runtime probe on the copied `M7FoamLiveQA` world reproduced the white ocean and identified a second cause: SDV blended scene colour but disabled blending on its three auxiliary normal/albedo/material outputs. Their `vec3` outputs implicitly supplied alpha one. Even faint foam therefore replaced water's material data before the composite pass.

The adapter now supplies coverage alpha on all three outputs. A narrow Iris shader-bind hook enables indexed alpha blending for those buffers only during the adapted foam batch, after the pack's own blend overrides. Shader clear and the renderer's `finally` restore the captured states. This adds no vertex-loop allocations and does not alter the shader-pack ZIP.

The first version missed two constant `vec3` assignments in the block shader's End-portal branch, producing the reported `moving_block.fsh` compiler error. Both assignments now supply explicit alpha one with `vec4`, preserving ordinary portal behavior. The actual block shader and the source regression assertions cover that branch.

Java 21 `compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed with 265 JUnit tests and ten real SDV shader pairs. The new four-target GPU regression reproduces the native overwrite and verifies that 5% foam over material value 0.1 yields 0.145 instead of 1; empty coverage preserves water and blend enable states are restored. An initial corrected in-game launch loaded the pack without GLSL errors but subsequently crashed in native `glfw.dll` before a comparison capture.

A second automated launch successfully loaded SDV in `M7FoamLiveQA`, captured the engine framebuffer after 160 client ticks and shut down cleanly (`BUILD SUCCESSFUL`). `run/screenshots/M7FoamFixedQA.png` still shows the white-ocean appearance compared with `build/qa/foam-live/before.png`. The moving-block compilation failure was fixed, but the white appearance was not resolved by the material-buffer change. The isolated MRT test was not proof of correct final pack compositing. The original world was not used for these launches, and the temporary capture hook was removed.

### Render phase correction: verified in the copied world

The decisive test drew the same ocean first with the native foam overlay, then with both foam consumers disabled while retaining the unmodified water colours. Both captures still showed the pale blanket. The real foam draw had the correct pass uniform, blending enabled on all four targets and a 1024x1024 coverage texture with alpha ranging from 0 to 255. Foam alpha was therefore not the remaining cause.

Iris 1.8.14's `beginTranslucents()` copies opaque depth to `depthtex1` and runs the deferred composites. Our fixed-buffer immediate draw at `AFTER_BLOCK_ENTITIES` preceded both operations. SDV's water shader uses that depth for water attenuation and edge brightness. Water drawn before the deferred boundary also entered the wrong lighting stage.

OceanRenderer still builds and clips geometry once at the existing event, but queues its fixed buffers. The existing optional pipeline mixin flushes water, foam and whitecaps at `beginTranslucents` RETURN, after the depth/deferred preparation and before translucent glass. Pass uniforms and blend restoration bracket the actual draw. No second mesh pass, extra full-screen depth copy or vertex-loop allocations were added. The non-Iris path retains its previous draw timing.

Automated engine captures in `M7FoamLiveQA` confirm that the blanket is gone: `run/screenshots/M7FoamQueued.png` shows localized lit foam over transparent native water; `M7FoamQueuedWaterOnly.png` shows the same water without the overlay. Baselines are saved in `build/qa/foam-live/before-normal.png` and `before-water-only.png`. The original world was not opened. Temporary capture/probe/disable code was removed. The QA process exited with native status `0xC0000409` after saving both captures, so this run is not recorded as a clean shutdown or a stability test.

`compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed with 265 tests, ten actual SDV program pairs and the existing GPU fixtures. This verifies the pictured sunset view with the installed SDV pack; other packs, long sessions and performance measurements are outside this visual check.

### White-ocean regression correction

The user reported a white blanket after the opacity/cut follow-up. Its expanded texture curve and boosted vertex mask spread coverage too far, and the adapter only covered `gbuffers_entities`. Iris can choose `gbuffers_block` during the block-entity rendering phase; that program does not consume vertex alpha at all. The source adapter now covers both vertex/fragment pairs, gated to the foam batch. Normal entities and block entities retain their original material behavior.

The texture stores its contrast-adjusted coverage without the broadening smoothstep. Simulated coverage is subtracted from that texture before a final opacity gain: `clamp((texture - (1 - mask)) * 3, 0, 1)`. The gain cannot create positive coverage when the mask is zero. The vertex mask's previous saturation boost was removed. Dense covered cores remain opaque, while weak background foam no longer produces a white sheet. This remains an approximation of the custom shader, whose additional stochastic/noise mixing is not reproduced exactly.

The corrected suite passed with **265 JUnit tests**. Actual-texture tests require zero coverage for an empty mask and less than 3% mean coverage for a weak simulated field. Ten real SDV program variants compiled/linked, including the newly adapted block-entity program. Both entity and block-entity minimal fixtures were rasterized through the same source adapter and checked for bounded coverage, rejected empty regions and unchanged pass-zero alpha. No in-game check was performed for this correction; the user's reported angle still needs a visual retest.

Java 21:

```
.\gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon
```

Passed: **264 JUnit tests**, zero failures/errors. Cases check actual source-texture holes/visible coverage, opaque dense cores, monotonic alpha conversion and white transparent texels, disabled foam controls, camera-independent wind advection, light/overlay/normal attributes after hull clipping, and the SDV source adapter's gated changes.

The hidden OpenGL check compiled/linked eight actual Super Duper Vanilla programs, including the adapted vertex/fragment pairs (the native entity material plus the three existing marine-view programs, with saved settings and with volumetric shadow mapping disabled). It also built a real `NEW_ENTITY` BufferBuilder quad, uploaded the converted texture and generated/read its mip chain. A minimal fixture passed through the same entity-source adapter was rasterized: measured quarter/three-quarter alpha matched the smooth gradient, while pass zero retained ordinary entity alpha. The five existing GPU marine-mask cases passed. Driver: AMD Radeon(TM) Graphics.

These checks do not launch Minecraft. Final runtime appearance, resource/shader toggles, night/shadows and other packs remain unverified. No frame-time/FPS gain is claimed: the textured overlay restores GPU work that was previously disabled. Retest the existing ship from outside in daylight and shadow/night, checking storm foam, whitecaps and the dry hull boundary, then toggle the shader pack off/on.
