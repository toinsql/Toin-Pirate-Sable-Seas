package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.giants.body.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Being solid. Bodies stop whatever moves against them and take along whatever stands on them. */
public final class Footing {
    private Footing() {}
    /** Client: how far the body under the player turned this tick, so that the camera can spread it over the frames. */
    public static float turned;
    /** Client: the piece under the local player, or -1. */
    public static int piece=-1;
    public static Giant under;
    private static Vec3 lift=Vec3.ZERO;
    /** Client: ticks in a row that the body has been shooting up under the player. */
    private static int rising;
    private static final double STEP=1.05;

    /** Whether this side is the one that moves the entity. Players move themselves, everything else belongs to the server. */
    private static boolean mine(Entity e) {
        if(e.noPhysics || e instanceof Giant) return false;
        if(e.level().isClientSide) return e.isControlledByLocalInstance() || e instanceof ItemEntity;
        return !(e instanceof Player) && !(e.getControllingPassenger() instanceof Player);
    }
    /** Adds the bodies to what an entity collides with. Called from Entity.collide. */
    public static List<VoxelShape> add(Entity e,Vec3 motion,List<VoxelShape> known) {
        var near=Giants.in(e.level());
        if(near.isEmpty() || !mine(e)) return known;
        var region=e.getBoundingBox().expandTowards(motion);
        double up=e.maxUpStep();
        List<VoxelShape> out=null;
        for(var g:near) {
            var s=g.solid;
            if(s==null || !g.firm(e) || !s.touches(region.minX,region.minY-.1,region.minZ,region.maxX,region.maxY+up,region.maxZ)) continue;
            if(out==null) out=new ArrayList<>(known);
            var list=out;
            var box=e.getBoundingBox();
            s.collect(region.minX,region.minY-.1,region.minZ,region.maxX,region.maxY+up,region.maxZ,(a,b,c,d,f,h)->{
                // A piece that already overlaps the entity would freeze it. Carrying takes care of those.
                if(a<box.maxX-1e-3 && d>box.minX+1e-3 && c<box.maxZ-1e-3 && h>box.minZ+1e-3 && b<box.maxY-1e-3 && f>box.minY+up) return;
                list.add(Shapes.create(new AABB(a,b,c,d,f,h)));
            });
        }
        return out==null?known:out;
    }
    /** Whether some body fills part of a box. Sneaking asks this before it steps over an edge. */
    public static boolean ground(Entity e,AABB box) {
        for(var g:Giants.in(e.level())) if(g.solid!=null && g.firm(e) && g.solid.solid(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ)>=0) return true;
        return false;
    }
    /** Piece under some feet, or -1. */
    public static int under(Shape s,AABB b) {
        var found=new int[]{-1};
        s.top(b.minX,b.minZ,b.maxX,b.maxZ,b.minY-.45,b.minY+.4,found);
        return found[0];
    }
    /** The server's word on who is riding. A player stands on the body their own game shows, a few ticks behind this one, so a deck that
     *  heaves with the swell is already somewhere else: this asks for more or less there. */
    static boolean aboard(Shape s,AABB b) {
        return s.top(b.minX-.3,b.minZ-.3,b.maxX+.3,b.maxZ+.3,b.minY-2.2,b.minY+1.6,null)>Double.NEGATIVE_INFINITY;
    }
    /** Standing on a whale isn't flying. */
    static void steady(ServerPlayer p) { if(p.connection!=null) ((Steady)p.connection).sableseas$steady(); p.fallDistance=0; }
    public interface Steady { void sableseas$steady(); }

