package com.toin.piratesableseas.ocean;

/**
 * Interface injected into vanilla Boat entities to expose dynamic wave roll and pitch data
 * for smooth rendering and camera physics.
 */
public interface WaveBoatAccess {

    float sableSeas$getWaveRoll();

    void sableSeas$setWaveRoll(float roll);

    float sableSeas$getPrevWaveRoll();

    void sableSeas$setPrevWaveRoll(float prevRoll);

    float sableSeas$getWavePitch();

    void sableSeas$setWavePitch(float pitch);

    float sableSeas$getPrevWavePitch();

    void sableSeas$setPrevWavePitch(float prevPitch);

    boolean sableSeas$isInOceanWaves();

    void sableSeas$setInOceanWaves(boolean inWaves);

    double sableSeas$getTargetWaveY();

    void sableSeas$setTargetWaveY(double y);

    boolean sableSeas$isAirborne();

    void sableSeas$setAirborne(boolean airborne);

    int sableSeas$getTicksSinceContact();

    void sableSeas$setTicksSinceContact(int ticks);

    boolean sableSeas$isTiltHeld();

    void sableSeas$setTiltHeld(boolean held);
}
