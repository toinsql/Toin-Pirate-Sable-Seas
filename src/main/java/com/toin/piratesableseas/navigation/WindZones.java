package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.SableSeasConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Query in world coordinates. Providers must be side-safe and must not request chunks. */
public final class WindZones {
    @FunctionalInterface public interface Provider {
        double factor(Level level,BlockPos world,long tick);
    }
    private static final Map<ResourceLocation,Provider> providers=new ConcurrentHashMap<>();
    public static void register(ResourceLocation id,Provider provider){providers.put(id,provider);}
    public static void remove(ResourceLocation id){providers.remove(id);}
    private static volatile Rules current=new Rules("",List.of());
    record Rules(String source,List<Provider> rules){}
    static Rules parse(String source) {
        List<Provider> result=new ArrayList<>();
        for(String row:source.split(";")) {
            if(row.isBlank())continue;
            String[] t=row.trim().split("\\s+");
            if(result.size()>=512) throw new IllegalArgumentException(row);
            if(t[0].equals("dimension") && t.length==2) {
                var id=ResourceLocation.parse(t[1]);
                result.add((l,p,n)->l.dimension().location().equals(id)?0:1);
            } else if(t[0].equals("biome") && (t.length==2 || t.length==3)) {
                boolean tagged=t[1].startsWith("#");
                var id=ResourceLocation.parse(tagged?t[1].substring(1):t[1]);
                var dim=t.length==3?ResourceLocation.parse(t[2]):null;
                TagKey<Biome> tag=TagKey.create(Registries.BIOME,id);
                result.add((l,p,n)->{
                    if(dim!=null && !dim.equals(l.dimension().location()) || !l.hasChunkAt(p))return 1;
                    var b=l.getBiome(p);
                    return (tagged?b.is(tag):b.is(id))?0:1;
                });
            } else if(t[0].equals("box") && t.length==8) {
                var id=ResourceLocation.parse(t[1]);
                int[] a=Arrays.stream(t,2,8).mapToInt(Integer::parseInt).toArray();
                for(int i=0;i<3;i++) if(a[i]>a[i+3])throw new IllegalArgumentException(row);
                result.add((l,p,n)->id.equals(l.dimension().location()) && p.getX()>=a[0] && p.getY()>=a[1]
                        && p.getZ()>=a[2] && p.getX()<=a[3] && p.getY()<=a[4] && p.getZ()<=a[5]?0:1);
            } else throw new IllegalArgumentException(row);
        }
        return new Rules(source,List.copyOf(result));
    }
    public static double factor(Level level,BlockPos pos,BlockPos key) {
        String source=SableSeasConfig.calmZones.get();
        var active=current;
        if(!active.source.equals(source)) {
            try{active=parse(source);}
            catch(IllegalArgumentException | net.minecraft.ResourceLocationException bad){
                com.mojang.logging.LogUtils.getLogger().warn("Invalid calmZones, retaining previous rules",bad);
                active=new Rules(source,active.rules);
            }
            current=active;
        }
        long tick=level.getGameTime();
        for(var rule:active.rules) if(rule.factor(level,pos,tick)==0)return 0;
        return level.isClientSide?WindSample.lookup(level,key):external(level,pos);
    }
    static boolean dynamic(){return !providers.isEmpty();}
    static double external(Level level,BlockPos pos){
        long tick=level.getGameTime();
        double scale=1;
        for(var provider:providers.values()) {
            double f;
            try{f=provider.factor(level,pos,tick);}
            catch(RuntimeException failure){
                if(providers.values().remove(provider))com.mojang.logging.LogUtils.getLogger().warn("Disabled faulty wind provider",failure);
                continue;
            }
            if(Double.isFinite(f))scale=Math.min(scale,Math.max(0,f));
        }
        return scale;
    }
}
