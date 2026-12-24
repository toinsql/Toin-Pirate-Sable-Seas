package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.giants.body.Shape;
import com.toin.piratesableseas.mixin.GiantProjectileInvoker;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Finds the exact place of the body that a sword, a ball or a blast reached. */
public final class Strike {
    public record Found(int hunk,Vec3 at) {}
    /** The hit being delivered, while a projectile hands its damage over. */
    private static Found now;
    private Strike() {}

    public static Found ray(Giant g,Vec3 from,Vec3 to) {
        var s=g.solid;
        if(s==null) return null;
        var h=s.ray(from.x,from.y,from.z,to.x,to.y,to.z);
        return h==null?null:new Found(h.hunk,new Vec3(h.x,h.y,h.z));
    }
    static Found look(Giant g,Player p,double reach) {
        var eye=p.getEyePosition();
        return ray(g,eye,eye.add(p.getLookAngle().scale(reach)));
    }
    static Found find(Giant g,DamageSource by) {
        if(now!=null) return now;
        Shape s=g.solid;
        Entity how=by.getDirectEntity();
        if(how instanceof Player p) {
            var hit=look(g,p,8);
            if(hit!=null) return hit;
            var near=p.getEyePosition().add(p.getLookAngle().scale(2.5));
            return near(s,near);
        }
        Vec3 at=how!=null?how.getBoundingBox().getCenter():by.getSourcePosition();
        return near(s,at==null?g.getBoundingBox().getCenter():at);
    }
    private static Found near(Shape s,Vec3 at) {
        int i=s.nearest(at.x,at.y,at.z,null);
        if(i<0) return null;
        var q=s.middle(i);
        var d=at.subtract(q[0],q[1],q[2]);
        double l=d.length();
        return new Found(i,l<s.reach(i)?at:new Vec3(q[0],q[1],q[2]).add(d.scale(s.reach(i)*.8/l)));
    }
    /** The nearest body on the way, for the crosshair. */
    public static Map.Entry<Giant,Found> first(Level level,Vec3 from,Vec3 to) {
        Map.Entry<Giant,Found> best=null;
        double d=Double.MAX_VALUE;
        for(var g:Giants.in(level)) {
            var hit=ray(g,from,to);
            if(hit==null || hit.at.distanceToSqr(from)>=d) continue;
            d=hit.at.distanceToSqr(from);
            best=Map.entry(g,hit);
        }
        return best;
    }

    /** Projectiles never see the body in the world's own search, so they are met on the way. */
    static void flight(EntityTickEvent.Pre event) {
        if(!(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level)) return;
        if(shot instanceof FishingHook || shot.noPhysics || Giants.in(level).isEmpty() || shot.isRemoved()) return;
        var from=shot.position();
        var way=shot.getDeltaMovement();
        if(way.lengthSqr()<1e-4) return;
        var to=from.add(way);
        var hit=first(level,from,to);
        if(hit==null || hit.getKey()==shot.getOwner()) return;
        var wall=level.clip(new net.minecraft.world.level.ClipContext(from,to,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,shot));
        if(wall.getType()!=HitResult.Type.MISS && wall.getLocation().distanceToSqr(from)<hit.getValue().at.distanceToSqr(from)) return;
        if(cannon(shot)) { round(level,shot,hit.getKey(),hit.getValue()); event.setCanceled(true); return; }
        now=hit.getValue();
        try { ((GiantProjectileInvoker)shot).sableseas$onHit(new EntityHitResult(hit.getKey(),now.at)); }
        finally { now=null; }
        if(shot.isRemoved()) event.setCanceled(true);
        else if(shot instanceof AbstractArrow) event.setCanceled(true);
    }
    private static boolean cannon(Entity e) { return e.getClass().getName().startsWith("rbasamoyai.createbigcannons"); }
    /** Rounds of Create Big Cannons trace their own way. Their weight and their fuse still count. */
    private static void round(ServerLevel level,Projectile shot,Giant g,Found hit) {
        var tag=shot.saveWithoutId(new CompoundTag());
        double damage=Math.max(tag.getFloat("Damage"),8),mass=tag.getFloat("ProjectileMass");
        boolean fused=false;
        for(Class<?> c=shot.getClass();c!=null;c=c.getSuperclass()) fused|=c.getSimpleName().startsWith("Fuzed");
        var by=g.damageSources().thrown(shot,shot.getOwner());
        now=hit;
        try { g.struck(hit.hunk,hit.at,by,(float)(damage*.55+mass*2)); }
        finally { now=null; }
        g.battered(hit,shot.getDeltaMovement(),mass);
        if(fused && tag.contains("Fuze") && !tag.getCompound("Fuze").isEmpty())
            level.explode(shot,hit.at.x,hit.at.y,hit.at.z,4,Level.ExplosionInteraction.NONE);
        Fx.send(level,Fx.Kind.DEBRIS,hit.at,shot.getDeltaMovement().normalize().scale(-1),1.6,0xcbb79a,24);
        shot.discard();
    }
    static void blast(ExplosionEvent.Detonate event) {
        if(!(event.getLevel() instanceof ServerLevel level)) return;
        event.getAffectedEntities().removeIf(e->e instanceof Giant);
        var near=Giants.in(level);
        if(near.isEmpty()) return;
        var ex=event.getExplosion();
        double wide=ex.radius()*2;
        var c=ex.center();
        for(var g:near) {
            if(g.solid==null || !g.solid.touches(c.x-wide,c.y-wide,c.z-wide,c.x+wide,c.y+wide,c.z+wide) || ex.getDirectSourceEntity()==g) continue;
            var gap=new double[1];
            int i=g.solid.nearest(c.x,c.y,c.z,gap);
            if(i<0 || gap[0]>wide) continue;
            double k=1-gap[0]/wide;
            now=near(g.solid,c);
            try {
                g.struck(i,now.at,level.damageSources().explosion(ex),(float)((k*k+k)*3.5*wide+1));
                g.blasted(c,ex.radius());
            } finally { now=null; }
        }
    }
    /** Damage from something that isn't a swing: a shock, a whirlpool, lightning. */
    public static boolean hit(Giant g,Vec3 at,DamageSource by,float amount) {
        if(g.solid==null) return false;
        now=near(g.solid,at);
        if(now==null) return false;
        try { return g.struck(now.hunk,now.at,by,amount); }
        finally { now=null; }
    }
    public static boolean blunt(DamageSource by) { return by.is(DamageTypeTags.IS_EXPLOSION) || by.getDirectEntity()!=null && cannon(by.getDirectEntity()); }
}
