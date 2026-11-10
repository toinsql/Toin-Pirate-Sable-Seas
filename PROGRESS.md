# Sable Seas - Progress

## Current state
NeoForge 1.21.1 ocean mod implements Gerstner waves, multi-ring ocean rendering, enclosure/shore effects, foam, water transparency, boat hydrodynamics, currents and surge. M18's separate coastal wave surface is disabled; shoreline geometry remains in use for shore foam and return currents. Foam uses moving patches and synchronized opacity/brightness controls. OPT1 added a Sodium receiver guard and reused immutable enclosure directions; wave/render quality, caches and simulation rates were unchanged. OPT1 evidence supports lower allocation in a limited coast run, but does not establish an FPS gain.

## Done
- M7.1-M7.7: pure interior maps, cached server/client queries, dry entity/camera handling, conservative ocean quad culling and snapshot-only vanilla/Sodium meshing guards. Follow-up fixes prevent the ocean renderer's fallback from marking a dry camera underwater, release hull caches on level unload, refresh interior queries in all server dimensions, interrupt obsolete background computations, and scan only loaded plot chunks without per-column ChunkPos allocation. Java 21 `compileJava test` passed; in-game validation is pending (see `docs/notes/M7_manual_qa.md`).
- M0-M5: shoreline rendering, LOD/presets, foam, boat behavior and currents; details in source and QA notes.
- M9-M14, M16: water coloring, wave profiles, storm foam, enclosure sync, transparency, whitecaps and surge; details in source and QA notes.
- M17.1: coastal refraction for swimmers and boats; manual QA pending.
- M18.1-M18.4 and runtime/foam follow-ups: shoreline classification, bounded geometry preparation, coastal foam and low-shore return current; see `docs/notes/M18_runtime_fix.md` and `docs/notes/M18_manual_qa.md`.
- M6 anchor follow-ups: small/medium/large heads, cable guide routing, size-based ship limits, impact audio/camera timing, and Steel Rope cutting/drop behavior. `compileJava` passes; anchor collision, fall, drag and audio timing still need in-game confirmation after the latest changes.
- OPT1 (partial): profiled and reduced incompatible Sodium MethodHandle dispatch and cluster-search allocations; Java tests passed. Main files: `OceanEnvironment.java`, `EnclosureMath.java`, `OceanEnvironmentBiomeTest.java`, `EnclosureTraversalTest.java`, `tools/performance/`, `docs/notes/OPT1_performance.md`.

## Known problems
- OPT1 game matrix remains incomplete: no reliable frame-time/FPS or GPU timings; open-ocean, route, dense foam/wake, swimming/boat, Sable ship, shader-on and dedicated multiplayer comparisons were not run. Single stationary coast JFR pair only; tick median/p95 did not improve consistently. See `docs/notes/OPT1_performance.md` for setup and manual matrix.
- M16 surge tuning/gameplay QA and M17 refraction manual QA remain pending. M18 long-duration patch motion, irregular-shore LOD, dedicated multiplayer and performance profiling remain unverified; coarse meshes may undersample foam at irregular coasts. See M18 notes above.
- M6 anchor size and cable-guide gameplay checks remain pending: confirm free clearance with/without guides, that heads fall to actual ground, and that impact shake and the gray Steel Rope cut/drop behavior work in game.
- OPT1 Java 21 `compileJava test` succeeded; 184 tests across 30 suites passed. Final invocation was up-to-date; these test counts came from the preceding fresh run. Shader-on, multiplayer and representative vessel visual/performance checks were not run.
- M7 cached chunk meshes do not automatically rebuild when a hull moves or its map changes. Conservative CPU culling can leave partially intersecting quads visible; M7.8 remains deferred until visible jagged edges are confirmed. AABB-only queries approximate the eyes at the top of the box; entity and camera checks use their actual positions. These limitations and gameplay checks are tracked in `docs/notes/M7_manual_qa.md`.

## Next step
Validate M7 in game using `docs/notes/M7_manual_qa.md`, then decide whether the optional shader refinement is needed.

OPT1: complete the remaining matched runtime and compatibility measurements in `docs/notes/OPT1_performance.md`.
