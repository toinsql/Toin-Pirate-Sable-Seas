package com.toin.calmaria.crowd;

import org.joml.*;
import java.lang.Math;

/**
 * Whether two turned boxes meet, and the shortest way out. Every creature on or beside a ship is checked against each block
 * around it, up to ten times a tick, so this is asked tens of thousands of times a second. It looks at the usual fifteen
 * directions, but works them out from the angles between the two boxes, not from their sixteen corners.
 */
public final class Boxes {
    /** Two edges that run the same way give no direction of their own. */
    private static final double FLAT=1e-10;

    /** The push that takes box a out of box b, or zero when they do not meet. */
    public static Vector3d push(Vector3dc a,Vector3dc sizeA,Quaterniondc turnA,Vector3dc b,Vector3dc sizeB,Quaterniondc turnB,Vector3d out) {
        double dx=b.x()-a.x(),dy=b.y()-a.y(),dz=b.z()-a.z();
        double ax=sizeA.x()*.5,ay=sizeA.y()*.5,az=sizeA.z()*.5,bx=sizeB.x()*.5,by=sizeB.y()*.5,bz=sizeB.z()*.5;
        // Boxes that lie further apart than their corners reach need no closer look.
        double reach=Math.sqrt(ax*ax+ay*ay+az*az)+Math.sqrt(bx*bx+by*by+bz*bz);
        if(dx*dx+dy*dy+dz*dz>reach*reach) return out.zero();

        double x=turnA.x(),y=turnA.y(),z=turnA.z(),w=turnA.w();
        double a0=1-2*(y*y+z*z),a1=2*(x*y+z*w),a2=2*(x*z-y*w);
        double a3=2*(x*y-z*w),a4=1-2*(x*x+z*z),a5=2*(y*z+x*w);
        double a6=2*(x*z+y*w),a7=2*(y*z-x*w),a8=1-2*(x*x+y*y);
        x=turnB.x(); y=turnB.y(); z=turnB.z(); w=turnB.w();
        double b0=1-2*(y*y+z*z),b1=2*(x*y+z*w),b2=2*(x*z-y*w);
        double b3=2*(x*y-z*w),b4=1-2*(x*x+z*z),b5=2*(y*z+x*w);
        double b6=2*(x*z+y*w),b7=2*(y*z-x*w),b8=1-2*(x*x+y*y);

        // How far each face of one leans over each face of the other, and where b lies as a sees it.
        double r00=a0*b0+a1*b1+a2*b2,r01=a0*b3+a1*b4+a2*b5,r02=a0*b6+a1*b7+a2*b8;
        double r10=a3*b0+a4*b1+a5*b2,r11=a3*b3+a4*b4+a5*b5,r12=a3*b6+a4*b7+a5*b8;
        double r20=a6*b0+a7*b1+a8*b2,r21=a6*b3+a7*b4+a8*b5,r22=a6*b6+a7*b7+a8*b8;
        double q00=Math.abs(r00),q01=Math.abs(r01),q02=Math.abs(r02),q10=Math.abs(r10),q11=Math.abs(r11),q12=Math.abs(r12),q20=Math.abs(r20),q21=Math.abs(r21),q22=Math.abs(r22);
        double t0=dx*a0+dy*a1+dz*a2,t1=dx*a3+dy*a4+dz*a5,t2=dx*a6+dy*a7+dz*a8;

        double best=Double.MAX_VALUE,o,s;
        int which=0;
        o=lap(t0,ax,bx*q00+by*q01+bz*q02); if(o<=0) return out.zero(); if(o<best) { best=o; which=0; }
        o=lap(t1,ay,bx*q10+by*q11+bz*q12); if(o<=0) return out.zero(); if(o<best) { best=o; which=1; }
        o=lap(t2,az,bx*q20+by*q21+bz*q22); if(o<=0) return out.zero(); if(o<best) { best=o; which=2; }
        o=lap(t0*r00+t1*r10+t2*r20,ax*q00+ay*q10+az*q20,bx); if(o<=0) return out.zero(); if(o<best) { best=o; which=3; }
        o=lap(t0*r01+t1*r11+t2*r21,ax*q01+ay*q11+az*q21,by); if(o<=0) return out.zero(); if(o<best) { best=o; which=4; }
        o=lap(t0*r02+t1*r12+t2*r22,ax*q02+ay*q12+az*q22,bz); if(o<=0) return out.zero(); if(o<best) { best=o; which=5; }
        s=1-r00*r00; if(s>FLAT) { o=lap(t2*r10-t1*r20,ay*q20+az*q10,by*q02+bz*q01); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=6; } }
        s=1-r01*r01; if(s>FLAT) { o=lap(t2*r11-t1*r21,ay*q21+az*q11,bz*q00+bx*q02); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=7; } }
        s=1-r02*r02; if(s>FLAT) { o=lap(t2*r12-t1*r22,ay*q22+az*q12,bx*q01+by*q00); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=8; } }
        s=1-r10*r10; if(s>FLAT) { o=lap(t0*r20-t2*r00,az*q00+ax*q20,by*q12+bz*q11); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=9; } }
        s=1-r11*r11; if(s>FLAT) { o=lap(t0*r21-t2*r01,az*q01+ax*q21,bz*q10+bx*q12); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=10; } }
        s=1-r12*r12; if(s>FLAT) { o=lap(t0*r22-t2*r02,az*q02+ax*q22,bx*q11+by*q10); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=11; } }
        s=1-r20*r20; if(s>FLAT) { o=lap(t1*r00-t0*r10,ax*q10+ay*q00,by*q22+bz*q21); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=12; } }
        s=1-r21*r21; if(s>FLAT) { o=lap(t1*r01-t0*r11,ax*q11+ay*q01,bz*q20+bx*q22); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=13; } }
        s=1-r22*r22; if(s>FLAT) { o=lap(t1*r02-t0*r12,ax*q12+ay*q02,bx*q21+by*q20); if(o<=0) return out.zero(); o/=Math.sqrt(s); if(o<best) { best=o; which=14; } }

        switch(which) {
            case 0 -> out.set(a0,a1,a2);
            case 1 -> out.set(a3,a4,a5);
            case 2 -> out.set(a6,a7,a8);
            case 3 -> out.set(b0,b1,b2);
            case 4 -> out.set(b3,b4,b5);
            case 5 -> out.set(b6,b7,b8);
            default -> {
                int i=(which-6)/3,j=(which-6)%3;
                out.set(i==0?a0:i==1?a3:a6,i==0?a1:i==1?a4:a7,i==0?a2:i==1?a5:a8);
                out.cross(j==0?b0:j==1?b3:b6,j==0?b1:j==1?b4:b7,j==0?b2:j==1?b5:b8).normalize();
            }
        }
        // Always away from b.
        return out.mul(out.x*dx+out.y*dy+out.z*dz>0?-best:best);
    }
    /** The stretch that two spans share. One reaches a to both sides of nought, the other b to both sides of d. */
    private static double lap(double d,double a,double b) { return Math.min(a,d+b)-Math.max(-a,d-b); }
    private Boxes() {}
}
