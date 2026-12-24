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
    private static final Map<Level,List<Swell>> ALL=new ConcurrentHashMap<>();
    private static volatile boolean some;
    private SeaSwell() {}

    public static void add(Level level,Swell s) {
        var list=ALL.computeIfAbsent(level,l->new CopyOnWriteArrayList<>());
        list.removeIf(o->o.id==s.id || level.getGameTime()-o.start>o.life);
        list.add(s);
        some=true;
    }
    public static void remove(Level level,int id) { var l=ALL.get(level); if(l!=null) l.removeIf(o->o.id==id); }
    public static List<Swell> in(Level level) { var l=ALL.get(level); return l==null?List.of():l; }
    public static void forget(Level level) { ALL.remove(level); some=!ALL.isEmpty(); }
    /** Extra height there. */
    public static double height(Level level,double x,double z,double tick) {
        if(!some || level==null) return 0;
        var list=ALL.get(level);
        if(list==null) return 0;
        double h=0;
        for(var s:list) h+=s.at(x,z,tick);
        return h;
    }
    /** The wave sample with the swell on top: height, slope and the push of a slope that moves. */
    static GerstnerOcean.WaveSample lift(GerstnerOcean.WaveSample w,Level level,double x,double z,double tick,double factor) {
        if(!some || level==null) return w;
        double h=height(level,x,z,tick);
        double e=1.5,gx=(height(level,x+e,z,tick)-height(level,x-e,z,tick))/(2*e),gz=(height(level,x,z+e,tick)-height(level,x,z-e,tick))/(2*e);
        if(h==0 && gx==0 && gz==0) return w;
        double f=Math.max(0,Math.min(1,factor)),up=(height(level,x,z,tick+1)-h)*20*f;
        var n=w.normal();
        double sx=-n.x()/Math.max(.05,n.y())+gx*f,sz=-n.z()/Math.max(.05,n.y())+gz*f,l=Math.sqrt(sx*sx+sz*sz+1);
        var v=w.velocity();
        // Water on a rising front also moves away from the crest.
        double g=Math.sqrt(gx*gx+gz*gz),k=g<1e-4?0:Math.min(6,Math.abs(up))*.35/g;
        return new GerstnerOcean.WaveSample(w.displacedX(),w.displacedY()+h*f,w.displacedZ(),new WaveVec3(-sx/l,1/l,-sz/l),w.tangent(),w.binormal(),
                new WaveVec3(v.x()-gx*k*Math.signum(up),v.y()+up,v.z()-gz*k*Math.signum(up)),w.jacobian(),w.foamFactor());
    }
}
