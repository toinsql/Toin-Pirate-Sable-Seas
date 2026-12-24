package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.*;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

/** Navios de verdade na água que se move: quanto ela empurra, inclina, freia e pesa. */
@GameTestHolder("sableseas_agua")
@PrefixGameTestTemplate(false)
public final class WaterTrials {
    private static final int SEA=63;
    private static void say(String f,Object... a) { System.out.println("AGUA "+String.format(Locale.ROOT,f,a)); }
    private static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.waterTrials","");
        if(chosen.isEmpty() || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    private static void run(GameTestHelper test,int length,IntConsumer step) {
        for(int t=0;t<=length;t++) { int now=t; test.runAfterDelay(40+t,()->step.accept(now)); }
    }
    @SuppressWarnings("unchecked") private static <T> void set(String name,T value) {
        try { var f=WaterConfig.class.getDeclaredField(name); f.setAccessible(true); ((ModConfigSpec.ConfigValue<T>)f.get(null)).set(value); }
        catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static CrewShip corsair(ServerLevel l,double x,double z,float heading,boolean crew) {
        var s=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:corsair"),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        if(crew) return s;
        s.disband();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.canvas(be)) CrewRig.set(be,0);
        return s;
    }
    private static Vector3d speed(OpenSea.Craft c) { return RigidBodyHandle.of(c.ship).getLinearVelocity(new Vector3d()); }
    private static double tilt(OpenSea.Craft c) { return Math.toDegrees(Math.acos(Math.clamp(c.up(),-1,1))); }
    private static double turned(OpenSea.Craft c) { var d=c.ship.logicalPose().transformNormal(new Vector3d(0,0,1)); return Math.toDegrees(Math.atan2(d.x,d.z)); }

    private static void bad(GameTestHelper test,String what) { test.fail(what); }

    /** What one blow does to a hull: how far it goes, how fast, how much it leans. */
    private static final class Shove {
        final OpenSea.Craft c; final double dx,dz; Vector3d from; double yaw,fast,lean,before,back,far;
        Shove(OpenSea.Craft c,double dx,double dz) { this.c=c; this.dx=dx; this.dz=dz; }
        void at(int t) {
            if(t<0) { before=Math.max(before,tilt(c)); return; }
            if(t==0) { from=c.at(); yaw=turned(c); }
            var p=c.at(); var v=speed(c);
            far=(p.x-from.x)*dx+(p.z-from.z)*dz;
            fast=Math.max(fast,v.x*dx+v.z*dz);
            back=Math.min(back,v.x*dx+v.z*dz);
            lean=Math.max(lean,tilt(c));
        }
        @Override public String toString() { return String.format(Locale.ROOT,"%s: foi %.1f blocos, ate %.1f m/s (volta %.1f), inclinou %.0f graus (antes %.0f), girou %.0f",c.name,far,fast,back,lean,before,Math.abs(((turned(c)-yaw)%360+540)%360-180)); }
    }

    /** A tail slap beside hulls of every size, and the same hulls with the water switched off. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="agua1",timeoutTicks=3000)
    public static void pancada(GameTestHelper test) {
        if(skip(test,"pancada")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var kinds=List.of("jangada","bote","aberto","lajes");
        var rounds=new ArrayList<List<Shove>>();
        double[] crest={0};
        run(test,2100,t->{
            int round=t/700,k=t%700;
            if(round>2) round=2;
            if(k==0 && t<2100) {
                // Round 0 without waves of ours, round 1 a splash, round 2 a wave with a direction.
                var fleet=new ArrayList<Shove>();
                fleet.add(new Shove(new OpenSea.Craft("corsario de lado",corsair(l,300,60,0,false).ship,1307),1,0));
                fleet.add(new Shove(new OpenSea.Craft("corsario de proa",corsair(l,300,150,90,false).ship,1307),1,0));
                int i=0;
                for(var kind:kinds) fleet.add(new Shove(OpenSea.launch(l,kind,new BlockPos(230,SEA,40+60*i++),OpenSea.hull(kind)),1,0));
                rounds.add(fleet);
            }
            if(t>=2100) {
                var bad=new ArrayList<String>();
                for(int n=0;n<3;n++) for(var s:rounds.get(n)) say("pancada %s %s",List.of("mar comum","pancada raio 9 fundo 4,6 a 20 blocos","onda dirigida raio 10 altura 3").get(n),s);
                say("pancada: crista mais alta junto dos cascos %.2f",crest[0]);
                for(int i=0;i<rounds.get(0).size();i++) {
                    var calm=rounds.get(0).get(i); var hit=rounds.get(1).get(i); var wave=rounds.get(2).get(i);
                    // A ring pushes and pulls: what counts is that it takes the hull along at all.
                    if(hit.far-calm.far<.8 && hit.fast-calm.fast<.2) bad.add("a pancada nao empurrou "+hit.c.name);
                    if(wave.far-calm.far<2) bad.add("a onda nao empurrou "+wave.c.name);
                    if(wave.fast>14 || hit.fast>14) bad.add(hit.c.name+" voou longe");
                    if(hit.c.name.contains("corsario") && Math.max(hit.lean,wave.lean)>45) bad.add(hit.c.name+" tombou");
                }
                OceanCurrents.setEnabled(true);
                test.assertTrue(bad.isEmpty(),"pancada: "+bad);
                test.succeed();
                return;
            }
            var fleet=rounds.get(round);
            if(k==260 && round>0) for(var s:fleet) {
                var p=s.c.at();
                if(round==1) WaterCue.send(l,new WaterCue(p.x-20-ShipTrialsHalf(s),p.z,0,0,9,4.6f));
                else WaterCue.send(l,new WaterCue(p.x-16-ShipTrialsHalf(s),p.z,1,0,10,3));
            }
            if(k>=180) for(var s:fleet) s.at(k-260);
            if(k>260 && round>0) for(var s:fleet) { var p=s.c.at(); crest[0]=Math.max(crest[0],LiveWater.height(l,p.x-3,p.z,l.getGameTime())); }
            if(k>=260 && k<=420 && k%20==0) { var s=fleet.get(0); var p=s.c.at(); say("pancada %d tique %d corsario de lado: agua viva %.2f, anda %.2f m/s, tilt %.0f, %d pedacos, %.0f us",round,k-260,LiveWater.height(l,p.x,p.z,l.getGameTime()),speed(s.c).x,tilt(s.c),LiveWater.tiles(l),LiveWater.cost); }
            if(k==699) for(var s:fleet) OpenSea.drop(s.c.ship);
        });
    }
    private static double ShipTrialsHalf(Shove s) { var b=s.c.ship.boundingBox(); return (b.maxX()-b.minX())/2; }

    /** Under way with and without the water that moves: the bow wave must not cost the ship her speed or her trim. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="agua2",timeoutTicks=3000)
    public static void viagem(GameTestHelper test) {
        if(skip(test,"viagem")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        double[][] seen=new double[2][5];
        OpenSea.Craft[] c={null,null};
        run(test,1400,t->{
            int round=Math.min(1,t/700),k=t-700*round;
            if(k==0) {
                set("hulls",round==1);
                c[0]=new OpenSea.Craft("corsario",corsair(l,130,90,90,false).ship,1307);
                c[1]=new OpenSea.Craft("aberto",OpenSea.launch(l,"aberto",new BlockPos(130,SEA,200),OpenSea.hull("aberto")).ship,200);
            }
            // The same pull for both rounds, forward along x.
            if(k>120 && k<560) for(int i=0;i<2;i++) RigidBodyHandle.of(c[i].ship).addLinearAndAngularVelocity(new Vector3d(i==0?.34:.26,0,0),new Vector3d());
            if(k>300 && k<560) { seen[round][0]+=speed(c[0]).x/259; seen[round][1]+=speed(c[1]).x/259; seen[round][2]=Math.max(seen[round][2],tilt(c[0])); seen[round][3]+=c[0].ride(l)/259;
                for(int d=8;d<34;d++) { var p=c[0].at(); seen[round][4]=Math.max(seen[round][4],Math.abs(LiveWater.height(l,p.x-10,p.z+d,l.getGameTime()))); } }
            if(k==699) { for(var x:c) OpenSea.drop(x.ship); say("viagem %s: corsario %.2f m/s, casco aberto %.2f m/s, inclinou ate %.1f, altura %.2f, rastro de ate %.2f blocos, %d pedacos, %.0f us (ao lado %.0f)",round==0?"sem":"com",seen[round][0],seen[round][1],seen[round][2],seen[round][3],seen[round][4],LiveWater.tiles(l),LiveWater.cost,LiveWater.beside); }
            if(t<1400) return;
            set("hulls",true);
            OceanCurrents.setEnabled(true);
            test.assertTrue(seen[1][0]>seen[0][0]*.88 && seen[1][1]>seen[0][1]*.85,"a propria onda freou o navio");
            test.assertTrue(seen[1][2]<seen[0][2]+6,"a propria onda inclinou o navio");
            test.assertTrue(seen[1][4]>.12,"navio sem rastro");
            test.succeed();
        });
    }

    /** A hull that falls into the sea throws the water aside and rocks the boat next to it. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="agua3",timeoutTicks=2000)
    public static void queda(GameTestHelper test) {
        if(skip(test,"queda")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        OpenSea.Craft[] c={null,null};
        double[] top={0,0,0};
        run(test,600,t->{
            if(t==0) c[1]=OpenSea.launch(l,"bote",new BlockPos(275,SEA,150),OpenSea.hull("bote"));
            if(t==200) c[0]=OpenSea.launch(l,"gigante",new BlockPos(230,SEA+16,150),OpenSea.box(15,8,31,net.minecraft.world.level.block.Blocks.OAK_PLANKS));
            if(t>205) {
                var p=c[1].at();
                top[0]=Math.max(top[0],Math.abs(LiveWater.height(l,p.x,p.z,l.getGameTime())));
                top[1]=Math.max(top[1],Math.abs(speed(c[1]).x));
                if(t<460 && t%20==0) say("queda %d: agua viva ao lado %.2f, bote %.2f m/s, casco y %.1f, %d pedacos",t,LiveWater.height(l,p.x,p.z,l.getGameTime()),speed(c[1]).x,c[0].at().y,LiveWater.tiles(l));
            }
            if(t<600) return;
            say("queda: onda de ate %.2f no bote, que andou a ate %.2f m/s; o casco que caiu boia a %.1f",top[0],top[1],c[0].ride(l));
            boolean floats=!c[0].ship.isRemoved() && c[0].at().y>SEA-6;
            for(var x:c) OpenSea.drop(x.ship);
            OceanCurrents.setEnabled(true);
            test.assertTrue(top[0]>.4,"a queda nao fez onda: "+top[0]);
            test.assertTrue(floats,"o casco afundou");
            test.succeed();
        });
    }

    /** Small things: an item, a boat, a pig and a cannonball's worth of splash. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="agua4",timeoutTicks=2000)
    public static void miudos(GameTestHelper test) {
        if(skip(test,"miudos")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var e=new Entity[3];
        var from=new Vec3[3];
        double[] ring={0,0,0},best={-9,-9,-9};
        var shot=new Entity[1];
        run(test,560,t->{
            if(t==0) {
                var i=new ItemEntity(l,250,SEA,60,new ItemStack(Items.OAK_PLANKS)); i.setUnlimitedLifetime(); i.setNeverPickUp(); i.setDeltaMovement(Vec3.ZERO); e[0]=i;
                e[1]=new Boat(l,250,SEA,90);
                var chest=new net.minecraft.world.entity.vehicle.ChestBoat(l,250,SEA,120); e[2]=chest;
                for(var x:e) l.addFreshEntity(x);
            }
            if(t==150) { for(int i=0;i<3;i++) { from[i]=e[i].position(); WaterCue.send(l,new WaterCue(from[i].x-12,from[i].z,1,0,7,2.5f)); } }
            if(t>150 && t<300) for(int i=0;i<3;i++) best[i]=Math.max(best[i],e[i].getX()-from[i].x);
            if(t==400) {
                for(int i=0;i<3;i++) say("miudos %s foi ate %.1f blocos com a onda, parou a %.1f, y %.1f",e[i].getType().toShortString(),best[i],e[i].getX()-from[i].x,e[i].getY());
                // A sandbag from the masthead.
                var b=new FallingBlockEntity(EntityType.FALLING_BLOCK,l); b.setPos(300,SEA+22,200); l.addFreshEntity(b);
                var tnt=new PrimedTnt(l,300,SEA+.5,100,null); tnt.setFuse(20); l.addFreshEntity(tnt);
                // A shot from Create Big Cannons that misses.
                var kind=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("createbigcannons:shot"));
                shot[0]=kind.map(k->k.create(l)).orElse(null);
                if(shot[0]!=null) { shot[0].setPos(280,SEA+12,30); shot[0].setDeltaMovement(new Vec3(2.4,-1.1,0)); l.addFreshEntity(shot[0]); }
            }
            if(t>400) for(int d=2;d<14;d++) { ring[0]=Math.max(ring[0],Math.abs(LiveWater.height(l,300+d,200,l.getGameTime()))); ring[1]=Math.max(ring[1],Math.abs(LiveWater.height(l,300+d,100,l.getGameTime()))); }
            if(t>400) for(int x=282;x<345;x+=2) ring[2]=Math.max(ring[2],Math.abs(LiveWater.height(l,x,30,l.getGameTime())));
            if(t<560) return;
            say("miudos: saco que caiu fez onda de %.2f, a dinamite de %.2f, a bala de canhao de %.2f%s",ring[0],ring[1],ring[2],shot[0]==null?" (sem o mod)":"");
            if(shot[0]!=null && ring[2]<.2) bad(test,"bala de canhao sem anel");
            var bad=new ArrayList<String>();
            if(best[0]<1) bad.add("item nao foi");
            if(Math.max(best[1],best[2])<1.5) bad.add("barco nao foi");
            if(ring[0]<.1) bad.add("queda sem anel");
            if(ring[1]<.4) bad.add("explosao sem onda");
            for(var x:e) x.discard();
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"miudos: "+bad);
            test.succeed();
        });
    }

    /** Four giants and eight ships in the same water. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="agua5",timeoutTicks=3200)
    public static void peso(GameTestHelper test) {
        if(skip(test,"peso")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var ships=new ArrayList<CrewShip>();
        var beasts=new ArrayList<Giant>();
        double[] worst={0,0,0};
        // A real server rests between two ticks, and that is when the water is worked out. The test server never rests by itself.
        var tick=List.of(new ArrayList<Double>(),new ArrayList<Double>());
        int[] now={0};
        long[] begun={0};
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Pre> pre=e->begun[0]=System.nanoTime();
        java.util.function.Consumer<net.neoforged.neoforge.event.tick.ServerTickEvent.Post> post=e->{
            int t=now[0];
            if(t<900 || t>=2100) return;
            if(t<1500 || t>1600) tick.get(t<1500?0:1).add((System.nanoTime()-begun[0])/1e6);
            try { Thread.sleep(12); } catch(InterruptedException stop) { Thread.currentThread().interrupt(); }
        };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,false,net.neoforged.neoforge.event.tick.ServerTickEvent.Pre.class,pre);
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,post);
        // Who takes the time: looks at the server thread every other millisecond.
        var seen=List.of(new HashMap<String,Integer>(),new HashMap<String,Integer>());
        int[] looks={0,0};
        var thread=Thread.currentThread();
        var spy=new Thread(()->{
            while(now[0]<2100) {
                int t=now[0],k=t<1500?0:1;
                if(t>900 && (t<1500 || t>1600)) {
                    var names=new HashSet<String>();
                    boolean rests=false;
                    for(var f:thread.getStackTrace()) {
                        rests|=f.getMethodName().equals("sleep");
                        if(f.getClassName().startsWith("com.toin") || f.getClassName().startsWith("dev.ryanhcode")) names.add(f.getClassName().replaceAll(".*\\.","")+"."+f.getMethodName());
                    }
                    if(!rests) { looks[k]++; for(var n:names) seen.get(k).merge(n,1,Integer::sum); }
                }
                try { Thread.sleep(2); } catch(InterruptedException stop) { return; }
            }
        },"olheiro");
        spy.setDaemon(true); spy.start();
        run(test,2100,t->{
            // The same ships and giants once more, on the ocean as it was before.
            if(t==1500) set("enabled",false);
            now[0]=t;
            if(t==0) for(int i=0;i<4;i++) ships.add(corsair(l,220+(i%2)*110,70+(i/2)*140,45*i,true));
            if(t==200) for(var name:List.of("baleia","krakhul","tartaruga","cipactra")) {
                var g=Giants.spawn(l,Kind.get(name),new Vec3(260+beasts.size()*30,SEA,110+beasts.size()*30),beasts.size()*90,true);
                if(g!=null) beasts.add(g);
            }
            if(t%100==0 && t>0) say("peso %d: %d pedacos em movimento, o jogo espera %.0f us, ao lado %.0f us (corpos %.0f), crista %.2f, gigantes %d",t,LiveWater.tiles(l),LiveWater.cost,LiveWater.beside,LiveWater.pressing,LiveWater.peak(l),beasts.size());
            // Asking for the water in here waits for it, so the ticks that are timed go without.
            if(t>500 && t<900) { worst[0]=Math.max(worst[0],LiveWater.cost); worst[1]=Math.max(worst[1],LiveWater.tiles(l)); worst[2]=Math.max(worst[2],LiveWater.peak(l)); }
            if(t>300 && t%240==0) for(var g:beasts) g.act(1+(t/240)%3);
            if(t<2100) return;
            set("enabled",true);
            for(int i=0;i<2;i++) { var all=tick.get(i); Collections.sort(all); say("peso: servidor inteiro %s agua viva, mediana %.2f p95 %.2f pico %.2f ms por tique",i==0?"com":"sem",all.get(all.size()/2),all.get(all.size()*95/100),all.getLast()); }
            for(int k=0;k<2;k++) { int all=looks[k]; double mean=tick.get(k).stream().mapToDouble(x->x).average().orElse(0); int j=k;
                seen.get(k).entrySet().stream().sorted((a,b)->b.getValue()-a.getValue()).limit(48).forEach(e->say("quem %s %.2f ms %s",j==0?"com":"sem",e.getValue()*mean/all,e.getKey())); }
            say("peso: no pior momento %.0f us por tique com %.0f pedacos, crista de %.2f",worst[0],worst[1],worst[2]);
            for(var g:beasts) g.discard();
            for(var s:ships) { s.disband(); OpenSea.drop(s.ship); }
            test.assertTrue(worst[0]<600,"a agua pesa "+worst[0]+" us");
            test.assertTrue(worst[2]>.3,"os gigantes nao mexem a agua");
            test.succeed();
        });
    }
}
