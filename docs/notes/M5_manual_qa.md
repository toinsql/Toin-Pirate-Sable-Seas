# Milestone M5 Manual QA Checklist: Ocean Currents Simulation & Entity Drift

This document provides a manual testing protocol for verifying the deterministic ocean currents, client/server networking synchronization, entity/boat/ship hydrodynamics, and surface foam advection introduced in milestone **M5** (`OceanCurrents`, `CurrentConfigSyncPayload`, `WaveCommands`, `BoatWaveMixin`, `PlayerWaveMixin`, `AeronauticsHydrodynamicsHandler`, `SableSubLevelHandler`, and `FoamField`).

---

## QA Checklist

- [ ] **1. Command Controls & Status Display**
  - **Procedure:** Run `/sableseas current status` in various ocean locations and land areas. Toggle with `/sableseas current on|off`, and adjust parameters with `/sableseas current strength <0..0.3>` and `/sableseas current scale <100..4000>`.
  - **Expected Result:**
    - The status command outputs the current vector `(vx, vz)`, scalar speed in b/t and m/s, heading angle, local wave factor, and toggle state.
    - Near coastlines or in rivers, the sampled current dies down to 0 via smoothstep attenuation (`waveFactor`).
    - Changing parameters immediately broadcasts the update to all connected clients (`CurrentConfigSyncPayload`).

- [ ] **2. Vanilla Boat Drift & Responsiveness**
  - **Procedure:** Place an empty or unpaddled boat in the open ocean. Observe its movement. Then enter the boat and row (`W` / forward).
  - **Expected Result:**
    - When idle or empty, the boat gently drifts along the local ocean current vector at up to ~1.2 m/s.
    - When paddling forward (`inputUp`), player propulsion ($0.055$ thrust) naturally dominates the gentle current pull ($0.04$), allowing full high-speed maneuvering (~16 m/s) without speed degradation.
    - Turning off currents (`/sableseas current off`) immediately ceases current drift.

- [ ] **3. Swimmer & Living Entity Drift**
  - **Procedure:** Jump into deep ocean water in survival or adventure mode. Tread water or swim without pressing movement keys. Then walk into shallow coastal surf.
  - **Expected Result:**
    - Swimming or floating players/mobs experience gentle horizontal drift ($k = 0.15$) along the current direction without artificial vertical pushes.
    - Standing on solid ground in shallow waves experiences reduced drift ($k = 0.08$).
    - Creative flying players, spectators, and passengers riding boats are unaffected.

- [ ] **4. Create: Aeronautics & Sable Ship SubLevel Current Drift**
  - **Procedure:** Anchor or idle a Sable ship in the ocean with current enabled.
  - **Expected Result:**
    - The ship hull experiences hydrodynamic drag relative to the moving water, slowly drifting along with the current.
    - At rest in a current, the ship receives positive horizontal thrust in the current direction.
    - When current is disabled, behaviour reverts to standard calm/swell dynamics with zero ghost drift.

- [ ] **5. Surface Foam Streaks Advection**
  - **Procedure:** Observe breaking wave crest foam streaks in the open ocean with `/sableseas preset rough` or `stormy`.
  - **Expected Result:**
    - Surface foam patches continuously drift along the combined vector of wave wind propagation and local ocean current.
    - Disabling currents (`/sableseas current off`) stops the current contribution to foam drift.

---

## Useful Commands for Testing

| Action | Command | Purpose |
| :--- | :--- | :--- |
| **Inspect Current** | `/sableseas current status` | Displays current vector, speed, heading, and local wave factor at player position. |
| **Enable/Disable** | `/sableseas current on` / `off` | Globally enables or disables ocean currents. |
| **Current Strength** | `/sableseas current strength 0.10` | Adjusts current speed (0.0 to 0.3 b/t; default 0.06 b/t = 1.2 m/s). |
| **Feature Scale** | `/sableseas current scale 800` | Adjusts spatial noise feature size (100 to 4000 blocks; default 600m). |
| **Foam Settings** | `/sableseas foam status` | Displays active foam drift, density, and decay settings. |
