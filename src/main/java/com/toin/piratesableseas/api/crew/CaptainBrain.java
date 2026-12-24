package com.toin.piratesableseas.api.crew;

/** Decides where the ship goes and whom it fights. The crew carries the orders out. */
@FunctionalInterface
public interface CaptainBrain {
    /** Every five ticks while the ship is active. */
    void think(CrewedShip ship);

    @FunctionalInterface interface Factory { CaptainBrain create(CrewedShip ship); }
}
