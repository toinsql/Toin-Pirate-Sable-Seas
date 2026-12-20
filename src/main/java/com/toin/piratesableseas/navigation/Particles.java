package com.toin.piratesableseas.navigation;

/** Fixed-size Verlet particles in ship-local metres. No objects allocated per constraint. */
final class Particles {
    final double[] x,y,z,px,py,pz;
    Particles(int count) {
        x=new double[count]; y=new double[count]; z=new double[count];
        px=new double[count]; py=new double[count]; pz=new double[count];
    }

    void place(int i,double a,double b,double c) {
        px[i]=x[i]=a;
        py[i]=y[i]=b;
        pz[i]=z[i]=c;
    }

    void advance(int i,double damping,double ax,double ay,double az) {
        double a=x[i], b=y[i], c=z[i];
        x[i]+=damping*(a-px[i])+ax/3600;
        y[i]+=damping*(b-py[i])+ay/3600;
        z[i]+=damping*(c-pz[i])+az/3600;
        px[i]=a; py[i]=b; pz[i]=c;
    }

    // a is free, b can be fixed. A cable only resists extension.
    void constrain(int a,int b,double length,double strength,boolean pin,boolean cable) {
        double dx=x[b]-x[a], dy=y[b]-y[a], dz=z[b]-z[a];
        double d2=dx*dx+dy*dy+dz*dz;
        if (d2<1e-12 || cable && d2<=length*length) return;
        double scale=(1-length/Math.sqrt(d2))*strength*(pin?1:.5);
        x[a]+=dx*scale; y[a]+=dy*scale; z[a]+=dz*scale;
        if (!pin) {
            x[b]-=dx*scale; y[b]-=dy*scale; z[b]-=dz*scale;
        }
    }
}
