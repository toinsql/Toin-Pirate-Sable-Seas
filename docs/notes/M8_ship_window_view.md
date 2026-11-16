# Above-sea ship window view

M8 uses `ShipWindowViewRenderer` and `ship_window_view.vsh/fsh`, independently compiled as an OpenGL program. It does not execute M7's `marine_view` shader or its Veil recompilation. M8 selects visible nearby glass when the camera is at or above mean sea level, regardless of its height relative to the pane or membership in the hull's interior mask. Below sea level, M7 exclusively handles cameras inside hull regions with active occlusion. Only immutable hull/glass/wave textures are shared.

The pass captures opaque depth before ocean rendering, captures ocean depth before glass, and composites the final scene through actual glass geometry. When the crest covers the exterior of the pane, submerged scenery receives water absorption and scattering. A visible wave top, foreground interior wall or hole without glass does not receive that effect. Wave undersides do not incorrectly veto the view. Wave-field sampling remains an approximation, on the existing 4-block grid.

The palette now uses `OceanRenderer.sampleWaterColor`, the same bilinearly blended biome tint as the wave vertices. It is darkened to 62%, adjusted for daylight, and dimmed slightly with water depth. M7-inspired absorption and smooth distance fog (4..64 water blocks) converge to that tint, without a fixed submerged-camera blue. The wave renderer's Fresnel reflection colour is not baked into the fog. Driver tests cover blue, green and brown palettes at four water distances. The live screenshots below predate this palette follow-up; its final appearance remains pending a new visual comparison.

## Verification — 2026-11-15

- `./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon`: passed. Includes six dedicated driver cases using the new resources: clipped crest/seabed, no glass, foreground wall, receding crest/air, transparent underside and visible wave top. Existing Java tests and ten SDV variants also passed.
- Launched `runClient`, entered the user's most recent `New World` at its saved ship/window position, and issued `/sableseas wave height 5`.
- Client log: `Independent ship window shader ready` at 23:16:40; the new program really compiled in the game. Iris shaders were disabled. The separate Veil failure for the legacy M7 shader remains in the log and does not prevent this program from running.
- Five F2 screenshots were saved under `run/screenshots`: `2026-11-15_23.17.25.png`, `23.17.33.png`, `23.17.49.png`, `23.18.11.png`, `23.18.42.png` (same date prefix for each).
- The 23:17:33 capture shows blue submerged kelp scenery through the pane; 23:18:42 shows the visible surface/foam in front. This sequence did not reproduce the near-black window from the user's earlier screenshots. Camera orientation shifted slightly when the client gained mouse focus; no player movement commands were issued.
- Restored `/sableseas wave height 3` and left the world paused.

This is a limited visual check at one window. Other ship orientations, the transition across mean sea level, shader-pack appearance, resource reload and multiplayer remain unverified. Flood-water rendering and bucket interaction were not tested in this sequence.

## Intermittent dark scenery follow-up

The user subsequently reported intermittent black patches. A pane-only submersion gate discarded a ray when a trough was immediately outside the glass, even if submerged scenery lay farther along the ray. That gate is removed; the exterior water-distance integration now decides whether optics are needed. A depth value of 1 no longer discards underwater background beyond the opaque render range.

The first follow-up live run still showed a dark area. Wave-top/underside selection now reconstructs the camera-facing normal from derivatives of the captured ocean positions, rather than relying on the coarse height field. A confirmed underside supplies a minimum water path when a narrow crest falls between grid samples. Degenerate derivatives retain the sampled-height fallback. No palette or M7 resource changes are included.

## Visibility and range follow-up

Nearby hull candidates no longer require the camera inside a dry interior cell. Cached glass shapes are tested against the screen and up to nine sight rays per shape, ignoring fluids; fully hidden or offscreen panes skip framebuffer capture and compositing. The centre plus inset corners allow partially obstructed panes. These probes are a conservative approximation: extremely narrow visible slivers between probes can still be missed. The shader also rejects foreground opaque geometry per pixel and enforces a 20-block world-space limit at the nearest glass face. Multiple visible nearby ships are composited in sequence. M7 shader resources are unchanged.

The original range follow-up passed `compileJava test` and the GPU suite, including camera positions above/below the hull, oblique rays through the pane, foreground walls, and glass inside/outside 20 blocks. No new live-game check or FPS benchmark was run for that follow-up.

## M7/M8 ownership correction

The user clarified that height independence applies relative to the glass, not across the sea-level boundary. M8's CPU eligibility is now determined only by camera Y versus mean sea level, never by cached visible windows. A below-sea camera clears M8's pending pass before selection or rendering; the fragment program also returns the scene unchanged below sea level. M8 no longer writes `SdvMarineView.PARAMETERS` during its render event. M7's existing `waterView`/occlusion selection and shader resources remain unchanged. Driver regressions cover cameras immediately below/above sea level and preserve the above-hull oblique view and 20-block checks.

`compileJava test` and the GPU suite passed, including dry-pane/distant-crest, far background, and deliberately under/overestimated crest heights with rasterized underside/top geometry. The final program was reloaded in `New World` (log ready at 23:32:33) and F2 captures taken at 23:33:04, 23:33:25 and 23:33:54 with waves at 5x. The increasing internal water surface obscured much of the pane, so these captures are not conclusive proof against every intermittent patch. Height was restored to 3x and the world paused. The remaining visual retest should use the same exposed window during several crest/trough transitions; no flood levels were cleared for this check.

## M8 code review corrections

Previously each ship copied the already modified main colour buffer, so two aligned windows could apply absorption/fog twice. All ships now read one immutable capture. With multiple candidates, a separate composition depth buffer selects the nearest eligible glass face per pixel. Rejected pixels are discarded. One visible ship retains the direct path, with no additional composition target allocated or extra colour copies. World depth is never used for window priority or modified by this operation. Palette, wet-path selection, 20m range and sea-level ownership are unchanged.

State capture now precedes target allocation and shared texture uploads. A scoped guard restores program, VAO, framebuffer bindings, viewport, texture bindings/active unit, depth state/range, colour masks, blend/cull/scissor enables, clear values and pixel unpack settings, including an exceptional exit. Texture restoration also updates Minecraft's binding cache; textures retired during a shared cache refresh are left unbound instead of rebinding a deleted ID.

The independent runner is `./gradlew compileJava test -I tools/verify-ship-window.gradle shipWindowCheck --no-daemon`. It retains the existing M8 selection/colour cases and adds near/far windows in both orders, duplicate windows, and GL-state restoration after a simulated failure. This is a hidden-driver check, not an in-game or FPS verification. M7 fixes are owned and verified in the M7 chat.
