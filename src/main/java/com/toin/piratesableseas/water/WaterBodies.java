package com.toin.piratesableseas.water;

import com.toin.piratesableseas.giants.Giant;
import com.toin.piratesableseas.giants.Giants;
import com.toin.piratesableseas.giants.body.Body;
import com.toin.piratesableseas.giants.body.Shape;
import com.toin.piratesableseas.hull.HullInteriorManager;
import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;

/**
 * Big things in the water. Where one arrives the water has to go somewhere, where one leaves it runs back: bow waves,
 * wakes, the hill over something that rises and the hole behind something that dives all come from that.
 */
final class WaterBodies {
    /** How fast a body is felt less at the surface the deeper it swims, in blocks. */
    private static final double DIM=7;
    private static final double NEAR=150;
    private static final float GIANT=.65f,HULL=.34f,FALL=.85f;
    private static final int MOST_SHIPS=16;

    /** For trials on a server without players. */
    private static final boolean EVERYWHERE=Boolean.getBoolean("sableseas.waterEverywhere");
    private final LiveWater water;
    private final Map<Giant,Stamp> stamps=new WeakHashMap<>();
    private final Map<SubLevel,Ship> ships=new WeakHashMap<>();
    /** Thickness of each piece of a sculpture over its width: fins and rays are flat. */
    private static final Map<Body,float[]> FLAT=new WeakHashMap<>();

    WaterBodies(LiveWater water) { this.water=water; }

    /** Looks at everything that is in the water now. What needs no look at the world goes into the jobs. */
    void gather(List<Runnable> jobs) {
        var level=water.level;
        strength=(float)WaterConfig.strength();
        if(level.players().isEmpty() && !EVERYWHERE) return;
        if(WaterConfig.giants()) for(var g:Giants.in(level)) {
            var s=g.solid;
            if(s==null || g.isRemoved() || !near(g.getX(),g.getZ(),NEAR+20)) { stamps.remove(g); continue; }
            giant(stamps.computeIfAbsent(g,k->new Stamp()),s,jobs);
        }
        if(WaterConfig.hulls()) hulls(jobs);
    }
    private float strength=1;
    private boolean near(double x,double z,double far) {
        if(EVERYWHERE) return true;
        for(Player p:water.level.players()) if(Math.abs(p.getX()-x)<far && Math.abs(p.getZ()-z)<far) return true;
        return false;
    }

