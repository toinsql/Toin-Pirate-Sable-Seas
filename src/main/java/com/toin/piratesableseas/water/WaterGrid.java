package com.toin.piratesableseas.water;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Water that really moves, on top of the waves of the ocean. One cell is one block and one step is one tick. Water runs
 * downhill between neighbours and nothing is made or lost, so rings, wakes, echoes from a cliff and the calm behind an
 * island all come from the same few lines. Only tiles where something moves exist: a calm sea costs nothing.
 * Heights are blocks over the wave that is there anyway, speeds are blocks per tick. No Minecraft in here.
 */
public final class WaterGrid {
    public static final int SIZE=16;
    /** With one cell of the neighbours all around. */
    static final int W=SIZE+2,N=W*W;
    /** Blocks per tick squared. */
    static final float GRAVITY=.0245f;
    /** Deeper water than this moves like water of this depth. Sets the pace of the rings: about nine blocks per second. */
    public static final float DEEP=8;
    /** Most that this water rises or sinks. */
    public static final float MOST=7;
    private static final float FASTEST=.55f;
    /** Short waves run slower than long ones, which is what makes one blow into a train of rings. */
    private static final float SPREAD=.125f;
    private static final float SMOOTH=.07f,REST=.9975f;
    /** Slope from which a wave tumbles, loses strength and turns white. */
    /** Height of the rim around a crater, over what the hole itself held: whatever falls in takes room as well. */
    private static final double RIM=.5;
    private static final float BREAK=.42f;
    /** Nobody sees two centimetres. Tiles with less go to sleep, and don't wake their neighbours. */
    private static final float STILL=.02f,DUST=1e-18f;
    /** What every cell loses per tick, however low: small ripples end instead of fading for ever. */
    private static final float DRAIN=.0005f;

    /** Depth of the water in the cells of one tile, zero for land. False when the place isn't loaded. */
    @FunctionalInterface public interface Bed { boolean read(int tx,int tz,float[] depth); }

    static final class Tile {
        final int x,z;
        float[] h=new float[N],was=new float[N];
        final float[] u=new float[N],v=new float[N],soft=new float[N],foam=new float[N];
        /** Depth of the faces towards +x and +z, zero for a wall. */
        float[] deepX,deepZ;
        /** One where water gets through, zero at a wall and in the borders. */
        float[] openX,openZ,openWest,openNorth;
        /** Deep water all around: shares its faces with all others like it, which saves half the memory. */
        boolean plain;
        final float[] bed=new float[SIZE*SIZE];
        Tile west,east,north,south;
        int quiet;
        float peak;
        Tile(int x,int z) { this.x=x; this.z=z; }
    }

    private final Long2ObjectOpenHashMap<Tile> tiles=new Long2ObjectOpenHashMap<>();
    private final ArrayList<Tile> live=new ArrayList<>();
    private final Bed ground;
    private final float[] depth=new float[SIZE*SIZE];
    public int limit=700;
    /** Whether foam is worked out. Only whoever draws the sea needs it. */
    public boolean white=true;
    /** Highest and lowest that any cell stands now. */
    public float peak;
    private Tile last;
    /** Places without a drop of water, so that nobody measures the same beach every tick. Forgotten now and then. */
    private final LongOpenHashSet dry=new LongOpenHashSet();
    /** Tiles that something touched while {@link #away}: they come with {@link #serve}. */
    private final LongOpenHashSet wanted=new LongOpenHashSet();
    private int age;
    /** True while another thread works here, which must not read the ground. */
    public boolean away;
    private final float[] s1=new float[N],s2=new float[N],s3=new float[N],s4=new float[N];

    public WaterGrid(Bed ground) { this.ground=ground; }

    static long key(int tx,int tz) { return (long)tx<<32|tz&0xffffffffL; }
    static int at(int x,int z) { return ((z&15)+1)*W+(x&15)+1; }
    public boolean calm() { return live.isEmpty(); }
    public int size() { return live.size(); }
    public void clear() { tiles.clear(); live.clear(); dry.clear(); wanted.clear(); last=null; peak=0; }

