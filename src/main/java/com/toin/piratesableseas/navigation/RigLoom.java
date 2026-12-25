package com.toin.piratesableseas.navigation;

import java.util.ArrayList;
import java.util.concurrent.*;

/**
 * Works out canvas and rope on a thread of its own between two frames. The drawing always has the last finished shape, so
 * a crowded harbour makes the cloth move a little less often and never holds a frame back.
 */
public final class RigLoom {
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor(work->{
        var thread=new Thread(work,"Sable Seas rigging");
        thread.setDaemon(true);
        thread.setPriority(Math.max(Thread.MIN_PRIORITY,Thread.NORM_PRIORITY-1));
        return thread;
    });
    private static ArrayList<Piece> waiting=new ArrayList<>();
    private RigLoom() {}

    /** One sail or one length of rope. Everything but the finished shape belongs to the worker while it is busy. */
    abstract static class Piece {
        private volatile boolean busy;
        private boolean ready;
        /** Moves the simulation on. Reads nothing but the numbers it was given. */
        abstract void work();
        /** Copies the result to where the drawing looks for it. */
        abstract void publish();
        /** True when the last job is over and a new one may be written down. */
        final boolean free() {
            if(busy) return false;
            if(ready) { ready=false; publish(); }
            return true;
        }
        /** The first shape has to be there at once. */
        final void begin() { work(); publish(); }
        final void ask() { busy=true; ready=true; waiting.add(this); }
    }

    /** Hands the pieces of this frame to the worker, all in one go. */
    public static void flush() {
        if(waiting.isEmpty()) return;
        var batch=waiting;
        waiting=new ArrayList<>(batch.size());
        WORKER.execute(()->{
            for(var piece:batch) {
                try { piece.work(); }
                catch(RuntimeException broken) { com.mojang.logging.LogUtils.getLogger().error("A sail or a rope could not be worked out",broken); }
                finally { piece.busy=false; }
            }
        });
    }

    static final class Sail extends Piece {
        private final CanvasMesh mesh=new CanvasMesh();
        double asked=Double.NaN;
        private int grid,leadPort,leadStarboard,span,drop,cut;
        private boolean inFront;
        private double now,trim,aback,port,starboard,target,wind,across,mass,gx,gy,gz,wet,seed;
        private byte[] profile;
        // What the drawing sees.
        int n;
        double opening;
        final double[] x=new double[625],y=new double[625],z=new double[625],nx=new double[625],ny=new double[625],nz=new double[625];

        void rig(boolean inFront,double trim,double aback,int leadPort,int leadStarboard,double port,double starboard) {
            this.inFront=inFront; this.trim=trim; this.aback=aback; this.leadPort=leadPort; this.leadStarboard=leadStarboard;
            this.port=port; this.starboard=starboard;
        }
        void blow(double now,int grid,double target,double wind,double across,int span,int drop,double mass,int cut,byte[] profile,
                  double gx,double gy,double gz,double wet,double seed) {
            this.now=now; this.grid=grid; this.target=target; this.wind=wind; this.across=across; this.span=span; this.drop=drop;
            this.mass=mass; this.cut=cut; this.profile=profile; this.gx=gx; this.gy=gy; this.gz=gz; this.wet=wet; this.seed=seed;
        }
        @Override void work() {
            mesh.mast(inFront,trim);
            mesh.aback(aback);
            mesh.portLead=leadPort; mesh.starboardLead=leadStarboard;
            mesh.port=port; mesh.starboard=starboard;
            mesh.simulate(now,grid,target,wind,across,span,drop,mass,cut,profile,gx,gy,gz,wet,seed);
        }
        @Override void publish() {
            n=mesh.resolution();
            opening=mesh.opening;
            int count=(n+1)*(n+1);
            System.arraycopy(mesh.p.x,0,x,0,count); System.arraycopy(mesh.p.y,0,y,0,count); System.arraycopy(mesh.p.z,0,z,0,count);
            System.arraycopy(mesh.nx,0,nx,0,count); System.arraycopy(mesh.ny,0,ny,0,count); System.arraycopy(mesh.nz,0,nz,0,count);
        }
        int corner(int side) { return n*(n+1)+(side>0?n:0); }
    }

    static final class Rope extends Piece {
        private final LinePhysics.Span span=new LinePhysics.Span();
        private final LineContact contact=new LineContact();
        private double now,ax,ay,az,bx,by,bz,slack,gx,gy,gz;
        private boolean swinging;
        // What the drawing sees.
        int count;
        final double[] x=new double[33],y=new double[33],z=new double[33];

        /** @param free whether the rope is close enough to swing on its own */
        void hang(double now,double ax,double ay,double az,double bx,double by,double bz,double slack,double gx,double gy,double gz,
                  boolean near,double distance,net.minecraft.world.level.Level level,net.minecraft.core.BlockPos origin) {
            if(!near) {
                if(free()) swinging=false;
                still(ax,ay,az,bx,by,bz,slack,gx,gy,gz,distance);
                return;
            }
            if(free()) {
                boolean first=!swinging || count==0;
                this.now=now; this.ax=ax; this.ay=ay; this.az=az; this.bx=bx; this.by=by; this.bz=bz;
                this.slack=slack; this.gx=gx; this.gy=gy; this.gz=gz;
                if(level!=null && !first) contact.look(level,origin,x,y,z,count,now);
                swinging=true;
                if(first) { span.count=0; begin(); } else ask();
            }
            // The ends follow the ship and the yard of this very frame.
            x[0]=ax; y[0]=ay; z[0]=az;
            x[count]=bx; y[count]=by; z[count]=bz;
        }
        /** The curve that the swinging rope settles into. */
        private void still(double ax,double ay,double az,double bx,double by,double bz,double slack,double gx,double gy,double gz,double distance) {
            double d=Math.sqrt((bx-ax)*(bx-ax)+(by-ay)*(by-ay)+(bz-az)*(bz-az)),g=Math.sqrt(gx*gx+gy*gy+gz*gz);
            count=Math.clamp((int)Math.ceil(d*(distance<48?1.2:distance<96?.5:.25)),1,24);
            double sag=2.45*d*Math.sqrt(slack)/Math.max(1e-6,g);
            for(int i=0;i<=count;i++) {
                double t=(double)i/count,low=sag*t*(1-t);
                x[i]=ax+(bx-ax)*t+gx*low; y[i]=ay+(by-ay)*t+gy*low; z[i]=az+(bz-az)*t+gz*low;
            }
        }
        @Override void work() {
            span.solve(now,ax,ay,az,bx,by,bz,slack,gx,gy,gz);
            contact.press(span.p,span.count);
        }
        @Override void publish() {
            count=span.count;
            System.arraycopy(span.p.x,0,x,0,count+1); System.arraycopy(span.p.y,0,y,0,count+1); System.arraycopy(span.p.z,0,z,0,count+1);
        }
    }
}
