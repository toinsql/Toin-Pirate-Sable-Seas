package com.toin.piratesableseas.crew;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/** Reads data/&lt;mod&gt;/sableseas_ships/*.json on every reload. */
public final class ShipDefinitions extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static Map<ResourceLocation,ShipDefinition> loaded=Map.of();
    private static final Map<ResourceLocation,ShipDefinition> built=new LinkedHashMap<>();

    ShipDefinitions() { super(new GsonBuilder().create(),"sableseas_ships"); }

    @Override protected void apply(Map<ResourceLocation,JsonElement> files,ResourceManager manager,ProfilerFiller profiler) {
        var next=new LinkedHashMap<ResourceLocation,ShipDefinition>();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(file->
                ShipDefinition.CODEC.parse(JsonOps.INSTANCE,file.getValue())
                        .ifError(error->LOGGER.error("Ship {} ignored: {}",file.getKey(),error.message()))
                        .ifSuccess(ship->{
                            var missing=ship.requiredMods().stream().filter(id->!ModList.get().isLoaded(id)).toList();
                            if(missing.isEmpty()) next.put(file.getKey(),ship);
                            else LOGGER.info("Ship {} waits for {}",file.getKey(),missing);
                        }));
        loaded=next;
        Blueprint.forget();
        LOGGER.info("Loaded {} crewed ships",next.size());
    }

    /** Ships described in code by another mod. A file with the same id wins. */
    public static synchronized void register(ResourceLocation id,ShipDefinition ship) { built.put(id,ship); }
    public static Optional<ShipDefinition> get(ResourceLocation id) {
        var file=loaded.get(id);
        return Optional.ofNullable(file!=null?file:built.get(id));
    }
    public static synchronized Map<ResourceLocation,ShipDefinition> all() {
        var every=new LinkedHashMap<>(built);
        every.putAll(loaded);
        return every;
    }
}
