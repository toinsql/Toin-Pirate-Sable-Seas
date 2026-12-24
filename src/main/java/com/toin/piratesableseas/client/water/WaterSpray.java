package com.toin.piratesableseas.client.water;

import com.toin.piratesableseas.client.giants.SeaFx;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.water.LiveWater;
import com.toin.piratesableseas.water.WaterConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Drops and mist off the fronts that tumble. The water itself says where. */
public final class WaterSpray {
    private static final RandomSource R=RandomSource.create();
    private static final int MOST=46;
    private static int left;
    private WaterSpray() {}

    public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.isPaused() || !WaterConfig.spray()) return;
        var cam=mc.gameRenderer.getMainCamera().getPosition();
        left=MOST;
        LiveWater.crests(mc.level,cam.x,cam.z,72,R::nextInt,(x,z,h,sx,sz,u,v,steep)->{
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
    }
}
