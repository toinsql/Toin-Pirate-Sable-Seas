package com.toin.piratesableseas.ocean;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.level.Level;

/**
 * Bumps, holes and walls that creatures and events add on top of the waves. Everything that asks for the height of the
 * sea gets them: swimmers, boats, ships and the drawn surface. With none around it costs one volatile read.
 */
public final class SeaSwell {
    public enum Shape {
        /** A hill of water, or a dent when the height is negative. */ BULGE,
        /** The hole in the middle of a whirlpool. */ FUNNEL,
        /** A wave that travels along (dx,dz), in blocks per tick, steeper in front. width is its half length, side its half breadth. */ WALL
    }
    public record Swell(int id,Shape shape,double x,double z,double dx,double dz,double height,double width,double side,long start,int life) {
        public boolean wall() { return shape==Shape.WALL && height>TALL; }
        /** Its speed, in blocks per tick. */
        public double pace() { return Math.sqrt(dx*dx+dz*dz); }
        /** Blocks that a place lies ahead of the crest. Negative once it went by. */
        public double ahead(double px,double pz,double tick) { double v=pace(); return ((px-x)*dx+(pz-z)*dz)/v-v*Math.max(0,tick-start); }
        /** How far to the side of its middle a place lies, in half breadths. */
        public double aside(double px,double pz) { return Math.abs((pz-z)*dx-(px-x)*dz)/pace()/side; }
        /** Share of itself that it leaves to the wave of a beach landing at this place at that moment. */
        double landfall(double px,double pz,double arrival,double now) {
            if(!wall()) return 0;
            double hit=ahead(px,pz,start)/pace(),b=aside(px,pz);
            // Behind the place where it rose, or farther than it gets.
            if(hit<30 || hit>life || b>1.4) return 0;
            double late=(arrival-start-hit)/190;
            // Most waves of a beach land long before or after: nothing to work out.
            if(late*late>7) return 0;
            double b2=b*b,t=now-start;
            double shown=Math.min(1,Math.max(0,t)/120)*Math.min(1,Math.max(0,life+400-t)/200);
            return height/15*shown*Math.exp(-late*late)*Math.exp(-b2*b2*2);
        }
        /** Height it adds at a place, before the shore calms it. */
        public double at(double px,double pz,double tick) {
            double t=tick-start;
            if(t<=0 || t>=life) return 0;
            double grow=Math.min(1,Math.min(t/Math.min(50,life*.25),(life-t)/Math.min(60,life*.3)));
            grow=grow*grow*(3-2*grow);
            double cx=x+dx*t,cz=z+dz*t,ox=px-cx,oz=pz-cz;
            switch(shape) {
                case WALL -> {
                    double v=Math.sqrt(dx*dx+dz*dz);
                    if(v<1e-6) return 0;
                    double along=(ox*dx+oz*dz)/v,across=(oz*dx-ox*dz)/v;
                    // The front is twice as steep as the back.
                    double a=along>0?along/(width*.55):along/(width*1.25),b=across/side;
                    if(Math.abs(a)>3 || Math.abs(b)>1.4) return 0;
                    double b2=b*b;
                    return height*grow*Math.exp(-a*a)*Math.exp(-b2*b2*2);
                }
                case FUNNEL -> {
                    double q=(ox*ox+oz*oz)/(width*width);
                    if(q>12) return 0;
                    // Falls towards the middle, with a low lip around it.
                    return grow*(-height/Math.pow(1+q*2.2,1.5)+height*.10*Math.exp(-(q-2.4)*(q-2.4)))*(q<9?1:(12-q)/3);
                }
                default -> {
                    double q=(ox*ox+oz*oz)/(width*width);
                    return q>6?0:height*grow*Math.exp(-q);
                }
            }
        }
    }
    /** The most that any of them lifts the sea right now. The usual reach over sea level goes up by this. */
    public static double peak(Level level) { return walls(level,com.toin.piratesableseas.water.LiveWater.peak(level)); }
    /** The same around one place: water that a giant heaves up far away is no reason to look higher here. */
    public static double peak(Level level,double x0,double z0,double x1,double z1) { return walls(level,com.toin.piratesableseas.water.LiveWater.peak(level,x0,z0,x1,z1)); }
    /** Whether any of these waves is about in this world, however far away. */
    public static boolean active(Level level) { var list=some?ALL.get(level):null; return list!=null && !list.isEmpty(); }
    /** Only the tall walls, without the water that moves by itself. */
    public static double wall(Level level) { return walls(level,0); }
    private static double walls(Level level,double top) {
        if(!some || level==null) return top;
        var list=ALL.get(level);
        if(list==null) return top;
        long now=level.getGameTime();
        for(var s:list) if(s.shape!=Shape.FUNNEL && now<s.start+s.life) top+=Math.max(0,s.height);
        return top;
    }
    /** Whether a tall wall is about. While there is none the beaches need not ask where they are. */
    public static boolean walls(Level level) {
        if(!some || level==null) return false;
        var list=ALL.get(level);
        if(list!=null) for(var s:list) if(s.wall()) return true;
        return false;
    }
    /**
     * How much taller the wave of a beach is that lands there at some moment because of a wall that lands with it: 0 for no change.
     * The wall itself dies over the shoal, as every other wave out of the open sea. What it carried goes on in the breakers.
     */
    public static double landfall(Level level,double x,double z,double arrival,double now) {
        if(!some || level==null) return 0;
        var list=ALL.get(level);
        if(list==null) return 0;
        double most=0;
        for(var s:list) most=Math.max(most,s.landfall(x,z,arrival,now));
        return most;
    }
    private static final Map<Level,List<Swell>> ALL=new ConcurrentHashMap<>();
    private static volatile boolean some;
    /** Walls this tall wake up the beaches they reach. */
    private static final double TALL=5;
    private SeaSwell() {}

