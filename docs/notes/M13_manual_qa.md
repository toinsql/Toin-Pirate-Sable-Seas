# Milestone M13 Manual QA Checklist: Wave-Through-Wave Transparency & Foam Sorting

This document provides a manual testing protocol for verifying the wave-through-wave transparency, back-to-front rendering order, depth-write decoupling, Fresnel opacity modulation, and color balance introduced in milestone **M13** (`OceanRenderer` pass ordering, `OceanWaterRenderType`, `OceanMeshMath` Fresnel/color helpers, and quad emission).

---

## QA Checklist

- [ ] **1. Wave Transparency (Horizontal Swell View)**
  - **Procedure:** Stand on a ship deck or beach looking horizontally across rolling ocean swells (`/sableseas preset stormy` or `/sableseas wave height 2.5`).
  - **Expected Result:** When one wave passes behind another, the background wave crest is fully rendered with its undulating surface and animated water texture through the translucent body of the foreground wave. It is never a hollow, transparent, or textureless cutout.

- [ ] **2. Foam Continuity (Through-Wave Foam & Whitecaps)**
  - **Procedure:** Observe breaking wave crests, textured foam trails, and violent storm whitecaps through the body of an intervening foreground wave swell.
  - **Expected Result:** Both textured foam trails and storm whitecaps on the background wave remain clearly visible and continue drifting naturally. They do not abruptly vanish, flicker, or fail the depth test when the foreground wave enters the line of sight.

- [ ] **3. Color Parity & Balanced Luminance**
  - **Procedure:** Inspect multiple overlapping waves in various biomes (deep ocean, warm ocean, cold ocean).
  - **Expected Result:** Overlapping waves maintain natural biome water coloring and luminance. The background wave does not degrade into an artificial pitch dark navy or over-saturated black-blue due to compounded color multiplication.

- [ ] **4. World & Entity Occlusion**
  - **Procedure:** Position the camera so that terrain (islands, sandbars, seabeds, docks) and physics sublevels (Sable moving ship hulls) are situated both behind and in front of wave swells.
  - **Expected Result:** Solid geometry and ship hulls in front of waves properly occlude them. Waves in front of solid geometry properly occlude or tint them according to transparency. No z-fighting, light leakage, or geometry popping occurs.

- [ ] **5. Vertical Transparency (Shallow Water Shoreline View)**
  - **Procedure:** Stand near the beach or hover directly above shallow water and look straight down (pitch $\approx -90^\circ$).
  - **Expected Result:** Looking straight down retains gentle natural transparency ($\alpha \approx 0.60$), allowing seabed sand, gravel, coral, and kelp to remain clearly visible. As camera pitch tilts toward the horizontal horizon, water opacity smoothly increases to $\alpha \approx 0.92$ via Fresnel modulation.

- [ ] **6. Iris Shaders Compatibility**
  - **Procedure:** If Iris is installed, toggle shaderpacks on and off (e.g. Complementary, BSL, or vanilla fallback).
  - **Expected Result:** With shaders active, water uses the Iris block-sensitive builder and fallback pipeline cleanly. With shaders disabled, the dedicated `OceanWaterRenderType` with `COLOR_WRITE` executes smoothly without graphical corruption or shader compiler errors.

- [ ] **7. Performance & Memory Allocation**
  - **Procedure:** Open the F3 debug screen during high-octave stormy ocean conditions (`/sableseas preset hurricane`).
  - **Expected Result:** Stable framerate with zero FPS drops or garbage collection stutter. Heap allocation rate remains minimal, confirming zero allocations across all vertex loops and quad emission passes.

---

## Useful Commands for Testing

| Action | Command | Purpose |
| :--- | :--- | :--- |
| **Normal Swells** | `/sableseas preset normal` | Standard waves for baseline transparency check. |
| **High Swells** | `/sableseas wave height 2.5` | Amplifies wave amplitude to test overlapping crests. |
| **Storm Conditions** | `/sableseas preset stormy` | Generates active crest whitecaps and turbulent foam trails. |
| **Hurricane Sea** | `/sableseas preset hurricane` | Tests dense foam overlays and maximum wave overlap. |
| **Flat Calm Sea** | `/sableseas preset calm` | Inspects vertical seabed transparency at shallow shores. |
