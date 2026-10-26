package com.toin.piratesableseas.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccessor {
    @Accessor("xo")
    void setXo(double xo);

    @Accessor("yo")
    void setYo(double yo);

    @Accessor("zo")
    void setZo(double zo);

    @Accessor("xo")
    double getXo();

    @Accessor("yo")
    double getYo();

    @Accessor("zo")
    double getZo();
}
