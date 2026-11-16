# Connected ingress and flood surfaces

M8 now draws an additional short water mesh at wet exterior openings. The exterior end samples the existing Gerstner visual surface; a short lip passes through the opening and an eight-segment quadratic ribbon bends progressively downward to the receiving floor or flood pool. Pool endpoints use the same shared-corner heights as the interior surface. The flow sprite is animated and UVs move in the ingress direction; both sides are emitted, using biome water tint and world light. Solid neighbours, dry ocean columns, openings above water and disabled flooding do not emit ingress ribbons. This adds geometry without removing structural ocean occlusion or changing the M7/M8 window shaders.

Interior surfaces now use shared wet-corner elevations and a lower visibility threshold, retaining the existing fixture-shape clipping. Client-only interpolation bridges the four-tick network updates; authoritative gameplay water levels and persistence remain unchanged. Solver transfers reserve the water present at the start of a step, preventing freshly received water from travelling down and sideways in the same step. Horizontal transfers still conserve volume and visit only face neighbours.

## Verification

`./gradlew compileJava test -I tools/verify-sdv-marine.gradle sdvMarineCheck --no-daemon` passed after the main change, including shared-edge continuity, progressive curve slopes/endpoints, interpolation without modifying gameplay state, one-face-per-step propagation, existing mass-conservation cases and actual SDV programs. The subsequent lighting/normal adjustment was checked with `compileJava`. These are automated checks; no in-game visual approval is claimed.

## Visual check still required

Use a small side breach below the current wave, first with an empty floor and then with a partially filled compartment. Watch the exterior lip, the hole and the receiving surface across several crests, while the ship moves. Plug the breach and verify the ribbon stops. Check different water levels, night lighting, partial fixtures, normal/SDV rendering and multiplayer. Confirm that water still remains excluded from intact walls.

Limits remain: settling and ribbons follow local ship gravity; large rolls are approximate. Ribbons infer active ingress from current opening geometry and sea height, rather than receiving exact server per-face flux. The exterior lip samples the wave function, not the already-rasterized ocean triangles, so precise seam behaviour at strong crests still needs visual verification. Rendering is capped at 32 ingress ribbons plus the existing 4096 interior quads per ship. No FPS result is claimed. The new shared surface smooths neighbouring wet cells; it does not join physically separate rooms through solid walls or fabricate water in distant dry cells.
