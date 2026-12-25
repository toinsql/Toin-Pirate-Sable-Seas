package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.toin.calmaria.*;
import com.toin.calmaria.water.*;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.physics.impl.rapier.*;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stands between Sable and its physics engine: water stays here, and everything is timed. */
@Mixin(value=RapierPhysicsPipeline.class,remap=false)
public abstract class RapierPipelineMixin implements SeaPipeline {
    @Unique private static final String CALMARIA$RAPIER="Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;";
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LevelAccelerator accelerator;
    @Shadow @Final private RapierVoxelColliderBakery colliderBakery;
    @Shadow protected abstract long getSceneHandle();
    /** Null while the water still goes through the engine. */
    @Unique private WaterMirror calmaria$mirror;
    @Unique private SectionScan calmaria$scan;
    @Unique private WaterMirror.Engine calmaria$engine;

    @Override public WaterMirror calmaria$water() { return calmaria$mirror; }
    @Override public SectionScan calmaria$scan() { return calmaria$scan; }

    @Inject(method="init",at=@At("TAIL"))
    private void calmaria$open(Vector3dc gravity,double drag,CallbackInfo ci) {
        calmaria$mirror=Settings.lightWater()?new WaterMirror():null;
        calmaria$scan=new SectionScan(accelerator,colliderBakery);
        calmaria$engine=new NativeEngine(getSceneHandle());
    }

    // ------------------------------------------------------------ terrain and hulls
    @Unique private long calmaria$began;
    @Inject(method="handleChunkSectionAddition",at=@At("HEAD"),cancellable=true)
    private void calmaria$readSection(LevelChunkSection section,int x,int y,int z,boolean upload,CallbackInfo ci) {
        calmaria$began=System.nanoTime();
        if(calmaria$mirror==null || !Settings.lightTerrain() || SubLevelContainer.getContainer(level).getPlot(x,z)!=null) return;
        accelerator.clearCache();
        calmaria$scan.send(section,x,y,z,calmaria$mirror,calmaria$engine);
        Meter.add(Meter.Phase.SECTIONS,Meter.since(calmaria$began));
        ci.cancel();
    }
    @Inject(method="handleChunkSectionAddition",at=@At("RETURN"))
    private void calmaria$sectionRead(LevelChunkSection section,int x,int y,int z,boolean upload,CallbackInfo ci) { Meter.add(Meter.Phase.SECTIONS,Meter.since(calmaria$began)); }

    @WrapOperation(method="handleChunkSectionAddition",at=@At(value="INVOKE",target=CALMARIA$RAPIER+"addChunk(JIII[IZI)V"))
    private void calmaria$add(long scene,int x,int y,int z,int[] data,boolean global,int body,Operation<Void> original) {
        if(calmaria$mirror==null) original.call(scene,x,y,z,data,global,body);
        else if(global) calmaria$mirror.addWorld(calmaria$engine,x,y,z,data);
        else { original.call(scene,x,y,z,data,false,body); calmaria$mirror.addHull(body,x,y,z,data); }
    }
    @WrapOperation(method="handleChunkSectionRemoval",at=@At(value="INVOKE",target=CALMARIA$RAPIER+"removeChunk(JIIIZ)V"))
    private void calmaria$remove(long scene,int x,int y,int z,boolean global,Operation<Void> original) {
        long begin=System.nanoTime();
        if(calmaria$mirror==null || !global) original.call(scene,x,y,z,global);
        else calmaria$mirror.removeWorld(calmaria$engine,x,y,z);
        Meter.add(Meter.Phase.SECTIONS,Meter.since(begin));
    }
    @WrapOperation(method="handleBlockChange",at=@At(value="INVOKE",target=CALMARIA$RAPIER+"changeBlock(JIIII)V"))
    private void calmaria$change(long scene,int x,int y,int z,int packed,Operation<Void> original) {
        if(calmaria$mirror==null) { original.call(scene,x,y,z,packed); return; }
        var plot=SubLevelContainer.getContainer(level).getPlot(x>>4,z>>4);
        if(plot==null) { calmaria$mirror.changeWorld(calmaria$engine,x,y,z,packed); return; }
        original.call(scene,x,y,z,packed);
        if(plot.getSubLevel() instanceof ServerSubLevel ship) calmaria$mirror.changeHull(ship.getRuntimeId(),x,y,z,packed);
    }
    @Inject(method="remove(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;)V",at=@At("TAIL"))
    private void calmaria$gone(ServerSubLevel ship,CallbackInfo ci) { if(calmaria$mirror!=null) calmaria$mirror.removeHull(ship.getRuntimeId()); }

    // ------------------------------------------------------------ the tick
    @WrapOperation(method="prePhysicsTicks",at=@At(value="INVOKE",target=CALMARIA$RAPIER+"tick(JD)V"))
    private void calmaria$tick(long scene,double step,Operation<Void> original) {
        long begin=System.nanoTime();
        original.call(scene,step);
        Meter.add(Meter.Phase.NATIVE_TICK,Meter.since(begin));
        if(calmaria$mirror==null) return;
        begin=System.nanoTime();
        Tide.measure(level,(RapierPhysicsPipeline)(Object)this,calmaria$mirror);
        Meter.add(Meter.Phase.WATER,Meter.since(begin));
    }
    @WrapOperation(method="physicsTick",at=@At(value="INVOKE",target=CALMARIA$RAPIER+"step(JD)V"))
    private void calmaria$step(long scene,double step,Operation<Void> original) {
        long begin=System.nanoTime();
        if(calmaria$mirror!=null) {
            calmaria$mirror.apply((RapierPhysicsPipeline)(Object)this,step);
            Meter.add(Meter.Phase.WATER,Meter.since(begin));
            begin=System.nanoTime();
        }
        original.call(scene,step);
        Meter.add(Meter.Phase.NATIVE_STEP,Meter.since(begin));
    }
}
