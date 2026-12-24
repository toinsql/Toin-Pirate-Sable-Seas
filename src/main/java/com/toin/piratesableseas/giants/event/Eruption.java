package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.ocean.SeaSwell;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** The bottom of the sea opens. Boiling water, burning stones, and in the end an island that wasn't on the chart. */
final class Eruption extends SeaEvent {
    private record Stone(Vec3 to,int when,double size) {}
    private final List<Stone> stones=new ArrayList<>();
    private boolean island;
    private int floor,layer;
    Eruption(ServerLevel level,ServerPlayer p) { super(level,p,1500); radius=80; }
    @Override protected SeaMood.Kind mood() { return SeaMood.Kind.BOIL; }
    @Override protected boolean begin() {
        var at=place(44,64,10);
        if(at==null) return false;
        centre=at;
        int depth=Waters.depth(level,at.x,at.z);
        floor=level.getSeaLevel()-depth;
        island=GiantsConfig.get(GiantsConfig.islands) && depth<40 && Ships.near(level,new AABB(at,at).inflate(20)).isEmpty();
        SwellCue.send(level,new SeaSwell.Swell(920_000+id,SeaSwell.Shape.BULGE,at.x,at.z,0,0,2.4,15,0,level.getGameTime()+60,life-60));
        for(var p:level.players()) if(p.distanceToSqr(at)<130*130) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.sableseas.erupcao.start"),true);
        return true;
    }
    private double top() { return Math.max(sea(centre.x,centre.z),floor+layer); }
    @Override protected void tick() {
        power=Math.min(1,t/220f)*Math.min(1,(life-t)/150f);
        double sea=sea(centre.x,centre.z);
        centre=new Vec3(centre.x,sea,centre.z);
        if(t%6==0) { double a=dice.nextDouble()*6.28,r=dice.nextDouble()*14; Fx.send(level,Fx.Kind.BUBBLES,new Vec3(centre.x+Math.cos(a)*r,sea-2,centre.z+Math.sin(a)*r),new Vec3(0,1,0),3,0xffd8b0,24); Fx.send(level,Fx.Kind.MIST,new Vec3(centre.x+Math.cos(a)*r,sea+1,centre.z+Math.sin(a)*r),new Vec3(0,.12,0),4,0xd8dcdc,60); }
        if(t%60==0) { GiantSounds.play(level,centre,GiantSounds.DRONE,9,.35f); Fx.send(level,Fx.Kind.SHAKE,centre,.35+power*.5); }
        if(t%10==0) for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(centre,centre).inflate(16,12,16),SeaEvent::fair)) if(e.isInWater() && e.position().distanceTo(centre)<15*power+3) e.hurt(level.damageSources().hotFloor(),force(2));
        boolean on=t>220 && life-t>200;
        if(on && (t-220)%95==0) {
            // One breath of the volcano.
            var from=new Vec3(centre.x,top(),centre.z);
            GiantSounds.play(level,from,GiantSounds.BOOM,10,.5f);
            Fx.send(level,Fx.Kind.JET,from.add(0,-1,0),new Vec3(dice.nextGaussian()*4,40,dice.nextGaussian()*4),6,0x6a5a52,70);
            Fx.send(level,Fx.Kind.JET,from.add(0,-1,0),new Vec3(0,24,0),3.4,0xff8a30,40);
            Fx.send(level,Fx.Kind.BLAST,from,Vec3.ZERO,9,0xff7a20,40);
            Fx.send(level,Fx.Kind.GLOW,from,Vec3.ZERO,26,0xff6a20,34);
            Fx.send(level,Fx.Kind.SHAKE,from,1.4);
            var p=target();
            for(int i=0;i<7;i++) {
                double a=dice.nextDouble()*6.28,r=9+dice.nextDouble()*34;
                var to=on(centre.x+Math.cos(a)*r,centre.z+Math.sin(a)*r);
                // One of them always goes for whoever is watching, more or less.
                if(i==0 && p!=null && p.position().distanceTo(centre)<75) to=p.position().add(dice.nextGaussian()*7,0,dice.nextGaussian()*7);
                int fly=46+dice.nextInt(26);
                stones.add(new Stone(to,t+fly,2.6+dice.nextDouble()*1.6));
                Fx.send(level,Fx.Kind.SHOT,from,to.subtract(from),22+dice.nextDouble()*12,0xff7a28,fly);
                Fx.send(level,Fx.Kind.RING,new Vec3(to.x,Math.max(to.y,sea(to.x,to.z)),to.z),Vec3.ZERO,3.4,0xff6a30,fly);
            }
        }
        for(int i=stones.size()-1;i>=0;i--) if(stones.get(i).when<=t) land(stones.remove(i));
        if(island && t>260 && t%4==0 && floor+layer<level.getSeaLevel()+6) grow();
        if(t==life-160) for(var p:crowd()) p.displayClientMessage(net.minecraft.network.chat.Component.translatable(island?"message.sableseas.erupcao.island":"message.sableseas.erupcao.end"),false);
    }
    private void land(Stone s) {
        GiantSounds.play(level,s.to,GiantSounds.BOOM,4,1.1f);
        Fx.send(level,Fx.Kind.BLAST,s.to,Vec3.ZERO,s.size,0xff7a28,22);
        Fx.send(level,Fx.Kind.SPLASH,on(s.to.x,s.to.z),Vec3.ZERO,s.size*1.6,0xe8e0d8,26);
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(s.to,s.to).inflate(s.size),SeaEvent::fair)) { e.hurt(harm(),force(7)); if(!e.isInWater()) e.igniteForSeconds(4); Giant.fling(e,e.position().subtract(s.to).normalize(),.7); }
        for(var ship:Ships.near(level,new AABB(s.to,s.to).inflate(s.size))) if(Ships.smash(level,ship,s.to,2,12,null)>0) { GiantSounds.play(level,s.to,GiantSounds.CRACK,3,.8f); Fx.send(level,Fx.Kind.DEBRIS,s.to,new Vec3(0,1,0),1.6,0x9a7650,30); }
        if(dice.nextInt(3)==0) loot("erupcao_pedra",s.to.add(0,.6,0),new Vec3(0,.2,0),.1);
    }
    /** One layer of the cone. Only water gives way, and nobody's ship. */
    private void grow() {
        int y=floor+layer,high=level.getSeaLevel()+6-floor;
        double r=3.6+8.5*Math.pow(1-layer/(double)high,.7);
        int cx=(int)Math.floor(centre.x),cz=(int)Math.floor(centre.z),w=(int)Math.ceil(r)+1;
        var pos=new BlockPos.MutableBlockPos();
        for(int x=-w;x<=w;x++) for(int z=-w;z<=w;z++) {
            double d=Math.hypot(x,z)+(noise(cx+x,y,cz+z)-.5)*2.2;
            if(d>r) continue;
            var s=level.getBlockState(pos.set(cx+x,y,cz+z));
            if(!s.isAir() && !s.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) continue;
            BlockState b;
            double n=noise(cz+z,y*3,cx+x);
            if(d<1.4) b=y<level.getSeaLevel()+2?Blocks.OBSIDIAN.defaultBlockState():Blocks.MAGMA_BLOCK.defaultBlockState();
            else if(n>.965) b=List.of(Blocks.DEEPSLATE_DIAMOND_ORE,Blocks.DEEPSLATE_GOLD_ORE,Blocks.DEEPSLATE_EMERALD_ORE,Blocks.DEEPSLATE_REDSTONE_ORE).get(dice.nextInt(4)).defaultBlockState();
            else if(n>.90) b=Blocks.MAGMA_BLOCK.defaultBlockState();
            else if(n>.60) b=Blocks.BLACKSTONE.defaultBlockState();
            else if(n>.30) b=Blocks.BASALT.defaultBlockState();
            else b=Blocks.TUFF.defaultBlockState();
            level.setBlock(pos,b,2);
        }
        layer++;
        if(floor+layer==level.getSeaLevel()+6) loot("erupcao",new Vec3(cx+.5,floor+layer+1,cz+.5),new Vec3(0,.3,0),.12);
    }
    private static double noise(int x,int y,int z) { long h=x*374761393L+y*668265263L+z*2147483647L; h=(h^h>>>13)*1274126177L; return ((h^h>>>16)&0xffffff)/(double)0xffffff; }
}
