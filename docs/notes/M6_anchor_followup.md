# Anchor follow-up requested by the user

Complete these changes before the user tests multiplayer:

- Attach each operator behind the nearest available handle without a full turn;
  W pushes the capstan slowly, Shift releases, up to four users cooperate, and
  rotation matches the rope being reeled in.
- Stabilize the physical rope during retrieval.
- Give the anchor head the same Sable mass category as a netherite block.
- Release the head to fall freely, stopping on the ground or at maximum rope.
- Grey rope, coupling selection marker and particles.

Implemented in code: W input and Shift release, slow proportional rotation,
netherite-equivalent Sable mass, free-fall payout and contact detection. The
slower reel is intended to reduce rope instability. These changes need runtime
verification; in particular, the rope solver and moving-sublevel interaction
have not been checked in-game after these changes.

Simulated's body-to-body joint normally applies linear damping even with a
slack strand. For anchor-owned strands, that damping is disabled while the head
is being released and restored to Simulated's default afterward. The strand
and its physics remain owned by Simulated; runtime behavior remains unverified.

The anchor rope now requests steel-grey partial models during Simulated's
existing strand renderer, and Steel Rope selection shows endpoint markers and
particles. These visual changes have not yet been verified in-game.

The user will perform multiplayer testing afterward. Preserve their edited
Blockbench models, and do not claim a gameplay check without performing it.
