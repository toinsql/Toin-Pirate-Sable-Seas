# M6 anchor manual QA

Status: pending; no checks below have been performed as part of this checklist.

Development-client observation: a separate creative test world displayed the
head upright below a fixed mount after setting its lowering state by command.
The mount was also assembled into a one-block Sable sublevel, but visual behavior
on a moving or rotating ship has not yet been verified.

Prerequisites: run a development client and server with Sable, enable M5 currents,
and use a test world with a navigable ocean and a Sable ship. Use creative items
if recipes or tags are unavailable during setup.

- [ ] Place the anchor mount on a Sable ship and assemble the ship.
- [ ] Move over a seabed within 48 blocks; right-click the mount with an empty hand.
- [ ] Observe the rope and head descend, including scale, upright orientation and
  attachment position while the ship moves and rotates.
- [ ] Confirm the head touches the seabed, remains fixed in world space, and the
  ship stops drifting with M5 currents enabled. Check from distant camera angles.
- [ ] Save and reload the world; confirm the grounded state and head location persist.
- [ ] Right-click again; confirm the head and rope rise and the ship can drift again.
- [ ] Trigger the mount with a redstone rising edge; verify one toggle per edge.
- [ ] Verify the head reverses without grounding when the seabed is beyond 48 blocks.
- [ ] Check more than one grounded anchor on a ship and verify each contributes.
- [ ] Repeat on a fixed block in the world and test multiplayer client synchronization.

Recipes: Steel Rope produces two from pattern ` S ` / `ISI` / ` S `, where
`I` is an iron ingot and `S` is string. Anchor uses `IRI` / `I I` / ` I `,
where `R` is Steel Rope and `I` is an iron ingot.
