package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/** Cenas num oceano de verdade, para olhar o que os testes não veem. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class ShipGallery {
    private static final String SCENE=System.getProperty("sableseas.shipGallery","");
    private static final long BORN=System.nanoTime();
    private static boolean entered,built;
    private static int stuck;
    private static volatile String wanted;
    private static long begun=-1,done=Long.MAX_VALUE,ready;
    private static BlockPos sea;
    private static CrewShip a,b;
    /** Camera: ship, offset in metres (starboard, up, ahead) and the same for the point it looks at. */
    private static CrewShip subject;
    private static Vec3 eye=Vec3.ZERO,aim=Vec3.ZERO;
    private static Supplier<Vec3> focus;
    private static final TreeMap<Long,List<Consumer<ServerLevel>>> script=new TreeMap<>();

    private static final Map<CrewShip,Long> hits=new IdentityHashMap<>();
    static void say(String text) { System.out.println("NAVIOS "+text); }
    private static void at(long tick,Consumer<ServerLevel> act) { script.computeIfAbsent(tick,k->new ArrayList<>()).add(act); }
    private static void shot(long tick,String name) { at(tick,l->wanted=name); }
    private static void look(long tick,Supplier<CrewShip> ship,double ex,double ey,double ez,double ax,double ay,double az) {
        at(tick,l->{ subject=ship.get(); eye=new Vec3(ex,ey,ez); aim=new Vec3(ax,ay,az); focus=null; });
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(System.nanoTime()-BORN>2_100_000_000_000L) { say("tempo esgotado"); mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        // Nobody is watching this screen, so a notice that keeps coming back does not hold the world.
        if(!entered && (mc.screen instanceof TitleScreen || stuck>=200) && mc.getOverlay()==null) {
            entered=true;
            var rules=new GameRules();
            mc.createWorldOpenFlows().createFreshLevel("Navios-"+System.currentTimeMillis(),
                    new LevelSettings("Navios",GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        // Another mod may put a notice in front of the title or of the world.
        if(mc.player==null && mc.screen!=null && !(mc.screen instanceof TitleScreen) && mc.getOverlay()==null && ++stuck%200==0) {
            say("parado na tela "+mc.screen.getClass().getName()+": "+mc.screen.getTitle().getString());
            Screenshot.grab(mc.gameDirectory,"tela-"+stuck+".png",mc.getMainRenderTarget(),c->{});
        }
        if(mc.player==null) return;
        if(mc.screen!=null && !mc.screen.getClass().getName().startsWith("net.minecraft.") && !mc.screen.getClass().getName().startsWith("com.toin.")) mc.setScreen(null);
        mc.options.hideGui=!SCENE.equals("caca");
        var name=wanted;
        if(name!=null) {
            wanted=null;
            Screenshot.grab(mc.gameDirectory,SCENE+"-"+name+".png",mc.getMainRenderTarget(),c->say("foto "+name+" fps "+mc.getFps()+" shader "+com.toin.piratesableseas.client.IrisCompat.isShaderPackActive(mc.level.getGameTime())));
        }
        if(name!=null && SCENE.equals("berco")) still(mc);
        if(SCENE.equals("caca")) play(mc);
        if(done==0) mc.stop();
    }

    /** Columns of open sea that the client holds as still, and what stands there. */
    private static void still(Minecraft mc) {
        int n=0; var why=new TreeMap<String,Integer>(); var box=new int[]{999,-999,999,-999};
        var pos=new BlockPos.MutableBlockPos();
        for(int x=-40;x<=40;x++) for(int z=-40;z<=40;z++) {
            int wx=sea.getX()+x,wz=sea.getZ()+z;
            for(int y=62;y<72;y++) {
                var state=mc.level.getBlockState(pos.set(wx,y,wz));
                if(y==62?!mc.level.getChunkAt(pos).getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER):!state.isAir()) why.merge(x+" "+y+" "+z+" "+state,1,Integer::sum);
            }
            if(com.toin.piratesableseas.ocean.OceanEnvironment.getWaveFactor(mc.level,wx+.5,wz+.5)>0) continue;
            n++; box[0]=Math.min(box[0],x); box[1]=Math.max(box[1],x); box[2]=Math.min(box[2],z); box[3]=Math.max(box[3],z);
        }
        say("agua parada "+n+" colunas em "+Arrays.toString(box)+", navio "+(a==null?"-":BlockPos.containing(a.ship.logicalPose().position().x()-sea.getX(),63,a.ship.logicalPose().position().z()-sea.getZ()).toShortString())+", motivos "+why.size()+" "+why.keySet().stream().limit(6).toList());
    }
    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var level=event.getServer().overworld();
        var players=event.getServer().getPlayerList().getPlayers();
        if(players.isEmpty()) return;
        var player=players.getFirst();
        if(!built) {
            built=true;
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,event.getServer());
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,event.getServer());
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,event.getServer());
            level.setDayTime(3500);
            var found=level.findClosestBiome3d(x->x.is(BiomeTags.IS_DEEP_OCEAN),new BlockPos(1866,60,3),6000,64,64);
            sea=found==null?new BlockPos(1866,63,3):found.getFirst().atY(63);
            say("mar em "+sea);
            level.getServer().tickRateManager().setTickRate(Float.parseFloat(System.getProperty("sableseas.rate","20")));
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level,sea.getX(),84,sea.getZ(),0,20);
            ready=System.nanoTime()+Long.getLong("sableseas.warm",0L)*1_000_000_000L;
            begun=level.getGameTime();
            scene();
            return;
        }
        // Let the sea floor load before the first ship, or the photos show a sea without a bottom.
        if(System.nanoTime()<ready) { begun=level.getGameTime(); return; }
        long t=level.getGameTime()-begun;
        while(!script.isEmpty() && script.firstKey()<=t) for(var act:script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch(RuntimeException broken) { say("cena falhou "+broken); broken.printStackTrace(); done=0; }
        }
        a=fresh(level,a);
        b=fresh(level,b);
        subject=fresh(level,subject);
        watching=fresh(level,watching);
        if(subject!=null && !subject.ship.isRemoved()) film(level,player);
        if(beside!=null) {
            var p=beside.at();
            var from=aboard?inside(off):new Vec3(p.x+off.x,p.y+off.y,p.z+off.z);
            var d=(aboard?inside(look):new Vec3(p.x,p.y,p.z)).subtract(from);
            player.teleportTo(level,from.x,from.y-player.getEyeHeight(),from.z,(float)Seamanship.heading(d.x,d.z),(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        }
        for(var s:new CrewShip[]{a,b}) if(a!=null && b!=null) {
            long hit=com.toin.piratesableseas.navigation.CrewRig.struck(level,s.ship);
            if(hit>0 && !Objects.equals(hits.put(s,hit),hit)) say(t+" acerto no "+(s==a?"primeiro":"segundo")+", a "+(int)gap()+" blocos");
        }
        if(t%100==0 && a!=null && b!=null && !b.active() && !b.ship.isRemoved()) {
            var p=b.ship.logicalPose().position();
            say(String.format(Locale.ROOT,"%d alvo comum: prumo %.3f fundo %d agua %.2f vel %.1f distancia %.0f",t,ShipTrials.upright(b),b.fleet.chart.depth(p.x(),p.z()),
                    water(level,b),b.ship.latestLinearVelocity.length(),gap()));
        }
        if(t%100==0) for(var s:CrewFleet.of(level).ships()) say(t+" "+ShipTrials.state(s)+" alvo "+(s.quarry==null?"-":(int)s.quarry.range())+" custo "+Math.round(s.fleet.cost));
        if(script.isEmpty()) done=0;
    }
    /** Offsets are taken on the level sea, so a rolling hull is seen rolling. */
    private static void film(ServerLevel level,ServerPlayer player) {
        double h=subject.ship.isRemoved()?0:heading(subject);
        var p=subject.ship.logicalPose().position();
        var from=around(p,h,eye);
        var to=focus!=null?focus.get():around(p,h,aim);
        var d=to.subtract(from);
        player.teleportTo(level,from.x,from.y-player.getEyeHeight(),from.z,(float)Seamanship.heading(d.x,d.z),
                (float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    /** A ship that slept and woke up is another object with the same id. */
    private static CrewShip fresh(ServerLevel level,CrewShip s) {
        if(s==null || !s.ship.isRemoved()) return s;
        return CrewFleet.of(level).ships().stream().filter(x->x.ship.getUniqueId().equals(s.ship.getUniqueId())).findFirst().orElse(s);
    }
    private static double gap() {
        var p=a.ship.logicalPose().position();
        var q=b.ship.logicalPose().position();
        return Math.hypot(p.x()-q.x(),p.z()-q.z());
    }
    private static double water(ServerLevel level,CrewShip s) {
        var hold=com.toin.piratesableseas.flood.ShipFloodManager.status(level,s.ship.getUniqueId().toString());
        return hold==null || hold.interiorCells()==0?0:hold.volume()/hold.interiorCells();
    }
    private static double heading(CrewShip s) {
        var f=s.ship.logicalPose().transformNormal(new Vector3d(s.bow.getStepX(),0,s.bow.getStepZ()));
        return Seamanship.heading(f.x,f.z);
    }
    private static Vec3 around(org.joml.Vector3dc p,double h,Vec3 off) {
        double fx=Seamanship.x(h),fz=Seamanship.z(h);
        return new Vec3(p.x()+fx*off.z-fz*off.x,63+off.y,p.z()+fz*off.z+fx*off.x);
    }
    private static CrewShip launch(ServerLevel l,String id,double dx,double dz,float heading) {
        return ShipLauncher.launch(l,ResourceLocation.parse("sableseas:"+id),new Vec3(sea.getX()+dx,63,sea.getZ()+dz),heading,CrewedShipEvent.Spawning.Reason.API)
                .orElseThrow(()->new IllegalStateException("sem navio "+id));
    }

    private static void scene() {
        switch(SCENE) {
            case "retrato" -> portrait("corsair");
            case "mercador" -> portrait("merchant");
            case "fantasma" -> { at(0,l->l.setDayTime(13400)); portrait("ghost"); }
            case "conves" -> deck();
            case "duelo" -> duel();
            case "caca" -> hunt();
            case "uso" -> daily();
            case "posse" -> prize();
            case "rede" -> lan();
            case "aguas" -> waters();
            case "berco" -> birth();
            case "vitrine" -> showcase();
            default -> say("cena desconhecida "+SCENE);
        }
    }
    private static void portrait(String id) {
        at(200,l->a=launch(l,id,0,0,-60));
        look(201,()->a,34,14,10,0,7,0);
        shot(420,"lado");
        look(440,()->a,-22,9,34,0,7,2);
        shot(500,"proa");
        look(520,()->a,14,9,-34,0,6,0);
        shot(580,"popa");
        look(600,()->a,6,-4.5,-26,0,-3,-10);
        shot(660,"leme");
        look(680,()->a,26,44,-16,0,2,0);
        shot(740,"alto");
    }
    /** Plot positions to the camera's own frame. */
    private static Supplier<Vec3> on(Supplier<BlockPos> plot) {
        return ()->{ var c=plot.get().getCenter(); var p=subject.ship.logicalPose().transformPosition(new Vector3d(c.x,c.y,c.z)); return new Vec3(p.x,p.y,p.z); };
    }
    private static void deck() {
        at(200,l->{ a=launch(l,"corsair",0,0,-60); b=launch(l,"merchant",70,-20,-60); CrewFleet.command(b,null); b.course(-60,.5,true); });
        look(201,()->a,3.4,8.6,-6,0,7.6,-13);
        shot(420,"timao");
        look(430,()->a,-3.2,6.2,-3.5,4,4.6,0);
        shot(500,"canhoes1"); shot(560,"canhoes2"); shot(620,"canhoes3"); shot(680,"canhoes4");
        look(700,()->a,3.2,6.2,-3.5,-4,4.6,0);
        shot(740,"canhoes5"); shot(800,"canhoes6");
        look(820,()->a,4,22,8,0,20,-1);
        shot(880,"gavea");
        look(900,()->a,9,12,-3,0,5,2);
        shot(940,"conves");
    }
    private static void duel() {
        at(200,l->{ a=launch(l,"corsair",0,0,-60); b=launch(l,"merchant",96,40,-60); });
        look(201,()->a,-30,20,-14,0,6,8);
        for(int i=0;i<24;i++) shot(400+i*60,"a"+(char)('a'+i));
        at(1120,l->{ subject=b; eye=new Vec3(30,16,-10); aim=new Vec3(0,5,0); });
    }
    private static void run(ServerLevel l,String command) {
        var p=hero(l);
        say("comando "+command);
        l.getServer().getCommands().performPrefixedCommand(l.getServer().createCommandSourceStack().withEntity(p).withPosition(p.position())
                .withRotation(new net.minecraft.world.phys.Vec2(0,p.getYRot())).withLevel(l).withSource(new net.minecraft.commands.CommandSource() {
            public void sendSystemMessage(net.minecraft.network.chat.Component text) { say("resposta "+text.getString()); }
            public boolean acceptsSuccess() { return true; }
            public boolean acceptsFailure() { return true; }
            public boolean shouldInformAdmins() { return false; }
        }),command);
    }
    private static UUID left;
    private static int people;
    /** Commands, the bottle, natural spawning, NPCs hired on a player's ship and a trip far away and back. */
    private static void daily() {
        at(200,l->run(l,"sableseas ship spawn sableseas:corsair 70 -60"));
        at(210,l->{ a=CrewFleet.of(l).ships().iterator().next(); left=a.ship.getUniqueId(); people=a.sailors.size(); });
        look(211,()->a,30,14,12,0,7,0);
        at(300,l->run(l,"sableseas ship info"));
        shot(310,"comando");
        at(320,l->{ subject=null; hero(l).teleportTo(l,sea.getX()+1500,90,sea.getZ(),0,20); });
        at(620,l->say("uso longe: navios com tripulacao "+CrewFleet.of(l).ships().size()));
        at(640,l->hero(l).teleportTo(l,a.position().x,90,a.position().z,0,20));
        at(900,l->{
            var back=CrewFleet.of(l).ships().stream().filter(s->s.ship.getUniqueId().equals(left)).findFirst().orElse(null);
            say("uso volta: "+(back==null?"SUMIU":ShipTrials.state(back))+" antes eram "+people);
            long loose=l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new net.minecraft.world.phys.AABB(sea).inflate(200),
                    m->m.getPersistentData().contains(Sailor.TAG)).size();
            say("uso mobs marcados no mundo "+loose);
            if(back!=null) { a=back; subject=a; }
        });
        shot(930,"volta");
        at(940,l->{ for(var s:CrewFleet.of(l).ships()) { s.disband(); s.ship.markRemoved(); } subject=null; });
        at(960,l->{
            hero(l).setGameMode(GameType.CREATIVE);
            var p=hero(l);
            p.teleportTo(l,sea.getX(),75,sea.getZ(),-60,5);
            p.getAbilities().flying=true;
            p.onUpdateAbilities();
            var stack=BottledShip.of(ResourceLocation.parse("sableseas:merchant"));
            p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var used=stack.use(l,p,InteractionHand.MAIN_HAND);
            say("uso garrafa "+used.getResult()+" navios "+CrewFleet.of(l).ships().size());
        });
        at(980,l->{
            b=CrewFleet.of(l).ships().iterator().next();
            b.disband();
            for(var mob:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new net.minecraft.world.phys.AABB(sea).inflate(200))) mob.discard();
        });
        at(1000,l->{ var p=hero(l); p.getAbilities().flying=false; p.onUpdateAbilities(); stand(p,b,new Vec3(0,0,-7)); });
        at(1040,l->{
            var p=hero(l);
            for(int i=0;i<6;i++) {
                var mob=net.minecraft.world.entity.EntityType.VILLAGER.create(l);
                mob.moveTo(p.getX()+(i%3)-1,p.getY(),p.getZ()+(i/3)-.5,0,0);
                l.addFreshEntity(mob);
            }
        });
        at(1050,l->run(l,"sableseas ship hire"));
        at(1060,l->{
            var crew=SeaCrewApi.crewOf(b.ship).orElse(null);
            say("uso api "+(crew==null?"sem tripulacao":crew.crew().size()+" contratados, humor "+crew.mood()+", navio na frota "+SeaCrewApi.active(l).size()));
            if(crew==null) return;
            crew.course(30,1,true);
            var target=net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
            target.setNoAi(true);
            target.setNoGravity(true);
            target.moveTo(crew.position().x-60,64,crew.position().z-20,0,0);
            l.addFreshEntity(target);
            crew.target(target);
            a=(CrewShip)crew;
        });
        at(1300,l->say("uso contratados "+ShipTrials.state(a)));
        look(1301,()->a,-9,12,-3,0,5,2);
        shot(1330,"contratados");
        at(1340,l->{
            a.disband();
            a.ship.markRemoved();
            subject=null;
            hero(l).setGameMode(GameType.SPECTATOR);
            hero(l).teleportTo(l,sea.getX(),90,sea.getZ(),0,20);
        });
        at(1400,l->{
            int tries=0;
            while(CrewFleet.of(l).ships().isEmpty() && tries++<20) ShipTraffic.sea(CrewFleet.of(l),hero(l));
            say("uso surgimento natural: "+tries+" tentativas, "+CrewFleet.of(l).ships().stream().map(s->s.id+" a "+(int)s.position().distanceTo(hero(l).position())+" blocos").toList());
        });
        shot(1460,"natural");
    }
    /** The whole story as a player lives it: hunted on a real ship, boarding, winning, steering home. */
    private static void hunt() {
        at(200,l->{
            b=launch(l,"merchant",0,0,-60);
            b.disband();
            for(var mob:l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new net.minecraft.world.phys.AABB(sea).inflate(60))) mob.discard();
            var p=hero(l);
            p.setGameMode(GameType.SURVIVAL);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,99999,3));
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,99999,2));
            stand(p,b,new Vec3(-2.5,4,11));
        });
        at(230,l->{ a=launch(l,"corsair",-60,118,-120); watching=a; });
        for(int i=0;i<9;i++) at(235+i*10,l->say("caca na beira "+ShipTrials.state(a)));
        for(int i=0;i<16;i++) shot(300+i*70,"a"+(char)('a'+i));
        at(1440,l->{
            var p=hero(l);
            p.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_AXE));
            p.getInventory().selected=0;
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,99999,2));
            stand(p,a,new Vec3(0,0,-7));
            fighting=true;
        });
        for(int i=0;i<8;i++) shot(1470+i*60,"b"+(char)('a'+i));
        at(2000,l->{
            fighting=false;
            say("caca luta acabou: ativo "+a.active()+" vida "+hero(l).getHealth());
            for(var man:List.copyOf(a.sailors)) if(man.mob!=null) man.mob.kill();
        });
        at(2060,l->watching=null);
        at(2100,l->{ say("caca proa antes "+(int)heading(a)); });
        at(2110,l->say("caca casco "+com.toin.piratesableseas.hull.NavalPhysics.report(l,a.ship,false).replace('\n',' ')));
        for(int i=0;i<16;i++) at(2065+i*22,ShipGallery::helm);
        shot(2160,"leme1");
        shot(2260,"leme2");
        at(2300,l->say("caca proa no meio "+(int)heading(a)+" vel "+a.ship.latestLinearVelocity.length()));
        at(2420,l->{ say("caca proa depois "+(int)heading(a)+" vel "+a.ship.latestLinearVelocity.length()); steer=0; });
        shot(2421,"leme3");
    }
    private static void helm(ServerLevel l) {
        var wheel=a.anchor.offset(-13/2+6,-28/2+12,-36/2+33);
        say("timao real: angulo "+(l.getBlockEntity(wheel) instanceof com.toin.piratesableseas.navigation.DeckWheel.Drive d?d.getAngle()+"":"?")
                +" jogador "+com.toin.piratesableseas.navigation.CrewRig.steered(l,wheel)+" rolamento "+ShipTrials.running(a)
                +" rumo "+(int)heading(a)+" vel "+a.ship.latestLinearVelocity.length());
        // The ship sails on while the client loads the teleport, so the first jump can land beside the wheel.
        if(com.toin.piratesableseas.navigation.CrewRig.steered(l,wheel)) return;
        steer=0;
        var p=hero(l);
        say("timao solto: modo "+p.gameMode.getGameModeForPlayer()+" jogador em "+com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.worldToLocal(l,p.position(),wheel)+" timao "+wheel.toShortString());
        p.setGameMode(GameType.SURVIVAL);
        stand(p,a,new Vec3(1.7,4,12.4));
        hands=6;
    }
    private static volatile int hands;
    private static ServerPlayer hero(ServerLevel l) { return l.getServer().getPlayerList().getPlayers().getFirst(); }
    /** Shipyard coordinates, the ones in tools/ships/corsair.py. */
    private static void stand(ServerPlayer p,CrewShip on,Vec3 yard) {
        var corner=on.anchor.offset(-13/2,-28/2,-36/2);
        var at=on.ship.logicalPose().transformPosition(new Vector3d(corner.getX()+6+yard.x+.5,corner.getY()+8+yard.y+.05,corner.getZ()+21+yard.z+.5));
        subject=null;
        p.teleportTo(p.serverLevel(),at.x,at.y,at.z,p.getYRot(),0);
    }
    private static volatile CrewShip watching;
    private static volatile boolean fighting;
    private static volatile int steer;
    /** Hands and eyes of the player, through the client like a person would. */
    private static void play(Minecraft mc) {
        var player=mc.player;
        if(watching!=null) {
            var p=watching.ship.logicalPose().position();
            face(player,new Vec3(p.x(),66,p.z()));
        }
        if(fighting && player.tickCount%13==0) {
            var foe=mc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,player.getBoundingBox().inflate(3.2),m->m.isAlive()).stream()
                    .min(Comparator.comparingDouble(m->m.distanceToSqr(player))).orElse(null);
            if(foe!=null) {
                watching=null;
                face(player,foe.getEyePosition());
                mc.gameMode.attack(player,foe);
                player.swing(InteractionHand.MAIN_HAND);
            }
        }
        if(hands>0 && --hands==0) steer=1;
        if(steer==1) {
            steer=2;
            var wheel=a.anchor.offset(-13/2+6,-28/2+12,-36/2+33);
            say("caca timao "+mc.level.getBlockState(wheel));
            mc.gameMode.useItemOn(player,InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(wheel.getCenter(),net.minecraft.core.Direction.UP,wheel,false));
        }
        if(steer==2) mc.options.keyRight.setDown(player.tickCount%200<160);
        if(steer==0) mc.options.keyRight.setDown(false);
    }
    private static void face(net.minecraft.world.entity.player.Player player,Vec3 to) {
        var d=to.subtract(player.getEyePosition());
        player.setYRot((float)Seamanship.heading(d.x,d.z));
        player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    /** The world opens to the network. A second player joins, looks, boards a taken ship and steers her. */
    private static void lan() {
        at(100,l->{
            var server=l.getServer();
            server.setUsesAuthentication(false);
            say("rede aberta "+server.publishServer(GameType.CREATIVE,true,25599));
            try { java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("sableseas.lan"),"open"),"25599"); } catch(java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        });
        at(200,l->{
            a=launch(l,"corsair",0,0,-60);
            CrewFleet.command(a,null);
            a.course(-60,.4,true);
        });
        for(int t=220;t<14000;t++) at(t,l->{
            if(l.getGameTime()%20==0) Guest.report("dono",l);
            var other=guest(l);
            if(other==null) { if(joined>0) { say("rede o convidado saiu"); script.clear(); } return; }
            if(joined++==0) { say("rede convidado chegou"); other.setGameMode(GameType.CREATIVE); other.getAbilities().flying=true; other.onUpdateAbilities(); }
            // A flooded hull and an anchored one beside the ship, while the guest watches.
            if(joined==40) {
                var p=a.ship.logicalPose().position();
                flooded=OpenSea.launch(l,"aberto",BlockPos.containing(p.x()+34,64,p.z()-20),OpenSea.hull("aberto"));
                moored=OpenSea.launch(l,"ancorado",BlockPos.containing(p.x()+4,64,p.z()+34),OpenSea.moored());
            }
            if(joined==100) say("rede ancora "+OpenSea.connect(l,OpenSea.capstan(l,moored),com.toin.piratesableseas.registry.ModBlocks.ANCHOR_HEAD_SMALL.get()));
            if(joined==120) OpenSea.capstan(l,moored).toggle();
            if(joined==140) com.toin.piratesableseas.flood.ShipFloodManager.fill(l,flooded.ship.getUniqueId().toString(),.2f);
            if(joined<500) { var p=a.ship.logicalPose().position(); if(joined%4==0) other.teleportTo(l,p.x()+28,76,p.z()+10,(float)Seamanship.heading(-28,-10),12); }
            if(joined==500) for(var man:List.copyOf(a.sailors)) if(man.mob!=null) man.mob.kill();
            if(joined==560) { other.getAbilities().flying=false; other.onUpdateAbilities(); stand(other,a,new Vec3(1.7,4,12.4)); }
            if(joined==640) {
                say("rede convidado a bordo "+(dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(other)==a.ship)+" rumo "+(int)heading(a));
                var stick=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                stick.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(""+wheel().asLong()));
                other.getInventory().setItem(other.getInventory().selected,stick);
                CrewRigSails(l);
            }
            if(joined>640 && joined%60==0) say("rede leme: timao na mao "+com.toin.piratesableseas.navigation.CrewRig.steered(l,wheel())+" rolamento "+ShipTrials.running(a)+" rumo "+(int)heading(a)+" a bordo "
                    +(dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(other)==a.ship)+" vel "+a.ship.latestLinearVelocity.length());
            if(joined==1240) { say("rede fim"); script.clear(); }
        });
        look(201,()->a,34,14,10,0,7,0);
        for(int i=0;i<4;i++) shot(420+i*200,"dono"+(char)('a'+i));
    }
    private static int joined;
    private static OpenSea.Craft flooded,moored;
    private static BlockPos wheel() { return a.anchor.offset(-13/2+6,-28/2+12,-36/2+33); }
    private static void CrewRigSails(ServerLevel l) {
        for(var holder:a.ship.getPlot().getLoadedChunks()) for(var be:holder.getChunk().getBlockEntities().values())
            if(com.toin.piratesableseas.navigation.CrewRig.canvas(be)) com.toin.piratesableseas.navigation.CrewRig.set(be,1);
    }
    private static ServerPlayer guest(ServerLevel l) { return l.getServer().getPlayerList().getPlayerByName("Marujo"); }

    /** The hull and the water up close: gaps, slabs, stairs, a raft, and piers over and on the water. */
    private static void waters() {
        var fleet=new ArrayList<OpenSea.Craft>();
        String[] kinds={"lajes","escadas","aberto","forro","jangada"};
        at(200,l->{ for(int i=0;i<kinds.length;i++) fleet.add(OpenSea.launch(l,kinds[i],new BlockPos(sea.getX()+(i%3)*34,64,sea.getZ()+(i/3)*40),OpenSea.hull(kinds[i]))); });
        for(int i=0;i<kinds.length;i++) {
            int n=i;
            at(260+i*120,l->beside(fleet.get(n),new Vec3(13,8,9),Vec3.ZERO,false));
            shot(300+i*120,kinds[i]+"-fora");
            at(302+i*120,l->beside(fleet.get(n),new Vec3(.5,.52,.12),new Vec3(.5,.1,.9),true));
            shot(330+i*120,kinds[i]+"-dentro");
            at(332+i*120,l->beside(fleet.get(n),new Vec3(.2,.7,.5),new Vec3(1,.05,.55),true));
            shot(360+i*120,kinds[i]+"-lado");
        }
        int t=260+kinds.length*120;
        at(t,l->{ beside=null;
            for(int x=-2;x<=2;x++) for(int z=-10;z<=10;z++) for(int up=0;up<2;up++) l.setBlock(new BlockPos(sea.getX()+100+16*up+x,63+up,sea.getZ()+z),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
            hero(l).teleportTo(l,sea.getX()+108,65.5-hero(l).getEyeHeight(),sea.getZ()+17,170,7); });
        for(int i=0;i<4;i++) shot(t+60+i*110,"cais"+(char)('a'+i));
    }
    /** A few views for the slow shader packs. */
    private static void showcase() {
        var slabs=new OpenSea.Craft[1];
        at(60,l->{ slabs[0]=OpenSea.launch(l,"lajes",new BlockPos(sea.getX(),64,sea.getZ()),OpenSea.hull("lajes")); a=launch(l,"corsair",60,20,-60); });
        at(120,l->beside(slabs[0],new Vec3(13,8,9),Vec3.ZERO,false));
        shot(160,"lajes-fora");
        at(162,l->beside(slabs[0],new Vec3(.5,.52,.12),new Vec3(.5,.1,.9),true));
        shot(190,"lajes-dentro");
        at(192,l->beside=null);
        look(193,()->a,34,14,10,0,7,0);
        shot(240,"navio");
        look(242,()->a,14,9,-34,0,6,0);
        shot(290,"popa");
    }
    /** The spot where a ship was just assembled. Nothing may stay on the water once she is gone. */
    private static void birth() {
        at(160,l->{ focus=null; hero(l).teleportTo(l,sea.getX()+6,96,sea.getZ()+30,168,45); });
        at(200,l->a=launch(l,"corsair",0,0,-60));
        for(int i=0;i<6;i++) shot(203+i*5,"nasce"+(char)('a'+i));
        for(int i=0;i<10;i++) shot(240+i*50,"berco"+(char)('a'+i));
    }
    private static OpenSea.Craft beside;
    /** Either blocks from the ship, on the world's axes, or a share of her box, on her own. */
    private static Vec3 off=Vec3.ZERO,look=Vec3.ZERO;
    private static boolean aboard;
    private static void beside(OpenSea.Craft c,Vec3 eye,Vec3 to,boolean own) { beside=c; off=eye; look=to; aboard=own; }
    private static Vec3 inside(Vec3 share) {
        var b=beside.ship.getPlot().getBoundingBox();
        return beside.ship.logicalPose().transformPosition(new Vec3(b.minX()+share.x*(b.maxX()+1-b.minX()),b.minY()+share.y*(b.maxY()+1-b.minY()),b.minZ()+share.z*(b.maxZ()+1-b.minZ())));
    }

    private static void prize() {
        at(200,l->{ a=launch(l,"corsair",0,0,-60); b=launch(l,"merchant",80,0,-60); CrewFleet.command(b,null); });
        look(201,()->a,-3.2,6.4,-5,3.5,4.6,0);
        shot(460,"antes");
        at(470,l->{ for(var man:List.copyOf(a.sailors)) man.mob.kill(); });
        shot(540,"depois");
        look(550,()->a,4,9,-7,0,6.5,-13);
        shot(610,"timao");
        look(620,()->a,6,-4.5,-26,0,-3,-10);
        shot(680,"leme");
    }
}
