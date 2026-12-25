package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.hull.NavalPhysics;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.Sable;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.crew.ShipTrials.*;

/** A frota de navios pequenos: casco, comportamento de cada tipo, roubo e o que outros mods podem trocar. */
@GameTestHolder("sableseas_ships")
@PrefixGameTestTemplate(false)
public final class FleetTrials {
    static final List<String> SHIPS=List.of("canoe","skiff","fisher","thief","courier","trader","cutter","healer","gunboat","fireship","hunter","bards","noel","smuggler");
    /** A segunda leva, um navio para cada vela e cada peça nova. */
    static final List<String> ARMADA=List.of("junk","galley","longship","schooner","dhow","galleon","tug","racer","solo","lightship");

    private static double number(String text,String name) {
        var m=Pattern.compile(name+" (-?[0-9.]+)").matcher(text);
        return m.find()?Double.parseDouble(m.group(1)):Double.NaN;
    }
    /** Every hull alone on the water: nobody aboard, a hard roll, and she has to come back up and float where her file says. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota1",timeoutTicks=1100)
    public static void cascos(GameTestHelper test) { if(!skip(test,"cascos")) hulls(test,SHIPS); }
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota14",timeoutTicks=1100)
    public static void cascos2(GameTestHelper test) { if(!skip(test,"cascos2")) hulls(test,ARMADA); }
    private static void hulls(GameTestHelper test,List<String> ids) {
        var level=test.getLevel();
        sea(level);
        var fleet=new LinkedHashMap<String,CrewShip>();
        var least=new HashMap<String,Double>();
        int i=0;
        for(var id:ids) {
            var s=launch(test,id,34+(i%7)*47,50+(i/7)*92,0);
            CrewFleet.command(s,null);
            s.course(0,0,false);
            fleet.put(id,s);
            i++;
        }
        test.runAfterDelay(80,()->fleet.forEach((id,s)->{
            say("frota "+id+" "+state(s)+" postos "+s.stations.stream().map(x->x.kind()+(x.worker!=null?"+":"-")).toList());
            for(var man:List.copyOf(s.sailors)) man.mob.discard();
            s.disband();
        }));
        test.runAfterDelay(260,()->fleet.forEach((id,s)->{
            say("frota "+id+" prumo "+upright(s)+" "+NavalPhysics.report(level,s.ship,false).replace('\n',' '));
            var bow=s.ship.logicalPose().transformNormal(new Vector3d(0,0,-1));
            RigidBodyHandle.of(s.ship).addLinearAndAngularVelocity(new Vector3d(),bow.mul(.5));
        }));
        for(int t=262;t<=900;t+=2) test.runAfterDelay(t,()->fleet.forEach((id,s)->least.merge(id,upright(s),Math::min)));
        test.runAfterDelay(910,()->{
            var wrong=new ArrayList<String>();
            fleet.forEach((id,s)->{
                var report=NavalPhysics.report(level,s.ship,false).replace('\n',' ');
                double water=s.def.model().waterline().orElse(0.),draft=number(report,"calado"),gm=number(report,"GM"),trim=number(report,"trim"),list=number(report,"banda");
                say(String.format(Locale.ROOT,"frota %s pior prumo %.3f agora %.3f GM %.2f calado %.2f arquivo %.2f banda %.1f trim %.1f",id,least.get(id),upright(s),gm,draft,water,list,trim));
                if(!(least.get(id)>.55) || upright(s)<.97) wrong.add(id+" adernou "+least.get(id)+" "+upright(s));
                if(!(gm>.2)) wrong.add(id+" GM "+gm);
                if(!(Math.abs(draft-water)<.8)) wrong.add(id+" calado "+draft+" contra "+water);
                retire(s.ship);
            });
            test.assertTrue(wrong.isEmpty(),String.join("; ",wrong));
            test.succeed();
        });
    }

    // ------------------------------------------------------------ roubo
    private static void empty(CrewShip s) {
        for(var man:List.copyOf(s.sailors)) man.mob.discard();
        s.disband();
    }
    private static int count(ServerLevel level,CrewShip s,net.minecraft.world.item.Item item) {
        int sum=0;
        for(var pos:Goods.holds(level,s.ship)) { var h=Goods.of(level,pos); for(int i=0;i<h.getSlots();i++) if(h.getStackInSlot(i).is(item)) sum+=h.getStackInSlot(i).getCount(); }
        return sum;
    }
    private static void clear(ServerLevel level,CrewShip s) {
        for(var pos:Goods.holds(level,s.ship)) { var h=Goods.of(level,pos); for(int i=0;i<h.getSlots();i++) h.extractItem(i,64,false); }
    }
    /** A crewless shop with diamonds in the barrels, and thieves who saw it. Everything they take has to turn up in their own hold. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota2",timeoutTicks=3200)
    public static void roubo(GameTestHelper test) {
        if(skip(test,"roubo")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        CrewConfig.witness.set(false);
        var shop=launch(test,"trader",120,70,-90);
        empty(shop);
        var thieves=launch(test,"thief",70,128,-90);
        test.runAfterDelay(5,()->{
            clear(level,shop);
            clear(level,thieves);
            var holds=Goods.holds(level,shop.ship);
            say("roubo bau "+holds.size()+" lugares");
            for(int i=0;i<holds.size();i++) Goods.stow(level,List.of(holds.get(i)),new ItemStack(Items.DIAMOND,10+i));
        });
        int[] start={0,0},best={0};
        test.runAfterDelay(10,()->{ start[0]=count(level,shop,Items.DIAMOND); start[1]=thieves.sailors.size(); say("roubo comeca com "+start[0]); });
        var habit=(Thieves)thieves.habits.values().iterator().next();
        for(int t=20;t<3000;t++) {
            int now=t;
            test.runAfterDelay(t,()->{
                if(over[0]) return;
                if(now%60==0) say("roubo "+now+" "+habit+" vao "+String.format(Locale.ROOT,"%.1f",thieves.position().distanceTo(Sailor.world(shop.ship,shop.anchor.getCenter())))+" "+state(thieves)+" "
                        +thieves.sailors.stream().filter(s->s.visiting()).map(s->String.format(Locale.ROOT,"%s %.1f/%.1f/%.1f",s.role,s.local.x-shop.anchor.getX(),s.local.y-shop.anchor.getY(),s.local.z-shop.anchor.getZ())).toList());
                best[0]=Math.max(best[0],(int)thieves.sailors.stream().filter(Sailor::visiting).count());
                int stolen=count(level,thieves,Items.DIAMOND),left=count(level,shop,Items.DIAMOND);
                if(habit.toString().startsWith("RUN") && stolen>0) {
                    say("roubo fim em "+now+": levaram "+stolen+" de "+start[0]+", sobraram "+left+", "+best[0]+" ladroes a bordo ao mesmo tempo, tripulacao "+thieves.sailors.size()+" de "+start[1]);
                    test.assertTrue(best[0]>=2,"so "+best[0]+" ladrao embarcou");
                    test.assertTrue(stolen+left==start[0],"diamantes sumiram: "+stolen+" + "+left+" de "+start[0]);
                    test.assertTrue(thieves.sailors.size()==start[1] && thieves.sailors.stream().noneMatch(Sailor::visiting),"alguem ficou para tras");
                    retire(shop.ship);
                    thieves.disband();
                    retire(thieves.ship);
                    CrewConfig.witness.set(true);
                    over[0]=true;
                test.succeed();
                }
            });
        }
    }

    /** From either side of any ship, whoever leaps aboard lands where the chests are. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota11",timeoutTicks=400)
    public static void alcance(GameTestHelper test) { if(!skip(test,"alcance")) reach(test,SHIPS,"corsair","merchant","ghost"); }
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota15",timeoutTicks=400)
    public static void alcance2(GameTestHelper test) { if(!skip(test,"alcance2")) reach(test,ARMADA); }
    private static void reach(GameTestHelper test,List<String> some,String... more) {
        var level=test.getLevel();
        sea(level);
        var fleet=new LinkedHashMap<String,CrewShip>();
        var ids=new ArrayList<>(some);
        ids.addAll(List.of(more));
        for(int i=0;i<ids.size();i++) fleet.put(ids.get(i),launch(test,ids.get(i),34+(i%7)*47,40+(i/7)*70,0));
        test.runAfterDelay(40,()->{
            var wrong=new ArrayList<String>();
            fleet.forEach((id,s)->{
                var holds=Goods.holds(level,s.ship);
                var way=new Gangway(s,s.ship);
                for(int side=-1;side<=1;side+=2) {
                    var h=s.heading();
                    var from=s.position().add(-Seamanship.z(h)*side*9,1,Seamanship.x(h)*side*9);
                    var land=way.landing(from);
                    var map=new DeckMap(level);
                    var region=land==null?null:map.region(land);
                    long reach=region==null?0:holds.stream().filter(x->map.reach(x,region)!=null).count();
                    say("alcance "+id+(side<0?" bombordo ":" boreste ")+(land==null?"sem lugar":land.subtract(s.anchor).toShortString())+" area "+(region==null?0:region.size())+" baus "+reach+" de "+holds.size());
                    if(reach==0) wrong.add(id);
                }
                s.disband();
                retire(s.ship);
            });
            test.assertTrue(wrong.isEmpty(),"bau inalcancavel em "+wrong);
            test.succeed();
        });
    }

    /** The SMP's side of it: its own rules in charge of the same thieves, and the events any mod can listen to. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota3",timeoutTicks=3200)
    public static void sistema(GameTestHelper test) {
        if(skip(test,"sistema")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        var calls=new TreeMap<String,Integer>();
        var id=ResourceLocation.parse("meusmp:roubo");
        SeaCrewApi.registerRobbery(id,new Robbery() {
            private void call(String name) { calls.merge(name,1,Integer::sum); }
            @Override public boolean allowed(Heist heist) { call("allowed"); return true; }
            @Override public List<BlockPos> targets(Heist heist) { call("targets"); var all=Goods.holds(level,heist.victim()); return heist.taken()>=2 || all.isEmpty()?List.of():all.subList(0,1); }
            @Override public int effort(Heist heist,Mob thief,BlockPos at,int usual) { call("effort"); return 30; }
            @Override public void working(Heist heist,Mob thief,BlockPos at,double done) { call("working"); }
            @Override public List<ItemStack> take(Heist heist,Mob thief,BlockPos at) { call("take"); return List.of(new ItemStack(Items.EMERALD,7)); }
            @Override public void delivered(Heist heist,Mob thief,List<ItemStack> loot) { call("delivered"); loot.replaceAll(s->new ItemStack(Items.GOLD_INGOT,s.getCount()*2)); }
            @Override public void finished(Heist heist,boolean clean) { call("finished"+(clean?" limpo":" sujo")); }
        });
        java.util.function.Consumer<HeistEvent.Take> hear=event->calls.merge("evento",event.loot().getFirst().getCount(),Integer::sum);
        NeoForge.EVENT_BUS.addListener(HeistEvent.Take.class,hear);
        CrewConfig.witness.set(false);
        CrewConfig.robber.set(id.toString());
        var boat=launch(test,"fisher",120,70,-90);
        empty(boat);
        var thieves=launch(test,"skiff",84,110,-90);
        test.runAfterDelay(5,()->clear(level,thieves));
        var habit=thieves.habits.values().iterator().next();
        for(int t=20;t<3000;t++) {
            int now=t;
            test.runAfterDelay(t,()->{
                if(over[0]) return;
                if(now%100==0) say("sistema "+now+" "+habit+" "+calls+" "+state(thieves));
                if(!calls.containsKey("finished limpo") && !calls.containsKey("finished sujo")) return;
                int gold=count(level,thieves,Items.GOLD_INGOT);
                say("sistema fim "+calls+" ouro "+gold);
                CrewConfig.robber.set("");
                CrewConfig.witness.set(true);
                NeoForge.EVENT_BUS.unregister(hear);
                retire(boat.ship);
                thieves.disband();
                retire(thieves.ship);
                for(var need:List.of("allowed","targets","effort","working","take","delivered","evento","finished limpo")) test.assertTrue(calls.containsKey(need),"faltou "+need+" em "+calls);
                test.assertTrue(gold==14*calls.get("take") && calls.get("evento")==7*calls.get("take"),"o saque trocado nao chegou: "+gold+" "+calls);
                over[0]=true;
                test.succeed();
            });
        }
    }

    /** The worst moments for things to go wrong: the world saves with loot in the air, then the victim is gone under their feet. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota9",timeoutTicks=4200)
    public static void imprevistos(GameTestHelper test) {
        if(skip(test,"imprevistos")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        CrewConfig.witness.set(false);
        var shop=launch(test,"trader",120,70,-90);
        empty(shop);
        var now=new Object() { CrewShip thieves=launch(test,"thief",84,108,-90); int start,men,stage; long since; };
        test.runAfterDelay(5,()->{
            clear(level,shop);
            clear(level,now.thieves);
            for(var pos:Goods.holds(level,shop.ship)) Goods.stow(level,List.of(pos),new ItemStack(Items.DIAMOND,20));
        });
        test.runAfterDelay(10,()->{ now.start=count(level,shop,Items.DIAMOND); now.men=now.thieves.sailors.size(); });
        for(int t=20;t<4000;t++) { int tick=t; test.runAfterDelay(t,()->{
            if(over[0]) return;
            var crew=now.thieves;
            if(tick%100==0) say("imprevistos "+tick+" fase "+now.stage+" "+crew.habits.values()+" "+state(crew));
            switch(now.stage) {
                case 0 -> {
                    if(crew.sailors.stream().filter(s->s.visiting() && !s.bag.isEmpty()).count()<2) return;
                    int away=crew.sailors.stream().flatMap(s->s.bag.stream()).mapToInt(ItemStack::getCount).sum();
                    say("imprevistos salva com "+away+" diamantes na sacola");
                    CrewFleet.saving(crew.ship);
                    crew.fleet.dismiss(crew);
                    crew.unload();
                    now.stage=1;
                    now.since=tick;
                }
                case 1 -> {
                    if(tick-now.since<30) return;
                    var back=crew.fleet.at(crew.ship);
                    test.assertTrue(back!=null && back.active() && back.sailors.size()==now.men,"voltaram "+(back==null?-1:back.sailors.size())+" de "+now.men);
                    now.thieves=back;
                    now.stage=2;
                    now.since=tick;
                }
                case 2 -> {
                    if(tick-now.since<60) return;
                    int here=count(level,crew,Items.DIAMOND),there=count(level,shop,Items.DIAMOND);
                    say("imprevistos depois de carregar: "+here+" no porao, "+there+" na loja, de "+now.start);
                    test.assertTrue(here>0 && here+there==now.start,"diamantes "+here+" + "+there+" de "+now.start);
                    // Again, as if nobody had been robbed.
                    SeaLedger.of(level).date("robbed",shop.ship.getUniqueId(),level.getGameTime()-1_000_000);
                    now.stage=3;
                }
                case 3 -> {
                    if(crew.sailors.stream().filter(Sailor::visiting).count()<2) return;
                    say("imprevistos some a loja");
                    shop.ship.markRemoved();
                    now.stage=4;
                    now.since=tick;
                }
                case 4 -> {
                    if(tick-now.since<200) return;
                    long lost=crew.sailors.stream().filter(s->s.visiting() || s.lent || s.mob==null || !s.mob.isAlive()).count();
                    say("imprevistos fim: "+crew.sailors.size()+" a bordo, "+lost+" perdidos, "+crew.habits.values());
                    over[0]=true;
                    CrewConfig.witness.set(true);
                    test.assertTrue(crew.sailors.size()==now.men && lost==0,"sobraram "+crew.sailors.size()+" de "+now.men+", "+lost+" perdidos");
                    crew.disband();
                    retire(crew.ship);
                    test.runAfterDelay(20,test::succeed);
                }
            }
        }); }
    }

    // ------------------------------------------------------------ visitas
    private static void place(ServerPlayer player,CrewShip on,net.minecraft.world.phys.Vec3 spot) {
        var at=Sailor.world(on.ship,spot);
        player.setPos(at.x,at.y,at.z);
        ((dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension)player).sable$setTrackingSubLevel(on.ship);
    }
    /** The good ones, one after the other, at the side of the same boat. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota4",timeoutTicks=9000)
    public static void visitas(GameTestHelper test) {
        if(skip(test,"visitas")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        // The sea carries an empty boat to the wall of the basin in a minute or two, so every guest finds a new one.
        var berth=new Object() {
            CrewShip home;
            net.minecraft.world.phys.Vec3 spot;
            void renew() {
                if(home!=null) home.ship.markRemoved();
                home=launch(test,"fisher",150,96,-90);
                spot=home.stations.stream().filter(x->x instanceof Station.Post).findFirst().orElseThrow().stand;
                empty(home);
            }
        };
        berth.renew();
        var player=new net.neoforged.neoforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Toin"));
        place(player,berth.home,berth.spot);
        level.addNewPlayer(player);
        var name=player.getGameProfile().getName();
        SeaLedger.of(level).post(name,"Fulano",new ItemStack(Items.DIAMOND,3));
        var order=new ArrayDeque<>(List.of("noel","canoe","healer","courier","trader","bards"));
        var now=new Object() { String id; CrewShip ship; long since; final Set<UUID> gifts=new HashSet<>(); };
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.ProjectileImpactEvent.class,e->{
            if(e.getProjectile() instanceof net.minecraft.world.entity.projectile.ThrownPotion p) {
                var hit=e.getRayTraceResult().getLocation();
                say("visita pocao em "+hit.subtract(player.position())+" "+(e.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult b?level.getBlockState(b.getBlockPos()).getBlock()+" "+(Sable.HELPER.getContaining(level,b.getBlockPos())==berth.home.ship):e.getRayTraceResult().getType().toString()));
            }
        });
        for(int t=40;t<8900;t++) test.runAfterDelay(t,()->{
            if(over[0]) return;
            place(player,berth.home,berth.spot);
            if(now.ship==null) {
                now.id=order.poll();
                if(now.id==null) { berth.home.ship.markRemoved(); level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); over[0]=true;
                test.succeed(); return; }
                now.since=level.getGameTime();
                berth.renew();
                var home=berth.home;
                if(now.id.equals("healer")) {
                    player.setHealth(5);
                    var box=home.ship.getPlot().getBoundingBox();
                    int holes=0;
                    for(var pos:BlockPos.betweenClosed(box.minX(),box.minY()+2,box.minZ()+4,box.maxX(),box.minY()+4,box.maxZ()-4)) {
                        if(holes<4 && pos.getZ()%3==0 && com.toin.piratesableseas.hull.HullDamageManager.puncture(level,pos.immutable(),null,false)) holes++;
                    }
                    say("visita furos "+leaks(level,home));
                }
                // The scouts only notice somebody within 64 blocks. From farther out their first waypoint would decide the trial.
                now.ship=launch(test,now.id,now.id.equals("canoe")?122:96,60,-90);
                return;
            }
            var s=now.ship;
            var home=berth.home;
            long age=level.getGameTime()-now.since;
            double far=s.position().distanceTo(player.position());
            var near=level.getEntitiesOfClass(ItemEntity.class,player.getBoundingBox().inflate(7));
            for(var i:level.getEntitiesOfClass(ItemEntity.class,player.getBoundingBox().inflate(20))) if(s.sailors.stream().allMatch(m->m.mob==null || i.distanceToSqr(m.mob)>4)) now.gifts.add(i.getUUID());
            if(age%100==0) say("visita "+now.id+" "+age+" a "+(int)far+" blocos "+state(s)+" coisas "+near.stream().map(i->i.getItem().toString()).toList()
                    +(now.id.equals("healer")?" vida "+player.getHealth()+" furos "+leaks(level,home)+" la "+s.sailors.stream().filter(Sailor::visiting).count():""));
            boolean done=switch(now.id) {
                case "courier" -> near.stream().anyMatch(i->i.getItem().is(Items.WRITTEN_BOOK)) && near.stream().anyMatch(i->i.getItem().is(Items.DIAMOND));
                case "trader" -> far<14 && s.speed()<.6 && s.sailors.stream().anyMatch(m->m.mob instanceof net.minecraft.world.entity.npc.AbstractVillager v && v.getOffers().size()==14);
                case "healer" -> player.getHealth()>12 && leaks(level,home)==0 && s.sailors.stream().noneMatch(Sailor::visiting) && age>200;
                case "bards" -> player.hasEffect(net.minecraft.world.effect.MobEffects.LUCK);
                case "noel" -> now.gifts.size()>=2;
                default -> far<20;
            };
            if(done) {
                say("visita "+now.id+" pronta em "+age);
                for(var i:near) i.discard();
                s.disband();
                for(var m:level.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(BlockPos.containing(s.position())).inflate(26,12,26))) m.discard();
                s.ship.markRemoved();
                now.ship=null;
                now.gifts.clear();
            } else if(age>=1450) { over[0]=true; s.disband(); retire(s.ship); retire(home.ship); level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); test.fail(now.id+" nao fez a visita: a "+far+" blocos, "+state(s)); }
        });
    }
    private static long leaks(ServerLevel level,CrewShip s) {
        var id=s.ship.getUniqueId().toString();
        return com.toin.piratesableseas.hull.HullDamageData.get(level).damage.values().stream().filter(d->d.shipId().equals(id) && d.leaks()).count();
    }

    // ------------------------------------------------------------ lei, fogo e companhia
    /** A pirate goes for a fisherman, the red flare goes up and the guard comes. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota5",timeoutTicks=1600)
    public static void guarda(GameTestHelper test) {
        if(skip(test,"guarda")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        var fisher=launch(test,"fisher",60,60,-90);
        var guard=launch(test,"cutter",290,130,90);
        var pirate=launch(test,"corsair",60,130,-90);
        CrewFleet.command(pirate,null);
        double[] far={0};
        test.runAfterDelay(60,()->{
            guard.quarry=null;
            far[0]=guard.position().distanceTo(fisher.position());
            fisher.provoke(pirate.sailors.getFirst().mob);
            test.assertTrue(fisher.fleet.call!=null,"ninguem pediu socorro");
        });
        for(int t=80;t<1500;t++) { int now=t; test.runAfterDelay(t,()->{
            if(over[0]) return;
            if(now%150==0) say("guarda "+now+" "+state(guard)+" alvo "+(guard.quarry==null?"-":(int)guard.quarry.range())+" pescador "+state(fisher));
            if(guard.quarry!=null && guard.quarry.ship==pirate.ship && guard.position().distanceTo(fisher.position())<far[0]-40) {
                say("guarda chegou em "+now);
                for(var s:List.of(fisher,guard,pirate)) { s.disband(); retire(s.ship); }
                over[0]=true;
                test.succeed();
            }
        }); }
    }
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota6",timeoutTicks=1500)
    public static void brulote(GameTestHelper test) {
        if(skip(test,"brulote")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        var target=launch(test,"merchant",240,96,-90);
        CrewFleet.command(target,null);
        target.course(-90,0,false);
        var fire=launch(test,"fireship",150,60,-90);
        for(int t=40;t<1450;t++) { int now=t; test.runAfterDelay(t,()->{
            if(over[0]) return;
            long holes=com.toin.piratesableseas.hull.HullDamageData.get(level).damage.values().stream().filter(d->d.shipId().equals(target.ship.getUniqueId().toString())).count();
            if(now%80==0) say("brulote "+now+" "+(fire.active()?state(fire):"acabou")+" alvo a "+(int)fire.position().distanceTo(target.position())+" danos "+holes);
            if(holes>0 && (!fire.active() || fire.sailors.size()<=3)) {
                say("brulote explodiu em "+now+" com "+holes+" danos");
                target.disband();
                fire.disband();
                retire(target.ship);
                retire(fire.ship);
                over[0]=true;
                test.runAfterDelay(20,test::succeed);
            }
        }); }
    }
    /** Two boats behind a leader keep their places without touching. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota7",timeoutTicks=1100)
    public static void comboio(GameTestHelper test) {
        if(skip(test,"comboio")) return;
        var level=test.getLevel();
        sea(level);
        var first=launch(test,"gunboat",60,96,-90);
        var mates=List.of(launch(test,"gunboat",36,70,-90),launch(test,"gunboat",36,122,-90));
        for(int i=0;i<2;i++) { mates.get(i).leader=first.ship.getUniqueId(); mates.get(i).berth=i; }
        double[] least={99},most={0};
        for(int t=300;t<=1000;t++) { int now=t; test.runAfterDelay(t,()->{
            for(var m:mates) { double d=m.position().distanceTo(first.position()); least[0]=Math.min(least[0],d); if(now>600) most[0]=Math.max(most[0],d); }
            least[0]=Math.min(least[0],mates.get(0).position().distanceTo(mates.get(1).position()));
            if(now%100==0) say("comboio "+now+" "+state(first)+" / "+state(mates.get(0))+" / "+state(mates.get(1)));
            if(now==1000) {
                say("comboio entre "+least[0]+" e "+most[0]);
                test.assertTrue(least[0]>9 && most[0]<70,"formacao de "+least[0]+" a "+most[0]);
                first.disband(); retire(first.ship);
                for(var m:mates) { m.disband(); retire(m.ship); }
                test.succeed();
            }
        }); }
    }
    /** Nobody around, and the barrels still fill up. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota10",timeoutTicks=3200)
    public static void pesca(GameTestHelper test) {
        if(skip(test,"pesca")) return;
        var level=test.getLevel();
        sea(level);
        boolean[] over={false};
        var boat=launch(test,"fisher",150,96,-90);
        test.runAfterDelay(5,()->clear(level,boat));
        for(int t=20;t<3100;t+=20) { int now=t; test.runAfterDelay(t,()->{
            if(over[0]) return;
            var fish=new TreeMap<String,Integer>();
            for(var pos:Goods.holds(level,boat.ship)) { var h=Goods.of(level,pos); for(int i=0;i<h.getSlots();i++) if(!h.getStackInSlot(i).isEmpty()) fish.merge(h.getStackInSlot(i).getItem().toString(),h.getStackInSlot(i).getCount(),Integer::sum); }
            if(now%300==0) say("pesca "+now+" "+fish+" "+state(boat));
            if(fish.values().stream().mapToInt(x->x).sum()<4) return;
            say("pesca pronta em "+now+" "+fish);
            over[0]=true;
            boat.disband();
            retire(boat.ship);
            test.succeed();
        }); }
    }
    /** A habit from another mod, read from a ship file with its own settings. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota8",timeoutTicks=300)
    public static void habito(GameTestHelper test) {
        if(skip(test,"habito")) return;
        var level=test.getLevel();
        sea(level);
        var seen=new int[3];
        SeaCrewApi.registerHabit(ResourceLocation.parse("meusmp:gira"),com.mojang.serialization.Codec.INT.optionalFieldOf("volta",5),(ship,turn)->new ShipHabit() {
            @Override public boolean think(CrewedShip s) { seen[0]++; seen[2]=turn; s.course(s.heading()+turn,.5,true); return true; }
            @Override public void tick(CrewedShip s) { seen[1]++; }
        });
        var file="{\"model\":{\"structure\":\"sableseas:ships/skiff\",\"waterline\":3.6},\"crew\":[{\"role\":\"helmsman\",\"entity\":\"minecraft:villager\"}],\"habits\":[{\"type\":\"meusmp:gira\",\"volta\":40},\"sableseas:fish\"]}";
        var read=ShipDefinition.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,com.google.gson.JsonParser.parseString(file)).getOrThrow();
        test.assertTrue(read.habits().size()==2,"habitos lidos "+read.habits());
        test.assertTrue(ShipDefinition.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,com.google.gson.JsonParser.parseString(file.replace("meusmp:gira","meusmp:nada"))).error().isPresent(),"habito inexistente passou");
        SeaCrewApi.registerShip(ResourceLocation.parse("meusmp:barco"),read);
        var ship=(CrewShip)SeaCrewApi.spawn(level,ResourceLocation.parse("meusmp:barco"),new net.minecraft.world.phys.Vec3(150,63,96),0).orElseThrow();
        test.runAfterDelay(200,()->{
            say("habito "+Arrays.toString(seen)+" rumo "+ship.heading());
            test.assertTrue(seen[0]>30 && seen[1]>150 && seen[2]==40,"habito "+Arrays.toString(seen));
            ship.disband();
            retire(ship.ship);
            test.succeed();
        });
    }

    // ------------------------------------------------------------ ofícios de bordo
    /** Everything there is to do on board, one thing after the other, by nobody but the crew. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota13",timeoutTicks=9000)
    public static void oficio(GameTestHelper test) {
        if(skip(test,"oficio")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var s=launch(test,"courier",150,96,-90);
        var plot=new Object() { List<BlockPos> spots=List.of(); List<net.minecraft.world.level.block.state.BlockState> was=List.of(); long rung; double wettest; };
        record Case(String name,int limit,Runnable start,java.util.function.BooleanSupplier done,java.util.function.Supplier<String> look) {}
        var cases=new ArrayDeque<Case>();
        java.util.function.Function<java.util.function.Predicate<net.minecraft.world.level.block.state.BlockState>,List<BlockPos>> find=is->{
            var box=s.ship.getPlot().getBoundingBox();
            var out=new ArrayList<BlockPos>();
            for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ())) if(is.test(level.getBlockState(at))) out.add(at.immutable());
            return out;
        };
        java.util.function.Consumer<List<BlockPos>> smash=spots->{
            plot.spots=spots;
            plot.was=spots.stream().map(level::getBlockState).toList();
            for(var at:spots) level.destroyBlock(at,false);
        };
        java.util.function.BooleanSupplier whole=()->{
            for(int i=0;i<plot.spots.size();i++) if(!level.getBlockState(plot.spots.get(i)).is(plot.was.get(i).getBlock())) return false;
            return true;
        };
        java.util.function.Supplier<String> gaps=()->plot.spots.stream().filter(level::isEmptyBlock).count()+" de "+plot.spots.size()+" faltando";
        var capstans=s.stations.stream().filter(x->x instanceof Station.Capstan).map(x->(Station.Capstan)x).toList();
        test.assertTrue(capstans.size()==2,"cabrestantes "+capstans.size());
        cases.add(new Case("furo e agua no porao",2600,()->{
            var box=s.ship.getPlot().getBoundingBox();
            int holes=0;
            for(var pos:BlockPos.betweenClosed(box.minX(),box.minY()+2,box.minZ()+5,box.maxX(),box.minY()+4,box.maxZ()-5))
                if(holes<4 && pos.getZ()%3==0 && com.toin.piratesableseas.hull.HullDamageManager.puncture(level,pos.immutable(),null,false)) holes++;
            say("oficio furos "+holes);
        },()->{ plot.wettest=Math.max(plot.wettest,s.flooding()); return leaks(level,s)==0 && s.flooding()<.004 && plot.wettest>0; },()->"furos "+leaks(level,s)+" agua "+s.flooding()));
        cases.add(new Case("tabua arrancada",1500,()->{
            var rail=find.apply(b->b.is(net.minecraft.world.level.block.Blocks.BIRCH_PLANKS));
            smash.accept(List.of(rail.getLast(),rail.get(rail.size()-6),rail.get(rail.size()*3/4)));
        },whole,gaps));
        cases.add(new Case("verga derrubada com vela e tudo",2400,()->{
            var yard=find.apply(b->true).stream().filter(at->{ var be=level.getBlockEntity(at); return be!=null && com.toin.piratesableseas.navigation.CrewRig.canvas(be); }).findFirst().orElseThrow();
            smash.accept(List.of(yard));
        },()->whole.getAsBoolean() && s.stations.stream().filter(x->x instanceof Station.Winch).count()==2 && s.stations.stream().filter(x->x instanceof Station.Winch)
                .allMatch(x->com.toin.piratesableseas.navigation.CrewRig.sail(level.getBlockEntity(x.pos))!=null),()->gaps.get()+", guinchos com vela "+s.stations.stream().filter(x->x instanceof Station.Winch).count()));
        cases.add(new Case("vela rasgada",1500,()->{
            plot.spots=find.apply(b->true).stream().filter(at->{ var be=level.getBlockEntity(at); return be!=null && com.toin.piratesableseas.navigation.CrewRig.canvas(be); }).toList();
            for(var at:plot.spots) {
                var be=level.getBlockEntity(at);
                var tag=be.saveWithFullMetadata(level.registryAccess());
                tag.putInt("Damage",2);
                be.loadWithComponents(tag,level.registryAccess());
            }
        },()->plot.spots.stream().allMatch(at->com.toin.piratesableseas.navigation.CrewRig.damage(level.getBlockEntity(at))==0),()->"condicao "+s.rigging()));
        cases.add(new Case("fogo e sino",900,()->{
            plot.rung=s.house.rung;
            var deck=s.stations.stream().filter(x->x instanceof Station.Post).map(x->BlockPos.containing(x.stand)).findFirst().orElseThrow();
            plot.spots=java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(deck.offset(-1,0,0),deck.offset(1,0,2)).spliterator(),false).map(BlockPos::immutable)
                    .filter(at->level.isEmptyBlock(at) && level.getBlockState(at.below()).isSolid()).limit(3).toList();
            for(var at:plot.spots) level.setBlockAndUpdate(at,net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
            say("oficio fogo em "+plot.spots.size()+" "+find.apply(b->b.is(net.minecraft.tags.BlockTags.FIRE)).size());
        },()->find.apply(b->b.is(net.minecraft.tags.BlockTags.FIRE)).isEmpty() && s.house.rung>plot.rung,()->"chamas "+find.apply(b->b.is(net.minecraft.tags.BlockTags.FIRE)).size()+" sino "+(s.house.rung>plot.rung)));
        cases.add(new Case("velas acesas e ancora no fundo a noite",1800,()->{
            level.setDayTime(14000);
            plot.spots=find.apply(b->b.is(net.minecraft.tags.BlockTags.CANDLES));
        },()->plot.spots.size()==2 && plot.spots.stream().allMatch(at->level.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT))
                && !capstans.getFirst().raised() && s.speed()<.6 && ((com.toin.piratesableseas.anchor.AnchorBlockEntity)level.getBlockEntity(capstans.getFirst().pos)).getAnchorState()==com.toin.piratesableseas.anchor.AnchorBlockEntity.State.GROUNDED,
                ()->"velas "+plot.spots.stream().filter(at->level.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)).count()+" ancora "+anchor(level,capstans)));
        cases.add(new Case("ancora icada e velas apagadas de manha",2200,()->level.setDayTime(500),()->capstans.getFirst().raised() && s.speed()>1
                && plot.spots.stream().noneMatch(at->level.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)),()->"ancora "+anchor(level,capstans)+" posto "+capstans.stream().map(c->c.worker==null?"-":c.worker.role.toString()).toList()));
        boolean[] over={false};
        long[] since={-1};
        for(int t=60;t<8900;t++) test.runAfterDelay(t,()->{
            if(over[0]) return;
            long now=level.getGameTime();
            var c=cases.peek();
            if(since[0]<0) { since[0]=now; c.start.run(); return; }
            long age=now-since[0];
            if(age%5!=0) return;
            boolean done=age>10 && c.done.getAsBoolean();
            if(age%100==0 || done) say("oficio "+c.name+" "+age+": "+c.look.get()+"; "+s.stations.stream().filter(x->x instanceof Station.Errand).map(Object::toString).toList()+" "+s.house+" "+state(s));
            if(done) {
                say("oficio ok: "+c.name+" em "+age);
                cases.poll();
                since[0]=-1;
                if(cases.isEmpty()) {
                    over[0]=true;
                    s.disband();
                    retire(s.ship);
                    test.runAfterDelay(20,test::succeed);
                }
            } else if(age>c.limit) { over[0]=true; test.fail("oficio "+c.name+": "+c.look.get()+" "+state(s)); }
        });
    }
    private static String anchor(ServerLevel level,List<Station.Capstan> capstans) {
        return level.getBlockEntity(capstans.getFirst().pos) instanceof com.toin.piratesableseas.anchor.AnchorBlockEntity a?a.getAnchorState()+" cabo "+(a.hasRope()?String.format(Locale.ROOT,"%.1f",a.getRopeLength()):"nenhum"):"sumiu";
    }
    /** Down through the hatch to a hole in the hold, and the hatch shut again. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota12",timeoutTicks=2600)
    public static void escotilha(GameTestHelper test) {
        if(skip(test,"escotilha")) return;
        var level=test.getLevel();
        sea(level);
        level.setDayTime(1000);
        var s=launch(test,"corsair",150,96,-90);
        var seen=new Object() { BlockPos hatch; boolean opened,over; };
        test.runAfterDelay(60,()->{
            var box=s.ship.getPlot().getBoundingBox();
            for(var at:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()))
                if(level.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock && level.getBlockState(at.below()).is(net.minecraft.tags.BlockTags.CLIMBABLE)) seen.hatch=at.immutable();
            test.assertTrue(seen.hatch!=null,"sem escotilha");
            int holes=0;
            for(var pos:BlockPos.betweenClosed(box.minX(),box.minY()+2,box.minZ()+9,box.maxX(),box.minY()+3,box.maxZ()-9))
                if(holes<3 && pos.getZ()%4==0 && com.toin.piratesableseas.hull.HullDamageManager.puncture(level,pos.immutable(),null,false)) holes++;
            test.assertTrue(holes==3,"furos "+holes);
        });
        for(int t=70;t<2500;t++) { int now=t; test.runAfterDelay(t,()->{
            if(seen.over) return;
            boolean open=level.getBlockState(seen.hatch).getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN);
            seen.opened|=open;
            if(now%200==0) say("escotilha "+now+" aberta "+open+" ja abriu "+seen.opened+" furos "+leaks(level,s)+" "+state(s));
            if(!seen.opened || open || leaks(level,s)>0 || s.flooding()>.004) return;
            say("escotilha ok em "+now);
            seen.over=true;
            s.disband();
            retire(s.ship);
            test.runAfterDelay(20,test::succeed);
        }); }
    }
}
