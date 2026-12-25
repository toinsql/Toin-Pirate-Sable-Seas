package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.api.giants.GiantEvent;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/** Who is out there, on each side, and how they turn up. */
public final class Giants {
    private static final List<Giant> CLIENT=new CopyOnWriteArrayList<>();
    private static final Map<Level,List<Giant>> SERVER=Collections.synchronizedMap(new WeakHashMap<>());
    /** Microseconds that the last ticks of all bodies took, smoothed. */
    public static double cost;
    private Giants() {}

    /** Every body loaded in a level, carcasses too. */
    public static List<Giant> in(Level level) {
        if(level.isClientSide) return CLIENT;
        var list=SERVER.get(level);
        return list==null?List.of():list;
    }
    /** A body that swims over the edge of the loaded sea and back leaves the level but is never added again: it says so itself, every tick. */
    static void enter(Giant g) {
        var list=g.level().isClientSide?CLIENT:SERVER.computeIfAbsent(g.level(),l->new CopyOnWriteArrayList<>());
        if(!list.contains(g)) list.add(g);
    }
    static void leave(Giant g) { in(g.level()).remove(g); }
    public static void clearClient() { CLIENT.clear(); }

    static void tick(ServerLevel level) {
        long start=System.nanoTime();
        var all=in(level);
        for(var g:all) { g.settle(); if(g.meets()) Ships.meet(level,g); }
        cost+=((System.nanoTime()-start)/1000.-cost)*.02;
        if(level.getGameTime()%20==7) for(var g:all) g.check(level);
        if(level.dimension()==Level.OVERWORLD && level.getGameTime()%100==17 && GiantsConfig.get(GiantsConfig.natural)) turnUp(level,all);
    }
    public static void clientTick() { for(var g:CLIENT) if(g.isRemoved()) CLIENT.remove(g); else g.settle(); }

    private static void turnUp(ServerLevel level,List<Giant> all) {
        long alive=all.stream().filter(g->!g.carcass()).count();
        if(alive>=GiantsConfig.get(GiantsConfig.limit)) return;
        for(var p:level.players()) {
            if(p.isSpectator() || Math.abs(p.getY()-level.getSeaLevel())>50 || Waters.depth(level,p.getX(),p.getZ())<14) continue;
            for(int monster=0;monster<2;monster++) {
                int minutes=GiantsConfig.get(monster==1?GiantsConfig.monsterMinutes:GiantsConfig.animalMinutes);
                if(level.random.nextDouble()>100./(minutes*1200.)) continue;
                boolean m=monster==1;
                // A carranca at the bow scowls three out of five of them away.
                if(m && level.random.nextInt(5)<3 && com.toin.piratesableseas.navigation.Fittings.scares(level,p)) continue;
                if(m && all.stream().anyMatch(g->g.kind.monster() && !g.carcass() && g.distanceToSqr(p)<300*300)) continue;
                summon(level,p,m);
            }
        }
    }
    /** One from the draw, out where the player can just see it come. */
    public static Giant summon(ServerLevel level,ServerPlayer p,boolean monster) {
        for(int pass=0;pass<4;pass++) {
            var kind=draw(level,monster,Waters.depth(level,p.getX(),p.getZ()));
            if(kind==null) return null;
            for(int i=0;i<10;i++) {
                double a=level.random.nextDouble()*Math.PI*2,d=85+level.random.nextDouble()*45;
                var g=spawn(level,kind,new Vec3(p.getX()+Math.cos(a)*d,0,p.getZ()+Math.sin(a)*d),(float)(level.random.nextDouble()*360-180),false);
                if(g!=null) return g;
            }
        }
        return null;
    }
    private static Kind draw(ServerLevel level,boolean monster,int depth) {
        double sum=0;
        for(var k:Kind.all()) if(k.monster()==monster && k.depth()<=depth) sum+=chance(level,k);
        double pick=level.random.nextDouble()*sum;
        for(var k:Kind.all()) if(k.monster()==monster && k.depth()<=depth && (pick-=chance(level,k))<0) return k;
        return null;
    }
    private static double chance(ServerLevel level,Kind k) { return GiantsConfig.weight(k.name(),k.weight())*k.mood(level); }

    /** Puts one in the water. anywhere skips the check for room. Null when it doesn't fit. */
    public static Giant spawn(ServerLevel level,Kind kind,Vec3 at,float yaw,boolean anywhere) {
        if(!anywhere && !Waters.room(level,at.x,at.z,kind.room(),kind.depth())) return null;
        if(level.getChunkSource().getChunkNow((int)Math.floor(at.x)>>4,(int)Math.floor(at.z)>>4)==null) return null;
        var g=kind.type().get().create(level);
        if(g==null) return null;
        g.setPos(at.x,level.getSeaLevel()-g.born(),at.z);
        g.face(yaw);
        var life=g.getAttribute(Attributes.MAX_HEALTH);
        life.setBaseValue(Math.clamp(kind.health()*GiantsConfig.get(GiantsConfig.health),1,1024));
        g.setHealth(g.getMaxHealth());
        if(NeoForge.EVENT_BUS.post(new GiantEvent.Spawning(g,level)).isCanceled()) return null;
        level.addFreshEntity(g);
        return g;
    }
}
