# M7 hull interior verification

Automated validation: Java 21 `./gradlew compileJava test --no-daemon` passed after the follow-up corrections. No manual in-game checks have been performed for M7.

## Corrections verified by code review and compilation

- The ocean renderer's fallback underwater test now respects dry camera interiors.
- Level unload releases hull maps, query snapshots and background work, including the client worker snapshot.
- Server ticks refresh interior queries in every dimension; ocean hydrodynamics retain their existing Overworld restriction.
- Obsolete background computations are interrupted and check cancellation before scanning each column. A unit test checks cancellation before the block query runs.
- Block snapshots iterate loaded plot chunks and avoid allocating a ChunkPos for every column.

## In-game checks still required

- Test a hull with floor and walls, no roof; compare standing inside, outside and crossing the wall or deck boundary on client and server.
- Below ocean level, check swimming, drowning, fluid pushing, fog, screen overlay and camera behavior. Repeat near the coast and with lava to check water-only filtering.
- Move and rotate the ship; inspect ocean water, foam, whitecaps, wakes and bow splashes inside and around the hull. Repeat with an Iris shader pack and with vanilla/Sodium rendering where available.
- Edit the floor/walls and resize the bounds. Changes within unchanged bounds may take 40 ticks to refresh; large maps may take longer while a background computation completes.
- Try a large vessel, removed vessels, dimension changes, leaving/rejoining the world, and dedicated multiplayer. Measure frame time and tick time rather than assuming a performance improvement.

## Known design limitations

- Chunk meshes are cached. Their interior water-face culling changes only when those chunks are rebuilt normally; no automatic remeshing is implemented for moving hulls or map edits.
- Ocean CPU culling removes a quad only when all four vertices are interior. Partially intersecting quads remain visible. M7.8 is deferred until visible jagged edges are confirmed.
- `isDryInteriorAabb` uses the top-center point as an eye approximation because an AABB carries no entity eye height. Entity and camera hooks use actual eye/camera positions.
- Interior classification is a ray-based heuristic, not a watertight flood simulation. The remaining M6/M16/M17/M18 and OPT1 runtime checks in PROGRESS.md still require gameplay or profiling evidence.
