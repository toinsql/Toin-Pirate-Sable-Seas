package com.toin.piratesableseas.api.crew;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.*;

/** What thieves are up to, whatever robbery system is in charge. Posted on the NeoForge bus, on the server thread. */
public abstract class HeistEvent extends Event {
    private final Robbery.Heist heist;
    protected HeistEvent(Robbery.Heist heist) { this.heist=heist; }
    public Robbery.Heist heist() { return heist; }

    /** They lie alongside and are about to leap. Cancel to send them away. */
    public static final class Start extends HeistEvent implements ICancellableEvent {
        public Start(Robbery.Heist heist) { super(heist); }
    }
    /** Something is leaving its place. Change the list, or cancel to put everything back. */
    public static final class Take extends HeistEvent implements ICancellableEvent {
        private final Mob thief;
        private final BlockPos pos;
        private final List<ItemStack> loot;
        public Take(Robbery.Heist heist,Mob thief,BlockPos pos,List<ItemStack> loot) { super(heist); this.thief=thief; this.pos=pos; this.loot=loot; }
        public Mob thief() { return thief; }
        public BlockPos pos() { return pos; }
        public List<ItemStack> loot() { return loot; }
    }
    public static final class End extends HeistEvent {
        private final boolean clean;
        public End(Robbery.Heist heist,boolean clean) { super(heist); this.clean=clean; }
        /** False when somebody chased them off. */
        public boolean clean() { return clean; }
    }
}
