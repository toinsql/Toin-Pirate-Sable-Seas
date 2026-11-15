# M7 distant ocean haze

The old submerged box produced a dark, square silhouette at altitude. Finite radial backdrops and a dark underwater-colour continuation were also rejected during visual QA. Those implementations are removed.

The vanilla path now has two coordinated components:

- A screen-space ray/mean-sea-plane background, drawn after the sky and before terrain. Only downward rays entering the distant ocean plane participate. Opaque terrain subsequently covers it; it does not write depth, load chunks or place water over known land. It has no finite geometric edge or far-plane clipping at altitude. Rays above the sea plane retain the original sky.
- A dedicated variant of Minecraft 1.21.1's translucent block shader. Near water retains the animated atlas, lightmap, biome tint and Fresnel transparency. Distance gradually increases absorption/opacity and converges to the captured atmospheric fog colour. Full haze is reached before missing terrain can expose the sky.

Coastal terrain and ocean water share the same atmospheric colour and distance bounds. The horizontal radius follows the chosen chunk render distance, capped at the existing 512-block ocean limit. Haze starts at 40% and completes at 75% of that radius. For aerial cameras, these bounds are projected into spherical distances using camera height above sea level, so climbing does not immediately fog all water/land. Nearby dry hulls retain their existing camera/fog guards. This coastal atmospheric fade deliberately also softens distant land, rather than leaving islands sharply cut against the ocean haze.

The existing far LOD extends only one chunk beyond the chosen distance, within its original 65x65 maximum. Unknown cells in BOTH Ring 1 and Ring 2 receive a flat optical continuation with no foam or wave evaluation. The direct client chunk cache detects absent chunks without requesting them; loaded coast/land keeps its existing source-water mask. The background handles the remaining distant sky gaps behind terrain. This is an optical effect, not reconstruction of unloaded terrain or infinite physical water.

The near-water probe is shared and cached per client level/tick/block position/sea level. Existing primitive vertex arrays are reused and there are no new allocations inside vertex loops. The background uses one screen quad. No FPS measurement was requested or performed; the aerial path adds rendering where the old altitude cutoff skipped it. No promise of zero cost is made.

Iris shader packs retain native water/fog; the bad box draw is removed from that path too. No shader-pack source, foam formula, Gerstner height formula, physics, chunk generation or remeshing was changed.

Verification:

- Java 21 `./gradlew compileJava test --no-daemon`: 275 tests passed. Bounds, render-distance scaling, native-path bounds and aerial sea-plane distances are covered.
- `./gradlew -I tools/verify-ocean-distance-fog.gradle oceanDistanceFogCheck --no-daemon`: actual GLSL driver check, eight sky/foreground/draw-distance/grazing/altitude cases plus five exact colour/opacity matches between the water fragment and background after full haze. This is a hidden OpenGL check, not an in-game visual test.
- Automated client run on the existing copied `M7FoamLiveQA` world at player Y=72, 128, 220 and 400, facing open ocean and the existing island. Captures: `run/screenshots/M7FogFinal0.png` through `M7FogFinal3.png`. The accepted version replaces the dark/square edge with gradual haze; the island shares that transition. Engine screenshots were inspected, not just generated. The client saved and stopped normally. Flight/teleport/rotation/capture hooks used for QA were removed from production code afterwards.

The original world was not opened or edited. The current Iris selection remained disabled with the same selected pack. Ordinary above-water cloud geometry remains visible from aerial views. Existing Veil `marine_view` dynamic-recompile and stale Sable sublevel-packet warnings occurred in the copied world; the new ocean shaders compiled and rendered. The full biome/weather matrix, moving chunk boundaries, Fabulous and shader packs were not visually revalidated by this change.
