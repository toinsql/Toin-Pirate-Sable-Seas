package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/** What a giant needs to know about the sea it swims in. */
public final class Waters {
    private static final Map<Level,Waters> ALL=new WeakHashMap<>();
    private final Long2IntOpenHashMap floor=new Long2IntOpenHashMap();
    private long fresh;
    private Waters() { floor.defaultReturnValue(Integer.MIN_VALUE); }

    /** Height of the waves there. */
    public static double surface(Level level,double x,double z) {
        if(level.dimension()!=Level.OVERWORLD) return level.getSeaLevel()-.12;
        // The shoreline over there is only known once the chunk is: asking for it early would load it on the spot.
        if(!level.isClientSide && level.getChunkSource().getChunkNow((int)Math.floor(x)>>4,(int)Math.floor(z)>>4)==null) return calm(level)+com.toin.piratesableseas.ocean.SeaSwell.height(level,x,z,level.getGameTime());
        return level.isClientSide?GerstnerOcean.getVisualSurfaceHeight(level,x,z,level.getGameTime(),0)
                :GerstnerOcean.getVisualSurfaceHeightFast(level,x,z,level.getGameTime(),0);
    }
    /** Calm level of the sea. */
    public static double calm(Level level) { return level.getSeaLevel()-.12; }
    /** Blocks of water over the bottom. Zero on land, 40 where nobody loaded the chunk. */
    public static int depth(Level level,double x,double z) {
        var w=ALL.computeIfAbsent(level,l->new Waters());
        long now=level.getGameTime();
        if(now-w.fresh>6000 || now<w.fresh || w.floor.size()>40_000) { w.floor.clear(); w.fresh=now; }
        int cx=(int)Math.floor(x)>>2,cz=(int)Math.floor(z)>>2;
        long key=(long)cx<<32|cz&0xffffffffL;
        int at=w.floor.get(key);
        if(at!=Integer.MIN_VALUE) return at;
        int bx=(cx<<2)+2,bz=(cz<<2)+2;
        var chunk=level.getChunkSource().getChunkNow(bx>>4,bz>>4);
        if(chunk==null) return 40;
        int sea=level.getSeaLevel(),bottom=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,bx&15,bz&15)+1;
        int depth=level.getFluidState(new BlockPos(bx,sea-1,bz)).is(FluidTags.WATER)?Math.max(0,sea-bottom):0;
        w.floor.put(key,depth);
        return depth;
    }
    /** Whether a disc of that radius is deep enough everywhere. */
    public static boolean room(Level level,double x,double z,double radius,int depth) {
        for(int ring=0;ring<=3;ring++) for(int i=0;i<(ring==0?1:8);i++) {
            double a=i*Math.PI/4+ring*.4,r=radius*ring/3;
            if(depth(level,x+Math.cos(a)*r,z+Math.sin(a)*r)<depth) return false;
        }
        return true;
    }
    static void forget(Level level) { ALL.remove(level); }
}
