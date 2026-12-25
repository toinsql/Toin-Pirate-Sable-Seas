package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.navigation.CrewRig;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

/** Navios com tripulação num mar de verdade, sem jogador e sem tela. */
@GameTestHolder("sableseas_ships")
@PrefixGameTestTemplate(false)
public final class ShipTrials {
    private static final int WIDE=352,DEEP=192,SEA=63;
    private static final ResourceLocation CORSAIR=ResourceLocation.parse("sableseas:corsair");
    private static boolean flooded;

    static void say(String text) { System.out.println("NAVIOS "+text); }
    static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.shipTests","");
        if(chosen.isEmpty() && !Boolean.getBoolean("sableseas.seaSuite") && System.getProperty("sableseas.maneuvers")==null || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    /** A basin near the origin, where Rapier still has its full precision. */
    static void sea(ServerLevel level) {
        // Every batch ends by releasing the forced chunks.
        for(int x=-1;x<=WIDE>>4;x++) for(int z=-1;z<=DEEP>>4;z++) level.setChunkForced(x,z,true);
        if(flooded) return;
        flooded=true;
        // A volcano under the wrong ship would decide the trial.
        com.toin.piratesableseas.giants.GiantsConfig.events.set(false);
        com.toin.piratesableseas.giants.GiantsConfig.natural.set(false);
        long start=System.nanoTime();
        var p=new BlockPos.MutableBlockPos();
        for(int x=0;x<WIDE;x++) for(int z=0;z<DEEP;z++) {
            boolean edge=x==0 || z==0 || x==WIDE-1 || z==DEEP-1;
            for(int y=48;y<SEA;y++)
                level.setBlock(p.set(x,y,z),(edge?Blocks.STONE:y==48?Blocks.CLAY:Blocks.WATER).defaultBlockState(),2|16);
        }
        say("mar pronto em "+(System.nanoTime()-start)/1_000_000+" ms, nivel do mar "+level.getSeaLevel());
    }
    static CrewShip launch(GameTestHelper test,String id,double x,double z,float heading) {
        var ship=ShipLauncher.launch(test.getLevel(),ResourceLocation.parse("sableseas:"+id),new Vec3(x,SEA,z),heading,CrewedShipEvent.Spawning.Reason.API);
        test.assertTrue(ship.isPresent(),"o navio "+id+" nao foi lancado");
        return ship.get();
    }
    /** Out of the way for the next test. A mob that is still on her deck would trip over a hull the physics has already dropped. */
    static void retire(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        for(var m:ship.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new net.minecraft.world.phys.AABB(BlockPos.containing(ship.logicalPose().position().x(),SEA,ship.logicalPose().position().z())).inflate(34,24,34))) m.discard();
        // Through Sable's own door. With the body gone first, a cannonball stuck in the wood takes the server down.
        if(!ship.isRemoved()) dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(ship.getLevel()).removeSubLevel(ship,dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
    }
    static double upright(CrewShip s) { return s.ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y; }
    static String state(CrewShip s) {
        long sim=s.stations.stream().filter(Station::simulated).count();
        return String.format(Locale.ROOT,"pos %.1f %.2f %.1f rumo %.0f vel %.2f prumo %.3f calado %.2f fundo %d agua %.2f gente %d postos %d simulados %d humor %s",
                s.position().x,s.position().y,s.position().z,s.heading(),s.speed(),upright(s),
                s.fleet.surface(s.position().x,s.position().y,s.position().z)-s.ship.boundingBox().minY(),s.fleet.chart.depth(s.position().x,s.position().z),s.flooding(),s.sailors.size(),s.stations.size(),sim,s.mood());
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio1",timeoutTicks=900)
    public static void leva(GameTestHelper test) {
        if(skip(test,"leva")) return;
        sea(test.getLevel());
        var s=launch(test,"corsair",90,96,0);
        var kinds=new EnumMap<CrewStation.Kind,Integer>(CrewStation.Kind.class);
        s.stations.forEach(x->kinds.merge(x.kind(),1,Integer::sum));
        say("leva: "+kinds+" massa "+s.ship.getMassTracker().getMass()+" proa "+s.bow+" "+state(s));
        test.assertTrue(s.sailors.size()==15,"tripulacao "+s.sailors.size());
        test.assertTrue(kinds.getOrDefault(CrewStation.Kind.HELM,0)==1 && kinds.getOrDefault(CrewStation.Kind.CANNON,0)==6
                && kinds.getOrDefault(CrewStation.Kind.SAIL,0)==4,"postos "+kinds);
        CrewFleet.command(s,null);
        s.mood(CrewedShip.Mood.MANUAL);
        s.course(-90,1,false);
        for(int t=20;t<=600;t+=40) test.runAfterDelay(t,()->say("leva t "+state(s)+" leme "+s.pilot.rudder));
        test.runAfterDelay(80,()->test.assertTrue(s.wheel().simulated() && s.wheel().manned(),"timoneiro fora do posto"));
        test.runAfterDelay(620,()->{
            say("leva fim "+state(s));
            test.assertTrue(upright(s)>.95,"adernou "+upright(s));
            test.assertTrue(Math.abs(Seamanship.wrap(s.heading()+90))<12,"rumo "+s.heading());
            test.assertTrue(s.speed()>3,"parado "+s.speed());
            s.disband();
            test.runAfterDelay(5,()->{ retire(s.ship); test.succeed(); });
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio2",timeoutTicks=2600)
    public static void bateria(GameTestHelper test) {
        if(skip(test,"bateria")) return;
        sea(test.getLevel());
        var a=launch(test,"corsair",80,60,-90);
        var b=launch(test,"merchant",150,130,-90);
        CrewFleet.command(b,null);
        b.mood(CrewedShip.Mood.MANUAL);
        b.course(-90,.35,true);
        int[] shots={0};
        long begun=test.getLevel().getGameTime();
        java.util.function.Consumer<CrewedShipEvent.Fire> count=e->{ if(e.ship()==a) shots[0]++; };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(count);
        for(int t=40;t<=2400;t+=60) test.runAfterDelay(t,()->{ if(a.active()) say("bateria a "+state(a)+" alvo "+(a.quarry==null?"-":(int)a.quarry.range())+" tiros "+shots[0]); });
        for(int t=60;t<=2400;t+=120) test.runAfterDelay(t,()->{ if(b.active()) say("bateria b "+state(b)); });
        test.succeedWhen(()->{
            long hit=CrewRig.struck(test.getLevel(),b.ship);
            test.assertTrue(shots[0]>0,"nenhum tiro ainda");
            test.assertTrue(hit>=begun || b.flooding()>.01 || !b.active(),"nenhum acerto em "+shots[0]+" tiros");
            say("bateria custo "+Math.round(a.fleet.cost)+" us por tick com dois navios");
            say("bateria acertou depois de "+(test.getLevel().getGameTime()-begun)+" ticks e "+shots[0]+" tiros");
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(count);
            a.disband(); b.disband();
            retire(a.ship); retire(b.ship);
        });
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio3",timeoutTicks=700)
    public static void posse(GameTestHelper test) {
        if(skip(test,"posse")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"corsair",100,96,-90);
        var before=new HashMap<BlockPos,String>();
        for(var pos:BlockPos.betweenClosed(corner(s,false),corner(s,true)))
            if(!level.isEmptyBlock(pos)) before.put(pos.immutable(),level.getBlockState(pos).toString());
        say("posse: "+before.size()+" blocos");
        var foe=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        foe.setNoAi(true);
        foe.moveTo(100,66,30,0,0);
        level.addFreshEntity(foe);
        s.target(foe);
        CrewFleet.command(s,null);
        s.mood(CrewedShip.Mood.MANUAL);
        s.course(-90,.2,false);
        test.runAfterDelay(240,()->{
            long sim=s.stations.stream().filter(Station::simulated).filter(x->!(x instanceof Station.Winch)).count();
            say("posse simulado "+sim+" "+state(s));
            test.assertTrue(sim>=3,"poucos postos simulados: "+sim);
            for(var man:List.copyOf(s.sailors)) man.mob.kill();
        });
        test.runAfterDelay(320,()->{
            test.assertTrue(!s.active(),"a tripulacao caiu e o navio continua deles");
            int fixtures=0,other=0;
            for(var e:before.entrySet()) {
                var now=level.getBlockState(e.getKey());
                if(now.is(Fixture.BLOCK.get())) fixtures++;
                else if(!now.toString().equals(e.getValue())) { if(other++<8) say("posse mudou "+e.getValue()+" -> "+now); }
            }
            int loaded=0,guns=0;
            for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values()) {
                if(CannonBridge.mount(be)) {
                    var gun=CannonBridge.read(level,be.getBlockPos());
                    if(gun!=null) { guns++; if(CannonBridge.loaded(level,gun)==2) loaded++; }
                }
                if(be instanceof MechanicalBearingBlockEntity bearing) say("posse rolamento "+bearing.isRunning());
            }
            say("posse: simulados que sobraram "+fixtures+", trocados "+other+", canhoes "+guns+", carregados "+loaded);
            test.assertTrue(fixtures==0,"sobraram blocos simulados: "+fixtures);
            test.assertTrue(guns==6,"canhoes de verdade: "+guns);
            foe.discard();
            s.ship.markRemoved();
            test.succeed();
        });
    }
    private static BlockPos corner(CrewShip s,boolean max) {
        var b=s.ship.getPlot().getBoundingBox();
        return max?new BlockPos(b.maxX(),b.maxY(),b.maxZ()):new BlockPos(b.minX(),b.minY(),b.minZ());
    }

    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio4",timeoutTicks=500)
    public static void viagem(GameTestHelper test) {
        if(skip(test,"viagem")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"corsair",100,96,-90);
        test.runAfterDelay(60,()->{
            CrewFleet.saving(s.ship);
            var bytes=s.ship.getUserDataTag().toString().length();
            var ids=s.sailors.stream().map(x->x.id).toList();
            // The same road a chunk unload takes, without waiting for one.
            var fleet=s.fleet;
            fleet.dismiss(s);
            s.unload();
            say("viagem: "+bytes+" letras de save, "+ids.size()+" a bordo");
            test.runAfterDelay(40,()->{
                var back=fleet.at(s.ship);
                test.assertTrue(back!=null && back.active(),"ninguem voltou");
                say("viagem volta "+state(back));
                test.assertTrue(back.sailors.size()==ids.size() && back.sailors.stream().allMatch(x->ids.contains(x.id) && x.mob!=null && x.mob.isAlive()),"gente perdida");
                test.runAfterDelay(80,()->{
                    test.assertTrue(back.wheel()!=null && back.wheel().manned(),"timao vazio na volta");
                    back.disband();
                    retire(s.ship);
                    test.succeed();
                });
            });
        });
    }

    /** Another mod's day: its own ship in code, its own captain, its own NPC on somebody else's gun. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio5",timeoutTicks=900)
    public static void api(GameTestHelper test) {
        if(skip(test,"api")) return;
        var level=test.getLevel();
        sea(level);
        var id=ResourceLocation.parse("outromod:barcaca");
        var brain=ResourceLocation.parse("outromod:comboio");
        int[] thoughts={0},posts={0};
        SeaCrewApi.registerBrain(brain,ship->own->{ thoughts[0]++; own.course(-90,.7,true); });
        var json=com.google.gson.JsonParser.parseString("""
                {"model":{"structure":"sableseas:ships/corsair","waterline":6,"replace":{"minecraft:spruce_planks":"minecraft:cherry_planks"}},
                 "behavior":{"brain":"outromod:comboio","stance":"defensive"},"handling":{"draft":8},
                 "crew":[{"role":"helmsman","entity":"minecraft:piglin_brute"},{"role":"gunner","entity":"minecraft:zombie","count":2}],
                 "allegiance":{"faction":"comboio","hostile_to":[]}}""");
        SeaCrewApi.registerShip(id,ShipDefinition.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,json).getOrThrow());
        test.assertTrue(SeaCrewApi.ships().contains(id),"navio registrado em codigo nao aparece");
        java.util.function.Consumer<CrewedShipEvent.StationChanged> moved=e->posts[0]++;
        java.util.function.Consumer<CrewedShipEvent.Spawning> veto=e->{ if(e.definition().equals(CORSAIR)) e.setCanceled(true); };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(moved);
        bus.addListener(veto);
        test.assertTrue(SeaCrewApi.spawn(level,CORSAIR,new Vec3(100,SEA,96),0).isEmpty(),"o evento nao impediu o surgimento");
        bus.unregister(veto);
        var ship=SeaCrewApi.spawn(level,id,new Vec3(100,SEA,96),-90).orElseThrow();
        test.assertTrue(ship.crew().size()==3 && ship.faction().equals("comboio"),"tripulacao da api "+ship.crew().size());
        // An NPC of that mod takes one gun by hand.
        var npc=net.minecraft.world.entity.EntityType.VINDICATOR.create(level);
        npc.moveTo(ship.position());
        level.addFreshEntity(npc);
        var gun=(CrewStation.Cannon)ship.stations().stream().filter(x->x instanceof CrewStation.Cannon).findFirst().orElseThrow();
        test.assertTrue(SeaCrewApi.work(npc,gun,"comboio"),"npc recusado");
        for(int t=100;t<=500;t+=100) test.runAfterDelay(t,()->say("api vel "+ship.velocity().length()*20+" pensou "+thoughts[0]+" trocas "+posts[0]+" canhao simulado "+gun.simulated()+" carregado "+gun.loaded()+" de "+gun.worker().map(m->m.getType().toString()).orElse("ninguem")));
        test.runAfterDelay(520,()->{
            test.assertTrue(thoughts[0]>60 && posts[0]>1,"capitao de outro mod parado: "+thoughts[0]+" "+posts[0]);
            test.assertTrue(gun.worker().filter(m->m==npc).isPresent() && gun.simulated(),"o npc nao ficou no canhao");
            ship.release(npc);
            test.assertTrue(npc.isAlive() && !npc.isNoAi(),"npc nao voltou a si");
            test.runAfterDelay(90,()->{
                test.assertTrue(!gun.simulated(),"canhao vazio continua simulado");
                bus.unregister(moved);
                ship.disband();
                npc.discard();
                ship.ship().markRemoved();
                test.succeed();
            });
        });
    }

    /** Nobody aboard, full canvas and a hard shove sideways: the ballast alone has to bring her back up. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio6",timeoutTicks=1400)
    public static void lastro(GameTestHelper test) {
        if(skip(test,"lastro")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"corsair",90,96,-90);
        CrewFleet.command(s,null);
        s.mood(CrewedShip.Mood.MANUAL);
        s.course(-90,0,false);
        double[] least={1};
        test.runAfterDelay(60,()->{
            for(var man:List.copyOf(s.sailors)) man.mob.kill();
        });
        test.runAfterDelay(140,()->{
            test.assertTrue(!s.active(),"a tripulacao caiu e o navio continua deles");
            for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values())
                if(CrewRig.canvas(be)) CrewRig.set(be,1);
            var bow=s.ship.logicalPose().transformNormal(new org.joml.Vector3d(0,0,-1));
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(s.ship).addLinearAndAngularVelocity(new org.joml.Vector3d(),bow.mul(.45));
        });
        for(int t=145;t<=1140;t+=5) test.runAfterDelay(t,()->least[0]=Math.min(least[0],upright(s)));
        for(int t=160;t<=1140;t+=140) test.runAfterDelay(t,()->say("lastro prumo "+upright(s)+" pior "+least[0]+" "+
                com.toin.piratesableseas.hull.NavalPhysics.report(level,s.ship,false).replace('\n',' ')));
        test.runAfterDelay(1150,()->{
            var report=com.toin.piratesableseas.hull.NavalPhysics.reading(level,s.ship,false);
            test.assertTrue(report!=null,"casco sem leitura");
            var gm=java.util.regex.Pattern.compile("GM (-?[0-9.]+)").matcher(report.summary());
            test.assertTrue(gm.find() && Double.parseDouble(gm.group(1))>.8,"casco instavel: "+report.summary());
            test.assertTrue(least[0]>.8 && upright(s)>.96,"adernou: pior "+least[0]+", agora "+upright(s));
            retire(s.ship);
            test.succeed();
        });
    }

    /** The prize answers her own wheel: shaft, bearing, glue and blades have to work together again. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="navio7",timeoutTicks=1000)
    public static void timao(GameTestHelper test) {
        if(skip(test,"timao")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"corsair",90,96,-90);
        CrewFleet.command(s,null);
        s.mood(CrewedShip.Mood.MANUAL);
        s.course(-90,.8,false);
        var pos=s.wheel().pos;
        double[] seen={0,0};
        test.runAfterDelay(200,()->{
            test.assertTrue(s.wheel().simulated(),"o timao nunca foi simulado");
            for(var man:List.copyOf(s.sailors)) man.mob.kill();
        });
        for(int t=240;t<=800;t++) {
            int now=t;
            test.runAfterDelay(t,()->{
                test.assertTrue(level.getBlockEntity(pos) instanceof com.toin.piratesableseas.navigation.DeckWheel.Drive,"o timao nao voltou");
                var wheel=(com.toin.piratesableseas.navigation.DeckWheel.Drive)level.getBlockEntity(pos);
                wheel.updateTargetAngle(now<520?35:-35);
                if(now==240 || now==520) seen[0]=course(s);
                if(now==519) seen[1]=Seamanship.wrap(course(s)-seen[0]);
                if(now%70==0) say("timao "+now+" angulo "+wheel.getAngle()+" rolamento "+running(s)+" rumo "+(int)course(s)+" vel "+s.ship.latestLinearVelocity.length()+" prumo "+upright(s));
                if(now==800) {
                    double back=Seamanship.wrap(course(s)-seen[0]);
                    say("timao virou "+seen[1]+" e voltou "+back);
                    test.assertTrue(Math.abs(seen[1])>12 && Math.abs(back)>12 && seen[1]*back<0,"o leme de verdade nao governa: "+seen[1]+", "+back);
                    retire(s.ship);
                    test.succeed();
                }
            });
        }
    }
    /** Straight from the hull. A ship without a crew no longer measures itself. */
    static double course(CrewShip s) {
        var f=s.ship.logicalPose().transformNormal(new Vector3d(s.bow.getStepX(),0,s.bow.getStepZ()));
        return Seamanship.heading(f.x,f.z);
    }
    static String running(CrewShip s) {
        for(var holder:s.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values())
            if(be instanceof MechanicalBearingBlockEntity bearing) {
                var rotor=bearing.getMovedContraption();
                return bearing.isRunning()+"/"+bearing.getSpeed()+"/"+(rotor==null?"-":rotor.getContraption().getBlocks().size());
            }
        return "nenhum";
    }
}
