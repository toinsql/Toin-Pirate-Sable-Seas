# Milestone M14 Manual QA Checklist: Layered Ocean Foam & Secondary Surface Detail

This document outlines the in-game manual quality assurance protocol for verifying the multi-layered ocean foam rendering and procedural surface enhancements introduced in milestone **M14** (`OceanFoamRenderType`, `OceanFoamMath`, `FoamField` caustics simulation, `OceanRenderer` layered quad passes, config toggles, and `/sableseas foam` commands).

---

## In-Game Verification Checklist

- [ ] **1. Trailing Caustics & Dissolving Sea Lace**
  - **Procedure:** Run `/sableseas preset stormy` or `/sableseas wave height 2.5` to generate tall rolling swells. Watch a large crest break and pass by the camera position.
  - **Expected Result:** In the wave wake/trough behind the crest, observe a delicate dissolving caustic lace pattern (`water_caustics_transparent.png`). It advects slightly with wind drift and lingers naturally with a ~4.0-second half-life before cleanly dissipating into deep blue water.
  - **Toggle Test:** Run `/sableseas foam caustics false` (caustics disappear immediately) and `/sableseas foam caustics true` (caustics reappear).

- [ ] **2. Ambient Transient Whitecaps**
  - **Procedure:** Stand on a ship or fly over the open ocean under normal or breezy conditions (`/sableseas preset normal`, `/sableseas wave windspeed 18.0`).
  - **Expected Result:** Organic, transient whitecap patches (`whitecaps_transparent.png`) smoothly rise, pulse, and fade over ~2.5 to 3.8-second lifecycles across open water swells. No harsh popping, flickering, or abrupt snapping.
  - **Toggle Test:** Run `/sableseas foam whitecaps false` and `/sableseas foam whitecaps true`.

- [ ] **3. Sharp Wave Peak Apex Foam**
  - **Procedure:** Increase wave crest sharpness (`/sableseas wave sharpness 1.8` or `/sableseas preset stormy`). Observe the pointed crests.
  - **Expected Result:** Crisp, radiant white foam (`wave_peak_white_transparent.png`) highlights strictly the uppermost 12%–15% apex ridge of steep waves, accentuating wave geometry without bleeding into the rounded sides or troughs.
  - **Toggle Test:** Run `/sableseas foam peaks false` and `/sableseas foam peaks true`.

- [ ] **4. Calm Water, Bays & Enclosed Lakes (M1 / M12 Parity)**
  - **Procedure:** Fly from the deep open ocean into a shallow coast, enclosed bay, or lake enclosure (M12).
  - **Expected Result:** As the shoreline dampening or lake enclosure factor drops towards 0.0, all three foam layers (whitecaps, trailing caustics, and peak foam) naturally scale down to zero. Shallow shores and calm lake surfaces stay completely pristine with zero spurious foam patches.

- [ ] **5. Zero Z-Fighting Across All Camera Angles & Distances**
  - **Procedure:** Observe wave crests where water surface, caustics lace, base foam/wakes, ambient whitecaps, and sharp peak foam overlap simultaneously:
    1. Standing directly on a boat deck grazing the surface (~0.5m above water).
    2. Looking down vertically from 50m altitude.
    3. Viewing distant swells 100m+ away towards the horizon.
  - **Expected Result:** Perfectly smooth rendering with zero flickering, z-fighting, or depth banding across all angles, guaranteed by the mathematically staggered Y-offsets ($+0.000\text{m}$, $+0.012\text{m}$, $+0.018\text{m}$, $+0.024\text{m}$, $+0.030\text{m}$ plus distance compensation).

- [ ] **6. Retro Texture Mode Toggle**
  - **Procedure:** Run `/sableseas foam retro true`.
  - **Expected Result:** Foam overlays instantly switch from smooth semi-transparent textures to stylized pixelated Minecraft-native variants (`_minecraft.png`), matching vanilla 16x16 pixel aesthetics.
  - **Revert:** Run `/sableseas foam retro false` to restore HD smooth textures.

- [ ] **7. Zero-Allocation Rendering Performance & Stability**
  - **Procedure:** Open the F3 debug overlay on High or Ultra preset (`/sableseas quality ultra`) during severe weather.
  - **Expected Result:** Frame rate remains smooth and stable. No sawtooth memory allocation spikes or GC stalls from vertex loops, confirming 100% pre-allocated primitive array reuse.

---

## Debug & Configuration Commands

| Command | Arguments | Description |
| :--- | :--- | :--- |
| `/sableseas foam status` | None | Displays active foam multipliers, thresholds, and layer toggles. |
| `/sableseas foam caustics <true\|false>` | `true` or `false` | Enables/disables trailing dissolving caustics lace. |
| `/sableseas foam whitecaps <true\|false>` | `true` or `false` | Enables/disables ambient transient whitecaps on swells. |
| `/sableseas foam peaks <true\|false>` | `true` or `false` | Enables/disables sharp wave peak apex foam. |
| `/sableseas foam retro <true\|false>` | `true` or `false` | Switches between smooth transparent and 16x16 Minecraft retro textures. |
| `/sableseas foam reset` | None | Resets all foam physics and procedural settings to mod defaults. |

---

## Configuration File Settings (`sableseas-client.toml`)

The client configuration file exposes granular controls for layer activation and intensity:

```toml
# Whether trailing caustics and dissolving sea lace are rendered behind passing wave crests.
enableCaustics = true

# Intensity multiplier for trailing caustics. Range: 0.0 to 2.0.
causticsIntensity = 1.0

# Whether ambient transient whitecaps are rendered across open ocean swells.
enableWhitecaps = true

# Density / frequency multiplier for ambient whitecaps. Range: 0.0 to 2.0.
whitecapsDensity = 1.0

# Whether sharp apex foam is rendered on peaked wave crests.
enableWavePeaks = true

# Intensity multiplier for sharp wave peak apex foam. Range: 0.0 to 2.0.
wavePeakIntensity = 1.0

# Whether to use pixelated Minecraft retro textures (_minecraft.png) instead of smooth transparent textures.
useMinecraftRetroTextures = false
```
