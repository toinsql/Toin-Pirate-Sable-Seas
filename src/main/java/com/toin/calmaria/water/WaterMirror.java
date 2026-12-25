package com.toin.calmaria.water;

import com.toin.calmaria.Settings;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.*;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.SectionPos;
import org.joml.*;
import org.joml.Math;

/**
 * Sable hands every block of water to its physics engine, and once per tick the engine pairs each hull block with each
 * water block that it touches, also for ships that sleep. That one step is about half of a server tick with eight ships.
 * Here the water stays on this side, as one bit per block. The same push comes out of a single pass over the hull:
 * drag and lift are linear in the ship's speed, so the sums over the wet blocks are all that is needed.
 */
public final class WaterMirror {
    /** What the engine uses: drag per wet block and per m/s, lift per wet block of volume. */
    private static final double DRAG=1.7,LIFT=10.5;
    private static final long[] FULL=new long[64];
    static { Arrays.fill(FULL,-1L); }

    /** A piece of the world near a ship. */
    private static final class Section {
        long[] water;
        /** Whether the engine has it. Pieces without anything solid are kept from it. */
        boolean sent;
    }
    /** The engine's own calls, so that this class needs none of its internals. */
    public interface Engine {
        void add(int x,int y,int z,int[] data);
        void change(int x,int y,int z,int packed);
        void remove(int x,int y,int z);
    }
    private final Long2ObjectOpenHashMap<Section> sections=new Long2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<Hull> hulls=new Int2ObjectOpenHashMap<>();
    private final Map<ServerSubLevel,double[]> pushes=new IdentityHashMap<>();
    private final ArrayDeque<double[]> spare=new ArrayDeque<>();
    /** Counters for the command and for the trials. */
    public int kept,sent,passes,reused;

    // ------------------------------------------------------------ the world
    /** Takes the liquid out of a freshly read piece of the world. The engine gets the rest, if there is any. */
    public void addWorld(Engine engine,int x,int y,int z,int[] data) {
        long[] water=null;
        int wet=0;
        boolean solid=false;
        for(int i=0;i<4096;i++) {
            int packed=data[i];
            if(packed>>>16==0) continue;
            if(!Colliders.isLiquid(packed)) { solid=true; continue; }
            if(water==null) water=new long[64];
            water[i>>6]|=1L<<i;
            wet++;
            data[i]=0;
        }
        addWorld(engine,x,y,z,wet==4096?FULL:water,solid?data:null);
    }
    /** @param solid what the engine should collide with, or null when there is nothing */
    public void addWorld(Engine engine,int x,int y,int z,long[] water,int[] solid) {
        var section=new Section();
        section.water=water;
        section.sent=solid!=null || !Settings.lightTerrain();
        sections.put(SectionPos.asLong(x,y,z),section);
        if(section.sent) { sent++; engine.add(x,y,z,solid==null?new int[4096]:solid); } else kept++;
    }
    public static long[] full() { return FULL; }
    public void removeWorld(Engine engine,int x,int y,int z) {
        var section=sections.remove(SectionPos.asLong(x,y,z));
        if(section==null || section.sent) engine.remove(x,y,z);
    }
    public void changeWorld(Engine engine,int x,int y,int z,int packed) {
        var section=sections.get(SectionPos.asLong(x>>4,y>>4,z>>4));
        if(section==null) { engine.change(x,y,z,packed); return; }
        int at=(x&15)|(z&15)<<4|(y&15)<<8;
        boolean wet=Colliders.isLiquid(packed);
        if(wet!=(section.water!=null && (section.water[at>>6]>>>at&1)!=0)) {
            section.water=section.water==null?new long[64]:section.water==FULL?FULL.clone():section.water;
            section.water[at>>6]^=1L<<at;
        }
        if(wet) packed=0;
        if(!section.sent) {
            if(packed>>>16==0) return;
            section.sent=true;
            engine.add(x>>4,y>>4,z>>4,new int[4096]);
        }
        engine.change(x,y,z,packed);
    }

    // ------------------------------------------------------------ the ships
    /** Sable passes no owner when it only notes a piece that is not part of the body yet. */
    public void addHull(int body,int x,int y,int z,int[] data) { if(body>=0) hull(body).put(x,y,z,data); }
    public void changeHull(int body,int x,int y,int z,int packed) { hull(body).change(x,y,z,packed); }
    public void removeHull(int body) { hulls.remove(body); }
    private Hull hull(int body) { return hulls.computeIfAbsent(body,id->new Hull()); }
    public int blocks(ServerSubLevel ship) { var h=hulls.get(ship.getRuntimeId()); if(h==null) return 0; h.refresh(); return h.count; }

