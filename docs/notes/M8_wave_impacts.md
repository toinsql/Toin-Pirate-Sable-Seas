# Wave impacts above the ship rim

## Requested behaviour

The user specified a low-rising irregular curtain of water that falls inward, with separate droplets. Only water actually arriving inside adds flood volume. Ship hydrodynamic impact/balance remains active, while protected interior/deck entities must not be treated as immersed in the exterior crest. Droplets that hit the floor remain briefly before fading.

The first generated distant splash silhouette and subsequent foam-lace mask were rejected. The Physics Mod foam image was a reference for a properly constructed material texture, not a request to copy its design. The two shipped new generated materials are:

- `assets/sableseas/textures/environment/wave_spray_sheets_v1.png`: torn liquid sheets, elongated strands and larger separate droplets.
- `assets/sableseas/textures/environment/wave_spray_mist_v1.png`: clustered fine atomized spray, following the user's perfume-spray comparison.

Both original PNGs are 1254x1254 RGB density masks. White means spray density; black means empty. At resource preparation the renderer converts density into white RGB plus alpha, with a mild gamma lift for fine droplets. They are coloured by biome water tint and world lighting at draw time. Neither is a normal map or a static picture of a complete impact. The water curtain and mist volume are formed by geometry and animation. Original generated sources remain in the Codex generated-images directory; the existing ocean foam and Physics Mod reference were not overwritten.

## Implementation

`HullCrestMask` caches the protected footprint, structural top columns and exposed rim sites. The early vertical extension, even after restricting it to interior air columns, could remove exterior crests beside the visible ship and leave foreground crests overlapping the interior: projecting a high wave vertically differs from viewing a lower rim at an angle. The extra ocean/Wakes render cut now uses a perspective pyramid from each protected column's top to the camera. Wall/deck tops are included in this view mask so foreground waves do not cover their visible wood surfaces. Original finite M7 boxes still run first, and the extra view cut does not reach below the rim or project a rim above the eye. Non-view queries retain their separate column mask and existing entity protection. All three ocean LOD paths, foam/whitecaps and Wakes share the viewpoint. M7/window shader resources are unchanged.

The render broad phase includes the camera-to-hull segment, because a foreground crest can obscure the hull even when outside its original world sphere. In plot space, six normalized preallocated planes clip the original surface triangles while preserving their interpolated UVs and vertex attributes. No world-height deformation or vertex-loop allocation is introduced. The cached top outlines are still block based, so fractional boundary fixtures need visual checks. Physical impact sites still use the full structural boundary.

The same column footprint shields entity fluid queries for four local blocks above the rim, covering players standing on the deck. Existing interior/flood queries continue handling lower compartments. Ship buoyancy, drag and impact forces continue sampling the exterior ocean through the existing hydrodynamics path; the wave spectrum and height formulas were not changed. M7 and ship-window shader resources were not modified.

`WaveImpactRenderer` samples the current displayed ocean mesh outside exposed rim sites, selecting faces against the dominant wave/wind direction. It emits bounded ship-local ballistic ribbons using the sheet material, overlaid with fine-mist billboards using the second material. Response scales with head above the rim and fades at birth/death. Limits: 96-block view range, 24 bursts and 128 droplets per ship, 512 droplets across visible states, eight new rim sites per tick and six-tick per-site cooldown. Three fixed render buffers retain the sheet material and two cropped atlases simultaneously; their render types test terrain depth without writing depth, preventing the overlapping spray layers from fighting each other. Resource reload rebuilds their density textures; leaving the world clears active effects.

To catch crests touching only part of a rim block, both client and server now sample the centre and offsets of +/-0.49 blocks along that same face, 0.04 blocks outward. A wet end can trigger an impact even if the centre is below the rim. Missing/dry samples do not invent water. The cooldown was reduced from eight to six ticks; the existing per-pulse volume formula, capacity/landing checks and total effect limits remain unchanged.

After screenshot feedback about rectangular stretched stamps, each mask now produces a 4x4 atlas of 128px cards. Every variant samples only 24–34% of the source width/height with bilinear filtering. An irregular radial falloff reaches zero before every card boundary, and near-black source noise is removed from coverage. Random rotation, square proportions and overlapping cropped mist pieces avoid visible rectangular outlines. Curved ribbons use metre-scaled UVs along their ballistic arc instead of fitting the complete image across their width, with subdivided alpha fades on both sides and both ends. The original two PNGs are unchanged.

