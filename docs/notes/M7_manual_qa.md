# M7 hull interior verification

The first player test confirmed dry movement and camera behavior. It reproduced water and Wakes rendering inside the hull, water ambience, an opening that stayed dry, and a delay after breaking blocks. Repeat those cases after the follow-up changes.

## Corrections verified by code review and compilation

- The ocean renderer's fallback underwater test now respects dry camera interiors.
- Level unload releases hull maps, query snapshots and background work, including the client worker snapshot.
- Server ticks refresh interior queries in every dimension; ocean hydrodynamics retain their existing Overworld restriction.
- Obsolete background computations are interrupted and check cancellation before scanning each column. A unit test checks cancellation before the block query runs.
- Block snapshots iterate loaded plot chunks and avoid allocating a ChunkPos for every column.

## Visual regression check

- Opened copies of `New World` on the same saved camera, with the `stormy` preset and Wakes installed. Captured five wave phases on `c9dfa90`, five with the new CPU clipping, and five with Iris and Super Duper Vanilla enabled.
- The blue triangles along the inside wall disappeared at the compared camera angle when the crest stayed below the rim. Crests above the hull still render across the opening. Audio and the submerged compartment were not checked in this run.
- `compileJava test --no-daemon` passed with 233 tests. The clipping tests cover straight and rotated cuts, overlapping boxes, coplanar boundaries and sloped wave triangles.
- The follow-up covers the deck block under a solid fixture and uses the same triangle diagonal on both water faces. The suite passed with 234 tests, including a sloped wave crossing the fixture-to-deck boundary.
- Splash emission checks the current pose of the entity's tracked hull when needed. The client filters both local and server-sent sounds. Retest water entry and exit from inside a moving hull and then repeat in exterior water.
- Fixed a follow-up regression that emitted five vertices for the top water face and three for the bottom face. A recording consumer now verifies both winding orders and the four-vertex counts. The full suite passed with 235 tests. Four captures on the copied ship showed continuous exterior water. With subtitles enabled, a server `playsound` splash produced a subtitle above the hull and no subtitle when its source was below the rim inside the dry volume.
- Foam and Wakes clipping now subtract both the underlying water surface and the overlay's actual lifted surface, covering the shifted boundary on a tilted hull. The suite passed with 237 tests. A regression test checks the raised overlay's visible area.
- Gameplay queries now use a cached BitSet covering the same cells as the rendered hull mask, including the solid borders and fixture supports. The client fluid override respects that mask before generating wave water, and dry travel clears stale swimming state.
- Loaded `M7LowPolishQA`, copied from the user's saved `M7VisualAfter` position, and observed the player without moving it. The hand was normally lit in both the reference and corrected captures. Third-person visibility was obstructed by the walls, so the reported intermittent prone pose was not conclusively reproduced. Corrected capture: `run/screenshots/2026-11-13_22.01.35.png`. Fine overlay remnants still need the user's visual retest during ship motion; the automated regression verifies the shifted clipping boundary.
- A subsequent run from a fresh copy of the saved position reproduced client `SWIMMING` pose with `isSwimming=false`, empty eye fluid and clearance for standing. `PlayerHullPoseMixin` now rechecks clearance after vanilla chooses that pose in a dry hull. In the corrected run, 76 sampled client/server states contained standing and crouching poses without the swimming pose, and the observed hand was normally lit. Temporary state logging was removed after diagnosis. Forced poses and collision-constrained crawling retain their checks.
- The user's later reproduction in the exact one-block mechanism recess still crawls and darkens the hand. The final live probe recorded `SWIMMING`, `isSwimming=false`, dry hull queries and empty eye fluid. The world-space standing/crouching checks failed while a standing box transformed into plot coordinates had clearance. Sable reported `hasCustomEntityOrientation=false`. The earlier stationary check did not cover this exact failing recess. The experimental hull-aligned clearance override and temporary logging were withdrawn after the user requested an end to attempts. This collision/pose compatibility case remains unresolved.