    private Tile find(int tx,int tz) {
        var t=last;
        if(t!=null && t.x==tx && t.z==tz) return t;
        t=tiles.get(key(tx,tz));
        if(t!=null) last=t;
        return t;
    }
    private Tile wake(int tx,int tz) {
        var t=find(tx,tz);
        if(t!=null || live.size()>=limit) return t;
        long key=key(tx,tz);
        if(dry.contains(key)) return null;
        if(away) { wanted.add(key); return null; }
        if(!ground.read(tx,tz,depth)) return null;
        t=new Tile(tx,tz);
        boolean wet=false;
        for(int i=0;i<depth.length;i++) { t.bed[i]=Math.min(DEEP,depth[i]); wet|=depth[i]>0; }
        if(!wet) { dry.add(key); return null; }
        tiles.put(key,t);
        live.add(t);
        t.west=tiles.get(key(tx-1,tz)); t.east=tiles.get(key(tx+1,tz)); t.north=tiles.get(key(tx,tz-1)); t.south=tiles.get(key(tx,tz+1));
        if(t.west!=null) { t.west.east=t; faces(t.west); }
        if(t.east!=null) { t.east.west=t; faces(t.east); }
        if(t.north!=null) { t.north.south=t; faces(t.north); }
        if(t.south!=null) { t.south.north=t; faces(t.south); }
        faces(t);
        return t;
    }
    private static final float[] FAR=new float[N],FREE=new float[N];
    static { java.util.Arrays.fill(FAR,DEEP); for(int z=1;z<=SIZE;z++) for(int x=1;x<=SIZE;x++) FREE[z*W+x]=1; }
    private static boolean open(float[] bed,int from,int by,int count) {
        for(int k=0,i=from;k<count;k++,i+=by) if(bed[i]<DEEP) return false;
        return true;
    }
    /** A face is as deep as the shallower of its two cells. Over the edge of what exists the water stays as deep as here. */
    private void faces(Tile t) {
        boolean deep=open(t.bed,0,1,SIZE*SIZE) && (t.west==null || open(t.west.bed,SIZE-1,SIZE,SIZE)) && (t.east==null || open(t.east.bed,0,SIZE,SIZE))
                && (t.north==null || open(t.north.bed,SIZE*(SIZE-1),1,SIZE)) && (t.south==null || open(t.south.bed,0,1,SIZE));
        if(deep) {
            t.plain=true;
            t.deepX=t.deepZ=FAR; t.openX=t.openZ=t.openWest=t.openNorth=FREE;
            return;
        }
        if(t.plain || t.deepX==null) {
            t.plain=false;
            t.deepX=new float[N]; t.deepZ=new float[N]; t.openX=new float[N]; t.openZ=new float[N]; t.openWest=new float[N]; t.openNorth=new float[N];
        }
        for(int z=0;z<SIZE;z++) for(int x=0;x<SIZE;x++) {
            float d=t.bed[z*SIZE+x];
            float e=x<15?t.bed[z*SIZE+x+1]:t.east!=null?t.east.bed[z*SIZE]:d;
            float s=z<15?t.bed[z*SIZE+SIZE+x]:t.south!=null?t.south.bed[x]:d;
            int i=(z+1)*W+x+1;
            t.deepX[i]=Math.min(d,e);
            t.deepZ[i]=Math.min(d,s);
            t.openX[i]=t.deepX[i]>0?1:0;
            t.openZ[i]=t.deepZ[i]>0?1:0;
            float w=x>0?t.bed[z*SIZE+x-1]:t.west!=null?t.west.bed[z*SIZE+15]:d,n=z>0?t.bed[z*SIZE-SIZE+x]:t.north!=null?t.north.bed[240+x]:d;
            t.openWest[i]=Math.min(d,w)>0?1:0;
            t.openNorth[i]=Math.min(d,n)>0?1:0;
        }
    }
    private void drop(Tile t) {
        tiles.remove(key(t.x,t.z));
        if(t.west!=null) t.west.east=null;
        if(t.east!=null) t.east.west=null;
        if(t.north!=null) t.north.south=null;
        if(t.south!=null) t.south.north=null;
        if(last==t) last=null;
    }

