package com.toin.piratesableseas.crew;

import com.google.gson.JsonObject;
import com.mojang.serialization.*;
import com.toin.piratesableseas.api.crew.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/** What ship files can put under "habits": an object with "type" and its settings, or just the name. */
public final class Habits {
    public record Kind<T>(ResourceLocation id,MapCodec<T> settings,ShipHabit.Factory<T> factory) {}
    public record Entry<T>(Kind<T> kind,T settings) {
        ShipHabit start(CrewedShip ship) { return kind.factory().create(ship,settings); }
    }
    private static final Map<ResourceLocation,Kind<?>> KINDS=new ConcurrentHashMap<>();
    private static final Codec<Kind<?>> KIND=ResourceLocation.CODEC.comapFlatMap(id->{
        Kind<?> kind=KINDS.get(id);
        return kind==null?DataResult.<Kind<?>>error(()->"Unknown habit "+id):DataResult.<Kind<?>>success(kind);
    },kind->kind.id());
    static final Codec<Entry<?>> CODEC=Codec.<Entry<?>>withAlternative(KIND.<Entry<?>>dispatch("type",e->e.kind(),k->full(k)),
            KIND.<Entry<?>>comapFlatMap(k->plain(k),e->e.kind()));
    static {
        add("rob",Thieves.Settings.CODEC,Thieves::new);
        add("fish",Fishery.Settings.CODEC,Fishery::new);
        add("deliver",Carrier.Settings.CODEC,Carrier::new);
        add("trade",Stall.Settings.CODEC,Stall::new);
        add("heal",Medics.Settings.CODEC,Medics::new);
        add("perform",Minstrels.Settings.CODEC,Minstrels::new);
        add("guide",Guide.Settings.CODEC,Guide::new);
        add("ram",FireShip.Settings.CODEC,FireShip::new);
        add("hunt",MonsterHunt.Settings.CODEC,MonsterHunt::new);
        add("guard",Patrol.Settings.CODEC,Patrol::new);
        add("spur",Spur.Settings.CODEC,Spur::new);
        add("board",Boarders.Settings.CODEC,Boarders::new);
        add("dive",Divers.Settings.CODEC,Divers::new);
        add("salvage",Salvage.Settings.CODEC,Salvage::new);
        add("race",Regatta.Settings.CODEC,Regatta::new);
        add("beacon",Beacon.Settings.CODEC,Beacon::new);
    }
    private Habits() {}
    private static <T> void add(String name,MapCodec<T> settings,ShipHabit.Factory<T> factory) {
        register(ResourceLocation.fromNamespaceAndPath("sableseas",name),settings,factory);
    }
    public static <T> void register(ResourceLocation id,MapCodec<T> settings,ShipHabit.Factory<T> factory) { KINDS.put(id,new Kind<>(id,settings,factory)); }
    private static <T> MapCodec<Entry<T>> full(Kind<T> kind) { return kind.settings().xmap(s->new Entry<>(kind,s),Entry::settings); }
    private static <T> DataResult<Entry<?>> plain(Kind<T> kind) {
        return kind.settings().codec().parse(JsonOps.INSTANCE,new JsonObject()).<Entry<?>>map(s->new Entry<>(kind,s));
    }
}
