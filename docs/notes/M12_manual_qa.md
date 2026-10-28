# Milestone M12 Manual QA Checklist: Water Enclosure Dampening (Lakes, Bays, Straits)

This document provides a comprehensive manual QA verification protocol for the macro water body enclosure classification and wave height dampening system introduced in **M12** (`EnclosureMath`, `WaterEnclosureDetector`, `LakeEnclosureSyncPayload`, `OceanEnvironment`, and `/sableseas lake` commands).

---

## QA Checklist

- [ ] **1. Open Ocean**
  - **Procedure:** Teleport or sail to the middle of a vast deep ocean biome far away from any continents (> 500 blocks from any land). Run `/sableseas lake status`.
  - **Expected Result:** Status reports `0 / 4` directions with land `[None (Open Ocean)]`, `0.0%` reduction, and `1.00x` wave amplitude multiplier. Waves roll with 100% full height and energy across the horizon.

- [ ] **2. Open Coastline**
  - **Procedure:** Stand in ocean water roughly 50 to 100 blocks away from an open mainland coast (e.g. mainland beach to the East, open sea to the North, South, and West). Run `/sableseas lake status`.
  - **Expected Result:** Status reports `1 / 4` directions with land `[East]`, `10.0%` reduction, and `0.90x` amplitude multiplier. The water exhibits slight natural coastal dampening while maintaining active rolling swells.

- [ ] **3. Corner Bay / Coastal Inlet**
  - **Procedure:** Stand in a water inlet flanked on two adjacent cardinal sides by land (for example, mainland to the North and East, open water to the South and West). Run `/sableseas lake status`.
  - **Expected Result:** Status reports `2 / 4` directions with land `[North, East]` (adjacent bay corner), `20.0%` reduction, and `0.80x` amplitude multiplier. Wave heights are visibly softened in the protected corner compared to open sea.

- [ ] **4. Strait / Channel (Opposite Landmasses)**
  - **Procedure:** Stand in a water channel between two opposing landmasses (e.g. land to the North and South). Run `/sableseas lake status`.
  - **Expected Result:**
    - If the opposing lands are > 150 blocks away: status reports `70.0%` reduction (`0.30x` amplitude multiplier).
    - If the opposing lands are 150 blocks or less (`<= 150m`): status reports `95.0%` reduction (`0.05x` amplitude multiplier, virtually flat water).

- [ ] **5. Shallow Water Depth Classification (<= 10 Blocks)**
  - **Procedure:** Stand in shallow coastal water, a sandbank, or a reef where the water column depth is 10 blocks or less down to seabed ground blocks (`depth <= 10`). Seabed detection whitelists ground blocks (Dirt, Sand, Gravel, Clay, Magma block, Obsidian) and ignores marine vegetation, kelp, seagrass, corals, and sea pickles. Run `/sableseas lake status`.
  - **Expected Result:** Status reports `Water Depth: X blocks (Shallow <= 10m -> 95% dampening)`, with reduction automatically set to `95.0%` (`0.05x` amplitude multiplier), calming the water over shoals, sandbanks, and shallow shores regardless of surrounding land distances.

- [ ] **6. Enclosed Bay / Fjord**
  - **Procedure:** Stand in a deep bay or natural harbour surrounded on three sides by mountains or cliffs (e.g. North, South, and West, open only to the East). Run `/sableseas lake status`.
  - **Expected Result:** Status reports `3 / 4` directions with land `[North, South, West]` (enclosed bay), `75.0%` reduction, and `0.25x` amplitude multiplier. Water surface exhibits gentle, heavily attenuated swells with calm harbour kinematics.

- [ ] **7. Enclosed Lake**
  - **Procedure:** Stand in any inland lake or flooded crater completely surrounded on all 4 cardinal directions by terrain within 500 blocks. Run `/sableseas lake status`.
  - **Expected Result:** Status reports `4 / 4` directions with land `[North, South, East, West]` (enclosed lake), `95.0%` reduction (or configured max reduction), and `0.05x` amplitude multiplier. The water is virtually flat, matching vanilla calm water without breaking physics or shaders.

- [ ] **8. Small Island / Buoy Rejection Filter**
  - **Procedure:** In open ocean, place a single block pillar, a 1x1 buoy, or a small 2x2 rock platform (4 blocks) at sea level. Stand nearby and run `/sableseas lake status`.
  - **Expected Result:** The small obstacle is ignored by the connected cluster BFS (< 9 blocks). The direction is NOT marked as land, and the area correctly retains 0% reduction (full waves), preventing buoys or navigation markers from artificially calming the ocean.

- [ ] **9. Low Render Distance Parity (8 Chunks)**
  - **Procedure:** Set Minecraft client render distance to 8 chunks. Fly between an inland lake and the open ocean. Check boat flotation and water visuals.
  - **Expected Result:** Inland lakes remain calm and flat, while open ocean waves remain full and active. Physics and rendering maintain complete parity with zero tears, holes, or altitude desync, even though outer land boundaries extend beyond client render distance.

- [ ] **10. Smooth Bilinear Spatial Transitions**
  - **Procedure:** Sail in a boat from the open ocean into an open bay, then through a channel and into an enclosed inland lake.
  - **Expected Result:** Wave amplitude scales smoothly and continuously via bilinear interpolation across chunk centers. There are zero abrupt height jumps, visual popping, or mesh seams across chunk borders.

---

## Command Reference

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/sableseas lake status` | Level 2 | Evaluates water enclosure at player's current position and prints directions hit, reduction %, and amplitude multiplier. |
| `/sableseas lake maxreduction <0.90 - 1.00>` | Level 2 | Sets the maximum wave height reduction for enclosed lakes (default 0.95 = 95% reduction), clears cache, and resyncs to clients. |
| `/sableseas lake clear` | Level 2 | Clears server enclosure cache and triggers a full spatial resync to all connected players. |
