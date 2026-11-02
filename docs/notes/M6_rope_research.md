# M6.0 — Rope and anchor integration research

Investigation only; no Java, assets, dependencies, or registrations changed.
The report did not exist locally or on GitHub branch `codex/opt1-performance` before this task.
Source root R = `create-aeronautics-1.3.2-decompiled/simulated/`.
Java root J = R + `dev/simulated_team/simulated/`; paths below are relative to J unless stated.
H = `src/main/java/com/toin/piratesableseas/compat/aeronautics/SableSubLevelHandler.java`.

## Current dependencies

- R/`META-INF/neoforge.mods.toml`: Simulated 1.3.2; requires NeoForge >=21.1.228, Create >=6.0.10, Sable >=2.0.0,<3.0.0; Flywheel >=1.0.6 on clients.
- Project `gradle.properties` selects NeoForge 21.1.244; `run/mods` contains Create 6.0.10, Sable 2.0.5 and Aeronautics bundle 1.3.2.
- Bundle `META-INF/jarjar/metadata.json` confirms nested Simulated 1.3.2; `build.gradle.kts` uses compileOnly fileTree of top-level run/mods JARs.
- Direct imports of nested Simulated classes need explicit compile-classpath resolution; runtime Jar-in-Jar discovery alone is insufficient evidence.
- Sable Seas metadata declares only Minecraft/NeoForge dependencies; direct Create/Simulated integration would need dependency declarations or a guarded compat boundary.

## Coupling interaction and strand creation

- `content/items/rope/RopeItem/RopeItem.java:24`: valid attachment = SmartBlockEntity with `getBehaviour(RopeStrandHolderBehavior.TYPE)` non-null and `!behavior.isAttached()`.
- `getRopeHolder` (:36) performs the same lookup but does not reject an attached holder.
- `useOn` (:48): Shift clears `SimDataComponents.ROPE_FIRST_CONNECTION`; first valid click stores BlockPos in the held stack.
- Second valid click calls `attachRope` only on the server; success clears selection and consumes one coupling for non-creative players.
- Failure clears selection without server-side consumption; invalid clicked targets fall through to the base item implementation.
- `attachRope` (:83) resolves both holders, swaps a winch into the owner position, rejects winch-to-winch, then calls `createRope(target, dropItem)`; success plays wool placement sounds.
- `content/blocks/rope/RopeStrandHolderBehavior.java:205`: rejects self and occupied target; obtains local attachment points, containing sublevels and projected world points via Sable.HELPER.
- Rejects distance >= configured maxRopeRange; destroys an existing source rope, builds approximately one-block segments and a ServerRopeStrand(UUID, points).
- START/END RopeAttachment store nullable sublevel UUID plus block position; first holder owns the strand, both holders store its UUID, both block entities notifyUpdate.
- `addServerStrand` (:294) registers in ServerLevelRopeManager; behavior tick (:80) adds eligible loaded strands to SubLevelPhysicsSystem and updates tracking/pose.
- NBT (:388) stores OwnStrand, HasRopeAttached and owner Strand data; unload/destroy paths remove objects and detach the peer.
- Important adaptation: `destroyRope` (:299) returns `SimItems.ROPE_COUPLING`, so inheriting behavior unchanged would return the wrong item for steel_rope.
- `content/blocks/rope/strand/server/ServerRopeStrand.java:248` resolves holder + sublevel and calls `setAttachment(point, localPoint, ServerSubLevel-or-null)`; native Sable rope physics supplies coupling.

## Connector mount, state and rendering

