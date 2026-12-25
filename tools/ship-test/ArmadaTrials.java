package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.navigation.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;
import static com.toin.piratesableseas.crew.ShipTrials.*;

/** O que a segunda leva sabe fazer: remar, bombear, dar ré, bater com o esporão, abordar, mergulhar, rebocar, correr e avisar. */
@GameTestHolder("sableseas_ships")
@PrefixGameTestTemplate(false)
public final class ArmadaTrials {
    private static final String NOWHERE="igloo/top";

    /** Looks every five ticks until it is done or the time is up. */
    private static void until(GameTestHelper test,String name,int from,int limit,BooleanSupplier done,Supplier<String> look,Runnable end) {
        boolean[] over={false};
        for(int t=from;t<limit;t+=5) { int now=t; test.runAfterDelay(t,()->{
            if(over[0]) return;
            boolean ok=done.getAsBoolean();
            if(ok || (now-from)%150==0) say(name+" "+now+(ok?" ok ":" ")+look.get());
            if(!ok) return;
            over[0]=true;
            end.run();
        }); }
        test.runAfterDelay(limit,()->{ if(!over[0]) { over[0]=true; test.fail(name+": "+look.get()); } });
    }
    private static Runnable leave(GameTestHelper test,CrewShip... ships) {
        return ()->{
            for(var s:ships) { s.disband(); retire(s.ship); }
            test.runAfterDelay(20,test::succeed);
        };
    }
    /** Nobody aboard and the canvas rolled up, or she sails away by herself. */
    static void empty(CrewShip s) {
        for(var e:s.machines()) if(CrewRig.canvas(e)) CrewRig.set(e,0);
        for(var man:List.copyOf(s.sailors)) man.mob.discard();
        s.disband();
    }
    private static String at(CrewShip s) { var p=s.ship.logicalPose().position(); return String.format(Locale.ROOT," barco em %.0f %.0f",p.x(),p.z()); }
    private static long leaks(ServerLevel level,CrewShip s) {
        var id=s.ship.getUniqueId().toString();
        return HullDamageData.get(level).damage.values().stream().filter(d->d.shipId().equals(id) && d.leaks()).count();
    }
    private static long hurt(ServerLevel level,CrewShip s) {
        var id=s.ship.getUniqueId().toString();
        return HullDamageData.get(level).damage.values().stream().filter(d->d.shipId().equals(id)).count();
    }
    static int holes(ServerLevel level,CrewShip s,int most) {
        var box=s.ship.getPlot().getBoundingBox();
        int made=0;
        for(var pos:BlockPos.betweenClosed(box.minX(),box.minY()+2,box.minZ()+6,box.maxX(),box.minY()+4,box.maxZ()-6))
            if(made<most && pos.getZ()%3==0 && HullDamageManager.puncture(level,pos.immutable(),null,false)) made++;
        return made;
    }
    private static double ahead(CrewShip s) { return (s.velocity().x*Seamanship.x(s.heading())+s.velocity().z*Seamanship.z(s.heading()))*20; }
    private static double upwind(ServerLevel level) { var w=CrewRig.wind(level,new BlockPos(176,63,96)); return Seamanship.heading(-w.x,-w.z); }
    static FakePlayer guest(ServerLevel level) {
        var player=new FakePlayer(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Toin"));
        player.setPos(176,64,96);
        level.addNewPlayer(player);
        return player;
    }
    private static void bye(ServerLevel level,ServerPlayer player) { level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
    static void stand(ServerPlayer player,ServerSubLevel on,Vec3 spot) {
        var at=Sailor.world(on,spot);
        player.setPos(at.x,at.y,at.z);
        ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension)player).sable$setTrackingSubLevel(on);
    }
    private static Vec3 deck(CrewShip s) { return s.stations.stream().filter(x->x instanceof Station.Post || x instanceof Station.Wheel).findFirst().orElseThrow().stand; }
    private static int goods(ServerLevel level,CrewShip s) {
        int sum=0;
        for(var pos:Goods.holds(level,s.ship)) { var h=Goods.of(level,pos); for(int i=0;i<h.getSlots();i++) sum+=h.getStackInSlot(i).getCount(); }
        return sum;
    }
    private static <T extends ShipHabit> T habit(CrewShip s,Class<T> kind) { return s.habits.values().stream().filter(kind::isInstance).map(kind::cast).findFirst().orElseThrow(); }

