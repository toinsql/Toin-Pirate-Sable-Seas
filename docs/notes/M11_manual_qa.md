# Milestone M11 Manual QA Checklist: High-Energy Storm Foam & Selective Whitecaps

This document provides a manual testing protocol for verifying the high-energy storm whitecap simulation and selective wave breaking introduced in milestone **M11** (`StormFoamMath`, `OceanRenderer` storm buffers, surge-advected storm quads, `/sableseas foam storm`, and shader fallback).

---

## QA Checklist

- [ ] **1. Complete Absence on Calm and Normal Seas**
  - **Procedure:** Stand on the shoreline or navigate open water under calm or standard weather (`/sableseas preset calm` or `/sableseas preset normal`, height scale $\le 1.0$).
  - **Expected Result:** Storm foam whitecaps are completely absent across the entire water surface. Only gentle, transparent regular foam trails and wakes appear.

- [ ] **2. Intense Whitecaps on Sharp Crests During Heavy Storms**
  - **Procedure:** Trigger stormy conditions by running `/sableseas preset stormy` or `/sableseas wave height 2.8` with peaked waves (`/sableseas wave sharpness 1.8`).
  - **Expected Result:** Intense, brilliant white, high-opacity foam patches break out predominantly along the sharpest, peaked wave crests as they surge through the water.

- [ ] **3. Selective Wave Breaking: Sharp Peaks vs Rounded Swells**
  - **Procedure:** While maintaining high wave amplitude (`/sableseas wave height 3.0`), set wave sharpness to smooth swells (`/sableseas wave sharpness 1.0`). Then gradually increase sharpness to 1.8 (`/sableseas wave sharpness 1.8`).
  - **Expected Result:** Rounded, sinusoidal swells remain completely clear of storm whitecaps even at 3.0m wave heights. As crest sharpness increases past 1.1–1.3, violent breaking whitecaps selectively materialize on pointed crests, reproducing authentic hydrodynamic wave breaking.

- [ ] **4. Radiant Brightness and High Opacity Ceiling (~90%)**
  - **Procedure:** Inspect the visual contrast between the regular trailing foam field and storm whitecaps on wave crests.
  - **Expected Result:** Storm whitecaps are visibly whiter, radiant, and far more opaque (~85%–95% alpha) than the delicate, webbed cellular foam trails left behind in troughs and wakes.

- [ ] **5. Wind-Sheared Turbulent Streaks Pattern**
  - **Procedure:** Observe the animated surface texture of breaking whitecaps during high winds (`/sableseas wave windspeed 30.0`).
  - **Expected Result:** Rather than uniform floating bubble clusters, storm foam exhibits elongated, wind-sheared turbulent streaks aligned with wave surge and wind drift, tearing across crest tips at high speed.

- [ ] **6. Smooth Transition and Vanishing on Weather Clearance**
  - **Procedure:** Clear the storm by running `/sableseas preset normal` or `/sableseas wave height 1.0`.
  - **Expected Result:** As effective wave height subsides below the trigger threshold (2.5x), storm whitecaps smoothly fade and vanish without abrupt pops, visual tearing, or lingering artifacts.

- [ ] **7. Zero Allocation Loop Performance and Stable Framerate**
  - **Procedure:** Open the F3 debug screen during a severe hurricane (`/sableseas preset hurricane`, `/sableseas wave height 3.5`).
  - **Expected Result:** Framerate remains steady and identical to normal seas. Java memory allocation rate shows zero GC spikes, verifying that all vertex loops utilize pre-allocated primitive buffers.

---

## Testing Commands Reference

| Action | Command | Purpose |
| :--- | :--- | :--- |
| **Normal Sea Baseline** | `/sableseas preset normal` | Verify storm foam is inactive on standard seas. |
| **Storm Preset** | `/sableseas preset stormy` | Activates high wave height and wind speed. |
| **Hurricane Conditions** | `/sableseas preset hurricane` | Tests maximum storm energy (3.5x height, 36 m/s wind). |
| **Sharpness Modulation** | `/sableseas wave sharpness 1.0`<br>`/sableseas wave sharpness 2.0` | Compare rounded swell immunity vs sharp crest breaking. |
| **Adjust Trigger Threshold** | `/sableseas foam storm 1.2` | Lowers threshold to test whitecaps on gentle seas. |
| **Reset Trigger Threshold** | `/sableseas foam storm 2.5` or `/sableseas foam reset` | Restores default 2.5x threshold. |
| **Check Foam Status** | `/sableseas foam status` | Displays current foam settings and storm threshold. |
