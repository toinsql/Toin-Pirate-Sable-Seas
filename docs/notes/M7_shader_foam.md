# M7: textured foam with Iris shader packs

## Cause and change

OceanRenderer explicitly disabled its textured foam and whitecaps whenever an Iris shader pack was active. Its fallback tinted the water vertices, which did not preserve the detailed foam texture through the pack's water shading.

The shader-pack path now draws foam, storm foam and whitecaps with a separate standard **entity-translucent** material. Iris replaces that standard shader with the pack's native lit program; foam is not tagged as water or emissive. The existing custom `ocean_foam` shader remains the path without a shader pack. No shader-pack ZIP or third-party shader source is modified by this foam change.

The source texture's red channel is coverage; its original alpha is nearly opaque. A cached RGBA derivative turns that coverage into transparency and uses white RGB even in transparent pixels, preserving lace gaps without dark filtering fringes. Contrast changes or resource reloads rebuild the derivative. A mip chain and trilinear filtering reduce distance aliasing. This generic material conversion approximates the custom foam shader's coverage: it does not reproduce its stochastic sampling and per-fragment noise mixing exactly.

The reusable vertex adapters supply normal, neutral overlay and the original block/sky light to the native material. Density, opacity, brightness, height response, scale, wind advection and stretch use the existing settings. UV transformation is calculated once per frame; the vertex loops allocate no objects. The pack controls final lighting, shadows, fog, HDR and exposure, so the foam is not a fullbright post overlay.

Hull clipping runs before these adapters, including raised foam/storm/whitecap layers. Separate reusable fixed buffers retain the interleaved overlay geometry until water has been drawn. Overlay passes test depth but do not write depth. Textures and buffers are released on resource reload, shader disable or level unload. Missing source resources fall back to the existing vertex-colour path and are not reopened every frame.

## Verification

Java 21:

```
.\gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon
```

Passed: **262 JUnit tests**, zero failures/errors. New cases check actual source-texture holes/visible coverage, monotonic alpha conversion and white transparent texels, disabled foam controls, camera-independent wind advection, and light/overlay/normal attributes after hull clipping.

The hidden OpenGL check compiled/linked eight actual Super Duper Vanilla programs (the native entity material plus the three existing marine-view programs, with saved settings and with volumetric shadow mapping disabled). It also built a real `NEW_ENTITY` BufferBuilder quad to verify all required attributes, uploaded the converted source texture and generated/read its mip chain. The five existing GPU marine-mask cases passed. Driver: AMD Radeon(TM) Graphics.

These checks do not launch Minecraft. Final runtime appearance, resource/shader toggles, night/shadows and other packs remain unverified. No frame-time/FPS gain is claimed: the textured overlay restores GPU work that was previously disabled. Retest the existing ship from outside in daylight and shadow/night, checking storm foam, whitecaps and the dry hull boundary, then toggle the shader pack off/on.
