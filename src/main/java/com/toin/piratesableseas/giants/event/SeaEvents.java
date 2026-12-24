package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.api.giants.SeaEventStart;
import com.toin.piratesableseas.giants.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/** The twelve things that can happen out there, and when. */
public final class SeaEvents {
    public static final ResourceKey<DamageType> HARM=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("sableseas","sea_event"));
    public interface Maker { SeaEvent make(ServerLevel level,ServerPlayer p); }
    public interface Mood { double of(ServerLevel level); }
    /** weight before the config, depth of water it needs, and how the hour and the weather change its chance. */
    public record Type(String name,double weight,int depth,Mood mood,Maker maker) {}
    private static final Map<String,Type> TYPES=new LinkedHashMap<>();
    private static final Map<Level,List<SeaEvent>> LIVE=new WeakHashMap<>();
    private SeaEvents() {}

    static {
        add("navio_fantasma",10,14,l->l.isNight()?1.6:0,GhostShip::new);
        add("granizo",10,10,l->l.isRaining()?1.8:.6,Hail::new);
        add("onda_gigante",7,16,l->l.isThundering()?2:.7,RogueWave::new);
        add("tromba_dagua",8,12,l->l.isRaining()?1.6:.7,Spout::new);
        add("fogo_de_santelmo",8,10,l->l.isThundering()?3:l.isRaining()?1:.2,Elmo::new);
        add("mar_de_leite",8,12,l->l.isNight()?1.5:0,MilkySea::new);
        add("sereias",9,14,l->l.isNight()?1.3:.7,Sirens::new);
        add("sombra",7,22,l->1,Shadow::new);
        add("naufrago",10,10,l->l.isDay()?1.3:.7,Castaway::new);
        add("cardume_dourado",10,10,l->l.isDay()?1.4:.4,Shoal::new);
        add("erupcao",6,14,l->1,Eruption::new);
        add("lanternas",9,12,l->l.isNight()?1.6:0,Lanterns::new);
    }
    /** Things the world tells through NeoForge. */
    public static void listen(net.neoforged.bus.api.IEventBus bus) {
        bus.addListener(Castaway::feed);
        bus.addListener(Shoal::fished);
        bus.addListener((net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event)->{ if(event.getLevel() instanceof ServerLevel level) blast(level,event.getExplosion().center(),event.getExplosion().radius()); });
        // Whoever joins in the middle of a wave gets the wave.
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event)->swells(event.getEntity()));
        bus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event)->swells(event.getEntity()));
    }
    private static void swells(net.minecraft.world.entity.player.Player p) {
        if(p instanceof ServerPlayer s) for(var w:com.toin.piratesableseas.ocean.SeaSwell.in(s.level())) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(s,new SwellCue(w));
    }
    /** Another mod's own event. Shows up in the command, in the draw and in the weights of the config. */
    public static void add(String name,double weight,int depth,Mood mood,Maker maker) { TYPES.put(name,new Type(name,weight,depth,mood,maker)); }
    public static Collection<Type> types() { return TYPES.values(); }
    public static List<SeaEvent> in(Level level) { return LIVE.getOrDefault(level,List.of()); }
    public static void forget() { LIVE.clear(); }

    /** Starts one around a player. Null when the place doesn't suit it. */
    public static SeaEvent start(ServerLevel level,String name,ServerPlayer p,boolean natural) {
        var type=TYPES.get(name);
        if(type==null || NeoForge.EVENT_BUS.post(new SeaEventStart(level,p,name,natural)).isCanceled()) return null;
        var e=type.maker.make(level,p);
        e.name=name;
        if(!e.begin()) return null;
        LIVE.computeIfAbsent(level,l->new ArrayList<>()).add(e);
        return e;
    }
    public static int stop(ServerLevel level) {
        var all=in(level);
        for(var e:all) e.finish();
        int n=all.size();
        LIVE.remove(level);
        return n;
    }
    public static void tick(ServerLevel level) {
        var all=LIVE.get(level);
        if(all!=null && !all.isEmpty()) {
            long start=System.nanoTime();
            for(int i=all.size()-1;i>=0;i--) if(!all.get(i).step()) all.remove(i);
            cost+=((System.nanoTime()-start)/1000.-cost)*.02;
        }
        if(level.dimension()==Level.OVERWORLD && level.getGameTime()%100==61 && GiantsConfig.get(GiantsConfig.events)) turnUp(level);
    }
    /** Microseconds per tick, smoothed. */
    public static double cost;

    private static void turnUp(ServerLevel level) {
        for(var p:level.players()) {
            if(p.isSpectator() || Math.abs(p.getY()-level.getSeaLevel())>40 || Waters.depth(level,p.getX(),p.getZ())<10) continue;
            if(level.random.nextDouble()>100./(GiantsConfig.get(GiantsConfig.eventMinutes)*1200.)) continue;
            if(in(level).stream().anyMatch(e->e.centre().distanceToSqr(p.position())<450*450)) continue;
            // Nobody wants a hailstorm in the middle of a boss.
            if(Giants.in(level).stream().anyMatch(g->g.kind.monster() && !g.carcass() && g.distanceToSqr(p)<200*200)) continue;
            int depth=Waters.depth(level,p.getX(),p.getZ());
            double sum=0;
            for(var t:TYPES.values()) if(t.depth<=depth && !twice(level,p,t)) sum+=chance(level,t);
            for(int tries=0;tries<4;tries++) {
                double pick=level.random.nextDouble()*sum;
                for(var t:TYPES.values()) if(t.depth<=depth && !twice(level,p,t) && (pick-=chance(level,t))<0) { if(start(level,t.name,p,true)!=null) return; break; }
            }
        }
    }
    /** The ghost ship doesn't come where the cursed one with a crew of its own already sails. */
    private static boolean twice(ServerLevel level,ServerPlayer p,Type t) {
        return t.name.equals("navio_fantasma") && com.toin.piratesableseas.api.crew.SeaCrewApi.active(level).stream()
                .anyMatch(s->"ghosts".equals(s.faction()) && s.position().distanceToSqr(p.position())<400*400);
    }
    private static double chance(ServerLevel level,Type t) { return GiantsConfig.weight(t.name,t.weight)*t.mood.of(level); }

    // ------------------------------------------------------------ what the world tells them
    /** Noise, music, blasts: some of them can be scared off. */
    public static void heard(ServerLevel level,net.minecraft.sounds.SoundEvent sound,Vec3 at,float volume) { for(var e:in(level)) if(e instanceof Ears x) x.heard(sound,at,volume); }
    public static void sensed(ServerLevel level,net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> what,Vec3 at) { for(var e:in(level)) if(e instanceof Ears x) x.sensed(what,at); }
    public static void blast(ServerLevel level,Vec3 at,double power) { for(var e:in(level)) if(e instanceof Ears x) x.blast(at,power); }
    interface Ears {
        default void heard(net.minecraft.sounds.SoundEvent sound,Vec3 at,float volume) {}
        default void sensed(net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> what,Vec3 at) {}
        default void blast(Vec3 at,double power) {}
    }
}
