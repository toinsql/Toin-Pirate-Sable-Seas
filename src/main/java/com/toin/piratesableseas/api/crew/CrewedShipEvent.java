package com.toin.piratesableseas.api.crew;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;

/** Posted on the NeoForge bus, always on the server thread. */
public abstract class CrewedShipEvent extends Event {
    private final CrewedShip ship;
    protected CrewedShipEvent(CrewedShip ship) { this.ship=ship; }
    public CrewedShip ship() { return ship; }

    /** Before anything is placed. Cancel to keep the sea empty. */
    public static final class Spawning extends Event implements ICancellableEvent {
        public enum Reason { NATURAL, SITE, COMMAND, ITEM, API }
        private final ServerLevel level;
        private final ResourceLocation definition;
        private final Vec3 position;
        private final Reason reason;
        public Spawning(ServerLevel level,ResourceLocation definition,Vec3 position,Reason reason) {
            this.level=level; this.definition=definition; this.position=position; this.reason=reason;
        }
        public ServerLevel level() { return level; }
        public ResourceLocation definition() { return definition; }
        public Vec3 position() { return position; }
        public Reason reason() { return reason; }
    }
    public static final class Spawned extends CrewedShipEvent {
        public Spawned(CrewedShip ship) { super(ship); }
    }
    /** A gunner is about to fire. Cancel to hold fire, or change the round. */
    public static final class Fire extends CrewedShipEvent implements ICancellableEvent {
        private final CrewStation.Cannon cannon;
        private ResourceLocation round;
        public Fire(CrewedShip ship,CrewStation.Cannon cannon,ResourceLocation round) { super(ship); this.cannon=cannon; this.round=round; }
        public CrewStation.Cannon cannon() { return cannon; }
        public ResourceLocation round() { return round; }
        public void round(ResourceLocation round) { this.round=round; }
    }
    /** Somebody took or left a post. */
    public static final class StationChanged extends CrewedShipEvent {
        private final CrewStation station;
        public StationChanged(CrewedShip ship,CrewStation station) { super(ship); this.station=station; }
        public CrewStation station() { return station; }
    }
    /** The crew gave up. They stop fighting and every machine is real again. */
    public static final class Struck extends CrewedShipEvent {
        public Struck(CrewedShip ship) { super(ship); }
    }
    /** Nobody is left to work the ship. From here on it is an ordinary ship. */
    public static final class Defeated extends CrewedShipEvent {
        public enum Cause { CREW_LOST, SUNK, DISBANDED }
        private final Cause cause;
        public Defeated(CrewedShip ship,Cause cause) { super(ship); this.cause=cause; }
        public Cause cause() { return cause; }
    }
}
