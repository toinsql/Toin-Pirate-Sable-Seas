# M8 flooding: manual QA checklist

Status: user tested commands, gradual inflow, repair retention and bucket collection. User reported flickering/displaced surfaces and lost occlusion; the corrective build needs a retest. Record the mod build, hull and shader pack for each run. Use a backup or disposable world and grant permission level 2 for the debug commands.

## Setup

- Use an enclosed Sable ship with a solid floor and walls, floating in the ocean. Wait for its hull map to finish loading.
- `/sableseas flood status` reports the nearest active floodable ship within 32 blocks, its interior cell count, total volume and exposed interior **faces**. Open deck faces and dry openings are included, so this is not a count of submerged leaks.
- Use `/sableseas flood clear` to reset the nearest ship, `/sableseas flood fill 0.5` to set all its interior cells to half full, and `/sableseas flood fill 1` for full cells. Restore `/sableseas flood rate 0.3` and `/sableseas flood weight 1000` after tuning.

## Checklist

- [ ] With the hull sealed and water cleared, observe the interior and volume over time; no flood water appears.
- [ ] Break one hull block about two blocks below sea level. Water appears slowly as a thin floor layer, not as a full block. Record elapsed time and volume.
- [ ] Leave the hole open for approximately 1–2 minutes. Observe whether the ship becomes visibly heavier and sinks lower; record time, volume and change in waterline.
- [ ] In deep water, compare `flood clear`, `flood fill 0.5`, and `flood fill 1` on two ships with different flood capacities. Wait for the draft to settle between commands. Compare a small compartment that can still float with a larger one that loses enough reserve to sink. Then clear the water and check whether the hull can rise again.
- [ ] Plug the hole. Confirm the volume stops increasing and water already inside remains available.
- [ ] With any positive water volume near the target, right-click with an empty bucket. One bucket fills and up to 1.0 volume disappears; smaller puddles are emptied completely. A completely dry target reports no water.
- [ ] Shift + right-click with a water bucket: a directed droplet stream appears without a flying bucket, splashes at impact, and leaves an empty bucket in survival. Judge spread, trajectory and appearance. Confirm creative retains the bucket. Without Shift, confirm vanilla still places water.
- [ ] Look through the breach and around the hull: outside ocean waves remain visible in the aperture, not throughout the interior. Inward splash appears while water enters. The internal layer stays attached to the hull and respects partial block shapes.
- [ ] Save and quit, then reload. Confirm flood levels and their position persist within 8-bit quantisation tolerance.
- [ ] In multiplayer, join with a second player and approach the ship. Confirm both players see the same flood layer and bucket changes propagate; note timing and any mismatch.

Also check partial blocks, larger damage, angled ships, shader packs, glass, movement and underwater overlay as separate follow-ups. Grids over 65,536 cells cannot currently receive a full client snapshot.
