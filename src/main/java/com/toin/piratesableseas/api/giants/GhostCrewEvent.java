package com.toin.piratesableseas.api.giants;

import com.toin.piratesableseas.giants.event.GhostCrew;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.*;

/**
 * The ghost ship is about to bring its crew. The pool can be changed freely: clear it to use only your own mobs.
 * Cancel it for an empty ship. Server side, on the game bus.
 */
public final class GhostCrewEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final Entity ship;
    private final List<GhostCrew.Entry> pool;
    private int count;
    public GhostCrewEvent(ServerLevel level,Entity ship,List<GhostCrew.Entry> pool,int count) { this.level=level; this.ship=ship; this.pool=pool; this.count=count; }
    public ServerLevel level() { return level; }
    public Entity ship() { return ship; }
    /** Mutable. */
    public List<GhostCrew.Entry> pool() { return pool; }
    public int count() { return count; }
    public void count(int count) { this.count=count; }
}
