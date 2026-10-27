# Milestone M9 Manual QA Checklist: Biome Water Color Blending & Seam Continuity

This document provides the manual testing and QA protocol for **Milestone M9 (M9.1 - M9.2)**, verifying per-vertex and per-quad smooth biome water color transitions across ocean biomes, seam parity with vanilla water, and performance budget validation.

---

## QA Checklist

- [ ] **1. Smooth Biome Transition Visible from Far Away (Warm Ocean vs. Cold Ocean)**
  - **Procedure:**
    1. Locate or navigate to a boundary between contrasting ocean biomes (for example, `minecraft:warm_ocean` with light turquoise water `0x43D5EE` and `minecraft:cold_ocean` with dark navy water `0x203870`, or `minecraft:frozen_ocean`).
    2. Fly or sail toward the biome border from 100+ blocks away.
  - **Expected Result:**
    - The ocean water color transitions gradually across an ~8 to 16-block transition corridor rather than switching abruptly in a single step across the entire ocean.
    - The color gradient is clearly visible at long range across Ring 2 (far distance / horizon) and Ring 1 (mid LOD).

- [ ] **2. Biome Boundary Observation (Standing on the Border)**
  - **Procedure:**
    1. Position the player camera or boat directly along the biome boundary line (confirmed via F3 screen biome readout).
    2. Look across the water surface with the boundary running down the center of the viewport.
  - **Expected Result:**
    - Waves to the left and right exhibit distinct biome water colorations.
    - The transition zone between both colors is continuous and smooth, with bilinear color blending across mesh vertices in Ring 0 and quad centers in Ring 1/2.
    - Wave crests, foam highlights, and troughs blend harmoniously with each respective biome's base water tint.

- [ ] **3. Camera Motion & Temporal Stability (Zero Flicker or Color Jumps)**
  - **Procedure:**
    1. Move the camera in various patterns: rotate 360 degrees, fly rapidly forward/backward, and strafe sideways across 16-block mesh snap boundaries.
    2. Observe the water surface during camera translation and when crossing chunk/grid boundaries.
  - **Expected Result:**
    - No visual popping, flickering, or color stepping occurs when the coarse 8x8 grid updates.
    - Mesh LOD rings (Ring 0 near, Ring 1 mid, Ring 2 far) maintain consistent color values without swimming or abrupt palette shifts.

- [ ] **4. Seam Parity with Vanilla Flat Water Near Shorelines**
  - **Procedure:**
    1. Navigate to a shoreline or shallow island beach where dynamic wave geometry decays to flat water (`waveFactor` drops from 1.0 to 0.0).
    2. Inspect the transition seam where dynamic Sable Seas mesh quads meet flat vanilla water blocks.
  - **Expected Result:**
    - Dynamic mesh water colors match the adjacent vanilla water blocks at sea level without a visible color step or boundary line.
    - Grid sampling at `seaLevel - 1` ensures identical biome evaluation between vanilla water blocks and Sable Seas mesh vertices.

- [ ] **5. Frame Timing & Performance Budget (< 1 ms/frame overhead)**
  - **Procedure:**
    1. Open the Minecraft profiling / frame time HUD (e.g., F3 or Alt+F3 frame graph, or benchmark mod such as Spark/Sodium frame timer).
    2. Measure the CPU and GPU render stage execution time while sailing in open ocean and compare against previous milestone builds.
  - **Expected Result:**
    - The coarse grid update (throttled to camera motion $\ge 4\text{ blocks}$ or 10 frames) and zero-allocation bilinear sampling execute in well under 1.0 ms per frame.
    - No micro-stuttering or garbage collection spikes occur during navigation.

- [ ] **6. Shader Pack Compatibility (Iris)**
  - **Procedure:**
    1. Enable an Iris shader pack (e.g., Complementary Reimagined, BSL, or Photon).
    2. Verify ocean surface rendering, underwater view, and biome water transitions.
  - **Expected Result:**
    - Dynamic water mesh geometry, lighting, and water block tagging (`IrisCompat.beginWaterBlock`) render properly.
    - Shader water colors, caustics, and reflections operate smoothly without shader compilation errors or visual artifacts.

---

## Test Scenarios & Biome Reference

| Scenario | Biome Pair / Setup | Expected Visual |
| :--- | :--- | :--- |
| **Tropical to Polar** | `warm_ocean` (`#43D5EE`) $\to$ `frozen_ocean` (`#3938C9`) | High-contrast turquoise to deep blue-purple smooth gradient. |
| **Normal to Deep** | `ocean` (`#3F76E4`) $\to$ `deep_ocean` (`#3F76E4` / darker lighting) | Subtle, natural transition into deeper abyss water. |
| **Shoreline Seam** | Island shoreline, decaying wave factor $\to 0$ | Flawless color alignment between dynamic waves and static vanilla water. |
| **High-Speed Flight** | Creative flight crossing multiple biomes | Seamless grid updates without frame drops or visual snapping. |
| **Underwater View** | Submerged camera beneath wave crests | Bottom faces cull appropriately; underwater tint matches local biome. |