## In-game checks still required

- Test a hull with floor and walls, no roof; compare standing inside, outside and crossing the wall or deck boundary on client and server.
- Below ocean level, check swimming, drowning, fluid pushing, fog, screen overlay and camera behavior. Repeat near the coast and with lava to check water-only filtering.
- Move and rotate the ship; inspect ocean water, foam, whitecaps, wakes and bow splashes inside and around the hull. Repeat with an Iris shader pack and with vanilla/Sodium rendering where available.
- Break and replace one side block at the waterline, then open the floor in one of two compartments. Confirm exterior access opens the affected layers and that a closed adjacent compartment stays dry. Edit an internal block and check for a brief water flash. Plot edits now request a refresh on the next tick; large maps may take longer to compute.
- Try a large vessel, removed vessels, dimension changes, leaving/rejoining the world, and dedicated multiplayer. Measure frame time and tick time rather than assuming a performance improvement.

## Known design limitations

- The exterior wave-hole regression came from OceanRenderer using Level.getFluidState to classify its grid. LevelWaveMixin intentionally returns empty fluid inside the dry hull, which made grid vertices flatten and lose foam before exact hull clipping, and could discard complete quads. All three rings and the nearby-water fast path now read stored fluid from loaded chunks. The regression test supplies an empty gameplay fluid view over a real ocean source and checks that mesh coverage remains enabled. Empty terrain, lava and unloaded chunks remain excluded. Visual confirmation of the reported exterior hole remains pending.

- Hull-edge foam follow-up isolates lifted overlay masks from the base water mesh and from successive foam/storm/whitecap layers. A unit regression checks independent clipped areas across layers. Foam lightmap sampling now interpolates at texel centres, preserving fractional light coordinates introduced by clipping. The actual vertex shader failed the hidden OpenGL midpoint test before the change (0 instead of 0.0333333) and passed afterward, with original light levels preserved. Runtime appearance during ship motion remains unverified.

- Marine-view follow-up restores linear wave-field filtering after each upload, since NativeImage upload changes filtering. Ocean geometry now renders after opaque block entities and before translucent glass. Its completed surface depth refreshes the marine ray endpoint before glass writes its nearer depth. Marine view skips cameras above the sampled wave height and rays that first leave the hull into air, preserving the above-water surface through a window. The standalone OpenGL check additionally verifies the above-water bypass; runtime glass/Fabulous/Iris combinations still need visual validation.

- Marine view uses opaque scene depth to apply RGB absorption and biome-coloured scattering only to submerged ray segments outside the camera hull. Opaque depth is captured before translucent glass and waves. A cached 33x33 wave field interpolates adjacent tick heights, and a 32-step ray integration covers up to 96 metres, with sampled ocean columns within 64 metres horizontally. It is an optical approximation. Runtime visual tuning, Fabulous and Iris shader-pack combinations remain unverified.
- Marine view validation ran without launching Minecraft. The standalone hidden OpenGL check compiled and linked the actual shader and verified marine absorption, unchanged air, unchanged dry hull walls and unchanged non-water columns. Java tests verify the 16-bit coordinate packing. The full Java suite passed.

- Chunk meshes are cached. Their interior water-face culling changes only when those chunks are rebuilt normally; no automatic remeshing is implemented for moving hulls or map edits.
- Ocean CPU clipping subtracts boxes merged from dry cells and adjacent solid blocks from the two closest rings and Overworld Wakes quads, using the interpolated render pose. The scratch space is reused, and exceptionally complex intersections fall back to drawing the original quad. M7.8 remains out of scope.
- `isDryInteriorAabb` uses the top-center point as an eye approximation because an AABB carries no entity eye height. Entity and camera hooks use actual eye/camera positions.
- Interior classification combines ray tests with exterior access across each layer and upward from lower openings. It does not model time-dependent flooding or water entering over the rim.
