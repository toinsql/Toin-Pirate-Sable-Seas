package com.toin.piratesableseas.registry;

import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, SableSeasMod.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> SEA_WIND = sound("sea_wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_ANCORA = sound("drop_ancora");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANCORA_SUBINDO = sound("ancora_subindo");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANCORA_CONECTANDO = sound("ancora_conectando");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATRACAR = sound("atracar");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_FINAL = sound("drop_final");
    public static final DeferredHolder<SoundEvent, SoundEvent> REAL_DROP_FINAL = sound("real_drop_final");
    public static final DeferredHolder<SoundEvent, SoundEvent> REAL_DROP_FINAL_TERRA = sound("real_drop_final_terra");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_FINAL_AGUA_PESADO = sound("drop_final_agua_pesado");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_FINAL_AGUA_PEQUENO = sound("drop_final_agua_pequeno");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_CHAO_GRANDAO = sound("drop_chao_grandao");
    public static final DeferredHolder<SoundEvent, SoundEvent> DROP_CHAO_PEQUENO = sound("drop_chao_pequeno");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLICK_SUBINDO = sound("click_subindo");
    public static final DeferredHolder<SoundEvent, SoundEvent> FINAL_SUBINDO = sound("final_subindo");
    public static final DeferredHolder<SoundEvent, SoundEvent> NADA = sound("nada");

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, name)));
    }

    public static void register(IEventBus bus) { SOUNDS.register(bus); }
}
