package com.toin.calmaria.api;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.neoforged.bus.api.*;

/** Fired on NeoForge's bus, on the server. */
public abstract class ShipRestEvent extends Event {
    private final ServerSubLevel ship;
    protected ShipRestEvent(ServerSubLevel ship) { this.ship=ship; }
    public ServerSubLevel getShip() { return ship; }

    /** The ship lies calm and nobody needs it. Cancel it to keep the ship awake for a few more seconds. */
    public static final class MayRest extends ShipRestEvent implements ICancellableEvent { public MayRest(ServerSubLevel ship) { super(ship); } }
    /** The ship has just left the physics engine. */
    public static final class Resting extends ShipRestEvent { public Resting(ServerSubLevel ship) { super(ship); } }
    /** The ship is about to get its physics back. */
    public static final class Waking extends ShipRestEvent {
        private final String reason;
        public Waking(ServerSubLevel ship,String reason) { super(ship); this.reason=reason; }
        public String getReason() { return reason; }
    }
}