Source-side detection correction: Gerstner's phase is `k * (D dot P) + omega * t`, so crests propagate along `-D`. The source-facing outward rim normal must therefore align with `+D`. The original negative-dot filter selected the opposite side and could suppress spray on the very wall receiving the wave. Client visuals and server parcels now share `WaveImpactMath.facesWave`, using normalized horizontal alignment so ship rotation and scale do not change its meaning. Local wave height must still exceed the rim; the client continues using the current displayed mesh and the server its existing hydrodynamic sampler. Both scans resume after the last examined rim when capped, instead of always favouring the first entries. Existing per-site cooldowns and total effect limits remain in place. This is still dominant-direction selection; secondary cross-swells nearly parallel to the selected faces remain a limitation.

Droplets use swept collision checks against actual plot voxel shapes. A floor collision leaves a flattened wet spray patch just above the surface for 35–54 ticks (1.75–2.7 seconds), fading over the final 15 ticks. Wall collisions retire the droplet. Airborne droplets use cropped sheet/mist variants and grounded patches use cropped sheet variants, not vanilla splash sprites. Airborne trajectories remain in ship-local gravity/coordinates, so extreme rolls and fast manoeuvres need manual review.

On the server, `ShipFloodManager` checks exposed rim sites every two ticks with the existing damped hydrodynamic sea sampler. A short ballistic trace finds the first solid landing; only an interior landing queues a bounded flood parcel. Its arrival delay matches the flight time, and the parcel is applied exactly once. Closed roofs and wall hits do not add water to the room below. Accepted water is capped by cell capacity, with excess offered to interior cells above, and participates in the existing sync/persistence/weight pipeline. Airborne pending parcels themselves are transient across quit/unload.

Per-pulse volume is `floodRate * sqrt(clamp(head, 0, 6)) * 0.16` cells. Direct open-top ocean inflow is disabled only for the manager's flooding step, so a crest is not counted once as an exterior water block and again as a spray parcel. The default pure `FloodGrid.step` overload retains its existing behaviour for callers/tests; horizontal/bottom breaches continue to work. Existing persistent flood weight remains active.

Spray visuals are detected locally rather than sent as a new network payload; clients can differ slightly in burst timing because their displayed meshes/partial ticks differ. Flood volume remains server authoritative and uses the existing flood sync. The server trace uses block solidity for the main curtain parcel while client droplets use exact voxel shapes, so partial fixtures are conservative on the server.

## Verification

- Perspective correction: two regressions failed with vertical columns (`build/qa/m8-crest-perspective-reproduction.log`). `./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed (`m8-crest-perspective-verified.log`); final `./gradlew compileJava test --no-daemon` passed after adding full-path and wall-top coverage (`m8-crest-perspective-final.log`). Checks include dense ray-reference samples of nonplanar crests, all viewing quadrants, distant coordinates, unchanged below-rim clipping, foreground crests beyond the original hull sphere, rotated ship poses, raised foam and partial rim contact. No new in-game or FPS measurement: retest high waves from each side at the reported angle, then from the deck.
- Source-side correction: two new direction tests failed with the previous filter after extraction into the shared helper (`build/qa/m8-impact-facing-reproduction.log`). `./gradlew compileJava test --no-daemon` passed after correction (`build/qa/m8-impact-facing-verified.log`). The tests follow a crest using the actual Gerstner sampler in six directions, check source/receding/parallel faces, and rotate/scale hull normals. No new in-game capture or FPS measurement was made; retest the receiving side shown in the user's screenshot, then rotate the ship and compare both long sides and both ends.
- Screenshot correction: `./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed. Log: `build/qa/m8-impact-edges-verified.log`. The outer-wall extrusion regression failed before correction (`m8-impact-edges-reproduction.log`). Tests additionally cover unchanged lower apertures, dense nonplanar-wave clipping, large world coordinates, fully transparent sprite borders, crop bounds and ribbon material scale. A code-generated preview of all 32 cropped cards was visually inspected at `build/qa/m8-spray-crops-preview.png`; this is not an in-game capture.
- `./gradlew compileJava --no-daemon`: passed.
- `./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon`: passed, including the existing SDV/window driver regressions.
- Final `./gradlew compileJava test --no-daemon`: passed after lifecycle/cache cleanup.
- New tests cover open-hull landing, sealed-roof exclusion, bounded single-count flood parcels, capacity clamping, ballistic rise/fall/fade, crest clipping above the hull, unchanged lower aperture space and mask cache reuse.

