package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.Arrays;

/** Relative guides survive Sable assembly. The winch owns the route and the drum state. */
final class RunningRigging {
    static final int MAX_GUIDES=6;
    static final BlockPos[] DIRECT=new BlockPos[0];
    BlockPos[] guides=DIRECT;
    final LinePhysics line=new LinePhysics();
    int arm=1;
    boolean sheet;
    int trim=2;

    void save(CompoundTag t) {
        t.putLongArray("Fairleads",Arrays.stream(guides).mapToLong(BlockPos::asLong).toArray());
        t.putDouble("Paid",line.paid);
        t.putFloat("Tension",(float)line.tension);
        t.putInt("Strain",line.overload);
        t.putInt("Arm",arm);
        t.putBoolean("Clew",sheet);
        t.putInt("Haul",trim);
    }

    void load(CompoundTag t) {
        long[] route=t.getLongArray("Fairleads");
        guides=route.length>MAX_GUIDES ? DIRECT : Arrays.stream(route).mapToObj(BlockPos::of)
                .filter(RunningRigging::validOffset).distinct().toArray(BlockPos[]::new);
        double paid=t.getDouble("Paid");
        line.paid=Double.isFinite(paid) ? Math.clamp(paid,0,700) : 0;
        line.tension=Math.clamp(t.getFloat("Tension"),0f,10f);
        line.overload=Math.clamp(t.getInt("Strain"),0,40);
        arm=t.getInt("Arm")==-1?-1:1;
        sheet=t.getBoolean("Clew");
        trim=t.contains("Haul")?Math.clamp(t.getInt("Haul"),0,4):2;
    }

    static boolean validOffset(BlockPos v) { return !v.equals(BlockPos.ZERO) && v.closerThan(BlockPos.ZERO,49); }

    static boolean sameShip(Level l,BlockPos a,BlockPos b) {
        return Sable.HELPER.getContaining(l,a)==Sable.HELPER.getContaining(l,b);
    }

    boolean loaded(RigEntity w) {
        if (w.offset==null || !w.getLevel().hasChunkAt(w.getBlockPos().offset(w.offset))) return false;
        for (var v:guides) if (!w.getLevel().hasChunkAt(w.getBlockPos().offset(v))) return false;
        return true;
    }

