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
        look(141,fixed(0,13,-34),fixed(0,0,6));
        at(200,l->SeaWater.splash(l,new Vec3(sea.getX(),63,sea.getZ()),6,4.2));
        film(196,130);
        tell(200,330,20);
        at(340,l->{});
    }
    private static void ship() {
        double[] lean={0},far={0};
        Vec3[] from={null};
        at(140,l->{ one=crewed(l,"corsair",new Vec3(sea.getX(),63,sea.getZ()),0); });
        look(141,()->new Vec3(sea.getX()-34,80,sea.getZ()-44),()->new Vec3(sea.getX()+2,66,sea.getZ()+4));
        shot(330,"antes");
        at(360,l->{ from[0]=one.position(); var p=one.position(); SeaWater.splash(l,new Vec3(p.x-32,63,p.z),11,5); });
        film(352,190);
        at(470,l->SeaWater.wave(l,new Vec3(one.position().x-34,63,one.position().z),new Vec3(1,0,0),12,4));
        every(361,560,1,l->{
            var up=one.ship().logicalPose().transformNormal(new org.joml.Vector3d(0,1,0));
            lean[0]=Math.max(lean[0],Math.toDegrees(Math.acos(Math.clamp(up.y,-1,1))));
            far[0]=Math.max(far[0],one.position().subtract(from[0]).x);
        });
        tell(360,560,20);
        at(565,l->check("a agua empurrou o corsario",far[0]>1 && lean[0]<45,String.format(Locale.ROOT,"%.1f blocos de lado, inclinou ate %.0f graus",far[0],lean[0])));
        shot(566,"depois");
        at(575,l->{});
    }
    private static void wake() {
        at(140,l->{ one=crewed(l,"corsair",new Vec3(sea.getX(),63,sea.getZ()),0); });
        look(141,()->one.position().add(-26,34,-46),()->one.position().add(2,0,-6));
        tell(300,700,40);
        shot(520,"alto");
        film(560,100);
        look(665,()->one.position().add(24,7,-34),()->one.position().add(0,3,0));
        shot(700,"baixo");
        at(705,l->{});
    }
    private static void whale() {
        at(140,l->{ launch(l,"baleia",0,0,0); g.puppet=true; });
        look(141,by(-58,30,-20),by(0,0,4));
        tell(200,700,40);
        shot(300,"nada");
        at(320,l->one=crewed(l,"corsair",g.position().add(40,0,44),0));
        look(330,()->g.position().add(96,34,-26),()->g.position().add(16,0,20));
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
    private static void arms() {
        at(140,l->{ launch(l,"krakhul",0,0,0); one=crewed(l,"merchant",new Vec3(sea.getX()+30,63,sea.getZ()+30),40); });
        look(141,()->g.position().add(-10,34,78),()->g.position().add(12,2,8));
        tell(200,760,40);
        film(400,300);
        at(760,l->{});
    }
    private static void bombs() {
        look(141,fixed(0,11,-30),fixed(0,1,6));
        for(int i=0;i<4;i++) { int k=i; at(170+i*22,l->{ var t=new PrimedTnt(l,sea.getX()-15+k*10,64.2,sea.getZ()+4+(k%2)*8,null); t.setFuse(24); l.addFreshEntity(t); }); }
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
}