    /** Lets the water move for one tick. */
    public void step() { serve(); advance(); }
    /** First half of a step: makes room where the water goes next. Reads the ground. */
    public void serve() {
        if(++age%200==0) dry.clear();
        if(!live.isEmpty()) look(live.get(age%live.size()));
        if(!wanted.isEmpty()) {
            for(long k:wanted.toLongArray()) wake((int)(k>>32),(int)k);
            wanted.clear();
        }
        spread();
    }
    /** One tile per tick has its ground read again: somebody may have built a wall there, or dug a canal. */
    private void look(Tile t) {
        if(!ground.read(t.x,t.z,depth)) return;
        boolean same=true;
        for(int i=0;i<depth.length && same;i++) same=t.bed[i]==Math.min(DEEP,depth[i]);
        if(same) return;
        for(int i=0;i<depth.length;i++) {
            t.bed[i]=Math.min(DEEP,depth[i]);
            if(depth[i]>0) continue;
            int c=at(i&15,i>>4);
            t.h[c]=t.was[c]=t.foam[c]=0;
        }
        faces(t);
        for(var n:new Tile[]{t.west,t.east,t.north,t.south}) if(n!=null) faces(n);
    }
    /** Second half: the water moves. Any thread, as long as nobody else is here. */
    public void advance() {
        if(live.isEmpty()) { peak=0; return; }
        for(int i=0,n=live.size();i<n;i++) edges(live.get(i));
        for(int i=0,n=live.size();i<n;i++) soften(live.get(i));
        for(int i=0,n=live.size();i<n;i++) run(live.get(i));
        for(int i=0,n=live.size();i<n;i++) fill(live.get(i));
        float top=0;
        for(int i=live.size()-1;i>=0;i--) {
            var t=live.get(i);
            top=Math.max(top,t.peak=most(t));
            t.quiet=t.peak<STILL?t.quiet+1:0;
            if(t.quiet<20) continue;
            drop(t);
            live.set(i,live.get(live.size()-1));
            live.remove(live.size()-1);
        }
        peak=top;
    }
    /** Water that moves close to an edge wakes the tile behind it. */
    private void spread() {
        for(int i=0,n=live.size();i<n;i++) {
            var t=live.get(i);
            if(t.peak<STILL) continue;
            if(t.west==null && busy(t,W+1,W)) wake(t.x-1,t.z);
            if(t.east==null && busy(t,W+SIZE,W)) wake(t.x+1,t.z);
            if(t.north==null && busy(t,W+1,1)) wake(t.x,t.z-1);
            if(t.south==null && busy(t,SIZE*W+1,1)) wake(t.x,t.z+1);
        }
    }
    private static boolean busy(Tile t,int from,int by) {
        for(int k=0,i=from;k<SIZE;k++,i+=by) if(Math.abs(t.h[i])>STILL) return true;
        return false;
    }
    /** Copies what the neighbours hold next to this tile. Where there is none, the sea out there is level. */
    private static void edges(Tile t) {
        var h=t.h;
        for(int k=1;k<=SIZE;k++) {
            h[k*W]=t.west!=null?t.west.h[k*W+SIZE]:0;
            h[k*W+SIZE+1]=t.east!=null?t.east.h[k*W+1]:0;
        }
        if(t.north!=null) System.arraycopy(t.north.h,SIZE*W+1,h,1,SIZE); else java.util.Arrays.fill(h,1,SIZE+1,0);
        if(t.south!=null) System.arraycopy(t.south.h,W+1,h,(SIZE+1)*W+1,SIZE); else java.util.Arrays.fill(h,(SIZE+1)*W+1,(SIZE+1)*W+1+SIZE,0);
    }
    // The loops below run over whole rows with the borders in them. What they leave in the borders is never read.
    // Neighbours come from shifted copies: only then does the compiler do many cells at once, ten times faster.
    private static float[] shift(float[] from,int by,float[] to) {
        System.arraycopy(from,Math.max(0,by),to,Math.max(0,-by),N-Math.abs(by));
        return to;
    }
    private void soften(Tile t) {
        float[] h=t.h,soft=t.soft,e=shift(h,1,s1),w=shift(h,-1,s2),s=shift(h,W,s3),n=shift(h,-W,s4);
        // A shore stands as high as the water in front of it, or every rock would hiss with ripples.
        float[] oe=t.openX,ow=t.openWest,os=t.openZ,on=t.openNorth;
        for(int i=W;i<N-W;i++) soft[i]=h[i]+SPREAD*((e[i]-h[i])*oe[i]+(w[i]-h[i])*ow[i]+(s[i]-h[i])*os[i]+(n[i]-h[i])*on[i]);
    }
    /** Speeds up the water by the slope between two cells. */
    private void run(Tile t) {
        float[] s=t.soft,u=t.u,v=t.v,ox=t.openX,oz=t.openZ,foam=t.foam,e=s1,b=s2,sx=s3,sz=s4;
        // The far side of the last column and row belongs to the neighbours, who are done softening.
        for(int k=1;k<=SIZE;k++) s[k*W+SIZE+1]=t.east!=null?t.east.soft[k*W+1]:0;
        if(t.south!=null) System.arraycopy(t.south.soft,W+1,s,(SIZE+1)*W+1,SIZE); else java.util.Arrays.fill(s,(SIZE+1)*W+1,(SIZE+1)*W+1+SIZE,0);
        shift(s,1,e);
        shift(s,W,b);
        for(int i=W;i<N-W;i++) sx[i]=(e[i]-s[i])*ox[i];
        for(int i=W;i<N-W;i++) sz[i]=(b[i]-s[i])*oz[i];
        for(int i=W;i<N-W;i++) u[i]=faster(u[i],sx[i])*ox[i];
        for(int i=W;i<N-W;i++) v[i]=faster(v[i],sz[i])*oz[i];
        // Tumbling fronts turn white.
        if(white) for(int i=W;i<N-W;i++) foam[i]=white(above(foam[i]*.975f-.008f),above(Math.abs(sx[i])+Math.abs(sz[i])-.13f)*1.7f);
        // Where the known water ends, waves leave instead of coming back.
        if(t.east==null) for(int k=1;k<=SIZE;k++) { int i=k*W+SIZE; u[i]=leave(t.h[i],t.deepX[i]); }
        if(t.south==null) for(int k=1;k<=SIZE;k++) { int i=SIZE*W+k; v[i]=leave(t.h[i],t.deepZ[i]); }
    }
    private static float faster(float speed,float slope) {
        float over=above(Math.abs(slope)-BREAK);
        // None faster than the water can follow in one tick. The last term keeps numbers from getting absurdly small.
        return clamp((speed-GRAVITY*slope)*REST/(1+over),FASTEST)+DUST-DUST;
    }
    // Written with absolutes: the compiler turns these into one instruction for many cells, and Math.max with a constant not.
    private static float above(float a) { return .5f*(a+Math.abs(a)); }
    private static float clamp(float a,float most) { return .5f*(Math.abs(a+most)-Math.abs(a-most)); }
    private static float white(float old,float now) { return 1-above(1-old-above(now-old)); }
    private static float leave(float h,float deep) { return deep>0?h*(float)Math.sqrt(GRAVITY/deep):0; }

