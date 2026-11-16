# M7 marine-view regression corrections

Scope: preserve the approved M7 below-mean-sea, camera-inside-occlusion path and its fog/colour from 7ff9eed. The independent M8 visible-window path remains at/above mean sea level. No wave/foam formulas, hull classification, flooding solver or render-distance fog were changed.

## Native SDV

The earlier M8 attempts deferred all marine selection until composite. This left deferred1 using atmospheric air fog even for submerged exterior rays through M7 glass. Both stages now select the private underwater branch per ray again. Deferred uses hull/glass/wave geometry only; it never reads ocean depth because that frame's ocean has not been drawn yet. Composite keeps its wave-top/underside depth check. The real Iris camera fluid uniform stays unchanged.

Sky depth one no longer bypasses the SDV marine classifier. The same glass, hull and water intervals decide whether the ray is submerged. Above-water sky, room walls, open apertures, mesh tops and disabled paths retain their existing exclusions.

## Glass cache

Shapes are cached by plot, block-edit revision, bounds and loaded-chunk identity signature instead of the periodically replaced interior-map object. A normal 40-tick interior refresh therefore does not rescan every block for glass. HullPlotMixin notifies a small synchronized weak-key edit epoch table independently of the existing map invalidation. Chunk replacement, bounds changes, resource reload and edits invalidate the shape cache. Upload checks include the cached glass list, so edits can refresh glass even while the interior-map object is still the same. No new per-vertex allocations were introduced.

## Veil compiler failure

Reproduced the logged unexpected-VEC3 failure with the actual bundled glsl-processor 0.2.3: its source printer emits a standalone `index++;` without a semicolon, yielding `index++ vec3 low` in boxCorner. The equivalent `index += 1;` survives its rewrite. The standalone regression now compiles the rewritten source and runs the nine original fog/masking pixel checks against that program, rather than checking only unprocessed GLSL. The fog coefficients and palette from 7ff9eed are unchanged.

## Verification

Java 21 command: `./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck -I tools/verify-vanilla-marine-fog.gradle vanillaMarineFogCheck --no-daemon`.

Final result: BUILD SUCCESSFUL, 292 Java tests with zero failures, ten actual SDV variants, native masks including deferred with stale ocean depth and submerged sky, the existing foam coverage/reflection fixtures, the M8 window regression harness, and nine Veil-rewritten M7 fog/mask pixel cases passed. Evidence: build/qa/m7-repair-final-verified.log; the rewritten shader is saved to build/qa/m7/marine_view-veil.fsh. Initial concurrent Gradle runs caused temporary class-output/I/O conflicts; the final verification ran after the M8 build was released.

No new Minecraft runtime/visual or FPS test was performed. The Veil syntax issue is reproduced and fixed in the real parser-to-driver pipeline; a new live-client validation of the complete Veil dynamic-buffer path remains outstanding. The user's pre-existing removal of run/mods/aero_cam_sync-1.4.0.jar was preserved and not committed.
