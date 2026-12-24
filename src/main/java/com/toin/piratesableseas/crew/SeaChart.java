package com.toin.piratesableseas.crew;

import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Water depth in cells of eight blocks, shared by every crew of a dimension. Loaded chunks are sounded with their
 * heightmaps. Beyond them the captain only knows the biome, as someone with an old map would.
 */
final class SeaChart {
    static final int CELL=8;
    private static final byte UNKNOWN=-1,LAND_GUESS=-2;
    private static final int DEEP=60;
    private final ServerLevel level;
    private final Long2ByteOpenHashMap depth=new Long2ByteOpenHashMap();
    /** Biomes never move, and asking the generator is the slow part, so guesses are kept. */
    private final Long2ByteOpenHashMap guesses=new Long2ByteOpenHashMap();
    private long drawn;

    SeaChart(ServerLevel level) { this.level=level; }

    /** Old soundings are thrown away, so new harbours and sunk wrecks show up. */
    void tick() {
        long now=level.getGameTime();
        if(now-drawn>=600 || now<drawn) { depth.clear(); drawn=now; }
    }
    static int cell(double at) { return Math.floorDiv((int)Math.floor(at),CELL); }
    static double middle(int cell) { return cell*CELL+CELL*.5; }

    private byte read(int x,int z) {
        long key=RoutePlanner.key(x,z);
        if(depth.containsKey(key)) return depth.get(key);
        byte value=sound(x,z);
        depth.put(key,value);
        return value;
    }
    private byte sound(int x,int z) {
        int bx=x*CELL,bz=z*CELL,sea=level.getSeaLevel();
        var chunk=level.getChunkSource().getChunkNow(bx>>4,bz>>4);
        if(chunk==null) {
            long key=RoutePlanner.key(x>>1,z>>1);
            if(guesses.containsKey(key)) return guesses.get(key);
            var biomes=level.getChunkSource().getGenerator().getBiomeSource();
            var biome=biomes.getNoiseBiome(QuartPos.fromBlock(bx+4),QuartPos.fromBlock(sea),QuartPos.fromBlock(bz+4),
                    level.getChunkSource().randomState().sampler());
            byte guess=biome.is(BiomeTags.IS_OCEAN)?UNKNOWN:LAND_GUESS;
            if(guesses.size()>40_000) guesses.clear();
            guesses.put(key,guess);
            return guess;
        }
        int least=DEEP;
        for(int dx=1;dx<CELL;dx+=3) for(int dz=1;dz<CELL;dz+=3) {
            int floor=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,bx+dx,bz+dz)+1;
            least=Math.min(least,sea-floor);
            if(least<=0) return 0;
        }
        return chunk.getFluidState(bx+4,sea-1,bz+4).is(FluidTags.WATER)?(byte)least:0;
    }
    boolean water(double x,double z,double draft) {
        byte d=read(cell(x),cell(z));
        return d==UNKNOWN || d>=draft;
    }
    /** Blocks of water in that cell, negative when nobody has sounded it. */
    int depth(double x,double z) { return read(cell(x),cell(z)); }
    boolean known(double x,double z) { return read(cell(x),cell(z))>=0; }

    RoutePlanner.Cost cost(double draft) {
        // One search asks for the same cell from all eight sides.
        var memo=new Long2DoubleOpenHashMap();
        return (x,z)->{
            long key=RoutePlanner.key(x,z);
            if(memo.containsKey(key)) return memo.get(key);
            double cost=weigh(x,z,draft);
            memo.put(key,cost);
            return cost;
        };
    }
    private double weigh(int x,int z,double draft) {
        byte d=read(x,z);
        if(d==LAND_GUESS) return 9;
        if(d>=0 && d<draft) return Double.POSITIVE_INFINITY;
        double cost=d==UNKNOWN?.3:d<draft+2?1.2:d<draft+5?.5:0;
        // Half a hull is as wide as a cell, so the neighbours count too.
        for(int[] s:NEAR) {
            byte n=read(x+s[0],z+s[1]);
            if(n>=0 && n<draft) return cost+3;
        }
        return cost;
    }
    private static final int[][] NEAR={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};

    /** Distance to shoal water along a heading, up to the given limit. */
    double clear(double x,double z,double heading,double limit,double draft) {
        double dx=Seamanship.x(heading),dz=Seamanship.z(heading);
        for(double d=4;d<=limit;d+=4) {
            byte v=read(cell(x+dx*d),cell(z+dz*d));
            if(v>=0 && v<draft) return d;
            if(v==LAND_GUESS) return d+limit*.5;
        }
        return Double.POSITIVE_INFINITY;
    }
}
