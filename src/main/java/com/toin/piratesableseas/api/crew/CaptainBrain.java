package com.toin.piratesableseas.api.crew;

/** Decides where the ship goes and whom it fights. The crew carries the orders out. */
@FunctionalInterface
public interface CaptainBrain {
    /** Every five ticks while the ship is active and no habit has the helm. */
    void think(CrewedShip ship);
    /** Every five ticks before anything else, also while a habit has the helm. The place to notice enemies. */
    default void look(CrewedShip ship) {}

    @FunctionalInterface interface Factory { CaptainBrain create(CrewedShip ship); }
}
