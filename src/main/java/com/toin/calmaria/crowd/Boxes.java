package com.toin.calmaria.crowd;

import org.joml.Quaterniondc;
import org.joml.Vector3dc;

/**
 * A quick look at two turned boxes. Every creature on or beside a ship is checked against each block around it, up to ten
 * times a tick, and nearly all of those blocks do not touch it. This answers most of them for a fraction of the price.
 */
public final class Boxes {
    /** Closer than this counts as touching, so that the full check has the last word. */
    private static final double SLACK=1e-6;
    /** For the bench. */
    public static long asked,spared;

    /** True only when some face of one of the two boxes lies clear between them. */
    public static boolean apart(Vector3dc a,Vector3dc sizeA,Quaterniondc turnA,Vector3dc b,Vector3dc sizeB,Quaterniondc turnB) {
        asked++;
        double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
        double ax=sizeA.x()*.5,ay=sizeA.y()*.5,az=sizeA.z()*.5,bx=sizeB.x()*.5,by=sizeB.y()*.5,bz=sizeB.z()*.5;
        double reach=Math.sqrt(ax*ax+ay*ay+az*az)+Math.sqrt(bx*bx+by*by+bz*bz)+SLACK;
        if(dx*dx+dy*dy+dz*dz>reach*reach) { spared++; return true; }

        double x=turnA.x(),y=turnA.y(),z=turnA.z(),w=turnA.w();
        double a0=1-2*(y*y+z*z),a1=2*(x*y+z*w),a2=2*(x*z-y*w);
        double a3=2*(x*y-z*w),a4=1-2*(x*x+z*z),a5=2*(y*z+x*w);
        double a6=2*(x*z+y*w),a7=2*(y*z-x*w),a8=1-2*(x*x+y*y);
        x=turnB.x(); y=turnB.y(); z=turnB.z(); w=turnB.w();
        double b0=1-2*(y*y+z*z),b1=2*(x*y+z*w),b2=2*(x*z-y*w);
        double b3=2*(x*y-z*w),b4=1-2*(x*x+z*z),b5=2*(y*z+x*w);
        double b6=2*(x*z+y*w),b7=2*(y*z-x*w),b8=1-2*(x*x+y*y);

        // How far each face of one leans over each face of the other.
        double xx=Math.abs(a0*b0+a1*b1+a2*b2),xy=Math.abs(a0*b3+a1*b4+a2*b5),xz=Math.abs(a0*b6+a1*b7+a2*b8);
        double yx=Math.abs(a3*b0+a4*b1+a5*b2),yy=Math.abs(a3*b3+a4*b4+a5*b5),yz=Math.abs(a3*b6+a4*b7+a5*b8);
        double zx=Math.abs(a6*b0+a7*b1+a8*b2),zy=Math.abs(a6*b3+a7*b4+a8*b5),zz=Math.abs(a6*b6+a7*b7+a8*b8);
        boolean clear=Math.abs(dx*a3+dy*a4+dz*a5)>ay+bx*yx+by*yy+bz*yz+SLACK
                || Math.abs(dx*a0+dy*a1+dz*a2)>ax+bx*xx+by*xy+bz*xz+SLACK
                || Math.abs(dx*a6+dy*a7+dz*a8)>az+bx*zx+by*zy+bz*zz+SLACK
                || Math.abs(dx*b3+dy*b4+dz*b5)>by+ax*xy+ay*yy+az*zy+SLACK
                || Math.abs(dx*b0+dy*b1+dz*b2)>bx+ax*xx+ay*yx+az*zx+SLACK
                || Math.abs(dx*b6+dy*b7+dz*b8)>bz+ax*xz+ay*yz+az*zz+SLACK;
        if(clear) spared++;
        return clear;
    }
    private Boxes() {}
}
