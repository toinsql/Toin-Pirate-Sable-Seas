package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.toin.calmaria.*;
import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.*;
import dev.ryanhcode.sable.physics.config.PhysicsConfigData;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.*;

@Mixin(value=SubLevelPhysicsSystem.class,remap=false)
public abstract class PhysicsSystemMixin {
    @Shadow @Final private PhysicsPipeline pipeline;
    @Shadow @Final private ServerLevel level;
    @Shadow private boolean paused;
    @Shadow @Final private PhysicsConfigData config;

    @WrapMethod(method="tick")
    private void calmaria$tick(SubLevelContainer container,Operation<Void> original) {
        long begin=System.nanoTime();
        if(!paused && container instanceof ServerSubLevelContainer ships) RestKeeper.of(level).tick(ships,pipeline);
        Meter.add(Meter.Phase.REST,Meter.since(begin));
        int steps=config.substepsPerTick;
        if(steps>1 && Relief.on(level.getServer())) config.substepsPerTick=1;
        try { original.call(container); } finally { if(steps>1) config.substepsPerTick=steps; }
        Meter.add(Meter.Phase.PHYSICS,Meter.since(begin));
    }
    /** A furnace that lights up weighs what it weighed before. A plank that goes does not. */
    @WrapMethod(method="handleBlockChange")
    private void calmaria$block(SectionPos section,LevelChunkSection chunk,int x,int y,int z,BlockState before,BlockState after,Operation<Void> original) {
        boolean soft=RestKeeper.changed(level,section,x,y,z,before,after);
        original.call(section,chunk,x,y,z,before,after);
        if(soft) RestKeeper.settled();
    }
}