    boolean intact(RigEntity w) {
        var level=w.getLevel();
        for (var v:guides) {
            var pos=w.getBlockPos().offset(v);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(Rig.PULLEY.block.get())
                    || !sameShip(level,w.getBlockPos(),pos) || !(level.getBlockEntity(pos) instanceof RigEntity guide)
                    || guide.damage>=4) return false;
        }
        return true;
    }

    static Vec3 attachment(RigEntity w,RigEntity end,double degrees) {
        double angle=Math.toRadians(end.facing().toYRot()+degrees);
        if (end.kind==Rig.MAST_BAND) return Vec3.atLowerCornerOf(w.offset);
        if (end.foreAft() && w.kind==Rig.CLEAT) {
            // The sheet of a fore-and-aft sail holds the end of its boom, or the free corner of the canvas.
            var v=end.kindOfSail().point(end.width,end.height,end.rake,degrees,end.opening/60.,1,1,new org.joml.Vector3d());
            return tip(w,v.x,v.y-.12,v.z,Math.toRadians(end.facing().toYRot()));
        }
        double radius=w.kind==Rig.CLEAT ? end.width*.5*w.rigging.arm : 0;
        if (w.rigging.sheet) {
            double span=SailingMath.span(end.cut,1,end.profile);
            double offset=SailingMath.offset(end.cut,1,end.profile)*end.width;
            return tip(w,radius*span+offset,-.34-(end.height-.27)*end.opening/60.,.41,angle);
        }
        return Vec3.atLowerCornerOf(w.offset).add(radius*Math.cos(angle),0,radius*Math.sin(angle));
    }

    static Vec3 tip(RigEntity w,double x,double y,double z,double angle) {
        return Vec3.atLowerCornerOf(w.offset).add(x*Math.cos(angle)-z*Math.sin(angle),y,
                x*Math.sin(angle)+z*Math.cos(angle));
    }

    static Vec3 start(RigEntity w) { return w.kind==Rig.CLEAT ? new Vec3(0,-.23,0) : Vec3.ZERO; }

    static Vec3 swing(BlockPos radius,double angle) {
        double a=Math.toRadians(angle),c=Math.cos(a)-1,s=Math.sin(a);
        return new Vec3(radius.getX()*c-radius.getZ()*s,0,radius.getX()*s+radius.getZ()*c);
    }

    static Vec3 guide(RigEntity w,BlockPos v) {
        var base=Vec3.atLowerCornerOf(v);
        var pos=w.getBlockPos().offset(v);
        if (!(w.getLevel().getBlockEntity(pos) instanceof RigEntity pulley)) return base;
        var pivot=pulley.guidePivot();
        return pivot==null?base:base.add(swing(pos.subtract(pivot.getBlockPos()),pivot.angle));
    }

    double distance(RigEntity w,RigEntity end) {
        Vec3 a=start(w);
        double run=0;
        for(var v:guides) {
            var b=guide(w,v);
            run+=a.distanceTo(b);
            a=b;
        }
        return run+a.distanceTo(attachment(w,end,end.angle));
    }

    void release(RigEntity w,boolean snap) {
        var end=SheetTool.anchor(w);
        if (end!=null && w.kind==Rig.SAIL_WINCH) {
            end.target=end.opening;
            end.sync();
        }
        lastOpening=-1;
        w.offset=null;
        w.signal=0;
        guides=DIRECT;
        line.reset();
        sheet=false;
        trim=2;
        w.sync();
        RigSounds.play(w,snap ? SoundEvents.LEASH_KNOT_BREAK : SoundEvents.SHEEP_SHEAR,.8f,.75f);
    }

    private int lastOpening=-1;
    private long nextDrum;
    void tick(RigEntity w) {
        if (!loaded(w)) return;
        var end=SheetTool.endpoint(w);
        if (end==null || w.damage>=4) { release(w,true); return; }
        long now=w.getLevel().getGameTime();
        if(w.kind==Rig.SAIL_WINCH && end.hasSail && lastOpening>=0 && end.opening!=lastOpening
                && end.damage<4 && now>=nextDrum) {
            RigSounds.play(w,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.31f,
                    end.opening>lastOpening?1.18f:.91f);
            nextDrum=now+12;
        }
        lastOpening=end.opening;
        double run=distance(w,end);
        double load=Math.abs(end.pressure)*end.area()/840;
        if (end.kind==Rig.MAST_BAND) {
            load=.32+end.shroudLoad;
            var side=end.facing().getClockWise();
            int lateral=w.offset.getX()*side.getStepX()+w.offset.getZ()*side.getStepZ();
            int along=w.offset.getX()*end.facing().getStepX()+w.offset.getZ()*end.facing().getStepZ();
            if (w.offset.getY()>=2 && Math.abs(lateral)>=2) end.supportMask|=lateral>0?1:2;
            if (w.offset.getY()>=2 && Math.abs(along)>=3) end.supportMask|=along>0?4:8;
        }
        if (end.opening!=end.target) load+=.18;
        double previous=line.tension;
        boolean snap=line.tick(run,load+(sheet?.12*trim:0),sheet?.22:.075,1.55-w.damage*.18);
        if (snap) { release(w,true); return; }
        if (sheet) {
            double force=Math.min(1,.15+.18*trim+.15*line.tension);
            // The final leg, not the drum, determines the direction of pull at the clew.
            Vec3 lead=guides.length==0?start(w):guide(w,guides[guides.length-1]);
            Vec3 delta=lead.subtract(attachment(w,end,end.angle)).normalize();
            int packed=SailingMath.lead(delta.x,delta.y,delta.z,Math.toRadians(end.facing().toYRot()+end.angle));
            if (arm<0 && force>end.portForce) {
                end.portForce=force;
                end.nextPortLead=packed;
            } else if (arm>0 && force>end.starboardForce) {
                end.starboardForce=force;
                end.nextStarboardLead=packed;
            }
        }
        if (w.getLevel().getGameTime()%5==0 && (Math.abs(w.sentTension-line.tension)>.04
                || Math.abs(w.sentLength-line.paid)>.025)) {
            w.sentTension=line.tension;
            w.sentLength=line.paid;
            w.sync();
        }
        if (previous<1 && line.tension>=1)
            RigSounds.play(w,SoundEvents.CROSSBOW_LOADING_START.value(),.6f,.55f);
    }
}
