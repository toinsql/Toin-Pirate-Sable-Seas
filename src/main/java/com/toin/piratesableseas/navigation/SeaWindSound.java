package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** A single mono emitter, upwind of the listener. No entity or packet per gust. */
public final class SeaWindSound extends AbstractTickableSoundInstance {
    private static SeaWindSound current;
    private final net.minecraft.client.multiplayer.ClientLevel level;

    private SeaWindSound(Minecraft mc) {
        super(ModSounds.SEA_WIND.get(),SoundSource.WEATHER,RandomSource.create());
        level=mc.level;
        looping=true;
        volume=.001f;
        tick();
    }
    public static void update(Minecraft mc) {
        if(current!=null && (mc.level!=current.level || mc.player==null)) {
            current.stop();
            current=null;
        }
        if(mc.level==null || mc.player==null || mc.level.dimension()!=net.minecraft.world.level.Level.OVERWORLD) return;
        if(current==null || mc.player.tickCount%40==0 && !mc.getSoundManager().isActive(current)) {
            current=new SeaWindSound(mc);
            mc.getSoundManager().play(current);
        }
    }
    @Override public void tick() {
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.level!=level) {stop();return;}
        var camera=mc.gameRenderer.getMainCamera();
        var eye=camera.getPosition();
        var pos=net.minecraft.core.BlockPos.containing(eye);
        var flow=Navigation.wind(level,pos);
        double vx=flow.x(),vz=flow.z();
        double speed=Math.hypot(vx,vz);
        double range=5/Math.max(.1,speed);
        x=eye.x-vx*range;
        y=eye.y+.6;
        z=eye.z-vz*range;
        double shelter=mc.player.isUnderWater()?0:level.canSeeSky(pos)?.95:.12;
        float gain=(float)(shelter*Math.min(.82,.012*speed+.00042*speed*speed));
        volume+=(gain-volume)*.09f;
        pitch+=((float)Math.clamp(.64+speed*.032,.6,1.65)-pitch)*.06f;
    }
}
