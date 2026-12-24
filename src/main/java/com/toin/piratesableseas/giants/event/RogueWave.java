package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.ocean.SeaSwell;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;

/** One wave that doesn't belong to the others. It is real water: point the bow at it and climb, or it takes you on the side. */
final class RogueWave extends SeaEvent {
    private static final double FAST=.82,HIGH=15,LONG=24,WIDE=150;
    private double off=210;
    private Vec3 from;
    private long born;
    private final Set<UUID> hit=new HashSet<>();
    RogueWave(ServerLevel level,ServerPlayer p) { super(level,p,620); radius=190; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.WAVE; }
    @Override protected boolean begin() {
        double a=dice.nextDouble()*Math.PI*2;
        way=new Vec3(Math.cos(a),0,Math.sin(a));
        from=centre.subtract(way.scale(off));
        born=level.getGameTime()+20;
        SwellCue.send(level,new SeaSwell.Swell(900_000+id,SeaSwell.Shape.WALL,from.x,from.z,way.x*FAST,way.z*FAST,HIGH,LONG,WIDE,born,590));
        // Before it, the sea goes down a little.
        SwellCue.send(level,new SeaSwell.Swell(910_000+id,SeaSwell.Shape.WALL,from.x+way.x*46,from.z+way.z*46,way.x*FAST,way.z*FAST,-2.6,20,WIDE*.9,born,590));
        for(var p:crowd()) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.onda.start",wind()),false);
        return true;
    }
    private net.minecraft.network.chat.Component wind() {
        double a=(Math.toDegrees(Math.atan2(way.x,-way.z))+360)%360;
        // Where it comes from, as sailors say it.
        var d=new String[]{"s","sw","w","nw","n","ne","e","se"}[(int)Math.round(a/45)%8];
        return net.minecraft.network.chat.Component.translatable("message.sableseas.wind."+d);
    }
    private double along(Vec3 p) { return (p.x-from.x)*way.x+(p.z-from.z)*way.z-FAST*Math.max(0,level.getGameTime()-born); }
    @Override protected void tick() {
        var crest=from.add(way.scale(FAST*Math.max(0,level.getGameTime()-born)));
        var side=new Vec3(-way.z,0,way.x);
        if(t%40==0) GiantSounds.play(level,crest.add(0,6,0),GiantSounds.CRASH,10,.35f);
        if(t%60==0) for(var p:crowd()) if(along(p.position())>0) GiantSounds.play(level,p.position().subtract(way.scale(20)),GiantSounds.DRONE,3+(float)Math.max(0,3-along(p.position())/60),.4f);
        for(var p:crowd()) {
            double s=(p.getX()-crest.x)*side.x+(p.getZ()-crest.z)*side.z;
            if(t%2==0 && Math.abs(along(p.position()))<150) for(int i=0;i<2;i++) {
                var q=crest.add(side.scale(Math.clamp(s,-WIDE,WIDE)+dice.nextGaussian()*30)).add(way.scale(3+dice.nextDouble()*4));
                Fx.send(level,Fx.Kind.SPRAY,new Vec3(q.x,sea(q.x,q.z)+.5,q.z),way.scale(.9).add(0,.35,0),3.4,0xffffff,24);
            }
        }
        for(var s:Ships.near(level,new AABB(crest,crest).inflate(radius,50,radius))) {
            var c=Ships.centre(s);
            double d=along(c);
            if(d>14 || d<-10 || !hit.add(s.getUniqueId())) continue;
            double bow=Math.abs(Ships.keel(s).dot(way));
            boolean good=bow>.72;
            Fx.send(level,Fx.Kind.SPLASH,c.subtract(way.scale(Ships.half(s)*.7)).add(0,-1,0),Vec3.ZERO,good?12:20,0xffffff,46);
            Fx.send(level,Fx.Kind.SHAKE,c,good?1:2);
            GiantSounds.play(level,c,GiantSounds.CRASH,8,good?.8f:.5f);
            Ships.push(s,c.add(0,4,0),way.scale(good?2:5).add(0,1.5,0));
            Ships.pour(level,s,good?.05:.30);
            if(!good) { Ships.smash(level,s,c.subtract(way.scale(Ships.half(s)*.4)),2.4,11,null); GiantSounds.play(level,c,GiantSounds.CRACK,4,.6f); }
            for(var p:level.players()) if(Ships.under(p)==s) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable(good?"message.sableseas.onda.good":"message.sableseas.onda.bad"),true);
                if(good) { p.giveExperiencePoints(60); Feats.give(p,"onda"); }
            }
            // It leaves part of what it was carrying.
            loot("onda",c.add(0,9,0),way.scale(.1),.25);
        }
        if(t%2==0) for(var e:level.getEntitiesOfClass(Entity.class,new AABB(crest,crest).inflate(radius,30,radius),e->!(e instanceof Giant) && e.isInWater() && (!(e instanceof LivingEntity l) || fair(l)))) {
            double d=along(e.position());
            if(d<-6 || d>16) continue;
            e.setDeltaMovement(e.getDeltaMovement().scale(.8).add(way.scale(.24)).add(0,.10,0));
            e.hurtMarked=true;
            if(e instanceof LivingEntity l && hit.add(l.getUUID())) l.hurt(harm(),force(4));
        }
    }
}
