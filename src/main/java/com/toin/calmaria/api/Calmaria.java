package com.toin.calmaria.api;

import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

/** For other mods. Server side, on the server thread. */
public final class Calmaria {
    public static ShipRest rest(ServerSubLevel ship) { return RestKeeper.rest(ship); }
    /** Gives the ship its full physics back at once, together with everything that is tied to it. */
    public static void wake(ServerSubLevel ship,String reason) { RestKeeper.wake(ship,reason); }
    /** Wakes the ship and keeps it from resting for this long. */
    public static void keepAwake(ServerSubLevel ship,int ticks) { RestKeeper.keepAwake(ship,ticks); }
    private Calmaria() {}
}
