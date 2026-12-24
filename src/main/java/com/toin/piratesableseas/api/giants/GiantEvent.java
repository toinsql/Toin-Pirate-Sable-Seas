package com.toin.piratesableseas.api.giants;

import com.toin.piratesableseas.giants.Giant;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.*;

/** Server side, on the game bus. */
public abstract class GiantEvent extends Event {
    private final Giant giant;
    private final ServerLevel level;
    protected GiantEvent(Giant giant,ServerLevel level) { this.giant=giant; this.level=level; }
    public Giant giant() { return giant; }
    /** Name of the species, as in /sableseas giant. */
    public String name() { return giant.kind.name(); }
    public ServerLevel level() { return level; }

    /** Before one enters the world, naturally or by command. */
    public static final class Spawning extends GiantEvent implements ICancellableEvent {
        public Spawning(Giant giant,ServerLevel level) { super(giant,level); }
    }
    /** It died and left its body afloat. */
    public static final class Felled extends GiantEvent {
        public Felled(Giant giant,ServerLevel level) { super(giant,level); }
    }
}