    /** Moves the water, and finds out where it turns white. */
    private void fill(Tile t) {
        float[] h=t.h,out=t.was,u=t.u,v=t.v,dx=t.deepX,dz=t.deepZ,soft=t.soft,foam=t.foam,qx=s1,qz=s2,a=s3,b=s4;
        for(int k=1;k<=SIZE;k++) {
            int i=k*W;
            if(!t.plain) {
                dx[i]=t.west!=null?t.west.deepX[i+SIZE]:t.bed[(k-1)*SIZE];
                dz[k]=t.north!=null?t.north.deepZ[SIZE*W+k]:t.bed[k-1];
            }
            u[i]=t.west!=null?t.west.u[i+SIZE]:-leave(h[i+1],dx[i]);
            v[k]=t.north!=null?t.north.v[SIZE*W+k]:-leave(h[W+k],dz[k]);
        }
        shift(h,1,a);
        shift(h,W,b);
        for(int i=0;i<N-W;i++) qx[i]=flux(u[i],dx[i],h[i],a[i]);
        for(int i=0;i<N-W;i++) qz[i]=flux(v[i],dz[i],h[i],b[i]);
        shift(qx,-1,a);
        shift(qz,-W,b);
        for(int i=W;i<N-W;i++) out[i]=clamp(h[i]-clamp(h[i],DRAIN)+SMOOTH*(soft[i]-h[i])-qx[i]+a[i]-qz[i]+b[i],MOST)+DUST-DUST;
        // So does water that runs together quickly.
        if(white) for(int i=W;i<N-W;i++) foam[i]=white(foam[i],above(Math.abs(out[i]-h[i])-.12f)*2.5f);
        t.was=h;
        t.h=out;
    }
    /** Water over a face: as deep as it stands between the cells, taken from the side it comes from. */
    private static float flux(float speed,float deep,float a,float b) {
        return speed*(.15f*deep+above(.85f*deep+.5f*(a+b)))-.5f*Math.abs(speed)*(b-a);
    }
    private static float most(Tile t) {
        float top=0;
        var h=t.h;
        for(int z=1;z<=SIZE;z++) for(int i=z*W+1,end=i+SIZE;i<end;i++) top=Math.max(top,Math.abs(h[i]));
        return top;
    }

