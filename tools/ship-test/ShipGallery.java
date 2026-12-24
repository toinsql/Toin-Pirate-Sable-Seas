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
    private static volatile String wanted;
    private static long begun=-1,done=Long.MAX_VALUE;
    private static BlockPos sea;
    private static CrewShip a,b;
    /** Camera: ship, offset in metres (starboard, up, ahead) and the same for the point it looks at. */
    private static CrewShip subject;
    private static Vec3 eye=Vec3.ZERO,aim=Vec3.ZERO;
    private static Supplier<Vec3> focus;
    private static final TreeMap<Long,List<Consumer<ServerLevel>>> script=new TreeMap<>();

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
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            var rules=new GameRules();
            mc.createWorldOpenFlows().createFreshLevel("Navios-"+System.currentTimeMillis(),
                    new LevelSettings("Navios",GameType.CREATIVE,false,Difficulty.NORMAL,true,rules,WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if(mc.player==null) return;
        mc.options.hideGui=!SCENE.equals("caca");
        var name=wanted;
        if(name!=null) {
            wanted=null;
            Screenshot.grab(mc.gameDirectory,SCENE+"-"+name+".png",mc.getMainRenderTarget(),c->say("foto "+name+" fps "+mc.getFps()));
        }
        if(done==0) mc.stop();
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
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level,sea.getX(),84,sea.getZ(),0,20);
            begun=level.getGameTime();
            scene();
            return;
        }
        long t=level.getGameTime()-begun;
        while(!script.isEmpty() && script.firstKey()<=t) for(var act:script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch(RuntimeException broken) { say("cena falhou "+broken); broken.printStackTrace(); done=0; }
        }
        if(subject!=null && !subject.ship.isRemoved()) film(level,player);
        if(t%100==0) for(var s:CrewFleet.of(level).ships()) say(t+" "+ShipTrials.state(s)+" alvo "+(s.quarry==null?"-":(int)s.quarry.range()));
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
            case "posse" -> prize();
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
        at(1100,l->{ subject=b; eye=new Vec3(30,16,-10); aim=new Vec3(0,5,0); });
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
