package com.toin.piratesableseas.water;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

/**
 * The moving water of one world, on one side. Server and client each work it out from the same causes: what swims, sails
 * and falls is known to both, and blows that only the server sees are told by {@link WaterCue}. {@code SeaSwell} adds its
 * height to the waves, so everything that asks for the height of the sea rides on it.
 */
public final class LiveWater {
    private static final Map<Level,LiveWater> ALL=new ConcurrentHashMap<>();
    /** False while every sea is calm: then asking costs one read. */
    private static volatile boolean some;
    /** Microseconds per tick on the server, smoothed: what the game itself waits for. */
    public static double cost;
    /** The work done beside the game, and the share of it for bodies and hulls. */
    public static double beside,pressing;

    final Level level;
    final WaterGrid grid;
    private final WaterBodies bodies;

    private LiveWater(Level level) {
        this.level=level;
        grid=new WaterGrid(this::bed);
        grid.white=level.isClientSide;
        bodies=new WaterBodies(this);
    }
    /** The water of a world that has waves, or null. */
    static LiveWater of(Level level) {
        if(level==null || level.dimension()!=Level.OVERWORLD || !WaterConfig.on()) return null;
        var w=ALL.computeIfAbsent(level,LiveWater::new);
        w.settle();
        return w;
    }
    public static LiveWater moving(Level level) {
        if(!some || level==null) return null;
        var w=ready(level);
        return w==null || w.grid.calm()?null:w;
    }
    /** Works out the next tick. Comes after everything else that ticks. */
    public static void next(Level level) {
        if(!level.tickRateManager().runsNormally()) return;
        var w=of(level);
        if(w!=null) w.tick();
        else forget(level); // Switched off while it was moving.
    }
    static void forget(Level level) { ALL.remove(level); if(ALL.isEmpty()) some=false; }

