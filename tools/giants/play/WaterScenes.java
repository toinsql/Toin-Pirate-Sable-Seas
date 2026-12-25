package com.toin.piratesableseas.giants;

import static com.toin.piratesableseas.giants.GiantGallery.*;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.water.SeaWater;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;

/** Cenas da água que se move: anel, onda contra navio, rastro, salto e explosão. */
public final class WaterScenes {
    private WaterScenes() {}
    private static CrewedShip one;

    static void write(String name) {
        switch(name) {
            case "anel" -> ring(false);
            case "anel_noite" -> ring(true);
            case "navio" -> ship();
            case "rastro" -> wake();
            case "baleia" -> whale();
            case "krakhul" -> arms();
            case "bombas" -> bombs();
            case "mergulho" -> dive();
            case "tambor" -> drum();
            default -> say("FAIL cena desconhecida agua_"+name);
        }
    }
    private static CrewedShip crewed(ServerLevel l,String id,Vec3 at,float heading) {
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) l.getChunk(((int)Math.floor(at.x)>>4)+x,((int)Math.floor(at.z)>>4)+z);
        return SeaCrewApi.spawn(l,net.minecraft.resources.ResourceLocation.parse("sableseas:"+id),at,heading).orElseThrow(()->new IllegalStateException("sem navio "+id));
    }
    private static void film(long from,int count) { for(int i=0;i<count;i++) { int n=i; at(from+i,l->wantedNow(String.format("q%04d",n))); } }
    private static void tell(long from,long to,long step) {
        every(from,to,step,l->say(String.format(Locale.ROOT,"agua %d pedacos, crista %.2f, %.0f us por tique",LiveWater.tiles(l),LiveWater.peak(l),LiveWater.cost)));
    }

    private static void ring(boolean night) {
        if(night) at(20,l->l.setDayTime(13200));
        look(141,fixed(0,8,-30),fixed(0,0,4));
        at(200,l->SeaWater.splash(l,new Vec3(sea.getX(),63,sea.getZ()),6,4.2));
        film(196,130);
        tell(200,330,20);
        at(340,l->{});
    }
    /** Without a crew she lies where she is put, so that what moves her is the water. */
    private static CrewedShip idle(ServerLevel l,String id,Vec3 at,float heading) {
        var s=crewed(l,id,at,heading);
        s.disband();
        for(var holder:s.ship().getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values())
            if(com.toin.piratesableseas.navigation.CrewRig.canvas(be)) com.toin.piratesableseas.navigation.CrewRig.set(be,0);
        return s;
    }
    private static Vec3 centre() { return Ships.centre(one.ship()); }
    private static void ship() {
        double[] lean={0},far={0};
        Vec3[] from={null};
        at(140,l->one=idle(l,"corsair",new Vec3(sea.getX(),63,sea.getZ()),0));
        look(141,fixed(-3,9,-40),fixed(2,5,0));
        shot(330,"antes");
        at(360,l->from[0]=centre());
        // Something huge claps the water beside her, twice, and then a wave comes straight for her.
        at(362,l->Fx.send(l,Fx.Kind.SPLASH,new Vec3(centre().x-27,63.4,centre().z),22));
        at(364,l->{ var p=centre(); SeaWater.splash(l,new Vec3(p.x-27,63,p.z),10,5); SeaWater.wave(l,new Vec3(p.x-24,63,p.z),new Vec3(1,0,0),11,4); });
        film(352,190);
        at(455,l->SeaWater.wave(l,new Vec3(centre().x-30,63,centre().z),new Vec3(1,0,0),13,5));
        every(361,560,1,l->{
            var up=one.ship().logicalPose().transformNormal(new org.joml.Vector3d(0,1,0));
            lean[0]=Math.max(lean[0],Math.toDegrees(Math.acos(Math.clamp(up.y,-1,1))));
            far[0]=Math.max(far[0],centre().subtract(from[0]).x);
        });
        tell(360,560,20);
        at(565,l->check("a agua empurrou o corsario",far[0]>3 && lean[0]<45,String.format(Locale.ROOT,"%.1f blocos de lado, inclinou ate %.0f graus",far[0],lean[0])));
        shot(566,"depois");
        at(575,l->{});
    }
    private static void wake() {
        at(140,l->{ one=crewed(l,"corsair",new Vec3(sea.getX(),63,sea.getZ()),0); });
        look(141,()->one.position().add(-30,17,-44),()->one.position().add(2,0,-8));
        tell(300,700,40);
        shot(520,"alto");
        film(560,100);
        look(665,()->one.position().add(20,5,30),()->one.position().add(0,2,4));
        shot(700,"baixo");
        at(705,l->{});
    }
    private static void whale() {
        at(140,l->{ launch(l,"baleia",0,0,0); g.puppet=true; });
        look(141,by(-58,30,-20),by(0,0,4));
        tell(200,700,40);
        shot(300,"nada");
        at(320,l->one=crewed(l,"corsair",g.position().add(40,0,44),0));
        look(330,()->new Vec3(g.getX()+84,sea.getY()+17,g.getZ()-30),()->new Vec3(g.getX()+14,sea.getY()+4,g.getZ()+18));
        // It wants to play now: down first, then the great leap.
        at(420,l->{ g.puppet=false; try { var f=g.getClass().getDeclaredField("play"); f.setAccessible(true); f.setInt(g,0); } catch(ReflectiveOperationException e) { say("FAIL "+e); } });
        long[] start={-1};
        every(421,1000,1,l->{
            long now=l.getGameTime()-begun;
            if(start[0]<0 && g.act()==2) { start[0]=now; say("salto em "+now); }
            if(start[0]>=0 && now-start[0]<240) wantedNow(String.format("q%04d",now-start[0]));
            if(start[0]>=0 && now-start[0]>245) cut(now+1);
        });
    }
    /** Its arms come down beside a ship that nobody steers. */
    private static void arms() {
        double[] far={0,0};
        Vec3[] from={null};
        at(140,l->{ launch(l,"krakhul",0,0,0); g.puppet=true; one=idle(l,"corsair",new Vec3(sea.getX()+34,63,sea.getZ()+4),0); });
        look(141,fixed(16,15,62),fixed(17,3,0));
        at(300,l->g.act(1));
        at(385,l->from[0]=centre());
        for(int i=0;i<3;i++) at(390+i*62,l->{ g.aim(centre().add(-9,0,0)); g.act(2); });
        every(390,600,1,l->{ far[0]=Math.max(far[0],centre().subtract(from[0]).x); var up=one.ship().logicalPose().transformNormal(new org.joml.Vector3d(0,1,0)); far[1]=Math.max(far[1],Math.toDegrees(Math.acos(Math.clamp(up.y,-1,1)))); });
        tell(200,600,40);
        film(380,220);
        at(605,l->check("o golpe empurra o corsario",far[0]>2 && far[1]<45,String.format(Locale.ROOT,"foi ate %.1f blocos pra longe e inclinou ate %.0f graus",far[0],far[1])));
        at(610,l->{});
    }
    private static void bombs() {
        look(141,fixed(0,8,-26),fixed(0,2,6));
        for(int i=0;i<4;i++) { int k=i; at(170+i*22,l->{ var t=new PrimedTnt(l,sea.getX()-13+k*9,64.2,sea.getZ()+2+(k%2)*7,null); t.setFuse(24); l.addFreshEntity(t); }); }
        film(188,150);
        tell(190,330,20);
        at(345,l->{});
    }
    /** Seen by the swimmer: a pig and a boat bob past while a wave goes by. */
    private static void dive() {
        at(140,l->{
            var b=new net.minecraft.world.entity.vehicle.Boat(l,sea.getX()+4,63,sea.getZ()+12); l.addFreshEntity(b);
            for(int i=0;i<5;i++) { var it=new ItemEntity(l,sea.getX()-6+i*3,63,sea.getZ()+9+i%2*3,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BARREL)); it.setUnlimitedLifetime(); l.addFreshEntity(it); }
            var c=EntityType.COW.create(l); c.moveTo(sea.getX()-3,63,sea.getZ()+14,90,0); l.addFreshEntity(c);
        });
        look(141,fixed(-2,3.4,-9),fixed(1,.4,12));
        at(220,l->SeaWater.wave(l,new Vec3(sea.getX()-22,63,sea.getZ()+10),new Vec3(1,0,.1),8,2.6));
        film(214,130);
        at(350,l->{});
    }
    /** Through the player's own eyes: the drum calls a wave, and a ship and two boats go with it. */
    private static void drum() {
        double[] far={0,0};
        Vec3[] from={null,null};
        net.minecraft.world.entity.Entity[] boat={null};
        var drum=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("sableseas:tide_drum"));
        at(140,l->{
            for(int x=-2;x<=2;x++) for(int z=-3;z<=2;z++) l.setBlockAndUpdate(sea.offset(x,64-sea.getY(),z),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState());
            one=idle(l,"corsair",new Vec3(sea.getX()+3,63,sea.getZ()+38),90);
            for(int i=0;i<2;i++) { var b=new net.minecraft.world.entity.vehicle.Boat(l,sea.getX()-7+i*12,63.5,sea.getZ()+16); l.addFreshEntity(b); var c=(i==0?EntityType.COW:EntityType.PARROT).create(l); c.moveTo(b.position()); l.addFreshEntity(c); c.startRiding(b,true); boat[0]=b; }
        });
        at(200,l->{
            play(l,new Vec3(sea.getX()+.5,65,sea.getZ()+.5),GameType.CREATIVE);
            var p=hero(l); p.teleportTo(l,sea.getX()+.5,65,sea.getZ()+.5,0,9);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(drum));
        });
        at(250,l->{ from[0]=centre(); from[1]=boat[0].position(); });
        for(int t:new int[]{252,340}) at(t,l->{ var p=hero(l); p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true); p.gameMode.useItem(p,l,p.getMainHandItem(),net.minecraft.world.InteractionHand.MAIN_HAND); });
        every(252,450,1,l->{ far[0]=Math.max(far[0],centre().subtract(from[0]).z); far[1]=Math.max(far[1],boat[0].getZ()-from[1].z); });
        tell(250,450,20);
        film(246,200);
        at(455,l->check("o tambor manda onda que empurra",far[0]>1 && far[1]>2,String.format(Locale.ROOT,"navio %.1f blocos, barco %.1f",far[0],far[1])));
        at(460,l->{});
    }
}