    static void carry(Giant g,Shape from,Shape to) {
        var level=g.level();
        if(level.isClientSide) {
            var p=GiantHooks.me.get();
            if(p!=null) {
                if(p.getVehicle()!=null) { if(p.getVehicle().isControlledByLocalInstance()) take(g,from,to,p.getVehicle()); }
                else if(!p.isSpectator() && !p.getAbilities().flying) take(g,from,to,p);
            }
            return;
        }
        if(g.crowd<=0 && g.tickCount%8!=0) return;
        int n=0;
        for(var e:level.getEntities(g,new AABB(from.minX,from.minY,from.minZ,from.maxX,from.maxY+1,from.maxZ).inflate(.5),Footing::mine)) {
            if(e.isPassenger()) continue;
            n++;
            take(g,from,to,e);
        }
        g.crowd=n;
    }
    private static void take(Giant g,Shape from,Shape to,Entity e) {
        boolean me=GiantHooks.me.get()==e;
        var b=e.getBoundingBox();
        if(!from.touches(b.minX,b.minY-1,b.minZ,b.maxX,b.maxY+1,b.maxZ) && !to.touches(b.minX,b.minY-1,b.minZ,b.maxX,b.maxY+1,b.maxZ)) {
            if(me && under==g) { under=null; piece=-1; }
            return;
        }
        if(!g.firm(e)) return;
        // Water carries people off a back that dives or climbs, where gravity would have kept them on it. Until they jump or get hit, their
        // feet stay with the body.
        boolean held=me && under==g && e.isInWater() && e.getDeltaMovement().y<.32 && !GiantHooks.leaping.getAsBoolean();
        boolean stood=me && under==g;
        int at=!held && e.getDeltaMovement().y>.12?-1:under(from,b);
        if(at<0 && held) {
            var found=new int[]{-1};
            from.top(b.minX,b.minZ,b.maxX,b.maxZ,b.minY-1.2,b.minY+.6,found);
            at=found[0];
        }
        if(at>=0 && Ships.holds(e)) at=-1;
        if(at>=0) {
            Ships.release(e);
            var q=from.carry(to,at,e.getX(),e.getY(),e.getZ());
            var d=new Vec3(q[0]-e.getX(),q[1]-e.getY(),q[2]-e.getZ());
            // Faster than that and it slips away from under the feet. What counts is the limb against the trunk: a late packet moves the
            // whole body several blocks at once, and nobody should fall off for that.
            var r=from.carry(to,0,e.getX(),e.getY(),e.getZ());
            double fx=q[0]-r[0],fy=q[1]-r[1],fz=q[2]-r[2];
            if(d.lengthSqr()<9 || me && under==g && d.lengthSqr()<144 && fx*fx+fy*fy+fz*fz<6) {
                // A body that stops dead throws off whoever isn't holding on. A single hop is only a late packet, not a breach.
                if(me && under==g && !e.isShiftKeyDown() && rising>=3 && lift.y>.42 && lift.y-d.y>.3) {
                    e.setDeltaMovement(e.getDeltaMovement().add(lift));
                    under=null; piece=-1; lift=Vec3.ZERO; rising=0;
                    e.setOnGround(false);
                    return;
                }
                double y=q[1],half=e.getBbWidth()/2;
                double top=to.top(q[0]-half,q[2]-half,q[0]+half,q[2]+half,y-(held?1.6:1.2),y+STEP,null);
                if(top>y || top>y-.5 && e.onGround() || held && top>y-1.6) y=top;
                if(room(e,q[0]-e.getX(),y-e.getY(),q[2]-e.getZ())) {
                    e.setPos(q[0],y,q[2]);
                    e.fallDistance=0;
                    // Standing still, the current doesn't wash anyone off either.
                    double grip=held && !GiantHooks.moving.getAsBoolean()?.3:1;
                    if(held || e.getDeltaMovement().y<0) e.setDeltaMovement(e.getDeltaMovement().multiply(grip,0,grip));
                    if(top>Double.NEGATIVE_INFINITY) e.setOnGround(true);
                    if(me) { turned+=(float)q[3]; e.setYRot(e.getYRot()+(float)q[3]); }
                    else e.setYRot(e.getYRot()+(float)q[3]);
                }
                // Nobody is thrown harder than a good jump off a breaching whale.
                if(me) { rising=under==g && d.y>.35?rising+1:0; lift=d.lengthSqr()>1.2?d.scale(1.1/d.length()):d; under=g; piece=at; }
            }
        } else if(me && under==g) { under=null; piece=-1; }
        clear(to,e,at>=0 || stood);
    }
    private static boolean room(Entity e,double dx,double dy,double dz) {
        var box=e.getBoundingBox().move(dx,dy,dz).deflate(.02);
        return !e.level().getBlockCollisions(e,box).iterator().hasNext();
    }
    /** Something swept over the entity: out it goes, by the nearest side. Whoever has their feet on the body only steps up a step or gets
     *  shouldered aside: a low beam in a cabin is no reason to end up on the roof. */
    private static void clear(Shape s,Entity e,boolean standing) {
        var b=e.getBoundingBox().deflate(.05,.02,.05);
        int in=s.solid(b.minX,b.minY+.3,b.minZ,b.maxX,b.maxY,b.maxZ);
        if(in<0) return;
        if(standing && s.solid(b.minX,b.minY+.3,b.minZ,b.maxX,b.minY+b.getYsize()*.7,b.maxZ)<0) return;
        double top=s.top(b.minX,b.minZ,b.maxX,b.maxZ,b.minY,b.minY+(standing?1.3:2.2),null);
        if(top>b.minY && s.solid(b.minX,top+.05,b.minZ,b.maxX,top+b.getYsize(),b.maxZ)<0 && room(e,0,top-e.getY(),0)) {
            e.setPos(e.getX(),top,e.getZ());
            e.fallDistance=0;
            return;
        }
        var q=s.middle(in);
        double dx=e.getX()-q[0],dy=standing?0:(b.minY+b.maxY)*.5-q[1],dz=e.getZ()-q[2],l=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(l<1e-3) { dx=1; l=1; }
        double k=.45/l;
        if(room(e,dx*k,dy*k,dz*k)) e.setPos(e.getX()+dx*k,e.getY()+dy*k,e.getZ()+dz*k);
        e.setDeltaMovement(e.getDeltaMovement().scale(.6).add(dx*k*.3,dy*k*.3,dz*k*.3));
    }
}
