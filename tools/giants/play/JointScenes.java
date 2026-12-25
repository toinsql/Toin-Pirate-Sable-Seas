package com.toin.piratesableseas.giants;

import static com.toin.piratesableseas.giants.GiantGallery.*;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.client.giants.*;
import com.toin.piratesableseas.giants.event.*;
import com.toin.piratesableseas.ocean.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;

/** Cenas em que as partes se encontram: a onda gigante na praia e nos navios, o redemoinho, os dois navios fantasmas e tudo de uma vez. */
@net.neoforged.fml.common.EventBusSubscriber(modid="sableseas",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class JointScenes {
    private JointScenes() {}
    /** The open sand of seed 771 that the surf scenes also use, and the way out to sea from it. */
    private static final BlockPos BEACH=new BlockPos(-4294,63,1699);
    private static Vec3 shore,out;
    private static CrewedShip one,two;

    static void write(String name) {
        switch(name) {
            case "praia" -> beach(false);
            case "praia_navio" -> beach(true);
            case "onda" -> wave();
            case "redemoinho" -> whirl();
            case "fantasmas" -> ghosts();
            case "armada_onda" -> armada();
            case "krakhul_onda" -> arms();
            case "baleia_onda" -> whale();
            case "tudo" -> all();
            default -> say("FAIL cena desconhecida encontro_"+name);
        }
    }
    private static CrewedShip crewed(ServerLevel l,String id,Vec3 at,float heading) {
        // A slow machine may not have the sea there yet, and no ship is launched on nothing.
        for(int x=-2;x<=2;x++) for(int z=-2;z<=2;z++) l.getChunk(((int)Math.floor(at.x)>>4)+x,((int)Math.floor(at.z)>>4)+z);
        return SeaCrewApi.spawn(l,ResourceLocation.parse("sableseas:"+id),at,heading).orElseThrow(()->new IllegalStateException("sem navio "+id));
    }
    private static float towards(Vec3 way) { return (float)Math.toDegrees(Math.atan2(-way.x,way.z)); }
    private static void wall(ServerLevel l,Vec3 from,Vec3 way) {
        long born=l.getGameTime()+20;
        SwellCue.send(l,new SeaSwell.Swell(900_001,SeaSwell.Shape.WALL,from.x,from.z,way.x*.82,way.z*.82,15,24,150,born,590));
        SwellCue.send(l,new SeaSwell.Swell(910_001,SeaSwell.Shape.WALL,from.x+way.x*46,from.z+way.z*46,way.x*.82,way.z*.82,-2.6,20,135,born,590));
    }
    private static void film(long from,int count) { for(int i=0;i<count;i++) { int n=i; at(from+i,l->wantedNow(String.format("q%04d",n))); } }

    // ------------------------------------------------------------ the beach
    private static int depth(ServerLevel l,double x,double z) {
        int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        return l.getFluidState(new BlockPos(bx,62,bz)).isEmpty()?0:63-l.getHeight(Heightmap.Types.OCEAN_FLOOR,bx,bz);
    }
    private static void survey(ServerLevel l) {
        shore=Vec3.atLowerCornerOf(BEACH).add(.5,0,.5);
        out=new Vec3(-1,0,0);
        int[] deep=new int[9];
        for(int i=0;i<9;i++) { var p=spot(4+12*i,0,0); deep[i]=depth(l,p.x,p.z); }
        say("praia em "+shore+", fundo a cada 12 blocos "+Arrays.toString(deep));
        sea=BEACH;
    }
    private static Vec3 spot(double away,double up,double along) { return shore.add(out.scale(away)).add(-out.z*along,up,out.x*along); }
    private static void stand(long tick,double a,double u,double s,double a2,double u2,double s2) { look(tick,()->clear(spot(a,u,s)),()->spot(a2,u2,s2)); }
    /** Never inside the ground. */
    private static Vec3 clear(Vec3 p) {
        var l=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().overworld();
        double top=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,(int)Math.floor(p.x),(int)Math.floor(p.z))+1.8;
        return p.y<top?new Vec3(p.x,top,p.z):p;
    }
    private static void beach(boolean ship) {
        double[][] top=new double[2][5];
        double[] far={90,60,44,24,10};
        at(5,l->hero(l).teleportTo(l,BEACH.getX(),92,BEACH.getZ(),0,40));
        at(160,l->survey(l));
        stand(161,-9,5,-20,40,3,14);
        if(ship) at(260,l->{ one=crewed(l,"corsair",spot(74,0,6),towards(new Vec3(-out.z,0,out.x))); });
        // The surf needs a moment to learn the ground.
        every(340,1000,2,l->{ for(int i=0;i<far.length;i++) { var p=spot(far[i],0,0); int k=l.getGameTime()-begun<520?0:1; top[k][i]=Math.max(top[k][i],GerstnerOcean.getVisualSurfaceHeight(l,p.x,p.z,l.getGameTime(),0)-63); } });
        shot(500,"antes");
        at(520,l->wall(l,spot(235,0,0),out.scale(-1)));
        for(int i=0;i<12;i++) shot(560+i*18L,String.format("vem%02d",i));
        film(730,250);
        if(ship) every(520,1000,40,l->say("corsario "+one.mood()+" rumo certo "+String.format(Locale.ROOT,"%.2f",Math.abs(Ships.keel(one.ship()).dot(out)))+" a "+(int)one.position().subtract(shore).dot(out)+" da praia, agua "+String.format(Locale.ROOT,"%.2f",one.flooding())+", gente "+one.crew().size()));
        at(1005,l->{
            for(int i=0;i<far.length;i++) say(String.format(Locale.ROOT,"a %.0f blocos da praia: mar ate %.2f antes, ate %.2f com a onda gigante",far[i],top[0][i],top[1][i]));
            check("a onda gigante morre na praia e a rebentacao cresce",Math.max(top[1][1],top[1][2])>7 && top[1][4]>top[0][4]+.6,String.format(Locale.ROOT,"%.1f %.1f %.1f",Math.max(top[1][1],top[1][2]),top[0][4],top[1][4]));
            if(ship) check("o corsario passou pela onda",one.active() && one.flooding()<.4,one.mood()+" "+one.flooding());
        });
        stand(1006,-16,20,-20,24,0,10);
        shot(1040,"depois");
        at(1050,l->{});
    }

    // ------------------------------------------------------------ open sea
    private static void wave() {
        var way=new Vec3(1,0,0);
        double[] lean={0,0,0};
        at(140,l->{
            one=crewed(l,"corsair",new Vec3(sea.getX(),63,sea.getZ()),10);
            two=crewed(l,"merchant",new Vec3(sea.getX()+30,63,sea.getZ()+52),-170);
        });
        look(141,()->one.position().add(30,13,-46),()->one.position().add(4,4,16));
        shot(330,"antes");
        at(360,l->wall(l,one.position().add(-205,0,20),way));
        every(361,820,1,l->{ int k=0; for(var s:List.of(one,two)) {
            if(!s.active()) continue;
            var up=s.ship().logicalPose().transformNormal(new org.joml.Vector3d(0,1,0));
            lean[k]=Math.max(lean[k],Math.toDegrees(Math.acos(Math.clamp(up.y,-1,1)))); k++;
            double y=GerstnerOcean.getVisualSurfaceHeight(l,s.position().x,s.position().z,l.getGameTime(),0)-63;
            if(y>12 && l.getGameTime()%8==0) say(String.format(Locale.ROOT,"%s no alto da onda, a %.1f: de frente %.2f, casco %.1f acima do mar",s==one?"corsario":"mercador",y,Math.abs(Ships.keel(s.ship()).dot(way)),s.ship().boundingBox().minY()-63-y));
        } });
        film(520,260);
        at(830,l->{
            say(String.format(Locale.ROOT,"inclinaram ate %.0f e %.0f graus",lean[0],lean[1]));
            check("as duas tripulacoes passaram pela onda gigante",one.active() && two.active() && lean[0]<50 && lean[1]<50 && one.flooding()<.35 && two.flooding()<.35,one.flooding()+" "+two.flooding());
        });
        shot(840,"depois");
        at(850,l->{});
    }
    private static void whirl() {
        double[] near={1e9};
        at(140,l->{ launch(l,"sorvedouro",0,0,0); one=crewed(l,"corsair",new Vec3(sea.getX()+58,63,sea.getZ()),90); });
        // Bait over the hole, or it stays asleep.
        at(200,l->{ play(l,new Vec3(sea.getX()+14,82,sea.getZ()),GameType.SURVIVAL); hero(l).setInvulnerable(true); hero(l).setNoGravity(true); });
        every(201,900,1,l->hero(l).teleportTo(l,g.getX()+14,82,g.getZ(),90,55));
        every(230,900,1,l->near[0]=Math.min(near[0],Math.hypot(one.position().x-g.getX(),one.position().z-g.getZ())));
        every(240,900,60,l->say("corsario a "+(int)Math.hypot(one.position().x-g.getX(),one.position().z-g.getZ())+" do redemoinho, "+one.mood()+", agua "+String.format(Locale.ROOT,"%.2f",one.flooding())+", ato "+g.act()+", vida dele "+(int)g.getHealth()));
        look(901,()->g.position().add(70,48,50),()->new Vec3(g.getX(),60,g.getZ()));
        at(902,l->{ g.act(1); var p=hero(l); p.setGameMode(GameType.SPECTATOR); });
        for(int i=0;i<5;i++) shot(960+i*40L,"alto"+i);
        at(1180,l->{ check("o corsario nao caiu no redemoinho",one.active() && near[0]>22,(int)near[0]+" blocos no pior momento"); });
        at(1190,l->{});
    }
    /** The cursed ship with its crew and the translucent one, side by side, to tell them apart. */
    private static void ghosts() {
        at(20,l->l.setDayTime(14200));
        at(140,l->{ one=crewed(l,"ghost",new Vec3(sea.getX(),63,sea.getZ()),0); });
        at(150,l->{ g=Giants.spawn(l,com.toin.piratesableseas.giants.creature.Creatures.FANTASMA,new Vec3(sea.getX()+44,63,sea.getZ()+6),0,true); g.puppet=true; });
        look(151,()->one.position().add(22,12,62),()->one.position().add(22,7,0));
        for(int i=0;i<4;i++) shot(420+i*40L,"lado"+i);
        at(560,l->say("nomes: "+net.minecraft.network.chat.Component.translatable("ship.sableseas.ghost").getString()+" e "+g.getName().getString()));
        at(570,l->{});
    }

    // ------------------------------------------------------------ the new ships on the water that moves
    private static final List<CrewedShip> fleet=new ArrayList<>();
    private static void sail(ServerLevel l,String id,double x,double z,float heading) { fleet.add(crewed(l,id,new Vec3(sea.getX()+x,63,sea.getZ()+z),heading)); }
    private static Vec3 middle() {
        double x=0,z=0; int n=0;
        for(var s:fleet) if(s.active()) { x+=s.position().x; z+=s.position().z; n++; }
        return n==0?Vec3.atLowerCornerOf(sea):new Vec3(x/n,63,z/n);
    }
    private static double tilt(CrewedShip s) { return Math.toDegrees(Math.acos(Math.clamp(s.ship().logicalPose().transformNormal(new org.joml.Vector3d(0,1,0)).y,-1,1))); }
    private static void health(ServerLevel l,String when) {
        for(var s:fleet) say(String.format(Locale.ROOT,"%s: %s %s, gente %d, a %.0f graus, agua %.2f, mar vivo %.2f",when,s.definition().map(ResourceLocation::getPath).orElse("?"),s.mood(),s.crew().size(),s.active()?tilt(s):-1,s.flooding(),com.toin.piratesableseas.water.LiveWater.height(l,s.position().x,s.position().z,l.getGameTime())));
    }
    /** Six kinds of ship, each with its crew, over the giant wave. None of them is out to board another: two hulls against each other roll over. */
    private static void armada() {
        at(140,l->{ sail(l,"galleon",0,8,90); sail(l,"solo",4,-26,90); sail(l,"junk",-6,44,90); sail(l,"canoe",30,-8,90); sail(l,"tug",34,24,90); sail(l,"dhow",44,-34,90); });
        // They make for the wave, and the camera keeps up. Beyond the edge of what is drawn a ship has no water under it.
        look(141,()->middle().add(34,21,-58),()->middle().add(0,6,0));
        shot(340,"antes");
        at(350,l->wall(l,new Vec3(sea.getX()-190,63,sea.getZ()),new Vec3(1,0,0)));
        for(int t=480;t<800;t+=80) at(t,l->health(l,"armada"));
        film(500,260);
        at(860,l->{ health(l,"depois"); // An open canoe can fill up. Whatever has a deck comes through.
            check("quem tem conves passou pela onda",fleet.stream().filter(s->!s.definition().map(d->d.getPath().equals("canoe")).orElse(false)).noneMatch(s->s.active() && s.flooding()>.5 || s.mood()==CrewedShip.Mood.SINKING),""+fleet.stream().map(s->s.mood()+" "+s.flooding()).toList()); });
        shot(870,"depois");
        at(880,l->{});
    }
    /** Its arms come down among the small ones, and the water takes them along. */
    private static void arms() {
        at(140,l->{ launch(l,"krakhul",0,0,0); g.puppet=true; sail(l,"longship",42,-4,180); sail(l,"fisher",36,34,180); sail(l,"skiff",66,18,180); });
        look(141,()->new Vec3(sea.getX()+16,sea.getY()+15,sea.getZ()-66),()->new Vec3(sea.getX()+30,sea.getY()+4,sea.getZ()+8));
        at(300,l->g.act(1));
        for(int i=0;i<3;i++) at(360+i*62L,l->{ var p=fleet.getFirst().position(); g.aim(p.add(-16,0,0)); g.act(2); });
        for(int t=360;t<640;t+=40) at(t,l->health(l,"braco"));
        film(350,240);
        at(700,l->{ health(l,"depois"); check("os navios seguem inteiros ao lado do Krakhul",fleet.stream().filter(CrewedShip::active).count()>=2,""+fleet.stream().map(CrewedShip::mood).toList()); });
        at(710,l->{});
    }
    /** The great leap between a galleon and a canoe. */
    private static void whale() {
        at(140,l->{ launch(l,"baleia",0,0,0); g.puppet=true; });
        look(141,()->new Vec3(sea.getX()-70,sea.getY()+22,sea.getZ()-30),()->new Vec3(sea.getX(),sea.getY(),sea.getZ()));
        at(320,l->{ var p=g.position().subtract(Vec3.atLowerCornerOf(sea)); sail(l,"galleon",p.x+46,p.z+40,0); sail(l,"canoe",p.x+30,p.z+4,0); sail(l,"dhow",p.x-34,p.z+52,0); });
        look(330,()->new Vec3(g.getX()+74,sea.getY()+11,g.getZ()-22),()->new Vec3(g.getX()+12,sea.getY()+6,g.getZ()+20));
        at(440,l->{ g.puppet=false; try { var f=g.getClass().getDeclaredField("play"); f.setAccessible(true); f.setInt(g,0); } catch(ReflectiveOperationException e) { say("FAIL "+e); } });
        long[] start={-1};
        every(441,1100,1,l->{
            long now=l.getGameTime()-begun;
            if(start[0]<0 && g.act()==2) { start[0]=now; say("salto em "+now); }
            if(start[0]<0) return;
            long k=now-start[0];
            if(k<240) wantedNow(String.format("q%04d",k));
            if(k%40==0) health(l,"salto "+k);
            if(k==245) check("os navios aguentaram o salto",fleet.stream().filter(CrewedShip::active).count()>=2,""+fleet.stream().map(CrewedShip::mood).toList());
            if(k>246) cut(now+1);
        });
        at(1110,l->check("a baleia saltou",start[0]>=0,""));
    }

    // ------------------------------------------------------------ everything at once
    private static final List<Double> tick=new ArrayList<>();
    private static final long[][] frames=new long[3][40000];
    private static final int[] count=new int[3];
    private static volatile int mode=-1;
    private static long before;
    @net.neoforged.bus.api.SubscribeEvent public static void frame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        long now=System.nanoTime(),spent=now-before;
        before=now;
        int m=mode;
        if(m>=0 && count[m]<40000) frames[m][count[m]++]=spent;
    }
    /** The sampler lives with the ship scenes and is only there when the joint gallery brings it along. */
    private static void mark(String name) {
        try { Class.forName("com.toin.piratesableseas.crew.FrameCost").getMethod("mark",String.class).invoke(null,name); } catch(ReflectiveOperationException absent) { say("sem amostrador de quadro"); }
    }
    private static String line(String what,double[] v) {
        Arrays.sort(v);
        return v.length==0?what+" sem amostras":String.format(Locale.ROOT,"medida %s: mediana %.2f ms, p95 %.2f ms, pico %.2f ms (%d amostras)",what,v[v.length/2],v[(int)(v.length*.95)],v[v.length-1],v.length);
    }
    private static final String[] NAMES={"praia vazia","mais 4 navios com tripulacao","mais 4 gigantes, granizo e onda gigante"};
    private static void report(int m,ServerLevel l) {
        mode=-1;
        mark(NAMES[m]);
        say(line("tick do servidor, "+NAMES[m],tick.stream().mapToDouble(d->d).toArray()));
        say(line("quadro, "+NAMES[m],Arrays.stream(frames[m],0,count[m]).mapToDouble(n->n/1e6).toArray()));
        say(String.format(Locale.ROOT,"medida partes, %s: tripulacoes %.0f us, gigantes %.0f us, eventos %.0f us por tick; desenho dos gigantes %d us por quadro",NAMES[m],cost(l),Giants.cost,SeaEvents.cost,GiantRenderer.spent/1000));
        tick.clear();
    }
    private static double cost(ServerLevel l) {
        try { var f=com.toin.piratesableseas.crew.CrewFleet.class.getDeclaredField("cost"); f.setAccessible(true); return f.getDouble(com.toin.piratesableseas.crew.CrewFleet.of(l)); }
        catch(ReflectiveOperationException e) { return -1; }
    }
    private static void all() {
        var ships=new ArrayList<CrewedShip>();
        var beasts=new ArrayList<Giant>();
        // Four giants at once can leave nobody alive aboard. The mod says so, and that is an explanation.
        var lost=new HashSet<CrewedShip>();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((CrewedShipEvent.Defeated e)->lost.add(e.ship()));
        at(5,l->hero(l).teleportTo(l,BEACH.getX(),92,BEACH.getZ(),0,40));
        at(160,l->survey(l));
        stand(161,40,15,-52,34,2,14);
        every(162,2400,1,l->{ if(mode>=0) tick.add(l.getServer().getTickTimesNanos()[(int)((l.getServer().getTickCount()+99)%100)]/1e6); });
        at(420,l->{ mode=0; mark("comeca"); });
        at(780,l->report(0,l));
        at(790,l->{ for(int i=0;i<4;i++) ships.add(crewed(l,i%2==0?"corsair":"merchant",spot(62-(i%2)*18,0,-60+i*42),towards(new Vec3(-out.z,0,out.x)))); });
        at(1000,l->{ mode=1; mark("montagem dos navios"); });
        at(1360,l->report(1,l));
        shot(1362,"navios");
        at(1370,l->{
            String[] names={"baleia","tartaruga","cipactra","krakhul"};
            for(int i=0;i<4;i++) {
                var p=spot(86+(i%2)*26,0,-60+i*40);
                var b=Giants.spawn(l,Kind.get(names[i]),p,i*80,true);
                if(b!=null) beasts.add(b); else say("sem lugar para "+names[i]);
            }
            say("gigantes "+beasts.size());
            var p=hero(l);
            // Somebody to go after, out of their reach.
            p.setGameMode(GameType.SURVIVAL);
            p.setInvulnerable(true);
            p.setNoGravity(true);
            var hail=SeaEvents.start(l,"granizo",p,false);
            say("granizo "+(hail!=null));
        });
        at(1560,l->{ mode=2; mark("montagem dos gigantes"); wall(l,spot(235,0,0),out.scale(-1)); });
        for(int i=0;i<8;i++) shot(1700+i*30L,"tudo"+i);
        at(2000,l->{
            report(2,l);
            for(var s:ships) say("navio "+s.mood()+" gente "+s.crew().size()+" agua "+String.format(Locale.ROOT,"%.2f",s.flooding())+" ativo "+s.active());
            long alive=beasts.stream().filter(b->!b.isRemoved()).count();
            // Ships that sail out of the loaded sea sleep with their crew aboard. One that a giant rolls over is abandoned, and says so.
            long over=ships.stream().filter(s->s.mood()==CrewedShip.Mood.SINKING || s.mood()==CrewedShip.Mood.STRUCK).count();
            long gone=ships.stream().filter(s->s.crew().isEmpty() && !lost.contains(s) && s.mood()!=CrewedShip.Mood.SINKING && s.mood()!=CrewedShip.Mood.STRUCK).count();
            if(!lost.isEmpty()) say("perderam a tripulacao inteira na briga: "+lost.size());
            check("ninguem sumiu",alive>=beasts.size()-1 && gone==0 && over<ships.size(),alive+" gigantes, "+over+" navios derrotados, "+gone+" sem explicacao");
        });
        at(2010,l->{});
    }
}
