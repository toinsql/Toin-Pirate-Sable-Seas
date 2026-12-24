package com.toin.piratesableseas.giants.event;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import com.toin.piratesableseas.api.giants.GhostCrewEvent;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.*;
import net.minecraft.tags.TagKey;
import net.minecraft.util.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Who sails on the ghost ship. Four doors for other mods and packs, that add up:
 * files in data/&lt;namespace&gt;/sableseas_ghost_crew/*.json, the entity tag sableseas:ghost_ship_crew,
 * {@link #add} from code, and {@link GhostCrewEvent}, which has the last word.
 */
public final class GhostCrew extends SimpleJsonResourceReloadListener {
    public static final TagKey<EntityType<?>> TAG=TagKey.create(Registries.ENTITY_TYPE,ResourceLocation.fromNamespaceAndPath("sableseas","ghost_ship_crew"));
    /** nbt goes over the fresh mob, or null. */
    public record Entry(EntityType<?> type,double weight,CompoundTag nbt) {}
    private record Late(Supplier<? extends EntityType<?>> type,double weight,CompoundTag nbt) {}
    private static final List<Late> CODE=Collections.synchronizedList(new ArrayList<>());
    private static List<Entry> files=List.of();
    public GhostCrew() { super(new GsonBuilder().create(),"sableseas_ghost_crew"); }

    /** From another mod's setup. Stays for the whole session. */
    public static void add(Supplier<? extends EntityType<?>> type,double weight,CompoundTag nbt) { CODE.add(new Late(type,weight,nbt)); }

    @Override protected void apply(Map<ResourceLocation,JsonElement> all,ResourceManager manager,ProfilerFiller profiler) {
        var out=new ArrayList<Entry>();
        boolean replace=false;
        for(var e:all.entrySet()) try {
            var o=GsonHelper.convertToJsonObject(e.getValue(),"crew");
            var some=new ArrayList<Entry>();
            for(var x:GsonHelper.getAsJsonArray(o,"mobs")) {
                var j=x.getAsJsonObject();
                var id=ResourceLocation.parse(GsonHelper.getAsString(j,"entity"));
                // Mobs of a mod that isn't installed are simply skipped.
                if(!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) continue;
                CompoundTag nbt=null;
                if(j.has("nbt")) nbt=j.get("nbt").isJsonPrimitive()?TagParser.parseTag(j.get("nbt").getAsString()):(CompoundTag)JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE,j.get("nbt"));
                some.add(new Entry(BuiltInRegistries.ENTITY_TYPE.get(id),GsonHelper.getAsDouble(j,"weight",10),nbt));
            }
            if(GsonHelper.getAsBoolean(o,"replace",false)) { if(!replace) out.clear(); replace=true; out.addAll(some); }
            else if(!replace) out.addAll(some);
        } catch(Exception broken) { com.mojang.logging.LogUtils.getLogger().error("Ghost crew {}: {}",e.getKey(),broken.toString()); }
        files=List.copyOf(out);
    }
    /** The mobs for one ship, already drawn. */
    public static List<Entry> draw(ServerLevel level,Entity ship,int count) {
        var pool=new ArrayList<>(files);
        for(var t:BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(TAG)) pool.add(new Entry(t.value(),10,null));
        synchronized(CODE) { for(var l:CODE) pool.add(new Entry(l.type.get(),l.weight,l.nbt)); }
        var event=NeoForge.EVENT_BUS.post(new GhostCrewEvent(level,ship,pool,count));
        if(event.isCanceled()) return List.of();
        var out=new ArrayList<Entry>();
        double sum=0;
        for(var e:pool) sum+=Math.max(0,e.weight);
        for(int i=0;i<event.count() && sum>0;i++) {
            double pick=level.random.nextDouble()*sum;
            for(var e:pool) if((pick-=Math.max(0,e.weight))<0) { out.add(e); break; }
        }
        return out;
    }
}