    public static void add(Level level,Swell s) {
        var list=ALL.computeIfAbsent(level,l->new CopyOnWriteArrayList<>());
        // A wall outlives its water for a while: the breakers it raised are still coming in.
        list.removeIf(o->o.id==s.id || level.getGameTime()-o.start>o.life+(o.wall()?400:0));
        list.add(s);
        some=true;
    }
    public static void remove(Level level,int id) { var l=ALL.get(level); if(l!=null) l.removeIf(o->o.id==id); }
    public static List<Swell> in(Level level) { var l=ALL.get(level); return l==null?List.of():l; }
    public static void forget(Level level) { ALL.remove(level); some=!ALL.isEmpty(); }
    /** Extra height there. */
    public static double height(Level level,double x,double z,double tick) {
        // The water that moves by itself lies on top of all of them.
        return swell(level,x,z,tick)+com.toin.piratesableseas.water.LiveWater.height(level,x,z,tick);
    }
    private static double swell(Level level,double x,double z,double tick) {
        if(!some || level==null) return 0;
        var list=ALL.get(level);
        if(list==null) return 0;
        double h=0;
        for(var s:list) h+=s.at(x,z,tick);
        return h;
    }
    /** The same for the water that moves by itself. Its flow is real: it takes along whatever swims. */
    private static GerstnerOcean.WaveSample live(GerstnerOcean.WaveSample w,Level level,double x,double z) {
        var s=new com.toin.piratesableseas.water.WaterGrid.Spot();
        if(!com.toin.piratesableseas.water.LiveWater.sample(level,x,z,s)) return w;
        var n=w.normal();
        var v=w.velocity();
        double sx=-n.x()/Math.max(.05,n.y())+s.slopeX,sz=-n.z()/Math.max(.05,n.y())+s.slopeZ,l=Math.sqrt(sx*sx+sz*sz+1);
        return new GerstnerOcean.WaveSample(w.displacedX(),w.displacedY()+s.height,w.displacedZ(),new WaveVec3(-sx/l,1/l,-sz/l),w.tangent(),w.binormal(),
                new WaveVec3(v.x()+s.flowX*20,v.y()+s.rise*20,v.z()+s.flowZ*20),w.jacobian(),w.foamFactor());
    }
    /** The wave sample with the swell on top: height, slope and the push of a slope that moves. */
    static GerstnerOcean.WaveSample lift(GerstnerOcean.WaveSample w,Level level,double x,double z,double tick,double factor) {
        var live=com.toin.piratesableseas.water.LiveWater.moving(level);
        if(level==null || !some && live==null) return w;
        if(live!=null) w=live(w,level,x,z);
        if(!some) return w;
        double h=swell(level,x,z,tick);
        double e=1.5,gx=(swell(level,x+e,z,tick)-swell(level,x-e,z,tick))/(2*e),gz=(swell(level,x,z+e,tick)-swell(level,x,z-e,tick))/(2*e);
        if(h==0 && gx==0 && gz==0) return w;
        double f=Math.max(0,Math.min(1,factor)),up=(swell(level,x,z,tick+1)-h)*20*f;
        var n=w.normal();
        double sx=-n.x()/Math.max(.05,n.y())+gx*f,sz=-n.z()/Math.max(.05,n.y())+gz*f,l=Math.sqrt(sx*sx+sz*sz+1);
        var v=w.velocity();
        // Water on a rising front also moves away from the crest.
        double g=Math.sqrt(gx*gx+gz*gz),k=g<1e-4?0:Math.min(6,Math.abs(up))*.35/g;
        return new GerstnerOcean.WaveSample(w.displacedX(),w.displacedY()+h*f,w.displacedZ(),new WaveVec3(-sx/l,1/l,-sz/l),w.tangent(),w.binormal(),
                new WaveVec3(v.x()-gx*k*Math.signum(up),v.y()+up,v.z()-gz*k*Math.signum(up)),w.jacobian(),w.foamFactor());
    }
}