    /** One tile is one chunk. Reads how deep the water stands under sea level. */
    private boolean bed(int cx,int cz,float[] depth) {
        var chunk=level.getChunkSource().getChunkNow(cx,cz);
        if(chunk==null) return false;
        int sea=level.getSeaLevel(),deep=(int)WaterGrid.DEEP;
        var sections=chunk.getSections();
        for(int i=0;i<256;i++) depth[i]=0;
        // The server knows the height of the sea floor of every column, so open water is told from its top block alone.
        int top=chunk.getSectionIndex(sea-1),left=256;
        if(!level.isClientSide && top>=0 && top<sections.length && !sections[top].hasOnlyAir())
            for(int i=0;i<256;i++) if(chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,i&15,i>>4)+1<=sea-deep
                    && sections[top].getFluidState(i&15,(sea-1)&15,i>>4).is(FluidTags.WATER)) { depth[i]=deep; left--; }
        if(left==0) return true;
        for(int y=sea-1,down=1;down<=deep;y--,down++) {
            int s=chunk.getSectionIndex(y);
            if(s<0 || s>=sections.length || sections[s].hasOnlyAir()) break;
            boolean any=false;
            for(int i=0;i<256;i++) if(depth[i]==down-1 && sections[s].getFluidState(i&15,y&15,i>>4).is(FluidTags.WATER)) { depth[i]=down; any=true; }
            if(!any) break;
        }
        return true;
    }

    /**
     * The game only gathers who presses where. The work itself is done beside it, between two ticks, and whoever asks
     * for the water before it is ready waits for it.
     */
    private void tick() {
        long start=System.nanoTime();
        settle();
        grid.limit=WaterConfig.tiles();
        grid.serve();
        var jobs=new ArrayList<Runnable>();
        bodies.gather(jobs);
        if(!grid.calm() || !jobs.isEmpty()) {
            some=true;
            work=HANDS.submit(()->{
                long begun=System.nanoTime();
                grid.away=true;
                try {
                    for(var j:jobs) j.run();
                    long middle=System.nanoTime();
                    grid.advance();
                    if(!level.isClientSide) { pressing+=((middle-begun)/1000.-pressing)*.02; beside+=((System.nanoTime()-begun)/1000.-beside)*.02; }
                } finally { grid.away=false; }
            });
        } else if(some) { boolean any=false; for(var w:ALL.values()) any|=w.work!=null || !w.grid.calm(); some=any; }
        if(!level.isClientSide) cost+=((System.nanoTime()-start)/1000.-cost)*.02;
    }
    private static final ExecutorService HANDS=Executors.newFixedThreadPool(2,r->{ var t=new Thread(r,"Sable Seas water"); t.setDaemon(true); return t; });
    private volatile Future<?> work;
    private void settle() {
        var w=work;
        if(w==null) return;
        try { w.get(); }
        catch(InterruptedException e) { Thread.currentThread().interrupt(); return; }
        catch(ExecutionException e) { LogUtils.getLogger().error("The moving water broke and starts over",e.getCause()); grid.clear(); }
        if(work==w) work=null;
    }
    private static LiveWater ready(Level level) {
        var w=ALL.get(level);
        if(w!=null) w.settle();
        return w;
    }
    /** Tells everyone who asks that this sea moves now, before the first step. */
    void wake() { some=true; }

    // ------------------------------------------------------------ asking
    /** Blocks that the moving water adds to the waves there, before the shore calms them. */
    public static double height(Level level,double x,double z,double tick) {
        if(!some) return 0;
        var w=ready(level);
        if(w==null) return 0;
        // The server always wants the newest water. A picture lies between the last two steps.
        return w.grid.height(x,z,level.isClientSide?tick-Math.floor(tick):1);
    }
    /** What it adds to the surface that is drawn there. The ocean's own waves are what is left without it. */
    public static float added(Level level,double x,double z,double tick) {
        return some?(float)height(level,x,z,tick)*GerstnerOcean.getWaveFactor(level,x,z):0;
    }
    /** The most it rises anywhere right now. */
    public static double peak(Level level) {
        if(!some) return 0;
        var w=ready(level);
        return w==null?0:w.grid.peak;
    }
    /** The most it rises within these bounds. */
    public static double peak(Level level,double x0,double z0,double x1,double z1) {
        if(!some) return 0;
        var w=ready(level);
        return w==null?0:w.grid.peak(x0,z0,x1,z1);
    }
    /** Everything about one place. False when nothing moves there. Speeds are blocks per tick, calmed by the shore. */
    public static boolean sample(Level level,double x,double z,WaterGrid.Spot out) {
        if(!some) return false;
        var w=ready(level);
        if(w==null || !w.grid.sample(x,z,out)) return false;
        double k=GerstnerOcean.getWaveFactor(level,x,z);
        if(k<=0) return false;
        out.height*=k; out.flowX*=k; out.flowZ*=k; out.rise*=k; out.slopeX*=k; out.slopeZ*=k;
        return true;
    }
    public static float foam(Level level,int x,int z) {
        if(!some) return 0;
        var w=ready(level);
        return w==null?0:w.grid.foam(x,z);
    }
    public static void foam(Level level,WaterGrid.Paint out,int x0,int z0,int x1,int z1) {
        var w=moving(level);
        if(w!=null) w.grid.foam(out,x0,z0,x1,z1);
    }
    public static void crests(Level level,double x,double z,double far,java.util.function.IntUnaryOperator dice,WaterGrid.Crest out) {
        var w=moving(level);
        if(w!=null) w.grid.crests(x,z,far,dice,out);
    }
    public static int tiles(Level level) { var w=ready(level); return w==null?0:w.grid.size(); }

    // ------------------------------------------------------------ moving it, on this side only
    /** Whether waves are drawn there. Ponds and rivers keep the flat water of the game. */
    static boolean sea(Level level,double x,double z) {
        return level.getChunkSource().getChunkNow((int)Math.floor(x)>>4,(int)Math.floor(z)>>4)!=null && OceanEnvironment.getWaveFactor(level,x,z)>.05f;
    }
    public static void splash(Level level,double x,double z,double radius,double depth) {
        var w=of(level);
        if(w==null || !sea(level,x,z)) return;
        w.grid.splash(x,z,Math.min(28,radius),Math.min(WaterGrid.MOST,depth*WaterConfig.strength()));
        w.wake();
    }
    public static void push(Level level,double x,double z,double dirX,double dirZ,double radius,double height) {
        var w=of(level);
        if(w==null || !sea(level,x,z)) return;
        w.grid.push(x,z,dirX,dirZ,Math.min(28,radius),Math.min(WaterGrid.MOST,height*WaterConfig.strength()));
        w.wake();
    }
}
