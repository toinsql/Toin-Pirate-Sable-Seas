package com.toin.piratesableseas.giants;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;

/** The logbook: one page per creature, event and secret, kept in the game's own advancements. */
public final class Feats {
    private Feats() {}
    public static void give(ServerPlayer p,String name) {
        var holder=p.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("sableseas_giants",name));
        if(holder!=null) p.getAdvancements().award(holder,"done");
    }
    /** Everybody who was there. */
    public static void near(ServerLevel level,Vec3 at,double range,String name) {
        for(var p:level.players()) if(!p.isSpectator() && p.position().distanceToSqr(at)<range*range) give(p,name);
    }
}
