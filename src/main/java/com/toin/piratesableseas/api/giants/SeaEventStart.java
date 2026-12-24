package com.toin.piratesableseas.api.giants;

import net.minecraft.server.level.*;
import net.neoforged.bus.api.*;

/** Something is about to happen at sea, by itself or by command. Cancel it and it doesn't. Server side, on the game bus. */
public final class SeaEventStart extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final String name;
    private final boolean natural;
    public SeaEventStart(ServerLevel level,ServerPlayer player,String name,boolean natural) { this.level=level; this.player=player; this.name=name; this.natural=natural; }
    public ServerLevel level() { return level; }
    /** The one it happens around. */
    public ServerPlayer player() { return player; }
    /** As in /sableseas event. */
    public String name() { return name; }
    public boolean natural() { return natural; }
}
