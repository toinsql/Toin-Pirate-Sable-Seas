package com.toin.piratesableseas.hull;

import java.util.List;

/** Length in blocks, time in seconds, mass in Sable units. */
public final class Hydrostatics {
    public static final double WATER=1.0, LAVA=1.6;
    public record Cell(double x,double y,double z,double dx,double dy,double dz,
                       boolean exterior,boolean refractory,int faces) {
        public double volume(){return dx*dy*dz;}
    }
    public record Trim(double draft,double freeboard,double gm,double reserve,double list,double pitch,boolean floats) {}
    private Hydrostatics(){}

    // CDF of a sum of three uniforms: exact volume cut by a horizontal plane in a rotated cuboid.
    public static double fraction(double depth,double a,double b,double c) {
        if(!Double.isFinite(depth))return 0;
        if(b>a){double t=a;a=b;b=t;}
        if(c>b){double t=b;b=c;c=t;}
        if(b>a){double t=a;a=b;b=t;}
        double h=depth+(a+b+c)*.5;
        if(h<=0)return 0;
        if(h>=a+b+c)return 1;
        if(c<1e-6){
            if(b<1e-6)return Math.clamp(.5+depth/a,0,1);
            h=depth+(a+b)*.5;
            return Math.clamp((sq(h)-sq(h-a)-sq(h-b)+sq(h-a-b))/(2*a*b),0,1);
        }
        return Math.clamp((cube(h)-cube(h-a)-cube(h-b)-cube(h-c)+cube(h-a-b)+cube(h-b-c)
                +cube(h-a-c)-cube(h-a-b-c))/(6*a*b*c),0,1);
    }
    private static double sq(double x){return x>0?x*x:0;}
    private static double cube(double x){return x>0?x*x*x:0;}
    /** One force element of the hull. Volume, centre and spread match the cells it replaces. */
    public static final class Brick {
        public double x,y,z,dx,dy,dz,volume;
        /** Part of the volume filled by blocks rather than air. */
        public double solid;
        /** Wetted skin per axis. */
        public double ax,ay,az;
        /** Outer cells that lava can destroy. */
        public final List<Cell> cold=new java.util.ArrayList<>();
    }
    /** Groups cells into the smallest cubes that keep the per-tick work bounded for any hull size. */
    public static List<Brick> bricks(List<Cell> cells,int limit){return bricks(cells,List.of(),limit);}
    public static List<Brick> bricks(List<Cell> cells,List<Double> solid,int limit){
        for(int size=1;;size++){
            var blocks=new java.util.HashMap<Long,Brick>();
            int index=0;
            for(var c:cells){
                double filled=index<solid.size()?solid.get(index):0;index++;
                long key=net.minecraft.core.BlockPos.asLong(Math.floorDiv((int)Math.floor(c.x),size),
                        Math.floorDiv((int)Math.floor(c.y),size),Math.floorDiv((int)Math.floor(c.z),size));
                if(blocks.size()>limit)break;
                var b=blocks.computeIfAbsent(key,k->new Brick());
                double v=c.volume();
                b.solid+=filled;
                b.volume+=v;b.x+=v*c.x;b.y+=v*c.y;b.z+=v*c.z;
                if(!c.exterior)continue;
                b.ax+=Integer.bitCount(c.faces&48)*c.dy*c.dz;
                b.ay+=Integer.bitCount(c.faces&3)*c.dx*c.dz;
                b.az+=Integer.bitCount(c.faces&12)*c.dx*c.dy;
                if(!c.refractory)b.cold.add(c);
            }
            if(blocks.size()>limit && size<32)continue;
            for(var b:blocks.values()){b.x/=b.volume;b.y/=b.volume;b.z/=b.volume;}
            for(var c:cells){
                var b=blocks.get(net.minecraft.core.BlockPos.asLong(Math.floorDiv((int)Math.floor(c.x),size),
                        Math.floorDiv((int)Math.floor(c.y),size),Math.floorDiv((int)Math.floor(c.z),size)));
                if(b==null)continue;
                double v=c.volume()/b.volume;
                b.dx+=v*(12*(c.x-b.x)*(c.x-b.x)+c.dx*c.dx);
                b.dy+=v*(12*(c.y-b.y)*(c.y-b.y)+c.dy*c.dy);
                b.dz+=v*(12*(c.z-b.z)*(c.z-b.z)+c.dz*c.dz);
            }
            for(var b:blocks.values()){
                b.dx=Math.min(size,Math.sqrt(b.dx));b.dy=Math.min(size,Math.sqrt(b.dy));b.dz=Math.min(size,Math.sqrt(b.dz));
            }
            return List.copyOf(blocks.values());
        }
    }
    /** The hull proper: from the keel to the top of its highest wide layer. Masts, sails and small cabins do not count. */
    public record Body(double keel,double deck,double volume) {}
    public static Body body(List<Cell> cells){
        double low=Double.POSITIVE_INFINITY,high=Double.NEGATIVE_INFINITY;
        for(var c:cells){low=Math.min(low,c.y-c.dy/2);high=Math.max(high,c.y+c.dy/2);}
        if(cells.isEmpty())return new Body(0,0,0);
        int base=(int)Math.floor(low+1e-6);
        var layers=new double[Math.max(1,(int)Math.ceil(high-1e-6)-base)];
        double most=0;
        for(var c:cells){
            int i=Math.clamp((int)Math.floor(c.y)-base,0,layers.length-1);
            most=Math.max(most,layers[i]+=c.volume());
        }
        int deck=layers.length-1;
        while(deck>0 && layers[deck]<most*.5)deck--;
        double volume=0;
        for(int i=0;i<=deck;i++)volume+=layers[i];
        return new Body(low,Math.min(high,base+deck+1),volume);
    }
    /** Share of the hull that a wooden ship keeps under water at most. The ready-made ships sit right below it. */
    public static final double LADEN=.6;
    /**
     * How much stronger the water holds up a hull that is heavier than wood. Only a part of the weight beyond LADEN
     * counts. Past one and a half times the water it displaces a hull is on its own again, so solid rock still sinks.
     */
    public static double ease(double mass,double volume,double assist){
        double load=mass/volume;
        if(!(load>LADEN) || !(assist>0))return 1;
        double fade=Math.clamp((2-load)/.6,0,1);
        return load/(LADEN+(1-assist*fade)*(load-LADEN));
    }
    /** Lever that a top-heavy hull is short of, in blocks. No more than hidden ballast could give it. */
    public static double ballast(double gm,double beam,double assist){
        return assist*Math.clamp(.07*beam-gm,0,.45*beam);
    }
    /** Blocks never displace less than the volume the physics data gives them, so trim and rails cannot sink a hull. */
    static Cell atLeast(Cell c,double volume){
        double dx=c.dx,dy=c.dy,dz=c.dz;
        for(int i=0;i<4 && dx*dy*dz<volume-1e-6;i++){
            int free=(dx<1?1:0)+(dy<1?1:0)+(dz<1?1:0);
            if(free==0)break;
            double k=Math.pow(volume/(dx*dy*dz),1./free);
            if(dx<1)dx=Math.min(1,dx*k);
            if(dy<1)dy=Math.min(1,dy*k);
            if(dz<1)dz=Math.min(1,dz*k);
        }
        return new Cell(c.x,c.y,c.z,dx,dy,dz,c.exterior,c.refractory,c.faces);
    }
    /**
     * Acceleration the water gives a body that it carries. It depends on the water, never on the body's mass. Past the
     * pace of the flow it holds back a little, or a raft that waves nudge would outrun the current, and a ship under
     * way is soon free of it.
     */
    public static double carry(double along,double flow){
        if(flow<=0)return 0;
        double gap=flow-along;
        return gap>=0?CARRY*Math.min(gap,flow):.15*gap*Math.exp(-gap*gap/(flow*flow));
    }
    public static final double CARRY=.6;
    /**
     * The physics engine slows every block inside a water block against still water, by this much per second for each
     * cubic metre of overlap, over the body's mass. A current must be added back at the same rate or large hulls never
     * drift. The engine's sea is flat, so a hull on a crest hardly touches it.
     */
    public static final double ENGINE_DRAG=1.7;
    public static double resistance(double speed,double wet,double area,double length,double entry,double density){
        double fn=Math.abs(speed)/Math.sqrt(9.81*Math.max(1,length));
        double wave=.014*Math.min(2,Math.pow(fn/.42,4));
        return -.5*density*speed*Math.abs(speed)*((.012+wave)*wet+(.25+.65*entry)*area);
    }
    /** Four blocks of cutwater give the whole edge. More of them only reach higher. */
    public static double sharpness(int blades){return Math.clamp(blades/4.,0,1);}
    /** Share of the resistance ahead that is left behind such an edge. */
    public static double parted(double sharp){return 1-.3*Math.clamp(sharp,0,1);}
    public static double thrust(double rpm,double inflow,double immersion,double density) {
        if(rpm==0 || !Double.isFinite(rpm))return 0;
        double n=Math.min(256,Math.abs(rpm))/60;
        double advance=Math.signum(rpm)*inflow/(n*1.8);
        return Math.signum(rpm)*density*n*n*12*Math.clamp(1-advance*.5,0,1.2)*Math.clamp(immersion,0,1);
    }
    // Static diagnostic only. Solve immersion first, then linearize moments about the waterplane centroid.
    public static Trim project(List<Cell> cells,double mass,double gx,double gy,double gz,double rho,double rim,boolean longZ){
        double bottom=Double.POSITIVE_INFINITY,top=Double.NEGATIVE_INFINITY,capacity=0,safe=0;
        for(var c:cells){
            bottom=Math.min(bottom,c.y-c.dy/2);top=Math.max(top,c.y+c.dy/2);
            capacity+=c.volume();
            safe+=c.volume()*Math.clamp(.5+(rim-c.y)/c.dy,0,1);
        }
        if(cells.isEmpty() || mass<=0 || rho<=0 || mass>=capacity*rho)
            return new Trim(0,0,0,safe*rho-mass,0,0,false);
        double lo=bottom,hi=top;
        for(int i=0;i<30;i++){
            double y=(lo+hi)*.5,total=0;
            for(var c:cells) total+=c.volume()*Math.clamp(.5+(y-c.y)/c.dy,0,1);
            if(total*rho<mass)lo=y;else hi=y;
        }
        double v=0,bx=0,by=0,bz=0,area=0,ax=0,az=0,ix=0,iz=0;
        for(var c:cells){
            double h=Math.clamp(lo-c.y+c.dy*.5,0,c.dy),dv=h*c.dx*c.dz;
            double x=c.x-gx,z=c.z-gz;
            v+=dv; bx+=dv*x; bz+=dv*z; by+=dv*(c.y-gy+(h-c.dy)*.5);
            if(h>0 && h<c.dy){
                double a=c.dx*c.dz;
                area+=a; ax+=a*x;az+=a*z;
                ix+=a*(x*x+c.dx*c.dx/12);iz+=a*(z*z+c.dz*c.dz/12);
            }
        }
        if(v<=0 || area==0)return new Trim(lo-bottom,rim-lo,0,safe*rho-mass,0,0,false);
        double mx=(by+ix-ax*ax/area)/v,mz=(by+iz-az*az/area)/v;
        double roll=longZ?mx:mz,pitch=longZ?mz:mx;
        double heel=roll>0?Math.toDegrees(Math.atan2(longZ?-bx:-bz,v*roll)):0;
        double trim=pitch>0?Math.toDegrees(Math.atan2(longZ?-bz:-bx,v*pitch)):0;
        return new Trim(lo-bottom,rim-lo,roll,safe*rho-mass,heel,trim,lo<rim);
    }
}
