package com.toin.calmaria.client;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;

/** Lets the machines on ships that nobody looks at from near skip most of their turns on this client. */
public final class Idle {
    private static final double NEAR=24,FAR=64;
    private static LongOpenHashSet still=new LongOpenHashSet();
    private static Level owner;

    static void tick() {
        var mc=Minecraft.getInstance();
        var next=new LongOpenHashSet();
        owner=mc.level;
        if(owner!=null && mc.player!=null && Looks.machines() && mc.gameRenderer.getMainCamera().isInitialized()) {
            var eye=mc.gameRenderer.getMainCamera().getPosition();
            var view=mc.levelRenderer.getFrustum();
            var own=Sable.HELPER.getTrackingOrVehicleSubLevel(mc.player);
            for(var s:SubLevelContainer.getContainer(mc.level).getAllSubLevels()) {
                if(!(s instanceof ClientSubLevel ship) || ship==own || ship.getPlot()==null) continue;
                var b=ship.boundingBox();
                var box=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());
                double far=Math.sqrt(box.distanceToSqr(eye));
                if(far<NEAR) continue;
                int every=view!=null && box.getXsize()>0 && !view.isVisible(box.inflate(4))?5:far>FAR?2:1;
                // Ships take turns, so that a fleet never moves all its machines in the same tick.
                if(every==1 || Math.floorMod(owner.getGameTime()+ship.getUniqueId().hashCode(),every)==0) continue;
                var plot=ship.getPlot().getBoundingBox();
                if(plot==null) continue;
                for(int x=plot.minX()>>4;x<=plot.maxX()>>4;x++) for(int z=plot.minZ()>>4;z<=plot.maxZ()>>4;z++) next.add(ChunkPos.asLong(x,z));
            }
        }
        still=next;
    }
    public static boolean skips(Level level,BlockPos at) { return level==owner && !still.isEmpty() && still.contains(ChunkPos.asLong(at.getX()>>4,at.getZ()>>4)); }
    private Idle() {}
}
