# M8 flooding: manual QA checklist

Status: **not run**. Record the mod build, game mode, hull, location, shader pack and results for each run. Use a backup or disposable world and grant permission level 2 for the debug commands. M7 currently removes its visual occlusion immediately after a breach; treat any resulting ocean intrusion as a known failure, not a successful flooding result.

## Setup

- Use an enclosed Sable ship with a solid floor and walls, floating in the ocean. Wait for its hull map to finish loading.
- `/sableseas flood status` reports the nearest active floodable ship within 32 blocks, its interior cell count, total volume and exposed interior **faces**. Open deck faces and dry openings are included, so this is not a count of submerged leaks.
- Use `/sableseas flood clear` to reset the nearest ship, `/sableseas flood fill 0.5` to set all its interior cells to half full, and `/sableseas flood fill 1` for full cells. Restore `/sableseas flood rate 0.3` and `/sableseas flood weight 1000` after tuning.

## Checklist

- [ ] With the hull sealed and water cleared, observe the interior and volume over time; no flood water appears.
- [ ] Break one hull block about two blocks below sea level. Water appears slowly as a thin floor layer, not as a full block. Record elapsed time and volume.
- [ ] Leave the hole open for approximately 1–2 minutes. Observe whether the ship becomes visibly heavier and sinks lower; record time, volume and change in waterline.
- [ ] Plug the hole. Confirm the volume stops increasing and water already inside remains available.
- [ ] With at least one cell-volume of water near the target, right-click with an empty bucket. One bucket fills and approximately 1.0 volume disappears. With less than 1.0 available, confirm the action-bar message and no water loss.
- [ ] Shift + right-click with a water bucket: water travels approximately 8–12 blocks, splashes, and leaves an empty bucket in survival. Confirm creative retains the bucket. Without Shift, confirm the vanilla bucket still places water.
- [ ] Look through the breach and around the hull: outside ocean waves stay outside the managed interior; only the thin internal flood layer appears inside. Note the known M7 occlusion issue if it fails.
- [ ] Save and quit, then reload. Confirm flood levels and their position persist within 8-bit quantisation tolerance.
- [ ] In multiplayer, join with a second player and approach the ship. Confirm both players see the same flood layer and bucket changes propagate; note timing and any mismatch.

Also check partial blocks, larger damage, angled ships, shader packs, glass, movement and underwater overlay as separate follow-ups. Grids over 65,536 cells cannot currently receive a full client snapshot.
