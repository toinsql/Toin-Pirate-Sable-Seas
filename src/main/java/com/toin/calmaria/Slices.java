package com.toin.calmaria;

import net.neoforged.fml.ModList;

/** Whether the save that runs right now is the server's own, every few minutes, and may take its time over the ships. */
public final class Slices {
    /** Sable Lag Fix writes ships in a way of its own. */
    private static final boolean ALONE=!ModList.get().isLoaded("sablelagfix") && !ModList.get().isLoaded("sable_lag_fix");
    private static boolean routine;
    public static void begin(boolean flush,boolean forced) { routine=!flush && !forced; }
    public static void end() { routine=false; }
    public static boolean now() { return routine && ALONE && Settings.slices(); }

    /** Answered by the store of ships of each world. */
    public interface Queue {
        /** Saves a few ships more, if any are waiting. */
        void calmaria$turn();
        boolean calmaria$waiting();
    }
    private Slices() {}
}