    // ------------------------------------------------------------ remos e ré
    /** Straight into the wind under sweeps, and then backwards. */
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada1",timeoutTicks=1500)
    public static void remos(GameTestHelper test) {
        if(skip(test,"remos")) return;
        var level=test.getLevel();
        sea(level);
        double up=upwind(level);
        var s=launch(test,"galley",176-Seamanship.x(up)*50,96-Seamanship.z(up)*50,(float)up);
        CrewFleet.command(s,null);
        double[] best={0,0};
        int[] rowers={0};
        for(int t=20;t<1400;t++) { int now=t; test.runAfterDelay(t,()->{ if(s.active()) s.course(up,now<520?1:-.6,now<520); }); }
        until(test,"remos",40,1380,()->{
            best[0]=Math.max(best[0],ahead(s));
            best[1]=Math.min(best[1],ahead(s));
            rowers[0]=Math.max(rowers[0],(int)s.stations.stream().filter(x->x instanceof Station.Bench b && b.manned()).count());
            return rowers[0]>=4 && best[0]>1.6 && best[1]<-.6;
        },()->String.format(Locale.ROOT,"proa ao vento %.0f, adiante %.2f, a re %.2f, bancos %d de %d, remada %.2f %s",up,best[0],best[1],rowers[0],s.stations.stream().filter(x->x instanceof Station.Bench).count(),s.rowing(),state(s)),leave(test,s));
    }

