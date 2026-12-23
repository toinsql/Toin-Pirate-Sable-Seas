package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.network.OceanConfigSyncPayload;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.PacketDistributor;

/** Biome overrides at the waterline. Worker threads only read published tables. */
public final class RegionalSea {
    private RegionalSea() {}
    private static final State SERVER=new State(),CLIENT=new State();
    private static volatile Thread serverThread;
    private static volatile boolean dedicated;
    private static State side(Level level) { return level.isClientSide?CLIENT:SERVER; }
    public static void loadProfiles(String entries) {
        for(String entry:entries.split(";")) {
            if(entry.isBlank()) continue;
            try {
                String[] rule=entry.strip().split("=",2);
                if(rule.length!=2 || !rule[0].matches("[a-z0-9_.-]+:[a-z0-9_./-]+(@(clear|rain|thunder))?"))
                    throw new IllegalArgumentException();
                SERVER.update(rule[0],parseProfile(rule[1]));
            } catch(IllegalArgumentException ex) {
                com.mojang.logging.LogUtils.getLogger().warn("Invalid marine profile {}",entry);
            }
        }
    }
    static OceanConfig parseProfile(String spec) {
        String[] parts=spec.split("[|]",-1);
        OceanConfig cfg=OceanConfig.SAILING;
        if(!parts[0].equalsIgnoreCase("sailing"))
            cfg=OceanConfig.Preset.valueOf(parts[0].toUpperCase(Locale.ROOT)).applyTo(cfg);
        if(parts.length>1) {
            double speed=Double.parseDouble(parts[1]);
            if(!(speed>=1 && speed<=50)) throw new IllegalArgumentException();
            cfg=cfg.withWindSpeed(speed);
        }
        if(parts.length>2) cfg=cfg.withWindAngle(Double.parseDouble(parts[2])%360);
        if(parts.length>3 || !Double.isFinite(cfg.windAngle()))
            throw new IllegalArgumentException();
        return cfg;
    }
    static final class State {
        final Map<String,Band> bands=new HashMap<>();
        final Map<String,OceanConfig> profiles=new HashMap<>();
        final Long2ObjectOpenHashMap<String[]> biomes=new Long2ObjectOpenHashMap<>();
        volatile Long2ObjectOpenHashMap<Band[]> published;
        String weather="clear";
        boolean dirty;
        synchronized void update(String key,OceanConfig config) {
            if(key.isEmpty()) {profiles.clear();bands.clear();}
            else if(config==null) {profiles.remove(key);bands.remove(key);}
            else {profiles.put(key,config);bands.put(key,new Band(config));}
            dirty=true;
        }
        synchronized void refresh(String next) {
            if(!dirty && weather.equals(next)) return;
            dirty=false;
            weather=next;
            if(profiles.isEmpty()) { published=null;return; }
            var result=new Long2ObjectOpenHashMap<Band[]>();
            var selected=new HashMap<String,Band>();
            for(var key:profiles.keySet()) {
                String biome=key.split("@")[0];
                selected.put(biome,bands.getOrDefault(biome+"@"+weather,bands.get(biome)));
            }
            for(var e:biomes.long2ObjectEntrySet()) {
                Band[] row=null;
                for(int i=0;i<16;i++) {
                    Band b=selected.get(e.getValue()[i]);
                    if(b==null) continue;
                    if(row==null) row=new Band[16];
                    row[i]=b;
                }
                if(row!=null) result.put(e.getLongKey(),row);
            }
            published=result.isEmpty()?null:result;
        }
    }
    static final class Band {
        final OceanConfig config;
        final WaveOctave[] waves;
        Band(OceanConfig config) {
            this.config=config;
            waves=GerstnerOcean.generateOctavesFromConfig(config,1);
        }
    }
    public static void chunk(Level level,LevelChunk chunk,boolean load) {
        if(level.dimension()!=Level.OVERWORLD) return;
        var state=side(level);
        long key=chunk.getPos().toLong();
        String[] ids=null;
        if(load) {
            ids=new String[16];
            for(int i=0;i<16;i++) {
                var biome=chunk.getNoiseBiome((chunk.getPos().x<<2)+(i&3),level.getSeaLevel()>>2,(chunk.getPos().z<<2)+(i>>2));
                ids[i]=biome.unwrapKey().map(k->k.location().toString()).orElse("");
            }
        }
        synchronized(state) {
            if(load) state.biomes.put(key,ids); else state.biomes.remove(key);
            state.dirty=true;
        }
    }
    public static void tick(Level level) {
        if(!level.isClientSide) {
            serverThread=Thread.currentThread();
            dedicated=level.getServer().isDedicatedServer();
        }
        side(level).refresh(level.isThundering()?"thunder":level.isRaining()?"rain":"clear");
    }
    public static void unload(Level level) {
        if(level.dimension()!=Level.OVERWORLD) return;
        var s=side(level);
        synchronized(s) {s.biomes.clear();
            if(!level.isClientSide) s.update("",null);
            s.published=null;s.dirty=true;}
        if(!level.isClientSide) {serverThread=null;dedicated=false;}
    }
    static Long2ObjectOpenHashMap<Band[]> snapshot() {
        return (dedicated || Thread.currentThread()==serverThread?SERVER:CLIENT).published;
    }
    static Band at(double x,double z) {
        return lookup(snapshot(),x,z);
    }
    static Band lookup(Long2ObjectOpenHashMap<Band[]> map,double x,double z) {
        if(map==null) return null;
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
        var row=map.get(ChunkPos.asLong(ix>>4,iz>>4));
        return row==null?null:row[((iz&15)>>2)*4+((ix&15)>>2)];
    }
    public static OceanConfig config(double x,double z) {
        var band=at(x,z);
        return band==null?GerstnerOcean.getConfig():band.config;
    }
    public static String key(Level level,BlockPos pos) {
        return level.getBiome(pos).unwrapKey().orElseThrow().location().toString();
    }
    public static OceanConfig effective(String key) {
        return SERVER.profiles.getOrDefault(key+"@"+SERVER.weather,base(key));
    }
    public static OceanConfig base(String key) {return SERVER.profiles.getOrDefault(key,GerstnerOcean.getConfig());}
    public static void change(String key,OceanConfig config) {
        SERVER.update(key,config);
        SERVER.refresh(SERVER.weather);
        PacketDistributor.sendToAllPlayers(new OceanConfigSyncPayload(config,key));
    }
    public static void sync(ServerPlayer player) {
        SERVER.profiles.forEach((key,value)->PacketDistributor.sendToPlayer(player,new OceanConfigSyncPayload(value,key)));
    }
    public static void receive(String key,OceanConfig value) {
        if(key.isEmpty()) GerstnerOcean.setConfig(value);
        CLIENT.update(key,value);
    }
}