    /** Pours water into a cell, or takes it out. */
    public void add(int x,int z,float much) {
        var t=wake(x>>4,z>>4);
        if(t==null) return;
        int i=at(x,z);
        if(t.bed[(z&15)*SIZE+(x&15)]<=0) return;
        t.h[i]=Math.max(-MOST,Math.min(MOST,t.h[i]+much));
        t.peak=Math.max(t.peak,Math.abs(t.h[i]));
        t.quiet=0;
    }
    /** The same for something that keeps pressing: the higher the water already stands there, the more of it runs off at once. */
    public boolean press(int x,int z,float much,float most) {
        var t=wake(x>>4,z>>4);
        // Not there yet, but on its way: whoever presses may come back with it.
        if(t==null) return !away || !wanted.contains(key(x>>4,z>>4));
        float h=t.h[at(x,z)];
        if(h*much>0) much*=Math.max(0,1-Math.abs(h)/most);
        add(x,z,much);
        return true;
    }
    /** Pushes the water of a cell. */
    public void shove(int x,int z,float du,float dv) {
        var t=wake(x>>4,z>>4);
        if(t==null) return;
        int i=at(x,z);
        if(t.deepX[i]>0) t.u[i]=Math.max(-FASTEST,Math.min(FASTEST,t.u[i]+du));
        if(t.deepZ[i]>0) t.v[i]=Math.max(-FASTEST,Math.min(FASTEST,t.v[i]+dv));
        t.peak=Math.max(t.peak,STILL);
        t.quiet=0;
    }
    /** Water inside a hull or a body goes along with it. share from 0 to 1. */
    public void drag(int x,int z,float du,float dv,float share) {
        var t=find(x>>4,z>>4);
        if(t==null) return;
        int i=at(x,z);
        t.u[i]+=(du*t.openX[i]-t.u[i])*share;
        t.v[i]+=(dv*t.openZ[i]-t.v[i])*share;
    }
    public void whiten(int x,int z,float much) {
        var t=find(x>>4,z>>4);
        if(t!=null) { int i=at(x,z); t.foam[i]=Math.min(1,Math.max(t.foam[i],much)); }
    }

