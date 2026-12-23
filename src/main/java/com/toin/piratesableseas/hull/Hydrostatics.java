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
    /** Merge complete 2x2x2 groups of enclosed unit cells. Skin, partial shapes and loose cells keep full detail. */
    public static List<Cell> group(List<Cell> cells){
        var blocks=new java.util.HashMap<List<Integer>,List<Cell>>();
        var result=new java.util.ArrayList<Cell>();
        for(var c:cells){
            if(c.exterior || c.faces!=0 || c.dx!=1 || c.dy!=1 || c.dz!=1)result.add(c);
            else blocks.computeIfAbsent(List.of(Math.floorDiv((int)Math.floor(c.x),2),Math.floorDiv((int)Math.floor(c.y),2),
                    Math.floorDiv((int)Math.floor(c.z),2)),k->new java.util.ArrayList<>()).add(c);
        }
        blocks.forEach((k,part)->{
            if(part.size()<8)result.addAll(part);
            else result.add(new Cell(k.get(0)*2+1,k.get(1)*2+1,k.get(2)*2+1,2,2,2,false,false,0));
        });
        return result;
    }
    public static double resistance(double speed,double wet,double area,double length,double entry,double density){
        double fn=Math.abs(speed)/Math.sqrt(9.81*Math.max(1,length));
        double wave=.014*Math.min(2,Math.pow(fn/.42,4));
        return -.5*density*speed*Math.abs(speed)*((.012+wave)*wet+(.25+.65*entry)*area);
    }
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
