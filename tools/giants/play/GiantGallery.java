package com.toin.piratesableseas.giants;

import com.mojang.blaze3d.platform.InputConstants;
import com.toin.piratesableseas.client.giants.*;
import com.toin.piratesableseas.crew.CrewFleet;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Cenas num oceano de verdade: fotografa, anda em cima, luta e mede. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class GiantGallery {
    static final String SCENE=System.getProperty("sableseas.giantGallery","");
    private static final long BORN=System.nanoTime();
    private static boolean entered,built,awake;
    private static volatile String wanted;
    private static volatile boolean over;
    static long begun=-1;
    static BlockPos sea;
    static Giant g;
    /** Spectator camera, or null when the player has the body. */
    private static Supplier<Vec3> eye,aim;
    private static final TreeMap<Long,List<Consumer<ServerLevel>>> script=new TreeMap<>();
    /** Client side bot: runs every client tick on the client thread. */
    static volatile Consumer<Minecraft> bot;
    static final Map<String,Object> notes=new java.util.concurrent.ConcurrentHashMap<>();

    static void say(String text) { System.out.println("MONSTROS "+SCENE+" "+text); }
    static void check(String what,boolean good,Object seen) { say((good?"PASS ":"FAIL ")+what+" ("+seen+")"); }
    static void at(long tick,Consumer<ServerLevel> act) { script.computeIfAbsent(tick,k->new ArrayList<>()).add(act); }
    static void every(long from,long to,long step,Consumer<ServerLevel> act) { for(long t=from;t<=to;t+=step) at(t,act); }
    static void wantedNow(String name) { wanted=name; }
    static void cut(long from) { script.tailMap(from).clear(); }
    static void done() { script.clear(); }
    static void shot(long tick,String name) { at(tick,l->wanted=name); }
    static void look(long tick,Supplier<Vec3> from,Supplier<Vec3> to) { at(tick,l->{ eye=from; aim=to; }); }
    /** Around the giant, in its own directions: right, up from the sea, ahead. */
    static Supplier<Vec3> by(double right,double up,double front) {
        return ()->{
            double a=Math.toRadians(g.m.yaw),fx=-Math.sin(a),fz=Math.cos(a);
            return new Vec3(g.getX()+fx*front-fz*right,62.9+up,g.getZ()+fz*front+fx*right);
        };
    }
    static Supplier<Vec3> fixed(double x,double y,double z) { return ()->new Vec3(sea.getX()+x,62.9+y,sea.getZ()+z); }
    static ServerPlayer hero(ServerLevel l) { return l.getServer().getPlayerList().getPlayers().getFirst(); }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(System.nanoTime()-BORN>2_200_000_000_000L) { say("FAIL tempo esgotado"); mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        // Pictures from outside are of the sea, not of the inventory.
        mc.options.hideGui=eye!=null;
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            mc.createWorldOpenFlows().createFreshLevel("Monstros-"+System.currentTimeMillis(),
                    new LevelSettings("Monstros",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,SCENE.equals("estrelas"),false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if(mc.player==null) return;
        var name=wanted;
        if(name!=null) {
            wanted=null;
            Screenshot.grab(mc.gameDirectory,SCENE+"-"+name+".png",mc.getMainRenderTarget(),c->say("foto "+name+" fps "+mc.getFps()+" vertices "+GiantRenderer.drawn+" desenho "+GiantRenderer.spent/1000+"us, "+SeaFx.count()));
        }
        var b=bot;
        if(b!=null) try { b.accept(mc); } catch(RuntimeException broken) { say("FAIL robô "+broken); broken.printStackTrace(); bot=null; }
        if(over) mc.stop();
    }
    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var level=event.getServer().overworld();
        var players=event.getServer().getPlayerList().getPlayers();
        if(players.isEmpty()) return;
        var player=players.getFirst();
        if(!built) {
            built=true;
            var server=event.getServer();
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,server);
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
            level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(true,server);
            // Shader packs on a machine without a graphics card draw a frame every few seconds.
            if(Integer.getInteger("sableseas.rate")!=null) server.tickRateManager().setTickRate(Integer.getInteger("sableseas.rate"));
            GiantsConfig.natural.set(false);
            GiantsConfig.events.set(false);
            level.setDayTime(3500);
            var found=level.findClosestBiome3d(x->x.is(BiomeTags.IS_DEEP_OCEAN),new BlockPos(1866,60,3),6000,64,64);
            sea=found==null?new BlockPos(1866,63,3):found.getFirst().atY(63);
            say("mar em "+sea);
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level,sea.getX(),84,sea.getZ(),0,20);
            begun=level.getGameTime();
            GiantScenes.write(SCENE);
            return;
        }
        // Nothing lives on water that the machine is still making. The clock of the scene starts when the sea around is awake.
        if(!awake) {
            awake=level.getGameTime()-begun>2400;
            if(!awake) { awake=true; for(int x=-4;x<=4 && awake;x++) for(int z=-4;z<=4 && awake;z++) awake=level.isPositionEntityTicking(sea.offset(x*16,0,z*16)); }
            if(!awake) return;
            say("mar acordado em "+(level.getGameTime()-begun)+" tiques");
            begun=level.getGameTime();
        }
        long t=level.getGameTime()-begun;
        // Its patch of sea may go to sleep and wake up while the player is still on the way: the same animal comes back in a new body.
        if(g!=null && g.isRemoved() && level.getEntity(g.getUUID()) instanceof Giant again && again.solid!=null) g=again;
        while(!script.isEmpty() && script.firstKey()<=t) for(var act:script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch(RuntimeException broken) { say("FAIL cena "+broken); broken.printStackTrace(); }
        }
        if(eye!=null && player.level()==level && (g==null || g.solid!=null)) try {
            var from=eye.get();
            var d=aim.get().subtract(from);
            player.teleportTo(level,from.x,from.y-player.getEyeHeight(),from.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        } catch(RuntimeException broken) { eye=null; say("FAIL olhar "+broken); broken.printStackTrace(); }
        if(t%100==0 && g!=null) say(t+" "+g.kind.name()+" ato "+g.act()+" vida "+Math.round(g.getHealth())+"/"+Math.round(g.getMaxHealth())+" y "+Math.round(g.getY())+" mar "+Math.round(Waters.surface(level,g.getX(),g.getZ()))
                +" custo "+Math.round(Giants.cost)+"us tick "+String.format(Locale.ROOT,"%.1f",event.getServer().getAverageTickTimeNanos()/1e6)+"ms jogador "+player.blockPosition().toShortString()+" vida "+Math.round(player.getHealth()));
        if(script.isEmpty()) over=true;
    }
    static Giant launch(ServerLevel l,String name,double dx,double dz,float yaw) {
        // Whoever was just brought back from far away still has no sea under them.
        l.getChunk((int)Math.floor(sea.getX()+dx)>>4,(int)Math.floor(sea.getZ()+dz)>>4);
        g=Giants.spawn(l,Kind.get(name),new Vec3(sea.getX()+dx,63,sea.getZ()+dz),yaw,true);
        if(g==null) throw new IllegalStateException("não nasceu "+name);
        return g;
    }
    static ServerSubLevel ship(ServerLevel l,String id,double dx,double dz,float heading) {
        var s=com.toin.piratesableseas.api.crew.SeaCrewApi.spawn(l,net.minecraft.resources.ResourceLocation.parse("sableseas:"+id),new Vec3(sea.getX()+dx,63,sea.getZ()+dz),heading);
        return s.map(x->x.ship()).orElseThrow(()->new IllegalStateException("sem navio "+id));
    }
    /** Gives the body back to the player, in survival. */
    static void play(ServerLevel l,Vec3 at,GameType mode) {
        eye=aim=null;
        var p=hero(l);
        p.setGameMode(mode);
        p.teleportTo(l,at.x,at.y,at.z,0,20);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
    }
    /** Turns the player's head to a point; client side. */
    static void face(Minecraft mc,Vec3 to) {
        var d=to.subtract(mc.player.getEyePosition());
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        mc.player.setXRot((float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    static void click(Minecraft mc) { KeyMapping.click(InputConstants.getKey(mc.options.keyAttack.saveString())); }
}
