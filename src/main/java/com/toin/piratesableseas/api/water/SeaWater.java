package com.toin.piratesableseas.api.water;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.water.LiveWater;
import com.toin.piratesableseas.water.WaterCue;
import com.toin.piratesableseas.water.WaterGrid;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The sea as something to push. Whatever is moved here spreads by itself, bounces off cliffs and hulls, and carries ships,
 * boats, swimmers and items. Which creatures and projectiles make waves on their own is up to the data map
 * {@code data/<your mod>/data_maps/entity_type/sableseas/water_touch.json} hosted under the {@code sableseas} name.
 */
public final class SeaWater {
    private SeaWater() {}
    /**
     * Something hits the water: a crater, a crown and rings all around. Everyone near sees it.
     * @param radius in blocks: 1 is a person, 4 is a rowing boat dropped from a cliff, 12 is the tail of a whale
     * @param depth  of the crater, in blocks, up to 7
     */
    public static void splash(ServerLevel level,Vec3 at,double radius,double depth) {
        WaterCue.send(level,new WaterCue(at.x,at.z,0,0,(float)radius,(float)depth));
    }
    /** A wave that sets off one way. A radius of 10 and a height of 3 throw a ship off her course. */
    public static void wave(ServerLevel level,Vec3 from,Vec3 towards,double radius,double height) {
        double l=Math.hypot(towards.x,towards.z);
        if(l<1e-6) return;
        WaterCue.send(level,new WaterCue(from.x,from.z,(float)(towards.x/l),(float)(towards.z/l),(float)radius,(float)height));
    }
    /** Height of the sea there with every wave in it. */
    public static double surface(Level level,double x,double z) { return GerstnerOcean.getVisualSurfaceHeight(level,x,z,level.getGameTime(),0); }
    /** What the moving water alone adds to that. */
    public static double lift(Level level,double x,double z) { var s=new WaterGrid.Spot(); return LiveWater.sample(level,x,z,s)?s.height:0; }
    /** Speed of the moving water, in blocks per tick. Its y is how fast the surface rises. */
    public static Vec3 flow(Level level,double x,double z) { var s=new WaterGrid.Spot(); return LiveWater.sample(level,x,z,s)?new Vec3(s.flowX,s.rise,s.flowZ):Vec3.ZERO; }
}
