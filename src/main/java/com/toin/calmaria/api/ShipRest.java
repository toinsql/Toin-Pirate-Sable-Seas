package com.toin.calmaria.api;

/** How much of the physics a ship gets right now. */
public enum ShipRest {
    /** All of it. */
    AWAKE,
    /** Out of the physics engine, but it still heaves, rolls and pitches with the swell under it. */
    AFLOAT,
    /** Out of the physics engine and motionless: ashore, or too far for anybody to see it move. */
    STILL
}
