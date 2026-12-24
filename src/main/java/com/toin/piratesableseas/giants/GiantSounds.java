package com.toin.piratesableseas.giants;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.*;

/** Every voice in here is synthesised by tools/giants/sounds.py. */
public final class GiantSounds {
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,"sableseas_giants");
    public static final Supplier<SoundEvent>
            CLANG=of("giant_clang"),CHIP=of("giant_chip"),SQUISH=of("giant_squish"),TEAR=of("giant_tear"),
            SPLASH=of("giant_splash"),CRASH=of("giant_crash"),ROAR=of("giant_roar"),GROWL=of("giant_growl"),SCREECH=of("giant_screech"),
            HISS=of("giant_hiss"),SONG=of("giant_song"),SNEEZE=of("giant_sneeze"),GULP=of("giant_gulp"),
            CRACK=of("giant_crack"),BOOM=of("giant_boom"),CHARGE=of("giant_charge"),ZAP=of("giant_zap"),HUM=of("giant_hum"),
            WHISPER=of("giant_whisper"),BELL=of("giant_bell"),BREATH=of("giant_breath"),STEP=of("giant_step"),HEART=of("giant_heart"),
            HAIL=of("giant_hail"),WIND=of("giant_wind"),DRONE=of("giant_drone"),CHIME=of("giant_chime"),SIREN=of("giant_siren");
    private GiantSounds() {}
    private static Supplier<SoundEvent> of(String name) {
        return SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("sableseas_giants",name)));
    }
    /** volume 1 carries 16 blocks, 6 about a hundred. */
    public static void play(ServerLevel level,Vec3 at,Supplier<SoundEvent> sound,float volume,float pitch) {
        level.playSound(null,at.x,at.y,at.z,sound.get(),SoundSource.HOSTILE,volume,pitch);
    }
}