    /**
     * Something heavy hits the water: a crater, the water it held thrown up around it, and the push that sends that outwards.
     * @param depth of the crater, in blocks
     */
    public void splash(double x,double z,double radius,double depth) {
        double r=Math.max(1,radius);
        int far=(int)Math.ceil(r*2.4);
        int cx=(int)Math.floor(x),cz=(int)Math.floor(z);
        double kick=depth*Math.sqrt(GRAVITY/DEEP)*1.1;
        for(int dz=-far;dz<=far;dz++) for(int dx=-far;dx<=far;dx++) {
            double px=(cx+dx+.5-x)/r,pz=(cz+dz+.5-z)/r,q=px*px+pz*pz;
            if(q>5.8) continue;
            double fall=Math.exp(-q);
            press(cx+dx,cz+dz,(float)(depth*fall*(RIM*q-1+q)),6);
            // The faces lie half a cell further on.
            double fx=px+.5/r,fz=pz+.5/r;
            shove(cx+dx,cz+dz,(float)(kick*2*fx*Math.exp(-fx*fx-pz*pz)),(float)(kick*2*fz*Math.exp(-px*px-fz*fz)));
            if(depth>.35) whiten(cx+dx,cz+dz,(float)(Math.min(1,depth*.9)*fall));
        }
    }
    /** A wave that sets off in one direction, as wide as the radius, with the trough it was dug from behind it. */
    public void push(double x,double z,double dirX,double dirZ,double radius,double height) {
        double l=Math.hypot(dirX,dirZ);
        if(l<1e-6) return;
        dirX/=l; dirZ/=l;
        double r=Math.max(1.5,radius);
        int far=(int)Math.ceil(r*2.6);
        int cx=(int)Math.floor(x),cz=(int)Math.floor(z);
        double speed=height*Math.sqrt(GRAVITY/DEEP);
        for(int dz=-far;dz<=far;dz++) for(int dx=-far;dx<=far;dx++) {
            double px=(cx+dx+.5-x)/r,pz=(cz+dz+.5-z)/r,along=px*dirX+pz*dirZ,side=pz*dirX-px*dirZ;
            // Derivative of a hump along the way: front up, back down, nothing left over.
            double shape=along*2.33*Math.exp(-along*along*1.0)*Math.exp(-side*side*.55);
            if(Math.abs(shape)<.01) continue;
            add(cx+dx,cz+dz,(float)(height*shape));
            shove(cx+dx,cz+dz,(float)(speed*shape*dirX),(float)(speed*shape*dirZ));
        }
    }

    /** What the water does at one spot. */
    public static final class Spot {
        public double height,flowX,flowZ,rise,slopeX,slopeZ,foam;
    }
    /** Height between the last two steps, part from 0 to 1. Cells hold their value in their middle. */
    public double height(double x,double z,double part) {
        if(live.isEmpty()) return 0;
        x-=.5; z-=.5;
        int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        double a=x-bx,b=z-bz;
        var t=find(bx>>4,bz>>4);
        if(t!=null && (bx&15)<15 && (bz&15)<15) {
            int i=at(bx,bz);
            return mix(t.was,i,a,b)*(1-part)+mix(t.h,i,a,b)*part;
        }
        return (cell(bx,bz,part)*(1-a)+cell(bx+1,bz,part)*a)*(1-b)+(cell(bx,bz+1,part)*(1-a)+cell(bx+1,bz+1,part)*a)*b;
    }
    private static double mix(float[] f,int i,double a,double b) { return (f[i]*(1-a)+f[i+1]*a)*(1-b)+(f[i+W]*(1-a)+f[i+W+1]*a)*b; }
    private double cell(int x,int z,double part) {
        var t=find(x>>4,z>>4);
        if(t==null) return 0;
        int i=at(x,z);
        return t.was[i]*(1-part)+t.h[i]*part;
    }
    /** The most that any cell stands off its rest within these bounds, by whole tiles. */
    public float peak(double x0,double z0,double x1,double z1) {
        float top=0;
        int a=(int)Math.floor(x0)>>4,b=(int)Math.floor(x1)>>4,c=(int)Math.floor(z0)>>4,d=(int)Math.floor(z1)>>4;
        if((long)(b-a+1)*(d-c+1)>live.size()) { for(var t:live) if(t.x>=a && t.x<=b && t.z>=c && t.z<=d) top=Math.max(top,t.peak); }
        else for(int z=c;z<=d;z++) for(int x=a;x<=b;x++) { var t=find(x,z); if(t!=null) top=Math.max(top,t.peak); }
        return top;
    }
    public float foam(int x,int z) {
        if(live.isEmpty()) return 0;
        var t=find(x>>4,z>>4);
        return t==null?0:t.foam[at(x,z)];
    }
    /** Everything at one spot after the last step. False when the water there is calm. Speeds are blocks per tick. */
    public boolean sample(double x,double z,Spot out) {
        out.height=out.flowX=out.flowZ=out.rise=out.slopeX=out.slopeZ=out.foam=0;
        if(live.isEmpty()) return false;
        double gx=x-.5,gz=z-.5;
        int bx=(int)Math.floor(gx),bz=(int)Math.floor(gz);
        double a=gx-bx,b=gz-bz;
        double sum=0;
        double h0=0,h1=0,h2=0,h3=0;
        for(int k=0;k<4;k++) {
            int cx=bx+(k&1),cz=bz+(k>>1);
            var t=find(cx>>4,cz>>4);
            if(t==null) continue;
            int i=at(cx,cz);
            double w=((k&1)==0?1-a:a)*(k>>1==0?1-b:b);
            double now=t.h[i];
            if(k==0) h0=now; else if(k==1) h1=now; else if(k==2) h2=now; else h3=now;
            out.rise+=w*(t.h[i]-t.was[i]);
            out.flowX+=w*.5*(t.u[i]+t.u[i-1]);
            out.flowZ+=w*.5*(t.v[i]+t.v[i-W]);
            out.foam+=w*t.foam[i];
            sum+=w;
        }
        if(sum==0) return false;
        out.height=(h0*(1-a)+h1*a)*(1-b)+(h2*(1-a)+h3*a)*b;
        out.slopeX=(h1-h0)*(1-b)+(h3-h2)*b;
        out.slopeZ=(h2-h0)*(1-a)+(h3-h1)*a;
        return true;
    }