    // ------------------------------------------------------------ bomba, gávea, beque, bitácula, botes
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada2",timeoutTicks=3000)
    public static void bomba(GameTestHelper test) {
        if(skip(test,"bomba")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"junk",176,96,-90);
        CrewFleet.command(s,null);
        int[] strokes={0};
        double[] wet={0};
        test.runAfterDelay(60,()->say("bomba furos "+holes(level,s,5)));
        until(test,"bomba",80,2900,()->{
            wet[0]=Math.max(wet[0],s.flooding());
            var pump=s.pump();
            if(pump!=null && pump.manned() && pump.wanted()) strokes[0]+=5;
            return leaks(level,s)==0 && wet[0]>.0035 && s.flooding()<.003 && strokes[0]>=15; // a bomba para sozinha perto de 0,003, às vezes no quarto ou quinto olhar
        },()->String.format(Locale.ROOT,"furos %d agua %.4f no pior %.4f bombeando ha %d ticks %s",leaks(level,s),s.flooding(),wet[0],strokes[0],state(s)),leave(test,s));
    }
    /** A lookout up the mast, a hand on the gratings for the jib, and boats for everybody when it is over. */
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada3",timeoutTicks=2600)
    public static void galeao(GameTestHelper test) {
        if(skip(test,"galeao")) return;
        var level=test.getLevel();
        sea(level);
        var s=launch(test,"galleon",140,96,-90);
        CrewFleet.command(s,null);
        var seen=new Object() { boolean aloft,head,furled,set; };
        for(int t=20;t<2400;t++) { int now=t; test.runAfterDelay(t,()->{ if(s.active()) s.course(-90,now<300?0:.8,false); }); }
        until(test,"galeao",40,2300,()->{
            for(var x:s.stations) {
                if(x instanceof Station.Post p && p.aloft && p.manned() && p.worker.local.y-s.anchor.getY()>10) seen.aloft=true;
                if(x instanceof Station.Heads h) {
                    if(h.manned()) seen.head=true;
                    if(h.canvas()<.25) seen.furled=true;
                    if(seen.furled && h.canvas()>.6) seen.set=true;
                }
            }
            return seen.aloft && seen.head && seen.furled && seen.set;
        },()->"gavea "+seen.aloft+" beque "+seen.head+" bujarrona recolhida "+seen.furled+" e aberta "+seen.set+" "+state(s),()->{
            int crew=s.sailors.size();
            s.lifeboats();
            var boats=level.getEntitiesOfClass(Boat.class,s.ship.boundingBox().toMojang().inflate(12));
            int saved=boats.stream().mapToInt(b->b.getPassengers().size()).sum();
            say("galeao botes "+boats.size()+" com "+saved+" de "+crew);
            test.assertTrue(boats.size()==4 && saved>=6,"botes "+boats.size()+" com "+saved);
            for(var b:boats) { b.getPassengers().forEach(net.minecraft.world.entity.Entity::discard); b.discard(); }
            leave(test,s).run();
        });
    }
    /** One old man, a wolf and a compass: the ship keeps her course while he mends the sail. */
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada4",timeoutTicks=3200)
    public static void solitario(GameTestHelper test) {
        if(skip(test,"solitario")) return;
        var level=test.getLevel();
        sea(level);
        double way=Seamanship.wrap(upwind(level)+110);
        var s=launch(test,"solo",176-Seamanship.x(way)*70,96-Seamanship.z(way)*60,(float)way);
        CrewFleet.command(s,null);
        var seen=new Object() { int away; double off; };
        test.runAfterDelay(200,()->{
            for(var e:s.machines()) if(CrewRig.canvas(e)) {
                var tag=e.saveWithFullMetadata(level.registryAccess());
                tag.putInt("Damage",2);
                e.loadWithComponents(tag,level.registryAccess());
            }
        });
        for(int t=20;t<3100;t++) test.runAfterDelay(t,()->{ if(s.active()) s.course(way,.7,false); });
        until(test,"solitario",220,3000,()->{
            var wheel=s.wheel();
            if(wheel!=null && wheel.worker==null && wheel.simulated()) {
                seen.away+=5;
                if(seen.away>40) seen.off=Math.max(seen.off,Math.abs(Seamanship.wrap(s.heading()-way)));
            }
            return seen.away>200 && s.machines().stream().filter(CrewRig::canvas).allMatch(e->CrewRig.damage(e)==0);
        },()->String.format(Locale.ROOT,"timao sozinho por %d ticks, desvio %.0f, avarias %s %s",seen.away,seen.off,s.machines().stream().filter(CrewRig::canvas).map(CrewRig::damage).toList(),state(s)),()->{
            test.assertTrue(seen.off<35,"saiu do rumo "+seen.off);
            leave(test,s).run();
        });
    }

    // ------------------------------------------------------------ esporão e abordagem
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada5",timeoutTicks=4200)
    public static void esporao(GameTestHelper test) {
        if(skip(test,"esporao")) return;
        var level=test.getLevel();
        sea(level);
        var prey=launch(test,"merchant",230,96,0);
        CrewFleet.command(prey,null);
        var s=launch(test,"galley",130,80,-90);
        var spur=habit(s,Spur.class);
        for(int t=20;t<4100;t+=5) test.runAfterDelay(t,()->{ if(prey.active()) prey.course(0,0,true); });
        until(test,"esporao",40,4050,()->spur.blows>=2 && hurt(level,prey)>0 && !spur.toString().startsWith("RE"),
                ()->spur+" danos nele "+hurt(level,prey)+" em casa "+hurt(level,s)+" longe "+(int)s.position().distanceTo(prey.position())+" adiante "+String.format(Locale.ROOT,"%.1f",ahead(s))+" "+state(s),leave(test,s,prey));
    }
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada6",timeoutTicks=5200)
    public static void saque(GameTestHelper test) {
        if(skip(test,"saque")) return;
        var level=test.getLevel();
        sea(level);
        var prey=launch(test,"trader",210,96,-90);
        CrewFleet.command(prey,null);
        var s=launch(test,"longship",130,70,-90);
        var board=habit(s,Boarders.class);
        int before=prey.sailors.size();
        var seen=new Object() { int most; boolean fought; };
        for(int t=20;t<5100;t+=5) test.runAfterDelay(t,()->{ if(prey.active()) prey.course(-90,0,true); });
        until(test,"saque",40,5000,()->{
            seen.most=Math.max(seen.most,(int)s.sailors.stream().filter(Sailor::visiting).count());
            seen.fought|=seen.most>0 && prey.sailors.size()<before;
            return seen.most>=2 && seen.fought && s.sailors.stream().noneMatch(Sailor::visiting) && board.toString().startsWith("cacando");
        },()->board+" a bordo deles ao mesmo tempo "+seen.most+", mercadores "+prey.sailors.size()+" de "+before+", saqueadores "+s.sailors.size()+" a "+(int)s.position().distanceTo(prey.position())+" "+state(s),leave(test,s,prey));
    }

