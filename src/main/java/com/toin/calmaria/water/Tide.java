package com.toin.calmaria.water;

import com.toin.calmaria.Settings;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;

/** Runs the water of one world, and decides how often a ship that nobody is near works out which blocks are wet. */
public final class Tide {
    public static void measure(ServerLevel level,PhysicsPipeline pipeline,WaterMirror mirror) {
        var container=SubLevelContainer.getContainer(level);
        if(container==null) return;
        int far=Settings.farDistance(),pace=Settings.farPace();
        mirror.measure(pipeline,container.getAllSubLevels(),level.getGameTime(),com.toin.calmaria.rest.RestKeeper::asleep,ship->far>0 && pace>1 && !near(level,ship,far)?pace:1);
    }
    /** Whether a player is within so many blocks of the ship's hull. */
    public static boolean near(ServerLevel level,ServerSubLevel ship,double distance) {
        var b=ship.boundingBox();
        for(var player:level.players()) {
            if(player.isSpectator()) continue;
            double x=Math.max(Math.max(b.minX()-player.getX(),player.getX()-b.maxX()),0),y=Math.max(Math.max(b.minY()-player.getY(),player.getY()-b.maxY()),0),z=Math.max(Math.max(b.minZ()-player.getZ(),player.getZ()-b.maxZ()),0);
            if(x*x+y*y+z*z<distance*distance) return true;
        }
        return false;
    }
    private Tide() {}
}
