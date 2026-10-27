# Milestone M10 Manual QA Checklist: Peaked Wave Crests & Selective Sharpness

This document provides a manual testing protocol for verifying the wave crest sharpening feature introduced in milestone **M10** (`WaveProfileMath`, selective octave sharpening in `GerstnerOcean`, `OceanConfig.sharpnessScale`, and `/sableseas wave sharpness`).

---

## QA Checklist

- [ ] **1. Visible Sharp/Peaked Crests on Dominant Swells**
  - **Procedure:** Stand on the shoreline or a high vantage point overlooking deep water in a normal ocean biome (`/sableseas preset normal`).
  - **Expected Result:** The ocean surface exhibits distinctly peaked, pointed crests on the dominant swells instead of sinusoidal, uniformly rounded sinusoidal hills. Crests drop off steeper on both sides while the troughs remain broad and smooth.

- [ ] **2. Natural Visual Contrast with Smooth Ripples**
  - **Procedure:** Observe the surface texture and fine detail between primary swells.
  - **Expected Result:** High-frequency ripple waves (octave indices 1 and $\ge 3$) remain smooth and rounded ($\text{sharpness} = 1.0$), creating realistic visual contrast between sharp primary swells and rolling capillary surface ripples.

- [ ] **3. Dynamic Sharpness Adjustment via Command (`/sableseas wave sharpness 2.2`)**
  - **Procedure:** Run `/sableseas wave sharpness 2.2`.
  - **Expected Result:** Wave peaks become noticeably sharper, narrower, and more dramatic. Verify that the dynamic mesh LODs (Ring 0, Ring 1, Ring 2) remain clean: no vertex explosion, no self-intersection, and no tears or holes at ring boundaries.

- [ ] **4. Convincing Pitch and Roll Kinematics (F5 Third-Person View)**
  - **Procedure:** Place an Oak Boat (or Sable physics ship) in open water. Enter the boat, switch to third-person view (F5), and ride over sharp wave crests.
  - **Expected Result:** The boat heaves and pitches smoothly over sharp peaks without jitter, micro-stutters, or angular teleportation. Kinematics bridge elevation changes cleanly using the analytical derivatives (`peakedDerivativeFactor`).

- [ ] **5. Strict Render/Physics Parity at Sharp Peaks**
  - **Procedure:** Stop the boat directly on top of a sharp wave crest. Observe the contact line between the boat's hull and the water surface.
  - **Expected Result:** The water surface touches the hull draft exactly at the peak. There is zero visual desynchronization, phase lag, or air gap between rendered water and physics collision.

- [ ] **6. Reset / Return to Standard Waves (`/sableseas wave sharpness 1.0`)**
  - **Procedure:** Run `/sableseas wave sharpness 1.0` or `/sableseas reset`.
  - **Expected Result:** Ocean waves smoothly return to standard Gerstner curvature ($\text{sharpness} = 1.0$), restoring standard rolling swells. Run `/sableseas status` to confirm that the sharpness scale displays `1.00x`.

---

## Test Scenarios & Commands Reference

| Scenario | Command | Expected Behavior |
| :--- | :--- | :--- |
| **Default Swell** | `/sableseas reset` | Balanced primary swells (sharpness 1.8x) with smooth ripples. |
| **High Drama / Tempest** | `/sableseas preset stormy`<br>`/sableseas wave sharpness 2.5` | Towering peaks with aggressive crest falloff; high whitecap interaction. |
| **Gentle / Rolling** | `/sableseas wave sharpness 0.8` | Softer, gentle peaks suitable for calm archipelagos. |
| **Status Query** | `/sableseas status` | Displays `Sharpness: <value>x` alongside height, speed, steepness, and width. |