    // ------------------------------------------------------------ the push
    private long[][] near=new long[64][];
    private int minX,minY,minZ,sizeX,sizeY,sizeZ;
    private final Matrix3d turn=new Matrix3d();
    private final Vector3d v=new Vector3d(),w=new Vector3d(),force=new Vector3d(),torque=new Vector3d();

    /** Works out the push of the water on every ship, from where it is and how fast it goes at the start of the tick. */
    public void measure(PhysicsPipeline pipeline,Iterable<ServerSubLevel> ships,long tick,Predicate<ServerSubLevel> asleep,java.util.function.ToIntFunction<ServerSubLevel> pace) {
        spare.addAll(pushes.values());
        pushes.clear();
        for(var ship:ships) {
            if(ship.isRemoved() || asleep.test(ship)) continue;
            var hull=hulls.get(ship.getRuntimeId());
            var data=ship.getMassTracker();
            if(hull==null || data==null || data.getCenterOfMass()==null) continue;
            hull.refresh();
            if(hull.count==0) continue;
            wet(hull,ship,data.getCenterOfMass(),tick,pace.applyAsInt(ship));
            if(hull.dry) continue;
            pipeline.getLinearVelocity(ship,v);
            pipeline.getAngularVelocity(ship,w);
            double[] s=hull.wet;
            // Sum of -DRAG*volume*(v + w x r), and of its moment.
            double fx=-DRAG*(s[0]*v.x+w.y*s[3]-w.z*s[2]);
            double fy=-DRAG*(s[0]*v.y+w.z*s[1]-w.x*s[3])+LIFT*s[10];
            double fz=-DRAG*(s[0]*v.z+w.x*s[2]-w.y*s[1]);
            double xx=s[4],yy=s[5],zz=s[6],xy=s[7],xz=s[8],yz=s[9];
            double tx=-DRAG*(s[2]*v.z-s[3]*v.y+(yy+zz)*w.x-xy*w.y-xz*w.z)-LIFT*s[12];
            double ty=-DRAG*(s[3]*v.x-s[1]*v.z-xy*w.x+(xx+zz)*w.y-yz*w.z);
            double tz=-DRAG*(s[1]*v.y-s[2]*v.x-xz*w.x-yz*w.y+(xx+yy)*w.z)+LIFT*s[11];
            double sum=fx+fy+fz+tx+ty+tz;
            if(sum==0 || !Double.isFinite(sum)) continue;
            var push=spare.isEmpty()?new double[6]:spare.pop();
            push[0]=fx; push[1]=fy; push[2]=fz; push[3]=tx; push[4]=ty; push[5]=tz;
            pushes.put(ship,push);
        }
    }
    /** Gives each ship its share of that push for one step of the engine. */
    public void apply(PhysicsPipeline pipeline,double step) {
        for(var e:pushes.entrySet()) {
            var ship=e.getKey();
            if(ship.isRemoved()) continue;
            double[] p=e.getValue();
            var q=ship.logicalPose().orientation();
            q.transformInverse(force.set(p[0],p[1],p[2]).mul(step));
            q.transformInverse(torque.set(p[3],p[4],p[5]).mul(step));
            pipeline.applyLinearAndAngularImpulse(ship,force,torque,false);
        }
    }
    /** Push of this tick on one ship, for the trials: force and moment in the axes of the world. */
    public double[] pushOn(ServerSubLevel ship) { return pushes.get(ship); }

