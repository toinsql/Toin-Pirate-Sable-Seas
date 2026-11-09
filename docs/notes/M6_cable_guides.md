# Cable guides

- `sableseas:cable_guide`: Guia de Cabo Reta / Straight Cable Guide.
- `sableseas:cable_guide_elbow`: Guia de Cabo em Cotovelo / Elbow Cable Guide.
- Both occupy a full block and share two 16x16 textures: solid sides and port faces. Their models and collision shapes have actual four-pixel-wide bores.
- Place the first guide directly under the capstan. Continue with adjacent, matching openings; an elbow connects a vertical face to a horizontal one. A straight guide follows the clicked face's axis. For elbows, one opening faces the supporting block; side clicks in the upper/lower half choose an upward/downward outlet.
- Every guide consumes one block of the existing cable. The physical free strand starts at the last outlet; raising stops one free segment from that outlet, preserving clearance for the anchor head. Total cable remains limited to 48 blocks.
- Guides do not pay out extra rope when placed. To lengthen an existing guide route, lower the anchor enough first. If a newly added guide cannot fit in the currently paid-out length, remove it, lower the anchor, and place it again.
- Invalid openings, loops and routes exceeding the cable budget suspend operation. Unloaded route chunks suspend changes instead of loading chunks or granting extra reach. Guide cells/outlet are persisted with the capstan.
- The internal guided path is fixed to the capstan's sublevel; the external strand retains Simulated/Sable physics from the last outlet to the head. The main and final anchor sounds remain located at the capstan.

## Assets and skills

All 13 skills from `Jahrome907/minecraft-agent-skills` were installed under the user's Codex skills directory. `minecraft-imagegen`, the host imagegen skill, `minecraft-modding` and `minecraft-resource-pack` were used. Generated texture concepts were reduced to exact 16x16 assets and visually inspected at nearest-neighbour enlargement.

`node tools/generate-cable-guide-assets.cjs` regenerates models, blockstates, items, loot, recipes and names. `node tools/verify-cable-guides.cjs` checks texture size, shared texture references, full-block bounds, clear bores and all 11 model orientations.

The resource-pack skill validator passes in strict mode for an isolated pack containing the new guide assets. Applying that validator to the entire mod resource directory reports existing standalone-pack assumptions: no `pack.mcmeta` and an implicit vanilla `item/generated` parent interpreted as a local model.

## Verification

Run `./gradlew compileJava test --tests 'com.toin.piratesableseas.anchor.*' --no-daemon` with Java 21. Route tests cover straight chains, horizontal/vertical elbows, matching/reversed ports, placement against each face, loops and the unchanged 48-block budget.

No manual in-game checks were performed. User checks: place a straight chain, add an elbow and horizontal segment, connect the head, drop/reel on a stationary and moving Sable ship, and confirm that the head stops below the final outlet. Test adding/removing a guide with sufficient paid-out rope and reloading the world.
