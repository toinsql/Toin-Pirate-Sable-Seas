package com.toin.calmaria.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.toin.calmaria.*;
import com.toin.calmaria.rest.RestKeeper;
import com.toin.calmaria.water.*;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.*;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.physics.impl.rapier.*;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.joml.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Stands between Sable and its physics engine: water stays here, and everything is timed. */
@Mixin(value=RapierPhysicsPipeline.class,remap=false)
public abstract class RapierPipelineMixin implements SeaPipeline {
    @Unique private static final String CALMARIA$RAPIER="Ldev/ryanhcode/sable/physics/impl/rapier/Rapier3D;";
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private LevelAccelerator accelerator;
    @Shadow @Final private RapierVoxelColliderBakery colliderBakery;
    @Shadow protected abstract long getSceneHandle();
    /** Bodies that the engine has already let go of. */
    @Unique private final IntOpenHashSet calmaria$left=new IntOpenHashSet();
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
    @Inject(method="add(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/companion/math/Pose3dc;)V",at=@At("HEAD"))
    private void calmaria$come(ServerSubLevel ship,Pose3dc pose,CallbackInfo ci) { calmaria$left.remove(ship.getRuntimeId()); }
    @Inject(method="remove(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;)V",at=@At("TAIL"))
    private void calmaria$gone(ServerSubLevel ship,CallbackInfo ci) { calmaria$left.add(ship.getRuntimeId()); if(calmaria$mirror!=null) calmaria$mirror.removeHull(ship.getRuntimeId()); RestKeeper.gone(ship); }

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

    // ------------------------------------------------------------ ships at rest
    @Inject(method="readPose",at=@At("HEAD"),cancellable=true)
    private void calmaria$pose(ServerSubLevel ship,Pose3d dest,CallbackInfoReturnable<Pose3d> cir) {
        var pose=RestKeeper.pose(ship);
        // The engine takes the whole server down when it is asked for a body that it no longer has.
        if(pose==null && calmaria$left.contains(ship.getRuntimeId())) { CalmariaMod.LOG.warn("O Sable perguntou onde está um navio que já saiu do motor: {}",ship); pose=ship.logicalPose(); }
        if(pose==null) return;
        dest.position().set(pose.position());
        dest.orientation().set(pose.orientation());
        cir.setReturnValue(dest);
    }
    @Inject(method="getLinearVelocity",at=@At("HEAD"),cancellable=true)
    private void calmaria$speed(PhysicsPipelineBody body,Vector3d dest,CallbackInfoReturnable<Vector3d> cir) { var v=RestKeeper.speed(body); if(v!=null) cir.setReturnValue(dest.set(v)); }
    @Inject(method="getAngularVelocity",at=@At("HEAD"),cancellable=true)
    private void calmaria$spin(PhysicsPipelineBody body,Vector3d dest,CallbackInfoReturnable<Vector3d> cir) { var v=RestKeeper.spin(body); if(v!=null) cir.setReturnValue(dest.set(v)); }

    @Inject(method="applyImpulse",at=@At("HEAD"),cancellable=true)
    private void calmaria$hit(PhysicsPipelineBody body,Vector3dc at,Vector3dc force,CallbackInfo ci) {
        if(RestKeeper.swallows(body,force.length()*body.getMassTracker().getInverseMass())) ci.cancel();
    }
    @Inject(method="applyLinearAndAngularImpulse",at=@At("HEAD"),cancellable=true)
    private void calmaria$push(PhysicsPipelineBody body,Vector3dc force,Vector3dc torque,boolean wake,CallbackInfo ci) {
        if(RestKeeper.swallows(body,(force.length()+torque.length()/4)*body.getMassTracker().getInverseMass())) ci.cancel();
    }
    @Inject(method="addLinearAndAngularVelocity",at=@At("HEAD"),cancellable=true)
    private void calmaria$kick(PhysicsPipelineBody body,Vector3dc v,Vector3dc w,CallbackInfo ci) { if(RestKeeper.swallows(body,v.length()+2*w.length())) ci.cancel(); }
    @Inject(method="teleport",at=@At("HEAD"))
    private void calmaria$move(PhysicsPipelineBody body,Vector3dc to,Quaterniondc turn,CallbackInfo ci) { RestKeeper.disturb(body,"teleporte"); }
    @Inject(method="wakeUp",at=@At("HEAD"),cancellable=true)
    private void calmaria$wake(PhysicsPipelineBody body,CallbackInfo ci) { if(RestKeeper.sleepsOn(body)) ci.cancel(); }
    @WrapMethod(method="addConstraint")
    private PhysicsConstraintHandle calmaria$join(PhysicsPipelineBody a,PhysicsPipelineBody b,PhysicsConstraintConfiguration<?> how,Operation<PhysicsConstraintHandle> original) {
        if(a!=null) RestKeeper.disturb(a,"junta nova");
        if(b!=null) RestKeeper.disturb(b,"junta nova");
        var handle=original.call(a,b,how);
        RestKeeper.joined(level,a,b,handle);
        return handle;
    }
}
