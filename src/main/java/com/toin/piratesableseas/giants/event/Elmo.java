package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;

/**
 * Saint Elmo's fire: blue flames on the tips of the masts. A good sign. While they burn the crew works faster, nothing
 * strikes the ship, and whatever threatens it gets struck instead. The flame can be bottled by whoever climbs up there.
 */
final class Elmo extends SeaEvent {
    private final List<BlockPos> tips=new ArrayList<>();
    private ServerSubLevel ship;
    Elmo(ServerLevel level,ServerPlayer p) { super(level,p,2000); radius=70; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.ELMO; }
    @Override protected boolean begin() {
        ship=ship();
        if(ship==null) { var p=target(); var all=p==null?List.<ServerSubLevel>of():Ships.near(level,new AABB(p.position(),p.position()).inflate(30)); if(all.isEmpty()) return false; ship=all.get(0); }
        // The highest points, some way apart from each other.
        var top=new ArrayList<BlockPos>();
        for(int i=0;i<900;i++) { var c=Ships.crown(level,ship,dice); if(c!=null) top.add(c); }
        top.sort(Comparator.comparingInt(p->-p.getY()));
        for(var c:top) { if(tips.size()>=4) break; if(tips.stream().allMatch(o->Math.hypot(o.getX()-c.getX(),o.getZ()-c.getZ())>4)) tips.add(c); }
        if(tips.isEmpty()) return false;
        centre=Ships.centre(ship);
        say("santelmo.start");
        return true;
    }
    @Override protected void tick() {
        if(ship.isRemoved()) { stop(); return; }
        centre=Ships.centre(ship);
        for(int i=0;i<tips.size();i++) {
            var at=Ships.out(ship,tips.get(i),1.3);
            if((t+i*3)%8==0) {
                Fx.send(level,Fx.Kind.GLOW,at,Vec3.ZERO,2.6+dice.nextDouble()*1.2,0x7a8cff,14);
                Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,.8,0x6f9bff,16);
                Fx.send(level,Fx.Kind.SPARKS,at,new Vec3(0,1,0),.9,0xb8c8ff,18);
            }
            if((t+i*17)%70==0) GiantSounds.play(level,at,GiantSounds.HUM,2.2f,1.5f);
            if(tips.size()>1 && dice.nextInt(60)==0) { var to=Ships.out(ship,tips.get(dice.nextInt(tips.size())),1.3); if(to.distanceToSqr(at)>9) { Fx.send(level,Fx.Kind.BOLT,at,to.subtract(at),.25,0x9fb0ff,7); GiantSounds.play(level,at,GiantSounds.ZAP,1.6f,1.7f); } }
            // An empty bottle held up to it.
            if(t%30==0) for(var p:level.players()) if(p.position().distanceTo(at)<4.2) for(var hand:net.minecraft.world.InteractionHand.values()) if(p.getItemInHand(hand).is(Items.GLASS_BOTTLE)) {
                p.getItemInHand(hand).shrink(1);
                loot("santelmo",at,p.position().subtract(at).scale(.1),.02);
                GiantSounds.play(level,at,GiantSounds.CHIME,2,1.4f);
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.santelmo.bottle"),true);
                break;
            }
        }
        if(t%40==0) for(var p:level.players()) if(Ships.under(p)==ship) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,90,1,true,true));
            p.addEffect(new MobEffectInstance(MobEffects.LUCK,90,1,true,true));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,90,0,true,true));
            p.clearFire();
        }
        if(t%36!=0) return;
        var tip=Ships.out(ship,tips.get(dice.nextInt(tips.size())),1.3);
        LivingEntity foe=null;
        double d=34*34;
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(tip,tip).inflate(34),e->e instanceof Enemy && e.isAlive())) if(e.distanceToSqr(tip)<d) { d=e.distanceToSqr(tip); foe=e; }
        if(foe!=null) {
            Fx.send(level,Fx.Kind.BOLT,tip,foe.getBoundingBox().getCenter().subtract(tip),.5,0x9fb0ff,9);
            GiantSounds.play(level,foe.position(),GiantSounds.ZAP,3,1.2f);
            foe.hurt(level.damageSources().lightningBolt(),8);
            return;
        }
        for(var g:Giants.in(level)) if(g.kind.monster() && !g.carcass() && g.solid!=null) {
            int i=g.solid.nearest(tip.x,tip.y,tip.z,null);
            if(i<0) continue;
            var q=g.solid.middle(i);
            var at=new Vec3(q[0],q[1],q[2]);
            if(at.distanceTo(tip)>48) continue;
            Fx.send(level,Fx.Kind.BOLT,tip,at.subtract(tip),.7,0x9fb0ff,10);
            GiantSounds.play(level,at,GiantSounds.ZAP,4,1);
            Strike.hit(g,at,level.damageSources().lightningBolt(),7);
            return;
        }
    }
}
