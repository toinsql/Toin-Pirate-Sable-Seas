package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.NavalPhysics;
import com.toin.piratesableseas.navigation.CrewRig;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.registry.ModBlocks;
import com.toin.piratesableseas.surf.*;
import com.toin.piratesableseas.water.*;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

/** O que só aparece com as partes juntas: a onda gigante e o redemoinho contra o casco novo, a âncora, a tripulação e a praia. */
@GameTestHolder("sableseas_junto")
@PrefixGameTestTemplate(false)
public final class JointTrials {
    private static final int SEA=63;
    private static void say(String f,Object... a) { System.out.println("JUNTO "+String.format(Locale.ROOT,f,a)); }
    private static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.jointTrials","");
        if(chosen.isEmpty() || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    private static void run(GameTestHelper test,int length,IntConsumer step) {
        for(int t=0;t<=length;t++) { int now=t; test.runAfterDelay(40+t,()->step.accept(now)); }
    }
    /** The same two swells that the event sends: the dip and the wall. Travels to +x or +z. */
    private static void wall(ServerLevel l,double x,double z,double dx,double dz) {
        long born=l.getGameTime()+20;
        SeaSwell.add(l,new SeaSwell.Swell(900_001,SeaSwell.Shape.WALL,x,z,dx*.82,dz*.82,15,24,150,born,590));
        SeaSwell.add(l,new SeaSwell.Swell(910_001,SeaSwell.Shape.WALL,x+dx*46,z+dz*46,dx*.82,dz*.82,-2.6,20,135,born,590));
    }
    private static CrewShip corsair(ServerLevel l,double x,double z,float heading,boolean crew) {
        var s=ShipLauncher.launch(l,ResourceLocation.parse("sableseas:corsair"),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
        if(crew) return s;
        s.disband();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.canvas(be)) CrewRig.set(be,0);
        return s;
    }
    /** How deep a hull sits, against how deep it sits in ordinary waves. */
    private static final class Ride {
        final OpenSea.Craft c; double calm; int n; double deepest=1e9,highest=-1e9,top=-1e9,worstUp=1,flood; int sunk,worst;
        Ride(OpenSea.Craft c) { this.c=c; }
        void at(ServerLevel l,int t,boolean before) {
            if(c.ship.isRemoved()) return;
            double ride=c.ride(l);
            if(before) { calm+=ride; n++; return; }
            double d=ride-calm/n;
            if(d<deepest) { deepest=d; worst=t; }
            highest=Math.max(highest,d);
            top=Math.max(top,c.at().y);
            worstUp=Math.min(worstUp,c.up());
            flood=Math.max(flood,c.water(l));
            // The centre under water that is not over the deck of the wave.
            sunk=d<-4?sunk+1:0;
        }
        @Override public String toString() {
            return String.format(Locale.ROOT,"%s: subiu ate y %.1f, afundou ate %.1f na onda (tick %d), saltou ate %.1f, inclinou ate %.0f graus, agua ate %.1f",c.name,top,deepest,worst,highest,Math.toDegrees(Math.acos(Math.clamp(worstUp,-1,1))),flood);
        }
    }

    /** Hulls of every kind over the giant wave. Water holds them up all the way to its crest. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto1",timeoutTicks=2000)
    public static void onda(GameTestHelper test) {
        if(skip(test,"onda")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var fleet=new ArrayList<Ride>();
        double[] crest={0};
        run(test,1100,t->{
            if(t==0) {
                fleet.add(new Ride(new OpenSea.Craft("corsario de proa",corsair(l,300,70,90,false).ship,1307)));
                fleet.add(new Ride(new OpenSea.Craft("corsario de lado",corsair(l,300,150,0,false).ship,1307)));
                int i=0;
                for(var kind:List.of("jangada","bote","aberto","lajes","gigante")) fleet.add(new Ride(OpenSea.launch(l,kind,new BlockPos(250,SEA,30+45*i++),OpenSea.hull(kind))));
            }
            if(t==300) wall(l,60,160,1,0);
            if(t>150 && t<=300) for(var r:fleet) r.at(l,t,true);
            if(t>300) for(var r:fleet) { r.at(l,t,false); var p=r.c.at(); crest[0]=Math.max(crest[0],OpenSea.height(l,p.x,p.z)); }
            if(t>480 && t<700 && t%20==0) { var c=fleet.getFirst().c; var p=c.at(); say("onda %d corsario de proa y %.1f mar %.1f prumo %.2f",t,p.y,OpenSea.height(l,p.x,p.z),c.up()); }
            if(t<1100) return;
            say("onda: crista passou a y %.1f",crest[0]);
            var bad=new ArrayList<String>();
            for(var r:fleet) {
                say("onda %s",r);
                if(crest[0]<72) bad.add("a onda nao chegou: "+crest[0]);
                boolean big=r.c.blocks>1000;
                if(r.c.ship.isRemoved() || r.deepest<(big?-6:-4.5)) bad.add(r.c.name+" afundou "+r.deepest);
                if(r.c.name.endsWith("proa") && r.worstUp<.7) bad.add("de proa tombou");
                if(r.c.name.contains("corsario") && r.c.up()<.8) bad.add(r.c.name+" nao se endireitou "+r.c.up());
                OpenSea.drop(r.c.ship);
            }
            OceanCurrents.setEnabled(true);
            SeaSwell.forget(l);
            test.assertTrue(bad.isEmpty(),"onda gigante: "+bad);
            test.succeed();
        });
    }

    /** At anchor when it comes, in the shallows and over deep ground. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto2",timeoutTicks=2400)
    public static void fundeado(GameTestHelper test) {
        if(skip(test,"fundeado")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var fleet=new ArrayList<Ride>();
        var capstans=new ArrayList<AnchorBlockEntity>();
        run(test,1500,t->{
            if(t==0) for(int x:new int[]{144,250}) for(int z:new int[]{80,140,200}) {
                var c=OpenSea.launch(l,"ancorado a "+(SEA-1-OpenSea.floor(x))+" de fundo, "+z,new BlockPos(x,SEA,z),OpenSea.moored());
                fleet.add(new Ride(c));
                capstans.add(OpenSea.capstan(l,c));
            }
            if(t==60) for(var a:capstans) OpenSea.connect(l,a,ModBlocks.ANCHOR_HEAD_SMALL.get());
            if(t==90) for(var a:capstans) if(a.hasRope()) a.toggle();
            if(t==600) wall(l,30,140,1,0);
            if(t>450 && t<=600) for(var r:fleet) r.at(l,t,true);
            if(t>600) for(var r:fleet) r.at(l,t,false);
            if(t<1500) return;
            var bad=new ArrayList<String>();
            int over=0;
            for(int i=0;i<fleet.size();i++) {
                var r=fleet.get(i); var a=capstans.get(i);
                say("fundeado %s; cabo %s %.1f, %s",r,a.hasRope()?"inteiro":"PERDIDO",a.getRopeLength(),a.getAnchorState());
                if(r.c.ship.isRemoved()) bad.add(r.c.name+" sumiu");
                // An open boat this small may well go over, moored or not, as in a storm. The mooring must not be what drowns them all.
                else if(r.c.up()<.6) over++;
                if(r.deepest<-6) bad.add(r.c.name+" foi puxado pra baixo "+r.deepest);
                if(!a.hasRope()) bad.add(r.c.name+" perdeu o cabo");
                OpenSea.drop(r.c.ship);
            }
            SeaSwell.forget(l);
            say("fundeado: %d de %d barquinhos acabaram virados",over,fleet.size());
            if(over>fleet.size()/2) bad.add(over+" virados");
            test.assertTrue(bad.isEmpty(),"ancora na onda gigante: "+bad);
            test.succeed();
        });
    }

    /** A crew sees the wall of water and turns to meet it. A whirlpool they sail around, or out of. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto3",timeoutTicks=2600)
    public static void capitao(GameTestHelper test) {
        if(skip(test,"capitao")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        CrewShip[] s={null,null};
        Ride[] r={null,null};
        double[] seen={0,1e9};
        run(test,2000,t->{
            if(t==0) for(int i=0;i<2;i++) {
                s[i]=corsair(l,300,90+130*i,0,true);
                r[i]=new Ride(new OpenSea.Craft("corsario "+(i==0?"com ordens":"em patrulha"),s[i].ship,1307));
            }
            for(var x:r) x.at(l,t,t<=200);
            if(t==200) wall(l,40,160,1,0);
            if(t>200 && t<800) for(var x:s) {
                double crest=40+.82*Math.max(0,t-220),d=x.position().x-crest;
                if(d<4 && d>-4) { double bow=Math.abs(Seamanship.x(x.heading())); seen[0]=Math.max(seen[0],1-bow); say("capitao %d: crista no navio, rumo %.0f, de frente %.2f",t,x.heading(),bow); }
            }
            if(t==1000) {
                SeaSwell.forget(l);
                // It opens thirty blocks from the second ship, on the side where the sea has room.
                var p=s[1].position();
                SeaSwell.add(l,new SeaSwell.Swell(77,SeaSwell.Shape.FUNNEL,p.x>300?p.x-30:p.x+30,Math.clamp(p.z,60,260),0,0,9,17,0,l.getGameTime(),900));
            }
            if(t>1100 && t<1850) for(var w:SeaSwell.in(l)) if(w.id()==77) seen[1]=Math.min(seen[1],Math.hypot(s[1].position().x-w.x(),s[1].position().z-w.z()));
            if(t%100==0) for(var x:s) say("capitao %d %s",t,ShipTrials.state(x));
            if(t<2000) return;
            var bad=new ArrayList<String>();
            for(var x:r) { say("capitao %s",x); if(x.worstUp<.7) bad.add(x.c.name+" tombou"); }
            double far=1e9;
            for(var w:SeaSwell.in(l)) far=Math.hypot(s[1].position().x-w.x(),s[1].position().z-w.z());
            say("capitao: na crista faltou %.2f pra ficar de frente; do redemoinho passou a %.0f e acabou a %.0f blocos",seen[0],seen[1],far);
            if(seen[0]>.3) bad.add("pegou a onda de lado");
            if(seen[1]<20) bad.add("entrou no redemoinho");
            for(var x:s) { if(!x.active()) bad.add("perdeu a tripulacao"); x.disband(); OpenSea.drop(x.ship); }
            SeaSwell.forget(l);
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"capitao: "+bad);
            test.succeed();
        });
    }

    /** The giant wave reaches a beach: the sea calms down over the shoal and the breakers take over. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto4",timeoutTicks=5200)
    public static void praia(GameTestHelper test) {
        if(skip(test,"praia")) return;
        var l=test.getLevel();
        int[] far={60,44,30,20,12,6};
        double[][] top=new double[2][far.length];
        double[] jump={0},was=new double[far.length];
        var item=new ItemEntity[1];
        var ship=new Ride[1];
        BeachTrials.play(test,1500,t->{
            if(t==0) {
                for(var row:top) Arrays.fill(row,-1e9);
                item[0]=new ItemEntity(l,BeachTrials.MIDDLE-30,SEA,BeachTrials.SHORE-25,new ItemStack(Items.OAK_PLANKS));
                item[0].setUnlimitedLifetime(); item[0].setNeverPickUp(); item[0].setDeltaMovement(Vec3.ZERO);
                l.addFreshEntity(item[0]);
                ship[0]=new Ride(new OpenSea.Craft("corsario a 60 da praia",corsair(l,BeachTrials.MIDDLE+40,BeachTrials.SHORE-60,0,false).ship,1307));
            }
            ship[0].at(l,t,t<=600);
            if(t==600) wall(l,BeachTrials.MIDDLE,BeachTrials.SHORE-230,0,1);
            for(int i=0;i<far.length;i++) {
                double y=GerstnerOcean.getVisualSurfaceHeight(l,BeachTrials.MIDDLE,BeachTrials.SHORE-far[i],l.getGameTime(),0)-SEA;
                int which=t<=600?0:1;
                top[which][i]=Math.max(top[which][i],y);
                if(t>0) jump[0]=Math.max(jump[0],Math.abs(y-was[i]));
                was[i]=y;
            }
            if(t<1500) return;
            for(int i=0;i<far.length;i++) say("praia a %d blocos: mar ate %.2f antes, ate %.2f com a onda gigante",far[i],top[0][i],top[1][i]);
            say("praia: maior salto da agua num tick %.2f; %s; tabua foi parar a %.1f da areia",jump[0],ship[0],BeachTrials.SHORE-item[0].getZ());
            var bad=new ArrayList<String>();
            if(top[1][0]<6) bad.add("a onda gigante nao chegou perto da praia");
            if(top[1][3]<top[0][3]+.8) bad.add("a praia nao sentiu a onda gigante");
            if(jump[0]>2.2) bad.add("a agua deu um salto de "+jump[0]);
            if(ship[0].c.up()<.7) bad.add("o corsario ficou tombado");
            item[0].discard();
            OpenSea.drop(ship[0].c.ship);
            SeaSwell.forget(l);
            test.assertTrue(bad.isEmpty(),"onda gigante na praia: "+bad);
            test.succeed();
        });
    }

    private static long begun;
    private static volatile List<Double> whole;
    private static boolean watching;
    /** Real time of a whole server tick, physics and all. */
    private static void watch() {
        if(watching) return;
        watching=true;
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e)->{ begun=System.nanoTime(); });
        bus.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e)->{ var w=whole; if(w!=null) w.add((System.nanoTime()-begun)/1e6);
            // A real server rests between two ticks, and that is when the water is worked out beside it.
            if(rests) try { Thread.sleep(12); } catch(InterruptedException stop) { Thread.currentThread().interrupt(); } });
    }
    private static boolean rests;
    @SuppressWarnings("unchecked") private static <T> void water(String name,T value) {
        try { var f=WaterConfig.class.getDeclaredField(name); f.setAccessible(true); ((ModConfigSpec.ConfigValue<T>)f.get(null)).set(value); }
        catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void tell(String what,List<Double> v) { if(!v.isEmpty()) say("custo %s: mediana %.3f p95 %.3f pico %.3f ms por tick",what,at(v,.5),at(v,.95),at(v,1)); }

    /** Everything that asks about the sea at once: eight hulls, two of them with crews, on a beach under a giant wave, with a whirlpool and six giants. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto5",timeoutTicks=5200)
    public static void custo(GameTestHelper test) {
        if(skip(test,"custo")) return;
        var l=test.getLevel();
        var hulls=new ArrayList<OpenSea.Craft>();
        var crews=new ArrayList<CrewShip>();
        var beasts=new ArrayList<com.toin.piratesableseas.giants.Giant>();
        List<Double> calm=new ArrayList<>(),rough=new ArrayList<>(),fleet=new ArrayList<>(),giants=new ArrayList<>(),empty=new ArrayList<>(),ships=new ArrayList<>(),all=new ArrayList<>();
        watch();
        Sampler[] eye={null};
        BeachTrials.play(test,1900,t->{
            if(t==701 || t==1201) eye[0]=new Sampler();
            if(t==1099 || t==1899) eye[0].tell(t<1200?"com 8 navios":"com tudo");
            // The water that moves has a measure of its own, in tudo.
            if(t==0) { whole=null; water("enabled",false); }
            if(t==150) whole=empty;
            if(t==400) {
                whole=null;
                int i=0;
                for(var kind:List.of("gigante","pesado","aberto","forro","lajes","jangada")) { hulls.add(OpenSea.launch(l,kind,new BlockPos(BeachTrials.X+40+(i%3)*70,SEA,BeachTrials.SHORE-32-(i/3)*50),OpenSea.hull(kind))); i++; }
                for(int k=0;k<2;k++) { var s=corsair(l,BeachTrials.X+70+k*90,BeachTrials.SHORE-130,-90,true); crews.add(s); hulls.add(new OpenSea.Craft("corsario",s.ship,1307)); }
            }
            if(t==700) whole=ships;
            if(t==1100) {
                whole=null;
                int i=0;
                for(var name:List.of("baleia","tartaruga","krakhul","cipactra","boiuna","arraia")) {
                    var g=com.toin.piratesableseas.giants.Giants.spawn(l,com.toin.piratesableseas.giants.Kind.get(name),new Vec3(BeachTrials.X+50+(i%3)*70,SEA-4,60+(i/3)*50),i*60,true);
                    i++;
                    if(g==null) { say("custo: sem %s",name); continue; }
                    g.setCustomName(net.minecraft.network.chat.Component.literal(name));
                    beasts.add(g);
                }
                wall(l,BeachTrials.MIDDLE,BeachTrials.SHORE-230,0,1);
                SeaSwell.add(l,new SeaSwell.Swell(78,SeaSwell.Shape.FUNNEL,BeachTrials.MIDDLE,BeachTrials.SHORE-150,0,0,9,17,0,l.getGameTime(),800));
            }
            if(t==1200) whole=all;
            if(t>700 && t<1900) {
                var kept=whole;
                // The same work once more, by itself. It must not count for the whole tick, so that gets it back.
                long begin=System.nanoTime();
                for(var c:hulls) if(!c.ship.isRemoved()) { ShipFloodManager.tick(l,c.ship,l.getGameTime()); NavalPhysics.tick(l,c.ship); }
                long spent=System.nanoTime()-begin;
                begun+=spent;
                if(kept==ships) calm.add(spent/1e6);
                if(kept==all) { rough.add(spent/1e6); giants.add(com.toin.piratesableseas.giants.Giants.cost/1000); }
                fleet.add(CrewFleet.of(l).cost/1000);
            }
            if(t<1900) return;
            whole=null;
            water("enabled",true);
            tell("de 8 cascos na praia",calm);
            tell("dos mesmos 8 com onda gigante e redemoinho",rough);
            tell("das 2 tripulacoes",fleet);
            tell("de "+beasts.size()+" gigantes nadando",giants);
            tell("do servidor inteiro, praia vazia",empty);
            tell("do servidor inteiro, com 8 navios, 2 com tripulacao",ships);
            tell("do servidor inteiro, com navios, gigantes, onda gigante e redemoinho",all);
            say("custo medido com %d nucleos, %s",Runtime.getRuntime().availableProcessors(),System.getProperty("os.arch"));
            for(var s:crews) s.disband();
            for(var c:hulls) OpenSea.drop(c.ship);
            for(var g:beasts) g.discard();
            SeaSwell.forget(l);
            test.assertTrue(at(rough,.95)<2,"passou de 2 ms: "+at(rough,.95));
            test.assertTrue(beasts.size()>=5,"faltaram gigantes");
            test.succeed();
        });
    }

    private static CrewShip crewed(ServerLevel l,String kind,double x,double z,float heading) {
        return ShipLauncher.launch(l,ResourceLocation.parse("sableseas:"+kind),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API).orElseThrow();
    }
    private static double lean(CrewShip s) { return Math.toDegrees(Math.acos(Math.clamp(s.ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y,-1,1))); }
    private static double speed(CrewShip s) { return RigidBodyHandle.of(s.ship).getLinearVelocity(new Vector3d()).length(); }

    /** The small and the new ones over the giant wave, with their crews at work. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto6",timeoutTicks=2400)
    public static void frota(GameTestHelper test) {
        if(skip(test,"frota")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var kinds=List.of("canoe","skiff","fisher","solo","thief","cutter","tug","longship","junk","galley");
        class One { final CrewShip s; final Ride r; final int crew; double worst; int over; final Map<net.minecraft.world.entity.Mob,String> gone=new HashMap<>(); final List<net.minecraft.world.entity.Mob> men=new ArrayList<>(); One(CrewShip s,Ride r,int crew) { this.s=s; this.r=r; this.crew=crew; } }
        var fleet=new ArrayList<One>();
        double[] crest={0};
        run(test,1200,t->{
            if(t==0) { int i=0; for(var kind:kinds) { var s=crewed(l,kind,300+(i%2)*70,45+(i/2)*54,90); fleet.add(new One(s,new Ride(new OpenSea.Craft(kind,s.ship,500)),s.sailors.size())); i++; } }
            if(t==260) wall(l,60,160,1,0);
            for(var o:fleet) if(!o.s.ship.isRemoved()) {
                if(t>120 && t<=260) o.r.at(l,t,true);
                if(t>260) { o.r.at(l,t,false); double d=lean(o.s); o.worst=Math.max(o.worst,d); if(d>70) o.over++; var p=o.r.c.at(); crest[0]=Math.max(crest[0],OpenSea.height(l,p.x,p.z)); }
            }
            // The guard and the thieves fight as always. Only those the sea takes count.
            for(var o:fleet) {
                if(t==200) for(var x:o.s.sailors) if(x.mob!=null) o.men.add(x.mob);
                for(var m:o.men) if((!m.isAlive() || m.isRemoved()) && !o.gone.containsKey(m)) {
                    var by=m.getLastDamageSource();
                    o.gone.put(m,by==null?"sumiu":by.getMsgId()+(by.getEntity()!=null?" por "+by.getEntity().getType().toShortString():"")+" "+m.getRemovalReason()+" t"+t+" y"+(int)m.getY());
                }
            }
            if(t<1200) return;
            var bad=new ArrayList<String>();
            say("frota: crista passou a y %.1f",crest[0]);
            for(var o:fleet) {
                int left=o.s.ship.isRemoved()?0:(int)o.s.sailors.stream().filter(x->x.mob==null || x.mob.isAlive()).count();
                say("frota %s | tripulacao %d de %d, agora a %.0f graus e %.1f m/s, %d tiques deitado, agua %.1f",o.r,left,o.crew,lean(o.s),speed(o.s),o.over,o.r.c.water(l));
                if(o.s.ship.isRemoved() || o.r.deepest<-6) bad.add(o.r.c.name+" afundou "+o.r.deepest);
                if(lean(o.s)>45) bad.add(o.r.c.name+" ficou tombado "+lean(o.s));
                long sea=o.gone.values().stream().filter(w->w.startsWith("drown") || w.startsWith("fall") || w.startsWith("inWall") || w.startsWith("sumiu")).count();
                if(!o.gone.isEmpty()) say("frota %s perdeu: %s",o.r.c.name,o.gone.values());
                if(sea>1) bad.add(o.r.c.name+" perdeu "+sea+" pro mar");
                o.s.disband(); OpenSea.drop(o.s.ship);
            }
            if(crest[0]<72) bad.add("a onda nao chegou");
            OceanCurrents.setEnabled(true); SeaSwell.forget(l);
            test.assertTrue(bad.isEmpty(),"frota na onda gigante: "+bad);
            test.succeed();
        });
    }

    /** The water that a blow sets moving against the new hulls, from the side: it takes them along, and the captains turn to meet it. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto7",timeoutTicks=2600)
    public static void vaga(GameTestHelper test) {
        if(skip(test,"vaga")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        var kinds=List.of("canoe","skiff","fisher","thief","tug","longship","galleon");
        class One { final CrewShip s; final String name; double lean,fast=-99,far,way; Vector3d from; int turned=-1; double least=180; One(CrewShip s,String n) { this.s=s; name=n; } }
        var fleet=new ArrayList<One>();
        double[] crest={0};
        run(test,900,t->{
            if(t==0) { int i=0; for(var kind:kinds) { var s=crewed(l,kind,330,40+40*i++,0); fleet.add(new One(s,kind)); } }
            for(var o:fleet) {
                if(o.s.ship.isRemoved()) continue;
                var p=o.s.position();
                if(t==240) { o.from=new Vector3d(p.x,p.y,p.z); o.way=RigidBodyHandle.of(o.s.ship).getLinearVelocity(new Vector3d()).x; double b=o.s.length(); WaterCue.send(l,new WaterCue(p.x-26-b/2,p.z,1,0,10,3.4f)); }
                if(t<=240) continue;
                o.lean=Math.max(o.lean,lean(o.s)); o.fast=Math.max(o.fast,RigidBodyHandle.of(o.s.ship).getLinearVelocity(new Vector3d()).x); o.far=Math.max(o.far,p.x-o.from.x);
                crest[0]=Math.max(crest[0],LiveWater.height(l,p.x,p.z,l.getGameTime()));
                if(o.s.pilot.meeting()) { if(o.turned<0) o.turned=t-240; }
            }
            if(t<900) return;
            var bad=new ArrayList<String>();
            int met=0;
            for(var o:fleet) {
                say("vaga %s: levado %.1f blocos, ia a %.1f e foi ate %.1f m/s pro lado da onda, inclinou %.0f, no fim %.0f graus, capitao virou no tique %d, tripulacao %d",o.name,o.far,o.way,o.fast,o.lean,lean(o.s),o.turned,o.s.sailors.size());
                if(o.turned>=0) met++;
                if(o.fast>14) bad.add(o.name+" voou");
                if(lean(o.s)>30) bad.add(o.name+" nao se endireitou");
                // Who puts the bow to it sails against the push. The hulls without a crew are measured in WaterTrials.
                // Under sail she may already run against the wave, so what counts is how much of that the water took away, or how far it laid her over.
                if(o.turned<0 && o.fast-o.way<.3 && o.lean<6) bad.add("a agua nao empurrou "+o.name);
                o.s.disband(); OpenSea.drop(o.s.ship);
            }
            say("vaga: crista ate %.2f junto dos cascos, %d de %d capitaes viraram",crest[0],met,fleet.size());
            if(met<fleet.size()/2) bad.add("so "+met+" capitaes reagiram");
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"vaga: "+bad);
            test.succeed();
        });
    }

    /** Two hulls tied side by side, a blow to the water beside them and then the giant wave. The rope and the hulls must live. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto8",timeoutTicks=2400)
    public static void amarrados(GameTestHelper test) {
        if(skip(test,"amarrados")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        OceanCurrents.setEnabled(false);
        CrewShip[] two=new CrewShip[2];
        BlockPos[] ends=new BlockPos[2];
        double[] worst={0,1e9,0,0};
        double[] rope={0};
        int[] lost={-1};
        run(test,1300,t->{
            if(t==0) {
                two[0]=crewed(l,"tug",280,150,90); two[1]=crewed(l,"junk",280,172,90);
                for(var s:two) { s.disband(); for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.canvas(be)) CrewRig.set(be,0); }
            }
            if(t==150) {
                double best=1e9;
                for(var a:bollards(two[0])) for(var b:bollards(two[1])) { double d=post(two[0],a).distance(post(two[1],b)); if(d<best) { best=d; ends[0]=a; ends[1]=b; } }
                rope[0]=best;
                test.assertTrue(ends[0]!=null && CrewRig.moor(l,ends[0],ends[1]),"nao amarrou a "+best);
                say("amarrados: corda de %.1f blocos",best);
            }
            if(t==300) { var p=two[0].position(); WaterCue.send(l,new WaterCue(p.x-10,p.z-30,0,1,11,4)); }
            if(t==520) { var p=two[0].position(); WaterCue.send(l,new WaterCue(p.x,p.z-14,0,0,9,4.6f)); }
            if(t==700) wall(l,60,160,1,0);
            if(t>150) {
                double d=post(two[0],ends[0]).distance(post(two[1],ends[1]));
                worst[0]=Math.max(worst[0],d);
                for(var s:two) { worst[2]=Math.max(worst[2],lean(s)); worst[3]=Math.max(worst[3],speed(s)); }
                if(lost[0]<0 && !CrewRig.moored(l,ends[0])) lost[0]=t;
                if(t%100==0) say("amarrados %d: distancia %.1f, corda %s, inclina %.0f e %.0f, agua viva %.2f",t,d,lost[0]<0?"presa":"solta",lean(two[0]),lean(two[1]),LiveWater.peak(l));
            }
            if(t<1300) return;
            say("amarrados: corda de %.1f esticou ate %.1f, inclinou ate %.0f, ate %.1f m/s, solta em %d",rope[0],worst[0],worst[2],worst[3],lost[0]);
            var bad=new ArrayList<String>();
            if(lost[0]>=0) bad.add("a corda soltou no tique "+lost[0]);
            if(worst[3]>18) bad.add("casco voou a "+worst[3]);
            for(var s:two) { if(s.ship.isRemoved() || lean(s)>40) bad.add("casco tombado"); OpenSea.drop(s.ship); }
            OceanCurrents.setEnabled(true); SeaSwell.forget(l);
            test.assertTrue(bad.isEmpty(),"amarrados: "+bad);
            test.succeed();
        });
    }
    private static Vector3d post(CrewShip s,BlockPos at) { return s.ship.logicalPose().transformPosition(new Vector3d(at.getX()+.5,at.getY()+.5,at.getZ()+.5)); }
    private static List<BlockPos> bollards(CrewShip s) {
        var out=new ArrayList<BlockPos>();
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) if(CrewRig.free(be)) out.add(be.getBlockPos());
        return out;
    }

    /** All of it at once: ten hulls, eight of them with crews, six giants that strike, the giant wave, a whirlpool, and the water moving or not. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="junto9",timeoutTicks=3600)
    public static void tudo(GameTestHelper test) {
        if(skip(test,"tudo")) return;
        var l=test.getLevel();
        OpenSea.sea(l);
        var crews=new ArrayList<CrewShip>();
        var hulls=new ArrayList<OpenSea.Craft>();
        var beasts=new ArrayList<com.toin.piratesableseas.giants.Giant>();
        List<Double> with=new ArrayList<>(),without=new ArrayList<>(),fleet=new ArrayList<>(),giants=new ArrayList<>(),live=new ArrayList<>(),none=new ArrayList<>();
        watch();
        Sampler[] eye={null};
        double[] top={0,0};
        run(test,2300,t->{
            if(t==0) { rests=true; whole=null; }
            if(t==60) whole=none;
            if(t==200) {
                whole=null;
                int i=0;
                for(var kind:List.of("corsair","galleon","longship","thief","fisher","cutter","skiff","junk")) crews.add(crewed(l,kind,150+(i%4)*95,75+(i/4)*120,i++*45));
                hulls.add(OpenSea.launch(l,"aberto",new BlockPos(330,SEA,140),OpenSea.hull("aberto")));
                hulls.add(OpenSea.launch(l,"lajes",new BlockPos(210,SEA,140),OpenSea.hull("lajes")));
            }
            if(t==400) {
                int i=0;
                for(var name:List.of("baleia","tartaruga","krakhul","cipactra","boiuna","arraia")) { var g=com.toin.piratesableseas.giants.Giants.spawn(l,com.toin.piratesableseas.giants.Kind.get(name),new Vec3(190+(i%3)*100,SEA-4,120+(i/3)*90),i*60,true); i++; if(g!=null) beasts.add(g); }
            }
            // The same round twice, the second one on the ocean as it was before the water moved.
            for(int r=0;r<2;r++) {
                int at=600+r*850;
                if(t==at-20) { if(r==1) water("enabled",false); wall(l,60,160,1,0); SeaSwell.add(l,new SeaSwell.Swell(78+r,SeaSwell.Shape.FUNNEL,330,240,0,0,9,17,0,l.getGameTime(),800)); }
                if(t==at+20) { whole=r==0?with:without; eye[0]=new Sampler(); }
                if(t==at+640) { whole=null; eye[0].tell(r==0?"com tudo e agua viva":"com tudo sem agua viva"); }
            }
            if(t>400 && t%240==0) for(var g:beasts) if(!g.isRemoved()) g.act(1+(t/240)%3);
            if(whole==with) { fleet.add(CrewFleet.of(l).cost/1000); giants.add(com.toin.piratesableseas.giants.Giants.cost/1000); live.add(LiveWater.cost/1000); top[0]=Math.max(top[0],LiveWater.beside/1000); }
            if(t<2300) return;
            whole=null; rests=false; water("enabled",true);
            tell("do servidor inteiro, mar vazio",none);
            tell("do servidor inteiro, tudo ligado com agua viva",with);
            tell("do servidor inteiro, tudo ligado sem agua viva",without);
            tell("das 8 tripulacoes",fleet);
            tell("de "+beasts.size()+" gigantes",giants);
            tell("da agua viva no jogo",live);
            say("tudo: a agua viva trabalha ao lado ate %.2f ms, com %d nucleos",top[0],Runtime.getRuntime().availableProcessors());
            int afloat=0;
            for(var s:crews) { if(!s.ship.isRemoved()) { afloat++; s.disband(); OpenSea.drop(s.ship); } }
            for(var c:hulls) if(!c.ship.isRemoved()) OpenSea.drop(c.ship);
            for(var g:beasts) g.discard();
            SeaSwell.forget(l);
            say("tudo: %d de 8 navios com tripulacao ainda a tona",afloat);
            test.assertTrue(at(with,.5)<25,"o servidor inteiro passa de 25 ms: "+at(with,.5));
            test.assertTrue(at(live,.95)<1,"a agua viva pesa "+at(live,.95));
            test.succeed();
        });
    }
    /** Looks over the server's shoulder every two milliseconds: whose code is it in, and in which of our methods. */
    private static final class Sampler extends Thread {
        final Thread server=Thread.currentThread();
        final Map<String,Integer> whose=new HashMap<>(),ours=new HashMap<>(),self=new HashMap<>();
        volatile boolean on=true;
        int busy;
        Sampler() { super("junto-amostras"); setDaemon(true); start(); }
        @Override public void run() {
            while(on) {
                try { Thread.sleep(2); } catch(InterruptedException e) { return; }
                var stack=server.getStackTrace();
                boolean ticking=false,idle=false;
                String mine=null,first=null;
                for(var f:stack) {
                    var c=f.getClassName();
                    if(f.getMethodName().contains("waitUntilNextTick") || f.getMethodName().equals("managedBlock")) idle=true;
                    if(c.endsWith("MinecraftServer") && f.getMethodName().startsWith("tickServer")) ticking=true;
                    if(c.contains("JointTrials") || c.contains("OpenSea")) idle=true;
                    if(f.getMethodName().contains("$sableseas$")) { if(mine==null) mine="mixin "+f.getMethodName(); if(first==null) first="com.toin"; }
                    if(mine==null && c.startsWith("com.toin.")) mine=c.substring(c.lastIndexOf('.')+1)+"."+f.getMethodName();
                    if(first==null && !c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("it.unimi") && !c.startsWith("org.joml") && !c.startsWith("com.google") && !c.startsWith("net.minecraft.")) { var parts=c.split("\\."); first=parts[0]+"."+(parts.length>1?parts[1]:"")+(parts.length>3?"."+parts[2]:""); }
                }
                if(!ticking || idle) continue;
                busy++;
                whose.merge(first==null?"minecraft":first,1,Integer::sum);
                if(mine!=null) ours.merge(mine,1,Integer::sum);
                var top=stack[0];
                self.merge(top.getClassName().substring(top.getClassName().lastIndexOf('.')+1)+"."+top.getMethodName(),1,Integer::sum);
            }
        }
        void tell(String what) {
            on=false;
            for(var e:Map.of("de quem",whose,"nosso",ours,"na ponta",self).entrySet())
                say("perfil %s, %s: %s",what,e.getKey(),e.getValue().entrySet().stream().sorted((a,b)->b.getValue()-a.getValue()).limit(16).map(x->x.getKey()+" "+Math.round(1000.0*x.getValue()/Math.max(1,busy))/10.0+"%").toList());
        }
    }
    private static double at(List<Double> v,double share) { var s=v.stream().sorted().toList(); return s.get(Math.min(s.size()-1,(int)(share*s.size()))); }
    private JointTrials() {}
}
