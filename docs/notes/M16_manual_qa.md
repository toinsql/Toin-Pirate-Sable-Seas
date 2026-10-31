# Milestone M16 Manual QA Checklist: Wave Undertow & Crest Surge

This document outlines the in-game manual quality assurance protocol for verifying the wave undertow and crest surge hydrodynamics introduced in milestone **M16** (`WaveSurgeMath`, `PlayerWaveMixin`, `BoatWaveMixin`, and `SableSeasConfig` server/common settings).

---

## In-Game Verification Checklist

- [ ] **1. Approaching Wave Undertow**
  - **Procedure:** Swim in stormy or high waves (`/sableseas preset stormy` or `/sableseas preset rough`).
  - **Expected Result:** When a huge swell rises ahead of you, observe your character being pulled backwards into the trough (opposing the wave propagation direction).

- [ ] **2. Passing Crest Surge**
  - **Procedure:** Remain in the water as the large wave crest reaches you and rolls past.
  - **Expected Result:** Feel the water surging you forward in the direction of the wave travel (`+windDirX`, `+windDirZ`).

- [ ] **3. Calm Water Safety**
  - **Procedure:** Swim near an island beach or enclosed lake (M1 / M12).
  - **Expected Result:** Verify no undertow or surge occurs (water remains calm as `waveFactor` drops near coastlines/enclosures or when wave amplitude is below `1.2m`).

- [ ] **4. Boat Surfing**
  - **Procedure:** Paddle a vanilla boat over large waves in open ocean.
  - **Expected Result:** Verify that climbing a steep swell feels heavier due to the `0.75x` undertow pull, and surfing down the crest gives a forward burst.

- [ ] **5. No Vertical Teleportation**
  - **Procedure:** Swim, dive, and ride a boat through extreme storm or hurricane waves (`/sableseas preset hurricane`).
  - **Expected Result:** Confirm player and boat never get launched into the air or dragged through the ocean floor (`motion.y` is completely untouched by wave surge).

---

## Configuration File Settings (`sableseas-common.toml`)

```toml
# Whether large ocean waves apply horizontal undertow (pulling back on approaching swells) and crest surge (pushing forward on passing crests).
enableWaveSurge = true

# Strength multiplier for wave undertow and crest surge forces. Range: 0.0 to 2.0.
waveSurgeMultiplier = 1.0
```