    private void wet(Hull h,ServerSubLevel ship,Vector3dc centre,long tick,int pace) {
        var pose=ship.logicalPose();
        var p=pose.position();
        var q=pose.orientation();
        long age=tick-h.madeAt;
        if(age>=0 && h.madeAt!=Long.MIN_VALUE) {
            double moved=Math.abs(p.x-h.atX)+Math.abs(p.y-h.atY)+Math.abs(p.z-h.atZ);
            double turned=1-Math.abs(q.x*h.turnX+q.y*h.turnY+q.z*h.turnZ+q.w*h.turnW);
            // Water that was dug away or poured shows up within a second even under a ship that lies still.
            if(age<pace && moved<.5 || age<20 && moved<.004 && turned<1e-7) { reused++; return; }
        }
        passes++;
        h.madeAt=tick;
        h.atX=p.x; h.atY=p.y; h.atZ=p.z; h.turnX=q.x; h.turnY=q.y; h.turnZ=q.z; h.turnW=q.w;
        double[] s=h.wet;
        Arrays.fill(s,0);
        h.dry=true;
        if(!gather(ship)) return;
        h.dry=false;
        q.get(turn);
        double ox=h.originX-centre.x(),oy=h.originY-centre.y(),oz=h.originZ-centre.z();
        var b=ship.getPlot().getBoundingBox();
        // Small bodies are felt at eight points per block instead of one.
        boolean small=b.maxX()-b.minX()+b.maxY()-b.minY()+b.maxZ()-b.minZ()<10;
        double half=small?.25:.5;
        int points=small?8:1;
        double m00=turn.m00,m01=turn.m01,m02=turn.m02,m10=turn.m10,m11=turn.m11,m12=turn.m12,m20=turn.m20,m21=turn.m21,m22=turn.m22;
        double s0=0,s1=0,s2=0,s3=0,s4=0,s5=0,s6=0,s7=0,s8=0,s9=0,s10=0,s11=0,s12=0;
        for(int i=0;i<h.count;i++) for(int k=0;k<points;k++) {
            double lx=h.x[i]+ox,ly=h.y[i]+oy,lz=h.z[i]+oz;
            if(small) { lx+=(k&1)*.5-.25; ly+=(k>>1&1)*.5-.25; lz+=(k>>2)*.5-.25; }
            double rx=m00*lx+m10*ly+m20*lz,ry=m01*lx+m11*ly+m21*lz,rz=m02*lx+m12*ly+m22*lz;
            double volume=share(p.x+rx-half,p.y+ry-half,p.z+rz-half,half*2);
            if(volume<=0) continue;
            s0+=volume; s1+=volume*rx; s2+=volume*ry; s3+=volume*rz;
            s4+=volume*rx*rx; s5+=volume*ry*ry; s6+=volume*rz*rz; s7+=volume*rx*ry; s8+=volume*rx*rz; s9+=volume*ry*rz;
            double lift=volume*h.lift[i];
            if(lift!=0) { s10+=lift; s11+=lift*rx; s12+=lift*rz; }
        }
        s[0]=s0; s[1]=s1; s[2]=s2; s[3]=s3; s[4]=s4; s[5]=s5; s[6]=s6; s[7]=s7; s[8]=s8; s[9]=s9; s[10]=s10; s[11]=s11; s[12]=s12;
        h.dry=s0<=0;
    }
    /** Volume of water in a cube that starts at this corner. It touches two blocks at most along each axis. */
    private double share(double x,double y,double z,double size) {
        int ix=(int)Math.floor(x),iy=(int)Math.floor(y),iz=(int)Math.floor(z);
        double ax=Math.min(size,ix+1-x),ay=Math.min(size,iy+1-y),az=Math.min(size,iz+1-z);
        double bx=size-ax,by=size-ay,bz=size-az;
        double out=0;
        // Most of a hull is either well under water or well above it.
        double low=(water(ix,iy,iz)?ax*az:0)+(bx>0 && water(ix+1,iy,iz)?bx*az:0)+(bz>0 && water(ix,iy,iz+1)?ax*bz:0)+(bx>0 && bz>0 && water(ix+1,iy,iz+1)?bx*bz:0);
        out+=low*ay;
        if(by>0) out+=by*((water(ix,iy+1,iz)?ax*az:0)+(bx>0 && water(ix+1,iy+1,iz)?bx*az:0)+(bz>0 && water(ix,iy+1,iz+1)?ax*bz:0)+(bx>0 && bz>0 && water(ix+1,iy+1,iz+1)?bx*bz:0));
        return out;
    }
    private boolean water(int x,int y,int z) {
        int sx=(x>>4)-minX,sy=(y>>4)-minY,sz=(z>>4)-minZ;
        if(sx<0 || sy<0 || sz<0 || sx>=sizeX || sy>=sizeY || sz>=sizeZ) return false;
        long[] bits=near[(sy*sizeZ+sz)*sizeX+sx];
        if(bits==null) return false;
        int at=(x&15)|(z&15)<<4|(y&15)<<8;
        return (bits[at>>6]>>>at&1)!=0;
    }
    /** Collects the water around one ship, so that the pass over its blocks looks nothing up. */
    private boolean gather(ServerSubLevel ship) {
        var b=ship.boundingBox();
        // The box is from the start of the tick. Three blocks cover what the ship may have moved since.
        minX=(int)Math.floor(b.minX()-3)>>4; minY=(int)Math.floor(b.minY()-3)>>4; minZ=(int)Math.floor(b.minZ()-3)>>4;
        sizeX=((int)Math.floor(b.maxX()+3)>>4)-minX+1; sizeY=((int)Math.floor(b.maxY()+3)>>4)-minY+1; sizeZ=((int)Math.floor(b.maxZ()+3)>>4)-minZ+1;
        long total=(long)sizeX*sizeY*sizeZ;
        if(total<=0 || total>32768) { sizeX=0; return false; }
        if(near.length<total) near=new long[(int)total*2][];
        boolean any=false;
        int i=0;
        for(int y=0;y<sizeY;y++) for(int z=0;z<sizeZ;z++) for(int x=0;x<sizeX;x++) {
            var section=sections.get(SectionPos.asLong(minX+x,minY+y,minZ+z));
            any|=(near[i++]=section==null?null:section.water)!=null;
        }
        return any;
    }
    public int worldSections() { return sections.size(); }
}
