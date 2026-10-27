# Milestone M0 Manual QA Checklist: Ship Land-Foam Suppression & Dry Ground Hydrodynamics

This document outlines the manual verification protocol for **Milestone M0 (M0.1 - M0.2)**, ensuring that Sable physics ships and airships do not produce false water wakes, bow splash clouds, hydrodynamic forces, or splash impact sounds on dry land.

---

## QA Checklist

- [ ] **1. Ship Assembled and Driven on Dry Land (Grass / Sand / Stone at Y=64)**
  - **Procedure:**
    1. Assemble a Sable vessel on dry terrain (such as plains grass, beach sand above sea level, or stone) around Y=64.
    2. Power the vessel forward across the terrain.
  - **Expected Result:**
    - Zero wake trails or foam lines appear on the ground.
    - Zero bow splash particle clouds (`SplashCloudParticle`) spawn along the front prow.
    - Zero water splash audio cues (`SoundEvents.GENERIC_SPLASH`) are heard.
    - Sublevel bypasses ocean hydrodynamic integration cleanly.

- [ ] **2. Transition from Land into Ocean / Water Body**
  - **Procedure:**
    1. Steer the vessel from dry land into open ocean or river water (or drop the vessel into water from a crane/cliff).
    2. Accelerate to cruising speed ($\ge 1.5\text{ m/s}$).
  - **Expected Result:**
    - Hydrodynamics engage smoothly as soon as water contact occurs.
    - Dynamic waterline wake trails form along the submerged hull contour.
    - Bow splash particle clouds form tightly in front of prow cutwater blocks cutting through waves.
    - Drop / bow slamming impacts generate water splashes and audio when contacting water surfaces.

- [ ] **3. Airship Flying Over Dry Land at Low Altitude (Y=64)**
  - **Procedure:**
    1. Assemble an airship or flying sublevel and pilot it across mountains, plains, or deserts at altitude around Y=64.
  - **Expected Result:**
    - No wake nodes or foam trails are emitted onto the dry ground beneath the airship.
    - Even if mathematical Gerstner wave surfaces evaluate near Y=64, no ground contacts are registered without real water presence.

- [ ] **4. Inland Lakes and Rivers (Calm Water Handling)**
  - **Procedure:**
    1. Drive or place a vessel in an inland calm lake or river where `OceanEnvironment.getWaveFactor(level, x, z) <= 0.02f`.
  - **Expected Result:**
    - Fluid tag checks (`FluidTags.WATER`) detect the presence of actual water at the vessel's waterline.
    - Wakes and bow splashes function as intended in inland freshwater bodies despite the low Gerstner wave factor.

---

## Verification Test Scenarios Reference

| Scenario | Location / Setup | Expected Result |
| :--- | :--- | :--- |
| **Land Vehicle** | Flat plains grass, Y=64 | No wakes, no splash particles, no generic splash sounds. |
| **Airship Low Cruise** | Dry land / desert, Y=64 | No wake trails on ground beneath vehicle. |
| **Ocean Navigation** | Deep ocean biome, moving > 1.5 m/s | Dynamic Gerstner wakes, bow spray, and wave lift active. |
| **Freshwater Lake** | Inland lake / river, Y=63 | Normal boat/ship wakes and splashing via fluid tag fallback. |
