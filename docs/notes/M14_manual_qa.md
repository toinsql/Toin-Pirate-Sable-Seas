# Milestone M14 Manual QA Checklist: Refined Ambient Whitecaps

This document outlines the in-game manual quality assurance protocol for verifying the refined ambient ocean whitecaps introduced in milestone **M14** (`OceanFoamRenderType`, `OceanFoamMath`, `OceanRenderer` layered quad passes, config toggles, and `/sableseas foam whitecaps` command).

---

## In-Game Verification Checklist

- [ ] **1. Ambient Transient Whitecaps with Concentrated Core & Satellite Flecks**
  - **Procedure:** Stand on a ship or fly over the open ocean under normal or breezy conditions (`/sableseas preset normal`, `/sableseas wave windspeed 18.0`).
  - **Expected Result:**
    - High-frequency, finely textured whitecap patches (`foam.png` with 4x UV density `WHITECAPS_UV_SCALE = 0.25`) appear at random stochastic locations across ocean swells.
    - Each patch features a tiny, dense concentrated core (~1.1m radius) with rapid quadratic/quartic falloff, accompanied by 2–3 smaller delicate satellite flecks on the flanks outside the main concentration.
    - Each cluster smoothly rises, pulses, and dissolves over ~3.2-second active lifecycles. No popping, flickering, or abrupt snapping.
  - **Toggle & Density Test:** Run `/sableseas foam whitecaps false` (whitecaps disappear immediately) and `/sableseas foam whitecaps true` (whitecaps resume rendering). Run `/sableseas foam whitecaps density 2.0` (denser, more frequent clusters) and `/sableseas foam whitecaps density 0.5` (sparser clusters).

- [ ] **2. Calm Water, Bays & Enclosed Lakes (M1 / M12 Parity)**
  - **Procedure:** Fly from the deep open ocean into a shallow coast, enclosed bay, or lake enclosure (M12).
  - **Expected Result:** As the shoreline dampening or lake enclosure factor drops towards 0.0, ambient whitecaps naturally scale down to zero. Shallow shores and calm lake surfaces stay completely pristine with zero spurious foam patches.

- [ ] **3. Zero Z-Fighting Across All Camera Angles & Distances**
  - **Procedure:** Observe wave crests where water surface, base crest foam/ship wakes, and ambient whitecaps overlap simultaneously:
    1. Standing directly on a boat deck grazing the surface (~0.5m above water).
    2. Looking down vertically from 50m altitude.
    3. Viewing distant swells 100m+ away towards the horizon.
  - **Expected Result:** Perfectly smooth rendering with zero flickering, z-fighting, or depth banding across all angles, guaranteed by the mathematically staggered Y-offsets ($+0.000\text{m}$ water, $+0.018\text{m}$ base foam, $+0.024\text{m}$ whitecaps plus distance compensation).

- [ ] **4. Zero-Allocation Rendering Performance & Stability**
  - **Procedure:** Open the F3 debug overlay on High or Ultra preset (`/sableseas quality ultra`) during severe weather.
  - **Expected Result:** Frame rate remains smooth and stable. No sawtooth memory allocation spikes or GC stalls from vertex loops, confirming 100% pre-allocated primitive array reuse (`whitecapVal0`, `whitecapVal1`, `whitecapVal2`).

---

## Debug & Configuration Commands

| Command | Arguments | Description |
| :--- | :--- | :--- |
| `/sableseas foam status` | None | Displays active foam multipliers, thresholds, and whitecaps settings. |
| `/sableseas foam whitecaps` | None | Displays current ambient whitecaps state (density, quantity, concentration, separation). |
| `/sableseas foam whitecaps <true\|false>` | `true` or `false` | Enables/disables ambient concentrated whitecaps on swells. |
| `/sableseas foam whitecaps density <0.0..2.0>` | `value` | Sets the ambient whitecaps density / opacity multiplier. |
| `/sableseas foam whitecaps quantity <0.0..3.0>` | `value` | Sets the ambient whitecaps occurrence quantity / frequency multiplier. |
| `/sableseas foam whitecaps concentration <0.1..3.0>` | `value` | Sets the whitecap core compactness / sharpness multiplier. |
| `/sableseas foam whitecaps separation <0.2..3.0>` | `value` | Sets the separation / spacing multiplier for clusters and side flecks. |
| `/sableseas foam reset` | None | Resets all foam physics and whitecaps settings to mod defaults. |

---

## Configuration File Settings (`sableseas-client.toml`)

The client configuration file exposes granular controls for whitecaps activation and dynamics:

```toml
# Whether ambient transient whitecaps are rendered across open ocean swells.
enableWhitecaps = true

# Density / frequency multiplier for ambient whitecaps. Range: 0.0 to 2.0.
whitecapsDensity = 1.0

# Quantity / frequency multiplier for ambient whitecaps. Range: 0.0 to 3.0.
whitecapsQuantity = 1.0

# Concentration / compactness multiplier for ambient whitecaps core. Range: 0.1 to 3.0.
whitecapsConcentration = 1.0

# Separation / spacing multiplier for ambient whitecaps. Range: 0.2 to 3.0.
whitecapsSeparation = 1.0
```
