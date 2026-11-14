# M7: native Super Duper Vanilla marine view

## Scope

The optional Iris adapter targets Super Duper Vanilla **1.3.8**, as identified in the installed pack's source, with Iris NeoForge **1.8.14-beta.1 for Minecraft 1.21.1**. It adapts only the Overworld `deferred1`, `composite` and `gbuffers_water` fragment programs. Other packs and unrecognized source layouts retain the generic marine renderer. Distant Horizons also retains that fallback because its depth projections require a separate adapter.

The user's ZIP and shader settings are never modified. Iris's expanded include result is adapted in memory before preprocessing, so the pack's current lighting, weather, colour and quality settings still control its native fog and volumetric light. No third-party shader sources are distributed with this change.

## Rendering

- The public camera/fluid state remains dry. A private fragment variable selects native water effects only on rays leaving the dry hull into ocean water below the sampled wave surface. Rays ending on dry walls or leaving the window into air retain their air shading. Actual swimming and lava retain their native uniform state.
- The existing packed hull shapes, interpolated render pose and tick-cached wave field are reused. No additional scene render, per-vertex allocation or in-game GPU readback is added. The 32-sample ray mask runs in the two existing native passes. No frame-time improvement has been measured.
- Opaque-object fog uses the exterior water distance, rather than including the dry room. Composite uses Iris `depthtex1` (pre-translucent depth) to see the scene behind glass. Native volumetric shadow integration starts after the dry segment. The biome water-fog colour is substituted locally on wet rays, including the lower-quality native scattering branch.
- Native mode requires all three recognized source passes and the uniform/sampler hooks. The generic marine post effect is skipped while native mode is enabled, avoiding a second blue filter over the pack's HDR lighting. Resources share the marine renderer's unload/reload lifecycle.
- Surface follow-up: a dry camera below the waves now selects the underside mesh, independently of its fluid state. The former dry-hull guard omitted this face and exposed the sky through the window. Only SDV water material 11102 receives the private underwater shading branch while native marine mode is active; its above-water absorption can otherwise make a thin surface transparent. Glass/other translucent materials retain their original camera mode. This adds no mask traversal or texture reads to the water-material shader.

This reproduces the pack's native fog/scattering and water-material branches, not a second complete underwater-camera rendering. Other geometry's forward lighting, shadow-map caustics, temporal history, bloom and exposure remain under the pack's normal global controls. In particular, global underwater distortion and camera effects are not forced onto the dry player. Colour/exposure therefore need not match a swimming-camera screenshot pixel for pixel.

## Verification

Java 21:

```
.\gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon
```

Passed with **257 JUnit tests**, zero failures/errors/skips on the local machine. Source-adapter tests cover scope/version gates, unchanged unknown sources, idempotence, preserving the real camera uniform, local fog substitution, water-only material selection and the actual installed pack's expanded programs. A recording consumer checks actual Ring 0 emission below/above the waves with a dry fluid state. The real-pack JUnit case skips on CI if the optional ZIP is absent.

The standalone check uses an invisible GLFW OpenGL context, Iris's actual JCPP preprocessor and the local ZIP/settings. All three adapted fragment programs compiled and linked with their original vertex programs, with the saved settings and with volumetric shadow mapping disabled (six variants). GPU mask checks passed for exterior submerged rays, dry wall/hand rays, above-water window rays, disabled mode and non-ocean columns. Driver: AMD Radeon(TM) Graphics. The tooling fixes an invalid local library-search PATH entry and supplies LWJGL Windows natives explicitly.

These are driver/source checks, **not an in-game test**. Iris mixin application, final glass appearance, moving-hull boundaries, hand/item rendering, day/night transitions and shader reloads still need runtime confirmation. Test the same saved window, then look at the walls and hand, look above the waves, and briefly compare real swimming. The existing mask's 96-metre ray limit and 64-metre horizontal wave-grid range remain.

## Files

`SdvMarineShader.java`, `SdvMarineView.java`, `MarineViewRenderer.java`, `OceanRenderer.java`, `OceanMeshMath.java`, `IrisMarineSourceMixin.java`, `IrisMarineUniformsMixin.java`, `IrisMarineSamplersMixin.java`, `IrisMarinePipelineMixin.java`, `sableseas.mixins.json`, `sdv_marine.glsl`, `SdvMarineShaderTest.java`, `SdvMarineGlCheck.java`, `OceanQuadEmissionTest.java`, `tools/verify-sdv-marine.gradle`, this note and the M7 progress/QA notes.