Logs are `build/qa/m8-wave-impact-compile.log`, `m8-wave-impact-verified.log` and `m8-wave-impact-final.log`. PNG dimensions/pixel formats were checked with ffprobe. These checks do not validate the new effect's in-world appearance or FPS. No client session was launched or controlled for this change.

## Manual retest

Restart the client to load Java changes, then use the user's existing boat/camera setup:

1. Keep waves below the rim: no large overtopping curtain should appear.
2. Raise crests above the rim: the exterior mesh must stop covering the protected footprint, and spray must originate at the windward local rim. Check both sheet fragments and dense fine mist without black rectangular backdrops.
3. Watch falling droplets hit the deck/floor, rest visibly for about two seconds, then fade without entering blocks or floating above them.
4. With an open hull, inspect flood volume after the curtain lands. With a closed roof, the room below must stay dry. Verify side-hole ingress and bucket removal still work.
5. Stand inside/on the deck during the crest: the exterior ocean must not trigger swimming or ocean pushes there. The ship must still bob and respond to impacts; swimming outside remains normal.
6. Check night lighting, glass, partial machines/slabs, moving/rolled ships, the 96-block range edge, shader-off and SDV rendering, and F3+T reload.
7. In multiplayer, compare flood levels and verify both clients see spray. Exact visual pulse timing may differ. Save/reload should retain arrived flood volume and clear transient droplets.

Visual density, scale, lifetime tuning, complex cross seas, large hull cost and representative multiplayer/FPS measurements remain pending user feedback.

## Connected rim spray

The client connects touching rim edges at the same elevation, including turns around the bow. Each uninterrupted wet run has a single peak. Local head and relative closing speed determine the peak, with a small preference for the existing peak to stabilize ties. Neighboring edge heights meet at their shared endpoint. A dry gap separates active runs, while recently wet edges lose height and opacity over 30 ticks. Drops detach at the peak when the relative closing speed reaches one block per second. Server flood parcels continue to follow their existing landing simulation.

The two transparent materials were generated with built-in ImageGen and stored under `assets/sableseas/textures/environment`. The original prompts were:

- `rim_foam.png` — “Photorealistic natural VFX game material, seamless horizontally tiling flattened ribbon of churning saltwater foam viewed side on. Consistent density across the width, intricate bubbles, silver-white threads and translucent gaps, irregular fading upper and lower borders. Transparent background. Wide landscape material swatch edge to edge horizontally. No objects or text.”
- `rim_sheet.png` — “Photorealistic natural VFX game material for a curling sheet of seawater. Macro front view of a thin vertically stretched translucent silver sheet pierced by irregular holes and torn into wisps along its upper edge. Even scale across width, tileable left to right, transparent margins vertically, true alpha, monochrome for tinting. No scene, no objects, no text.”

## Direct impact and lateral overflow

A direct impact uses the horizontal approach of the hull relative to the local water. It requires at least 0.35 blocks per second of approach along the outward face normal and an approach angle no greater than 60 degrees from that normal. Each ship selects one strike point for the pulse. That point remains fixed while the splash falls away over 1.5 seconds. Drops still require at least one block per second of closing speed.

A passing crest bends locally into the rail, using its actual block footprint. At contact it approaches 0.2 blocks below the local top, with less inset for thin blocks. The ocean joins the original wave outside that short transition. Solid convex corners are included when the two adjacent sides form the same corner. On the inner lip, the runoff texture rolls down within the first 0.2 blocks of the compartment. Its head comes from the incoming crest before the local deformation. A direct strike keeps the exterior foam and throws the textured sheet and drops from the inner lip when there is an open compartment. The server feeds the compartment after the fall time. Closed roofs block lateral inflow.

Ocean and foam use the same local quarter-block lattice at contact. Both cells sharing a displaced edge use its fine vertices. The wave bends below the ceiling of the protected volume before clipping against the finite hull mask. With Iris's culled terrain water, the clipped triangles face the camera so steep reverse slopes still render. The runoff texture scrolls along the falling sheet. Its lower edge follows the rendered flood triangles or the block collision shape at the receiving point. Each row reads the pressure from when that water crossed the lip, using the drop to estimate its travel time. The last water keeps falling after the crest recedes. The sheet narrows as it bends inward so perpendicular streams meet at inside corners.

The local wave cap eases out when the incident wave covers the whole hull. Ocean, foam and wakes resume their original height above the ship. The falling sheet always draws before the ocean, so covering water tints the same sheet as the hull submerges.
