package com.toin.piratesableseas.client.water;

import com.toin.piratesableseas.client.giants.SeaFx;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.water.LiveWater;
import com.toin.piratesableseas.water.WaterConfig;
import com.toin.piratesableseas.surf.SurfModule;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Drops, mist and the roar off the fronts that tumble. The water itself says where. */
public final class WaterSpray {
    private static final RandomSource R=RandomSource.create();
    private static final int MOST=46;
    private static int left;
    /** The loudest crest in earshot this tick, and how long the last one still rings. */
    private static double loud,loudX,loudZ;
    private static int rings;
    private WaterSpray() {}

    /** The sea of this side moves on when everything else is done with it. */
    public static void next(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level!=null && !mc.isPaused()) LiveWater.next(mc.level);
    }
    public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.isPaused() || !WaterConfig.spray()) return;
        var cam=mc.gameRenderer.getMainCamera().getPosition();
        left=(int)(MOST*com.toin.piratesableseas.client.Quality.now().drops());
        loud=0;
        LiveWater.crests(mc.level,cam.x,cam.z,72,R::nextInt,(x,z,h,sx,sz,u,v,steep)->{
            double near=h*(1-Math.min(.9,Math.hypot(x-cam.x,z-cam.z)/80));
            if(near>loud) { loud=near; loudX=x; loudZ=z; }
            if(left<=0) return;
            double y=GerstnerOcean.getVisualSurfaceHeight(mc.level,x,z,mc.level.getGameTime(),1)+.1;
            // Thrown forward, off the top of the front, against its slope.
            double l=Math.hypot(sx,sz)+1e-6,kick=Math.min(.42,.12+steep*.2);
            var way=new Vec3(u*1.4-sx/l*kick*.5+R.nextGaussian()*.035,kick*(.5+R.nextDouble()*.7),v*1.4-sz/l*kick*.5+R.nextGaussian()*.035);
            var at=new Vec3(x+R.nextGaussian()*.3,y,z+R.nextGaussian()*.3);
            SeaFx.drop(at,way,.05+R.nextDouble()*.07*Math.min(1.6,1+steep),26+R.nextInt(18),0xf2fbff);
            left--;
            if(R.nextInt(5)==0) { SeaFx.mist(at.add(0,.25,0),way.scale(.35),.5+R.nextDouble()*.9*Math.min(1.5,steep+.6),24+R.nextInt(16),0xeef8fc,.26f); left--; }
        });
        if(--rings>0 || loud<.55) return;
        rings=26+R.nextInt(22);
        mc.level.playLocalSound(loudX,mc.level.getSeaLevel(),loudZ,(loud>1.9?SurfModule.BREAK:SurfModule.WASH).get(),SoundSource.AMBIENT,(float)Math.min(3.2,.5+loud*.7),(float)Math.clamp(1.12-loud*.1,.72,1.1)+R.nextFloat()*.08f,true);
    }
}