    // ------------------------------------------------------------ mergulho, socorro, regata e farol
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada7",timeoutTicks=3600)
    public static void mergulho(GameTestHelper test) {
        if(skip(test,"mergulho")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var s=launch(test,"dhow",176,96,-90);
        var dive=habit(s,Divers.class);
        int[] start={0},under={0};
        double[] low={99};
        int crew=s.sailors.size();
        test.runAfterDelay(30,()->start[0]=goods(level,s));
        until(test,"mergulho",40,3500,()->{
            for(var man:s.sailors) if(man.under()) { under[0]=1; low[0]=Math.min(low[0],man.mob.getY()); }
            return dive.dives>=3 && goods(level,s)>start[0] && s.sailors.stream().noneMatch(Sailor::under) && s.sailors.size()==crew;
        },()->dive+" fundo "+String.format(Locale.ROOT,"%.1f",low[0])+" carga "+start[0]+" -> "+goods(level,s)+" gente "+s.sailors.size()+" de "+crew+" "+state(s),()->{
            test.assertTrue(low[0]<56,"ninguem foi ao fundo: "+low[0]);
            leave(test,s).run();
        });
    }
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada8",timeoutTicks=7500)
    public static void reboque(GameTestHelper test) {
        if(skip(test,"reboque")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var wreck=launch(test,"fisher",70,96,-90);
        var spot=deck(wreck);
        empty(wreck);
        var player=guest(level);
        player.setRespawnPosition(level.dimension(),new BlockPos(322,64,96),0,true,false);
        var s=launch(test,"tug",110,60,-90);
        var help=habit(s,Salvage.class);
        var seen=new Object() { boolean dry,asked,tied; double from; String word=""; };
        test.runAfterDelay(30,()->{
            say("reboque furos "+holes(level,wreck,4));
            // The bollard that the player would have put on the bow.
            var box=wreck.ship.getPlot().getBoundingBox();
            for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY()-4,box.minZ()+4))
                if(level.isEmptyBlock(at) && level.getBlockState(at.below()).isSolid() && new DeckMap(level).stands(at)) { level.setBlockAndUpdate(at.immutable(),Rig.BOLLARD.block.get().defaultBlockState()); break; }
        });
        for(int t=31;t<7400;t++) test.runAfterDelay(t,()->{ if(!wreck.ship.isRemoved()) stand(player,wreck.ship,spot); });
        until(test,"reboque",60,7300,()->{
            var p=wreck.ship.logicalPose().position();
            if(!seen.dry && leaks(level,wreck)==0 && help.toString().startsWith("socorrendo")) { seen.dry=true; seen.from=p.x(); say("reboque: casco tapado"); }
            if(!help.toString().equals(seen.word)) say("reboque "+(seen.word=help.toString())+" "+s.troubled()+" tiro "+s.underFire()+" presa "+(s.quarry!=null)+" intrusos "+s.boarders().size()+" "+state(s));
            if(seen.dry && !seen.asked) {
                var captain=s.sailors.stream().filter(x->x.role==CrewedShip.Role.CAPTAIN).findFirst().orElseThrow().mob;
                if(help.talk(s,captain,player,InteractionHand.MAIN_HAND)) seen.asked=true;
            }
            if(help.toString().startsWith("rebocando")) seen.tied=true;
            return seen.tied && p.x()>seen.from+90;
        },()->help+" furos "+leaks(level,wreck)+" tapado "+seen.dry+" pedido "+seen.asked+" cabo "+seen.tied+at(wreck)+" "+state(s),()->{
            bye(level,player);
            retire(wreck.ship);
            leave(test,s).run();
        });
    }
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada9",timeoutTicks=4200)
    public static void regata(GameTestHelper test) {
        if(skip(test,"regata")) return;
        var level=test.getLevel();
        sea(level);
        var boat=launch(test,"skiff",176,96,-90);
        var spot=deck(boat);
        empty(boat);
        var player=guest(level);
        var s=launch(test,"racer",130,60,-90);
        var race=habit(s,Regatta.class);
        var seen=new Object() { long go; Vec3 buoy; double from; };
        for(int t=31;t<4100;t++) test.runAfterDelay(t,()->{ if(seen.go==0 || level.getGameTime()-seen.go<420) stand(player,boat.ship,spot); });
        until(test,"regata",60,4000,()->{
            if(seen.buoy==null) {
                var captain=s.sailors.stream().filter(x->x.role==CrewedShip.Role.CAPTAIN).findFirst().orElseThrow().mob;
                if(s.position().distanceTo(player.position())<24) race.talk(s,captain,player,InteractionHand.MAIN_HAND);
                if(race.buoy()!=null) { seen.buoy=race.buoy(); seen.go=level.getGameTime()+100; seen.from=s.position().distanceTo(seen.buoy); }
                return false;
            }
            // The player's own sail does the rest of the way in one jump.
            if(level.getGameTime()-seen.go>=420) player.setPos(seen.buoy.x+4,seen.buoy.y,seen.buoy.z);
            return !player.getInventory().isEmpty();
        },()->race+at(boat)+" boia "+seen.buoy+(seen.buoy==null?"":String.format(Locale.ROOT," de %.0f para %.0f blocos",seen.from,s.position().distanceTo(seen.buoy)))+" premio "+player.getInventory().items.stream().filter(i->!i.isEmpty()).toList()+" "+state(s),()->{
            test.assertTrue(s.position().distanceTo(seen.buoy)<seen.from-15,"ele nao correu");
            bye(level,player);
            retire(boat.ship);
            leave(test,s).run();
        });
    }
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada10",timeoutTicks=2600)
    public static void farol(GameTestHelper test) {
        if(skip(test,"farol")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(14000);
        var s=launch(test,"lightship",176,96,-90);
        var light=habit(s,Beacon.class);
        var from=s.position();
        var player=guest(level);
        CrewShip[] thief={null};
        long[] rung={0};
        boolean[] warned={false},supper={false};
        for(int t=31;t<2500;t++) test.runAfterDelay(t,()->{ if(s.active()) stand(player,s.ship,deck(s)); });
        test.runAfterDelay(700,()->{
            say("farol parado "+state(s));
            test.assertTrue(s.position().distanceTo(from)<30 && s.speed()<.8,"nao ficou no lugar: "+state(s));
            rung[0]=s.house.rung;
            thief[0]=launch(test,"skiff",300,96,90);
            CrewFleet.command(thief[0],null);
        });
        until(test,"farol",720,2500,()->{
            if(!supper[0]) {
                light.talk(s,s.sailors.getFirst().mob,player,InteractionHand.MAIN_HAND);
                supper[0]=!level.getEntitiesOfClass(ItemEntity.class,player.getBoundingBox().inflate(8)).isEmpty();
            }
            warned[0]|=s.house.rung>rung[0];
            return warned[0] && supper[0];
        },()->light+" sino "+warned[0]+" comida "+supper[0]+" "+state(s),()->{
            bye(level,player);
            leave(test,s,thief[0]).run();
        });
    }

    // ------------------------------------------------------------ modo combate
    /** A player's hull under fire of a crew goes into combat mode, and the kit works as soon as they are gone. */
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada11",timeoutTicks=6200)
    public static void combate(GameTestHelper test) {
        if(skip(test,"combate")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var home=launch(test,"trader",200,96,0);
        var spot=deck(home);
        empty(home);
        var player=guest(level);
        var kit=new ItemStack(Rig.KIT.get());
        var foe=launch(test,"schooner",130,70,-90);
        var seen=new Object() { boolean battle,refused,gone; int lost; long since; String last=""; };
        for(int t=31;t<6100;t++) test.runAfterDelay(t,()->{ if(!home.ship.isRemoved()) { stand(player,home.ship,spot); player.setHealth(20); } });
        Consumer<ItemStack> use=item->{
            for(var holder:home.ship.getPlot().getLoadedChunks()) for(var e:holder.getChunk().getBlockEntities().values()) if(e.getBlockState().is(Rig.CLEAT.block.get())) {
                var at=e.getBlockPos();
                player.setItemInHand(InteractionHand.MAIN_HAND,item);
                e.getBlockState().useItemOn(item,level,player,InteractionHand.MAIN_HAND,new BlockHitResult(at.getCenter(),Direction.UP,at,false));
                return;
            }
        };
        until(test,"combate",60,6000,()->{
            seen.last=CrewRig.battle(level,home.ship);
            int lost=(int)CrewRig.wreckage(level,home.ship).keySet().stream().filter(level::isEmptyBlock).count();
            if(!seen.battle) {
                seen.battle=seen.last.startsWith("Combate") && lost>0;
                if(seen.battle) { use.accept(kit); seen.refused=CrewRig.wreckage(level,home.ship).keySet().stream().filter(level::isEmptyBlock).count()==lost; }
                return false;
            }
            if(!seen.gone) {
                seen.gone=true;
                seen.since=level.getGameTime();
                foe.disband();
                retire(foe.ship);
                return false;
            }
            if(!seen.last.startsWith("Reparo")) { seen.lost=lost; return false; }
            player.setItemInHand(InteractionHand.MAIN_HAND,kit);
            for(var state:CrewRig.wreckage(level,home.ship).values()) player.getInventory().add(new ItemStack(state.getBlock()));
            use.accept(kit);
            int left=(int)CrewRig.wreckage(level,home.ship).keySet().stream().filter(level::isEmptyBlock).count();
            say("combate reparo abriu em "+(level.getGameTime()-seen.since)+" ticks: faltavam "+lost+", faltam "+left);
            return left<lost;
        },()->seen.last+" tabuas perdidas "+seen.lost+" kit recusado na briga "+seen.refused+" fim "+seen.gone+(foe.active()?" "+state(foe):""),()->{
            test.assertTrue(seen.refused,"o kit funcionou no meio da briga");
            bye(level,player);
            retire(home.ship);
            leave(test).run();
        });
    }
    /** Beside a hull with a bollard a rope goes across, and comes off before they leave. */
    @GameTest(templateNamespace="minecraft",template=NOWHERE,batch="armada12",timeoutTicks=5200)
    public static void amarra(GameTestHelper test) {
        if(skip(test,"amarra")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var home=launch(test,"tug",190,96,-90);
        var spot=deck(home);
        empty(home);
        var player=guest(level);
        var s=launch(test,"junk",120,70,-90);
        var seen=new Object() { boolean tied; BlockPos at; };
        for(int t=31;t<5100;t++) test.runAfterDelay(t,()->{ if(!home.ship.isRemoved()) stand(player,home.ship,spot); });
        until(test,"amarra",60,5000,()->{
            if(s.hawser!=null && CrewRig.moored(level,s.hawser)) { seen.tied=true; seen.at=s.hawser; }
            return seen.tied && s.hawser==null && !CrewRig.moored(level,seen.at);
        },()->"amarrado "+seen.tied+" agora "+(s.hawser!=null)+" a "+(int)s.position().distanceTo(player.position())+" "+s.habits.values()+" "+state(s),()->{
            bye(level,player);
            retire(home.ship);
            leave(test,s).run();
        });
    }
}