    /** How much water a body takes in every column, now and one tick ago. */
    private static final class Stamp {
        int x0,z0,w,d,ox0,oz0,ow,od;
        float[] now=new float[0],old=new float[0];
        double x,z;
        boolean fresh=true,idle;
        void begin(int x0,int z0,int w,int d) {
            var t=old; old=now; now=t;
            ox0=this.x0; oz0=this.z0; ow=this.w; od=this.d;
            this.x0=x0; this.z0=z0; this.w=w; this.d=d;
            if(now.length<w*d) now=new float[w*d+64];
            java.util.Arrays.fill(now,0,w*d,0);
        }
        float before(int x,int z) { x-=ox0; z-=oz0; return x<0 || z<0 || x>=ow || z>=od?0:old[z*ow+x]; }
    }
    /** Share of the push that reaches the surface from that far below it: falls off smoothly and ends at four times DIM. */
    private static double felt(double y) {
        double p=1+y*(.25/DIM);
        if(p<=0) return 0;
        p*=p;
        return p*p;
    }
    private static float[] flat(Body body) {
        return FLAT.computeIfAbsent(body,b->{
            var out=new float[b.hunks.length];
            for(int i=0;i<out.length;i++) {
                var h=b.hunks[i];
                float lo=1e9f,hi=-1e9f;
                for(int v:h.verts) { lo=Math.min(lo,b.vertex[v*3+1]); hi=Math.max(hi,b.vertex[v*3+1]); }
                float along=Math.abs(b.vertex[h.from()*3+1]-b.vertex[h.to()*3+1]);
                out[i]=Math.clamp((hi-lo-along)/(2*Math.max(.1f,h.radius)),.08f,1f);
            }
            return out;
        });
    }
    private void giant(Stamp stamp,Shape s,List<Runnable> jobs) {
        double sea=water.level.getSeaLevel()-.1;
        // The body rides the swell. What counts is how deep it lies under the water that is there without it.
        double cx=(s.minX+s.maxX)*.5,cz=(s.minZ+s.maxZ)*.5;
        if(LiveWater.sea(water.level,cx,cz)) sea=GerstnerOcean.getVisualSurfaceHeightFast(water.level,cx,cz,water.level.getGameTime(),0)
                -water.grid.height(cx,cz,1)*GerstnerOcean.getWaveFactor(water.level,cx,cz);
        double level=sea;
        // Far under or over the water, and it was last tick as well.
        if(stamp.idle && (s.minY>sea+1 || s.maxY<sea-DIM*3)) { stamp.fresh=false; stamp.x=s.x; stamp.z=s.z; return; }
        jobs.add(()->dip(stamp,s,level));
    }
    private void dip(Stamp stamp,Shape s,double sea) {
        stamp.idle=false;
        if(s.minY>sea+1 || s.maxY<sea-DIM*3 || s.maxX-s.minX>300 || s.maxZ-s.minZ>300) {
            // Out of the water, or too deep to feel: the last of its hole still closes.
            if(stamp.w==0) { stamp.fresh=false; stamp.idle=true; return; }
            stamp.begin(0,0,0,0);
        } else {
            int x0=(int)Math.floor(s.minX)-1,z0=(int)Math.floor(s.minZ)-1;
            stamp.begin(x0,z0,(int)Math.ceil(s.maxX)+2-x0,(int)Math.ceil(s.maxZ)+2-z0);
            draw(stamp,s,sea);
        }
        if(stamp.fresh) { stamp.fresh=false; stamp.x=s.x; stamp.z=s.z; return; }
        pour(stamp,GIANT*strength);
        float du=(float)Math.clamp(s.x-stamp.x,-.5,.5),dv=(float)Math.clamp(s.z-stamp.z,-.5,.5);
        for(int z=0,i=0;z<stamp.d;z++) for(int x=0;x<stamp.w;x++,i++) if(stamp.now[i]>.6f) water.grid.drag(stamp.x0+x,stamp.z0+z,du*.6f,dv*.6f,Math.min(.2f,stamp.now[i]*.05f));
        stamp.x=s.x; stamp.z=s.z;
    }
    private static void draw(Stamp out,Shape s,double sea) {
        var thick=flat(s.body);
        double lx=0,ly=0,lz=0,lr=-1;
        for(int i=0;i<s.body.hunks.length;i++) {
            double r=s.reach(i);
            if(r<=.3) continue;
            double[] e=s.ends(i);
            double ax=e[0],ay=e[1]-sea,az=e[2],bx=e[3],by=e[4]-sea,bz=e[5];
            double tall=r*thick[i];
            // Slices of one trunk lie much closer together than they are wide: most of them say the same.
            double mx=(ax+bx)*.5-lx,my=(ay+by)*.5-ly,mz=(az+bz)*.5-lz;
            if(lr>0 && tall<=lr*1.05 && mx*mx+my*my+mz*mz<lr*lr*.14) continue;
            lx+=mx; ly+=my; lz+=mz; lr=tall;
            if(Math.min(ay,by)-tall>0 || Math.max(ay,by)+tall<-4*DIM) continue;
            double dx=bx-ax,dz=bz-az,dy=by-ay,l=dx*dx+dz*dz;
            boolean steep=dy*dy>l;
            // Big round pieces are smooth: every second block is enough.
            int step=r>2.4?2:1;
            int x0=Math.max(out.x0,(int)Math.floor(Math.min(ax,bx)-r)),x1=Math.min(out.x0+out.w-1,(int)Math.ceil(Math.max(ax,bx)+r));
            int z0=Math.max(out.z0,(int)Math.floor(Math.min(az,bz)-r)),z1=Math.min(out.z0+out.d-1,(int)Math.ceil(Math.max(az,bz)+r));
            x0&=-step; z0&=-step;
            double rr=r*r;
            for(int z=z0;z<=z1;z+=step) for(int x=x0;x<=x1;x+=step) {
                double px=x+step*.5-ax,pz=z+step*.5-az;
                double t=l<1e-6?0:(px*dx+pz*dz)/l;
                t=t<0?0:t>1?1:t;
                double ox=px-dx*t,oz=pz-dz*t,q=ox*ox+oz*oz;
                if(q>=rr) continue;
                double half=Math.sqrt(1-q/rr)*tall,top,low;
                if(steep) { top=Math.max(ay,by)+half; low=Math.min(ay,by)-half; }
                else { double y=ay+dy*t; top=y+half; low=y-half; }
                if(low>=0) continue;
                float much=(float)(DIM*(felt(Math.min(0,top))-felt(low)));
                for(int k=z;k<z+step;k++) for(int j=x;j<x+step;j++) {
                    int c=(k-out.z0)*out.w+j-out.x0;
                    if(j>=out.x0 && k>=out.z0 && j<out.x0+out.w && k<out.z0+out.d && out.now[c]<much) out.now[c]=much;
                }
            }
        }
    }
    /** What changed since the last tick goes into the water. */
    private void pour(Stamp s,float gain) {
        var grid=water.grid;
        int x0=s.w==0?s.ox0:s.ow==0?s.x0:Math.min(s.x0,s.ox0),z0=s.w==0?s.oz0:s.ow==0?s.z0:Math.min(s.z0,s.oz0);
        int x1=s.w==0?s.ox0+s.ow:s.ow==0?s.x0+s.w:Math.max(s.x0+s.w,s.ox0+s.ow),z1=s.w==0?s.oz0+s.od:s.ow==0?s.z0+s.d:Math.max(s.z0+s.d,s.oz0+s.od);
        for(int z=z0;z<z1;z++) {
            int row=(z-s.z0)*s.w-s.x0;
            boolean in=z>=s.z0 && z<s.z0+s.d;
            for(int x=x0;x<x1;x++) {
                float now=in && x>=s.x0 && x<s.x0+s.w?s.now[row+x]:0,change=now-s.before(x,z);
                if(change>-.004f && change<.004f) continue;
                change=Math.clamp(change*gain,-1.1f,1.1f);
                if(!grid.press(x,z,change,3.2f)) {
                    // No water there before the next tick: it all still has to happen then.
                    if(in && x>=s.x0 && x<s.x0+s.w) s.now[row+x]=s.before(x,z);
                    continue;
                }
                if(grid.white && Math.abs(change)>.07f) grid.whiten(x,z,Math.min(.95f,Math.abs(change)*3.2f));
            }
        }
    }

