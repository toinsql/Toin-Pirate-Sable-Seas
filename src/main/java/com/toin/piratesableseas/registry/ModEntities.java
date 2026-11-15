package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.entity.ThrownWaterEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, SableSeasMod.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWaterEntity>> THROWN_WATER = ENTITIES.register("thrown_water",
            () -> EntityType.Builder.<ThrownWaterEntity>of(ThrownWaterEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10)
                    .build(SableSeasMod.MOD_ID + ":thrown_water"));

    private ModEntities() {}

    public static void register(IEventBus bus) { ENTITIES.register(bus); }
}
