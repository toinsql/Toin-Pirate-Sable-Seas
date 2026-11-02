# M6 anchor manual QA

Status: partial. The full moving-ship and multiplayer checks below remain pending.

Development-client observations in the separate creative test world:
- The mount and head were placed separately and connected with Steel Rope.
  The head fell as a Sable body and remained connected by a Simulated strand.
- Saving and reopening the world preserved the visible connection.
- A click released the rope; a later click approached an available handle.
- A controlled teleport around the mount reduced RopeLength from 7.153 to 6.898.
  This verifies angular tracking, not ordinary walking or multiplayer control.
- On a stationary test platform, the user walked around the handle; RopeLength
  fell from 48.0 to 1.0. The user reported that the rotor animation was jerky.
  The head remained on the platform and the loose rope piled up there during
  lowering, so that setup did not demonstrate the head dropping overboard.
- After the client interpolation update, the user reported that the support's
  rotation while raising the anchor was smooth.
- The user confirmed that the updated head and rope have the intended visual
  size in game.
- The earlier ground check estimated the head position from paid-out length.
  It now checks the detached head's transformed collision bounds and velocity;
  the revised contact detection has not been verified in-game.
- The strand used to render brown. The anchor renderer now selects grey models
  using the edited capstan's iron texture; in-game appearance is unverified.
- The mount attachment now uses its bottom center; newly paid-out strand points
  are seeded 0.125 blocks below that point in world space. Sable reattaches the
  first point to the mount after insertion, so the seed alone does not guarantee
  a vertical trajectory. In-game behavior has not yet been checked.
- Sable 2.0.5 `RopePhysicsObject.addPoint` inserts at START and then calls
  `setAttachment(START, ...)` again; it does not constrain the next segment
  to point down. Simulated `createRope` initially lays every segment along the
  line between the two existing endpoints. A head placed to the side therefore
  cannot be made vertical merely by changing the insertion seed.
- A new connection attempts to move the head below the mount, after checking
  world blocks and transformed collision shapes of intersecting sublevels. If
  the area is occupied or the rope is already active, alignment is skipped and
  the player is told to clear the area and reconnect. The user confirmed that
  the head and rope appeared and descended below the mount with clear space.
  That observation predates the new free-fall payout; its behavior and the
  obstructed-area case have not yet been confirmed in-game.
- The placement uses conservative transformed bounds for the exported head,
  preserves the body's orientation and velocity, and resets the inactive rope
  to two vertical points. Collision accuracy on rotating ships and the physics
  transition have not been verified in-game.
- The visible head model extends beyond its single block, while the head's
  collision shape is smaller. Sable 2.0.5's Rapier voxel collider bakery clamps
  ordinary collision boxes to the block's [0,1] coordinates, so simply using
  the full model shape will not give the physical body an accurate collider.
  The user confirmed that the head visually touches the ground in their test;
  contact when the head is tilted or rotates remains unverified.
- `BlockSubLevelDynamicCollider` exists in Sable 2.0.5 but no implementation
  or call site was found in the installed Sable and Rapier classes. The physics
  API can create independent box bodies and fixed constraints, but those would
  need explicit lifecycle, synchronization and persistence handling before
  they could safely represent the oversized head.
- Collision with a handle approach was observed before selecting the nearest
  free handle; the same approach succeeded after that correction and restart.
- Assembling the connected mount into its own Sable body made it fall and rotate;
  the strand visibly remained attached to the mount and the separate head.
  The support accepted interaction after the move, but approach failed against
  the uneven ground. This does not test operation on a ship's open deck.
- On a separate 7x7 deck assembled as a Sable sublevel with physics paused,
  interaction approached a handle without the ground obstruction. A controlled
  teleport around it shortened RopeLength from 16.159 to 15.905. Physics was
  resumed afterwards. Normal walking and a moving deck remain unverified.
- Visual behavior on a moving or rotating ship has not yet been verified.
- In the latest LAN session, the logs confirmed separate placement of the mount
  and head, but no evidence confirmed the Steel Rope connection or release. The
  session ended before the deployed rope or loose head could be checked.

Prerequisites: run a development client and server with Sable, enable M5 currents,
and use a test world with a navigable ocean and a Sable ship. Use creative items
if recipes or tags are unavailable during setup.

- [ ] Place the anchor mount on a Sable ship and assemble the ship.
- [ ] Place the anchor head separately and connect both blocks with Steel Rope:
  click one endpoint, then the other; confirm the connection action-bar message.
- [ ] Move over a seabed within 48 blocks; right-click the mount with an empty hand
  to release the connected head.
- [ ] Observe the rope and head descend, including scale, upright orientation and
  attachment position while the ship moves and rotates.
- [ ] Confirm the head touches the seabed, remains fixed in world space, and the
  ship stops drifting with M5 currents enabled. Check from distant camera angles.
- [ ] Save and reload the world; confirm the grounded state and head location persist.
- [ ] Right-click to enter raising; let the player approach a handle, hold W to
  push it, and use Shift to leave. Confirm rotation and rope shortening are smooth.
- [ ] Repeat with one, two, and four operators; confirm their input accumulates and
  a fifth operator is refused. Check release by Shift and by disconnecting a player.
- [ ] Put the mount and head beside opaque blocks; confirm every neighboring block
  face remains visible. Repeat after placing/removing the anchor blocks.
- [ ] Trigger the mount with a redstone rising edge; verify one toggle per edge.
- [ ] Verify the head reverses without grounding when the seabed is beyond 48 blocks.
- [ ] Check more than one grounded anchor on a ship and verify each contributes.
- [ ] Repeat on a fixed block in the world and test multiplayer client synchronization.

Recipes: Steel Rope produces two from pattern ` S ` / `ISI` / ` S `, where
`I` is an iron ingot and `S` is string. Anchor uses `IRI` / `I I` / ` I `,
where `R` is Steel Rope and `I` is an iron ingot.