    // ------------------------------------------------------------ hulls
    /** How deep the hull reaches in every column of a ship, a little blurred. */
    private static final class Ship {
        HullInteriorMap map;
        int x0,z0,w,d;
        float[] keel;
        double surface=Double.NaN;
        /** Ticks since the keel was last under water. */
        int out;
    }
    private static final float NONE=1e6f;
    private void keel(Ship s,HullInteriorMap map) {
        s.map=map;
        s.x0=map.minX(); s.z0=map.minZ(); s.w=map.maxX()-map.minX()+1; s.d=map.maxZ()-map.minZ()+1;
        s.keel=new float[s.w*s.d];
        var pos=new BlockPos.MutableBlockPos();
        for(int z=0;z<s.d;z++) for(int x=0;x<s.w;x++) {
            float low=NONE;
            for(int y=map.minY();y<=map.maxY();y++)
                if(map.isInterior(s.x0+x,y,s.z0+z) || water.level.getBlockState(pos.set(s.x0+x,y,s.z0+z)).blocksMotion()) { low=y; break; }
            s.keel[z*s.w+x]=low;
        }
    }
    /** Blocks of hull under the water at a place of the plot. */
    private static double draught(Ship s,double x,double surface,double z) {
        x-=s.x0+.5; z-=s.z0+.5;
        int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        if(bx<-1 || bz<-1 || bx>=s.w || bz>=s.d) return 0;
        double a=x-bx,b=z-bz;
        return (one(s,bx,surface,bz)*(1-a)+one(s,bx+1,surface,bz)*a)*(1-b)+(one(s,bx,surface,bz+1)*(1-a)+one(s,bx+1,surface,bz+1)*a)*b;
    }
    private static double one(Ship s,int x,double surface,int z) {
        if(x<0 || z<0 || x>=s.w || z>=s.d) return 0;
        double d=surface-s.keel[z*s.w+x];
        return d<=0?0:Math.min(6,d);
    }
    private void hulls(List<Runnable> jobs) {
        var level=water.level;
        var all=SubLevelContainer.getContainer(level);
        if(all==null) return;
        var fleet=new java.util.ArrayList<SubLevel>();
        for(var ship:all.getAllSubLevels()) {
            if(ship==null || ship.isRemoved()) continue;
            var b=ship.boundingBox();
            double cx=(b.minX()+b.maxX())*.5,cz=(b.minZ()+b.maxZ())*.5;
            int sea=level.getSeaLevel();
            if(b.minY()>sea+12 || b.maxY()<sea-6 || b.maxX()-b.minX()>400 || b.maxZ()-b.minZ()>400 || !near(cx,cz,NEAR) || !LiveWater.sea(level,cx,cz)) { ships.remove(ship); continue; }
            fleet.add(ship);
        }
        // With a whole armada around, the ones nearest to somebody stir the water.
        if(fleet.size()>MOST_SHIPS && !level.players().isEmpty()) fleet.sort(java.util.Comparator.comparingDouble(this::off));
        for(var ship:fleet.subList(0,Math.min(MOST_SHIPS,fleet.size()))) {
            var b=ship.boundingBox();
            hull(ship,(b.minX()+b.maxX())*.5,(b.minZ()+b.maxZ())*.5,jobs);
        }
    }
    private double off(SubLevel ship) {
        var b=ship.boundingBox();
        double x=(b.minX()+b.maxX())*.5,z=(b.minZ()+b.maxZ())*.5,best=1e18;
        for(Player p:water.level.players()) best=Math.min(best,(p.getX()-x)*(p.getX()-x)+(p.getZ()-z)*(p.getZ()-z));
        return best;
    }
    private void hull(SubLevel ship,double cx,double cz,List<Runnable> jobs) {
        var level=water.level;
        var map=HullInteriorManager.getOrCompute(level,ship,level.getGameTime());
        if(map==null) return;
        var s=ships.computeIfAbsent(ship,k->new Ship());
        if(s.map!=map) keel(s,map);
        double sea=GerstnerOcean.getVisualSurfaceHeightFast(level,cx,cz,level.getGameTime(),0)-water.grid.height(cx,cz,1)*GerstnerOcean.getWaveFactor(level,cx,cz);
        double rise=Double.isNaN(s.surface)?0:sea-s.surface;
        s.surface=sea;
        var pose=ship.logicalPose();
        var last=ship.lastPose();
        var p=pose.position();
        var q=last.position();
        double vx=p.x()-q.x(),vy=p.y()-q.y()-rise,vz=p.z()-q.z();
        if(vx*vx+vz*vz>9 || Math.abs(vy)>4) return;
        // Turning about the vertical, from where the bow went.
        var bow=pose.transformNormal(new Vector3d(1,0,0));
        var was=last.transformNormal(new Vector3d(1,0,0));
        double spin=Math.clamp(was.x*bow.z-was.z*bow.x,-.2,.2);
        // Ships that lie still and nod with the swell leave the water alone.
        double sink=-vy,idle=.11;
        sink=sink>idle?sink-idle:sink<-idle?sink+idle:0;
        // Out of the water for a while, and now into it at speed: that goes up in a crown.
        if(ship.boundingBox().minY()>sea) s.out++;
        else {
            if(s.out>5 && sink>.25 && level instanceof net.minecraft.server.level.ServerLevel server) {
                double size=Math.clamp(Math.min(s.w,s.d)*.55+sink*4,3,15);
                com.toin.piratesableseas.giants.Fx.send(server,com.toin.piratesableseas.giants.Fx.Kind.SPLASH,new net.minecraft.world.phys.Vec3(cx,sea,cz),net.minecraft.world.phys.Vec3.ZERO,size,0xffffff,40);
            }
            s.out=0;
        }
        double pace=Math.hypot(vx,vz),reach=Math.max(s.w,s.d)*.5;
        // A hull that only drifts parts the water without a wave.
        double way=Math.clamp((Math.max(pace,Math.abs(spin)*reach)-.06)/.12,0,1);
        boolean sails=way>0;
        if(!sails && sink==0) return;
        // From the world to the plot: one corner and two steps, no matter how many blocks.
        var b=ship.boundingBox();
        int x0=(int)Math.floor(b.minX())-1,z0=(int)Math.floor(b.minZ())-1,x1=(int)Math.ceil(b.maxX())+1,z1=(int)Math.ceil(b.maxZ())+1;
        var o=pose.transformPositionInverse(new Vector3d(x0+.5,sea,z0+.5));
        var ex=pose.transformPositionInverse(new Vector3d(x0+1.5,sea,z0+.5)).sub(o);
        var ez=pose.transformPositionInverse(new Vector3d(x0+.5,sea,z0+1.5)).sub(o);
        double most=map.maxY()+1;
        float gain=(float)(HULL*way*WaterConfig.wake())*strength,fall=FALL*strength;
        double px=p.x(),pz=p.z(),down=sink;
        jobs.add(()->part(s,x0,z0,x1,z1,o,ex,ez,most,sails,vx,vz,spin,px,pz,gain,down,fall));
    }
    /** A hull parts the water, or lands in it. */
    private void part(Ship s,int x0,int z0,int x1,int z1,Vector3d o,Vector3d ex,Vector3d ez,double most,boolean sails,double vx,double vz,double spin,double px,double pz,float gain,double sink,float fall) {
        var grid=water.grid;
        float limit=Math.abs(sink)>.3?5:2;
        for(int z=z0;z<z1;z++) for(int x=x0;x<x1;x++) {
            double i=x-x0,k=z-z0;
            double lx=o.x+ex.x*i+ez.x*k,ly=o.y+ex.y*i+ez.y*k,lz=o.z+ex.z*i+ez.z*k;
            if(ly>most+1) ly=most+1;
            double here=draught(s,lx,ly,lz),much=0,ux=0,uz=0;
            if(sails) {
                // Speed of the hull at this place, then what stood here a tick ago is the hull that far ahead now.
                double rx=x+.5-px,rz=z+.5-pz;
                ux=vx-spin*rz; uz=vz+spin*rx;
                much=(here-draught(s,lx+ex.x*ux+ez.x*uz,ly,lz+ex.z*ux+ez.z*uz))*gain;
            }
            if(here>0) much+=sink*fall*Math.min(1,here);
            if(much>.004 || much<-.004) {
                much=Math.clamp(much,-1.2,1.2);
                grid.press(x,z,(float)much,limit);
                if(grid.white && Math.abs(much)>.09) grid.whiten(x,z,(float)Math.min(.9,Math.abs(much)*2.6));
            }
            if(here>.5) grid.drag(x,z,(float)Math.clamp(ux,-.5,.5)*.5f,(float)Math.clamp(uz,-.5,.5)*.5f,(float)Math.min(.16,here*.05));
        }
    }
}