- `content/blocks/rope/rope_connector/RopeConnectorBlock.java`: directional-axis block, IBE, RopeHolderBlock, assembly listener and sublevel collision-shape provider.
- Inherited state = FACING plus boolean axis_along_first; placement uses clicked face and horizontal axis (:69–75), with secondary-use handling inherited from AbstractDirectionalAxisBlock.
- Visual/collision shapes use directional-axis shapers; physics collider is separate (:42–53); tagged rope-destroying items shear server-side (:82).
- `RopeConnectorBlockEntity.java:28` installs one RopeStrandHolderBehavior; attachment state lives in the behavior, not an ATTACHED blockstate property.
- Physical attachment (:55): `pos.getCenter() - facing * 0.1875`; visual attachment (:62): `pos.getCenter() - facing * 0.25`.
- Client tick invalidates render bounds; an owned client strand uses `rope.getBounds().inflate(3)`; missing strand/bounds uses superclass bounds (:32–46).
- `RopeConnectorRenderer.java:25–34` always allows rendering/offscreen rendering and delegates strand drawing to RopeStrandRenderer.
- Attached (or virtual preview renderAttached) mounts render ROPE_CONNECTOR_KNOT at the visual attachment, rotated by FACING and axis_along_first (:36 onward).

## Assets located (relative to R/assets/simulated/)

- `models/item/rope_coupling.json`: minecraft:item/generated, layer0 = simulated:item/rope_coupling.
- `textures/item/rope_coupling.png`: coupling icon source; proposed adapted output: assets/sableseas/models/item/steel_rope.json + textures/item/steel_rope.png.
- `textures/block/launched_rope.png`: available rope texture candidate; no reference found under J, so do not assume the connector renderer consumes it.
- Anchor references: `blockstates/rope_connector.json`, `models/block/rope_connector/{block_horizontal,block_vertical,item,knot}.json`, `models/item/rope_connector.json`.
- Knot model references simulated:block/rope_particle; RopeStrandRenderer uses SimPartialModels.ROPE/ROPE_KNOT and solid buffers, not a direct launched_rope texture lookup.
- R/`LICENSE.md`: assets are All Rights Reserved; copying/adapting them for distribution needs permission. Use original steel/anchor art otherwise. Code is MIT with notice retention.

## Existing Sable handle bridge

- H:1471 prefers `logicalPose()`, then `pose()`, then a pose field through the superclass chain; position/orientation use accessors then fields and copy JOML values.
- H:1191 resolves RigidBodyHandle.of(subLevel), falling back to of(level, body); validity checks precede simulation; reflection catches Throwable.
- H:1151 `applyImpulseToPhysicsHandle(handle, linearImpulse, angularImpulse, dvx,dvy,dvz,dwx,dwy,dwz)` is private and rejects non-finite velocity deltas.
- Primary call = `addLinearAndAngularVelocity(dLinear,dAngular)`; fallback = `applyLinearAndAngularImpulse(J,L[,true])`.
- H:1003–1042 passes world-space J/L and velocity deltas: J/m; angular delta computed using local inertia then rotated to world.
- H:274–310 currently runs only Overworld server level ticks with dt=1/20; water proximity/immersion filters belong to hydrodynamics, not a general anchor constraint.

## Proposed integration (future implementation)

1. Register sableseas:anchor as the mount block + block item + block entity; preserve directional physical/visual attachment semantics and rope-aware render bounds.
2. Implement sableseas:steel_rope with two-click selection and cancellation; server-revalidate both endpoints, dimension/sublevel identity, occupancy and range; persist ownership, length and peer references.
3. Choose one force owner: native Simulated/Sable strands are the shortest reuse path if their behavior, drop identity and compile/runtime dependencies are adapted; do not also add manual tension.
4. For an independent steel tension implementation, use a small compat bridge around H's private helpers; store local endpoints, use Sable projection (including pivot), and compute world-space attachment velocity v + omega cross r.
5. Apply tension only when taut: bounded spring/damping force, J=F*dt, L=r cross J; feed consistent world J/L plus mass/inertia-derived velocity deltas to the handle bridge; moving peers receive opposite forces.
6. Run that solver once on the server at a defined physics/tick cadence, outside water/Overworld filters; reject missing/invalid/removed handles, suspend unloaded endpoints, and clean up detach/break/reload.
7. Sync endpoints/length/state for interpolated client rope rendering; create original steel assets or obtain permission; retain MIT notices for copied code.
8. Later verification: compile with resolved nested dependencies, then in-game stationary/rotating ships, slack/taut ropes, two moving peers, unload/reload, breaking, item drops and multiplayer rendering.

Verification: source/metadata inspection only; no build required for this documentation change; no in-game checks performed.
