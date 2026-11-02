# Anchor follow-up requested by the user

Complete these changes before the user tests multiplayer:

- Attach each operator behind the nearest available handle without a full turn;
  W pushes the capstan slowly, Shift releases, up to four users cooperate, and
  rotation matches the rope being reeled in.
- Stabilize the physical rope during retrieval.
- Give the anchor head the same Sable mass category as a netherite block.
- Release the head to fall freely, stopping on the ground or at maximum rope.
- Later visual work: grey rope, coupling attachment detail and particles.

Implemented in code: W input and Shift release, slow proportional rotation,
netherite-equivalent Sable mass, free-fall payout and contact detection. The
slower reel is intended to reduce rope instability. These changes need runtime
verification; in particular, the rope solver and moving-sublevel interaction
have not been checked in-game after these changes.

The user will perform multiplayer testing afterward. Preserve their edited
Blockbench models, and do not claim a gameplay check without performing it.
