package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.SeaSwell;
import com.toin.piratesableseas.surf.SurfGrid;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

/**
 * Sea state around one hull for one tick. Waves are solved on a small world grid and interpolated, so the cost
 * does not grow with the number of blocks. The fluid itself is still read from the column under each point.
 */
public final class SeaField {
    private static final int SPANS=8;
    /** Blocks over and under sea level where the waves of the ocean can still reach. A giant wave adds its own height. */
    private static final double REACH=15;
    private static final Map<ServerSubLevel,SeaField> fields=new WeakHashMap<>();
    private final ServerLevel level;
    private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
    private long tick=Long.MIN_VALUE,asked=Long.MIN_VALUE;
    private double ox,oz,step,reach=REACH;
    private int nx,nz;
    private boolean ocean;
    private double[] nodes=new double[0];
    /** Flow of the water that moves by itself, at the same nodes, in blocks per second. */
    private double[] run=new double[0];
    private final com.toin.piratesableseas.water.WaterGrid.Spot spot=new com.toin.piratesableseas.water.WaterGrid.Spot();
    public double runX,runZ;
    /** Whether such water is near this hull now. */
    public boolean runs;
    /** Result of the last successful lookup. Velocity is in blocks per second. */
    public double y,vx,vy,vz,slopeX,slopeZ;
    /** Top of the water blocks themselves, the flat sea that the physics engine knows. */
    public double still;
    public boolean lava;
    /** The waves of a beach on top of the ocean. Its results are only good while {@link #surf} is true. */
    public final SurfGrid breakers=new SurfGrid();
    public boolean surf;
    private boolean beach,alone;
    /** Chunk of the last lookup, and which columns have the ocean under them, for one round of lookups. */
    private net.minecraft.world.level.chunk.LevelChunk near;
    private int nearX,nearZ,round=1;
    private final long[] columns=new long[256];
    private final int[] rounds=new int[256];
    private final boolean[] backing=new boolean[256];
    private boolean backed(net.minecraft.world.level.chunk.LevelChunk chunk,int x,int z,int sea){
        int slot=(x*31+z)&255;
        long key=(long)x<<32|z&0xffffffffL;
        if(rounds[slot]==round && columns[slot]==key)return backing[slot];
        int own=pos.getY();
        boolean found=chunk.getFluidState(pos.setY(sea-1)).is(FluidTags.WATER);
        pos.setY(own);
        rounds[slot]=round;columns[slot]=key;
        return backing[slot]=found;
    }
    /** Nothing of the sea around this hull stands higher than this. */
    private double top=Double.POSITIVE_INFINITY;
    private boolean far;
    private long judged=Long.MIN_VALUE;
    private SeaField(ServerLevel level){this.level=level;}
    private static SeaField field(ServerLevel level,ServerSubLevel ship){
        var field=fields.get(ship);
        if(field==null || field.level!=level)fields.put(ship,field=new SeaField(level));
        return field;
    }
    /** Nobody is near enough to tell a rough sum from a fine one. Without players there is nobody to spare anything for. */
    public static boolean far(ServerLevel level,ServerSubLevel ship){
        var field=field(level,ship);
        long now=level.getGameTime();
        if(now-field.judged<10 && now>=field.judged)return field.far;
        field.judged=now;
        int range=com.toin.piratesableseas.SableSeasConfig.farShips.get();
        field.far=range>0 && !level.players().isEmpty();
        var b=ship.boundingBox();
        if(field.far)for(var player:level.players()){
            if(player.isSpectator())continue;
            var at=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,player.position());
            double dx=Math.max(0,Math.max(b.minX()-at.x,at.x-b.maxX())),dy=Math.max(0,Math.max(b.minY()-at.y,at.y-b.maxY())),dz=Math.max(0,Math.max(b.minZ()-at.z,at.z-b.maxZ()));
            // A little further out than in, or a ship on the line would change her mind all the time.
            double limit=field.far && field.wasFar?range:range+8;
            if(dx*dx+dy*dy+dz*dz<limit*limit){field.far=false;break;}
        }
        return field.wasFar=field.far;
    }
    private boolean wasFar;

    public static SeaField of(ServerLevel level,ServerSubLevel ship){
        var field=field(level,ship);
        if(field.asked!=level.getGameTime()){field.asked=level.getGameTime();field.round++;field.near=null;}
        var b=ship.boundingBox();
        long age=level.getGameTime()-field.tick;
        // Near somebody the water goes on rising between two solutions, and giant waves and moving water are worked out every tick.
        // Elsewhere height and speed wait together: water that rises while its speed stands still makes an open boat roll and ship more of it.
        field.ahead=0;
        if(age==0)return field;
        boolean alone=level.players().isEmpty() || far(level,ship);
        int keep=alone?3:field.wild?1:2;
        if(age>0 && age<keep && field.covers(b.minX(),b.minZ(),b.maxX(),b.maxZ())){
            field.ahead=alone || field.wild?0:age*.05;
            return field;
        }
        field.solve(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ());
        return field;
    }
    private boolean covers(double x0,double z0,double x1,double z1){
        return ocean && x0>=ox && z0>=oz && x1<=ox+step*(nx-1) && z1<=oz+step*(nz-1);
    }
    private void solve(double x0,double y0,double z0,double x1,double y1,double z1){
        tick=level.getGameTime();
        beach=false;
        top=Double.POSITIVE_INFINITY;
        int sea=level.getSeaLevel();
        double tall=SeaSwell.peak(level,x0,z0,x1,z1);
        reach=REACH+tall;
        wild=SeaSwell.active(level) || com.toin.piratesableseas.water.LiveWater.peak(level,x0,z0,x1,z1)>.15;
        ocean=level.dimension()==Level.OVERWORLD && y0<sea+reach && y1>sea-16 && x1-x0<1024 && z1-z0<1024;
        if(!ocean)return;
        step=Math.max(1.5,Math.max(x1-x0,z1-z0)/SPANS);
        ox=Math.floor(x0/step)*step;oz=Math.floor(z0/step)*step;
        nx=(int)Math.ceil((x1-ox)/step)+1;nz=(int)Math.ceil((z1-oz)/step)+1;
        if(nodes.length<nx*nz*4)nodes=new double[nx*nz*4];
        float even=even(x0,z0,x1,z1);
        for(int k=0,i=0;k<nz;k++)for(int j=0;j<nx;j++,i+=4){
            var s=even>=0?GerstnerOcean.dampedSample(level,ox+j*step,oz+k*step,tick,0,even):GerstnerOcean.dampedSample(level,ox+j*step,oz+k*step,tick,0);
            var v=s.velocity();
            nodes[i]=s.displacedY();nodes[i+1]=v.x();nodes[i+2]=v.y();nodes[i+3]=v.z();
        }
        runs=false;
        if(com.toin.piratesableseas.water.LiveWater.moving(level)!=null){
            if(run.length<nx*nz*2)run=new double[nx*nz*2];
            for(int k=0,i=0;k<nz;k++)for(int j=0;j<nx;j++,i+=2){
                boolean moves=com.toin.piratesableseas.water.LiveWater.sample(level,ox+j*step,oz+k*step,spot);
                // A crest carries off what it passes under. The trough behind it runs back below the hull and hardly takes hold.
                double hold=moves?20*Math.clamp(1+1.5*spot.height,.15,2.6):0;
                run[i]=spot.flowX*hold;run[i+1]=spot.flowZ*hold;
                runs|=moves;
            }
        }
        beach=breakers.solve(level,x0,z0,x1,z1,tick);
        // What a beach adds changes too fast to be guessed.
        wild|=beach;
        if(!beach){
            top=sea+1.25;
            for(int i=0;i<nx*nz*4;i+=4)top=Math.max(top,nodes[i]);
        }
    }
    private boolean wild;
    /** Seconds since the last solution. */
    private double ahead;
    private float calmness=-1;
    private long measured=Long.MIN_VALUE;
    private double ex=Double.NaN,ez;
    /** Out at sea the shore takes nothing from the waves, and one number does for the whole hull. Negative where it differs from place to place. */
    private float even(double x0,double z0,double x1,double z1){
        double cx=(x0+x1)/2,cz=(z0+z1)/2;
        if(tick-measured<20 && tick>=measured && Math.abs(cx-ex)<4 && Math.abs(cz-ez)<4)return calmness;
        measured=tick;ex=cx;ez=cz;
        float least=2,most=-1;
        for(int i=0;i<9;i++){
            float f=GerstnerOcean.getWaveFactor(level,x0-6+(x1-x0+12)*(i%3)/2,z0-6+(z1-z0+12)*(i/3)/2);
            least=Math.min(least,f);most=Math.max(most,f);
        }
        return calmness=most-least<.002f?(least+most)/2:-1;
    }
    /** Whether the sea cannot reach that height here and nothing else wet hangs in the air. Most of a ship stands above the water. */
    boolean clear(double x,double low,double z){
        if(!(low>top+ahead*6))return false;
        int cx=(int)Math.floor(x)>>4,cz=(int)Math.floor(z)>>4;
        var chunk=near;
        if(chunk==null || nearX!=cx || nearZ!=cz){
            chunk=level.getChunkSource().getChunkNow(nearX=cx,nearZ=cz);
            near=chunk;
            if(chunk==null)return true;
        }
        int section=chunk.getSectionIndex((int)Math.floor(low));
        return section<0 || section>=chunk.getSectionsCount() || chunk.getSection(section).hasOnlyAir();
    }
    private void wave(double x,double z){
        double a=(x-ox)/step,b=(z-oz)/step;
        int i=(int)Math.floor(a),k=(int)Math.floor(b);
        if(i<0 || k<0 || i>=nx-1 || k>=nz-1){
            var s=GerstnerOcean.dampedSample(level,x,z,tick,0);
            var v=s.velocity();var n=s.normal();
            y=s.displacedY();vx=v.x();vy=v.y();vz=v.z();
            slopeX=-n.x()/Math.max(.2,n.y());slopeZ=-n.z()/Math.max(.2,n.y());
            runX=runZ=0;
            return;
        }
        a-=i;b-=k;
        int p=(k*nx+i)*4,q=p+nx*4;
        y=mix(p,q,a,b);vx=mix(p+1,q+1,a,b);vy=mix(p+2,q+2,a,b);vz=mix(p+3,q+3,a,b);
        slopeX=((nodes[p+4]-nodes[p])*(1-b)+(nodes[q+4]-nodes[q])*b)/step;
        slopeZ=((nodes[q]-nodes[p])*(1-a)+(nodes[q+4]-nodes[p+4])*a)/step;
        if(ahead>0)y+=ahead*Math.clamp(vy-vx*slopeX-vz*slopeZ,-6,6);
        if(runs){
            p/=2;q/=2;
            runX=(run[p]*(1-a)+run[p+2]*a)*(1-b)+(run[q]*(1-a)+run[q+2]*a)*b;
            runZ=(run[p+1]*(1-a)+run[p+3]*a)*(1-b)+(run[q+1]*(1-a)+run[q+3]*a)*b;
        }else runX=runZ=0;
    }
    private void breakers(double x,double z){
        surf=(beach || alone && breakers.solve(level,x,z,x,z,tick)) && breakers.at(x,z);
        if(!surf)return;
        y+=breakers.height;vy+=breakers.rise;
        slopeX+=breakers.slopeX;slopeZ+=breakers.slopeZ;
    }
    private double mix(int p,int q,double a,double b){
        return (nodes[p]*(1-a)+nodes[p+4]*a)*(1-b)+(nodes[q]*(1-a)+nodes[q+4]*a)*b;
    }
    /** Finds the fluid column holding or directly below the point. */
    public boolean at(double x,double py,double z){
        pos.set((int)Math.floor(x),(int)Math.floor(py),(int)Math.floor(z));
        var chunk=near;
        if(chunk==null || alone || nearX!=pos.getX()>>4 || nearZ!=pos.getZ()>>4){
            chunk=level.getChunkSource().getChunkNow(nearX=pos.getX()>>4,nearZ=pos.getZ()>>4);
            near=chunk;
            if(chunk==null)return false;
        }
        int sea=level.getSeaLevel();
        var state=chunk.getFluidState(pos);
        // Only project the ocean where a physical water column backs the wave.
        if(ocean && py-sea<reach && sea-py<REACH && (state.is(FluidTags.WATER) || py>=sea-1 && chunk.getBlockState(pos).isAir())){
            if(backed(chunk,pos.getX(),pos.getZ(),sea)){lava=false;still=sea;wave(x,z);breakers(x,z);return true;}
        }
        for(int i=0;i<4 && state.isEmpty();i++)state=chunk.getFluidState(pos.move(Direction.DOWN));
        lava=state.is(FluidTags.LAVA);
        if(!lava && !state.is(FluidTags.WATER))return false;
        var tag=lava?FluidTags.LAVA:FluidTags.WATER;
        if(lava && !state.isSource()){
            boolean deep=chunk.getFluidState(pos.move(Direction.DOWN)).is(tag);
            pos.move(Direction.UP);
            if(!deep)return false;
        }
        int top=pos.getY();
        for(int i=0;i<12;i++){
            var above=chunk.getFluidState(pos.move(Direction.UP));
            if(!above.is(tag))break;
            state=above;top++;
        }
        y=top+state.getOwnHeight();still=top+1;
        vx=vy=vz=slopeX=slopeZ=runX=runZ=0;surf=false;
        return true;
    }
    /** One lookup without a hull, for rare callers. */
    static SeaField single(ServerLevel level){
        var field=new SeaField(level);
        field.tick=level.getGameTime();
        field.ocean=level.dimension()==Level.OVERWORLD;
        field.alone=true;
        field.reach=REACH+SeaSwell.peak(level);
        return field;
    }
}