    /** Picks places where the water tumbles right now, a few per tile, around one spot. */
    @FunctionalInterface public interface Crest { void at(double x,double z,double height,double slopeX,double slopeZ,double flowX,double flowZ,double steep); }
    public void crests(double px,double pz,double far,java.util.function.IntUnaryOperator dice,Crest out) {
        for(int k=0,n=live.size();k<n;k++) {
            var t=live.get(k);
            if(t.peak<.3f || Math.abs(t.x*SIZE+8-px)>far || Math.abs(t.z*SIZE+8-pz)>far) continue;
            for(int q=0;q<14;q++) {
                int x=dice.applyAsInt(SIZE),z=dice.applyAsInt(SIZE),i=(z+1)*W+x+1;
                if(t.foam[i]<.5f) continue;
                double sx=.5*(t.h[i+1]-t.h[i-1]),sz=.5*(t.h[i+W]-t.h[i-W]),steep=Math.sqrt(sx*sx+sz*sz);
                double jump=Math.abs(t.h[i]-t.was[i]);
                if(steep>.38 || jump>.28) out.at(t.x*SIZE+x+.5,t.z*SIZE+z+.5,t.h[i],sx,sz,t.u[i],t.v[i],Math.max(steep,jump*2));
            }
        }
    }
    /** Visits every cell that looks different: white, or lifted so far that light shines through. */
    @FunctionalInterface public interface Paint { void cell(int x,int z,float foam,float glow); }
    public void foam(Paint out,int x0,int z0,int x1,int z1) {
        for(int k=0,n=live.size();k<n;k++) {
            var t=live.get(k);
            if(t.x*SIZE>x1 || t.z*SIZE>z1 || t.x*SIZE+SIZE<=x0 || t.z*SIZE+SIZE<=z0) continue;
            for(int z=0;z<SIZE;z++) for(int x=0,i=(z+1)*W+1;x<SIZE;x++,i++) {
                float glow=Math.min(.55f,(t.h[i]-.12f)*.42f);
                if(t.foam[i]>.04f || glow>.02f) out.cell(t.x*SIZE+x,t.z*SIZE+z,t.foam[i],Math.max(0,glow));
            }
        }
    }
    /** Sum of all heights: nothing may be made or lost inside. */
    double volume() {
        double sum=0;
        for(var t:live) for(int z=1;z<=SIZE;z++) for(int x=1;x<=SIZE;x++) sum+=t.h[z*W+x];
        return sum;
    }
    List<Tile> tiles() { return live; }
}
