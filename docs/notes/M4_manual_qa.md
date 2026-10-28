# Milestone M4 Manual QA Checklist: Persistent Boat Wave Tilt & Smooth Water Re-Contact

This document provides a manual testing protocol for verifying the persistent airborne boat tilt, smooth water re-contact transition, solid ground decay, and inland water stability introduced in milestone **M4** (`BoatTiltMath`, `BoatWaveMixin`, `WaveBoatAccess`, and `BoatRenderMixin`).

---

## QA Checklist

- [ ] **1. Airborne Crest Launch (Tilt Frozen Mid-Air)**
  - **Procedure:** Mount a vanilla boat in an open ocean with large swells (`/sableseas preset stormy` or `/sableseas wave height 2.5`). Row forward at maximum speed directly up the crest of a large advancing wave so the boat launches off the crest into the air.
  - **Expected Result:** Upon disconnecting from the water surface, the boat **maintains its pitch and roll frozen in the air** throughout the entire ballistic trajectory. It does **not** snap straight, align with its flight trajectory, or aerodynamically decay. The player and riders stay properly aligned with the tilted hull in both first-person and third-person perspectives.

- [ ] **2. Water Re-Contact (0.5s Smoothstep Blend)**
  - **Procedure:** Watch the boat touch down back onto the ocean water surface after an airborne leap.
  - **Expected Result:** The boat smoothly transitions from its held airborne pitch and roll to the local wave surface slope over approximately 10 ticks (~0.5 seconds) using cubic smoothstep interpolation (`BoatTiltMath.blendToTarget`). There is **zero instant snapping, jarring jitter, or discontinuous rotation jump** upon hitting the water.

- [ ] **3. Shoreline Beaching (Settle Flat on Solid Ground in ~1s)**
  - **Procedure:** Row a tilted boat at high speed straight out of the ocean waves onto a flat sandy beach or solid grass dock.
  - **Expected Result:** As soon as the boat lands on solid ground (`onGround && status != IN_WATER`), `tiltHeld` is cleared and the tilt decays smoothly to zero at rate `0.12` per tick (`BoatTiltMath.decayToLevel`). The boat hull settles completely flat in approximately 20–25 ticks (~1.0–1.2 seconds) with zero residual tilt.

- [ ] **4. Inland Water Stability (Rivers & Enclosed Lakes Stay Flat)**
  - **Procedure:** Place a boat in a river, pond, or small enclosed lake (`waveFactor <= 0.05`).
  - **Expected Result:** The boat remains level. It does not tilt wildly, bob unnaturally, or hold airborne angles. Any residual tilt rapidly and smoothly decays to level (`0.0°`).

- [ ] **5. Third-Person & Passenger Visual Alignment**
  - **Procedure:** Mount a boat with a passenger (villager, animal, or second player) in third-person view (press `F5`). Launch off wave crests.
  - **Expected Result:** Both the driver and passenger models tilt consistently with the boat hull in mid-air (`BoatRiderRenderMixin`).

---

## Useful Commands for Testing

| Action | Command | Purpose |
| :--- | :--- | :--- |
| **Storm Preset** | `/sableseas preset stormy` | Creates large, steep waves ideal for crest launches. |
| **High Amplitude Swells** | `/sableseas wave height 2.5` | Amplifies wave amplitude to maximize launch velocity. |
| **Normal Swells** | `/sableseas preset normal` | Standard ocean conditions for regular tilt and re-contact testing. |
| **Calm Water** | `/sableseas preset calm` | Baseline calm water testing. |
| **Enclosure Factor Check** | `/sableseas lake` | Inspects local wave dampening factor in lakes and straits. |
